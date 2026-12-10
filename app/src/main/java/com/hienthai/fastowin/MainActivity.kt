package com.hienthai.fastowin

import android.os.Bundle
import android.content.Intent
import androidx.compose.runtime.CompositionLocalProvider
import com.hienthai.fastowin.platform.LocalAndroidRewardedAdConfiguration
import com.hienthai.fastowin.platform.RewardedAdConfiguration
import com.hienthai.fastowin.platform.RewardedAdMode
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.hienthai.fastowin.data.network.AndroidResumeTokenStore
import com.hienthai.fastowin.data.network.AndroidAuthSessionStore
import com.hienthai.fastowin.data.preferences.AndroidAppPreferencesStore
import com.hienthai.fastowin.platform.AppDeepLinkRouter
import com.hienthai.fastowin.platform.CARD_EVENT_DEEP_LINK
import com.hienthai.fastowin.state.localAuthDiagnosticSink

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        )
        val tokenStore = AndroidResumeTokenStore(applicationContext)
        val authSessionStore = AndroidAuthSessionStore(applicationContext)
        val preferencesStore = AndroidAppPreferencesStore(applicationContext)
        val authDiagnostics = localAuthDiagnosticSink(BuildConfig.AUTH_DIAGNOSTICS_ENABLED) {
            android.util.Log.i("FTWAuthQA", it)
        }
        val pushBridge = AndroidPushBridge(this)
        intent?.let(::handleLaunchIntent)
        InstallReferrerInvite.readOnce(applicationContext)
        val adMode = BuildConfig.ADMOB_MODE.takeIf { it.isNotEmpty() }
            ?.let { value -> RewardedAdMode.entries.firstOrNull { it.name.equals(value, ignoreCase = true) } }
            ?: if (BuildConfig.DEBUG && BuildConfig.APP_ENV == "dev") RewardedAdMode.SIMULATED else RewardedAdMode.DISABLED
        val adConfiguration = RewardedAdConfiguration(adMode, BuildConfig.ADMOB_APP_ID, BuildConfig.ADMOB_AD_UNIT_ID,
            BuildConfig.ADMOB_TEST_DEVICE_IDS.split(',').filter(String::isNotBlank))
        setContent {
            CompositionLocalProvider(LocalAndroidRewardedAdConfiguration provides adConfiguration) {
            FastToWinApp(
                serverUrl = BuildConfig.GAME_SERVER_URL,
                resumeTokenStore = tokenStore,
                authSessionStore = authSessionStore,
                preferencesStore = preferencesStore,
                devicePlatform = "android",
                authDiagnosticSink = authDiagnostics,
                pushBridge = pushBridge,
                // #215: marks "fully drawn" for Play vitals and the startup Macrobenchmark.
                onStartupComplete = { reportFullyDrawn() }
            )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent) {
        val destination = intent.getStringExtra(PUSH_DESTINATION)
        if (destination != null) intent.removeExtra(PUSH_DESTINATION)
        if (destination == PUSH_INBOX_PATH) {
            AppDeepLinkRouter.openUri("fasttowin://notifications")
        } else if (destination == PUSH_CARD_EVENT_PATH) {
            AppDeepLinkRouter.openUri(CARD_EVENT_DEEP_LINK)
        } else {
            intent.dataString?.let(AppDeepLinkRouter::openUri)
        }
    }
}
