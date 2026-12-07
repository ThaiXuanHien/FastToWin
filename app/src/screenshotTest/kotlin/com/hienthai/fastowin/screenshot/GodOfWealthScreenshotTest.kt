package com.hienthai.fastowin.screenshot

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.ProvideLocalization
import com.hienthai.fastowin.protocol.CosmeticSnapshot
import com.hienthai.fastowin.protocol.CosmeticType
import com.hienthai.fastowin.ui.components.GOD_OF_WEALTH_FRAME
import com.hienthai.fastowin.ui.components.GOD_OF_WEALTH_TITLE
import com.hienthai.fastowin.ui.components.GodOfWealthUnlockDialog
import com.hienthai.fastowin.ui.components.LocalAvatarFramePreview
import com.hienthai.fastowin.ui.screens.ProfileScreen
import com.hienthai.fastowin.ui.screens.AchievementDialog
import com.hienthai.fastowin.protocol.AchievementSnapshot
import com.hienthai.fastowin.protocol.MissionDifficulty
import com.hienthai.fastowin.ui.components.GOD_OF_WEALTH_ACHIEVEMENT
import com.hienthai.fastowin.ui.theme.FastToWinTheme

/** #193: hộp thoại mở khoá Thần Tài và hồ sơ khi đeo khung + danh hiệu Thần Tài. */
@Composable
private fun GodOfWealthDialogPreview(language: AppLanguage) {
    ProvideLocalization(language) {
        FastToWinTheme {
            CompositionLocalProvider(LocalAvatarFramePreview provides screenshotFramePainter) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    GodOfWealthUnlockDialog(
                        displayName = "Hiền Thái", avatarId = null, userId = null,
                        rewardGold = 1_000, rewardGems = 3, rewardXp = 200,
                        onWearNow = {}, onLater = {}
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
fun godOfWealthDialogVietnamese() = GodOfWealthDialogPreview(AppLanguage.VIETNAMESE)

@PreviewTest
@Preview(name = "small_360", widthDp = 360, heightDp = 740)
@Composable
fun godOfWealthDialogEnglish() = GodOfWealthDialogPreview(AppLanguage.ENGLISH)

@PreviewTest
@Preview(name = "design_390", widthDp = 390, heightDp = 844)
@Composable
fun godOfWealthProfile() {
    val base = ArcadeScreenshotFixtures.profile()
    val profile = base.copy(progression = base.progression.copy(cosmetics = base.progression.cosmetics
        .map { if (it.type == CosmeticType.TITLE || it.type == CosmeticType.FRAME) it.copy(equipped = false) else it } +
        CosmeticSnapshot(GOD_OF_WEALTH_FRAME, "Thần Tài", CosmeticType.FRAME, unlocked = true, equipped = true) +
        CosmeticSnapshot(GOD_OF_WEALTH_TITLE, "Thần Tài", CosmeticType.TITLE, unlocked = true, equipped = true)))
    ProvideLocalization(AppLanguage.VIETNAMESE) {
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

/** Chi tiết thành tựu Thần Tài đang tích luỹ (64.200/100k). */
@Composable
private fun GodOfWealthAchievementPreview(language: AppLanguage) {
    val achievement = AchievementSnapshot(
        code = GOD_OF_WEALTH_ACHIEVEMENT, title = "Thần Tài", description = "", unlockedAtEpochMillis = 0L,
        progress = 64_200, target = 100_000, difficulty = MissionDifficulty.ELITE,
        rewardXp = 200, rewardGold = 1_000, rewardGems = 3,
        frameId = GOD_OF_WEALTH_FRAME, titleId = GOD_OF_WEALTH_TITLE,
        titleKey = "AchievementGoldEarned100000Title", descriptionKey = "AchievementGoldEarned100000Description"
    )
    ProvideLocalization(language) {
        FastToWinTheme {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                AchievementDialog(achievement, onDismiss = {})
            }
        }
    }
}

@PreviewTest
@Preview(name = "small_360", widthDp = 360, heightDp = 740)
@Preview(name = "design_390", widthDp = 390, heightDp = 844)
@Composable
fun godOfWealthAchievementVietnamese() = GodOfWealthAchievementPreview(AppLanguage.VIETNAMESE)

@PreviewTest
@Preview(name = "small_360", widthDp = 360, heightDp = 740)
@Composable
fun godOfWealthAchievementEnglish() = GodOfWealthAchievementPreview(AppLanguage.ENGLISH)
