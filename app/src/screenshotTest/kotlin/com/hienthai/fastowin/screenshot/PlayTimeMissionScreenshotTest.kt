package com.hienthai.fastowin.screenshot

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.hienthai.fastowin.data.preferences.AppPreferences
import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.ProvideLocalization
import com.hienthai.fastowin.platform.SilentWheelSoundPlayer
import com.hienthai.fastowin.protocol.*
import com.hienthai.fastowin.state.LuckyWheelUiState
import com.hienthai.fastowin.state.MissionState
import com.hienthai.fastowin.ui.components.A1SkyBackdrop
import com.hienthai.fastowin.ui.components.LocalAvatarFramePreview
import com.hienthai.fastowin.ui.screens.LuckyWheelAdUi
import com.hienthai.fastowin.ui.screens.LuckyWheelPlayer
import com.hienthai.fastowin.ui.screens.LuckyWheelScreen
import com.hienthai.fastowin.ui.screens.ProfileSection
import com.hienthai.fastowin.ui.screens.ProfileSectionScreen
import com.hienthai.fastowin.ui.theme.FastToWinTheme

/*
 * ADR 0006, matching docs/design/nhiem-vu-online (boards OtDaily, OtClaim10, OtTier60, OtDialog, OtAllDone, OtWheelBonus).
 */

private fun pt(id: String, minutes: Int, playedSeconds: Int, reward: MissionReward, claimed: Boolean = false, difficulty: MissionDifficulty = MissionDifficulty.EASY): MissionInstanceView {
    val target = minutes * 60
    val progress = playedSeconds.coerceAtMost(target)
    val state = when { claimed -> MissionClaimState.CLAIMED; progress >= target -> MissionClaimState.CLAIMABLE; else -> MissionClaimState.IN_PROGRESS }
    return MissionInstanceView(id, "DAILY_PLAY_TIME_$minutes", MissionScope.PERSONAL, MissionAction.PLAY_TIME, MissionCadence.DAILY, difficulty,
        "2026-12-20", "2026-12-21", target, progress, 0, reward, state, "MissionActionPLAY_TIME", mapOf("target" to "$minutes"))
}

private fun playTime(minutes: Int, claimed: Int) = listOf(
    pt("pt10", 10, minutes * 60, MissionReward(xp = 20, gold = 100), claimed >= 1),
    pt("pt30", 30, minutes * 60, MissionReward(xp = 40, gold = 200), claimed >= 2, MissionDifficulty.NORMAL),
    pt("pt60", 60, minutes * 60, MissionReward(xp = 60, gold = 300, wheelSpins = 1), claimed >= 3, MissionDifficulty.HARD)
)

private fun other(id: String, action: MissionAction, target: Int, progress: Int, reward: MissionReward, claimed: Boolean = false) = MissionInstanceView(
    id, id, MissionScope.PERSONAL, action, MissionCadence.DAILY, MissionDifficulty.EASY, "2026-12-20", "2026-12-21", target, progress, 0, reward,
    when { claimed -> MissionClaimState.CLAIMED; progress >= target -> MissionClaimState.CLAIMABLE; else -> MissionClaimState.IN_PROGRESS },
    "MissionAction${action.name}", emptyMap()
)

private fun ad(watched: Boolean) = other("ad", MissionAction.WATCH_AD, 1, if (watched) 1 else 0, MissionReward(xp = 10, gold = 50), claimed = watched)
private fun play5(done: Int) = other("play5", MissionAction.PLAY, 5, done, MissionReward(gold = 150), claimed = done >= 5)

@Composable
private fun MissionsFrame(items: List<MissionInstanceView>, language: AppLanguage = AppLanguage.VIETNAMESE, receipt: MissionClaimResponse? = null) =
    ProvideLocalization(language) {
        FastToWinTheme {
            A1SkyBackdrop(Modifier.fillMaxSize(), showHills = false) {
                ProfileSectionScreen(
                    state = ArcadeScreenshotFixtures.homeState(), profile = ArcadeScreenshotFixtures.profile(), section = ProfileSection.MISSIONS,
                    isExternalProfile = false, canEdit = true, onBack = {}, onRefresh = {}, onOpenMatchDetail = {}, onCloseMatchDetail = {},
                    onEquipCosmetics = { _, _ -> }, onClaimMissionReward = {}, onSave = { _, _ -> }, onOpenNotifications = {},
                    missionState = MissionState(items = items, lastClaimedReward = receipt),
                    onWatchAdMission = {}, onOpenWheel = {},
                    nowEpochMillis = { missionsNow }
                )
            }
        }
    }

@PreviewTest
@Preview(name = "pt_daily_360", widthDp = 360, heightDp = 900)
@Preview(name = "pt_daily_large_text_360", widthDp = 360, heightDp = 1200, fontScale = 1.6f)
@Composable
fun playTimeDaily() = MissionsFrame(playTime(7, 0) + ad(false) + play5(3))

@PreviewTest
@Preview(name = "pt_daily_en_360", widthDp = 360, heightDp = 900)
@Composable
fun playTimeDailyEnglish() = MissionsFrame(playTime(7, 0) + ad(false) + play5(3), AppLanguage.ENGLISH)

@PreviewTest
@Preview(name = "pt_claim10_360", widthDp = 360, heightDp = 900)
@Composable
fun playTimeClaim10() = MissionsFrame(playTime(12, 0) + ad(true) + play5(5))

@PreviewTest
@Preview(name = "pt_tier60_360", widthDp = 360, heightDp = 800)
@Composable
fun playTimeTier60() = MissionsFrame(playTime(63, 2) + ad(true))

@PreviewTest
@Preview(name = "pt_dialog_360", widthDp = 360, heightDp = 800)
@Composable
fun playTimeDialog() = MissionsFrame(playTime(63, 3) + ad(true), receipt = MissionClaimResponse("pt60", MissionClaimState.CLAIMED, MissionReward(xp = 60, gold = 300, wheelSpins = 1)))

@PreviewTest
@Preview(name = "pt_dialog_en_360", widthDp = 360, heightDp = 800)
@Composable
fun playTimeDialogEnglish() = MissionsFrame(playTime(63, 3) + ad(true), AppLanguage.ENGLISH,
    MissionClaimResponse("pt60", MissionClaimState.CLAIMED, MissionReward(xp = 60, gold = 300, wheelSpins = 1)))

@PreviewTest
@Preview(name = "pt_all_done_360", widthDp = 360, heightDp = 800)
@Composable
fun playTimeAllDone() = MissionsFrame(playTime(71, 3) + ad(true) + play5(5))

private const val PT_NOW = 1796435247000L
private const val PT_RESET = 1796454000000L

private val ptSlots = listOf(
    LuckyWheelSlot(LuckyWheelRewardKind.GOLD, 3600, amount = 100),
    LuckyWheelSlot(LuckyWheelRewardKind.XP, 2000, amount = 25),
    LuckyWheelSlot(LuckyWheelRewardKind.GEMS, 500, amount = 1),
    LuckyWheelSlot(LuckyWheelRewardKind.GOLD, 1500, amount = 200),
    LuckyWheelSlot(LuckyWheelRewardKind.XP, 1200, amount = 50),
    LuckyWheelSlot(LuckyWheelRewardKind.GOLD, 900, amount = 500),
    LuckyWheelSlot(LuckyWheelRewardKind.GEMS, 150, amount = 5),
    LuckyWheelSlot(LuckyWheelRewardKind.COSMETIC, 150, frameId = "frame_lucky_wheel", titleId = "title_lucky_wheel", duplicateGems = 10)
)

@Composable
private fun WheelBonus(language: AppLanguage) {
    com.hienthai.fastowin.data.cosmetics.ServerTitleCatalog.update(listOf(TitleDefinition("title_lucky_wheel", "May Mắn", "Lucky")))
    ProvideLocalization(language) {
        FastToWinTheme(preferences = AppPreferences(visualEffectsEnabled = false, soundEnabled = false, vibrationEnabled = false)) {
            CompositionLocalProvider(LocalAvatarFramePreview provides screenshotFramePainter) {
                A1SkyBackdrop(Modifier.fillMaxSize(), showHills = true) {
                    LuckyWheelScreen(
                        state = LuckyWheelUiState(
                            view = LuckyWheelStateResponse(
                                available = true, configVersion = 1, slots = ptSlots, freeSpinsLeft = 0, adSpinsLeft = 3, adSpinsPerDay = 3,
                                nextResetEpochMillis = PT_RESET, serverNowEpochMillis = PT_NOW, boughtSpins = 2,
                                spinPriceGems = LUCKY_WHEEL_SPIN_PRICE_GEMS, bonusSpins = 1
                            ),
                            loaded = true
                        ),
                        ad = LuckyWheelAdUi(supported = true), player = LuckyWheelPlayer("HienTX", "player_blue", ""), sounds = SilentWheelSoundPlayer,
                        onBack = {}, onRefresh = {}, onSpin = {}, onWatchAd = {}, onLanded = {}, onDismissResult = {}, onEquipFrame = {}, onDismissError = {},
                        animate = false, frozenNow = PT_NOW
                    )
                }
            }
        }
    }
}

@PreviewTest
@Preview(name = "pt_wheel_bonus_360", widthDp = 360, heightDp = 800)
@Composable
fun playTimeWheelBonus() = WheelBonus(AppLanguage.VIETNAMESE)

@PreviewTest
@Preview(name = "pt_wheel_bonus_en_360", widthDp = 360, heightDp = 800)
@Composable
fun playTimeWheelBonusEnglish() = WheelBonus(AppLanguage.ENGLISH)
