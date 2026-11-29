package com.hienthai.fastowin.screenshot

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.ProvideLocalization
import com.hienthai.fastowin.ui.screens.SplashScreen
import com.hienthai.fastowin.ui.theme.FastToWinTheme

@PreviewTest
@Preview(name = "design_390", widthDp = 390, heightDp = 844)
@Preview(name = "small_large_text", widthDp = 360, heightDp = 740, fontScale = 1.6f)
@Composable
fun splashA1() = ProvideLocalization(AppLanguage.VIETNAMESE) {
    FastToWinTheme { SplashScreen(versionLabel = "1.1.0") }
}
