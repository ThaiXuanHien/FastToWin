package com.hienthai.fastowin.server.cardevents

import com.hienthai.fastowin.protocol.CardEventDefinition
import com.hienthai.fastowin.protocol.CardEventMilestone
import com.hienthai.fastowin.protocol.CardEventPhase
import com.hienthai.fastowin.protocol.CardEventPlayerView
import com.hienthai.fastowin.protocol.CardGrantSource
import com.hienthai.fastowin.protocol.CardGrantView
import com.hienthai.fastowin.protocol.CardMilestoneState
import com.hienthai.fastowin.protocol.CardMilestoneView
import com.hienthai.fastowin.protocol.PlayerCardView
import com.hienthai.fastowin.protocol.ProtocolJson
import com.hienthai.fastowin.server.CompletedMatch
import com.hienthai.fastowin.server.admin.AdminException
import com.hienthai.fastowin.server.avatars.grantAvatarFrame
import com.hienthai.fastowin.server.titles.grantTitle
import kotlinx.serialization.encodeToString
import java.sql.Connection
import java.sql.ResultSet
import java.sql.Timestamp
import java.util.UUID

internal data class StoredCardEvent(val id: String, val version: Long, val definition: CardEventDefinition)

/**
 * Card event persistence on a caller-owned connection, so drops join the match settlement
 * and daily check-in transactions instead of committing on their own.
 */
internal class JdbcCardEventStore(private val c: Connection) {
    /** The scheduled event a player should see now: upcoming, active or still claimable. */
    fun visible(now: Long): StoredCardEvent? = events(
        "SELECT id,version,definition FROM card_events WHERE state='SCHEDULED' AND claim_ends_at>? ORDER BY starts_at LIMIT 1",
        Timestamp(now)
    ).singleOrNull()

    fun activeAt(at: Long): StoredCardEvent? = events(
        "SELECT id,version,definition FROM card_events WHERE state='SCHEDULED' AND starts_at<=? AND ends_at>? ORDER BY starts_at LIMIT 1",
        Timestamp(at), Timestamp(at)
    ).singleOrNull()

    /** The scheduled event that has started and is still claimable at [now]. */
    fun startedAt(now: Long): StoredCardEvent? = events(
        "SELECT id,version,definition FROM card_events WHERE state='SCHEDULED' AND starts_at<=? AND claim_ends_at>? ORDER BY starts_at LIMIT 1",
        Timestamp(now), Timestamp(now)
    ).singleOrNull()

    /**
     * One page of registered players due the [kind] push of [event] under [reminderKey]: device
     * token present, card event pushes on, not yet delivered. ENDING only reaches players part way
     * through the set; CLAIM_ENDING only players with a reached milestone still unclaimed.
     */
    fun pushTargets(event: StoredCardEvent, kind: CardEventPushKind, reminderKey: String, limit: Int): List<CardEventPushTarget> {
        val eligible = """
            u.status = 'ACTIVE' AND u.account_type = 'REGISTERED'
              AND u.fcm_token IS NOT NULL AND BTRIM(u.fcm_token) <> '' AND u.push_card_events_enabled = TRUE
              AND NOT EXISTS (SELECT 1 FROM push_reminder_deliveries d WHERE d.user_id = u.id AND d.reminder_key = ?)
        """.trimIndent()
        val owned = "WITH owned AS (SELECT user_id, COUNT(*) FILTER (WHERE quantity > 0)::int AS n FROM card_event_player_cards WHERE event_id = ? GROUP BY user_id)"
        val eventId = UUID.fromString(event.id)
        val (sql, args) = when (kind) {
            CardEventPushKind.STARTED ->
                "SELECT u.id, u.fcm_token, u.notification_language, 0 AS owned FROM users u WHERE $eligible ORDER BY u.id LIMIT ?" to
                    listOf<Any>(reminderKey, limit)
            CardEventPushKind.ENDING ->
                "$owned SELECT u.id, u.fcm_token, u.notification_language, o.n AS owned FROM owned o JOIN users u ON u.id = o.user_id " +
                    "WHERE o.n BETWEEN 1 AND ? AND $eligible ORDER BY u.id LIMIT ?" to
                    listOf<Any>(eventId, event.definition.cards.size - 1, reminderKey, limit)
            CardEventPushKind.CLAIM_ENDING ->
                "$owned SELECT u.id, u.fcm_token, u.notification_language, o.n AS owned FROM owned o JOIN users u ON u.id = o.user_id " +
                    "WHERE EXISTS (SELECT 1 FROM unnest(?::int[]) m(n) WHERE m.n <= o.n AND NOT EXISTS (" +
                    "SELECT 1 FROM card_event_milestone_claims mc WHERE mc.event_id = ? AND mc.user_id = u.id AND mc.distinct_cards = m.n)) " +
                    "AND $eligible ORDER BY u.id LIMIT ?" to
                    listOf<Any>(eventId, c.createArrayOf("integer", event.definition.milestones.map { it.distinctCards }.toTypedArray()),
                        eventId, reminderKey, limit)
        }
        return rows(sql, *args.toTypedArray()) {
            CardEventPushTarget(it.getObject(1, UUID::class.java).toString(), it.getString(2), it.getString(3), it.getInt(4))
        }
    }

    fun byId(id: String): StoredCardEvent? =
        events("SELECT id,version,definition FROM card_events WHERE id=? AND state='SCHEDULED'", UUID.fromString(id)).singleOrNull()

    /** Records card drops for every eligible player of a newly persisted match. */
    fun recordMatch(match: CompletedMatch, tournamentMatch: Boolean) {
        val event = activeAt(match.endedAtMillis) ?: return
        match.players.forEach { player ->
            // ADR 0003: a bot match always uses the loss chance, so matches against people stay the fastest way.
            val outcome = if (match.botMatch) com.hienthai.fastowin.server.MatchOutcome.LOSS else player.outcome
            val cards = CardEventRules.matchDrop(
                event.definition, event.id, match.matchId, player.playerId, match.matchType,
                outcome, player.intentionalLeave, tournamentMatch, match.endedAtMillis,
                // ADR 0004: the clan floor (level frozen at start) helps matches against people only.
                clanDrawLossChancePercent = if (match.botMatch) 0 else
                    com.hienthai.fastowin.protocol.ClanPerks.forLevel(match.clanLevels[player.playerId] ?: 0).eventCardChancePercent
            )
            grant(event.id, player.playerId, CardGrantSource.MATCH, match.matchId, cards, match.endedAtMillis)
        }
    }

    /**
     * Runs a drop inside a savepoint: a card event fault must never roll back the match
     * settlement or check-in reward that owns the surrounding transaction.
     */
    fun isolated(label: String, block: JdbcCardEventStore.() -> Unit) {
        val savepoint = c.setSavepoint()
        try {
            block()
            c.releaseSavepoint(savepoint)
        } catch (error: Exception) {
            c.rollback(savepoint)
            System.err.println("Card event drop skipped for $label: ${error.javaClass.simpleName}: ${error.message}")
        }
    }

    fun recordCheckIn(playerId: String, date: String, at: Long) {
        val event = activeAt(at) ?: return
        grant(event.id, playerId, CardGrantSource.CHECK_IN, date, CardEventRules.checkInDrop(event.definition, event.id, playerId, date, at), at)
    }

    private fun grant(eventId: String, playerId: String, source: CardGrantSource, sourceId: String, cards: List<String>, at: Long) {
        cards.forEachIndexed { index, code ->
            val inserted = update(
                """INSERT INTO card_event_grants(id,event_id,user_id,source_type,source_id,slot,card_code,quantity,created_at)
                   VALUES (?,?,?,?,?,?,?,1,?) ON CONFLICT (event_id,user_id,source_type,source_id,slot) DO NOTHING""",
                UUID.randomUUID(), UUID.fromString(eventId), UUID.fromString(playerId), source.name, sourceId, index + 1, code, Timestamp(at)
            )
            if (inserted == 1) addCards(eventId, playerId, code, 1)
        }
    }

    private fun addCards(eventId: String, playerId: String, code: String, delta: Int) {
        // CHECK constraints apply to the proposed INSERT row, so spending must be a plain UPDATE.
        if (delta < 0) {
            check(update(
                "UPDATE card_event_player_cards SET quantity=quantity+? WHERE event_id=? AND user_id=? AND card_code=? AND quantity>=?",
                delta, UUID.fromString(eventId), UUID.fromString(playerId), code, -delta
            ) == 1) { "Not enough $code cards" }
            return
        }
        update(
            """INSERT INTO card_event_player_cards(event_id,user_id,card_code,quantity) VALUES (?,?,?,?)
               ON CONFLICT (event_id,user_id,card_code) DO UPDATE SET quantity=card_event_player_cards.quantity+EXCLUDED.quantity""",
            UUID.fromString(eventId), UUID.fromString(playerId), code, delta
        )
    }

    fun owned(eventId: String, playerId: String, lock: Boolean = false): Map<String, Int> = rows(
        "SELECT card_code,quantity FROM card_event_player_cards WHERE event_id=? AND user_id=? ORDER BY card_code" + if (lock) " FOR UPDATE" else "",
        UUID.fromString(eventId), UUID.fromString(playerId)
    ) { it.getString(1) to it.getInt(2) }.toMap()

    fun exchange(
        event: StoredCardEvent, playerId: String, requestId: String, now: Long, choice: List<PlayerCardView> = emptyList()
    ): Pair<String, Map<String, Int>> {
        val eventUuid = UUID.fromString(event.id); val user = UUID.fromString(playerId)
        // Serialise this player's card changes for the event before reading counts.
        rows("SELECT pg_advisory_xact_lock(hashtext(?))", "card-event:${event.id}:$playerId") { }
        rows(
            "SELECT card_code,consumed FROM card_event_grants WHERE event_id=? AND user_id=? AND source_type='EXCHANGE' AND source_id=?",
            eventUuid, user, requestId
        ) { it.getString(1) to ProtocolJson.decodeFromString<Map<String, Int>>(it.getString(2)) }.singleOrNull()?.let { return it }
        if (CardEventRules.phase(event.definition, now) !in setOf(CardEventPhase.ACTIVE, CardEventPhase.CLAIM_ONLY))
            throw AdminException(409, "CARD_EVENT_CLOSED", "The event is not open for exchanges.")
        val owned = owned(event.id, playerId, lock = true)
        val candidates = CardEventRules.exchangeCandidates(event.definition, owned)
        if (candidates.isEmpty()) throw AdminException(409, "CARD_EXCHANGE_NOTHING_MISSING", "No missing card can be exchanged.")
        val consumed = if (choice.isEmpty()) CardEventRules.exchangeConsumption(event.definition, owned)
        else CardEventRules.chosenConsumption(event.definition, owned, choice).orEmpty()
        if (consumed.isEmpty()) throw AdminException(409, "CARD_EXCHANGE_NOT_ENOUGH", "Not enough duplicate cards.")
        val granted = CardEventRules.exchangePick(candidates, event.id, playerId, requestId).code
        consumed.forEach { (code, count) -> addCards(event.id, playerId, code, -count) }
        update(
            """INSERT INTO card_event_grants(id,event_id,user_id,source_type,source_id,slot,card_code,quantity,consumed,created_at)
               VALUES (?,?,?,'EXCHANGE',?,1,?,1,CAST(? AS jsonb),?)""",
            UUID.randomUUID(), eventUuid, user, requestId, granted, ProtocolJson.encodeToString(consumed), Timestamp(now)
        )
        addCards(event.id, playerId, granted, 1)
        return granted to consumed
    }

    /** Grants one milestone once; a repeated claim returns the milestone without granting again. */
    fun claim(event: StoredCardEvent, playerId: String, distinctCards: Int, requestId: String, now: Long): CardEventMilestone {
        val eventUuid = UUID.fromString(event.id); val user = UUID.fromString(playerId)
        rows("SELECT pg_advisory_xact_lock(hashtext(?))", "card-event:${event.id}:$playerId") { }
        val milestone = event.definition.milestones.firstOrNull { it.distinctCards == distinctCards }
            ?: throw AdminException(404, "NOT_FOUND", "Milestone not found.")
        val previous = rows(
            "SELECT distinct_cards,request_id FROM card_event_milestone_claims WHERE event_id=? AND user_id=? AND (distinct_cards=? OR request_id=?)",
            eventUuid, user, distinctCards, requestId
        ) { it.getInt(1) to it.getString(2) }
        if (previous.any { it.second == requestId && it.first != distinctCards }) throw AdminException(409, "CONFLICT", "Request id was used for another milestone.")
        if (previous.any { it.first == distinctCards }) return milestone
        if (CardEventRules.phase(event.definition, now) !in setOf(CardEventPhase.ACTIVE, CardEventPhase.CLAIM_ONLY))
            throw AdminException(409, "CARD_EVENT_CLOSED", "The event is not open for claims.")
        val distinct = owned(event.id, playerId).count { it.value > 0 }
        if (distinct < distinctCards) throw AdminException(409, "CARD_MILESTONE_LOCKED", "Milestone is not reached yet.")
        update(
            "INSERT INTO card_event_milestone_claims(event_id,user_id,distinct_cards,request_id,claimed_at) VALUES (?,?,?,?,?)",
            eventUuid, user, distinctCards, requestId, Timestamp(now)
        )
        if (milestone.gold != 0 || milestone.gems != 0 || milestone.xp != 0) {
            update("INSERT INTO player_stats(user_id,updated_at) VALUES (?,CURRENT_TIMESTAMP) ON CONFLICT(user_id) DO NOTHING", user)
            val before = rows("SELECT gold,gems,experience_points FROM player_stats WHERE user_id=? FOR UPDATE", user) {
                Triple(it.getInt(1), it.getInt(2), it.getInt(3))
            }.single()
            val after = try {
                Triple(Math.addExact(before.first, milestone.gold), Math.addExact(before.second, milestone.gems), Math.addExact(before.third, milestone.xp))
            } catch (_: ArithmeticException) { throw AdminException(409, "BALANCE_OVERFLOW", "Reward exceeds wallet capacity.") }
            val granted = update(
                """INSERT INTO wallet_transactions(id,user_id,source_type,source_id,gold_delta,gems_delta,xp_delta,created_at)
                   VALUES (?,?,'CARD_EVENT',?,?,?,?,?) ON CONFLICT(user_id,source_type,source_id) DO NOTHING""",
                UUID.randomUUID(), user, "${event.id}:$distinctCards", milestone.gold, milestone.gems, milestone.xp, Timestamp(now)
            ) == 1
            if (granted) update(
                "UPDATE player_stats SET gold=?,gems=?,experience_points=?,updated_at=CURRENT_TIMESTAMP WHERE user_id=?",
                after.first, after.second, after.third, user
            )
        }
        // Frames and titles go through their grant functions: same transaction, idempotent, and they refuse
        // ids that are neither receipt-backed catalog items nor created by an admin, so the claim rolls back.
        milestone.frameId?.let { id ->
            try { c.grantAvatarFrame(user, id, now) } catch (_: IllegalArgumentException) {
                throw AdminException(409, "CARD_REWARD_UNAVAILABLE", "The milestone frame is not available.")
            }
        }
        // Titles go through the managed-title grant: same transaction, idempotent, and it refuses ids
        // that are neither built in nor created by an admin, so the whole claim rolls back.
        milestone.titleId?.let { id ->
            try { c.grantTitle(user, id, now) } catch (_: IllegalArgumentException) {
                throw AdminException(409, "CARD_REWARD_UNAVAILABLE", "The milestone title is not available.")
            }
        }
        return milestone
    }

    fun view(event: StoredCardEvent, playerId: String, now: Long): CardEventPlayerView {
        val eventUuid = UUID.fromString(event.id); val user = UUID.fromString(playerId)
        val owned = owned(event.id, playerId)
        val distinct = owned.count { it.value > 0 }
        val claimed = rows("SELECT distinct_cards FROM card_event_milestone_claims WHERE event_id=? AND user_id=?", eventUuid, user) { it.getInt(1) }.toSet()
        val phase = CardEventRules.phase(event.definition, now)
        val open = phase == CardEventPhase.ACTIVE || phase == CardEventPhase.CLAIM_ONLY
        val recent = rows(
            """SELECT source_type,source_id,card_code,quantity,created_at FROM card_event_grants
               WHERE event_id=? AND user_id=? ORDER BY created_at DESC, source_id, slot LIMIT 20""",
            eventUuid, user
        ) { CardGrantView(CardGrantSource.valueOf(it.getString(1)), it.getString(2), it.getString(3), it.getInt(4), it.getTimestamp(5).time) }
        return CardEventPlayerView(
            eventId = event.id, version = event.version, phase = phase, definition = event.definition,
            cards = event.definition.cards.map { PlayerCardView(it.code, owned[it.code] ?: 0) },
            distinctOwned = distinct,
            spareCopies = CardEventRules.spareCopies(owned),
            exchangeAvailable = open && CardEventRules.exchangeCandidates(event.definition, owned).isNotEmpty() &&
                CardEventRules.exchangeConsumption(event.definition, owned).isNotEmpty(),
            milestones = event.definition.milestones.sortedBy { it.distinctCards }.map { milestone ->
                CardMilestoneView(milestone, when {
                    milestone.distinctCards in claimed -> CardMilestoneState.CLAIMED
                    open && distinct >= milestone.distinctCards -> CardMilestoneState.CLAIMABLE
                    else -> CardMilestoneState.LOCKED
                })
            },
            recentGrants = recent
        )
    }

    fun image(eventId: String, key: String): Pair<Int, ByteArray>? = rows(
        "SELECT i.version,i.png FROM card_event_images i JOIN card_events e ON e.id=i.event_id WHERE i.event_id=? AND i.image_key=? AND e.state='SCHEDULED'",
        UUID.fromString(eventId), key
    ) { it.getInt(1) to it.getBytes(2) }.singleOrNull()

    private fun events(sql: String, vararg args: Any): List<StoredCardEvent> = rows(sql, *args) {
        StoredCardEvent(it.getObject(1, UUID::class.java).toString(), it.getLong(2), ProtocolJson.decodeFromString(it.getString(3)))
    }

    private fun <T> rows(sql: String, vararg args: Any, map: (ResultSet) -> T): List<T> = c.prepareStatement(sql).use { s ->
        args.forEachIndexed { i, value -> s.setObject(i + 1, value) }
        s.executeQuery().use { r -> buildList { while (r.next()) add(map(r)) } }
    }

    private fun update(sql: String, vararg args: Any): Int = c.prepareStatement(sql).use { s ->
        args.forEachIndexed { i, value -> s.setObject(i + 1, value) }
        s.executeUpdate()
    }
}
