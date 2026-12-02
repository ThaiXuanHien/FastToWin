package com.hienthai.fastowin.state

import com.hienthai.fastowin.data.network.CardEventApiException
import com.hienthai.fastowin.data.network.CardEventGateway
import com.hienthai.fastowin.protocol.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.random.Random

/** One card shown by the flip overlay. [isNew] is true when the grant gave the player their first copy. */
data class CardReveal(
    val key: String,
    val source: CardGrantSource,
    val cardCode: String,
    val isNew: Boolean,
    /** Copies owned after the grant. */
    val owned: Int,
    /** Distinct cards owned after the grant. */
    val distinctOwned: Int
)

/** What the match result screen shows under the rewards for the match that just finished. */
sealed interface MatchCardStatus {
    val matchId: String
    data class Waiting(override val matchId: String) : MatchCardStatus
    data class Granted(override val matchId: String, val reveals: List<CardReveal>) : MatchCardStatus
    data class NoCard(override val matchId: String) : MatchCardStatus
}

data class CardEventUiState(
    val view: CardEventPlayerView? = null,
    /** Server clock minus local clock when [view] was read, for countdowns. */
    val serverOffsetMillis: Long = 0,
    val loaded: Boolean = false,
    val isLoading: Boolean = false,
    val loadError: String? = null,
    val pendingMilestones: Set<Int> = emptySet(),
    val exchanging: Boolean = false,
    val actionError: String? = null,
    /** Cards waiting for the flip overlay, first one shown. */
    val reveals: List<CardReveal> = emptyList(),
    /** Set while a check-in grant is being read, so the plain reward dialog waits for the card. */
    val awaitingCheckIn: Boolean = false,
    val checkInReveal: Boolean = false,
    val match: MatchCardStatus? = null,
    val claimedMilestone: CardEventMilestone? = null
) {
    /** The event shown in the app: drops running or still claimable. Upcoming and ended events stay hidden. */
    val visibleEvent: CardEventPlayerView?
        get() = view?.takeIf { it.phase == CardEventPhase.ACTIVE || it.phase == CardEventPhase.CLAIM_ONLY }

    val hasClaimableMilestone: Boolean
        get() = visibleEvent?.milestones?.any { it.state == CardMilestoneState.CLAIMABLE } == true
}

/** Remembers which grants the flip overlay already showed, across app restarts. */
interface CardGrantSeenStore {
    fun load(): Set<String>
    fun save(keys: Set<String>)
}

class InMemoryCardGrantSeenStore(initial: Set<String> = emptySet()) : CardGrantSeenStore {
    private var keys = initial
    override fun load(): Set<String> = keys
    override fun save(keys: Set<String>) { this.keys = keys }
}

/** Keeps only the most recent keys; [CardGrantView] lists at most 20 grants, so 80 covers several events. */
internal const val MAX_SEEN_CARD_GRANTS = 80

class CardEventController(
    private val gateway: CardEventGateway,
    private val seenStore: CardGrantSeenStore,
    private val refreshProfile: () -> Unit,
    private val nowMillis: () -> Long,
    private val requestId: () -> String = { List(32) { "0123456789abcdef"[Random.nextInt(16)] }.joinToString("") },
    /** Waits between reads while the server finishes saving a match or check-in. */
    private val retryDelaysMillis: List<Long> = listOf(1_200L, 2_500L)
) {
    private val mutableState = MutableStateFlow(CardEventUiState())
    val state: StateFlow<CardEventUiState> = mutableState.asStateFlow()
    private var identity: String? = null
    private var generation = 0L
    private var loadVersion = 0L
    private var closed = false
    private var exchangeIntent: Pair<List<PlayerCardView>, String>? = null
    private val claimIntents = mutableMapOf<Int, String>()
    private val seen = LinkedHashSet<String>()

    init { seen += seenStore.load() }

    fun setContext(identity: String?) {
        if (closed || this.identity == identity) return
        this.identity = identity
        generation++
        loadVersion++
        exchangeIntent = null
        claimIntents.clear()
        mutableState.value = CardEventUiState()
    }

    fun imageUrl(view: CardEventPlayerView, key: String, version: Int): String = gateway.imageUrl(view.eventId, key, version)

    suspend fun refresh() {
        if (closed || identity == null) return
        val fence = generation
        val version = ++loadVersion
        mutableState.value = mutableState.value.copy(isLoading = true, loadError = null)
        try {
            val response = gateway.current()
            if (fence != generation || version != loadVersion) return
            apply(response)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            if (fence == generation && version == loadVersion) mutableState.value = mutableState.value.copy(loadError = error.code(), loaded = true)
        } finally {
            if (fence == generation && version == loadVersion) mutableState.value = mutableState.value.copy(isLoading = false)
        }
    }

    /**
     * A casual/ranked match just ended. Reads the event (the server writes the grant while saving the match)
     * and queues a flip for each card of that match that was not shown before.
     */
    suspend fun onMatchFinished(matchId: String) {
        if (closed || identity == null || mutableState.value.match?.matchId == matchId) return
        val fence = generation
        mutableState.value = mutableState.value.copy(match = MatchCardStatus.Waiting(matchId))
        val grants = awaitGrants(fence, CardGrantSource.MATCH, matchId) ?: run {
            if (fence == generation && mutableState.value.match?.matchId == matchId) mutableState.value = mutableState.value.copy(match = null)
            return
        }
        if (fence != generation || mutableState.value.match?.matchId != matchId) return
        val view = mutableState.value.visibleEvent
        if (grants.isEmpty()) {
            // A closed event shows nothing; an open one explains that this match did not drop a card.
            mutableState.value = mutableState.value.copy(match = if (view?.phase == CardEventPhase.ACTIVE) MatchCardStatus.NoCard(matchId) else null)
            return
        }
        val reveals = grants.map { reveal(it, view ?: return) }
        mutableState.value = mutableState.value.copy(match = MatchCardStatus.Granted(matchId, reveals))
        queue(reveals)
    }

    /** Today's check-in was claimed; [date] is the server's check-in date (Vietnam time, yyyy-MM-dd). */
    suspend fun onCheckInClaimed(date: String) {
        if (closed || identity == null) return
        // No open event that gifts check-in cards: the usual reward receipt shows straight away.
        val open = mutableState.value.visibleEvent
        if (open == null || open.phase != CardEventPhase.ACTIVE || open.definition.drops.checkInCards <= 0) return
        val fence = generation
        mutableState.value = mutableState.value.copy(awaitingCheckIn = true, checkInReveal = false)
        try {
            val grants = awaitGrants(fence, CardGrantSource.CHECK_IN, date).orEmpty()
            if (fence != generation) return
            val view = mutableState.value.visibleEvent ?: return
            val reveals = grants.map { reveal(it, view) }.filter { it.key !in seen }
            if (reveals.isNotEmpty()) {
                mutableState.value = mutableState.value.copy(checkInReveal = true)
                queue(reveals)
            }
        } finally {
            if (fence == generation) mutableState.value = mutableState.value.copy(awaitingCheckIn = false)
        }
    }

    /** Spends the player's chosen spare copies for one missing card; a retry after a lost reply reuses the request id. */
    suspend fun exchange(consume: List<PlayerCardView>) {
        val before = mutableState.value
        val view = before.visibleEvent ?: return
        if (closed || before.exchanging || identity == null) return
        val fence = generation
        val choice = consume.filter { it.quantity > 0 }.sortedBy { it.code }
        val intent = exchangeIntent?.takeIf { it.first == choice }?.second ?: requestId().also { exchangeIntent = choice to it }
        mutableState.value = before.copy(exchanging = true, actionError = null)
        try {
            val response = gateway.exchange(view.eventId, intent, choice)
            if (fence != generation) return
            exchangeIntent = null
            val event = response.event
            val key = grantKey(event.eventId, CardGrantSource.EXCHANGE, intent, response.grantedCardCode)
            mutableState.value = mutableState.value.copy(view = event)
            queue(listOf(CardReveal(key, CardGrantSource.EXCHANGE, response.grantedCardCode, isNew = true,
                owned = event.cards.firstOrNull { it.code == response.grantedCardCode }?.quantity ?: 1, distinctOwned = event.distinctOwned)))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            if (fence == generation) mutableState.value = mutableState.value.copy(actionError = error.code())
            if (error is CardEventApiException) exchangeIntent = null
        } finally {
            if (fence == generation) mutableState.value = mutableState.value.copy(exchanging = false)
        }
    }

    suspend fun claim(distinctCards: Int) {
        val before = mutableState.value
        val view = before.visibleEvent ?: return
        if (closed || identity == null || distinctCards in before.pendingMilestones ||
            view.milestones.none { it.milestone.distinctCards == distinctCards && it.state == CardMilestoneState.CLAIMABLE }) return
        val fence = generation
        val intent = claimIntents.getOrPut(distinctCards, requestId)
        mutableState.value = before.copy(pendingMilestones = before.pendingMilestones + distinctCards, actionError = null)
        try {
            val response = gateway.claim(view.eventId, distinctCards, intent)
            if (fence != generation) return
            claimIntents.remove(distinctCards)
            mutableState.value = mutableState.value.copy(view = response.event, claimedMilestone = response.milestone)
            refreshProfile()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            if (fence == generation) mutableState.value = mutableState.value.copy(actionError = error.code())
            // The server answered: the id cannot be pending any more, so a later tap starts fresh.
            if (error is CardEventApiException) claimIntents.remove(distinctCards)
        } finally {
            if (fence == generation) mutableState.value = mutableState.value.copy(pendingMilestones = mutableState.value.pendingMilestones - distinctCards)
        }
    }

    fun dismissReveal() {
        val remaining = mutableState.value.reveals.drop(1)
        mutableState.value = mutableState.value.copy(reveals = remaining, checkInReveal = mutableState.value.checkInReveal && remaining.isNotEmpty())
    }

    fun dismissMilestone() { mutableState.value = mutableState.value.copy(claimedMilestone = null) }
    fun clearActionError() { mutableState.value = mutableState.value.copy(actionError = null) }

    /** The result screen closed: its card row goes away until the next match. */
    fun clearMatch() { mutableState.value = mutableState.value.copy(match = null) }

    fun close() {
        if (closed) return
        closed = true
        generation++
        gateway.close()
    }

    private fun apply(response: CardEventCurrentResponse) {
        mutableState.value = mutableState.value.copy(
            view = response.event,
            serverOffsetMillis = response.serverNowEpochMillis - nowMillis(),
            loaded = true,
            loadError = null
        )
    }

    /** Reads the event until a grant from [source]/[sourceId] appears or the retries run out; null when reading failed. */
    private suspend fun awaitGrants(fence: Long, source: CardGrantSource, sourceId: String): List<CardGrantView>? {
        var failed = false
        for (attempt in 0..retryDelaysMillis.size) {
            if (attempt > 0) delay(retryDelaysMillis[attempt - 1])
            if (fence != generation) return null
            val version = ++loadVersion
            try {
                val response = gateway.current()
                if (fence != generation) return null
                if (version == loadVersion) apply(response)
                failed = false
                val event = response.event?.takeIf { it.phase == CardEventPhase.ACTIVE || it.phase == CardEventPhase.CLAIM_ONLY } ?: return emptyList()
                val grants = event.recentGrants.filter { it.source == source && it.sourceId == sourceId }
                if (grants.isNotEmpty()) return grants
                // Drops stopped: no grant will come, so do not keep the player waiting.
                if (event.phase != CardEventPhase.ACTIVE) return emptyList()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                failed = true
            }
        }
        return if (failed) null else emptyList()
    }

    private fun reveal(grant: CardGrantView, view: CardEventPlayerView): CardReveal {
        val owned = view.cards.firstOrNull { it.code == grant.cardCode }?.quantity ?: grant.quantity
        // Copies of this card granted at or after this grant; owning no more than that means it was new.
        val laterCopies = view.recentGrants.filter { it.cardCode == grant.cardCode && it.grantedAtEpochMillis >= grant.grantedAtEpochMillis }
            .sumOf { it.quantity }
        return CardReveal(
            key = grantKey(view.eventId, grant.source, grant.sourceId, grant.cardCode),
            source = grant.source,
            cardCode = grant.cardCode,
            isNew = owned <= laterCopies,
            owned = owned,
            distinctOwned = view.distinctOwned
        )
    }

    private fun queue(reveals: List<CardReveal>) {
        val fresh = reveals.filter { it.key !in seen }.distinctBy { it.key }
        if (fresh.isEmpty()) return
        fresh.forEach { seen += it.key }
        while (seen.size > MAX_SEEN_CARD_GRANTS) seen.remove(seen.first())
        seenStore.save(seen.toSet())
        mutableState.value = mutableState.value.copy(reveals = mutableState.value.reveals + fresh)
    }

    private fun grantKey(eventId: String, source: CardGrantSource, sourceId: String, cardCode: String) =
        "${identity.orEmpty()}|$eventId|${source.name}|$sourceId|$cardCode"

    private fun Throwable.code(): String = (this as? CardEventApiException)?.code ?: "NETWORK_ERROR"
}
