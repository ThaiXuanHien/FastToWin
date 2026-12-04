package com.hienthai.fastowin.state

import com.hienthai.fastowin.data.network.ReferralApiException
import com.hienthai.fastowin.data.network.ReferralGateway
import com.hienthai.fastowin.protocol.ReferralSummary
import com.hienthai.fastowin.protocol.normalizeReferralCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Error codes that are worth retrying: the code stays pending and nothing is shown in the field. */
private val TRANSIENT_REFERRAL_ERRORS = setOf("NETWORK_ERROR", "STORAGE_UNAVAILABLE", "UNAUTHORIZED", "REFERRAL_RATE_LIMITED")

data class ReferralUiState(
    val summary: ReferralSummary? = null,
    val loaded: Boolean = false,
    val isLoading: Boolean = false,
    val loadError: String? = null,
    /** What the "enter invite code" field shows; a link fills it in. */
    val draftCode: String = "",
    val isClaiming: Boolean = false,
    /** Error code of the last claim, shown under the field. */
    val claimError: String? = null,
    /** Inviter's name after a successful claim: drives the "you are friends now" dialog. */
    val claimedInviterName: String? = null,
    val claimedInviterAvatarId: String? = null,
    val claimedInviterFrameId: String = "frame_default"
) {
    /** The new player may still enter a code (first 7 days, none entered yet, feature on). */
    val canClaim: Boolean get() = summary?.claimOpenUntilEpochMillis != null

    /** Days left to enter a code, at least 1 while the window is open. */
    fun claimDaysLeft(nowMillis: Long): Int? {
        val until = summary?.claimOpenUntilEpochMillis ?: return null
        val left = until - nowMillis
        if (left <= 0) return null
        return ((left + DAY_MILLIS - 1) / DAY_MILLIS).toInt().coerceAtLeast(1)
    }

    /** The new player's own card: while playing, and for a week after the reward was paid. */
    fun showOwnProgress(nowMillis: Long): Boolean {
        val own = summary?.invitedBy ?: return false
        val completedAt = own.completedAtEpochMillis ?: return true
        return nowMillis - completedAt < 7 * DAY_MILLIS
    }

    private companion object { const val DAY_MILLIS = 24L * 60 * 60 * 1_000 }
}

/** Keeps a code from a link until the player is signed in and the server accepted or refused it. */
interface PendingReferralCodeStore {
    fun load(): String?
    fun save(code: String?)
}

class InMemoryPendingReferralCodeStore(private var code: String? = null) : PendingReferralCodeStore {
    override fun load(): String? = code
    override fun save(code: String?) { this.code = code }
}

/**
 * Friend invites with rewards (issue #187): the player's own code and invitees, and the
 * "enter invite code" field of a new account. A code from a link is claimed on its own once
 * the account is known to be inside its claim window.
 */
class ReferralController(
    private val gateway: ReferralGateway,
    private val pendingStore: PendingReferralCodeStore,
    /** Reloads balances and the friend list after the server changed them. */
    private val onClaimed: () -> Unit = {}
) {
    private val mutableState = MutableStateFlow(ReferralUiState())
    val state: StateFlow<ReferralUiState> = mutableState.asStateFlow()
    private var identity: String? = null
    private var generation = 0L
    private var closed = false

    fun setContext(identity: String?) {
        if (closed || this.identity == identity) return
        this.identity = identity
        generation++
        mutableState.value = ReferralUiState(draftCode = pendingStore.load().orEmpty())
    }

    /** A code arrived from a link or the store's install referrer. */
    suspend fun offerCode(rawCode: String) {
        val code = normalizeReferralCode(rawCode) ?: return
        pendingStore.save(code)
        if (closed) return
        mutableState.value = mutableState.value.copy(draftCode = code, claimError = null)
        if (identity != null && mutableState.value.loaded) claimPendingIfOpen()
    }

    fun updateDraft(value: String) {
        mutableState.value = mutableState.value.copy(
            draftCode = value.uppercase().filter { it.isLetterOrDigit() }.take(12),
            claimError = null
        )
    }

    suspend fun refresh() {
        if (closed || identity == null) return
        val fence = generation
        mutableState.value = mutableState.value.copy(isLoading = true, loadError = null)
        try {
            val summary = gateway.summary()
            if (fence != generation) return
            mutableState.value = mutableState.value.copy(summary = summary, loaded = true, isLoading = false)
            claimPendingIfOpen()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            if (fence == generation) mutableState.value = mutableState.value.copy(isLoading = false, loaded = true, loadError = error.code())
        }
    }

    suspend fun claim(rawCode: String = mutableState.value.draftCode) {
        if (closed || identity == null || mutableState.value.isClaiming) return
        val code = normalizeReferralCode(rawCode)
        if (code == null) {
            mutableState.value = mutableState.value.copy(claimError = "INVALID_REFERRAL_CODE")
            return
        }
        val fence = generation
        mutableState.value = mutableState.value.copy(isClaiming = true, claimError = null)
        try {
            val response = gateway.claim(code)
            if (fence != generation) return
            pendingStore.save(null)
            mutableState.value = mutableState.value.copy(
                summary = response.summary, isClaiming = false, draftCode = "",
                claimedInviterName = response.inviterName,
                claimedInviterAvatarId = response.inviterAvatarId,
                claimedInviterFrameId = response.inviterFrameId
            )
            onClaimed()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            if (fence != generation) return
            val failure = error.code()
            // A refused code will not start working later: drop it so it is not sent on every start.
            if (failure !in TRANSIENT_REFERRAL_ERRORS) pendingStore.save(null)
            mutableState.value = mutableState.value.copy(isClaiming = false, claimError = failure)
        }
    }

    fun dismissClaimed() {
        mutableState.value = mutableState.value.copy(claimedInviterName = null, claimedInviterAvatarId = null)
    }

    fun close() {
        closed = true
        gateway.close()
    }

    private suspend fun claimPendingIfOpen() {
        val pending = pendingStore.load() ?: return
        val state = mutableState.value
        if (!state.canClaim) {
            // Too late, already invited or the feature is off: the link has nothing left to do.
            if (state.summary != null) pendingStore.save(null)
            return
        }
        claim(pending)
    }

    private fun Throwable.code(): String = (this as? ReferralApiException)?.code ?: "NETWORK_ERROR"
}
