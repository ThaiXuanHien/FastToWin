package com.hienthai.fastowin.screenshot

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.ProvideLocalization
import com.hienthai.fastowin.protocol.MissionClaimState
import com.hienthai.fastowin.protocol.MissionReward
import com.hienthai.fastowin.protocol.NewbieMissionCodes
import com.hienthai.fastowin.protocol.NewbieMissionView
import com.hienthai.fastowin.state.MissionState
import com.hienthai.fastowin.ui.components.A1SkyBackdrop
import com.hienthai.fastowin.ui.screens.ProfileSection
import com.hienthai.fastowin.ui.screens.ProfileSectionScreen
import com.hienthai.fastowin.ui.theme.FastToWinTheme

/** #195: tab "Tân thủ" — có thể nhận lên đầu, đang làm ở giữa (Vòng quay 50 lần có thanh x/50), đã nhận cuối. */
private fun newbieRows(): List<NewbieMissionView> {
    val basic = MissionReward(xp = 20, gold = 100)
    return listOf(
        NewbieMissionView(NewbieMissionCodes.FRIEND, basic, MissionClaimState.CLAIMABLE, 1, 1),
        NewbieMissionView(NewbieMissionCodes.INVITE, MissionReward(gold = 100, gems = 2), MissionClaimState.IN_PROGRESS),
        NewbieMissionView(NewbieMissionCodes.CHALLENGE, basic, MissionClaimState.IN_PROGRESS),
        NewbieMissionView(NewbieMissionCodes.CLAN, basic, MissionClaimState.IN_PROGRESS),
        NewbieMissionView(NewbieMissionCodes.WHEEL_50, MissionReward(xp = 50, gold = 300, gems = 3), MissionClaimState.IN_PROGRESS, 12, 50),
        NewbieMissionView(NewbieMissionCodes.DONATE, basic, MissionClaimState.IN_PROGRESS),
        NewbieMissionView(NewbieMissionCodes.PURCHASE, MissionReward(xp = 50, gold = 500), MissionClaimState.IN_PROGRESS),
        NewbieMissionView(NewbieMissionCodes.AVATAR, basic, MissionClaimState.CLAIMED, 1, 1),
        NewbieMissionView(NewbieMissionCodes.RANKED, basic, MissionClaimState.CLAIMED, 1, 1),
        NewbieMissionView(NewbieMissionCodes.WHEEL, basic, MissionClaimState.CLAIMED, 1, 1),
    )
}

@Composable
private fun NewbieFrame(language: AppLanguage, tab: Int) = ProvideLocalization(language) {
    FastToWinTheme {
        A1SkyBackdrop(Modifier.fillMaxSize(), showHills = false) {
            ProfileSectionScreen(
                state = ArcadeScreenshotFixtures.homeState(), profile = ArcadeScreenshotFixtures.profile(), section = ProfileSection.MISSIONS,
                isExternalProfile = false, canEdit = true, onBack = {}, onRefresh = {}, onOpenMatchDetail = {}, onCloseMatchDetail = {},
                onEquipCosmetics = { _, _ -> }, onClaimMissionReward = {}, onSave = { _, _ -> }, onOpenNotifications = {},
                missionState = MissionState(items = designMissions(), newbie = newbieRows()),
                onNewbieMissionAction = {},
                nowEpochMillis = { missionsNow },
                missionsInitialTab = tab
            )
        }
    }
}

@PreviewTest
@Preview(name = "small_360", widthDp = 360, heightDp = 1180)
@Preview(name = "design_390", widthDp = 390, heightDp = 1180)
@Composable
fun newbieMissionsVietnamese() = NewbieFrame(AppLanguage.VIETNAMESE, 2)

@PreviewTest
@Preview(name = "small_360", widthDp = 360, heightDp = 1180)
@Composable
fun newbieMissionsEnglish() = NewbieFrame(AppLanguage.ENGLISH, 2)

@PreviewTest
@Preview(name = "small_360_daily", widthDp = 360, heightDp = 780)
@Composable
fun newbieMissionsDailyTabs() = NewbieFrame(AppLanguage.VIETNAMESE, 0)
