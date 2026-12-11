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
import com.hienthai.fastowin.ui.components.A1SkyBackdrop
import com.hienthai.fastowin.ui.components.LocalAvatarFramePreview
import com.hienthai.fastowin.ui.screens.LobbyScreen
import com.hienthai.fastowin.ui.screens.LocalLuckyWheel
import com.hienthai.fastowin.ui.screens.LuckyWheelAdUi
import com.hienthai.fastowin.ui.screens.LuckyWheelBinding
import com.hienthai.fastowin.ui.screens.LuckyWheelJackpotContent
import com.hienthai.fastowin.ui.screens.LuckyWheelPlayer
import com.hienthai.fastowin.ui.screens.LuckyWheelScreen
import com.hienthai.fastowin.ui.theme.FastToWinTheme

/*
 * Lucky wheel (#189), matching docs/design/lucky-wheel: the approved 8 slots, 1 free spin and 3 ad spins a day.
 */

private const val WHEEL_NOW = 1796435247000L // 05/12/2026, 18:47:27 VN: 05:12:33 before the reset
private const val WHEEL_RESET = 1796454000000L // 06/12/2026 00:00 VN

private val approvedSlots = listOf(
    LuckyWheelSlot(LuckyWheelRewardKind.GOLD, 3600, amount = 100),
    LuckyWheelSlot(LuckyWheelRewardKind.XP, 2000, amount = 25),
    LuckyWheelSlot(LuckyWheelRewardKind.GEMS, 500, amount = 1),
    LuckyWheelSlot(LuckyWheelRewardKind.PLAYS, 1500, amount = 2),
    LuckyWheelSlot(LuckyWheelRewardKind.XP, 1200, amount = 50),
    LuckyWheelSlot(LuckyWheelRewardKind.GOLD, 900, amount = 500),
    LuckyWheelSlot(LuckyWheelRewardKind.GEMS, 150, amount = 5),
    LuckyWheelSlot(LuckyWheelRewardKind.COSMETIC, 150, frameId = "frame_lucky_wheel", titleId = "title_lucky_wheel", duplicateGems = 10)
)

private fun spin(id: Int, source: LuckyWheelSpinSource, slot: Int, grant: LuckyWheelGrant, hoursAgo: Long) =
    LuckyWheelSpinView("spin-$id", source, slot, 1, grant, WHEEL_NOW - hoursAgo * 3_600_000L)

private val history = listOf(
    spin(5, LuckyWheelSpinSource.FREE, 5, LuckyWheelGrant(gold = 500), 10),
    spin(4, LuckyWheelSpinSource.AD, 3, LuckyWheelGrant(plays = 2), 21),
    spin(3, LuckyWheelSpinSource.AD, 0, LuckyWheelGrant(gold = 100), 21),
    spin(2, LuckyWheelSpinSource.FREE, 7, LuckyWheelGrant(gems = 20, frameId = "frame_lucky_wheel", titleId = "title_lucky_wheel", duplicateFrame = true, duplicateTitle = true), 35),
    spin(1, LuckyWheelSpinSource.FREE, 4, LuckyWheelGrant(xp = 50), 60)
)

private fun wheelState(free: Int = 1, adLeft: Int = 3, credits: Int = 0, spinning: Boolean = false, perDay: Int = 1, clanLevel: Int = 0) = LuckyWheelUiState(
    view = LuckyWheelStateResponse(
        available = true, configVersion = 1, slots = approvedSlots, freeSpinsLeft = free, adSpinsLeft = adLeft, adSpinsPerDay = 3,
        adCredits = credits, nextResetEpochMillis = WHEEL_RESET, recentSpins = history, serverNowEpochMillis = WHEEL_NOW,
        freeSpinsPerDay = perDay, clanLevel = clanLevel
    ),
    loaded = true, isSpinning = spinning
)

private val mobileAd = LuckyWheelAdUi(supported = true)
private val webAd = LuckyWheelAdUi(supported = false)

@Composable
private fun WheelFrame(language: AppLanguage = AppLanguage.VIETNAMESE, content: @Composable () -> Unit) {
    com.hienthai.fastowin.data.cosmetics.ServerTitleCatalog.update(listOf(TitleDefinition("title_lucky_wheel", "May Mắn", "Lucky")))
    ProvideLocalization(language) {
        FastToWinTheme(preferences = AppPreferences(visualEffectsEnabled = false, soundEnabled = false, vibrationEnabled = false)) {
            CompositionLocalProvider(LocalAvatarFramePreview provides screenshotFramePainter) {
                A1SkyBackdrop(Modifier.fillMaxSize(), showHills = true) { content() }
            }
        }
    }
}

@Composable
private fun Wheel(state: LuckyWheelUiState, ad: LuckyWheelAdUi = mobileAd, sheet: String? = null) = LuckyWheelScreen(
    state = state, ad = ad, player = LuckyWheelPlayer("HienTX", "player_blue", ""), sounds = SilentWheelSoundPlayer,
    onBack = {}, onRefresh = {}, onSpin = {}, onWatchAd = {}, onLanded = {}, onDismissResult = {}, onEquipFrame = {}, onDismissError = {},
    animate = false, frozenNow = WHEEL_NOW, initialSheet = sheet
)

@PreviewTest
@Preview(name = "wheel_free_vi_phone_360", widthDp = 360, heightDp = 740)
@Preview(name = "wheel_free_vi_phone_430", widthDp = 430, heightDp = 932)
@Preview(name = "wheel_free_vi_tablet_768", widthDp = 768, heightDp = 1024)
@Composable
fun luckyWheelFree() = WheelFrame { Wheel(wheelState()) }

@PreviewTest
@Preview(name = "wheel_free_en_phone_360", widthDp = 360, heightDp = 740)
@Composable
fun luckyWheelFreeEnglish() = WheelFrame(AppLanguage.ENGLISH) { Wheel(wheelState()) }

/** ADR 0004: a clan at level 3 gives a second free spin a day. */
@PreviewTest
@Preview(name = "wheel_clan_extra_vi_phone_360", widthDp = 360, heightDp = 800)
@Composable
fun luckyWheelClanExtra() = WheelFrame { Wheel(wheelState(free = 2, perDay = 2, clanLevel = 3)) }

@PreviewTest
@Preview(name = "wheel_ad_vi_phone_360", widthDp = 360, heightDp = 740)
@Composable
fun luckyWheelAd() = WheelFrame { Wheel(wheelState(free = 0, adLeft = 2)) }

/** The 1-2 s between tapping "XEM QC · QUAY" and the ad appearing: gold button with a spinner. */
@PreviewTest
@Preview(name = "wheel_ad_loading_vi_phone_360", widthDp = 360, heightDp = 740)
@Composable
fun luckyWheelAdLoading() = WheelFrame { Wheel(wheelState(free = 0, adLeft = 2), ad = LuckyWheelAdUi(supported = true, busy = true)) }

@PreviewTest
@Preview(name = "wheel_ad_loading_en_phone_360", widthDp = 360, heightDp = 740)
@Composable
fun luckyWheelAdLoadingEnglish() = WheelFrame(AppLanguage.ENGLISH) {
    Wheel(wheelState(free = 0, adLeft = 2), ad = LuckyWheelAdUi(supported = true, busy = true))
}

/** The secondary "Xem QC · thêm lượt" button under a free spin while its ad loads. */
@PreviewTest
@Preview(name = "wheel_ad_extra_loading_vi_phone_360", widthDp = 360, heightDp = 740)
@Composable
fun luckyWheelAdExtraLoading() = WheelFrame { Wheel(wheelState(free = 1, adLeft = 2), ad = LuckyWheelAdUi(supported = true, busy = true)) }

@PreviewTest
@Preview(name = "wheel_credit_vi_phone_360", widthDp = 360, heightDp = 740)
@Composable
fun luckyWheelCredit() = WheelFrame { Wheel(wheelState(free = 0, adLeft = 1, credits = 1)) }

@PreviewTest
@Preview(name = "wheel_done_vi_phone_360", widthDp = 360, heightDp = 740)
@Composable
fun luckyWheelDone() = WheelFrame { Wheel(wheelState(free = 0, adLeft = 0)) }

@PreviewTest
@Preview(name = "wheel_web_vi_desktop_1280", widthDp = 1280, heightDp = 860)
@Composable
fun luckyWheelWeb() = WheelFrame { Wheel(wheelState(free = 0, adLeft = 3), ad = webAd) }

@PreviewTest
@Preview(name = "wheel_odds_vi_phone_360", widthDp = 360, heightDp = 800)
@Composable
fun luckyWheelOdds() = WheelFrame { Wheel(wheelState(), sheet = "odds") }

@PreviewTest
@Preview(name = "wheel_history_vi_phone_360", widthDp = 360, heightDp = 800)
@Composable
fun luckyWheelHistory() = WheelFrame { Wheel(wheelState(free = 0, adLeft = 1), sheet = "history") }

@PreviewTest
@Preview(name = "wheel_jackpot_vi_phone_360", widthDp = 360, heightDp = 740)
@Composable
fun luckyWheelJackpot() = WheelFrame {
    LuckyWheelJackpotContent(LuckyWheelGrant(frameId = "frame_lucky_wheel", titleId = "title_lucky_wheel"), LuckyWheelPlayer("HienTX", "player_blue", ""), {}, {}, animate = false)
}

@PreviewTest
@Preview(name = "wheel_jackpot_owned_vi_phone_360", widthDp = 360, heightDp = 740)
@Composable
fun luckyWheelJackpotOwned() = WheelFrame {
    LuckyWheelJackpotContent(
        LuckyWheelGrant(gems = 20, frameId = "frame_lucky_wheel", titleId = "title_lucky_wheel", duplicateFrame = true, duplicateTitle = true),
        LuckyWheelPlayer("HienTX", "player_blue", ""), {}, {}, animate = false
    )
}

@PreviewTest
@Preview(name = "home_wheel_vi_phone_360", widthDp = 360, heightDp = 740)
@Composable
fun luckyWheelHome() = WheelFrame {
    CompositionLocalProvider(LocalLuckyWheel provides LuckyWheelBinding(available = true, hasWaitingSpin = true, onOpen = {})) {
        LobbyScreen(
            state = ArcadeScreenshotFixtures.homeState(),
            onModeSelected = {}, onStartMatchmaking = { _, _ -> }, onCancelMatchmaking = {}, onOpenRoomBrowser = {},
            onCreateRoom = { _, _, _, _ -> }, onJoinRoom = { _, _ -> }, onLeaveRoom = {}, onSetReady = {}, onKickOpponent = {},
            onRefreshRooms = {}, onOpenProfile = {}, onOpenLeaderboard = {}, onOpenFriends = {}, onOpenFriendProfile = {},
            onBackToMode = {}, onLogout = {}, isGuest = false, onUpgradeGuest = {}, onOpenNotifications = {}, onOpenClan = {},
            onOpenPractice = {}, onOpenTournament = {}, onOpenShop = {}, onShareRoom = { _, _ -> Result.success(Unit) },
            onResolveRoomLink = {}, onClaimDailyCheckIn = {}
        )
    }
}
