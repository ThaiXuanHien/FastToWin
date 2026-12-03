package com.hienthai.fastowin.screenshot

import android.graphics.BitmapFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import com.hienthai.fastowin.data.preferences.AppPreferences
import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.ProvideLocalization
import com.hienthai.fastowin.protocol.*
import com.hienthai.fastowin.state.CardEventUiState
import com.hienthai.fastowin.state.CardReveal
import com.hienthai.fastowin.state.MatchCardStatus
import com.hienthai.fastowin.ui.components.A1CoinIcon
import com.hienthai.fastowin.ui.components.A1SkyBackdrop
import com.hienthai.fastowin.ui.components.CardEventBinding
import com.hienthai.fastowin.ui.components.CardRevealContent
import com.hienthai.fastowin.ui.components.LocalAvatarFramePreview
import com.hienthai.fastowin.ui.components.LocalCardEvent
import com.hienthai.fastowin.ui.components.LocalCardEventArt
import com.hienthai.fastowin.ui.components.checkInRevealChips
import com.hienthai.fastowin.ui.screens.A1CheckInContent
import com.hienthai.fastowin.ui.screens.CardEventScreen
import com.hienthai.fastowin.ui.screens.CardEventSheet
import com.hienthai.fastowin.ui.screens.CardMilestoneDialogContent
import com.hienthai.fastowin.ui.screens.LobbyScreen
import com.hienthai.fastowin.ui.screens.ResultScreen
import com.hienthai.fastowin.ui.theme.A1Palette
import com.hienthai.fastowin.ui.theme.FastToWinTheme
import java.io.File

/*
 * Card collection event (#173), matching docs/design/card-events: Noel 2026, 8 cards, milestones 3/6/8.
 * Card images come from artwork/card-events/noel-2026 so the shots show the real artwork without a server.
 */

private const val NOEL_START = 1797699600000L // 20/12/2026 00:00 VN
private const val NOEL_END = 1798995600000L // drops until 23:59 03/01/2027 VN
private const val NOEL_CLAIM_END = 1799254800000L // swaps and rewards until 23:59 06/01/2027 VN
private const val HOUR = 3_600_000L
private const val DAY = 24 * HOUR
/** "Còn 9 ngày 04:12:33", as in the design. */
private const val NOEL_NOW = NOEL_END - (9 * DAY + 4 * HOUR + 12 * 60_000L + 33_000L)
/** Drops over, "còn 2 ngày nhận quà". */
private const val NOEL_LATE_NOW = NOEL_CLAIM_END - (2 * DAY + 5 * HOUR)

private val noelCards = listOf(
    CardEventCard("noel26_snowman", "Người tuyết tí hon", "Tiny Snowman", CardRarity.COMMON, 163),
    CardEventCard("noel26_candy_cane", "Kẹo gậy sọc", "Candy Cane", CardRarity.COMMON, 163),
    CardEventCard("noel26_jingle_bell", "Chuông leng keng", "Jingle Bell", CardRarity.COMMON, 163),
    CardEventCard("noel26_gingerbread", "Bánh gừng vui vẻ", "Gingerbread Pal", CardRarity.COMMON, 163),
    CardEventCard("noel26_stocking", "Tất quà đỏ", "Gift Stocking", CardRarity.COMMON, 163),
    CardEventCard("noel26_twinkle_tree", "Cây thông lấp lánh", "Twinkle Tree", CardRarity.RARE, 85),
    CardEventCard("noel26_reindeer", "Tuần lộc Tia Chớp", "Lightning Reindeer", CardRarity.RARE, 85),
    CardEventCard("noel26_santa_tia", "Tia Chớp Noel", "Santa Lightning", CardRarity.LEGENDARY, 15)
)

private val noelMilestones = listOf(
    CardEventMilestone(3, gold = 500, gems = 2, xp = 50),
    CardEventMilestone(6, gold = 500, gems = 10, xp = 100),
    CardEventMilestone(8, gold = 1000, gems = 20, frameId = "frame_noel_2026", titleId = "title_noel_2026")
)

private val noelDefinition = CardEventDefinition(
    nameVi = "Săn thẻ Noel", nameEn = "Noel Card Hunt",
    descriptionVi = "Thắng trận, điểm danh mỗi ngày để gom đủ 8 thẻ Noel.",
    descriptionEn = "Win matches and check in daily to collect all 8 Noel cards.",
    startsAtEpochMillis = NOEL_START, endsAtEpochMillis = NOEL_END, claimEndsAtEpochMillis = NOEL_CLAIM_END,
    cards = noelCards, milestones = noelMilestones, accentColor = "#E0473B", themeVi = "Noel", themeEn = "Noel"
)

private val MID = mapOf("snowman" to 2, "candy_cane" to 1, "jingle_bell" to 4, "gingerbread" to 1, "twinkle_tree" to 1)
private val LATE = mapOf("snowman" to 3, "candy_cane" to 2, "jingle_bell" to 2, "gingerbread" to 1, "stocking" to 2, "twinkle_tree" to 1, "reindeer" to 1)

private fun noelView(
    owned: Map<String, Int>,
    phase: CardEventPhase = CardEventPhase.ACTIVE,
    claimed: Set<Int> = emptySet(),
    definition: CardEventDefinition = noelDefinition
): CardEventPlayerView {
    val cards = definition.cards.mapNotNull { card -> owned[card.code.removePrefix("noel26_")]?.let { PlayerCardView(card.code, it) } }
    val distinct = cards.count { it.quantity > 0 }
    val spares = cards.sumOf { (it.quantity - 1).coerceAtLeast(0) }
    val missingSwappable = definition.cards.any { card -> card.rarity !in definition.exchange.excludedRarities && cards.none { it.code == card.code } }
    return CardEventPlayerView(
        eventId = "noel-2026", version = 3, phase = phase, definition = definition, cards = cards,
        distinctOwned = distinct, spareCopies = spares,
        exchangeAvailable = spares >= definition.exchange.cost && missingSwappable,
        milestones = definition.milestones.map { m ->
            CardMilestoneView(m, when {
                m.distinctCards in claimed -> CardMilestoneState.CLAIMED
                distinct >= m.distinctCards -> CardMilestoneState.CLAIMABLE
                else -> CardMilestoneState.LOCKED
            })
        },
        recentGrants = emptyList()
    )
}

private fun noelState(view: CardEventPlayerView) = CardEventUiState(view = view, loaded = true)

// ---------------------------------------------------------------- artwork

private val artBitmaps = HashMap<String, ImageBitmap?>()

/** Card art by code; grid fixtures with more than 8 cards reuse the Noel images ("noel26_snowman_2"). */
private fun loadArt(code: String): ImageBitmap? = artBitmaps.getOrPut(code) {
    val name = if (code == "banner") "noel26_banner" else code.replace(Regex("_\\d+$"), "")
    generateSequence(File(".").absoluteFile) { it.parentFile }
        .map { File(it, "artwork/card-events/noel-2026/$name.png") }
        .firstOrNull { it.isFile }
        ?.let { f -> f.inputStream().use { BitmapFactory.decodeStream(it) }?.asImageBitmap() }
}

private val cardArtPainter: (String) -> Painter? = { code -> loadArt(code)?.let(::BitmapPainter) }

@Composable
private fun CardEventFrame(
    language: AppLanguage = AppLanguage.VIETNAMESE,
    binding: CardEventBinding? = null,
    content: @Composable () -> Unit
) {
    // Milestone title names come from the server title catalog (GET /api/titles), as in the app.
    com.hienthai.fastowin.data.cosmetics.ServerTitleCatalog.update(listOf(TitleDefinition("title_noel_2026", "Noel 2026", "Noel 2026")))
    ProvideLocalization(language) {
        FastToWinTheme(preferences = AppPreferences(visualEffectsEnabled = false, soundEnabled = false, vibrationEnabled = false)) {
            CompositionLocalProvider(
                LocalCardEventArt provides cardArtPainter,
                LocalAvatarFramePreview provides screenshotFramePainter,
                LocalCardEvent provides binding
            ) {
                A1SkyBackdrop(Modifier.fillMaxSize(), showHills = false) { content() }
            }
        }
    }
}

private fun binding(state: CardEventUiState, now: Long = NOEL_NOW) =
    CardEventBinding(state = state, imageUrl = { _, _, _ -> "" }, onOpen = {}, frozenNow = now)

@Composable
private fun NoelEventScreen(state: CardEventUiState, now: Long = NOEL_NOW, sheet: CardEventSheet? = null) = CardEventScreen(
    state = state, imageUrl = { _, _, _ -> "" }, onBack = {}, onRefresh = {}, onExchange = {}, onClaim = {}, onDismissError = {},
    frozenNow = now, initialSheet = sheet, animate = false
)

// ---------------------------------------------------------------- event screen

@PreviewTest
@Preview(name = "event_vi_phone_360", widthDp = 360, heightDp = 2300)
@Preview(name = "event_vi_phone_430", widthDp = 430, heightDp = 2300)
@Preview(name = "event_vi_tablet_768", widthDp = 768, heightDp = 2000)
@Preview(name = "event_vi_desktop_1280", widthDp = 1280, heightDp = 2000)
@Composable
fun cardEventScreen() = CardEventFrame { NoelEventScreen(noelState(noelView(MID))) }

@PreviewTest
@Preview(name = "event_en_phone_360", widthDp = 360, heightDp = 2300)
@Composable
fun cardEventScreenEnglish() = CardEventFrame(AppLanguage.ENGLISH) { NoelEventScreen(noelState(noelView(MID))) }

@PreviewTest
@Preview(name = "event_late_vi_phone_360", widthDp = 360, heightDp = 2300)
@Composable
fun cardEventScreenClaimOnly() = CardEventFrame {
    NoelEventScreen(noelState(noelView(LATE, CardEventPhase.CLAIM_ONLY, claimed = setOf(3, 6))), now = NOEL_LATE_NOW)
}

@PreviewTest
@Preview(name = "event_vi_phone_360_large_text", widthDp = 360, heightDp = 2800, fontScale = 1.3f)
@Composable
fun cardEventScreenLargeText() = CardEventFrame { NoelEventScreen(noelState(noelView(MID))) }

@PreviewTest
@Preview(name = "exchange_vi_phone_360", widthDp = 360, heightDp = 800)
@Preview(name = "exchange_vi_desktop_1280", widthDp = 1280, heightDp = 900)
@Composable
fun cardEventExchangeSheet() = CardEventFrame { NoelEventScreen(noelState(noelView(MID)), sheet = CardEventSheet.Exchange) }

@PreviewTest
@Preview(name = "card_detail_vi_phone_360", widthDp = 360, heightDp = 800)
@Composable
fun cardEventCardSheet() = CardEventFrame { NoelEventScreen(noelState(noelView(MID)), sheet = CardEventSheet.Card("noel26_jingle_bell")) }

// ---------------------------------------------------------------- grids 4 / 6 / 12

/** Sets of 4, 6 and 12 cards (design "lưới 4/6/12"): Noel images reused with numbered names. */
private fun gridDefinition(count: Int): CardEventDefinition {
    val (commons, rares) = when (count) { 4 -> 3 to 0; 6 -> 4 to 1; 12 -> 8 to 3; else -> count - 3 to 2 }
    val commonCards = noelCards.filter { it.rarity == CardRarity.COMMON }
    val rareCards = noelCards.filter { it.rarity == CardRarity.RARE }
    val list = (0 until commons).map { i -> commonCards[i % commonCards.size].let { c -> c.copy(code = "${c.code}_$i", nameVi = "${c.nameVi} ${i + 1}") } } +
        (0 until rares).map { i -> rareCards[i % rareCards.size].let { c -> c.copy(code = "${c.code}_$i", nameVi = "${c.nameVi} ${i + 1}") } } +
        noelCards.last()
    val milestones = listOf(CardEventMilestone(count / 2, gold = 300), CardEventMilestone(count, gold = 1000, frameId = "frame_noel_2026"))
    return noelDefinition.copy(cards = list, milestones = milestones)
}

private fun gridView(count: Int): CardEventPlayerView {
    val definition = gridDefinition(count)
    val have = Math.round(count * 0.6f)
    val owned = definition.cards.mapIndexedNotNull { i, c ->
        if (c.rarity != CardRarity.LEGENDARY && i < have + 1 && i % 4 != 3) c.code to (1 + if (i % 3 == 0) 1 else 0) else null
    }.toMap()
    val cards = owned.map { (code, n) -> PlayerCardView(code, n) }
    return noelView(emptyMap(), definition = definition).copy(
        cards = cards, distinctOwned = cards.size, spareCopies = cards.sumOf { it.quantity - 1 }, exchangeAvailable = false,
        milestones = definition.milestones.map { CardMilestoneView(it, if (cards.size >= it.distinctCards) CardMilestoneState.CLAIMABLE else CardMilestoneState.LOCKED) }
    )
}

@PreviewTest
@Preview(name = "grid4_vi_phone_360", widthDp = 360, heightDp = 1700)
@Preview(name = "grid4_vi_tablet_768", widthDp = 768, heightDp = 1500)
@Composable
fun cardEventGrid4() = CardEventFrame { NoelEventScreen(noelState(gridView(4))) }

@PreviewTest
@Preview(name = "grid6_vi_phone_360", widthDp = 360, heightDp = 1900)
@Composable
fun cardEventGrid6() = CardEventFrame { NoelEventScreen(noelState(gridView(6))) }

@PreviewTest
@Preview(name = "grid12_vi_phone_360", widthDp = 360, heightDp = 2400)
@Preview(name = "grid12_vi_tablet_768", widthDp = 768, heightDp = 1900)
@Composable
fun cardEventGrid12() = CardEventFrame { NoelEventScreen(noelState(gridView(12))) }

// ---------------------------------------------------------------- milestone dialog

@PreviewTest
@Preview(name = "fullset_vi_phone_360", widthDp = 360, heightDp = 800)
@Preview(name = "fullset_en_desktop_1280", widthDp = 1280, heightDp = 900)
@Composable
fun cardEventFullSetDialog() = CardEventFrame {
    CardMilestoneDialogContent(
        milestone = noelMilestones.last(), theme = "Noel", isFullSet = true, displayName = "HienTX",
        avatarId = "male", avatarImageUrl = "", onEquipFrame = {}, onDismiss = {}, animate = false
    )
}

@PreviewTest
@Preview(name = "milestone3_vi_phone_360", widthDp = 360, heightDp = 800)
@Composable
fun cardEventMilestoneDialog() = CardEventFrame {
    CardMilestoneDialogContent(
        milestone = noelMilestones.first(), theme = "Noel", isFullSet = false, displayName = "HienTX",
        avatarId = "male", avatarImageUrl = "", onEquipFrame = null, onDismiss = {}, animate = false
    )
}

// ---------------------------------------------------------------- home, result, check-in

@Composable
private fun HomeWithEvent(view: CardEventPlayerView) = CardEventFrame(binding = binding(noelState(view))) {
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

@PreviewTest
@Preview(name = "home_vi_phone_360", widthDp = 360, heightDp = 740)
@Preview(name = "home_vi_phone_430", widthDp = 430, heightDp = 932)
@Preview(name = "home_vi_desktop_1280", widthDp = 1280, heightDp = 800)
@Composable
fun cardEventHome() = HomeWithEvent(noelView(MID))

@PreviewTest
@Preview(name = "home_claim_only_vi_phone_360", widthDp = 360, heightDp = 740)
@Composable
fun cardEventHomeClaimOnly() = CardEventFrame(binding = binding(noelState(noelView(LATE, CardEventPhase.CLAIM_ONLY, claimed = setOf(3, 6))), NOEL_LATE_NOW)) {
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

private val resultMatchId = ArcadeScreenshotFixtures.rankedWinState().currentMatchId.orEmpty()

private fun resultState(status: MatchCardStatus): CardEventUiState {
    val owned = MID + ("reindeer" to 1)
    return noelState(noelView(owned)).copy(match = status)
}

@Composable
private fun NoelResult(status: MatchCardStatus, winner: Boolean = true) = CardEventFrame(binding = binding(resultState(status))) {
    val win = ArcadeScreenshotFixtures.rankedWinState()
    ResultScreen(
        state = if (winner) win else win.copy(winnerPlayerId = win.opponent.id, opponent = win.opponent.copy(score = 260)),
        onRestart = {}, onBack = {}, onRematch = {}, onCancelRematch = {}, onDeclineRematch = {},
        onConnectOpponent = {}, onBlockOpponent = {},
        preferences = AppPreferences(soundEnabled = false, vibrationEnabled = false, visualEffectsEnabled = false)
    )
}

private val reindeerReveal = CardReveal("k", CardGrantSource.MATCH, "noel26_reindeer", isNew = true, owned = 1, distinctOwned = 6)

@PreviewTest
@Preview(name = "result_vi_phone_360", widthDp = 360, heightDp = 1000)
@Composable
fun cardEventResultRow() = NoelResult(MatchCardStatus.Granted(resultMatchId, listOf(reindeerReveal)))

@PreviewTest
@Preview(name = "result_no_card_vi_phone_360", widthDp = 360, heightDp = 1000)
@Composable
fun cardEventResultNoCard() = NoelResult(MatchCardStatus.NoCard(resultMatchId), winner = false)

@PreviewTest
@Preview(name = "result_reveal_vi_phone_360", widthDp = 360, heightDp = 800)
@Preview(name = "result_reveal_vi_desktop_1280", widthDp = 1280, heightDp = 800)
@Composable
fun cardEventRevealOverlay() = CardEventFrame {
    Box(Modifier.fillMaxSize()) {
        CardRevealContent(
            title = "Nhận thẻ Noel!", card = noelCards[6], imageUrl = "", isNew = true, owned = 1, distinctOwned = 6, totalCards = 8,
            accent = Color(0xFFE0473B), onDismiss = {}, animate = false, vibrate = false, frozenProgress = 1f
        )
    }
}

@PreviewTest
@Preview(name = "reveal_legendary_en_phone_360", widthDp = 360, heightDp = 800)
@Composable
fun cardEventRevealLegendary() = CardEventFrame(AppLanguage.ENGLISH) {
    CardRevealContent(
        title = "New Noel card!", card = noelCards.last(), imageUrl = "", isNew = true, owned = 1, distinctOwned = 8, totalCards = 8,
        accent = Color(0xFFE0473B), onDismiss = {}, animate = false, vibrate = false, frozenProgress = 1f
    )
}

@PreviewTest
@Preview(name = "checkin_vi_phone_360", widthDp = 360, heightDp = 900)
@Composable
fun cardEventCheckIn() = CardEventFrame(binding = binding(noelState(noelView(MID)))) {
    Box(Modifier.fillMaxSize().background(A1Palette.Scrim), contentAlignment = Alignment.BottomCenter) {
        Column(
            Modifier.fillMaxWidth()
                .background(Color.White, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 24.dp)
        ) {
            val dates = (listOf(1) + (3..25)).map { day -> "2026-12-" + day.toString().padStart(2, '0') }
            A1CheckInContent(
                checkIn = DailyCheckInSnapshot(
                    claimedToday = false, cycleDay = 4, todayRewardXp = 15, todayRewardGold = 80, todayRewardGems = 0,
                    nextRewardXp = 20, nextRewardGold = 100, nextRewardGems = 0, currentStreak = 12, bestStreak = 21,
                    totalCheckIns = 120, todayDate = "2026-12-26", historyDates = dates
                ),
                isClaiming = false, onClaim = {}, onOpenDetails = {}
            )
        }
    }
}

@PreviewTest
@Preview(name = "checkin_reveal_vi_phone_360", widthDp = 360, heightDp = 800)
@Composable
fun cardEventCheckInReveal() = CardEventFrame {
    CardRevealContent(
        title = "Quà điểm danh", card = noelCards[4], imageUrl = "", isNew = true, owned = 1, distinctOwned = 6, totalCards = 8,
        accent = Color(0xFFE0473B), onDismiss = {}, animate = false, vibrate = false, frozenProgress = 1f,
        chips = checkInRevealChips(ServerMessage.DailyCheckInResult(claimed = true, rewardXp = 0, rewardGold = 80), "Noel", 1)
    )
}
