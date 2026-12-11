package com.hienthai.fastowin.screenshot

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import com.hienthai.fastowin.data.preferences.AppPreferences
import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.ProvideLocalization
import com.hienthai.fastowin.platform.RewardedAdGatewayState
import com.hienthai.fastowin.platform.SilentWheelSoundPlayer
import com.hienthai.fastowin.protocol.*
import com.hienthai.fastowin.state.LuckyWheelUiState
import com.hienthai.fastowin.ui.components.A1SkyBackdrop
import com.hienthai.fastowin.ui.components.LocalAvatarFramePreview
import com.hienthai.fastowin.ui.components.PlayQuotaExhaustedDialog
import com.hienthai.fastowin.ui.screens.BuySpinsDialog
import com.hienthai.fastowin.ui.screens.LuckyWheelAdUi
import com.hienthai.fastowin.ui.screens.LuckyWheelPlayer
import com.hienthai.fastowin.ui.screens.LuckyWheelScreen
import com.hienthai.fastowin.ui.screens.MatchTypePickerDialog
import com.hienthai.fastowin.ui.screens.ResultScreen
import com.hienthai.fastowin.ui.screens.ShopScreen
import com.hienthai.fastowin.ui.screens.ShopTab
import com.hienthai.fastowin.ui.theme.FastToWinTheme

/*
 * Ranked-only play quota, casual reward cap, Gem play packs and bought wheel spins at 360dp,
 * matching docs/design/quota-shop (canvas page 13).
 */

private const val QS_NOW = 1796435247000L
private const val QS_RESET = 1796454000000L

private fun qsQuota(consumed: Int = 2, banked: Long = 15, casual: Int = 8) = PlayQuotaSnapshot(
    quotaDate = "2026-12-05", baseMatches = 20, matchesConsumed = consumed,
    remainingMatches = (20 - consumed).coerceAtLeast(0) + banked.toInt(), nextResetAtEpochMillis = QS_RESET,
    bankedMatches = banked, casualRewardedMatches = casual, casualRewardLimit = 20
)

private val qsSlots = listOf(
    LuckyWheelSlot(LuckyWheelRewardKind.GOLD, 3600, amount = 100),
    LuckyWheelSlot(LuckyWheelRewardKind.XP, 2000, amount = 25),
    LuckyWheelSlot(LuckyWheelRewardKind.GEMS, 500, amount = 1),
    LuckyWheelSlot(LuckyWheelRewardKind.PLAYS, 1500, amount = 2),
    LuckyWheelSlot(LuckyWheelRewardKind.XP, 1200, amount = 50),
    LuckyWheelSlot(LuckyWheelRewardKind.GOLD, 900, amount = 500),
    LuckyWheelSlot(LuckyWheelRewardKind.GEMS, 150, amount = 5),
    LuckyWheelSlot(LuckyWheelRewardKind.COSMETIC, 150, frameId = "frame_lucky_wheel", titleId = "title_lucky_wheel", duplicateGems = 10)
)

private fun qsWheel(free: Int = 0, adLeft: Int = 3, bought: Int = 2) = LuckyWheelUiState(
    view = LuckyWheelStateResponse(
        available = true, configVersion = 1, slots = qsSlots, freeSpinsLeft = free, adSpinsLeft = adLeft, adSpinsPerDay = 3,
        nextResetEpochMillis = QS_RESET, serverNowEpochMillis = QS_NOW, boughtSpins = bought, spinPriceGems = LUCKY_WHEEL_SPIN_PRICE_GEMS
    ),
    loaded = true
)

@Composable
private fun QsFrame(language: AppLanguage = AppLanguage.VIETNAMESE, content: @Composable () -> Unit) {
    com.hienthai.fastowin.data.cosmetics.ServerTitleCatalog.update(listOf(TitleDefinition("title_lucky_wheel", "May Mắn", "Lucky")))
    ProvideLocalization(language) {
        FastToWinTheme(preferences = AppPreferences(visualEffectsEnabled = false, soundEnabled = false, vibrationEnabled = false)) {
            CompositionLocalProvider(LocalAvatarFramePreview provides screenshotFramePainter) {
                A1SkyBackdrop(Modifier.fillMaxSize(), showHills = true) { content() }
            }
        }
    }
}

@PreviewTest
@Preview(name = "qs_match_sheet_360", widthDp = 360, heightDp = 844)
@Composable
fun qsMatchSheet() = QsFrame {
    MatchTypePickerDialog(title = "Chơi ngay · Cổ điển", quota = qsQuota(), onDismiss = {}, onSelect = {})
}

@PreviewTest
@Preview(name = "qs_match_sheet_out_360", widthDp = 360, heightDp = 844)
@Composable
fun qsMatchSheetOut() = QsFrame {
    MatchTypePickerDialog(title = "Chơi ngay · Cổ điển", quota = qsQuota(consumed = 20, banked = 0, casual = 20), onDismiss = {}, onSelect = {})
}

@PreviewTest
@Preview(name = "qs_ranked_out_360", widthDp = 360, heightDp = 844)
@Composable
fun qsRankedOut() = QsFrame {
    PlayQuotaExhaustedDialog(
        quota = qsQuota(consumed = 20, banked = 0, casual = 3),
        rewardedAdState = RewardedAdGatewayState(availability = RewardedAdAvailability.MOBILE_PRODUCTION, isReady = true),
        isClaiming = false, onWatchAd = {}, onDismiss = {}, onBuyPlays = {}, onPlayCasual = {}
    )
}

@PreviewTest
@Preview(name = "qs_casual_capped_result_360", widthDp = 360, heightDp = 900)
@Composable
fun qsCasualCappedResult() = ArcadeScreenshotFrame {
    val win = ArcadeScreenshotFixtures.rankedWinState()
    ResultScreen(
        state = win.copy(
            matchType = MatchType.CASUAL,
            lastMatchEloChange = null,
            rewardBreakdowns = mapOf(win.player.id!! to MatchRewardBreakdown(dailyCapReached = true)),
            playQuota = qsQuota(casual = 20)
        ),
        onRestart = {}, onBack = {}, onRematch = {}, onCancelRematch = {}, onDeclineRematch = {},
        onConnectOpponent = {}, onBlockOpponent = {},
        preferences = AppPreferences(soundEnabled = false, vibrationEnabled = false)
    )
}

@PreviewTest
@Preview(name = "qs_last_rewarded_result_360", widthDp = 360, heightDp = 900)
@Composable
fun qsLastRewardedResult() = ArcadeScreenshotFrame {
    val win = ArcadeScreenshotFixtures.rankedWinState()
    ResultScreen(
        state = win.copy(
            matchType = MatchType.CASUAL,
            lastMatchEloChange = null,
            rewardBreakdowns = mapOf(win.player.id!! to MatchRewardBreakdown(baseGold = 30, totalGold = 30, baseXp = 20, totalXp = 20,
                lastDailyReward = true)),
            playQuota = qsQuota(casual = 20)
        ),
        onRestart = {}, onBack = {}, onRematch = {}, onCancelRematch = {}, onDeclineRematch = {},
        onConnectOpponent = {}, onBlockOpponent = {},
        preferences = AppPreferences(soundEnabled = false, vibrationEnabled = false)
    )
}

@PreviewTest
@Preview(name = "qs_shop_plays_360", widthDp = 360, heightDp = 844)
@Composable
fun qsShopPlays() = QsFrame {
    ShopScreen(
        progression = PlayerProgressionSnapshot(gold = 12_500, gems = 320), onClose = {}, isAccount = true,
        initialTab = ShopTab.PLAYS, quota = qsQuota(consumed = 17), onExchangePlays = { _, _ -> },
        wheel = qsWheel(), onBuySpins = { true }
    )
}

@PreviewTest
@Preview(name = "qs_shop_wheel_360", widthDp = 360, heightDp = 907)
@Composable
fun qsShopWheel() = QsFrame {
    ShopScreen(
        progression = PlayerProgressionSnapshot(gold = 12_500, gems = 320), onClose = {}, isAccount = true,
        initialTab = ShopTab.WHEEL, quota = qsQuota(), onExchangePlays = { _, _ -> },
        wheel = qsWheel(), onBuySpins = { true }
    )
}

@PreviewTest
@Preview(name = "qs_buy_spins_360", widthDp = 360, heightDp = 844)
@Composable
fun qsBuySpins() = QsFrame {
    BuySpinsDialog(spins = 5, priceGems = LUCKY_WHEEL_SPIN_PRICE_GEMS, gems = 320, pending = false,
        onConfirm = {}, onTopUp = {}, onOdds = {}, onDismiss = {})
}

@Composable
private fun QsWheelScreen(state: LuckyWheelUiState, buying: Int? = null) = LuckyWheelScreen(
    state = state, ad = LuckyWheelAdUi(supported = true), player = LuckyWheelPlayer("HienTX", "player_blue", ""),
    sounds = SilentWheelSoundPlayer, onBack = {}, onRefresh = {}, onSpin = {}, onWatchAd = {}, onLanded = {},
    onDismissResult = {}, onEquipFrame = {}, onDismissError = {}, animate = false, frozenNow = QS_NOW,
    gems = 320, onBuySpins = { true }, initialBuySpins = buying
)

@PreviewTest
@Preview(name = "qs_wheel_bought_360", widthDp = 360, heightDp = 844)
@Composable
fun qsWheelBought() = QsFrame { QsWheelScreen(qsWheel(free = 0, adLeft = 0, bought = 2)) }

@PreviewTest
@Preview(name = "qs_wheel_buy_360", widthDp = 360, heightDp = 844)
@Composable
fun qsWheelBuy() = QsFrame { QsWheelScreen(qsWheel(free = 0, adLeft = 0, bought = 0)) }

@PreviewTest
@Preview(name = "qs_wheel_buy_dialog_360", widthDp = 360, heightDp = 844)
@Composable
fun qsWheelBuyDialog() = QsFrame { QsWheelScreen(qsWheel(free = 0, adLeft = 0, bought = 0), buying = 1) }

@PreviewTest
@Preview(name = "qs_mode_select_casual_360", widthDp = 360, heightDp = 800)
@Composable
fun qsModeSelectCasual() = ArcadeScreenshotFrame {
    com.hienthai.fastowin.ui.components.ArcadeBackdrop(androidx.compose.ui.Modifier.fillMaxSize()) {
        com.hienthai.fastowin.ui.screens.ModeSelectContent(
            playerLevel = 8,
            quota = qsQuota(casual = 7),
            onPlay = { _, _ -> },
            onPractice = {},
            onQuotaExhausted = {},
            modifier = androidx.compose.ui.Modifier.padding(horizontal = 16.dp),
            requestedKind = com.hienthai.fastowin.ui.screens.PlayKind.CASUAL,
            requestToken = 1
        )
    }
}

// 11/12/2026: ranked is unlimited; the server reports a ranked reward cap instead of counting plays.
private fun qsUnlimited(ranked: Int = 6, casual: Int = 8) = qsQuota(consumed = 0, banked = 0, casual = casual)
    .copy(rankedRewardedMatches = ranked, rankedRewardLimit = 20)

@PreviewTest
@Preview(name = "qs_match_sheet_unlimited_360", widthDp = 360, heightDp = 844)
@Composable
fun qsMatchSheetUnlimited() = QsFrame {
    MatchTypePickerDialog(title = "Chơi ngay · Cổ điển", quota = qsUnlimited(), onDismiss = {}, onSelect = {})
}

@PreviewTest
@Preview(name = "qs_match_sheet_unlimited_used_en_360", widthDp = 360, heightDp = 844)
@Composable
fun qsMatchSheetUnlimitedUsedEnglish() = QsFrame(AppLanguage.ENGLISH) {
    MatchTypePickerDialog(title = "Play now · Classic", quota = qsUnlimited(ranked = 20, casual = 20), onDismiss = {}, onSelect = {})
}

@PreviewTest
@Preview(name = "qs_mode_select_ranked_unlimited_360", widthDp = 360, heightDp = 800)
@Composable
fun qsModeSelectRankedUnlimited() = ArcadeScreenshotFrame {
    com.hienthai.fastowin.ui.components.ArcadeBackdrop(androidx.compose.ui.Modifier.fillMaxSize()) {
        com.hienthai.fastowin.ui.screens.ModeSelectContent(
            playerLevel = 8,
            quota = qsUnlimited(ranked = 13),
            onPlay = { _, _ -> },
            onPractice = {},
            onQuotaExhausted = {},
            modifier = androidx.compose.ui.Modifier.padding(horizontal = 16.dp),
            requestedKind = com.hienthai.fastowin.ui.screens.PlayKind.RANKED,
            requestToken = 1
        )
    }
}

@PreviewTest
@Preview(name = "qs_ranked_capped_result_360", widthDp = 360, heightDp = 900)
@Composable
fun qsRankedCappedResult() = ArcadeScreenshotFrame {
    val win = ArcadeScreenshotFixtures.rankedWinState()
    ResultScreen(
        state = win.copy(
            rewardBreakdowns = mapOf(win.player.id!! to MatchRewardBreakdown(dailyCapReached = true)),
            playQuota = qsUnlimited(ranked = 20)
        ),
        onRestart = {}, onBack = {}, onRematch = {}, onCancelRematch = {}, onDeclineRematch = {},
        onConnectOpponent = {}, onBlockOpponent = {},
        preferences = AppPreferences(soundEnabled = false, vibrationEnabled = false)
    )
}

/** The Plays tab is gone with unlimited ranked; a link to it opens Gems. */
@PreviewTest
@Preview(name = "qs_shop_unlimited_360", widthDp = 360, heightDp = 844)
@Composable
fun qsShopUnlimited() = QsFrame {
    ShopScreen(
        progression = PlayerProgressionSnapshot(gold = 12_500, gems = 320), onClose = {}, isAccount = true,
        initialTab = ShopTab.PLAYS, quota = qsUnlimited(), onExchangePlays = { _, _ -> },
        wheel = qsWheel(), onBuySpins = { true }
    )
}
