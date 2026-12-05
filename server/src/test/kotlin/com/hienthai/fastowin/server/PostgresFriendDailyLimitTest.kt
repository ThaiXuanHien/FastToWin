package com.hienthai.fastowin.server

import com.hienthai.fastowin.protocol.MatchHistoryOutcome
import com.hienthai.fastowin.protocol.MatchType
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.test.runTest
import org.flywaydb.core.Flyway
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** #197: daily cap on new friend requests, mutual requests, and the latest result per recent opponent. */
class PostgresFriendDailyLimitTest {
    @Test
    fun `daily cap counts only sent requests and survives cancelling`() = runTest {
        database { dataSource ->
            val auth = AuthenticationService(PostgresAuthRepository(dataSource), PasswordHasher(iterations = 1_000), nowMillis = { NOW })
            suspend fun register(name: String) = assertIs<AuthResult.Success>(auth.register("$name-${UUID.randomUUID()}@example.com", PASSWORD, name, "android")).session.userId
            val sender = register("Sender")
            val others = List(4) { register("Other$it") }
            val codes = codes(dataSource)
            val friends = PostgresFriendRepository(dataSource, dailyRequestLimit = 2)

            assertIs<FriendRequestResult.Success>(friends.sendRequest(sender, codes.getValue(others[0]), NOW))
            // Refused requests (already sent) do not use up the cap.
            assertIs<FriendRequestResult.AlreadyExists>(friends.sendRequest(sender, codes.getValue(others[0]), NOW))
            val second = friends.load(sender).outgoingRequests
            assertEquals(1, second.size)
            // Sending then cancelling still counts, so the cap cannot be reset.
            assertIs<FriendRequestResult.Success>(friends.sendRequest(sender, codes.getValue(others[1]), NOW))
            friends.load(sender).outgoingRequests.forEach { friends.cancelRequest(sender, it.requestId) }
            val limited = assertIs<FriendRequestResult.DailyLimitReached>(friends.sendRequest(sender, codes.getValue(others[2]), NOW))
            assertEquals(2, limited.limit)
            assertEquals(0, friends.load(sender).outgoingRequests.size, "a refused request leaves nothing behind")
            // Accepting someone else's request is not limited.
            assertIs<FriendRequestResult.Success>(friends.sendRequest(others[3], codes.getValue(sender), NOW))
            val incoming = friends.load(sender).incomingRequests.single()
            assertIs<FriendRequestResult.IncomingPending>(friends.sendRequest(sender, codes.getValue(others[3]), NOW)).also {
                assertEquals(incoming.requestId, it.requestId)
                assertEquals(others[3], it.requesterId)
            }
            // A new Vietnam day resets the cap (00:00 UTC+7 = 17:00 UTC the day before).
            assertIs<FriendRequestResult.Success>(friends.sendRequest(sender, codes.getValue(others[2]), NOW + DAY))
        }
    }

    @Test
    fun `recent opponents carry the latest result and match type`() = runTest {
        database { dataSource ->
            val auth = AuthenticationService(PostgresAuthRepository(dataSource), PasswordHasher(iterations = 1_000), nowMillis = { NOW })
            suspend fun register(name: String) = assertIs<AuthResult.Success>(auth.register("$name-${UUID.randomUUID()}@example.com", PASSWORD, name, "android")).session.userId
            val me = register("Me")
            val rival = register("Rival")
            fun match(endedAt: String, type: MatchType, mine: String, theirs: String) {
                val id = UUID.randomUUID()
                dataSource.connection.use { c ->
                    c.createStatement().use { s ->
                        s.execute("INSERT INTO matches(id,room_name,game_mode,started_at,ended_at,match_type) VALUES ('$id','R','ORDER','$endedAt','$endedAt','${type.name}')")
                        s.execute("INSERT INTO match_players(match_id,user_id,display_name,score,outcome) VALUES ('$id','$me','Me',10,'$mine'),('$id','$rival','Rival',5,'$theirs')")
                    }
                }
            }
            match("2026-12-01T10:00:00Z", MatchType.RANKED, "LOSS", "WIN")
            match("2026-12-04T10:00:00Z", MatchType.CASUAL, "WIN", "LOSS")
            val recent = PostgresFriendRepository(dataSource).load(me).recentPlayers.single { it.userId == rival }
            assertEquals(2, recent.matchesPlayed)
            assertEquals(MatchHistoryOutcome.WIN, recent.lastOutcome)
            assertEquals(MatchType.CASUAL, recent.lastMatchType)
            assertEquals(java.time.Instant.parse("2026-12-04T10:00:00Z").toEpochMilli(), recent.lastPlayedAtEpochMillis)
        }
    }

    private fun codes(dataSource: HikariDataSource): Map<String, String> = dataSource.connection.use { c ->
        c.createStatement().use { s -> s.executeQuery("SELECT user_id, player_code FROM profiles").use { r ->
            buildMap { while (r.next()) put(r.getObject(1, UUID::class.java).toString(), r.getString(2)) }
        } }
    }

    private suspend fun database(block: suspend (HikariDataSource) -> Unit) {
        val url = System.getenv("TEST_DATABASE_URL") ?: return
        val schema = "friend_limit_" + UUID.randomUUID().toString().replace("-", "")
        fun source(url: String) = HikariDataSource(HikariConfig().apply {
            jdbcUrl = url; username = System.getenv("TEST_DATABASE_USER") ?: "fasttowin"
            password = System.getenv("TEST_DATABASE_PASSWORD") ?: "fasttowin"; maximumPoolSize = 3
        })
        source(url).use { owner ->
            owner.connection.use { it.createStatement().use { s -> s.execute("CREATE SCHEMA $schema") } }
            try {
                source(url.substringBefore('?') + "?currentSchema=$schema").use { dataSource ->
                    Flyway.configure().dataSource(dataSource).locations("classpath:db/migration").load().migrate()
                    block(dataSource)
                }
            } finally { owner.connection.use { it.createStatement().use { s -> s.execute("DROP SCHEMA $schema CASCADE") } } }
        }
    }

    private companion object {
        const val NOW = 1_780_000_000_000L
        const val DAY = 86_400_000L
        const val PASSWORD = "CorrectHorse1!"
    }
}
