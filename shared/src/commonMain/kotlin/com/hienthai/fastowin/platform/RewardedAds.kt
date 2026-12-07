package com.hienthai.fastowin.platform

import androidx.compose.runtime.Composable
import com.hienthai.fastowin.localization.LocalizedText
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.protocol.RewardedAdAvailability
import com.hienthai.fastowin.protocol.RewardedAdProvider
import com.hienthai.fastowin.protocol.RewardedAdPurpose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.random.Random

data class RewardedAdReceipt(
    val requestId: String,
    val provider: RewardedAdProvider,
    val providerTransactionId: String,
    val proof: String,
    /** LUCKY_WHEEL receipts were already paid as a spin credit by the server; only refresh the wheel. */
    val purpose: RewardedAdPurpose = RewardedAdPurpose.PLAY_QUOTA
)

data class RewardedAdGatewayState(
    val availability: RewardedAdAvailability = RewardedAdAvailability.UNAVAILABLE,
    val isLoading: Boolean = false,
    val isReady: Boolean = false,
    val isPendingVerification: Boolean = false,
    val presentationOutcome: RewardedAdShowResult? = null,
    val notice: LocalizedText? = null,
    val error: LocalizedText? = null
)

/** The exact feedback list rendered by the quota dialog. */
fun rewardedAdFeedback(state: RewardedAdGatewayState): List<LocalizedText> {
    val presentation = when (state.presentationOutcome) {
        RewardedAdShowResult.DISMISSED -> LocalizedText(TextKey.RewardedAdClosed)
        RewardedAdShowResult.UNAVAILABLE -> LocalizedText(TextKey.RewardedAdUnavailable)
        else -> null
    }
    return listOfNotNull(presentation, state.notice ?: state.error).distinct()
}

private val unsupportedAdPrivacy = MutableStateFlow(false).asStateFlow()

interface RewardedAdGateway {
    val privacyOptionsRequired: StateFlow<Boolean> get() = unsupportedAdPrivacy
    fun showPrivacyOptions() = Unit
    val state: StateFlow<RewardedAdGatewayState>
    val receipts: Flow<RewardedAdReceipt>
    /** False when this build has no ad SDK (AdMob mode DISABLED, web): it can never show a real ad. */
    val offersRealAds: Boolean get() = true

    fun configure(availability: RewardedAdAvailability)
    fun show(userId: String)
    /** Shows an ad that pays for [purpose] (issue #189). Gateways without verified ads only pay play quota. */
    fun show(userId: String, purpose: RewardedAdPurpose) { if (purpose == RewardedAdPurpose.PLAY_QUOTA) show(userId) }
    fun cancel() = Unit
    fun close()
}

fun devRewardedAdReceipt(
    userId: String,
    transactionId: String,
    requestId: String
): RewardedAdReceipt? {
    if (userId.isBlank() || transactionId.isBlank() || requestId.isBlank()) return null
    return RewardedAdReceipt(
        requestId = requestId,
        provider = RewardedAdProvider.DEV_SIMULATED,
        providerTransactionId = transactionId,
        proof = "FASTTOWIN_DEV_REWARDED_V1:$userId:$transactionId"
    )
}

internal class DefaultRewardedAdGateway(
    private val isWeb: Boolean
) : RewardedAdGateway {
    override val offersRealAds: Boolean get() = false
    private val mutableState = MutableStateFlow(RewardedAdGatewayState())
    override val state: StateFlow<RewardedAdGatewayState> = mutableState.asStateFlow()

    private val mutableReceipts = MutableSharedFlow<RewardedAdReceipt>(extraBufferCapacity = 4)
    override val receipts: Flow<RewardedAdReceipt> = mutableReceipts.asSharedFlow()

    private var closed = false

    override fun configure(availability: RewardedAdAvailability) {
        if (closed) return
        mutableState.value = when (availability) {
            RewardedAdAvailability.DEV_SIMULATED -> RewardedAdGatewayState(
                availability = availability,
                isReady = true
            )
            RewardedAdAvailability.MOBILE_PRODUCTION,
            RewardedAdAvailability.UNAVAILABLE -> RewardedAdGatewayState(
                availability = availability,
                isReady = false,
                error = LocalizedText(
                    if (isWeb) TextKey.RewardedAdUseMobile else TextKey.RewardedAdUnavailable
                )
            )
        }
    }

    override fun show(userId: String, purpose: RewardedAdPurpose) {
        if (purpose == RewardedAdPurpose.PLAY_QUOTA) { show(userId); return }
        // A simulated ad cannot be verified by the server, so it never pays a wheel spin.
        if (closed) return
        mutableState.value = mutableState.value.copy(isLoading = false,
            error = LocalizedText(if (isWeb) TextKey.RewardedAdUseMobile else TextKey.RewardedAdUnavailable))
    }

    override fun show(userId: String) {
        if (closed || userId.isBlank()) return
        if (mutableState.value.availability != RewardedAdAvailability.DEV_SIMULATED) {
            mutableState.value = mutableState.value.copy(
                isLoading = false,
                isReady = false,
                error = LocalizedText(
                    if (isWeb) TextKey.RewardedAdUseMobile else TextKey.RewardedAdUnavailable
                )
            )
            return
        }

        mutableState.value = mutableState.value.copy(isLoading = true, error = null, notice = null)
        val suffix = randomRewardedAdId()
        val receipt = devRewardedAdReceipt(
            userId = userId,
            transactionId = "dev-transaction-$suffix",
            requestId = "dev-request-$suffix"
        )
        if (receipt != null) mutableReceipts.tryEmit(receipt)
        mutableState.value = mutableState.value.copy(isLoading = false, isReady = true)
    }

    override fun close() {
        closed = true
        mutableState.value = RewardedAdGatewayState()
    }
}

private fun randomRewardedAdId(): String = buildString {
    repeat(2) { append(Random.nextLong().toULong().toString(16).padStart(16, '0')) }
}

@Composable
expect fun rememberRewardedAdGateway(sessionGateway: com.hienthai.fastowin.data.network.RewardedAdSessionGateway? = null): RewardedAdGateway

/**
 * #194: the "Xem 1 quảng cáo" daily mission is only offered when a real rewarded ad can be shown here:
 * a build with an ad SDK and a server that pays verified mobile ads. A build with ads DISABLED must not
 * show a mission the player can never finish.
 */
fun RewardedAdGateway.supportsWatchAdMission(): Boolean =
    rewardedAdsSupportedOnPlatform() && offersRealAds && state.value.availability == RewardedAdAvailability.MOBILE_PRODUCTION
