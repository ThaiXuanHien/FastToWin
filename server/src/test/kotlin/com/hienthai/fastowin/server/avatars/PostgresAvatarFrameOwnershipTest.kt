package com.hienthai.fastowin.server.avatars

import com.hienthai.fastowin.protocol.CosmeticType
import com.hienthai.fastowin.server.PostgresGuestIdentityRepository
import com.hienthai.fastowin.server.PostgresPlayerProfileRepository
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

class PostgresAvatarFrameOwnershipTest {
    @Test
    fun `backfill migration skips exactly the built-in frames`() {
        val excluded = Regex("NOT IN \\(([^)]*)\\)").find(backfillSql())!!.groupValues[1]
            .let { Regex("'(frame_[a-z0-9_]+)'").findAll(it).map { match -> match.groupValues[1] }.toSet() }
        // Built-in frames added after V94 had no wearers yet, so V94 never needed to skip them.
        assertEquals(builtInAvatarFrames.keys - setOf("frame_god_of_wealth"), excluded)
    }

    @Test
    fun `admin frames are unlocked only by an owned receipt and granting is idempotent`() = runTest {
        val url = System.getenv("TEST_DATABASE_URL") ?: return@runTest
        HikariDataSource(HikariConfig().apply {
            jdbcUrl = url
            username = System.getenv("TEST_DATABASE_USER") ?: "fasttowin"
            password = System.getenv("TEST_DATABASE_PASSWORD") ?: "fasttowin"
            maximumPoolSize = 2
        }).use { dataSource ->
            Flyway.configure().dataSource(dataSource).locations("classpath:db/migration").load().migrate()
            val identities = PostgresGuestIdentityRepository(dataSource)
            val owner = identities.resolveGuest("Frame owner", null, 1_000L)
            val stranger = identities.resolveGuest("Frame stranger", null, 1_000L)
            val ownerId = UUID.fromString(owner.playerId)
            val strangerId = UUID.fromString(stranger.playerId)
            val frameId = "frame_t" + UUID.randomUUID().toString().replace("-", "").take(20)
            try {
                dataSource.connection.use { connection ->
                    connection.prepareStatement(
                        "INSERT INTO avatar_frames(id, name_vi, name_en, version) VALUES (?, 'Khung thử', 'Test frame', 1)"
                    ).use { it.setString(1, frameId); it.executeUpdate() }
                    // The stranger wears the admin frame without owning it (state before this fix).
                    connection.prepareStatement(
                        """
                        INSERT INTO player_stats (user_id, equipped_frame_id, updated_at) VALUES (?, ?, CURRENT_TIMESTAMP)
                        ON CONFLICT (user_id) DO UPDATE SET equipped_frame_id = EXCLUDED.equipped_frame_id
                        """.trimIndent()
                    ).use { statement ->
                        statement.setObject(1, strangerId)
                        statement.setString(2, frameId)
                        statement.executeUpdate()
                    }

                    connection.autoCommit = false
                    assertTrue(connection.grantAvatarFrame(ownerId, frameId, 2_000L))
                    assertFalse(connection.grantAvatarFrame(ownerId, frameId, 3_000L))
                    assertFailsWith<IllegalArgumentException> { connection.grantAvatarFrame(ownerId, "frame_missing_xyz") }
                    assertFailsWith<IllegalArgumentException> { connection.grantAvatarFrame(ownerId, "frame_gold") }
                    // Receipt-backed catalog frames are grantable too (e.g. as an event reward).
                    connection.grantAvatarFrame(ownerId, com.hienthai.fastowin.protocol.FRAME_CATALOG.first().id, 2_000L)
                    connection.commit()
                    connection.autoCommit = true
                    connection.prepareStatement(
                        "SELECT COUNT(*), MIN(cosmetic_type) FROM player_cosmetics WHERE user_id = ? AND cosmetic_id = ?"
                    ).use { statement ->
                        statement.setObject(1, ownerId)
                        statement.setString(2, frameId)
                        statement.executeQuery().use { rows ->
                            rows.next()
                            assertEquals(1, rows.getInt(1))
                            assertEquals("FRAME", rows.getString(2))
                        }
                    }
                }

                val profiles = PostgresPlayerProfileRepository(dataSource)
                val strangerCosmetics = profiles.findByPlayerId(stranger.playerId)!!.progression.cosmetics
                assertNull(strangerCosmetics.firstOrNull { it.id == frameId && it.unlocked })
                assertEquals("frame_default", strangerCosmetics.single { it.type == CosmeticType.FRAME && it.equipped }.id)
                assertFalse(profiles.equipCosmetics(stranger.playerId, frameId, "title_rookie"))

                // Re-running the V94 backfill keeps the frame for whoever is wearing it.
                dataSource.connection.use { connection ->
                    connection.createStatement().use { it.execute(backfillSql()) }
                }
                val backfilled = profiles.findByPlayerId(stranger.playerId)!!.progression.cosmetics
                    .single { it.type == CosmeticType.FRAME && it.id == frameId }
                assertTrue(backfilled.unlocked)
                assertTrue(backfilled.equipped)
                dataSource.connection.use { connection ->
                    connection.prepareStatement("DELETE FROM player_cosmetics WHERE user_id = ? AND cosmetic_id = ?").use {
                        it.setObject(1, strangerId); it.setString(2, frameId); it.executeUpdate()
                    }
                }

                val ownerFrame = profiles.findByPlayerId(owner.playerId)!!.progression.cosmetics
                    .single { it.type == CosmeticType.FRAME && it.id == frameId }
                assertTrue(ownerFrame.unlocked)
                assertTrue(profiles.equipCosmetics(owner.playerId, frameId, "title_rookie"))
                assertTrue(
                    profiles.findByPlayerId(owner.playerId)!!.progression.cosmetics
                        .single { it.type == CosmeticType.FRAME && it.id == frameId }.equipped
                )
            } finally {
                dataSource.connection.use { connection ->
                    connection.prepareStatement("DELETE FROM users WHERE id IN (?, ?)").use { statement ->
                        statement.setObject(1, ownerId)
                        statement.setObject(2, strangerId)
                        statement.executeUpdate()
                    }
                    connection.prepareStatement("DELETE FROM avatar_frames WHERE id = ?").use {
                        it.setString(1, frameId); it.executeUpdate()
                    }
                }
            }
        }
    }

    private fun backfillSql() = javaClass.getResource("/db/migration/V94__avatar_frame_ownership.sql")!!.readText()
}
