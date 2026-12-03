package com.hienthai.fastowin.state

import com.hienthai.fastowin.data.network.CardEventApiException
import com.hienthai.fastowin.data.network.CardEventGateway
import com.hienthai.fastowin.protocol.*
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class CardEventControllerTest {
    private val cards = listOf(
        CardEventCard("a", "A", "A", CardRarity.COMMON, 60),
        CardEventCard("b", "B", "B", CardRarity.RARE, 30),
        CardEventCard("c", "C", "C", CardRarity.LEGENDARY, 10)
    )
    private val definition = CardEventDefinition(
        nameVi = "Noel", nameEn = "Noel", descriptionVi = "", descriptionEn = "",
        startsAtEpochMillis = 0, endsAtEpochMillis = 1_000, claimEndsAtEpochMillis = 2_000,
        cards = cards, milestones = listOf(CardEventMilestone(2, gold = 100))
    )

    private fun view(
        phase: CardEventPhase = CardEventPhase.ACTIVE,
        owned: List<PlayerCardView> = emptyList(),
        grants: List<CardGrantView> = emptyList(),
        milestone: CardMilestoneState = CardMilestoneState.LOCKED
    ) = CardEventPlayerView(
        eventId = "ev", version = 1, phase = phase, definition = definition, cards = owned,
        distinctOwned = owned.count { it.quantity > 0 }, spareCopies = owned.sumOf { (it.quantity - 1).coerceAtLeast(0) },
        exchangeAvailable = false, milestones = listOf(CardMilestoneView(definition.milestones[0], milestone)), recentGrants = grants
    )

    private class FakeGateway : CardEventGateway {
        val responses = ArrayDeque<CardEventCurrentResponse>()
        var last: CardEventCurrentResponse? = null
        var reads = 0
        val exchangeIds = mutableListOf<String>()
        var exchangeResult: () -> CardEventExchangeResponse = { throw IllegalStateException("network") }
        var claimResult: () -> CardEventClaimResponse = { throw IllegalStateException("network") }
        override suspend fun current(): CardEventCurrentResponse {
            reads++
            return (responses.removeFirstOrNull() ?: last ?: error("no response")).also { last = it }
        }
        override suspend fun exchange(eventId: String, requestId: String, consume: List<PlayerCardView>): CardEventExchangeResponse {
            exchangeIds += requestId
            return exchangeResult()
        }
        override suspend fun claim(eventId: String, distinctCards: Int, requestId: String) = claimResult()
        override fun imageUrl(eventId: String, key: String, version: Int) = "$eventId/$key/$version"
    }

    private fun controller(gateway: FakeGateway, seen: CardGrantSeenStore = InMemoryCardGrantSeenStore(), refreshes: MutableList<Unit> = mutableListOf()): CardEventController {
        var next = 0
        return CardEventController(gateway, seen, { refreshes += Unit }, { 0L }, { "req-${next++}" }, retryDelaysMillis = listOf(1L, 1L)).also {
            it.setContext("user-1")
        }
    }

    @Test fun upcomingEventsStayHidden() = runTest {
        val gateway = FakeGateway().apply { responses += CardEventCurrentResponse(view(CardEventPhase.UPCOMING), 0) }
        val events = controller(gateway)
        events.refresh()
        assertNull(events.state.value.visibleEvent)
        assertTrue(events.state.value.loaded)
    }

    @Test fun matchGrantFlipsOnceAndIsRememberedAcrossControllers() = runTest {
        val grant = CardGrantView(CardGrantSource.MATCH, "m1", "b", 1, 10)
        val store = InMemoryCardGrantSeenStore()
        val gateway = FakeGateway().apply {
            responses += CardEventCurrentResponse(view(), 0)
            responses += CardEventCurrentResponse(view(owned = listOf(PlayerCardView("b", 1)), grants = listOf(grant)), 0)
        }
        val events = controller(gateway, store)
        events.onMatchFinished("m1")
        val match = assertIs<MatchCardStatus.Granted>(events.state.value.match)
        assertEquals("b", match.reveals.single().cardCode)
        assertTrue(match.reveals.single().isNew)
        assertEquals(1, events.state.value.reveals.size)
        assertEquals(2, gateway.reads)
        events.dismissReveal()
        assertTrue(events.state.value.reveals.isEmpty())

        val again = controller(FakeGateway().apply { last = gateway.last }, store)
        again.onMatchFinished("m1")
        assertIs<MatchCardStatus.Granted>(again.state.value.match)
        assertTrue(again.state.value.reveals.isEmpty(), "a grant already shown must not flip again")
    }

    @Test fun activeEventWithoutADropExplainsTheEmptyMatchAndClosedEventShowsNothing() = runTest {
        val active = controller(FakeGateway().apply { last = CardEventCurrentResponse(view(), 0) })
        active.onMatchFinished("m2")
        assertIs<MatchCardStatus.NoCard>(active.state.value.match)
        active.clearMatch()
        assertNull(active.state.value.match)

        val gateway = FakeGateway().apply { last = CardEventCurrentResponse(view(CardEventPhase.CLAIM_ONLY), 0) }
        val closed = controller(gateway)
        closed.onMatchFinished("m3")
        assertNull(closed.state.value.match)
        assertEquals(1, gateway.reads, "claim-only events give no drops, so no retries")
    }

    @Test fun duplicateGrantIsNotNew() = runTest {
        val grant = CardGrantView(CardGrantSource.MATCH, "m4", "a", 1, 10)
        val events = controller(FakeGateway().apply { last = CardEventCurrentResponse(view(owned = listOf(PlayerCardView("a", 3)), grants = listOf(grant)), 0) })
        events.onMatchFinished("m4")
        val reveal = events.state.value.reveals.single()
        assertFalse(reveal.isNew)
        assertEquals(3, reveal.owned)
    }

    @Test fun checkInWaitsForTheGiftedCardOnlyWhenTheEventGivesOne() = runTest {
        val grant = CardGrantView(CardGrantSource.CHECK_IN, "2026-12-02", "a", 1, 10)
        val gateway = FakeGateway().apply {
            responses += CardEventCurrentResponse(view(), 0)
            responses += CardEventCurrentResponse(view(owned = listOf(PlayerCardView("a", 1)), grants = listOf(grant)), 0)
        }
        val events = controller(gateway)
        events.refresh()
        events.onCheckInClaimed("2026-12-02")
        assertTrue(events.state.value.checkInReveal)
        assertFalse(events.state.value.awaitingCheckIn)
        assertEquals(CardGrantSource.CHECK_IN, events.state.value.reveals.single().source)
        events.dismissReveal()
        assertFalse(events.state.value.checkInReveal)

        val noEvent = FakeGateway().apply { last = CardEventCurrentResponse(null, 0) }
        val idle = controller(noEvent)
        idle.refresh()
        idle.onCheckInClaimed("2026-12-02")
        assertEquals(1, noEvent.reads, "without an open event the receipt is not held back")
        assertFalse(idle.state.value.awaitingCheckIn)
    }

    @Test fun exchangeRetryAfterALostReplyReusesTheRequestId() = runTest {
        val gateway = FakeGateway().apply { last = CardEventCurrentResponse(view(owned = listOf(PlayerCardView("a", 4))), 0) }
        val events = controller(gateway)
        events.refresh()
        val pick = listOf(PlayerCardView("a", 3))
        events.exchange(pick)
        assertEquals("NETWORK_ERROR", events.state.value.actionError)
        gateway.exchangeResult = { CardEventExchangeResponse("b", pick, view(owned = listOf(PlayerCardView("a", 1), PlayerCardView("b", 1)))) }
        events.exchange(pick)
        assertEquals(listOf("req-0", "req-0"), gateway.exchangeIds)
        assertNull(events.state.value.actionError)
        assertEquals(CardGrantSource.EXCHANGE, events.state.value.reveals.single().source)
        assertEquals(2, events.state.value.visibleEvent?.distinctOwned)

        gateway.exchangeResult = { throw CardEventApiException("CARD_EXCHANGE_NOT_ENOUGH") }
        events.exchange(pick)
        events.exchange(pick)
        assertEquals(listOf("req-0", "req-0", "req-1", "req-2"), gateway.exchangeIds, "a server answer ends the old intent")
    }

    @Test fun claimShowsTheMilestoneAndRefreshesTheProfile() = runTest {
        val owned = listOf(PlayerCardView("a", 1), PlayerCardView("b", 1))
        val gateway = FakeGateway().apply { last = CardEventCurrentResponse(view(owned = owned, milestone = CardMilestoneState.CLAIMABLE), 0) }
        val refreshes = mutableListOf<Unit>()
        val events = controller(gateway, refreshes = refreshes)
        events.refresh()
        assertTrue(events.state.value.hasClaimableMilestone)
        gateway.claimResult = { CardEventClaimResponse(2, definition.milestones[0], view(owned = owned, milestone = CardMilestoneState.CLAIMED)) }
        events.claim(2)
        assertEquals(2, events.state.value.claimedMilestone?.distinctCards)
        assertFalse(events.state.value.hasClaimableMilestone)
        assertEquals(1, refreshes.size)
        events.dismissMilestone()
        assertNull(events.state.value.claimedMilestone)
    }

    @Test fun switchingAccountsClearsTheEvent() = runTest {
        val events = controller(FakeGateway().apply { last = CardEventCurrentResponse(view(), 0) })
        events.refresh()
        assertNotNull(events.state.value.visibleEvent)
        events.setContext("user-2")
        assertNull(events.state.value.view)
    }

    @Test fun seenKeysAreCapped() = runTest {
        val store = InMemoryCardGrantSeenStore((1..MAX_SEEN_CARD_GRANTS).map { "old-$it" }.toSet())
        val grant = CardGrantView(CardGrantSource.MATCH, "m9", "a", 1, 10)
        val events = controller(FakeGateway().apply { last = CardEventCurrentResponse(view(owned = listOf(PlayerCardView("a", 1)), grants = listOf(grant)), 0) }, store)
        events.onMatchFinished("m9")
        val saved = store.load()
        assertEquals(MAX_SEEN_CARD_GRANTS, saved.size)
        assertFalse("old-1" in saved)
        assertTrue(saved.any { it.endsWith("|m9|a") })
    }
}
