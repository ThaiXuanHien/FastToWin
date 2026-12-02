package com.hienthai.fastowin.platform

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Native Google Mobile Ads + UMP operations, implemented by the Swift host (`RewardedAdCoordinator.swift`).
 * Kotlin calls these on the main thread. Each asynchronous request carries a token that the host
 * echoes back through [IosRewardedAdBridge] on the main thread.
 */
interface IosRewardedAdHost {
    /** UMP consent update, then the consent form if required. Reply: [IosRewardedAdBridge.onConsent]. */
    fun requestConsent(token: Int, underAgeOfConsent: Boolean, debugGeographyEea: Boolean, testDeviceIds: List<String>)
    /**
     * Applies the request configuration (age treatment 0 unspecified, 1 child, 2 teen; content rating G;
     * personalization disabled) and starts the SDK once. Reply: [IosRewardedAdBridge.onStarted].
     */
    fun startAds(token: Int, ageTreatment: Int, testDeviceIds: List<String>)
    /** Reply: [IosRewardedAdBridge.onLoaded]. */
    fun loadAd(token: Int, adUnitId: String)
    /** Presents the loaded ad with SSV custom data. Reply: [IosRewardedAdBridge.onShowFinished]. */
    fun showAd(token: Int, customData: String)
    /** Reply: [IosRewardedAdBridge.onPrivacyOptionsFinished]. */
    fun showPrivacyOptions(token: Int)
    /** Drops any loaded ad and ignores loads still in flight. */
    fun discardAd()
    fun canRequestAds(): Boolean
    fun privacyOptionsRequired(): Boolean
}

object IosRewardedAdBridge {
    const val SHOW_EARNED = 0
    const val SHOW_DISMISSED = 1
    const val SHOW_UNAVAILABLE = 2

    internal var host: IosRewardedAdHost? = null
        private set
    private var nextToken = 0
    private val waiting = mutableMapOf<Int, (Int) -> Unit>()

    /** Called once by the Swift host at launch, before Compose creates the rewarded ad gateway. */
    fun install(host: IosRewardedAdHost) {
        this.host = host
    }

    /** Sends one request to the host and waits for its token's reply; null on timeout, cancellation or no host. */
    internal suspend fun call(timeoutMillis: Long, request: (IosRewardedAdHost, Int) -> Unit): Int? {
        val target = host ?: return null
        return withTimeoutOrNull(timeoutMillis) {
            suspendCancellableCoroutine { continuation ->
                val token = ++nextToken
                waiting[token] = { value -> if (continuation.isActive) continuation.resume(value) }
                continuation.invokeOnCancellation { waiting.remove(token) }
                request(target, token)
            }
        }
    }

    private fun complete(token: Int, value: Int) {
        waiting.remove(token)?.invoke(value)
    }

    fun onConsent(token: Int, completed: Boolean) = complete(token, if (completed) 1 else 0)
    fun onStarted(token: Int) = complete(token, 1)
    fun onLoaded(token: Int, success: Boolean) = complete(token, if (success) 1 else 0)
    fun onShowFinished(token: Int, result: Int) = complete(token, result)
    fun onPrivacyOptionsFinished(token: Int) = complete(token, 1)
}
