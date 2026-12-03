package com.hienthai.fastowin

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.StateRestorationTester
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.v2.runComposeUiTest
import com.hienthai.fastowin.data.network.InMemoryAuthSessionStore
import com.hienthai.fastowin.data.network.InMemoryResumeTokenStore
import com.hienthai.fastowin.data.preferences.AppPreferences
import com.hienthai.fastowin.data.preferences.InMemoryAppPreferencesStore
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class AppStateRestorationUiTest {
    @Test
    fun signedOutOffline_offersNoGuestOrPracticeEntry_acrossRestoration() = runComposeUiTest {
        val restorationTester = StateRestorationTester(this)
        val preferencesStore = InMemoryAppPreferencesStore(AppPreferences(languageCode = "vi"))

        restorationTester.setContent {
            FastToWinApp(
                serverUrl = "ws://127.0.0.1:1/game",
                resumeTokenStore = InMemoryResumeTokenStore(),
                authSessionStore = InMemoryAuthSessionStore(),
                preferencesStore = preferencesStore,
                devicePlatform = "android-test"
            )
        }
        // Wait for the deliberately unreachable backend to show Offline.
        waitUntil(timeoutMillis = 10_000) {
            onAllNodesWithTag("offline_screen").fetchSemanticsNodes().size == 1
        }
        // Guest play was removed: signed-out players can only retry, never enter a guest session.
        onNodeWithText("LUYỆN TẬP OFFLINE").assertDoesNotExist()
        onNodeWithText("Chơi với tư cách khách").assertDoesNotExist()

        restorationTester.emulateSaveAndRestore()
        waitUntil(timeoutMillis = 10_000) {
            onAllNodesWithTag("offline_screen").fetchSemanticsNodes().size == 1
        }
        onNodeWithTag("offline_screen").assertIsDisplayed()
        onAllNodesWithTag("mode_select_challenge_code").fetchSemanticsNodes().let { check(it.isEmpty()) }
    }
}
