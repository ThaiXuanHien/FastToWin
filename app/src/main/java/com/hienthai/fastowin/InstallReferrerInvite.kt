package com.hienthai.fastowin

import android.content.Context
import com.android.installreferrer.api.InstallReferrerClient
import com.android.installreferrer.api.InstallReferrerStateListener
import com.hienthai.fastowin.platform.ReferralDeepLinkRouter

/**
 * Reads Google Play's install referrer once per install (issue #187). The invite page links to
 * the store with `referrer=invite_CODE`, so a friend who installs from it gets the code filled in
 * without opening the link again. Any failure is ignored: the player can still type the code.
 */
internal object InstallReferrerInvite {
    private const val PREFS = "install_referrer"
    private const val KEY_READ = "invite_read"

    fun readOnce(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_READ, false)) return
        val client = try { InstallReferrerClient.newBuilder(context).build() } catch (_: Throwable) { return }
        try {
            client.startConnection(object : InstallReferrerStateListener {
                override fun onInstallReferrerSetupFinished(responseCode: Int) {
                    try {
                        when (responseCode) {
                            InstallReferrerClient.InstallReferrerResponse.OK -> {
                                client.installReferrer.installReferrer?.let(ReferralDeepLinkRouter::offerInstallReferrer)
                                prefs.edit().putBoolean(KEY_READ, true).apply()
                            }
                            // Not installed from Play (sideload, emulator): nothing will ever come.
                            InstallReferrerClient.InstallReferrerResponse.FEATURE_NOT_SUPPORTED ->
                                prefs.edit().putBoolean(KEY_READ, true).apply()
                            else -> Unit // SERVICE_UNAVAILABLE and friends: try again next start.
                        }
                    } catch (_: Throwable) {
                    } finally {
                        runCatching { client.endConnection() }
                    }
                }

                override fun onInstallReferrerServiceDisconnected() = Unit
            })
        } catch (_: Throwable) {
            runCatching { client.endConnection() }
        }
    }
}
