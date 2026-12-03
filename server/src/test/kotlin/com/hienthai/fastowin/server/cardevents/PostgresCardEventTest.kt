package com.hienthai.fastowin.server.cardevents

import com.hienthai.fastowin.protocol.CardEventClaimRequest
import com.hienthai.fastowin.protocol.CardEventExchangeRequest
import com.hienthai.fastowin.protocol.PlayerCardView
import com.hienthai.fastowin.protocol.CardGrantSource
import com.hienthai.fastowin.protocol.CardMilestoneState
import com.hienthai.fastowin.protocol.CosmeticType
import com.hienthai.fastowin.protocol.MatchType
import com.hienthai.fastowin.protocol.ProtocolGameMode
import com.hienthai.fastowin.server.CompletedMatch
import com.hienthai.fastowin.server.CompletedMatchPlayer
import com.hienthai.fastowin.server.DAILY_CHECK_IN_ZONE
import com.hienthai.fastowin.server.MatchOutcome
import com.hienthai.fastowin.server.PostgresGuestIdentityRepository
import com.hienthai.fastowin.server.PostgresMatchResultRepository
import com.hienthai.fastowin.server.PostgresPlayerProfileRepository
import com.hienthai.fastowin.server.admin.AdminException
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.runBlocking
import org.flywaydb.core.Flyway
import java.time.Clock
import java.time.Instant
import java.util.UUID
import javax.sql.DataSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PostgresCardEventTest {
    private val now = Instant.parse("2026-12-21T05:00:00Z").toEpochMilli()

    private fun withDatabase(block: suspend (DataSource) -> Unit) = runBlocking {
        val url = System.getenv("TEST_DATABASE_URL") ?: return@runBlocking
        HikariDataSource(HikariConfig().apply {
            jdbcUrl = url
            username = System.getenv("TEST_DATABASE_USER") ?: "fasttowin"
            password = System.getenv("TEST_DATABASE_PASSWORD") ?: "fasttowin"
            maximumPoolSize = 3
        }).use { dataSource ->
            Flyway.configure().dataSource(dataSource).locations("classpath:db/migration").load().migrate()
            // Only one event may be scheduled per window; start from a clean slate in the shared test DB.
            dataSource.connection.use { it.createStatement().use { s -> s.executeUpdate("DELETE FROM card_events") } }
            try { block(dataSource) } finally {
                dataSource.connection.use { it.createStatement().use { s -> s.executeUpdate("DELETE FROM card_events") } }
            }
        }
    }

    private suspend fun guest(dataSource: DataSource, name: String) =
        PostgresGuestIdentityRepository(dataSource).resolveGuest("$name ${UUID.randomUUID().toString().take(6)}", null, now).playerId

    private fun match(winner: String, loser: String, tournament: Boolean = false, leaver: Boolean = false) = CompletedMatch(
        matchId = UUID.randomUUID().toString(), roomName = "Card event", gameMode = ProtocolGameMode.ORDER,
        startedAtMillis = now - 60_000, endedAtMillis = now, winnerPlayerId = winner,
        players = listOf(
            CompletedMatchPlayer(winner, "Winner", 50, MatchOutcome.WIN),
            CompletedMatchPlayer(loser, "Loser", 20, MatchOutcome.LOSS, intentionalLeave = leaver)
        ),
        matchType = MatchType.CASUAL, tournamentMatch = tournament
    )

    private fun DataSource.setCards(event: String, player: String, cards: Map<String, Int>) = connection.use { c ->
        cards.forEach { (code, quantity) ->
            c.prepareStatement(
                """INSERT INTO card_event_player_cards(event_id,user_id,card_code,quantity) VALUES (?,?,?,?)
                   ON CONFLICT (event_id,user_id,card_code) DO UPDATE SET quantity=EXCLUDED.quantity"""
            ).use { s -> s.setObject(1, UUID.fromString(event)); s.setObject(2, UUID.fromString(player)); s.setString(3, code); s.setInt(4, quantity); s.executeUpdate() }
        }
    }

    private fun DataSource.execute(sql: String) = connection.use { c -> c.createStatement().use { it.executeUpdate(sql) } }

    private fun DataSource.count(sql: String, vararg args: Any): Int = connection.use { c ->
        c.prepareStatement(sql).use { s -> args.forEachIndexed { i, v -> s.setObject(i + 1, v) }; s.executeQuery().use { it.next(); it.getInt(1) } }
    }

    @Test
    fun `match settlement and check-in grant cards exactly once`() = withDatabase { dataSource ->
        val repository = PostgresCardEventRepository(dataSource)
        val eventId = repository.schedule(noelDefinition(now - 3_600_000, now + 86_400_000, now + 2 * 86_400_000))
        val winner = guest(dataSource, "Winner"); val loser = guest(dataSource, "Loser")
        val results = PostgresMatchResultRepository(dataSource)
        val first = match(winner, loser)
        results.save(first); results.save(first)
        val service = CardEventService(repository) { now }
        val winnerView = assertNotNull(service.current(winner).event)
        assertEquals(1, winnerView.cards.sumOf { it.quantity })
        assertEquals(CardGrantSource.MATCH, winnerView.recentGrants.single().source)
        assertEquals(first.matchId, winnerView.recentGrants.single().sourceId)

        results.save(match(winner, loser, tournament = true))
        results.save(match(loser, winner, leaver = true))
        assertEquals(1, service.current(winner).event!!.cards.sumOf { it.quantity }, "tournament and intentional leave drop nothing")

        val profiles = PostgresPlayerProfileRepository(dataSource, Clock.fixed(Instant.ofEpochMilli(now), DAILY_CHECK_IN_ZONE))
        profiles.claimDailyCheckIn(loser); profiles.claimDailyCheckIn(loser)
        val loserGrants = service.current(loser).event!!.recentGrants
        assertEquals(1, loserGrants.count { it.source == CardGrantSource.CHECK_IN })
        assertEquals(1, dataSource.count("SELECT COUNT(*) FROM card_event_grants WHERE event_id=? AND user_id=? AND source_type='CHECK_IN'",
            UUID.fromString(eventId), UUID.fromString(loser)))
    }

    @Test
    fun `exchange and milestones are idempotent and respect the rules`() = withDatabase { dataSource ->
        val repository = PostgresCardEventRepository(dataSource)
        val eventId = repository.schedule(noelDefinition(now - 3_600_000, now + 86_400_000, now + 2 * 86_400_000))
        val player = guest(dataSource, "Collector")
        val service = CardEventService(repository) { now }
        dataSource.setCards(eventId, player, mapOf("common_1" to 4, "common_2" to 1, "rare_1" to 1))

        val user = UUID.fromString(player)
        val goldBefore = dataSource.count("SELECT COALESCE(MAX(gold),0) FROM player_stats WHERE user_id=?", user)
        val gemsBefore = dataSource.count("SELECT COALESCE(MAX(gems),0) FROM player_stats WHERE user_id=?", user)
        val locked = assertFailsWith<AdminException> { service.claim(player, eventId, 6, CardEventClaimRequest("claim-6")) }
        assertEquals("CARD_MILESTONE_LOCKED", locked.code)
        val claimed = service.claim(player, eventId, 3, CardEventClaimRequest("claim-3"))
        assertEquals(CardMilestoneState.CLAIMED, claimed.event.milestones.first { it.milestone.distinctCards == 3 }.state)
        service.claim(player, eventId, 3, CardEventClaimRequest("claim-3-again"))
        assertEquals(1, dataSource.count("SELECT COUNT(*) FROM wallet_transactions WHERE user_id=? AND source_type='CARD_EVENT'", UUID.fromString(player)))
        assertEquals(goldBefore + 500, dataSource.count("SELECT gold FROM player_stats WHERE user_id=?", user))
        assertEquals(gemsBefore + 2, dataSource.count("SELECT gems FROM player_stats WHERE user_id=?", user))

        val exchanged = service.exchange(player, eventId, CardEventExchangeRequest("swap-1"))
        assertEquals(mapOf("common_1" to 3), exchanged.consumed.associate { it.code to it.quantity })
        assertTrue(exchanged.grantedCardCode != "legend" && exchanged.grantedCardCode !in setOf("common_1", "common_2", "rare_1"))
        val replay = service.exchange(player, eventId, CardEventExchangeRequest("swap-1"))
        assertEquals(exchanged.grantedCardCode, replay.grantedCardCode)
        assertEquals(4, replay.event.distinctOwned)
        val notEnough = assertFailsWith<AdminException> { service.exchange(player, eventId, CardEventExchangeRequest("swap-2")) }
        assertEquals("CARD_EXCHANGE_NOT_ENOUGH", notEnough.code)

        // The player's own pick of spares is spent exactly; an impossible pick spends nothing.
        dataSource.setCards(eventId, player, mapOf("common_1" to 4, "common_2" to 2))
        val tooMany = assertFailsWith<AdminException> {
            service.exchange(player, eventId, CardEventExchangeRequest("swap-3", listOf(PlayerCardView("common_2", 2), PlayerCardView("common_1", 1))))
        }
        assertEquals("CARD_EXCHANGE_NOT_ENOUGH", tooMany.code)
        val chosen = service.exchange(player, eventId, CardEventExchangeRequest("swap-4", listOf(PlayerCardView("common_2", 1), PlayerCardView("common_1", 2))))
        assertEquals(mapOf("common_2" to 1, "common_1" to 2), chosen.consumed.associate { it.code to it.quantity })
        assertEquals(mapOf("common_1" to 2, "common_2" to 1), chosen.event.cards.filter { it.code in setOf("common_1", "common_2") }.associate { it.code to it.quantity })

        dataSource.setCards(eventId, player, noelDefinition().cards.associate { it.code to 1 })
        // The milestone title must exist (built in or admin-created); otherwise the claim rolls back whole.
        dataSource.execute("DELETE FROM managed_titles WHERE id='title_noel_2026'")
        val missingTitle = assertFailsWith<AdminException> { service.claim(player, eventId, 8, CardEventClaimRequest("claim-8")) }
        assertEquals("CARD_REWARD_UNAVAILABLE", missingTitle.code)
        assertEquals(0, dataSource.count(
            "SELECT COUNT(*) FROM card_event_milestone_claims WHERE user_id=? AND distinct_cards=8", UUID.fromString(player)))
        assertEquals(0, dataSource.count(
            "SELECT COUNT(*) FROM player_cosmetics WHERE user_id=? AND cosmetic_id='frame_noel_2026'", UUID.fromString(player)))
        dataSource.execute(
            "INSERT INTO managed_titles(id,name_vi,name_en,version) VALUES ('title_noel_2026','Ông Già Noel','Santa',1) ON CONFLICT (id) DO NOTHING")
        // The milestone frame must be a catalog frame or an admin-created one, else the claim rolls back too.
        dataSource.execute("DELETE FROM avatar_frames WHERE id='frame_noel_2026'")
        val missingFrame = assertFailsWith<AdminException> { service.claim(player, eventId, 8, CardEventClaimRequest("claim-8")) }
        assertEquals("CARD_REWARD_UNAVAILABLE", missingFrame.code)
        assertEquals(0, dataSource.count(
            "SELECT COUNT(*) FROM player_cosmetics WHERE user_id=? AND cosmetic_id IN ('frame_noel_2026','title_noel_2026')", UUID.fromString(player)))
        dataSource.execute(
            "INSERT INTO avatar_frames(id,name_vi,name_en,version) VALUES ('frame_noel_2026','Khung Noel 2026','Noel 2026 frame',1) ON CONFLICT (id) DO NOTHING")
        service.claim(player, eventId, 8, CardEventClaimRequest("claim-8"))
        service.claim(player, eventId, 8, CardEventClaimRequest("claim-8"))
        assertEquals(2, dataSource.count(
            "SELECT COUNT(*) FROM player_cosmetics WHERE user_id=? AND cosmetic_id IN ('frame_noel_2026','title_noel_2026')", UUID.fromString(player)))
        val conflict = assertFailsWith<AdminException> { service.claim(player, eventId, 6, CardEventClaimRequest("claim-8")) }
        assertEquals("CONFLICT", conflict.code)
    }

    @Test
    fun `a milestone frame that is an admin frame becomes visible and equippable for the claimer only`() = withDatabase { dataSource ->
        val frameId = "frame_noel_2026"
        val insertedFrame = dataSource.connection.use { c ->
            c.prepareStatement(
                "INSERT INTO avatar_frames(id,name_vi,name_en,version) VALUES (?,'Khung Noel 2026','Noel 2026 frame',1) ON CONFLICT (id) DO NOTHING"
            ).use { s -> s.setString(1, frameId); s.executeUpdate() == 1 }
        }
        dataSource.execute(
            "INSERT INTO managed_titles(id,name_vi,name_en,version) VALUES ('title_noel_2026','Ông Già Noel','Santa',1) ON CONFLICT (id) DO NOTHING")
        try {
            val repository = PostgresCardEventRepository(dataSource)
            val eventId = repository.schedule(noelDefinition(now - 3_600_000, now + 86_400_000, now + 2 * 86_400_000))
            val claimer = guest(dataSource, "Frame claimer"); val other = guest(dataSource, "No claim")
            val profiles = PostgresPlayerProfileRepository(dataSource)
            assertFalse(profiles.equipCosmetics(claimer, frameId, "title_rookie"), "admin frames are not free")

            dataSource.setCards(eventId, claimer, noelDefinition().cards.associate { it.code to 1 })
            CardEventService(repository) { now }.claim(claimer, eventId, 8, CardEventClaimRequest("frame-8"))

            val owned = profiles.findByPlayerId(claimer)!!.progression.cosmetics
                .single { it.type == CosmeticType.FRAME && it.id == frameId }
            assertTrue(owned.unlocked)
            assertTrue(profiles.equipCosmetics(claimer, frameId, "title_rookie"))
            assertTrue(profiles.findByPlayerId(claimer)!!.progression.cosmetics.single { it.type == CosmeticType.FRAME && it.equipped }.id == frameId)
            assertNull(profiles.findByPlayerId(other)!!.progression.cosmetics.firstOrNull { it.id == frameId && it.unlocked })
            assertFalse(profiles.equipCosmetics(other, frameId, "title_rookie"))
        } finally {
            if (insertedFrame) dataSource.connection.use { c ->
                c.prepareStatement("DELETE FROM avatar_frames WHERE id=?").use { s -> s.setString(1, frameId); s.executeUpdate() }
            }
        }
    }

    @Test
    fun `only one event can be scheduled per window and ended events disappear`() = withDatabase { dataSource ->
        val repository = PostgresCardEventRepository(dataSource)
        repository.schedule(noelDefinition(now - 3_600_000, now + 86_400_000, now + 2 * 86_400_000))
        assertFailsWith<Exception> { repository.schedule(noelDefinition(now + 86_400_000, now + 3 * 86_400_000, now + 4 * 86_400_000)) }
        repository.schedule(noelDefinition(now + 2 * 86_400_000, now + 3 * 86_400_000, now + 4 * 86_400_000))
        val player = guest(dataSource, "Late")
        assertNull(CardEventService(repository) { now + 5 * 86_400_000 }.current(player).event)
        val laterEvent = CardEventService(repository) { now + 2 * 86_400_000 + 1 }.current(player).event!!
        assertEquals(now + 2 * 86_400_000, laterEvent.definition.startsAtEpochMillis)
        dataSource.setCards(laterEvent.eventId, player, mapOf("common_1" to 1, "common_2" to 1, "common_3" to 1))
        val closed = assertFailsWith<AdminException> {
            CardEventService(repository) { now + 10 * 86_400_000 }.claim(player, laterEvent.eventId, 3, CardEventClaimRequest("late"))
        }
        assertEquals("CARD_EVENT_CLOSED", closed.code)
    }
}
