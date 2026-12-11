package com.hienthai.fastowin.screenshot

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.hienthai.fastowin.data.network.StoredAuthSession
import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.ProvideLocalization
import com.hienthai.fastowin.state.AuthStage
import com.hienthai.fastowin.state.AuthState
import com.hienthai.fastowin.ui.screens.AuthScreen
import com.hienthai.fastowin.ui.theme.FastToWinTheme

@Composable
private fun AuthFrame(state: AuthState) {
    ProvideLocalization(AppLanguage.VIETNAMESE) {
        FastToWinTheme {
            AuthScreen(
                state = state,
                onOpenLogin = {}, onOpenRegister = {}, onOpenPasswordReset = {},
                onLogin = { _, _ -> }, onRegister = { _, _, _, _ -> }, onUpgradeGuest = { _, _ -> },
                onRequestPasswordReset = {}, onConfirmPasswordReset = { _, _, _ -> },
                onRequestEmailVerification = {}, onConfirmEmailVerification = {},
                onBack = {}, onCancelUpgrade = {}, onCancelEmailVerification = {},
                languageCode = "vi", onLanguageSelected = {}
            )
        }
    }
}

private val unverifiedSession = StoredAuthSession(
    userId = "user-id", email = "hien@email.com", displayName = "HienTX",
    accessToken = "a", refreshToken = "r",
    accessExpiresAtEpochMillis = Long.MAX_VALUE, refreshExpiresAtEpochMillis = Long.MAX_VALUE,
    emailVerified = false
)

@PreviewTest
@Preview(name = "design_390", widthDp = 390, heightDp = 900)
@Preview(name = "small_large_text", widthDp = 360, heightDp = 740, fontScale = 1.6f)
@Composable
fun authLoginA1() = AuthFrame(AuthState(stage = AuthStage.WELCOME))

/** ADR 0005: opened from the welcome screen, so the login screen has a back button. */
@PreviewTest
@Preview(name = "login_back_360", widthDp = 360, heightDp = 800)
@Composable
fun authLoginBackA1() = AuthFrame(AuthState(stage = AuthStage.LOGIN))

@PreviewTest
@Preview(name = "design_390", widthDp = 390, heightDp = 900)
@Preview(name = "small_large_text", widthDp = 360, heightDp = 740, fontScale = 1.6f)
@Preview(name = "phone_360", widthDp = 360, heightDp = 900)
@Composable
fun authRegisterA1() = AuthFrame(AuthState(stage = AuthStage.REGISTER))

@PreviewTest
@Preview(name = "design_390", widthDp = 390, heightDp = 844)
@Composable
fun authResetRequestA1() = AuthFrame(AuthState(stage = AuthStage.RESET_PASSWORD))

@PreviewTest
@Preview(name = "design_390", widthDp = 390, heightDp = 844)
@Composable
fun authResetConfirmA1() = AuthFrame(AuthState(stage = AuthStage.RESET_PASSWORD, passwordResetEmail = "hien@email.com"))

@PreviewTest
@Preview(name = "design_390", widthDp = 390, heightDp = 844)
@Preview(name = "small_large_text", widthDp = 360, heightDp = 740, fontScale = 1.6f)
@Composable
fun authVerifyEmailA1() = AuthFrame(AuthState(stage = AuthStage.VERIFY_EMAIL, session = unverifiedSession))

@PreviewTest
@Preview(name = "design_390", widthDp = 390, heightDp = 844)
@Composable
fun authUpgradeGuestA1() = AuthFrame(AuthState(stage = AuthStage.UPGRADE_GUEST, error = "Email này đã được dùng."))
