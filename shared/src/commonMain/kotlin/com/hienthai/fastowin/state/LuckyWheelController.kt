package com.hienthai.fastowin.state

import com.hienthai.fastowin.data.network.LuckyWheelApiException
import com.hienthai.fastowin.data.network.LuckyWheelGateway
import com.hienthai.fastowin.protocol.LuckyWheelSpinSource
import com.hienthai.fastowin.protocol.LuckyWheelSpinView
import com.hienthai.fastowin.protocol.LuckyWheelStateResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.random.Random

data class LuckyWheelUiState(
    val view: LuckyWheelStateResponse? = null,
    val loaded: Boolean = false,
    val isLoading: Boolean = false,
    val loadError: String? = null,
    /** A spin request is in flight or its wheel animation is still running. */
    val isSpinning: Boolean = false,
    /** The server's result that the wheel is animating towards. */
    val landing: LuckyWheelSpinView? = null,
    /** The result to show in the reward dialog once the wheel has stopped. */
    val result: LuckyWheelSpinView? = null,
    /** Error code of the last spin. */
    val actionError: String? = null,
    /** Server time minus device time, so the reset countdown follows the server. */
    val clockOffsetMillis: Long = 0,
    /** A spin purchase is in flight. */
    val isPurchasing: Boolean = false,
    /** Spins of the last completed purchase, for the success notice. */
    val purchasedSpins: Int? = null
) {
    val available: Boolean get() = view?.available == true
    val freeSpinsLeft: Int get() = view?.freeSpinsLeft ?: 0
    val adCredits: Int get() = view?.adCredits ?: 0
    val adSpinsLeft: Int get() = view?.adSpinsLeft ?: 0
    val boughtSpins: Int get() = view?.boughtSpins ?: 0
    /** ADR 0006: mission bonus spins; never expire, spent before bought spins. */
    val bonusSpins: Int get() = view?.bonusSpins ?: 0
    /** Gems per bought spin; 0 when the server does not sell spins. */
    val spinPriceGems: Int get() = view?.spinPriceGems ?: 0
    /** A spin can start right now without watching an ad. */
    val canSpin: Boolean get() = available && !isSpinning && (freeSpinsLeft > 0 || adCredits > 0 || bonusSpins > 0 || boughtSpins > 0)
    /** Home shows a red dot while a free spin or an earned ad spin is waiting. */
    val hasWaitingSpin: Boolean get() = available && (freeSpinsLeft > 0 || adCredits > 0 || bonusSpins > 0)
}

/**
 * Lucky wheel (issue #189). The server decides every result; the screen only animates the wheel
 * onto [LuckyWheelUiState.landing] and then shows [LuckyWheelUiState.result]. A failed request keeps
 * its request id, so a retry can never be charged or paid twice.
 */
class LuckyWheelController(
    private val gateway: LuckyWheelGateway,
    /** Reloads wallet and cosmetics after a spin paid out. */
    private val onPaid: () -> Unit = {},
    private val nowMillis: () -> Long,
    private val newRequestId: () -> String = { randomRequestId() }
) {
    private val mutableState = MutableStateFlow(LuckyWheelUiState())
    val state: StateFlow<LuckyWheelUiState> = mutableState.asStateFlow()
    private var identity: String? = null
    private var generation = 0L
    private var closed = false
    private enum class SpinKind { FREE, AD, BONUS, BOUGHT }
    private var retry: Pair<SpinKind, String>? = null
    private var purchaseRetry: Pair<Int, String>? = null

    fun setContext(identity: String?) {
        if (closed || this.identity == identity) return
        this.identity = identity
        generation++
        retry = null
        purchaseRetry = null
        mutableState.value = LuckyWheelUiState()
    }

    suspend fun refresh() {
        if (closed || identity == null || mutableState.value.isSpinning) return
        val fence = generation
        mutableState.value = mutableState.value.copy(isLoading = true, loadError = null)
        try {
            val view = gateway.state()
            if (fence != generation) return
            mutableState.value = mutableState.value.copy(
                view = view, loaded = true, isLoading = false, clockOffsetMillis = view.serverNowEpochMillis - nowMillis()
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            if (fence == generation) mutableState.value = mutableState.value.copy(isLoading = false, loaded = true, loadError = error.code())
        }
    }

    /** Spends today's free spin first, then an earned ad spin, then a mission bonus spin, then a spin bought with Gems. */
    suspend fun spin() {
        val current = mutableState.value
        if (closed || identity == null || !current.canSpin) return
        val source = when {
            current.freeSpinsLeft > 0 -> SpinKind.FREE
            current.adCredits > 0 -> SpinKind.AD
            current.bonusSpins > 0 -> SpinKind.BONUS
            else -> SpinKind.BOUGHT
        }
        val requestId = retry?.takeIf { it.first == source }?.second ?: newRequestId()
        retry = source to requestId
        val fence = generation
        mutableState.value = current.copy(isSpinning = true, actionError = null)
        try {
            val response = when (source) {
                SpinKind.FREE -> gateway.spin(requestId, LuckyWheelSpinSource.FREE)
                SpinKind.AD -> gateway.spin(requestId, LuckyWheelSpinSource.AD)
                SpinKind.BONUS -> gateway.spinBonus(requestId)
                SpinKind.BOUGHT -> gateway.spinBought(requestId)
            }
            if (fence != generation) return
            retry = null
            mutableState.value = mutableState.value.copy(
                view = response.state, landing = response.spin,
                clockOffsetMillis = response.state.serverNowEpochMillis - nowMillis()
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            if (fence != generation) return
            val code = error.code()
            // Only a lost answer may be retried with the same id; a refusal starts over next time.
            if (code != "NETWORK_ERROR") retry = null
            mutableState.value = mutableState.value.copy(isSpinning = false, actionError = code)
            if (code in REFRESH_AFTER) refresh()
        }
    }

    /** The wheel has stopped on [LuckyWheelUiState.landing]: show the reward and refresh the wallet. */
    fun onLanded() {
        val landing = mutableState.value.landing ?: return
        mutableState.value = mutableState.value.copy(landing = null, result = landing, isSpinning = false)
        onPaid()
    }

    fun dismissResult() { mutableState.value = mutableState.value.copy(result = null) }

    /** Buys [spins] spins with Gems; true when the server took the Gems. A lost answer retries with the same id. */
    suspend fun purchase(spins: Int): Boolean {
        val current = mutableState.value
        if (closed || identity == null || current.isPurchasing || current.spinPriceGems <= 0) return false
        val requestId = purchaseRetry?.takeIf { it.first == spins }?.second ?: newRequestId()
        purchaseRetry = spins to requestId
        val fence = generation
        mutableState.value = current.copy(isPurchasing = true, actionError = null)
        return try {
            val response = gateway.purchase(requestId, spins)
            if (fence != generation) return false
            purchaseRetry = null
            mutableState.value = mutableState.value.copy(
                view = response.state, isPurchasing = false, purchasedSpins = spins,
                clockOffsetMillis = response.state.serverNowEpochMillis - nowMillis()
            )
            onPaid()
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            if (fence != generation) return false
            val code = error.code()
            if (code != "NETWORK_ERROR") purchaseRetry = null
            mutableState.value = mutableState.value.copy(isPurchasing = false, actionError = code)
            false
        }
    }

    fun clearPurchased() { mutableState.value = mutableState.value.copy(purchasedSpins = null) }

    fun clearError() { mutableState.value = mutableState.value.copy(actionError = null) }

    /** A rewarded ad for the wheel was verified by the server: load the new spin credit. */
    suspend fun onAdCredited() = refresh()

    fun close() {
        closed = true
        generation++
        gateway.close()
    }

    private fun Throwable.code(): String = (this as? LuckyWheelApiException)?.code ?: "NETWORK_ERROR"

    private companion object {
        val REFRESH_AFTER = setOf("LUCKY_WHEEL_NO_FREE_SPIN", "LUCKY_WHEEL_NO_AD_SPIN", "LUCKY_WHEEL_NO_BOUGHT_SPIN", "LUCKY_WHEEL_NO_BONUS_SPIN", "LUCKY_WHEEL_UNAVAILABLE")
    }
}

private fun randomRequestId(): String = buildString {
    repeat(2) { append(Random.nextLong().toULong().toString(16).padStart(16, '0')) }
}
