package com.hienthai.fastowin.server.clanperks

import com.hienthai.fastowin.protocol.ClanChestClaimResponse
import com.hienthai.fastowin.protocol.ClanChestReward
import com.hienthai.fastowin.protocol.ClanChestState
import com.hienthai.fastowin.protocol.ClanChestView
import com.hienthai.fastowin.protocol.ClanPerkTier
import com.hienthai.fastowin.protocol.ClanPerks
import com.hienthai.fastowin.protocol.ClanPerksResponse
import com.hienthai.fastowin.server.ClanProgression
import com.hienthai.fastowin.server.DAILY_CHECK_IN_ZONE
import com.hienthai.fastowin.server.admin.AdminException
import com.hienthai.fastowin.server.dailyCheckInDate
import com.hienthai.fastowin.server.nextDailyCheckInReset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.sql.Connection
import java.sql.Date
import java.sql.ResultSet
import java.sql.SQLException
import java.sql.Timestamp
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import javax.sql.DataSource

/** ADR 0004: the chest reward of one player, clan and day; the same inputs always give the same reward. */
internal object ClanChestRules {
    fun reward(tier: ClanPerkTier, playerId: String, clanId: String, day: LocalDate): ClanChestReward {
        require(tier.chestUnlocked)
        val digest = MessageDigest.getInstance("SHA-256").digest("clan-chest|$playerId|$clanId|$day".toByteArray())
        val roll = ((digest[0].toInt() and 0xff) shl 8 or (digest[1].toInt() and 0xff)) % 100
        val gems = when {
            roll < tier.chestFiveGemsPercent -> 5
            roll < tier.chestFiveGemsPercent + tier.chestOneGemPercent -> 1
            else -> 0
        }
        return ClanChestReward(tier.chestGold, gems)
    }
}

/** Clan perks persistence on a caller-owned connection (one transaction per request). */
internal class JdbcClanPerksStore(private val c: Connection) {
    private data class Membership(val clanId: UUID, val joinedAt: Instant, val level: Int, val experience: Long)

    private fun membership(user: UUID): Membership? = rows(
        "SELECT m.clan_id, m.joined_at, c.level, c.experience_points FROM clan_members m JOIN clans c ON c.id = m.clan_id WHERE m.user_id = ?",
        user
    ) { Membership(it.getObject(1, UUID::class.java), it.getTimestamp(2).toInstant(), it.getInt(3), it.getLong(4)) }.singleOrNull()

    /** Null when the player has no clan. */
    fun perks(playerId: String, now: Long): ClanPerksResponse? {
        val user = UUID.fromString(playerId)
        val member = membership(user) ?: return null
        val day = dailyCheckInDate(Instant.ofEpochMilli(now))
        val progress = ClanProgression.progress(member.experience)
        val todayExperience = rows(
            "SELECT COALESCE(SUM(amount), 0) FROM clan_match_experience WHERE user_id = ? AND day = ?", user, Date.valueOf(day)
        ) { it.getInt(1) }.single()
        return ClanPerksResponse(
            clanId = member.clanId.toString(),
            level = member.level,
            currentExperience = progress.currentExperience,
            nextLevelExperience = progress.nextLevelExperience,
            current = ClanPerks.forLevel(member.level),
            next = ClanPerks.nextTier(member.level),
            todayMatchExperience = todayExperience,
            chest = chest(user, member, day),
            nextResetEpochMillis = nextDailyCheckInReset(day),
            serverNowEpochMillis = now
        )
    }

    private fun chest(user: UUID, member: Membership, day: LocalDate): ClanChestView {
        val memberCount = rows("SELECT count(*) FROM clan_members WHERE clan_id = ?", member.clanId) { it.getInt(1) }.single()
        val required = ClanPerks.chestRequiredPlayers(memberCount)
        val played = rows(
            """
            SELECT e.user_id FROM clan_match_experience e JOIN clan_members m ON m.clan_id = e.clan_id AND m.user_id = e.user_id
            WHERE e.clan_id = ? AND e.day = ?
            """.trimIndent(),
            member.clanId, Date.valueOf(day)
        ) { it.getObject(1, UUID::class.java) }.toSet()
        val base = ClanChestView(ClanChestState.PROGRESS, played.size, required, memberCount, playedByYou = user in played)
        rows("SELECT gold, gems FROM clan_chest_claims WHERE user_id = ? AND day = ?", user, Date.valueOf(day)) {
            ClanChestReward(it.getInt(1), it.getInt(2))
        }.singleOrNull()?.let { return base.copy(state = ClanChestState.CLAIMED, reward = it) }
        val state = when {
            !ClanPerks.forLevel(member.level).chestUnlocked -> ClanChestState.LOCKED
            played.size < required -> ClanChestState.PROGRESS
            user !in played -> ClanChestState.NOT_PLAYED
            !member.joinedAt.isBefore(day.atStartOfDay(DAILY_CHECK_IN_ZONE).toInstant()) -> ClanChestState.NEW_MEMBER
            else -> ClanChestState.READY
        }
        return base.copy(state = state)
    }

    /** Opens today's chest once; returns the reward and the balances after it. */
    fun claim(playerId: String, now: Long): Triple<ClanChestReward, Int, Int> {
        val user = UUID.fromString(playerId)
        rows("SELECT pg_advisory_xact_lock(hashtext(?))", "clan-chest:$playerId") { }
        val member = membership(user) ?: throw AdminException(409, "CLAN_REQUIRED", "Join a clan first.")
        val day = dailyCheckInDate(Instant.ofEpochMilli(now))
        val view = chest(user, member, day)
        if (view.state != ClanChestState.READY) throw AdminException(409, "CLAN_CHEST_${view.state.name}", "The clan chest cannot be opened.")
        val reward = ClanChestRules.reward(ClanPerks.forLevel(member.level), playerId, member.clanId.toString(), day)
        update(
            "INSERT INTO clan_chest_claims(user_id, day, clan_id, clan_level, gold, gems, created_at) VALUES (?,?,?,?,?,?,?)",
            user, Date.valueOf(day), member.clanId, member.level, reward.gold, reward.gems, Timestamp(now)
        )
        update("INSERT INTO player_stats(user_id, updated_at) VALUES (?, CURRENT_TIMESTAMP) ON CONFLICT(user_id) DO NOTHING", user)
        val (gold, gems) = rows(
            "UPDATE player_stats SET gold = gold + ?, gems = gems + ?, updated_at = ? WHERE user_id = ? RETURNING gold, gems",
            reward.gold, reward.gems, Timestamp(now), user
        ) { it.getInt(1) to it.getInt(2) }.single()
        update(
            """INSERT INTO wallet_transactions(id, user_id, source_type, source_id, gold_delta, gems_delta, xp_delta, play_credit_delta, created_at)
               VALUES (?, ?, 'CLAN_CHEST', ?, ?, ?, 0, 0, ?)""",
            UUID.randomUUID(), user, day.toString(), reward.gold, reward.gems, Timestamp(now)
        )
        return Triple(reward, gold, gems)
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

class PostgresClanPerksRepository(private val source: DataSource) {
    internal suspend fun <T> transaction(block: (Connection) -> T): T = withContext(Dispatchers.IO) {
        source.connection.use { c ->
            c.autoCommit = false
            try { block(c).also { c.commit() } } catch (error: Throwable) { c.rollback(); throw error }
        }
    }
}

/** Player side of the clan perks (ADR 0004). */
class ClanPerksService(
    private val repository: PostgresClanPerksRepository?,
    private val newIntentAllowed: () -> Boolean = { true },
    private val nowMillis: () -> Long = System::currentTimeMillis
) {
    private suspend fun <T> storage(block: (Connection) -> T): T = try {
        (repository ?: unavailable()).transaction(block)
    } catch (error: CancellationException) { throw error } catch (error: SQLException) {
        System.err.println("Clan perks storage failed: SQLState=${error.sqlState} ${error.message?.take(300)}")
        unavailable()
    }

    suspend fun perks(playerId: String): ClanPerksResponse {
        val now = nowMillis()
        return storage { JdbcClanPerksStore(it).perks(playerId, now) } ?: throw AdminException(404, "CLAN_REQUIRED", "Join a clan first.")
    }

    suspend fun claimChest(playerId: String): ClanChestClaimResponse {
        if (!newIntentAllowed()) throw AdminException(503, "MAINTENANCE", "The clan chest is paused for maintenance.")
        val now = nowMillis()
        return storage { c ->
            val store = JdbcClanPerksStore(c)
            val (reward, gold, gems) = store.claim(playerId, now)
            ClanChestClaimResponse(reward, gold, gems, checkNotNull(store.perks(playerId, now)))
        }
    }

    private fun unavailable(): Nothing = throw AdminException(503, "STORAGE_UNAVAILABLE", "Clan perks storage is unavailable.")
}
