package com.hienthai.fastowin.server.admin

import com.hienthai.fastowin.protocol.FRAME_CATALOG
import com.hienthai.fastowin.protocol.ProtocolGameMode
import com.hienthai.fastowin.protocol.TITLE_CATALOG
import com.hienthai.fastowin.server.PlayerProgression
import com.hienthai.fastowin.server.legacyFallback
import java.sql.Connection
import java.sql.Timestamp
import java.util.UUID

/**
 * The "full" pack an Owner can give an internal test account. It only raises balances, level and
 * cosmetic ownership; it never invents match history, stats, achievements, check-ins or season data.
 */
object TestAccountPack {
    const val GOLD = 1_000_000
    const val GEMS = 100_000
    /** Comfortably above every mode unlock level. */
    const val LEVEL = 30
    val EXPERIENCE: Int = (1 until LEVEL).sumOf(PlayerProgression::experienceForNextLevel)
    const val WALLET_SOURCE = "ADMIN_TEST_PACK"

    /** Frames whose normal unlock comes from level, achievements or check-ins rather than a receipt. */
    val LEGACY_FRAMES = listOf("frame_bronze", "frame_silver", "frame_gold", "frame_perfect", "frame_persistent")
    /** Titles whose normal unlock comes from wins, achievements or check-in streaks. */
    val LEGACY_TITLES = listOf("title_champion", "title_speed", "title_diligent")

    val frames: List<String> get() = (LEGACY_FRAMES + FRAME_CATALOG.map { it.id }).distinct()
    val titles: List<String> get() = (LEGACY_TITLES + TITLE_CATALOG.map { it.id }).distinct()

    init { check(ProtocolGameMode.entries.all { it.unlockLevel <= LEVEL }) }
}

/** What one pack grant changed; deltas are what the wallet history records. */
data class TestPackGrant(val goldDelta: Int, val gemsDelta: Int, val xpDelta: Int, val cosmeticsAdded: Int)

/** SQL predicate that is true when [userColumn] is not an internal test account. */
fun notTestAccount(userColumn: String) =
    "NOT EXISTS (SELECT 1 FROM users test_u WHERE test_u.id = $userColumn AND test_u.is_test_account)"

/** SQL predicate for pseudonymous analytics rows: true unless [subjectColumn] links to a test account. */
fun notTestSubject(subjectColumn: String) =
    "NOT EXISTS (SELECT 1 FROM analytics_subject_links test_l JOIN users test_u ON test_u.id = test_l.user_id " +
        "WHERE test_l.subject_key = $subjectColumn AND test_u.is_test_account)"

/**
 * SQL predicate for admin statistics: true unless [userColumn] is an internal test account or a guest.
 * Guest play was retired; leftover guest accounts stay usable but never count in metrics or charts.
 */
fun countedInStatistics(userColumn: String) =
    "NOT EXISTS (SELECT 1 FROM users stat_u WHERE stat_u.id = $userColumn " +
        "AND (stat_u.is_test_account OR stat_u.account_type = 'GUEST'))"

/** [countedInStatistics] for pseudonymous analytics rows linked through [subjectColumn]. */
fun countedStatisticsSubject(subjectColumn: String) =
    "NOT EXISTS (SELECT 1 FROM analytics_subject_links stat_l JOIN users stat_u ON stat_u.id = stat_l.user_id " +
        "WHERE stat_l.subject_key = $subjectColumn AND (stat_u.is_test_account OR stat_u.account_type = 'GUEST'))"

internal fun Connection.setTestAccountFlag(id: String, enabled: Boolean): Boolean? {
    val userId = UUID.fromString(id)
    val previous = prepareStatement("SELECT is_test_account FROM users WHERE id=? AND status<>'DELETED' FOR UPDATE").use { s ->
        s.setObject(1, userId)
        s.executeQuery().use { if (it.next()) it.getBoolean(1) else null }
    } ?: return null
    if (previous != enabled) prepareStatement("UPDATE users SET is_test_account=?, updated_at=CURRENT_TIMESTAMP WHERE id=?").use { s ->
        s.setBoolean(1, enabled); s.setObject(2, userId); s.executeUpdate()
    }
    return previous
}

internal fun Connection.grantTestAccountPack(id: String, requestId: String, now: Long): TestPackGrant? {
    val userId = UUID.fromString(id)
    // Lock the identity first, matching wallet mutations and account deletion.
    val flagged = prepareStatement("SELECT is_test_account FROM users WHERE id=? AND status<>'DELETED' FOR UPDATE").use { s ->
        s.setObject(1, userId)
        s.executeQuery().use { if (it.next()) it.getBoolean(1) else null }
    } ?: missing()
    if (!flagged) throw AdminException(409, "NOT_TEST_ACCOUNT", legacyFallback("Chỉ cấp gói full cho tài khoản test nội bộ."))
    val replay = prepareStatement("SELECT 1 FROM wallet_transactions WHERE user_id=? AND source_type=? AND source_id=?").use { s ->
        s.setObject(1, userId); s.setString(2, TestAccountPack.WALLET_SOURCE); s.setString(3, requestId)
        s.executeQuery().use { it.next() }
    }
    if (replay) return null
    prepareStatement("INSERT INTO player_stats(user_id,updated_at) VALUES (?,CURRENT_TIMESTAMP) ON CONFLICT (user_id) DO NOTHING").use { s ->
        s.setObject(1, userId); s.executeUpdate()
    }
    val (gold, gems, xp) = prepareStatement("SELECT gold,gems,experience_points FROM player_stats WHERE user_id=? FOR UPDATE").use { s ->
        s.setObject(1, userId)
        s.executeQuery().use { check(it.next()); Triple(it.getInt(1), it.getInt(2), it.getInt(3)) }
    }
    val grant = TestPackGrant(
        goldDelta = maxOf(0, TestAccountPack.GOLD - gold),
        gemsDelta = maxOf(0, TestAccountPack.GEMS - gems),
        xpDelta = maxOf(0, TestAccountPack.EXPERIENCE - xp),
        cosmeticsAdded = 0
    )
    if (grant.goldDelta != 0 || grant.gemsDelta != 0 || grant.xpDelta != 0) {
        prepareStatement("""UPDATE player_stats SET gold=gold+?, gems=gems+?, experience_points=experience_points+?,
            updated_at=CURRENT_TIMESTAMP WHERE user_id=?""").use { s ->
            s.setInt(1, grant.goldDelta); s.setInt(2, grant.gemsDelta); s.setInt(3, grant.xpDelta); s.setObject(4, userId)
            check(s.executeUpdate() == 1)
        }
        prepareStatement("""INSERT INTO wallet_transactions(id,user_id,source_type,source_id,gold_delta,gems_delta,xp_delta,created_at)
            VALUES (?,?,?,?,?,?,?,?)""").use { s ->
            s.setObject(1, UUID.randomUUID()); s.setObject(2, userId); s.setString(3, TestAccountPack.WALLET_SOURCE)
            s.setString(4, requestId); s.setInt(5, grant.goldDelta); s.setInt(6, grant.gemsDelta); s.setInt(7, grant.xpDelta)
            s.setTimestamp(8, Timestamp(now)); s.executeUpdate()
        }
    }
    val added = prepareStatement("""INSERT INTO player_cosmetics(user_id,cosmetic_id,cosmetic_type,acquired_at)
        VALUES (?,?,?,?) ON CONFLICT (user_id,cosmetic_id) DO NOTHING""").use { s ->
        (TestAccountPack.frames.map { it to "FRAME" } + TestAccountPack.titles.map { it to "TITLE" }).forEach { (cosmetic, type) ->
            s.setObject(1, userId); s.setString(2, cosmetic); s.setString(3, type); s.setTimestamp(4, Timestamp(now)); s.addBatch()
        }
        s.executeBatch().sumOf { maxOf(it, 0) }
    }
    return grant.copy(cosmeticsAdded = added)
}
