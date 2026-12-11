package com.hienthai.fastowin.screenshot

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.hienthai.fastowin.data.preferences.AppPreferences
import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.ProvideLocalization
import com.hienthai.fastowin.navigation.GameMode
import com.hienthai.fastowin.ui.screens.GuestLobbyScreen
import com.hienthai.fastowin.ui.screens.PlayFirstWelcomeScreen
import com.hienthai.fastowin.ui.screens.SignupPromptReason
import com.hienthai.fastowin.ui.screens.SignupPromptSheet
import com.hienthai.fastowin.ui.theme.FastToWinTheme

/** ADR 0005 "Chơi trước, đăng ký sau": welcome, guest lobby and the two sign-up sheets. */
@Composable
private fun PfFrame(language: AppLanguage = AppLanguage.VIETNAMESE, content: @Composable () -> Unit) {
    ProvideLocalization(language) {
        FastToWinTheme(preferences = AppPreferences(visualEffectsEnabled = false, soundEnabled = false, vibrationEnabled = false)) { content() }
    }
}

private val record = mapOf(GameMode.ORDER.name to 38_200L)

@PreviewTest
@Preview(name = "welcome_vi_360", widthDp = 360, heightDp = 800)
@Preview(name = "welcome_vi_430", widthDp = 430, heightDp = 932)
@Composable
fun playFirstWelcome() = PfFrame { PlayFirstWelcomeScreen(onPlayNow = {}, onLogin = {}, languageCode = "vi", onLanguageSelected = {}) }

@PreviewTest
@Preview(name = "welcome_en_360", widthDp = 360, heightDp = 800)
@Composable
fun playFirstWelcomeEnglish() = PfFrame(AppLanguage.ENGLISH) {
    PlayFirstWelcomeScreen(onPlayNow = {}, onLogin = {}, languageCode = "en", onLanguageSelected = {})
}

@PreviewTest
@Preview(name = "guest_lobby_vi_360", widthDp = 360, heightDp = 800)
@Preview(name = "guest_lobby_vi_768", widthDp = 768, heightDp = 1024)
@Composable
fun playFirstGuestLobby() = PfFrame { GuestLobbyScreen(bestMillis = record, onPractice = {}, onNeedAccount = {}, onTutorial = {}) }

@PreviewTest
@Preview(name = "guest_lobby_new_en_360", widthDp = 360, heightDp = 800)
@Composable
fun playFirstGuestLobbyNewEnglish() = PfFrame(AppLanguage.ENGLISH) {
    GuestLobbyScreen(bestMillis = emptyMap(), onPractice = {}, onNeedAccount = {}, onTutorial = {})
}

@PreviewTest
@Preview(name = "invite_sheet_vi_360", widthDp = 360, heightDp = 800)
@Composable
fun playFirstInviteSheet() = PfFrame {
    GuestLobbyScreen(bestMillis = record, onPractice = {}, onNeedAccount = {}, onTutorial = {})
    SignupPromptSheet(SignupPromptReason.AFTER_PRACTICE, onCreateAccount = {}, onLogin = {}, onDismiss = {})
}

@PreviewTest
@Preview(name = "required_sheet_vi_360", widthDp = 360, heightDp = 800)
@Composable
fun playFirstRequiredSheet() = PfFrame {
    GuestLobbyScreen(bestMillis = record, onPractice = {}, onNeedAccount = {}, onTutorial = {})
    SignupPromptSheet(SignupPromptReason.ONLINE_PLAY, onCreateAccount = {}, onLogin = {}, onDismiss = {})
}
