package com.hienthai.fastowin.server.ads

import com.hienthai.fastowin.protocol.RewardedAdPlatform
import com.hienthai.fastowin.protocol.RewardedAdProvider

/**
 * Owned rewarded units, one per store app. A platform is enabled only when its unit is configured.
 * The numeric suffix is Google's documented callback representation.
 */
data class AdMobConfiguration(val androidAdUnitId: String?, val iosAdUnitId: String? = null) {
    init {
        require(androidAdUnitId != null || iosAdUnitId != null) { "At least one AdMob rewarded unit is required." }
        listOfNotNull(androidAdUnitId, iosAdUnitId).forEach {
            require(UNIT.matches(it)) { "Invalid AdMob rewarded ad unit." }
        }
        require(androidAdUnitId != iosAdUnitId) { "Android and iOS must use different AdMob units." }
    }
    fun unitFor(platform: RewardedAdPlatform): String? = when (platform) {
        RewardedAdPlatform.ANDROID -> androidAdUnitId
        RewardedAdPlatform.IOS -> iosAdUnitId
    }
    /** Platforms with a configured unit, so each client can tell whether its own ads are on. */
    val platforms: List<RewardedAdPlatform> get() = RewardedAdPlatform.entries.filter { unitFor(it) != null }
    fun acceptsUnit(unit: String) = listOfNotNull(androidAdUnitId, iosAdUnitId).any { unit == it || unit == it.substringAfter('/') }
    companion object {
        private val UNIT = Regex("ca-app-pub-[0-9]{16}/[0-9]{10}")
        fun fromEnvironment(environment: String, databaseAvailable: Boolean, values: Map<String, String> = System.getenv()): AdMobConfiguration? {
            val enabled = values["FASTTOWIN_ADMOB_ENABLED"] ?: "false"
            require(enabled in setOf("true", "false")) { "FASTTOWIN_ADMOB_ENABLED must be true or false." }
            if (enabled == "false") return null
            require(environment != "prod" || databaseAvailable) { "AdMob production requires PostgreSQL." }
            return AdMobConfiguration(
                values["FASTTOWIN_ADMOB_ANDROID_AD_UNIT_ID"]?.takeIf { it.isNotBlank() },
                values["FASTTOWIN_ADMOB_IOS_AD_UNIT_ID"]?.takeIf { it.isNotBlank() }
            )
        }
    }
}
fun RewardedAdPlatform.adMobProvider(): RewardedAdProvider = when (this) {
    RewardedAdPlatform.ANDROID -> RewardedAdProvider.ADMOB_ANDROID
    RewardedAdPlatform.IOS -> RewardedAdProvider.ADMOB_IOS
}
class AdMobInvalidRequest : RuntimeException()
class AdMobUnavailable : RuntimeException()
class AdMobTooManySessions : RuntimeException()
