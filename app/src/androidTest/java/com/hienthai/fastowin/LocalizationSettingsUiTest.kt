package com.hienthai.fastowin

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.hienthai.fastowin.data.preferences.AppPreferences
import com.hienthai.fastowin.localization.ProvideLocalization
import com.hienthai.fastowin.localization.resolveSavedLanguage
import com.hienthai.fastowin.ui.screens.SettingsScreen
import com.hienthai.fastowin.ui.theme.FastToWinTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class LocalizationSettingsUiTest {
    @get:Rule val composeRule = createComposeRule()

    @Test
    fun appearanceHasNoThemeSelectorAndKeepsBoardAndFontSettings() {
        renderSettings()
        composeRule.onNodeWithText("Màu bàn số").assertDoesNotExist()
        composeRule.onNodeWithText("Chủ đề ứng dụng").assertDoesNotExist()
        composeRule.onNodeWithText("Sáng").assertDoesNotExist()
        composeRule.onNodeWithText("Cỡ chữ").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun selectionUpdatesTitleClosesDialogAndKeepsScrollPosition() {
        val preferences = renderSettings()
        composeRule.onNodeWithTag("language_setting").performScrollTo().performClick()
        composeRule.onNodeWithTag("language_option_en").performScrollTo().performClick()
        composeRule.onNodeWithText("Settings").assertIsDisplayed()
        composeRule.onNodeWithTag("language_dialog").assertDoesNotExist()
        composeRule.onNodeWithTag("language_setting").assertIsDisplayed()
        composeRule.runOnIdle { assertEquals("en", preferences.value.languageCode) }
        composeRule.onNodeWithTag("language_setting").performClick()
        composeRule.onNodeWithTag("language_option_en").assertIsSelected()
    }

    @Test
    fun onlyVietnameseEnglishAndSystemModesAreSelectable() {
        val preferences = renderSettings()
        composeRule.onNodeWithTag("language_setting").performScrollTo().performClick()
        listOf("system", "vi", "en").forEach {
            composeRule.onNodeWithTag("language_option_$it").performScrollTo().assertIsDisplayed()
        }
        listOf("zh-Hans", "ja", "ko", "es", "pt-BR", "fr", "de", "id", "th", "ru").forEach {
            composeRule.onNodeWithTag("language_option_$it").assertDoesNotExist()
        }
        composeRule.onNodeWithTag("language_option_system").performScrollTo().performClick()
        composeRule.onNodeWithText("Cài đặt").assertIsDisplayed()
        composeRule.runOnIdle { assertEquals("system", preferences.value.languageCode) }
    }

    @Test
    fun closingWithoutSelectionDoesNotChangePreferences() {
        val preferences = renderSettings()
        composeRule.onNodeWithTag("language_setting").performScrollTo().performClick()
        composeRule.onNodeWithTag("language_close").performScrollTo().performClick()
        composeRule.onNodeWithTag("language_dialog").assertDoesNotExist()
        composeRule.runOnIdle { assertEquals("vi", preferences.value.languageCode) }
    }

    @Test
    fun unsupportedSystemLocaleFallsBackToEnglish() {
        renderSettings(systemLanguageTags = listOf("ja-JP"))

        composeRule.onNodeWithTag("language_setting").performScrollTo().performClick()
        // Dòng "Theo hệ thống" ghi tên ngôn ngữ thật sự được dùng (tiếng Nhật không hỗ trợ nên về English).
        composeRule.onNodeWithTag("language_option_system").performScrollTo()
            .assertIsDisplayed()
            .assert(hasText("English", substring = true))
    }

    @Test
    fun unsupportedLegacySelectionIsShownAsEnglishInsteadOfSystem() {
        renderSettings(initialLanguageCode = "ja", systemLanguageTags = listOf("vi-VN"))

        composeRule.onNodeWithTag("language_setting").performScrollTo().performClick()
        composeRule.onNodeWithTag("language_option_en").assertIsSelected()
    }

    private fun renderSettings(
        initialLanguageCode: String = "vi",
        systemLanguageTags: List<String> = listOf("vi-VN")
    ): androidx.compose.runtime.MutableState<AppPreferences> {
        val preferences = mutableStateOf(AppPreferences(languageCode = initialLanguageCode))
        composeRule.setContent {
            ProvideLocalization(resolveSavedLanguage(preferences.value.languageCode, listOf("vi-VN"))) {
                FastToWinTheme(preferences.value) {
                    SettingsScreen(
                        preferences = preferences.value,
                        onPreferencesChange = { preferences.value = it },
                        onPreviewSound = {}, onOpenTutorial = {}, onBack = {},
                        systemLanguageTags = systemLanguageTags,
                    )
                }
            }
        }
        return preferences
    }
}
