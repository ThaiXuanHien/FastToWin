package com.hienthai.fastowin.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.hienthai.fastowin.data.network.RewardedAdSessionGateway
import com.hienthai.fastowin.ui.components.RewardedAdAgeDialog
import kotlinx.coroutines.launch

/**
 * DISABLED (the default) and SIMULATED keep the previous behaviour: the server's DEV_SIMULATED
 * availability works in dev, anything else shows "unavailable". DEMO/TEST/LIVE use AdMob through
 * the Swift host and the server-verified session flow shared with Android.
 */
@Composable
actual fun rememberRewardedAdGateway(sessionGateway: RewardedAdSessionGateway?): RewardedAdGateway {
    val settings = remember { IosRewardedAdSettings.fromInfoPlist() }
    val storage = remember { IosRewardedAdStorage() }
    val scope = rememberCoroutineScope()
    val driver = remember(sessionGateway, settings) {
        if (sessionGateway == null || !settings.configuration.canRequest || IosRewardedAdBridge.host == null) null
        else IosRewardedAdDriver(sessionGateway.ownerId, settings, storage)
    }
    val gateway = remember(sessionGateway, driver) {
        if (driver != null && sessionGateway != null) {
            val verified = VerifiedRewardedAdGateway(sessionGateway, driver, storage, scope)
            object : RewardedAdGateway by verified {
                override val privacyOptionsRequired = driver.privacyOptionsRequired
                override fun showPrivacyOptions() {
                    if (!verified.state.value.isLoading) scope.launch { driver.showPrivacyOptions() }
                }
            }
        } else DefaultRewardedAdGateway(isWeb = false)
    }
    DisposableEffect(gateway) { onDispose(gateway::close) }
    LaunchedEffect(driver) { driver?.refreshOnLaunch() }
    if (driver != null) {
        val chooseAge by driver.ageChoiceRequested.collectAsState()
        if (chooseAge) RewardedAdAgeDialog(driver::selectAge)
    }
    return gateway
}
