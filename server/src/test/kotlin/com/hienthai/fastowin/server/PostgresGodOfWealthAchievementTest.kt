package com.hienthai.fastowin.server

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.test.runTest
import org.flywaydb.core.Flyway
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** #193: "Thần Tài" unlocks from lifetime earned Gold and grants its frame and title exactly once. */
class PostgresGodOfWealthAchievementTest {
    @Test
    fun `lifetime earned gold unlocks the god of wealth frame and title once`() = runTest {
        val url = System.getenv("TEST_DATABASE_URL") ?: return@runTest
        HikariDataSource(HikariConfig().apply {
            jdbcUrl = url
            username = System.getenv("TEST_DATABASE_USER") ?: "fasttowin"
            password = System.getenv("TEST_DATABASE_PASSWORD") ?: "fasttowin"
            maximumPoolSize = 2
        }).use { dataSource ->
            Flyway.configure().dataSource(dataSource).locations("classpath:db/migration").load().migrate()
            val player = PostgresGuestIdentityRepository(dataSource).resolveGuest("God of wealth", null, 1_000L)
            val userId = UUID.fromString(player.playerId)
            try {
                dataSource.connection.use { connection ->
                    connection.prepareStatement(
                        """
                        INSERT INTO player_stats (user_id, lifetime_earned_gold, updated_at)
                        VALUES (?, 99999, CURRENT_TIMESTAMP)
                        ON CONFLICT (user_id) DO UPDATE SET lifetime_earned_gold = 99999
                        """.trimIndent()
                    ).use { it.setObject(1, userId); it.executeUpdate() }
                    assertEquals(99_999, achievementProgress(connection, userId).getValue(GOLD_EARNED_ACHIEVEMENT))
                    assertEquals(emptyList(), completedAchievementCodes(achievementProgress(connection, userId), PROGRESSION_ACHIEVEMENT_CODES).filter { it == GOLD_EARNED_ACHIEVEMENT })

                    connection.prepareStatement("UPDATE player_stats SET lifetime_earned_gold = 250000 WHERE user_id = ?")
                        .use { it.setObject(1, userId); it.executeUpdate() }
                    val progress = achievementProgress(connection, userId)
                    assertEquals(100_000, progress.getValue(GOLD_EARNED_ACHIEVEMENT))
                    connection.autoCommit = false
                    val first = grantNewAchievements(connection, userId, completedAchievementCodes(progress, PROGRESSION_ACHIEVEMENT_CODES), Instant.now(), null)
                    val second = grantNewAchievements(connection, userId, completedAchievementCodes(progress, PROGRESSION_ACHIEVEMENT_CODES), Instant.now(), null)
                    connection.commit()
                    assertTrue(GOLD_EARNED_ACHIEVEMENT in first)
                    assertTrue(GOLD_EARNED_ACHIEVEMENT !in second)

                    val cosmetics = connection.prepareStatement(
                        "SELECT cosmetic_id, cosmetic_type FROM player_cosmetics WHERE user_id = ? AND cosmetic_id LIKE '%god_of_wealth' ORDER BY cosmetic_id"
                    ).use { statement ->
                        statement.setObject(1, userId)
                        statement.executeQuery().use { rows -> buildList { while (rows.next()) add(rows.getString(1) to rows.getString(2)) } }
                    }
                    assertEquals(listOf("frame_god_of_wealth" to "FRAME", "title_god_of_wealth" to "TITLE"), cosmetics)
                    val receipts = connection.prepareStatement(
                        "SELECT COUNT(*), SUM(gold_delta), SUM(gems_delta) FROM wallet_transactions WHERE user_id = ? AND source_type = 'ACHIEVEMENT' AND source_id = ?"
                    ).use { statement ->
                        statement.setObject(1, userId)
                        statement.setString(2, GOLD_EARNED_ACHIEVEMENT)
                        statement.executeQuery().use { rows -> rows.next(); Triple(rows.getInt(1), rows.getInt(2), rows.getInt(3)) }
                    }
                    assertEquals(Triple(1, 1_000, 3), receipts)
                }
            } finally {
                dataSource.connection.use { connection ->
                    connection.prepareStatement("DELETE FROM users WHERE id = ?").use { it.setObject(1, userId); it.executeUpdate() }
                }
            }
        }
    }
}
