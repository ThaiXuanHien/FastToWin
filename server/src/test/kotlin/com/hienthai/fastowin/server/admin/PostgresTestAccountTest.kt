package com.hienthai.fastowin.server.admin

import com.hienthai.fastowin.protocol.CosmeticType
import com.hienthai.fastowin.server.*
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.test.runTest
import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Assumptions.assumeTrue
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID
import kotlin.test.*

/** Internal test accounts: Owner controls, the full pack, and every read path that must exclude them. */
class PostgresTestAccountTest {
    @Test fun `only an owner with csrf flips the flag and grants the pack, audited once per change`() = runTest {
        database { source ->
            val service = service(source); service.bootstrapOwner("owner@example.com", PASSWORD); val owner = login(service)
            service.createAccount(owner.token, owner.response.csrfToken, ORIGIN, CreateAdminRequest("operator@example.com", PASSWORD, AdminRole.OPERATOR, "Ops", "operator"))
            val operator = login(service, "operator@example.com")
            val id = register(source, "tester@example.com")
            val enable = SetTestAccountRequest(true, "Owner QA on production", "flag-on")
            assertEquals(403, assertFailsWith<AdminException> { service.setTestAccount(operator.token, operator.response.csrfToken, ORIGIN, id, enable) }.status)
            assertEquals(403, assertFailsWith<AdminException> { service.setTestAccount(owner.token, "0".repeat(64), ORIGIN, id, enable) }.status)
            assertEquals(403, assertFailsWith<AdminException> { service.setTestAccount(owner.token, owner.response.csrfToken, "https://evil.example", id, enable) }.status)
            assertEquals(404, assertFailsWith<AdminException> { service.setTestAccount(owner.token, owner.response.csrfToken, ORIGIN, UUID.randomUUID().toString(), enable) }.status)
            val pack = GrantTestPackRequest("Full pack", "pack-1")
            assertEquals(409, assertFailsWith<AdminException> { service.grantTestPack(owner.token, owner.response.csrfToken, ORIGIN, id, pack) }.status)

            assertTrue(service.setTestAccount(owner.token, owner.response.csrfToken, ORIGIN, id, enable).testAccount)
            assertTrue(service.setTestAccount(owner.token, owner.response.csrfToken, ORIGIN, id, enable).testAccount)
            assertTrue(service.users(owner.token, id, PageRequest()).items.single().testAccount)
            assertEquals(403, assertFailsWith<AdminException> { service.grantTestPack(operator.token, operator.response.csrfToken, ORIGIN, id, pack) }.status)

            val granted = service.grantTestPack(owner.token, owner.response.csrfToken, ORIGIN, id, pack)
            assertEquals(TestAccountPack.GOLD, granted.gold); assertEquals(TestAccountPack.GEMS, granted.gems)
            assertEquals(TestAccountPack.LEVEL, granted.level)
            assertEquals(granted, service.grantTestPack(owner.token, owner.response.csrfToken, ORIGIN, id, pack), "A retried request applies once")
            val wallet = service.wallet(owner.token, id, false, PageRequest()).items.single()
            assertEquals(TestAccountPack.WALLET_SOURCE, wallet.sourceType); assertEquals("pack-1", wallet.sourceId)
            assertEquals(TestAccountPack.GOLD, wallet.goldDelta); assertEquals(TestAccountPack.EXPERIENCE, wallet.xpDelta)

            // Every frame and title is unlocked, without inventing any play history.
            val profile = assertNotNull(PostgresPlayerProfileRepository(source).findByPlayerId(id))
            val unlocked = profile.progression.cosmetics.filter { it.unlocked }
            for (frame in TestAccountPack.frames) assertTrue(unlocked.any { it.id == frame && it.type == CosmeticType.FRAME }, frame)
            for (title in TestAccountPack.titles) assertTrue(unlocked.any { it.id == title && it.type == CosmeticType.TITLE }, title)
            assertTrue(profile.progression.level >= com.hienthai.fastowin.protocol.ProtocolGameMode.entries.maxOf { it.unlockLevel })
            assertEquals(0, profile.statistics.totalMatches)
            for (table in listOf("matches", "match_players", "user_achievements", "daily_check_ins", "season_ratings", "season_reward_claims", "rating_history"))
                assertEquals(0L, count(source, "SELECT count(*) FROM $table"), table)

            assertFalse(service.setTestAccount(owner.token, owner.response.csrfToken, ORIGIN, id, enable.copy(enabled = false, requestId = "flag-off")).testAccount)
            val audit = service.audit(owner.token, PageRequest(pageSize = 100)).items
            assertEquals(listOf("testAccount=true", "testAccount=false"), audit.filter { it.action == "PLAYER_TEST_ACCOUNT" }.sortedBy { it.createdAtEpochMillis }.map { it.afterSummary })
            assertEquals(1, audit.count { it.action == "PLAYER_TEST_PACK" && it.targetId == id })
            assertFalse(audit.toString().contains("tester@example.com"))
        }
    }

    @Test fun `player overview and commerce exclude test accounts and matches they played`() = runTest {
        database { source ->
            val now = Instant.parse("2026-12-01T05:00:00Z").toEpochMilli()
            val service = AdminService(PostgresAdminRepository(source), AdminConfiguration(ORIGIN, false), PasswordHasher(1_000), { now })
            service.bootstrapOwner("owner@example.com", PASSWORD); val owner = login(service)
            val real = register(source, "real@example.com"); val other = register(source, "other@example.com"); val tester = register(source, "tester@example.com")
            flag(source, tester)
            sql(source, "UPDATE player_stats SET total_matches=2,wins=2,elo_rating=3000 WHERE user_id='$tester'")
            val testMatch = match(source, now - 1000, real, tester); match(source, now - 1000, real, other)
            sql(source, "INSERT INTO rewarded_ad_grants(id,user_id,provider,provider_transaction_id,matches_granted,verified_at) VALUES ('${UUID.randomUUID()}','$tester','ADMOB','t1',2,'${Timestamp(now - 1000)}')")
            for ((index, buyer) in listOf(real, tester).withIndex())
                sql(source, "INSERT INTO store_purchases(id,user_id,store,product_id,transaction_id,gems_granted,verified_at) VALUES ('${UUID.randomUUID()}','$buyer','GOOGLE_PLAY','gems','tx-$index',10,'${Timestamp(now - 1000)}')")
            val result = service.playerOverview(owner.token)
            assertEquals("2", result.totalPlayers); assertEquals("2", result.registeredPlayers); assertEquals("1", result.matchesToday)
            assertEquals("0", result.recordedWins); assertEquals(1000, result.maxElo)
            assertEquals("1", result.commerce?.iapPurchases); assertEquals("1", result.commerce?.iapBuyers); assertEquals("0", result.commerce?.rewardedAdViews)
            // The real player's own history still shows the match they played with the tester.
            assertTrue(service.matches(owner.token, real, PageRequest()).items.any { it.id == testMatch.toString() })
        }
    }

    @Test fun `public leaderboards and the season archive never rank a test account`() = runTest {
        database { source ->
            val real = register(source, "real@example.com"); val tester = register(source, "tester@example.com"); flag(source, tester)
            val now = Instant.parse("2026-12-01T05:00:00Z").toEpochMilli()
            val matchId = match(source, now - 10_000, real, tester)
            for ((user, elo) in listOf(real to 1200, tester to 2500)) {
                sql(source, "UPDATE player_stats SET total_matches=10,wins=5,elo_rating=$elo,lifetime_earned_gold=${elo * 10},lifetime_earned_gems=$elo WHERE user_id='$user'")
                sql(source, "INSERT INTO rating_history(match_id,user_id,rating_before,rating_after,rating_change,created_at) VALUES ('$matchId','$user',1000,$elo,${elo - 1000},now())")
            }
            // A season that has ended but is not archived yet, with both players placed.
            sql(source, "DELETE FROM seasons")
            val ended = UUID.randomUUID()
            sql(source, "INSERT INTO seasons(id,season_number,name,starts_at,ends_at,reward_description) VALUES ('$ended',1,'Ended','2026-08-01T00:00:00Z','2026-11-01T00:00:00Z','Rewards')")
            for ((user, rating) in listOf(real to 1300, tester to 2600))
                sql(source, "INSERT INTO season_ratings(season_id,user_id,rating,matches_played,placement_matches,updated_at) VALUES ('$ended','$user',$rating,10,5,now())")
            PostgresSeasonLifecycleRepository(source).maintain(now)
            assertEquals(listOf(real), ids(source, "SELECT user_id FROM season_leaderboard_archive WHERE season_id='$ended'"))
            val current = ids(source, "SELECT id FROM seasons WHERE closed_at IS NULL").single()
            // The board reads the database clock; keep the open season current whenever the test runs.
            sql(source, "UPDATE seasons SET starts_at=now()-interval '1 day',ends_at=now()+interval '30 days' WHERE id='$current'")
            for ((user, rating) in listOf(real to 1300, tester to 2600))
                sql(source, "INSERT INTO season_ratings(season_id,user_id,rating,matches_played,placement_matches,updated_at) VALUES ('$current','$user',$rating,10,5,now())")
            // Archive rows written before the flag was set are hidden on read as well.
            sql(source, "INSERT INTO season_leaderboard_archive(season_id,user_id,final_rank,display_name,player_code,rating,season_matches) VALUES ('$ended','$tester',2,'Tester','TESTER0001',2600,10)")

            for (viewer in listOf(real, tester)) {
                val board = PostgresLeaderboardRepository(source).load(viewer, 10)
                for ((name, entries) in mapOf("global" to board.topPlayers, "season" to board.seasonTopPlayers, "archive" to board.previousSeasonTopPlayers,
                    "gold" to board.topGoldPlayers, "gems" to board.topGemPlayers)) {
                    assertEquals(listOf(real), entries.map { it.userId }, name)
                    assertEquals(1, entries.single().rank, name)
                }
                if (viewer == tester) {
                    assertNull(board.currentPlayer); assertNull(board.seasonCurrentPlayer); assertNull(board.previousSeasonCurrentPlayer)
                    assertNull(board.currentGoldPlayer); assertNull(board.currentGemPlayer)
                }
            }
        }
    }

    @Test fun `clan boards, clan list and the friend board hide test accounts and test-only clans`() = runTest {
        database { source ->
            val real = register(source, "real@example.com"); val friend = register(source, "friend@example.com")
            val tester = register(source, "tester@example.com"); flag(source, tester)
            val tester2 = register(source, "tester2@example.com"); flag(source, tester2)
            sql(source, "UPDATE player_stats SET elo_rating=1200 WHERE user_id='$real'")
            sql(source, "UPDATE player_stats SET elo_rating=3000 WHERE user_id IN ('$tester','$tester2')")
            val testClan = clan(source, "Test Clan", 30, tester)
            val mixedClan = clan(source, "Mixed Clan", 2, real)
            sql(source, "INSERT INTO clan_members(clan_id,user_id,role,joined_at) VALUES ('$mixedClan','$tester2','MEMBER',CURRENT_TIMESTAMP)")
            for (other in listOf(friend, tester))
                sql(source, "INSERT INTO friendships(id,requester_id,addressee_id,status,created_at,updated_at) VALUES ('${UUID.randomUUID()}','$real','$other','ACCEPTED',now(),now())")

            val board = PostgresLeaderboardRepository(source).load(real, 10)
            for ((name, clans) in mapOf("level" to board.topLevelClans, "gold" to board.topGoldClans, "gems" to board.topGemClans)) {
                assertEquals(listOf(mixedClan.toString()), clans.map { it.clanId }, name)
                // The test member neither counts nor adds rating to a real clan.
                assertEquals(1, clans.single().memberCount, name); assertEquals(1200, clans.single().totalElo, name)
                assertEquals(1, clans.single().rank, name)
            }
            assertEquals(setOf(real, friend), board.friendPlayers.map { it.userId }.toSet())

            // The tester still sees themself among friends, but their test-only clan is not ranked.
            val testerBoard = PostgresLeaderboardRepository(source).load(tester, 10)
            assertTrue(testerBoard.friendPlayers.any { it.userId == tester })
            assertNull(testerBoard.currentLevelClan)

            val clans = PostgresClanRepository(source)
            assertEquals(listOf(mixedClan.toString()), clans.getClanList(50, 0, null).map { it.id })
            assertEquals(emptyList(), clans.getClanList(50, 0, "Test").map { it.id })
            assertEquals(listOf(mixedClan.toString()), clans.getClanList(50, 0, "Mixed").map { it.id })
            // The test owner can still open their own clan.
            assertEquals(testClan.toString(), clans.getClanByUserId(tester)?.id)
        }
    }

    @Test fun `test accounts play without a daily limit and never change a real player's quota accounting`() = runTest {
        database { source ->
            val repository = PostgresPlayQuotaRepository(source)
            val real = register(source, "real@example.com"); val tester = register(source, "tester@example.com"); flag(source, tester)
            val now = Instant.parse("2026-12-01T05:00:00Z").toEpochMilli()
            repeat(PlayQuotaRules.BASE_MATCHES + 5) {
                assertEquals(PlayQuotaConsumptionStatus.CONSUMED, repository.consumeMatch(setOf(tester), UUID.randomUUID().toString(), now).status)
            }
            assertEquals(PlayQuotaRules.BASE_MATCHES, repository.getSnapshot(tester, now).remainingMatches)
            assertTrue(repository.canPlay(setOf(tester), now).allowed)
            assertEquals(0L, count(source, "SELECT count(*) FROM play_quota_match_consumptions WHERE user_id='$tester'"))

            // A mixed private room charges only the real player, and an abandoned start refunds only them.
            val abandoned = UUID.randomUUID().toString()
            val prepared = repository.prepareMatch(setOf(real, tester), abandoned, now)
            assertEquals(PlayQuotaConsumptionStatus.CONSUMED, prepared.status)
            assertEquals(PlayQuotaRules.BASE_MATCHES - 1, prepared.quotas.getValue(real).remainingMatches)
            assertEquals(PlayQuotaRules.BASE_MATCHES, prepared.quotas.getValue(tester).remainingMatches)
            repository.releaseMatch(setOf(real, tester), abandoned, emptySet())
            assertEquals(PlayQuotaRules.BASE_MATCHES, repository.getSnapshot(real, now).remainingMatches)
            val started = UUID.randomUUID().toString()
            repository.prepareMatch(setOf(real, tester), started, now); repository.finalizeMatch(setOf(real, tester), started)
            assertEquals(PlayQuotaRules.BASE_MATCHES - 1, repository.getSnapshot(real, now).remainingMatches)

            repeat(PlayQuotaRules.BASE_MATCHES - 1) { repository.consumeMatch(setOf(real), UUID.randomUUID().toString(), now) }
            val exhausted = repository.prepareMatch(setOf(real, tester), UUID.randomUUID().toString(), now)
            assertEquals(PlayQuotaConsumptionStatus.EXHAUSTED, exhausted.status); assertEquals(setOf(real), exhausted.exhaustedUserIds)
            // Turning the flag off restores normal accounting from the next match on.
            sql(source, "UPDATE users SET is_test_account=FALSE WHERE id='$tester'")
            assertEquals(PlayQuotaRules.BASE_MATCHES, repository.getSnapshot(tester, now).remainingMatches)
            repository.consumeMatch(setOf(tester), UUID.randomUUID().toString(), now)
            assertEquals(PlayQuotaRules.BASE_MATCHES - 1, repository.getSnapshot(tester, now).remainingMatches)
        }
    }

    @Test fun `directory lookup reports the flag and fails closed to a real player`() = runTest {
        database { source ->
            val tester = register(source, "tester@example.com"); flag(source, tester)
            val real = register(source, "real@example.com")
            val directory = PostgresTestAccountDirectory(source)
            assertTrue(directory.isTestAccount(tester)); assertFalse(directory.isTestAccount(real))
            assertFalse(directory.isTestAccount("not-a-uuid")); assertFalse(directory.isTestAccount(UUID.randomUUID().toString()))
        }
    }

    private suspend fun register(source: HikariDataSource, email: String): String {
        val auth = AuthenticationService(PostgresAuthRepository(source), PasswordHasher(1_000))
        val id = assertIs<AuthResult.Success>(auth.register(email, PASSWORD, email.substringBefore('@'), "test")).session.userId
        sql(source, "INSERT INTO player_stats(user_id,updated_at) VALUES ('$id',now()) ON CONFLICT (user_id) DO NOTHING")
        return id
    }
    private fun flag(source: HikariDataSource, id: String) = sql(source, "UPDATE users SET is_test_account=TRUE WHERE id='$id'")
    private fun clan(source: HikariDataSource, name: String, level: Int, owner: String): UUID {
        val id = UUID.randomUUID()
        sql(source, "INSERT INTO clans(id,name,owner_id,level,created_at) VALUES ('$id','$name','$owner',$level,CURRENT_TIMESTAMP)")
        sql(source, "INSERT INTO clan_members(clan_id,user_id,role,joined_at) VALUES ('$id','$owner','LEADER',CURRENT_TIMESTAMP)")
        return id
    }
    private fun match(source: HikariDataSource, endedAt: Long, vararg players: String): UUID {
        val id = UUID.randomUUID()
        sql(source, "INSERT INTO matches(id,room_name,game_mode,started_at,ended_at) VALUES ('$id','Room','ORDER','${Timestamp(endedAt - 100)}','${Timestamp(endedAt)}')")
        for (player in players) sql(source, "INSERT INTO match_players(match_id,user_id,display_name,score,outcome) VALUES ('$id','$player','Player',10,'DRAW')")
        return id
    }
    private fun sql(source: HikariDataSource, query: String) { source.connection.use { it.createStatement().use { s -> s.execute(query) } } }
    private fun count(source: HikariDataSource, query: String) = source.connection.use { it.createStatement().use { s -> s.executeQuery(query).use { r -> r.next(); r.getLong(1) } } }
    private fun ids(source: HikariDataSource, query: String) = source.connection.use { it.createStatement().use { s ->
        s.executeQuery(query).use { r -> buildList { while (r.next()) add(r.getString(1)) } }
    } }
    private suspend fun database(block: suspend (HikariDataSource) -> Unit) {
        val url = System.getenv("TEST_DATABASE_URL")
        assumeTrue(!url.isNullOrBlank(), "TEST_DATABASE_URL absent: PostgreSQL coverage skipped")
        val schema = "test_accounts_${UUID.randomUUID().toString().replace("-", "")}"
        fun config() = HikariConfig().apply {
            jdbcUrl = url; username = System.getenv("TEST_DATABASE_USER") ?: "fasttowin"
            password = System.getenv("TEST_DATABASE_PASSWORD") ?: "fasttowin"; maximumPoolSize = 4
        }
        HikariDataSource(config()).use { setup ->
            setup.connection.use { it.createStatement().use { statement -> statement.execute("CREATE SCHEMA $schema") } }
            try {
                HikariDataSource(config().apply { this.schema = schema }).use { source ->
                    Flyway.configure().dataSource(source).schemas(schema).defaultSchema(schema).locations("classpath:db/migration").load().migrate()
                    block(source)
                }
            } finally { setup.connection.use { it.createStatement().use { statement -> statement.execute("DROP SCHEMA $schema CASCADE") } } }
        }
    }
    private fun service(source: HikariDataSource) = AdminService(PostgresAdminRepository(source), AdminConfiguration(ORIGIN, false), PasswordHasher(1_000))
    private suspend fun login(service: AdminService, email: String = "owner@example.com") = service.login(email, PASSWORD, ORIGIN, "127.0.0.1")
    private companion object {
        const val ORIGIN = "http://localhost:8080"
        const val PASSWORD = "GoodPassword123!"
    }
}
