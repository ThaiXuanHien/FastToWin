package com.hienthai.fastowin.server.referrals

import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.protocol.AuthSessionResponse
import com.hienthai.fastowin.protocol.MatchType
import com.hienthai.fastowin.protocol.ProtocolGameMode
import com.hienthai.fastowin.protocol.ReferralErrorCodes
import com.hienthai.fastowin.protocol.ReferralInviteStatus
import com.hienthai.fastowin.server.AccountActionResult
import com.hienthai.fastowin.server.AuthResult
import com.hienthai.fastowin.server.AuthenticationService
import com.hienthai.fastowin.server.CompletedMatch
import com.hienthai.fastowin.server.CompletedMatchPlayer
import com.hienthai.fastowin.server.MatchOutcome
import com.hienthai.fastowin.server.MatchSelectionEvent
import com.hienthai.fastowin.server.PasswordHasher
import com.hienthai.fastowin.server.PostgresAuthRepository
import com.hienthai.fastowin.server.PostgresFriendRepository
import com.hienthai.fastowin.server.PostgresMatchResultRepository
import com.hienthai.fastowin.server.SelectionResult
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.test.runTest
import org.flywaydb.core.Flyway
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID
import javax.sql.DataSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PostgresReferralTest {
    @Test
    fun `invite code befriends, counts three independent matches and pays both sides once after verification`() = runTest {
        withSchema { database ->
            var now = Instant.parse("2026-12-10T03:00:00Z").toEpochMilli()
            val auth = AuthenticationService(PostgresAuthRepository(database), PasswordHasher(iterations = 1_000), { now })
            val referrals = ReferralService(PostgresReferralRepository(database), nowMillis = { now })
            auth.onEmailVerified(referrals::onEmailVerified)
            val matches = PostgresMatchResultRepository(database)
            val friends = PostgresFriendRepository(database)

            suspend fun account(name: String): AuthSessionResponse =
                assertIs<AuthResult.Success>(auth.register("$name-${UUID.randomUUID()}@example.test", PASSWORD, name, "android")).session

            suspend fun verify(session: AuthSessionResponse) {
                val issued = assertIs<AccountActionResult.Success>(auth.requestEmailVerification(session.accessToken))
                assertIs<AccountActionResult.Success>(
                    auth.confirmEmailVerification(session.accessToken, checkNotNull(issued.emailVerificationCode))
                )
            }

            val inviter = account("Inviter")
            val stranger = account("Stranger")
            val sibling = account("Sibling")
            // The inviter and the other players joined earlier than the new player.
            database.backdate(inviter.userId, now - 30 * DAY)
            database.backdate(stranger.userId, now - 30 * DAY)
            now += 1_000
            val invitee = account("Invitee")
            database.backdate(sibling.userId, now - DAY)
            val code = referrals.summary(inviter.userId).code

            suspend fun rejected(code: String, block: suspend () -> Unit) {
                assertEquals(code, assertFailsWith<ReferralException> { block() }.code)
            }
            rejected(ReferralErrorCodes.INVALID_CODE) { referrals.claim(invitee.userId, "NOPE!") }
            rejected(ReferralErrorCodes.INVALID_CODE) { referrals.claim(invitee.userId, "ZZZZZZZZZZ") }
            rejected(ReferralErrorCodes.SELF) { referrals.claim(invitee.userId, referrals.summary(invitee.userId).code) }
            // Older accounts cannot be "invited" by a newer one, and the inviter's own window is over.
            rejected(ReferralErrorCodes.WINDOW_EXPIRED) { referrals.claim(inviter.userId, referrals.summary(invitee.userId).code) }

            // The public invite page shows only the inviter's display name.
            assertEquals("Inviter", referrals.invitePreview(code.lowercase()).inviterName)
            assertEquals(404, assertFailsWith<ReferralException> { referrals.invitePreview("ZZZZZZZZZZ") }.status)
            assertEquals(404, assertFailsWith<ReferralException> { referrals.invitePreview("bad!") }.status)

            assertNotNull(referrals.summary(invitee.userId).claimOpenUntilEpochMillis)
            val claimed = referrals.claim(invitee.userId, " ${code.lowercase()} ")
            assertEquals("Inviter", claimed.inviterName)
            assertEquals("frame_default", claimed.inviterFrameId)
            assertEquals("Inviter", claimed.summary.invitedBy?.inviterName)
            assertNull(claimed.summary.claimOpenUntilEpochMillis)
            assertTrue(friends.areFriends(inviter.userId, invitee.userId))
            rejected(ReferralErrorCodes.ALREADY_SET) { referrals.claim(invitee.userId, code) }

            // The sibling is a second invitee of the same inviter: their matches together do not count.
            referrals.claim(sibling.userId, code)

            fun match(vararg opponents: String, left: Boolean = false, played: Boolean = true,
                      type: MatchType = MatchType.CASUAL, tournament: Boolean = false): CompletedMatch {
                now += 60_000
                return CompletedMatch(
                    matchId = UUID.randomUUID().toString(),
                    roomName = "Referral test",
                    gameMode = ProtocolGameMode.ORDER,
                    startedAtMillis = now - 30_000,
                    endedAtMillis = now,
                    winnerPlayerId = opponents.first(),
                    players = opponents.map { CompletedMatchPlayer(it, "Opponent", 40, MatchOutcome.WIN) } +
                        CompletedMatchPlayer(invitee.userId, "Invitee", 10, MatchOutcome.LOSS, left),
                    events = if (played) listOf(
                        MatchSelectionEvent(invitee.userId, "r-${UUID.randomUUID()}", 1, 1, SelectionResult.ACCEPTED, now - 10_000, 1)
                    ) else emptyList(),
                    matchType = type,
                    tournamentMatch = tournament
                )
            }

            matches.save(match(inviter.userId))
            matches.save(match(inviter.userId, sibling.userId))
            matches.save(match(stranger.userId, left = true))
            matches.save(match(stranger.userId, played = false))
            matches.save(match(stranger.userId, tournament = true))
            assertEquals(0, referrals.summary(invitee.userId).invitedBy?.matches)

            val first = match(stranger.userId)
            matches.save(first)
            matches.save(first) // a retried save of the same match counts once
            matches.save(match(inviter.userId, stranger.userId, type = MatchType.RANKED))
            matches.save(match(stranger.userId))
            matches.save(match(stranger.userId)) // capped at three
            with(referrals.summary(inviter.userId).invitees.single { it.userId == invitee.userId }) {
                assertEquals(3, this.matches)
                assertEquals(ReferralInviteStatus.NEEDS_VERIFICATION, status)
            }
            assertEquals(0 to 0, database.wallet(invitee.userId))

            verify(inviter) // the inviter verifying changes nothing for the invitee
            verify(invitee)
            assertEquals(300, database.wallet(invitee.userId).first)
            assertEquals(500, database.wallet(inviter.userId).first)
            assertEquals(ReferralInviteStatus.REWARDED,
                referrals.summary(inviter.userId).invitees.single { it.userId == invitee.userId }.status)
            with(assertNotNull(referrals.summary(invitee.userId).invitedBy)) {
                assertTrue(rewarded)
                assertTrue(emailVerified)
            }
            assertEquals(1, referrals.summary(inviter.userId).rewardedThisMonth)
            assertEquals(listOf(TextKey.ReferralRewardGoldMessage.name), database.notificationKeys(invitee.userId))
            assertEquals(listOf(TextKey.ReferralRewardGoldMessage.name), database.notificationKeys(inviter.userId))

            // A later match after completion pays nothing more.
            matches.save(match(stranger.userId))
            assertEquals(300, database.wallet(invitee.userId).first)
            assertEquals(500, database.wallet(inviter.userId).first)
        }
    }

    @Test
    fun `claim window, blocks, monthly limit and admin rewards`() = runTest {
        withSchema { database ->
            var now = Instant.parse("2026-12-31T16:30:00Z").toEpochMilli()
            val auth = AuthenticationService(PostgresAuthRepository(database), PasswordHasher(iterations = 1_000), { now })
            val referrals = ReferralService(PostgresReferralRepository(database), nowMillis = { now })
            val friends = PostgresFriendRepository(database)
            suspend fun account(name: String) =
                assertIs<AuthResult.Success>(auth.register("$name-${UUID.randomUUID()}@example.test", PASSWORD, name, "ios")).session

            val inviter = account("Inviter")
            database.backdate(inviter.userId, now - 60 * DAY)
            val code = referrals.summary(inviter.userId).code

            val late = account("Late")
            database.backdate(late.userId, now - 8 * DAY)
            assertNull(referrals.summary(late.userId).claimOpenUntilEpochMillis)
            assertEquals(ReferralErrorCodes.WINDOW_EXPIRED,
                assertFailsWith<ReferralException> { referrals.claim(late.userId, code) }.code)

            val blocked = account("Blocked")
            friends.blockPlayer(inviter.userId, blocked.userId, now)
            assertEquals(ReferralErrorCodes.BLOCKED,
                assertFailsWith<ReferralException> { referrals.claim(blocked.userId, code) }.code)

            // A pending request from the inviter becomes a friendship.
            val pending = account("Pending")
            friends.sendRequest(inviter.userId, referrals.summary(pending.userId).code, now)
            referrals.claim(pending.userId, code)
            assertTrue(friends.areFriends(inviter.userId, pending.userId))

            database.execute("UPDATE referral_settings SET monthly_limit = 1, invitee_gems = 5")
            val first = account("First")
            val second = account("Second")
            listOf(first, second).forEach { player ->
                referrals.claim(player.userId, code)
                database.execute("UPDATE player_referrals SET qualifying_matches = 3 WHERE invitee_id = '${player.userId}'")
                database.execute("UPDATE users SET email_verified_at = now() WHERE id = '${player.userId}'")
                referrals.onEmailVerified(UUID.fromString(player.userId))
            }
            assertEquals(500 to 0, database.wallet(inviter.userId))
            assertEquals(300 to 5, database.wallet(second.userId))
            assertEquals(listOf(TextKey.ReferralRewardGoldGemsMessage.name), database.notificationKeys(second.userId))
            val statuses = referrals.summary(inviter.userId).invitees.associate { it.userId to it.status }
            assertEquals(ReferralInviteStatus.REWARDED, statuses[first.userId])
            assertEquals(ReferralInviteStatus.COMPLETED_WITHOUT_REWARD, statuses[second.userId])
            assertEquals(ReferralInviteStatus.PLAYING, statuses[pending.userId])

            // The limit follows the Vietnam calendar month (UTC+7): January starts at 17:00 UTC on 31 Dec.
            now = Instant.parse("2026-12-31T16:59:00Z").toEpochMilli()
            assertEquals(1, referrals.summary(inviter.userId).rewardedThisMonth)
            now = Instant.parse("2026-12-31T17:00:00Z").toEpochMilli()
            assertEquals(0, referrals.summary(inviter.userId).rewardedThisMonth)

            database.execute("UPDATE referral_settings SET enabled = FALSE")
            val disabled = account("Disabled")
            assertEquals(ReferralErrorCodes.DISABLED,
                assertFailsWith<ReferralException> { referrals.claim(disabled.userId, code) }.code)
            assertNull(referrals.summary(disabled.userId).claimOpenUntilEpochMillis)
            assertEquals(404, assertFailsWith<ReferralException> { referrals.invitePreview(code) }.status)
        }
    }

    private suspend fun withSchema(block: suspend (DataSource) -> Unit) {
        val url = System.getenv("TEST_DATABASE_URL") ?: return
        val schema = "referral_test_" + UUID.randomUUID().toString().replace("-", "")
        HikariDataSource(HikariConfig().apply {
            jdbcUrl = url
            username = System.getenv("TEST_DATABASE_USER") ?: "fasttowin"
            password = System.getenv("TEST_DATABASE_PASSWORD") ?: "fasttowin"
            maximumPoolSize = 4
        }).use { source ->
            val flyway = Flyway.configure().dataSource(source).schemas(schema).cleanDisabled(false).load()
            flyway.migrate()
            try {
                block(object : DataSource by source {
                    override fun getConnection() = source.connection.apply { this.schema = schema }
                })
            } finally {
                flyway.clean()
            }
        }
    }

    private fun DataSource.execute(sql: String) = connection.use { c -> c.createStatement().use { it.execute(sql) } }

    private fun DataSource.backdate(userId: String, createdAt: Long) = connection.use { c ->
        c.prepareStatement("UPDATE users SET created_at = ? WHERE id = ?").use { s ->
            s.setTimestamp(1, Timestamp(createdAt)); s.setObject(2, UUID.fromString(userId)); s.executeUpdate()
        }
    }

    private fun DataSource.wallet(userId: String): Pair<Int, Int> = connection.use { c ->
        c.prepareStatement(
            "SELECT COALESCE(SUM(gold_delta), 0), COALESCE(SUM(gems_delta), 0) FROM wallet_transactions WHERE user_id = ? AND source_type = 'REFERRAL'"
        ).use { s ->
            s.setObject(1, UUID.fromString(userId))
            s.executeQuery().use { r -> r.next(); r.getInt(1) to r.getInt(2) }
        }
    }

    private fun DataSource.notificationKeys(userId: String): List<String> = connection.use { c ->
        c.prepareStatement(
            "SELECT message_key FROM user_notifications WHERE user_id = ? AND notification_id LIKE 'referral:%'"
        ).use { s ->
            s.setObject(1, UUID.fromString(userId))
            s.executeQuery().use { r -> buildList { while (r.next()) add(r.getString(1)) } }
        }
    }

    private companion object {
        const val PASSWORD = "strong-password-123"
        const val DAY = 24L * 60 * 60 * 1_000
    }
}
