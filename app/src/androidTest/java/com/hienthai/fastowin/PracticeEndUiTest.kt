package com.hienthai.fastowin

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import com.hienthai.fastowin.data.preferences.AppPreferences
import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.ProvideLocalization
import com.hienthai.fastowin.navigation.GameMode
import com.hienthai.fastowin.state.createPracticeChallenge
import com.hienthai.fastowin.ui.screens.PracticeScreen
import com.hienthai.fastowin.ui.theme.FastToWinTheme
import org.junit.Assert.assertEquals
import org.junit.Test

/** Leaving a practice round mid-game must show the result screen, not jump straight home. */
@OptIn(ExperimentalTestApi::class)
class PracticeEndUiTest {
    private val quiet = AppPreferences(soundEnabled = false, vibrationEnabled = false, visualEffectsEnabled = false)

    @Test
    fun headerBack_afterPlaying_showsResultInsteadOfLeaving() = runComposeUiTest {
        var exits = 0
        setContent {
            ProvideLocalization(AppLanguage.VIETNAMESE) {
                FastToWinTheme {
                    PracticeScreen(
                        mode = GameMode.ORDER,
                        challenge = createPracticeChallenge(GameMode.ORDER, seed = 0x12345678),
                        preferences = quiet,
                        onBack = { exits++ }
                    )
                }
            }
        }
        onNodeWithTag("game_number_1").performClick()
        waitForIdle()
        onNodeWithContentDescription("Quay lại").performClick()
        waitForIdle()
        onNodeWithTag("practice_result").assertIsDisplayed()
        runOnIdle { assertEquals(0, exits) }

        // From the result screen the same Back leaves.
        onNodeWithContentDescription("Quay lại").performClick()
        runOnIdle { assertEquals(1, exits) }
    }

    @Test
    fun headerBack_beforePlaying_leavesImmediately() = runComposeUiTest {
        var exits = 0
        setContent {
            ProvideLocalization(AppLanguage.VIETNAMESE) {
                FastToWinTheme {
                    PracticeScreen(
                        mode = GameMode.ORDER,
                        challenge = createPracticeChallenge(GameMode.ORDER, seed = 0x12345678),
                        preferences = quiet,
                        onBack = { exits++ }
                    )
                }
            }
        }
        onNodeWithContentDescription("Quay lại").performClick()
        runOnIdle { assertEquals(1, exits) }
    }
}
