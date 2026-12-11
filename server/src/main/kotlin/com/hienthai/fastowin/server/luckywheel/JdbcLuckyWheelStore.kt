package com.hienthai.fastowin.server.luckywheel

import com.hienthai.fastowin.protocol.LUCKY_WHEEL_FREE_SPINS_PER_DAY
import com.hienthai.fastowin.protocol.LUCKY_WHEEL_SLOT_COUNT
import com.hienthai.fastowin.protocol.LUCKY_WHEEL_SPIN_PACKS
import com.hienthai.fastowin.protocol.LUCKY_WHEEL_SPIN_PRICE_GEMS
import com.hienthai.fastowin.protocol.LuckyWheelConfigView
import com.hienthai.fastowin.protocol.LuckyWheelDayStats
import com.hienthai.fastowin.protocol.LuckyWheelDefinition
import com.hienthai.fastowin.protocol.LuckyWheelGrant
import com.hienthai.fastowin.protocol.LuckyWheelRewardKind
import com.hienthai.fastowin.protocol.LuckyWheelSlot
import com.hienthai.fastowin.protocol.LuckyWheelSpinSource
import com.hienthai.fastowin.protocol.LuckyWheelSpinView
import com.hienthai.fastowin.protocol.LuckyWheelStateResponse
import com.hienthai.fastowin.protocol.ProtocolJson
import com.hienthai.fastowin.server.admin.AdminException
import com.hienthai.fastowin.server.avatars.grantAvatarFrame
import com.hienthai.fastowin.server.dailyCheckInDate
import com.hienthai.fastowin.server.nextDailyCheckInReset
import com.hienthai.fastowin.server.titles.grantTitle
import kotlinx.serialization.encodeToString
import java.sql.Connection
import java.sql.Date
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.Instant
import java.time.LocalDate
import java.util.Random
import java.util.UUID

private const val RECENT_SPINS = 20

/** Vietnam day of [at]; spins and ad credits reset at 00:00 Vietnam time, like the daily check-in. */
internal fun luckyWheelDay(at: Long): LocalDate = dailyCheckInDate(Instant.ofEpochMilli(at))

/** Lucky wheel persistence on a caller-owned connection (one transaction per player action). */
internal class JdbcLuckyWheelStore(private val c: Connection) {

    // ---------- configuration ----------

    /** The configuration in force at [now]: the latest version whose effective time has passed. */
    fun live(now: Long): LuckyWheelConfigView? = configs(
        "WHERE effective_from<=? ORDER BY effective_from DESC, version DESC LIMIT 1", Timestamp(now)
    ).singleOrNull()

    fun scheduled(now: Long): List<LuckyWheelConfigView> = configs("WHERE effective_from>? ORDER BY effective_from, version", Timestamp(now))

    fun history(limit: Int): List<LuckyWheelConfigView> = configs("ORDER BY version DESC LIMIT ?", limit)

    fun latestVersion(): Int = rows("SELECT COALESCE(MAX(version),0) FROM lucky_wheel_configs") { it.getInt(1) }.single()

    /** Serialises publishing so version numbers and the stale-version check see one another. */
    fun lockAdmin() { rows("SELECT pg_advisory_xact_lock(hashtext('lucky-wheel-admin'))") { } }

    fun insertConfig(version: Int, definition: LuckyWheelDefinition, effectiveFrom: Long, publishedBy: String, reason: String, now: Long) {
        update(
            "INSERT INTO lucky_wheel_configs(version,definition,effective_from,published_by,reason,created_at) VALUES (?,CAST(? AS jsonb),?,?,?,?)",
            version, ProtocolJson.encodeToString(definition), Timestamp(effectiveFrom), publishedBy, reason, Timestamp(now)
        )
    }

    // ---------- player ----------

    fun state(playerId: String, now: Long): LuckyWheelStateResponse {
        val config = live(now)?.takeIf { it.definition.enabled }
            ?: return LuckyWheelStateResponse(available = false, serverNowEpochMillis = now)
        val user = UUID.fromString(playerId)
        val day = luckyWheelDay(now)
        val freeUsed = rows(
            "SELECT count(*) FROM lucky_wheel_spins WHERE user_id=? AND spin_day=? AND source='FREE'", user, Date.valueOf(day)
        ) { it.getInt(1) }.single()
        val (earned, unused) = rows(
            "SELECT count(*), count(*) FILTER (WHERE spin_id IS NULL) FROM lucky_wheel_ad_credits WHERE user_id=? AND credit_day=?",
            user, Date.valueOf(day)
        ) { it.getInt(1) to it.getInt(2) }.single()
        val cap = config.definition.adSpinsPerDay
        val clanLevel = clanLevel(user)
        val freePerDay = freeSpinsPerDay(clanLevel)
        return LuckyWheelStateResponse(
            available = true,
            configVersion = config.version,
            slots = config.definition.slots,
            freeSpinsLeft = (freePerDay - freeUsed).coerceAtLeast(0),
            adSpinsLeft = (cap - earned).coerceAtLeast(0),
            adSpinsPerDay = cap,
            adCredits = unused,
            nextResetEpochMillis = nextDailyCheckInReset(day),
            recentSpins = rows(
                "SELECT id,source,slot_index,config_version,reward,created_at FROM lucky_wheel_spins WHERE user_id=? ORDER BY created_at DESC, id LIMIT ?",
                user, RECENT_SPINS
            ) { it.spin() },
            serverNowEpochMillis = now,
            boughtSpins = boughtSpins(user),
            spinPriceGems = LUCKY_WHEEL_SPIN_PRICE_GEMS,
            freeSpinsPerDay = freePerDay,
            clanLevel = clanLevel,
            bonusSpins = bonusSpins(user)
        )
    }

    /** The level of the player's clan now (0 without one): ADR 0004 counts wheel perks when the player spins. */
    private fun clanLevel(user: UUID): Int = rows(
        "SELECT c.level FROM clan_members m JOIN clans c ON c.id = m.clan_id WHERE m.user_id=?", user
    ) { it.getInt(1) }.singleOrNull() ?: 0

    private fun freeSpinsPerDay(clanLevel: Int): Int =
        maxOf(LUCKY_WHEEL_FREE_SPINS_PER_DAY, com.hienthai.fastowin.protocol.ClanPerks.forLevel(clanLevel).freeWheelSpins)

    private fun boughtSpins(user: UUID, lock: Boolean = false): Int = rows(
        "SELECT bought_spins FROM lucky_wheel_spin_balances WHERE user_id=?" + if (lock) " FOR UPDATE" else "", user
    ) { it.getInt(1) }.singleOrNull() ?: 0

    private fun bonusSpins(user: UUID, lock: Boolean = false): Int = rows(
        "SELECT bonus_spins FROM lucky_wheel_spin_balances WHERE user_id=?" + if (lock) " FOR UPDATE" else "", user
    ) { it.getInt(1) }.singleOrNull() ?: 0

    /** ADR 0006: adds mission bonus spins inside the caller's claim transaction (the claim row makes it once). */
    fun grantBonusSpins(playerId: String, spins: Int, now: Long) {
        require(spins > 0)
        update(
            """INSERT INTO lucky_wheel_spin_balances(user_id,bonus_spins,updated_at) VALUES (?,?,?)
               ON CONFLICT(user_id) DO UPDATE SET bonus_spins=lucky_wheel_spin_balances.bonus_spins+EXCLUDED.bonus_spins,
               updated_at=EXCLUDED.updated_at""",
            UUID.fromString(playerId), spins, Timestamp(now)
        )
    }

    /**
     * Buys [spins] wheel spins for Gems. A repeated [requestId] returns the Gem balance without buying again;
     * the same id with another pack is a conflict. Returns the Gem balance after the purchase.
     */
    fun purchase(playerId: String, requestId: String, spins: Int, now: Long): Int {
        if (spins !in LUCKY_WHEEL_SPIN_PACKS) throw AdminException(400, "INVALID_REQUEST", "Unknown spin pack.")
        val user = UUID.fromString(playerId)
        rows("SELECT pg_advisory_xact_lock(hashtext(?))", "lucky-wheel:$playerId") { }
        live(now)?.takeIf { it.definition.enabled }
            ?: throw AdminException(409, "LUCKY_WHEEL_UNAVAILABLE", "The lucky wheel is not available.")
        val price = spins * LUCKY_WHEEL_SPIN_PRICE_GEMS
        update("INSERT INTO player_stats(user_id,updated_at) VALUES (?,CURRENT_TIMESTAMP) ON CONFLICT(user_id) DO NOTHING", user)
        val gems = rows("SELECT gems FROM player_stats WHERE user_id=? FOR UPDATE", user) { it.getInt(1) }.single()
        val previous = rows(
            "SELECT gems_delta FROM wallet_transactions WHERE user_id=? AND source_type='LUCKY_WHEEL_PURCHASE' AND source_id=?",
            user, requestId
        ) { it.getInt(1) }.singleOrNull()
        if (previous != null) {
            if (previous != -price) throw AdminException(409, "CONFLICT", "Request id was used for another purchase.")
            return gems
        }
        if (gems < price) throw AdminException(409, "INSUFFICIENT_GEMS", "Insufficient gems")
        update("UPDATE player_stats SET gems=gems-?,updated_at=CURRENT_TIMESTAMP WHERE user_id=?", price, user)
        update(
            """INSERT INTO lucky_wheel_spin_balances(user_id,bought_spins,updated_at) VALUES (?,?,?)
               ON CONFLICT(user_id) DO UPDATE SET bought_spins=lucky_wheel_spin_balances.bought_spins+EXCLUDED.bought_spins,
               updated_at=EXCLUDED.updated_at""",
            user, spins, Timestamp(now)
        )
        update(
            """INSERT INTO wallet_transactions(id,user_id,source_type,source_id,gold_delta,gems_delta,xp_delta,play_credit_delta,created_at)
               VALUES (?,?,'LUCKY_WHEEL_PURCHASE',?,0,?,0,0,?)""",
            UUID.randomUUID(), user, requestId, -price, Timestamp(now)
        )
        return gems - price
    }

    /**
     * Spends one free spin or one ad credit of today and pays the drawn slot, all in this transaction.
     * A repeated [requestId] returns the first spin without paying again.
     */
    fun spin(playerId: String, requestId: String, source: LuckyWheelSpinSource, now: Long, random: Random? = null,
        purchased: Boolean = false, bonus: Boolean = false): LuckyWheelSpinView {
        if (purchased && bonus) throw AdminException(400, "INVALID_REQUEST", "A spin is either bought or a bonus.")
        val user = UUID.fromString(playerId)
        // Serialise this player's spins and ad credits before reading counts.
        rows("SELECT pg_advisory_xact_lock(hashtext(?))", "lucky-wheel:$playerId") { }
        rows(
            "SELECT id,source,slot_index,config_version,reward,created_at FROM lucky_wheel_spins WHERE user_id=? AND request_id=?",
            user, requestId
        ) { it.spin() }.singleOrNull()?.let { previous ->
            if (previous.purchased != purchased || previous.bonus != bonus || (!purchased && !bonus && previous.source != source))
                throw AdminException(409, "CONFLICT", "Request id was used for another spin.")
            return previous
        }
        val config = live(now)?.takeIf { it.definition.enabled }
            ?: throw AdminException(409, "LUCKY_WHEEL_UNAVAILABLE", "The lucky wheel is not available.")
        check(config.definition.slots.size == LUCKY_WHEEL_SLOT_COUNT) { "Live wheel has ${config.definition.slots.size} slots." }
        val day = luckyWheelDay(now)
        val credit = if (purchased) {
            if (boughtSpins(user, lock = true) <= 0) throw AdminException(409, "LUCKY_WHEEL_NO_BOUGHT_SPIN", "No bought spin is left.")
            null
        } else if (bonus) {
            if (bonusSpins(user, lock = true) <= 0) throw AdminException(409, "LUCKY_WHEEL_NO_BONUS_SPIN", "No bonus spin is left.")
            null
        } else when (source) {
            LuckyWheelSpinSource.FREE -> {
                val used = rows("SELECT count(*) FROM lucky_wheel_spins WHERE user_id=? AND spin_day=? AND source='FREE'", user, Date.valueOf(day)) { it.getInt(1) }.single()
                if (used >= freeSpinsPerDay(clanLevel(user))) throw AdminException(409, "LUCKY_WHEEL_NO_FREE_SPIN", "Today's free spin is used.")
                null
            }
            LuckyWheelSpinSource.AD -> rows(
                "SELECT session_id FROM lucky_wheel_ad_credits WHERE user_id=? AND credit_day=? AND spin_id IS NULL ORDER BY granted_at, session_id LIMIT 1 FOR UPDATE",
                user, Date.valueOf(day)
            ) { it.getString(1) }.singleOrNull() ?: throw AdminException(409, "LUCKY_WHEEL_NO_AD_SPIN", "No ad spin is waiting.")
        }
        val index = if (random == null) LuckyWheelRules.pick(config.definition.slots) else LuckyWheelRules.pick(config.definition.slots, random)
        val slot = config.definition.slots[index]
        val spinId = UUID.randomUUID()
        val grant = pay(user, slot, spinId.toString(), now)
        update(
            """INSERT INTO lucky_wheel_spins(id,user_id,request_id,spin_day,source,config_version,slot_index,reward,created_at)
               VALUES (?,?,?,?,?,?,?,CAST(? AS jsonb),?)""",
            spinId, user, requestId, Date.valueOf(day), if (purchased) "BOUGHT" else if (bonus) "MISSION" else source.name, config.version, index,
            ProtocolJson.encodeToString(grant), Timestamp(now)
        )
        credit?.let { check(update("UPDATE lucky_wheel_ad_credits SET spin_id=? WHERE session_id=? AND spin_id IS NULL", spinId, it) == 1) }
        if (purchased) check(update(
            "UPDATE lucky_wheel_spin_balances SET bought_spins=bought_spins-1,updated_at=? WHERE user_id=? AND bought_spins>0", Timestamp(now), user
        ) == 1)
        if (bonus) check(update(
            "UPDATE lucky_wheel_spin_balances SET bonus_spins=bonus_spins-1,updated_at=? WHERE user_id=? AND bonus_spins>0", Timestamp(now), user
        ) == 1)
        return LuckyWheelSpinView(spinId.toString(), if (purchased || bonus) LuckyWheelSpinSource.AD else source, index, config.version, grant, now, purchased, bonus)
    }

    /** Pays [slot]; a cosmetic the player already owns (or that no longer exists) becomes its duplicate Gems. */
    private fun pay(user: UUID, slot: LuckyWheelSlot, spinId: String, now: Long): LuckyWheelGrant {
        var grant = when (slot.kind) {
            LuckyWheelRewardKind.GOLD -> LuckyWheelGrant(gold = slot.amount)
            LuckyWheelRewardKind.GEMS -> LuckyWheelGrant(gems = slot.amount)
            LuckyWheelRewardKind.XP -> LuckyWheelGrant(xp = slot.amount)
            LuckyWheelRewardKind.PLAYS -> LuckyWheelGrant(plays = slot.amount)
            LuckyWheelRewardKind.COSMETIC -> LuckyWheelGrant()
        }
        slot.frameId?.let { id ->
            val fresh = try { c.grantAvatarFrame(user, id, now) } catch (_: IllegalArgumentException) {
                System.err.println("Lucky wheel frame $id is missing; paying duplicate Gems instead.")
                false
            }
            grant = grant.copy(frameId = id, duplicateFrame = !fresh, gems = grant.gems + if (fresh) 0 else slot.duplicateGems)
        }
        slot.titleId?.let { id ->
            val fresh = try { c.grantTitle(user, id, now) } catch (_: IllegalArgumentException) {
                System.err.println("Lucky wheel title $id is missing; paying duplicate Gems instead.")
                false
            }
            grant = grant.copy(titleId = id, duplicateTitle = !fresh, gems = grant.gems + if (fresh) 0 else slot.duplicateGems)
        }
        if (grant.gold == 0 && grant.gems == 0 && grant.xp == 0 && grant.plays == 0) return grant
        update("INSERT INTO player_stats(user_id,updated_at) VALUES (?,CURRENT_TIMESTAMP) ON CONFLICT(user_id) DO NOTHING", user)
        val before = rows("SELECT gold,gems,experience_points FROM player_stats WHERE user_id=? FOR UPDATE", user) {
            Triple(it.getInt(1), it.getInt(2), it.getInt(3))
        }.single()
        val after = try {
            Triple(Math.addExact(before.first, grant.gold), Math.addExact(before.second, grant.gems), Math.addExact(before.third, grant.xp))
        } catch (_: ArithmeticException) { throw AdminException(409, "BALANCE_OVERFLOW", "Reward exceeds wallet capacity.") }
        update(
            "UPDATE player_stats SET gold=?,gems=?,experience_points=?,play_credits=play_credits+?,updated_at=CURRENT_TIMESTAMP WHERE user_id=?",
            after.first, after.second, after.third, grant.plays.toLong(), user
        )
        update(
            """INSERT INTO wallet_transactions(id,user_id,source_type,source_id,gold_delta,gems_delta,xp_delta,play_credit_delta,created_at)
               VALUES (?,?,'LUCKY_WHEEL',?,?,?,?,?,?)""",
            UUID.randomUUID(), user, spinId, grant.gold, grant.gems, grant.xp, grant.plays, Timestamp(now)
        )
        return grant
    }

    // ---------- admin statistics ----------

    fun stats(fromDay: LocalDate, toDay: LocalDate): List<LuckyWheelDayStats> {
        val spins = rows(
            """SELECT spin_day, count(DISTINCT user_id), count(*) FILTER (WHERE source='FREE'), count(*) FILTER (WHERE source='AD'),
                      COALESCE(SUM((reward->>'gold')::bigint),0), COALESCE(SUM((reward->>'gems')::bigint),0),
                      COALESCE(SUM((reward->>'xp')::bigint),0), COALESCE(SUM((reward->>'plays')::bigint),0),
                      count(*) FILTER (WHERE reward->>'frameId' IS NOT NULL OR reward->>'titleId' IS NOT NULL),
                      array_agg(slot_index), count(*) FILTER (WHERE source='MISSION')
               FROM lucky_wheel_spins WHERE spin_day BETWEEN ? AND ? GROUP BY spin_day""",
            Date.valueOf(fromDay), Date.valueOf(toDay)
        ) { r ->
            val slots = IntArray(LUCKY_WHEEL_SLOT_COUNT)
            (r.getArray(10).array as Array<*>).forEach { (it as Number).toInt().takeIf { i -> i in slots.indices }?.let { i -> slots[i]++ } }
            r.getDate(1).toLocalDate() to LuckyWheelDayStats(
                r.getDate(1).toLocalDate().toString(), r.getInt(2), r.getInt(3), r.getInt(4), 0,
                r.getLong(5), r.getLong(6), r.getLong(7), r.getLong(8), r.getInt(9), slots.toList(), r.getInt(11)
            )
        }.toMap()
        val credits = rows(
            "SELECT credit_day, count(*) FROM lucky_wheel_ad_credits WHERE credit_day BETWEEN ? AND ? GROUP BY credit_day",
            Date.valueOf(fromDay), Date.valueOf(toDay)
        ) { it.getDate(1).toLocalDate() to it.getInt(2) }.toMap()
        return generateSequence(toDay) { it.minusDays(1) }.takeWhile { !it.isBefore(fromDay) }.map { day ->
            (spins[day] ?: LuckyWheelDayStats(day.toString(), 0, 0, 0, 0, 0, 0, 0, 0, 0, List(LUCKY_WHEEL_SLOT_COUNT) { 0 }))
                .copy(adCredits = credits[day] ?: 0)
        }.toList()
    }

    // ---------- helpers ----------

    // Bought and mission spins go on the wire as AD + a flag, so apps that only know FREE/AD still read the history.
    private fun ResultSet.spin() = LuckyWheelSpinView(
        id = getObject(1, UUID::class.java).toString(),
        source = getString(2).let { if (it == "BOUGHT" || it == "MISSION") LuckyWheelSpinSource.AD else LuckyWheelSpinSource.valueOf(it) },
        purchased = getString(2) == "BOUGHT",
        bonus = getString(2) == "MISSION",
        slotIndex = getInt(3),
        configVersion = getInt(4),
        grant = ProtocolJson.decodeFromString(getString(5)),
        spunAtEpochMillis = getTimestamp(6).time
    )

    private fun configs(where: String, vararg args: Any): List<LuckyWheelConfigView> = rows(
        "SELECT version,definition,effective_from,published_by,reason,created_at FROM lucky_wheel_configs $where", *args
    ) {
        LuckyWheelConfigView(
            it.getInt(1), ProtocolJson.decodeFromString(it.getString(2)), it.getTimestamp(3).time,
            it.getString(4), it.getString(5), it.getTimestamp(6).time
        )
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

/**
 * Checks, inside the rewarded-ad prepare transaction (player row locked), that one more LUCKY_WHEEL ad may be
 * started today: the wheel is live and today's earned credits plus still-pending wheel ads stay under the cap.
 */
internal fun Connection.luckyWheelAdAllowed(playerId: String, now: Long): Boolean {
    val store = JdbcLuckyWheelStore(this)
    val config = store.live(now)?.takeIf { it.definition.enabled } ?: return false
    val user = UUID.fromString(playerId)
    val day = luckyWheelDay(now)
    val earned = prepareStatement("SELECT count(*) FROM lucky_wheel_ad_credits WHERE user_id=? AND credit_day=?").use {
        it.setObject(1, user); it.setDate(2, Date.valueOf(day)); it.executeQuery().use { r -> r.next(); r.getInt(1) }
    }
    val pending = prepareStatement(
        "SELECT count(*) FROM admob_rewarded_sessions WHERE user_id=? AND purpose='LUCKY_WHEEL' AND provider_transaction_id IS NULL AND expires_at_millis>?"
    ).use { it.setObject(1, user); it.setLong(2, now); it.executeQuery().use { r -> r.next(); r.getInt(1) } }
    return earned + pending < config.definition.adSpinsPerDay
}

/** Grants the spin credit of a verified LUCKY_WHEEL ad session, in the SSV transaction; idempotent per session. */
internal fun Connection.grantLuckyWheelAdCredit(sessionId: String, playerId: String, now: Long) {
    prepareStatement(
        "INSERT INTO lucky_wheel_ad_credits(session_id,user_id,credit_day,granted_at) VALUES (?,?,?,?) ON CONFLICT (session_id) DO NOTHING"
    ).use {
        it.setString(1, sessionId); it.setObject(2, UUID.fromString(playerId))
        it.setDate(3, Date.valueOf(luckyWheelDay(now))); it.setTimestamp(4, Timestamp(now))
        it.executeUpdate()
    }
}
