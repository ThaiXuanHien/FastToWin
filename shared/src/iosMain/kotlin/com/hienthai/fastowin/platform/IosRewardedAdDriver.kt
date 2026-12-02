package com.hienthai.fastowin.platform

import com.hienthai.fastowin.protocol.RewardedAdPlatform
import com.hienthai.fastowin.protocol.RewardedAdSessionView
import com.hienthai.fastowin.state.sha256
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import platform.Foundation.NSBundle
import platform.Foundation.NSUserDefaults

/** Build-time AdMob settings from Info.plist (filled from Xcode build settings). Defaults to DISABLED. */
internal data class IosRewardedAdSettings(
    val configuration: RewardedAdConfiguration,
    /** UMP debug geography for TEST/DEMO builds only; never applied in LIVE. */
    val debugGeographyEea: Boolean
) {
    companion object {
        fun fromInfoPlist(): IosRewardedAdSettings {
            fun value(key: String) = (NSBundle.mainBundle.objectForInfoDictionaryKey(key) as? String)?.trim().orEmpty()
            val mode = RewardedAdMode.entries.firstOrNull { it.name == value("FASTTOWIN_ADMOB_MODE").uppercase() }
                ?: RewardedAdMode.DISABLED
            val testDevices = value("FASTTOWIN_ADMOB_TEST_DEVICE_IDS").split(',', ' ').map { it.trim() }.filter { it.isNotEmpty() }
            return IosRewardedAdSettings(
                RewardedAdConfiguration(
                    mode = mode,
                    appId = value("GADApplicationIdentifier"),
                    adUnitId = value("FASTTOWIN_ADMOB_IOS_AD_UNIT_ID"),
                    testDeviceIds = if (mode == RewardedAdMode.LIVE) emptyList() else testDevices
                ),
                debugGeographyEea = mode != RewardedAdMode.LIVE && value("FASTTOWIN_ADMOB_DEBUG_GEOGRAPHY").uppercase() == "EEA"
            )
        }
    }
}

/** Local-only account namespaces: no tokens, raw account IDs, nonce or birthday. */
internal class IosRewardedAdStorage : PendingRewardedAdStore {
    private val defaults = NSUserDefaults.standardUserDefaults
    private fun key(owner: String) = sha256(owner.encodeToByteArray())
    override fun read(ownerId: String): String? = defaults.stringForKey("rewarded_ad.pending_${key(ownerId)}")
    override fun write(ownerId: String, sessionId: String?) {
        // Persist before showing: a killed process can recover the server-authoritative outcome.
        val name = "rewarded_ad.pending_${key(ownerId)}"
        if (sessionId == null) defaults.removeObjectForKey(name) else defaults.setObject(sessionId, forKey = name)
    }
    fun age(ownerId: String): RewardedAdAgeBand = defaults.stringForKey("rewarded_ad.age_${key(ownerId)}")
        ?.let { value -> RewardedAdAgeBand.entries.firstOrNull { it.name == value } } ?: RewardedAdAgeBand.UNKNOWN
    fun age(ownerId: String, band: RewardedAdAgeBand) = defaults.setObject(band.name, forKey = "rewarded_ad.age_${key(ownerId)}")
}

/**
 * Same policy as the Android driver: age gate, then UMP, then `canRequestAds` before starting, loading or showing.
 * iOS phase 1 never asks for App Tracking Transparency and always requests non-personalized ads.
 */
internal class IosRewardedAdDriver(
    private val ownerId: String,
    private val settings: IosRewardedAdSettings,
    private val storage: IosRewardedAdStorage,
    private val bridge: IosRewardedAdBridge = IosRewardedAdBridge
) : RewardedAdDriver {
    private val configuration = settings.configuration
    override val adUnitId = configuration.adUnitId
    override val platform = RewardedAdPlatform.IOS
    val ageChoiceRequested = MutableStateFlow(false)
    val privacyOptionsRequired = MutableStateFlow(false)
    private var ageChoice: CompletableDeferred<RewardedAdAgeBand?>? = null
    private var consentUpdated = false
    private val consentMutex = Mutex()
    private var closed = false
    private val testDeviceIds get() = if (configuration.mode == RewardedAdMode.LIVE) emptyList() else configuration.testDeviceIds

    fun selectAge(band: RewardedAdAgeBand?) {
        if (closed) return
        if (band != null && band != RewardedAdAgeBand.UNKNOWN) storage.age(ownerId, band)
        ageChoice?.complete(band)
        ageChoiceRequested.value = false
    }

    override suspend fun authorize(): RewardedAdAuthorization {
        val host = bridge.host
        if (closed || !configuration.canRequest || host == null) return RewardedAdAuthorization.DENIED
        var band = storage.age(ownerId)
        if (band == RewardedAdAgeBand.UNKNOWN) {
            val choice = CompletableDeferred<RewardedAdAgeBand?>()
            ageChoice = choice; ageChoiceRequested.value = true
            try { band = choice.await() ?: return RewardedAdAuthorization.AGE_REQUIRED }
            finally { ageChoice = null; ageChoiceRequested.value = false }
        }
        val policy = band.privacyPolicy()
        if (!policy.mayRequest) {
            return if (band == RewardedAdAgeBand.UNDER_13) RewardedAdAuthorization.AGE_BLOCKED else RewardedAdAuthorization.AGE_REQUIRED
        }
        val privacyReady = consentMutex.withLock {
            if (!consentUpdated) consentUpdated = updateConsent(band)
            consentUpdated
        }
        refreshPrivacyOptions()
        if (!privacyReady || closed || !host.canRequestAds()) return RewardedAdAuthorization.DENIED
        val treatment = when (policy.ageTreatment) {
            RewardedAdAgeTreatment.UNSPECIFIED -> 0
            RewardedAdAgeTreatment.CHILD -> 1
            RewardedAdAgeTreatment.TEEN -> 2
        }
        bridge.call(30_000) { target, token -> target.startAds(token, treatment, testDeviceIds) }
            ?: return RewardedAdAuthorization.DENIED
        return if (!closed && host.canRequestAds()) RewardedAdAuthorization.ALLOWED else RewardedAdAuthorization.DENIED
    }

    private suspend fun updateConsent(band: RewardedAdAgeBand): Boolean = bridge.call(30_000) { target, token ->
        target.requestConsent(token, band.privacyPolicy().underAgeOfConsent, settings.debugGeographyEea, testDeviceIds)
    } == 1

    suspend fun refreshOnLaunch() {
        val band = storage.age(ownerId)
        if (!closed && configuration.canRequest && bridge.host != null && band.privacyPolicy().mayRequest) {
            consentMutex.withLock { consentUpdated = updateConsent(band) }
            refreshPrivacyOptions()
        }
    }

    fun refreshPrivacyOptions() {
        privacyOptionsRequired.value = !closed && bridge.host?.privacyOptionsRequired() == true
    }

    suspend fun showPrivacyOptions() {
        val host = bridge.host ?: return
        if (closed || !privacyOptionsRequired.value) return
        host.discardAd()
        bridge.call(600_000) { target, token -> target.showPrivacyOptions(token) }
        // The next authorization reads the updated choice before any load.
        if (!closed) { consentUpdated = false; refreshPrivacyOptions() }
    }

    override suspend fun load(): Boolean {
        val host = bridge.host ?: return false
        if (closed || !configuration.canRequest || !host.canRequestAds()) return false
        return try {
            bridge.call(30_000) { target, token -> target.loadAd(token, configuration.adUnitId) } == 1
        } catch (cancelled: CancellationException) {
            host.discardAd(); throw cancelled
        }
    }

    override suspend fun show(session: RewardedAdSessionView): RewardedAdShowResult {
        val host = bridge.host ?: return RewardedAdShowResult.UNAVAILABLE
        if (closed || !host.canRequestAds() || session.adUnitId != configuration.adUnitId) {
            host.discardAd(); return RewardedAdShowResult.UNAVAILABLE
        }
        // Only the opaque server nonce goes to Google; never the account ID, email or token.
        return when (bridge.call(300_000) { target, token -> target.showAd(token, session.customData) }) {
            IosRewardedAdBridge.SHOW_EARNED -> RewardedAdShowResult.EARNED
            IosRewardedAdBridge.SHOW_DISMISSED -> RewardedAdShowResult.DISMISSED
            else -> RewardedAdShowResult.UNAVAILABLE
        }
    }

    override fun cancel() {
        ageChoice?.cancel(); ageChoice = null; ageChoiceRequested.value = false
        bridge.host?.discardAd()
    }

    override fun close() {
        closed = true
        cancel()
    }
}
