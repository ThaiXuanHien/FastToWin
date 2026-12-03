package com.hienthai.fastowin.server

import com.hienthai.fastowin.protocol.CosmeticType
import com.hienthai.fastowin.server.admin.PostgresAdminRepository
import com.hienthai.fastowin.server.titles.StoredTitle
import com.hienthai.fastowin.server.titles.grantTitle
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.test.runTest
import org.flywaydb.core.Flyway
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PostgresManagedTitleTest {
    @Test
    fun `a managed title is hidden until granted, granted once and then equippable`() = runTest {
        val url = System.getenv("TEST_DATABASE_URL") ?: return@runTest
        dataSource(url).use { dataSource ->
            Flyway.configure().dataSource(dataSource).locations("classpath:db/migration").load().migrate()
            val player = PostgresGuestIdentityRepository(dataSource).resolveGuest("Managed title", null, 1_000L)
            val userId = UUID.fromString(player.playerId)
            val titleId = "title_test_${UUID.randomUUID().toString().take(8)}"
            val profiles = PostgresPlayerProfileRepository(dataSource)
            val admin = PostgresAdminRepository(dataSource)
            try {
                admin.transaction { saveManagedTitle(StoredTitle(titleId, "Ông Già Noel", "Santa", 1)) }
                admin.transaction { saveManagedTitle(StoredTitle(titleId, "Tuần Lộc", "Reindeer", 2)) }
                assertEquals(StoredTitle(titleId, "Tuần Lộc", "Reindeer", 2),
                    PostgresAdminRepository(dataSource).managedTitleDefinitions().single { it.id == titleId })

                assertNull(profiles.findByPlayerId(player.playerId)!!.progression.cosmetics.firstOrNull { it.id == titleId })
                assertFalse(profiles.equipCosmetics(player.playerId, "frame_default", titleId))

                // Granting runs inside the caller's transaction; a retry does not grant twice.
                val grants = dataSource.connection.use { connection ->
                    connection.autoCommit = false
                    val first = connection.grantTitle(userId, titleId)
                    val second = connection.grantTitle(userId, titleId)
                    connection.commit()
                    first to second
                }
                assertEquals(true to false, grants)
                // A rolled-back caller leaves nothing behind.
                dataSource.connection.use { connection ->
                    connection.autoCommit = false
                    assertTrue(connection.grantTitle(userId, "title_godspeed"))
                    connection.rollback()
                }
                assertFailsWith<IllegalArgumentException> {
                    dataSource.connection.use { it.grantTitle(userId, "title_missing_event") }
                }

                val owned = profiles.findByPlayerId(player.playerId)!!.progression.cosmetics.single { it.id == titleId }
                assertEquals(CosmeticType.TITLE, owned.type)
                assertTrue(owned.unlocked)
                assertEquals("Tuần Lộc", owned.name)
                assertNull(owned.nameKey)
                assertFalse(profiles.findByPlayerId(player.playerId)!!.progression.cosmetics.single { it.id == "title_godspeed" }.unlocked)
                assertTrue(profiles.equipCosmetics(player.playerId, "frame_default", titleId))
                assertTrue(profiles.findByPlayerId(player.playerId)!!.progression.cosmetics.single { it.id == titleId }.equipped)
                dataSource.connection.use { connection ->
                    connection.prepareStatement("SELECT COUNT(*) FROM player_cosmetics WHERE user_id = ? AND cosmetic_id = ?").use {
                        it.setObject(1, userId); it.setString(2, titleId)
                        it.executeQuery().use { rows -> rows.next(); assertEquals(1, rows.getInt(1)) }
                    }
                }
            } finally {
                dataSource.connection.use { connection ->
                    connection.prepareStatement("DELETE FROM users WHERE id = ?").use { it.setObject(1, userId); it.executeUpdate() }
                    connection.prepareStatement("DELETE FROM managed_titles WHERE id = ?").use { it.setString(1, titleId); it.executeUpdate() }
                }
            }
        }
    }

    @Test
    fun `the database rejects malformed managed titles`() = runTest {
        val url = System.getenv("TEST_DATABASE_URL") ?: return@runTest
        dataSource(url).use { dataSource ->
            Flyway.configure().dataSource(dataSource).locations("classpath:db/migration").load().migrate()
            dataSource.connection.use { connection ->
                for (sql in listOf(
                    "INSERT INTO managed_titles(id, name_vi, name_en, version) VALUES ('frame_x', 'A', 'B', 1)",
                    "INSERT INTO managed_titles(id, name_vi, name_en, version) VALUES ('title_x', ' ', 'B', 1)",
                    "INSERT INTO managed_titles(id, name_vi, name_en, version) VALUES ('title_x', 'A', 'B', 0)"
                )) {
                    assertFailsWith<java.sql.SQLException> { connection.createStatement().use { it.executeUpdate(sql) } }
                }
            }
        }
    }
}

private fun dataSource(url: String) = HikariDataSource(HikariConfig().apply {
    jdbcUrl = url
    username = System.getenv("TEST_DATABASE_USER") ?: "fasttowin"
    password = System.getenv("TEST_DATABASE_PASSWORD") ?: "fasttowin"
    maximumPoolSize = 2
})
