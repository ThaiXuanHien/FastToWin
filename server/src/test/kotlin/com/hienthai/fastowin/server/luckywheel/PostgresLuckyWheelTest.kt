package com.hienthai.fastowin.server.luckywheel

import com.hienthai.fastowin.protocol.LuckyWheelSpinRequest
import com.hienthai.fastowin.protocol.LuckyWheelSpinSource
import com.hienthai.fastowin.protocol.RewardedAdPlatform
import com.hienthai.fastowin.protocol.RewardedAdProvider
import com.hienthai.fastowin.protocol.RewardedAdPurpose
import com.hienthai.fastowin.protocol.RewardedAdSessionStatus
import com.hienthai.fastowin.server.AdMobFixture
import com.hienthai.fastowin.server.PostgresGuestIdentityRepository
import com.hienthai.fastowin.server.PostgresPlayQuotaRepository
import com.hienthai.fastowin.server.ads.AdMobConfiguration
import com.hienthai.fastowin.server.ads.AdMobLuckyWheelLimit
import com.hienthai.fastowin.server.ads.AdMobRewardedAdVerifier
import com.hienthai.fastowin.server.ads.AdMobService
import com.hienthai.fastowin.server.ads.PostgresAdMobRepository
import com.hienthai.fastowin.server.admin.AdminException
import com.hienthai.fastowin.server.admin.JdbcAdminTransaction
import com.hienthai.fastowin.server.configuredRewardedAdAvailability
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Assumptions.assumeTrue
import java.time.Instant
import java.util.Random
import java.util.UUID
import javax.sql.DataSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PostgresLuckyWheelTest {
    /** 12:00 Vietnam time on 2026-12-05. */
    private var now = Instant.parse("2026-12-05T05:00:00Z").toEpochMilli()

    private fun fixed(index: Int) = object : Random() {
        // Lands inside slot [index] of the approved wheel.
        override fun nextInt(bound: Int) = listOf(0, 3600, 5600, 6100, 7600, 8800, 9700, 9850)[index]
    }

    private fun database(block: suspend (HikariDataSource, String, String) -> Unit) = runBlocking {
        val url = System.getenv("TEST_DATABASE_URL")
        assumeTrue(url != null, "Requires TEST_DATABASE_URL; PostgreSQL acceptance was not run")
        HikariDataSource(HikariConfig().apply {
            jdbcUrl = url; username = System.getenv("TEST_DATABASE_USER") ?: "fasttowin"
            password = System.getenv("TEST_DATABASE_PASSWORD") ?: "fasttowin"; maximumPoolSize = 6
        }).use { source ->
            Flyway.configure().dataSource(source).locations("classpath:db/migration").load().migrate()
            clean(source)
            val identity = PostgresGuestIdentityRepository(source); val suffix = UUID.randomUUID().toString().take(8)
            val a = identity.resolveGuest("Wheel A $suffix", null, now).playerId
            val b = identity.resolveGuest("Wheel B $suffix", null, now).playerId
            try { block(source, a, b) } finally {
                clean(source)
                source.connection.use { c -> c.prepareStatement("DELETE FROM users WHERE id IN (?,?)").use {
                    it.setObject(1, UUID.fromString(a)); it.setObject(2, UUID.fromString(b)); it.executeUpdate()
                } }
            }
        }
    }

    /** The configuration table is global: start and finish every test without a wheel. */
    private fun clean(source: DataSource) = source.connection.use { c -> c.createStatement().use {
        it.executeUpdate("DELETE FROM lucky_wheel_ad_credits"); it.executeUpdate("DELETE FROM lucky_wheel_spins")
        it.executeUpdate("DELETE FROM lucky_wheel_spin_balances"); it.executeUpdate("DELETE FROM lucky_wheel_configs")
    } }

    private suspend fun publish(repository: PostgresLuckyWheelRepository, adSpinsPerDay: Int = 3, effectiveFrom: Long = now - 1, enabled: Boolean = true) =
        repository.transaction { c ->
            val store = JdbcLuckyWheelStore(c)
            store.insertConfig(store.latestVersion() + 1, approvedWheel(adSpinsPerDay).copy(enabled = enabled), effectiveFrom, "test@example.com", "test", now)
        }

    private suspend fun spin(repository: PostgresLuckyWheelRepository, player: String, request: String, source: LuckyWheelSpinSource, slot: Int) =
        repository.transaction { JdbcLuckyWheelStore(it).spin(player, request, source, now, fixed(slot)) }

    private fun wallet(source: DataSource, player: String): List<Long> = source.connection.use { c ->
        c.prepareStatement("SELECT gold,gems,experience_points,play_credits,lifetime_earned_gold FROM player_stats WHERE user_id=?").use {
            it.setObject(1, UUID.fromString(player))
            it.executeQuery().use { r -> if (r.next()) List(5) { i -> r.getLong(i + 1) } else List(5) { 0L } }
        }
    }

    private fun count(source: DataSource, sql: String, player: String): Int = source.connection.use { c ->
        c.prepareStatement(sql).use { it.setObject(1, UUID.fromString(player)); it.executeQuery().use { r -> r.next(); r.getInt(1) } }
    }

    /** Prod 07/12: the publish audit wrote "lucky-wheel:1" into the UUID target column and every publish failed. */
    @Test fun `publish audit row fits the audit table`() = database { source, _, _ ->
        val repository = PostgresLuckyWheelRepository(source)
        val entry = luckyWheelPublishAudit(null, 1, "test", null, "v=1", now)
        try {
            repository.transaction { c -> JdbcAdminTransaction(c).appendAudit(entry) }
            val target = source.connection.use { c ->
                c.prepareStatement("SELECT target_id FROM admin_audit WHERE id=?").use {
                    it.setObject(1, UUID.fromString(entry.id)); it.executeQuery().use { r -> r.next(); r.getString(1) }
                }
            }
            kotlin.test.assertEquals(UUID.nameUUIDFromBytes("lucky-wheel:1".toByteArray()).toString(), target)
        } finally {
            source.connection.use { c -> c.prepareStatement("DELETE FROM admin_audit WHERE id=?").use {
                it.setObject(1, UUID.fromString(entry.id)); it.executeUpdate()
            } }
        }
    }

    @Test fun `bought spins cost 5 Gems each, are used after free spins and show as purchased`() = database { source, a, _ ->
        val repository = PostgresLuckyWheelRepository(source)
        publish(repository)
        source.connection.use { c -> c.prepareStatement("INSERT INTO player_stats(user_id,gems,updated_at) VALUES (?,30,CURRENT_TIMESTAMP) ON CONFLICT(user_id) DO UPDATE SET gems=30").use {
            it.setObject(1, UUID.fromString(a)); it.executeUpdate()
        } }
        suspend fun buy(request: String, spins: Int) = repository.transaction { JdbcLuckyWheelStore(it).purchase(a, request, spins, now) }
        kotlin.test.assertEquals(5, buy("buy-1", 5))
        kotlin.test.assertEquals(5, buy("buy-1", 5)) // same request: bought once
        kotlin.test.assertEquals(409, kotlin.test.assertFailsWith<com.hienthai.fastowin.server.admin.AdminException> { buy("buy-1", 1) }.status)
        kotlin.test.assertEquals("INSUFFICIENT_GEMS", kotlin.test.assertFailsWith<com.hienthai.fastowin.server.admin.AdminException> { buy("buy-2", 5) }.code)
        kotlin.test.assertEquals(400, kotlin.test.assertFailsWith<com.hienthai.fastowin.server.admin.AdminException> { buy("buy-3", 3) }.status)
        val state = repository.transaction { JdbcLuckyWheelStore(it).state(a, now) }
        kotlin.test.assertEquals(5, state.boughtSpins)
        kotlin.test.assertEquals(com.hienthai.fastowin.protocol.LUCKY_WHEEL_SPIN_PRICE_GEMS, state.spinPriceGems)

        val bought = repository.transaction { JdbcLuckyWheelStore(it).spin(a, "bought-1", LuckyWheelSpinSource.AD, now, fixed(0), purchased = true) }
        kotlin.test.assertTrue(bought.purchased)
        kotlin.test.assertEquals(LuckyWheelSpinSource.AD, bought.source)
        val after = repository.transaction { JdbcLuckyWheelStore(it).state(a, now) }
        kotlin.test.assertEquals(4, after.boughtSpins)
        kotlin.test.assertEquals(1, after.freeSpinsLeft) // the free spin is untouched
        kotlin.test.assertTrue(after.recentSpins.single().purchased)
    }

    @Test fun `mission bonus spins are spent one at a time, show as bonus and count in the stats`() = database { source, a, _ ->
        val repository = PostgresLuckyWheelRepository(source)
        publish(repository)
        repository.transaction { JdbcLuckyWheelStore(it).grantBonusSpins(a, 2, now) }
        kotlin.test.assertEquals(2, repository.transaction { JdbcLuckyWheelStore(it).state(a, now) }.bonusSpins)
        suspend fun bonus(request: String) = repository.transaction { JdbcLuckyWheelStore(it).spin(a, request, LuckyWheelSpinSource.AD, now, fixed(0), bonus = true) }
        val first = bonus("bonus-1")
        kotlin.test.assertTrue(first.bonus); kotlin.test.assertFalse(first.purchased)
        kotlin.test.assertEquals(LuckyWheelSpinSource.AD, first.source)
        kotlin.test.assertEquals(first, bonus("bonus-1")) // retry: same spin, spent once
        val state = repository.transaction { JdbcLuckyWheelStore(it).state(a, now) }
        kotlin.test.assertEquals(1, state.bonusSpins)
        kotlin.test.assertEquals(1, state.freeSpinsLeft) // the free spin is untouched
        kotlin.test.assertTrue(state.recentSpins.single().bonus)
        bonus("bonus-2")
        kotlin.test.assertEquals("LUCKY_WHEEL_NO_BONUS_SPIN", kotlin.test.assertFailsWith<AdminException> { bonus("bonus-3") }.code)
        kotlin.test.assertEquals(400, kotlin.test.assertFailsWith<AdminException> {
            repository.transaction { JdbcLuckyWheelStore(it).spin(a, "both", LuckyWheelSpinSource.AD, now, fixed(0), purchased = true, bonus = true) }
        }.status)
        kotlin.test.assertEquals(409, kotlin.test.assertFailsWith<AdminException> {
            repository.transaction { JdbcLuckyWheelStore(it).spin(a, "bonus-1", LuckyWheelSpinSource.FREE, now, fixed(0)) }
        }.status, "a bonus request id cannot be reused for a free spin")
        val day = com.hienthai.fastowin.server.luckywheel.luckyWheelDay(now)
        kotlin.test.assertEquals(2, repository.transaction { JdbcLuckyWheelStore(it).stats(day, day) }.single().bonusSpins)
    }

    @Test fun `wheel is hidden until a configuration is live`() = database { source, a, _ ->
        val repository = PostgresLuckyWheelRepository(source)
        val service = LuckyWheelService(repository) { now }
        assertFalse(service.state(a).available)
        publish(repository, effectiveFrom = now + 3_600_000)
        assertFalse(service.state(a).available, "a future version is not live yet")
        assertEquals(409, assertFailsWith<AdminException> { service.spin(a, LuckyWheelSpinRequest("early", LuckyWheelSpinSource.FREE)) }.status)
        publish(repository, enabled = false)
        assertFalse(service.state(a).available, "a disabled version hides the wheel")
        now += 3_600_000
        val state = service.state(a)
        assertTrue(state.available)
        assertEquals(1, state.freeSpinsLeft); assertEquals(3, state.adSpinsLeft); assertEquals(8, state.slots.size)
    }

    @Test fun `one free spin a day, retries return the first result and pay once`() = database { source, a, _ ->
        val repository = PostgresLuckyWheelRepository(source)
        publish(repository)
        val before = wallet(source, a)
        val first = spin(repository, a, "free-1", LuckyWheelSpinSource.FREE, slot = 0)
        assertEquals(100, first.grant.gold)
        val retry = spin(repository, a, "free-1", LuckyWheelSpinSource.FREE, slot = 5)
        assertEquals(first, retry)
        val after = wallet(source, a)
        assertEquals(before[0] + 100, after[0]); assertEquals(before[4] + 100, after[4], "wheel gold counts as earned income")
        assertEquals(1, count(source, "SELECT count(*) FROM wallet_transactions WHERE user_id=? AND source_type='LUCKY_WHEEL'", a))
        assertEquals(409, assertFailsWith<AdminException> { spin(repository, a, "free-2", LuckyWheelSpinSource.FREE, 0) }.status)
        assertEquals(409, assertFailsWith<AdminException> { spin(repository, a, "free-1", LuckyWheelSpinSource.AD, 0) }.status)
        // Concurrent free spins on a new day: exactly one wins.
        now += 86_400_000
        val results = coroutineScope {
            List(6) { i -> async(Dispatchers.Default) { runCatching { spin(repository, a, "race-$i", LuckyWheelSpinSource.FREE, 0) } } }.awaitAll()
        }
        assertEquals(1, results.count { it.isSuccess })
        assertEquals(0, LuckyWheelService(repository) { now }.state(a).freeSpinsLeft)
    }

    @Test fun `plays, xp and gems slots pay the right wallet columns`() = database { source, a, _ ->
        val repository = PostgresLuckyWheelRepository(source)
        publish(repository)
        val before = wallet(source, a)
        spin(repository, a, "plays", LuckyWheelSpinSource.FREE, slot = 3)
        now += 86_400_000; spin(repository, a, "xp", LuckyWheelSpinSource.FREE, slot = 4)
        now += 86_400_000; spin(repository, a, "gems", LuckyWheelSpinSource.FREE, slot = 6)
        val after = wallet(source, a)
        assertEquals(before[3] + 2, after[3]); assertEquals(before[2] + 50, after[2]); assertEquals(before[1] + 5, after[1])
        assertEquals(3, LuckyWheelService(repository) { now }.state(a).recentSpins.size)
    }

    @Test fun `cosmetic slot grants frame and title once, then 10 Gems per owned item`() = database { source, a, _ ->
        val repository = PostgresLuckyWheelRepository(source)
        publish(repository)
        val gems = wallet(source, a)[1]
        val first = spin(repository, a, "jackpot-1", LuckyWheelSpinSource.FREE, slot = 7)
        assertEquals("frame_lightning", first.grant.frameId); assertFalse(first.grant.duplicateFrame); assertFalse(first.grant.duplicateTitle)
        assertEquals(0, first.grant.gems)
        assertEquals(2, count(source, "SELECT count(*) FROM player_cosmetics WHERE user_id=? AND cosmetic_id IN ('frame_lightning','title_first_battle')", a))
        now += 86_400_000
        val second = spin(repository, a, "jackpot-2", LuckyWheelSpinSource.FREE, slot = 7)
        assertTrue(second.grant.duplicateFrame && second.grant.duplicateTitle)
        assertEquals(20, second.grant.gems)
        assertEquals(gems + 20, wallet(source, a)[1])
    }

    @Test fun `wheel ads are capped, pay a spin credit instead of play quota, and cannot be redeemed as quota`() = database { source, a, b ->
        val wheel = PostgresLuckyWheelRepository(source)
        val f = AdMobFixture().also { it.now = now }
        val quota = PostgresPlayQuotaRepository(source)
        val ads = PostgresAdMobRepository(source)
        val service = AdMobService(AdMobConfiguration(f.unit), ads, quota, f.verifier, { f.now }, rewardedAdAvailability = configuredRewardedAdAvailability("prod", true))
        assertFailsWith<AdMobLuckyWheelLimit> { service.prepare(a, "no-wheel", RewardedAdPlatform.ANDROID, RewardedAdPurpose.LUCKY_WHEEL) }
        publish(wheel, adSpinsPerDay = 1)
        val session = service.prepare(a, "wheel-ad", RewardedAdPlatform.ANDROID, RewardedAdPurpose.LUCKY_WHEEL)
        // The pending wheel ad already uses today's only allowance.
        assertFailsWith<AdMobLuckyWheelLimit> { service.prepare(a, "wheel-ad-2", RewardedAdPlatform.ANDROID, RewardedAdPurpose.LUCKY_WHEEL) }
        // A retried request id cannot switch what the ad pays for.
        assertFailsWith<com.hienthai.fastowin.server.ads.AdMobInvalidRequest> { service.prepare(a, "wheel-ad") }
        val quotaBefore = quota.getSnapshot(a, now).remainingMatches
        service.callback(f.signed(session.customData, tx = "beef0001"))
        service.callback(f.signed(session.customData, tx = "beef0001"))
        val status = service.status(a, session.sessionId)!!
        assertEquals(RewardedAdSessionStatus.GRANTED, status.status); assertEquals(RewardedAdPurpose.LUCKY_WHEEL, status.purpose); assertNull(status.quota)
        assertEquals(quotaBefore, quota.getSnapshot(a, now).remainingMatches, "a wheel ad never adds play quota")
        assertNull(AdMobRewardedAdVerifier(ads).verify(a, RewardedAdProvider.ADMOB_ANDROID, "beef0001", session.sessionId))
        val state = LuckyWheelService(wheel) { now }.state(a)
        assertEquals(1, state.adCredits); assertEquals(0, state.adSpinsLeft)
        assertFailsWith<AdMobLuckyWheelLimit> { service.prepare(a, "wheel-ad-3", RewardedAdPlatform.ANDROID, RewardedAdPurpose.LUCKY_WHEEL) }
        // Player B has its own allowance; nobody can spend another player's credit.
        assertEquals(409, assertFailsWith<AdminException> { spin(wheel, b, "b-ad", LuckyWheelSpinSource.AD, 0) }.status)
        val ad = spin(wheel, a, "a-ad", LuckyWheelSpinSource.AD, 1)
        assertEquals(25, ad.grant.xp)
        assertEquals(409, assertFailsWith<AdminException> { spin(wheel, a, "a-ad-2", LuckyWheelSpinSource.AD, 1) }.status)
        assertEquals(0, LuckyWheelService(wheel) { now }.state(a).adCredits)
    }

    @Test fun `unused ad credits expire at Vietnam midnight`() = database { source, a, _ ->
        val wheel = PostgresLuckyWheelRepository(source)
        publish(wheel)
        source.connection.use { c ->
            c.prepareStatement("INSERT INTO admob_rewarded_sessions (id,user_id,request_id,custom_data,ad_unit_id,created_at_millis,expires_at_millis,provider_transaction_id,provider_event_at_millis,purpose) VALUES (?,?,?,?,?,?,?,?,?,'LUCKY_WHEEL')").use {
                it.setString(1, "wheel-session-${UUID.randomUUID()}".take(64)); it.setObject(2, UUID.fromString(a)); it.setString(3, "expire")
                it.setString(4, UUID.randomUUID().toString()); it.setString(5, "unit"); it.setLong(6, now); it.setLong(7, now + 1)
                it.setString(8, "tx-${UUID.randomUUID()}"); it.setLong(9, now); it.executeUpdate()
            }
            val id = c.prepareStatement("SELECT id FROM admob_rewarded_sessions WHERE user_id=? AND request_id='expire'").use {
                it.setObject(1, UUID.fromString(a)); it.executeQuery().use { r -> r.next(); r.getString(1) }
            }
            c.grantLuckyWheelAdCredit(id, a, now)
            c.grantLuckyWheelAdCredit(id, a, now) // idempotent
        }
        assertEquals(1, LuckyWheelService(wheel) { now }.state(a).adCredits)
        now += 12 * 3_600_000 // 00:00 the next Vietnam day
        assertEquals(0, LuckyWheelService(wheel) { now }.state(a).adCredits)
        assertEquals(409, assertFailsWith<AdminException> { spin(wheel, a, "late", LuckyWheelSpinSource.AD, 0) }.status)
    }

    @Test fun `stats count spins, credits and payouts per day`() = database { source, a, b ->
        val wheel = PostgresLuckyWheelRepository(source)
        publish(wheel)
        spin(wheel, a, "s1", LuckyWheelSpinSource.FREE, 0)
        spin(wheel, b, "s2", LuckyWheelSpinSource.FREE, 7)
        val day = wheel.transaction { JdbcLuckyWheelStore(it).stats(luckyWheelDay(now), luckyWheelDay(now)) }.single()
        assertEquals(2, day.players); assertEquals(2, day.freeSpins); assertEquals(100, day.gold); assertEquals(1, day.cosmeticWins)
        assertEquals(1, day.slotCounts[0]); assertEquals(1, day.slotCounts[7])
    }
}
