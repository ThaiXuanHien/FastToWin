package com.hienthai.fastowin.screenshot

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.hienthai.fastowin.data.cosmetics.ServerTitleCatalog
import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.ProvideLocalization
import com.hienthai.fastowin.protocol.CosmeticSnapshot
import com.hienthai.fastowin.protocol.CosmeticType
import com.hienthai.fastowin.protocol.TitleDefinition
import com.hienthai.fastowin.ui.components.LocalAvatarFramePreview
import com.hienthai.fastowin.ui.screens.ProfileScreen
import com.hienthai.fastowin.ui.theme.FastToWinTheme

/** Danh hiệu do admin tạo (sự kiện thẻ), tên dài tối đa 24 ký tự, hiển thị theo catalog server. */
private const val EVENT_TITLE_ID = "title_noel_2026"

@Composable
private fun ManagedTitleProfile(language: AppLanguage) {
    remember {
        ServerTitleCatalog.update(listOf(
            TitleDefinition(EVENT_TITLE_ID, "Chiến Binh Giáng Sinh 26", "Christmas Warrior 2026")
        ))
    }
    val base = ArcadeScreenshotFixtures.profile()
    val profile = base.copy(progression = base.progression.copy(cosmetics = base.progression.cosmetics
        .map { if (it.type == CosmeticType.TITLE) it.copy(equipped = false) else it } +
        CosmeticSnapshot(EVENT_TITLE_ID, "Chiến Binh Giáng Sinh 26", CosmeticType.TITLE, unlocked = true, equipped = true)))
    ProvideLocalization(language) {
        FastToWinTheme {
            CompositionLocalProvider(LocalAvatarFramePreview provides screenshotFramePainter) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    ProfileScreen(
                        serverUrl = "", state = ArcadeScreenshotFixtures.homeState().copy(profile = profile),
                        onBack = {}, onRefresh = {}, onOpenMatchDetail = {}, onCloseMatchDetail = {},
                        onEquipCosmetics = { _, _ -> }, onClaimMissionReward = {}, onSave = { _, _, _ -> },
                        canEdit = true, isAccountLoading = false, accountError = null, accountNotice = null,
                        accountSessions = emptyList(), areSessionsLoading = false, onChangePassword = { _, _ -> },
                        onDeleteAccount = {}, onClearAccountFeedback = {}, onLoadSessions = {}, onRevokeSession = {},
                        onRevokeAllSessions = {}, onLogout = {}, showBackButton = true,
                        imagePicker = { _, content -> content({}) }
                    )
                }
            }
        }
    }
}

@PreviewTest
@Preview(name = "small_360", widthDp = 360, heightDp = 740)
@Preview(name = "design_390", widthDp = 390, heightDp = 844)
@Composable
fun managedTitleProfileVietnamese() = ManagedTitleProfile(AppLanguage.VIETNAMESE)

@PreviewTest
@Preview(name = "small_large_text", widthDp = 360, heightDp = 740, fontScale = 1.6f)
@Composable
fun managedTitleProfileEnglish() = ManagedTitleProfile(AppLanguage.ENGLISH)
