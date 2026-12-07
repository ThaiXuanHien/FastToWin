package com.hienthai.fastowin.screenshot

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.tools.screenshot.PreviewTest
import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.ProvideLocalization
import com.hienthai.fastowin.protocol.DailyCheckInSnapshot
import com.hienthai.fastowin.protocol.MatchType
import com.hienthai.fastowin.protocol.MissionAction
import com.hienthai.fastowin.protocol.MissionCadence
import com.hienthai.fastowin.protocol.MissionClaimState
import com.hienthai.fastowin.protocol.MissionDifficulty
import com.hienthai.fastowin.protocol.MissionInstanceView
import com.hienthai.fastowin.protocol.MissionReward
import com.hienthai.fastowin.protocol.MissionScope
import com.hienthai.fastowin.state.MissionState
import com.hienthai.fastowin.ui.components.A1SkyBackdrop
import com.hienthai.fastowin.ui.screens.A1CheckInContent
import com.hienthai.fastowin.ui.screens.CheckInStreakTag
import com.hienthai.fastowin.ui.screens.ProfileSection
import com.hienthai.fastowin.ui.screens.ProfileSectionScreen
import com.hienthai.fastowin.ui.theme.A1Palette
import com.hienthai.fastowin.ui.theme.FastToWinTheme

/** Giống bảng thiết kế "Điểm danh": chuỗi 12 ngày, hôm nay là ngày 4 của chu kỳ, bỏ lỡ ngày 2. */
private fun designCheckIn(claimed: Boolean = false): DailyCheckInSnapshot {
    val dates = (listOf(1) + (3..25)).map { day -> "2026-11-" + day.toString().padStart(2, '0') }
    return DailyCheckInSnapshot(
        claimedToday = claimed, cycleDay = 4, todayRewardXp = 15, todayRewardGold = 80, todayRewardGems = 0,
        nextRewardXp = 20, nextRewardGold = 100, nextRewardGems = 0, currentStreak = 12, bestStreak = 21,
        totalCheckIns = 120, todayDate = "2026-11-26",
        historyDates = if (claimed) dates + "2026-11-26" else dates
    )
}

@Composable
private fun CheckInSheetFrame(claimed: Boolean) {
    ProvideLocalization(AppLanguage.VIETNAMESE) {
        FastToWinTheme {
            Box(Modifier.fillMaxSize().background(A1Palette.Scrim), contentAlignment = Alignment.BottomCenter) {
                val checkIn = designCheckIn(claimed)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(Color.White, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                        .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 24.dp)
                ) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Điểm danh",
                            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 26.sp),
                            color = A1Palette.Ink,
                            modifier = Modifier.weight(1f)
                        )
                        CheckInStreakTag(checkIn)
                    }
                    A1CheckInContent(checkIn, isClaiming = false, onClaim = {}, onOpenDetails = {})
                }
            }
        }
    }
}

@PreviewTest
@Preview(name = "design_390", widthDp = 390, heightDp = 844)
@Preview(name = "small_large_text", widthDp = 360, heightDp = 900, fontScale = 1.6f)
@Composable
fun checkInSheetA1() = CheckInSheetFrame(claimed = false)

@PreviewTest
@Preview(name = "claimed_390", widthDp = 390, heightDp = 844)
@Composable
fun checkInSheetClaimedA1() = CheckInSheetFrame(claimed = true)

private fun mission(
    id: String, action: MissionAction, difficulty: MissionDifficulty, target: Int, progress: Int,
    reward: MissionReward, state: MissionClaimState, cadence: MissionCadence = MissionCadence.DAILY,
    args: Map<String, String> = emptyMap(), accuracy: Int? = null
) = MissionInstanceView(
    id, id, MissionScope.PERSONAL, action, cadence, difficulty, "2026-11-26", "2026-11-27", target, progress, 0,
    reward, state, "MissionAction${action.name}", args, MatchType.RANKED, accuracy
)

internal fun designMissions() = listOf(
    mission("win3", MissionAction.WIN, MissionDifficulty.NORMAL, 3, 3, MissionReward(xp = 40, gold = 300, gems = 0), MissionClaimState.CLAIMABLE),
    mission("perfect", MissionAction.PERFECT_WIN, MissionDifficulty.NORMAL, 1, 0, MissionReward(xp = 30, gold = 200, gems = 0), MissionClaimState.IN_PROGRESS),
    mission("play5", MissionAction.PLAY, MissionDifficulty.EASY, 5, 3, MissionReward(xp = 0, gold = 150, gems = 0), MissionClaimState.IN_PROGRESS),
    mission("acc", MissionAction.ACCURACY, MissionDifficulty.HARD, 1, 0, MissionReward(xp = 60, gold = 0, gems = 5), MissionClaimState.IN_PROGRESS, accuracy = 100),
    mission("checkin", MissionAction.CHECK_IN, MissionDifficulty.EASY, 1, 1, MissionReward(xp = 0, gold = 50, gems = 0), MissionClaimState.CLAIMED),
    mission("w1", MissionAction.PLAY, MissionDifficulty.NORMAL, 20, 20, MissionReward(xp = 100, gold = 500, gems = 0), MissionClaimState.CLAIMED, MissionCadence.WEEKLY),
    mission("w2", MissionAction.WIN, MissionDifficulty.HARD, 10, 4, MissionReward(xp = 150, gold = 800, gems = 10), MissionClaimState.IN_PROGRESS, MissionCadence.WEEKLY),
)

/** 16:18 giờ Việt Nam của một ngày cố định → ô "Làm mới 07:42". */
internal val missionsNow: Long = run {
    val dayStartVn = 1_795_000_000_000L - (1_795_000_000_000L + 7 * 3_600_000L) % 86_400_000L
    dayStartVn + (16 * 60 + 18) * 60_000L
}

@PreviewTest
@Preview(name = "design_390", widthDp = 390, heightDp = 844)
@Preview(name = "small_large_text", widthDp = 360, heightDp = 1200, fontScale = 1.6f)
@Composable
fun missionsA1() = ProvideLocalization(AppLanguage.VIETNAMESE) {
    FastToWinTheme {
        A1SkyBackdrop(Modifier.fillMaxSize(), showHills = false) {
            ProfileSectionScreen(
                state = ArcadeScreenshotFixtures.homeState(), profile = ArcadeScreenshotFixtures.profile(), section = ProfileSection.MISSIONS,
                isExternalProfile = false, canEdit = true, onBack = {}, onRefresh = {}, onOpenMatchDetail = {}, onCloseMatchDetail = {},
                onEquipCosmetics = { _, _ -> }, onClaimMissionReward = {}, onSave = { _, _ -> }, onOpenNotifications = {},
                missionState = MissionState(items = designMissions()),
                nowEpochMillis = { missionsNow }
            )
        }
    }
}

/** #194: "Xem 1 quảng cáo" ghim đầu danh sách, nhãn "Mỗi ngày" + nút "Đi xem"; bản đã xem thì nhận thưởng. */
@Composable
private fun MissionsWatchAdFrame(watched: Boolean) = ProvideLocalization(AppLanguage.VIETNAMESE) {
    FastToWinTheme {
        A1SkyBackdrop(Modifier.fillMaxSize(), showHills = false) {
            val ad = mission("ad", MissionAction.WATCH_AD, MissionDifficulty.EASY, 1, if (watched) 1 else 0, MissionReward(xp = 10, gold = 50, gems = 0),
                if (watched) MissionClaimState.CLAIMABLE else MissionClaimState.IN_PROGRESS)
            ProfileSectionScreen(
                state = ArcadeScreenshotFixtures.homeState(), profile = ArcadeScreenshotFixtures.profile(), section = ProfileSection.MISSIONS,
                isExternalProfile = false, canEdit = true, onBack = {}, onRefresh = {}, onOpenMatchDetail = {}, onCloseMatchDetail = {},
                onEquipCosmetics = { _, _ -> }, onClaimMissionReward = {}, onSave = { _, _ -> }, onOpenNotifications = {},
                missionState = MissionState(items = listOf(ad) + designMissions()),
                onWatchAdMission = {},
                nowEpochMillis = { missionsNow }
            )
        }
    }
}

@PreviewTest
@Preview(name = "small_360", widthDp = 360, heightDp = 780)
@Composable
fun missionsWatchAdA1() = MissionsWatchAdFrame(watched = false)

@PreviewTest
@Preview(name = "small_360", widthDp = 360, heightDp = 780)
@Composable
fun missionsWatchAdClaimableA1() = MissionsWatchAdFrame(watched = true)
