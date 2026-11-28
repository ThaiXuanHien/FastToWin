package com.hienthai.fastowin.screenshot

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.ProvideLocalization
import com.hienthai.fastowin.ui.screens.OfflineScreen
import com.hienthai.fastowin.ui.screens.TutorialScreen
import com.hienthai.fastowin.ui.theme.FastToWinTheme

@Composable
private fun StatusFrame(content: @Composable () -> Unit) {
    ProvideLocalization(AppLanguage.VIETNAMESE) { FastToWinTheme { content() } }
}

@PreviewTest
@Preview(name = "design_390", widthDp = 390, heightDp = 844)
@Preview(name = "small_large_text", widthDp = 360, heightDp = 740, fontScale = 1.6f)
@Composable
fun tutorialStep1A1() = StatusFrame { TutorialScreen(onComplete = {}, onSkip = {}) }

@PreviewTest
@Preview(name = "design_390", widthDp = 390, heightDp = 844)
@Composable
fun tutorialStep2A1() = StatusFrame { TutorialScreen(onComplete = {}, onSkip = {}, initialPage = 1) }

@PreviewTest
@Preview(name = "design_390", widthDp = 390, heightDp = 844)
@Preview(name = "small_large_text", widthDp = 360, heightDp = 740, fontScale = 1.6f)
@Composable
fun tutorialStep3A1() = StatusFrame { TutorialScreen(onComplete = {}, onSkip = {}, initialPage = 2) }

@PreviewTest
@Preview(name = "design_390", widthDp = 390, heightDp = 844)
@Preview(name = "small_large_text", widthDp = 360, heightDp = 740, fontScale = 1.6f)
@Composable
fun offlineA1() = StatusFrame { OfflineScreen(onRetry = {}, onPractice = {}) }
