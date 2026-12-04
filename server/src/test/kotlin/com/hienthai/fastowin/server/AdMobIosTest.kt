package com.hienthai.fastowin.server

import com.hienthai.fastowin.protocol.*
import com.hienthai.fastowin.server.ads.*
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class AdMobIosTest {
    private val iosUnit = "ca-app-pub-1234567890123456/2222222222"
    private fun fixture(android: String? = "ca-app-pub-1234567890123456/1234567890", ios: String? = iosUnit) = AdMobFixture().let { f ->
        f to AdMobService(AdMobConfiguration(android, ios), f.repository, f.quota, f.verifier, { f.now }, rewardedAdAvailability = f.availability)
    }

    @Test fun `iOS session uses the iOS unit and grants two under the iOS provider`() = runTest {
        val (f, service) = fixture()
        val session = service.prepare("owner", "ios-1", RewardedAdPlatform.IOS)
        assertEquals(iosUnit, session.adUnitId)
        service.callback(f.signed(session.customData, unit = "2222222222"))
        val granted = assertNotNull(service.status("owner", session.sessionId))
        assertEquals(RewardedAdSessionStatus.GRANTED, granted.status)
        assertEquals(12, granted.quota?.remainingMatches)
        val verifier = AdMobRewardedAdVerifier(f.repository)
        assertNotNull(verifier.verify("owner", RewardedAdProvider.ADMOB_IOS, "abcdef1234", session.sessionId))
        // The receipt cannot be replayed under the other store provider.
        assertNull(verifier.verify("owner", RewardedAdProvider.ADMOB_ANDROID, "abcdef1234", session.sessionId))
        assertEquals(RewardedAdBonusStatus.ALREADY_GRANTED, f.quota.grantRewardedAd("owner", RewardedAdProvider.ADMOB_IOS, "abcdef1234", f.now).status)
        assertNotNull(configuredRewardedAdVerifier("prod", verifier).verify("owner", RewardedAdProvider.ADMOB_IOS, "abcdef1234", session.sessionId))
    }

    @Test fun `callbacks from the other platform unit never grant`() = runTest {
        val (f, service) = fixture()
        val ios = service.prepare("owner", "ios-2", RewardedAdPlatform.IOS)
        assertFailsWith<AdMobInvalidRequest> { service.callback(f.signed(ios.customData, unit = "1234567890")) }
        val android = service.prepare("owner", "android-2")
        assertFailsWith<AdMobInvalidRequest> { service.callback(f.signed(android.customData, unit = "2222222222", tx = "abcdef9999")) }
        assertEquals(0, f.quota.getSnapshot("owner", f.now).bonusMatchesGranted)
    }

    @Test fun `a platform without a unit is unavailable and request IDs cannot switch platform`() = runTest {
        val (_, iosOnly) = fixture(android = null)
        assertFailsWith<AdMobUnavailable> { iosOnly.prepare("owner", "a") }
        iosOnly.prepare("owner", "b", RewardedAdPlatform.IOS)
        val (_, both) = fixture()
        both.prepare("owner", "b", RewardedAdPlatform.IOS)
        assertFailsWith<AdMobInvalidRequest> { both.prepare("owner", "b", RewardedAdPlatform.ANDROID) }
        val (_, androidOnly) = fixture(ios = null)
        assertFailsWith<AdMobUnavailable> { androidOnly.prepare("owner", "c", RewardedAdPlatform.IOS) }
    }

    @Test fun `environment configuration enables each platform by its unit`() {
        val base = mapOf("FASTTOWIN_ADMOB_ENABLED" to "true")
        assertNull(AdMobConfiguration.fromEnvironment("dev", false, emptyMap()))
        assertFailsWith<IllegalArgumentException> { AdMobConfiguration.fromEnvironment("dev", false, base) }
        val ios = assertNotNull(AdMobConfiguration.fromEnvironment("prod", true, base + ("FASTTOWIN_ADMOB_IOS_AD_UNIT_ID" to iosUnit)))
        assertNull(ios.unitFor(RewardedAdPlatform.ANDROID)); assertEquals(iosUnit, ios.unitFor(RewardedAdPlatform.IOS))
        assertFailsWith<IllegalArgumentException> { AdMobConfiguration(iosUnit, iosUnit) }
        assertFailsWith<IllegalArgumentException> { AdMobConfiguration(null, "ca-app-pub-1/2") }
    }

    @Test fun `old clients without platform decode as Android`() {
        assertEquals(RewardedAdPlatform.ANDROID, kotlinx.serialization.json.Json.decodeFromString<RewardedAdSessionRequest>("""{"requestId":"r"}""").platform)
        assertEquals(RewardedAdPlatform.IOS, kotlinx.serialization.json.Json.decodeFromString<RewardedAdSessionRequest>("""{"requestId":"r","platform":"IOS"}""").platform)
    }

    @Test fun `granted snapshots list only the platforms with a configured unit`() = runTest {
        assertEquals(listOf(RewardedAdPlatform.ANDROID, RewardedAdPlatform.IOS), AdMobConfiguration("ca-app-pub-1234567890123456/1234567890", iosUnit).platforms)
        assertEquals(listOf(RewardedAdPlatform.IOS), AdMobConfiguration(null, iosUnit).platforms)
        val (f, service) = fixture(android = null)
        val session = service.prepare("owner", "ios-platforms", RewardedAdPlatform.IOS)
        service.callback(f.signed(session.customData, unit = "2222222222"))
        assertEquals(listOf(RewardedAdPlatform.IOS), service.status("owner", session.sessionId)?.quota?.rewardedAdPlatforms)
    }
}
