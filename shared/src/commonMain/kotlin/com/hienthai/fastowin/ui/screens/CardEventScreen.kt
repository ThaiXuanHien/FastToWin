package com.hienthai.fastowin.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QuestionMark
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.drawscope.rotate as drawRotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hienthai.fastowin.localization.LocalLocalization
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.protocol.*
import com.hienthai.fastowin.state.CardEventUiState
import com.hienthai.fastowin.ui.components.A1BottomSheet
import com.hienthai.fastowin.ui.components.A1CoinIcon
import com.hienthai.fastowin.ui.components.A1GemIcon
import com.hienthai.fastowin.ui.components.A1OutlinedText
import com.hienthai.fastowin.ui.components.A1Tag
import com.hienthai.fastowin.ui.components.A1TagTone
import com.hienthai.fastowin.ui.components.ArcadeActionButton
import com.hienthai.fastowin.ui.components.ArcadeActionStyle
import com.hienthai.fastowin.ui.components.ArcadeHeaderIconButton
import com.hienthai.fastowin.ui.components.EventCardSize
import com.hienthai.fastowin.ui.components.EventCardTile
import com.hienthai.fastowin.ui.components.FastToWinHeader
import com.hienthai.fastowin.ui.components.NetworkImage
import com.hienthai.fastowin.ui.components.PlayerAvatar
import com.hienthai.fastowin.ui.components.RarityTag
import com.hienthai.fastowin.ui.components.RewardChip
import com.hienthai.fastowin.ui.components.SystemBackHandler
import com.hienthai.fastowin.ui.components.a1Card
import com.hienthai.fastowin.ui.components.arcadeDialogProperties
import com.hienthai.fastowin.ui.components.boldMarked
import com.hienthai.fastowin.ui.components.displayName
import com.hienthai.fastowin.ui.components.parseAccent
import com.hienthai.fastowin.ui.components.theme
import com.hienthai.fastowin.ui.format.fullNumber
import com.hienthai.fastowin.ui.theme.A1Palette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

// ---------------------------------------------------------------- time (Vietnam, UTC+7)

private const val VN_OFFSET_MILLIS = 7 * 3_600_000L
private const val DAY_MILLIS = 86_400_000L

private fun vnDate(epochMillis: Long): LocalDate = LocalDate.fromEpochDays((epochMillis + VN_OFFSET_MILLIS).floorDiv(DAY_MILLIS).toInt())
internal fun vnDayMonth(epochMillis: Long): String = vnDate(epochMillis).let { "${pad2(it.day)}/${pad2(it.month.ordinal + 1)}" }
internal fun vnHourMinute(epochMillis: Long): String {
    val minutes = (epochMillis + VN_OFFSET_MILLIS).mod(DAY_MILLIS) / 60_000L
    return "${pad2((minutes / 60).toInt())}:${pad2((minutes % 60).toInt())}"
}
private fun pad2(value: Int) = value.toString().padStart(2, '0')

/** Event ends are exclusive (00:00 next day); players see the last minute that still counts (23:59). */
internal fun lastCountingMinute(endExclusive: Long): Long = endExclusive - 60_000L

internal fun clockText(millis: Long): String {
    val total = (millis.coerceAtLeast(0) / 1000)
    return "${pad2((total / 3600 % 24).toInt())}:${pad2((total / 60 % 60).toInt())}:${pad2((total % 60).toInt())}"
}

/** Live server time for the event; ticks every second unless [frozenNow] pins it (previews, screenshot tests). */
@Composable
internal fun rememberEventNow(state: CardEventUiState, frozenNow: Long?): Long {
    var now by remember { mutableStateOf(frozenNow ?: (com.hienthai.fastowin.platform.epochMillis() + state.serverOffsetMillis)) }
    LaunchedEffect(frozenNow, state.serverOffsetMillis) {
        if (frozenNow != null) { now = frozenNow; return@LaunchedEffect }
        while (true) {
            now = com.hienthai.fastowin.platform.epochMillis() + state.serverOffsetMillis
            delay(1_000L - now % 1_000L)
        }
    }
    return frozenNow ?: now
}

/** Drop-rate percentage with one decimal and the language's decimal separator ("16,3%"). */
internal fun ratePercent(weight: Int, total: Long, vietnamese: Boolean): String {
    if (total <= 0) return "0%"
    val tenths = ((weight.toLong() * 1000 + total / 2) / total)
    val text = "${tenths / 10}${if (vietnamese) "," else "."}${tenths % 10}"
    return "$text%"
}

/** Columns of the card grid: phones 2 (≤4 cards) or 3, tablets and desktop 4 (design decision 3). */
internal fun cardGridColumns(cardCount: Int, widthDp: Float): Int = when {
    widthDp >= 600f -> 4
    cardCount <= 4 -> 2
    else -> 3
}

/**
 * Default pick of the swap sheet: one copy at a time from the card with the most spares left; ties go to a card
 * not picked yet (so the pick spreads, as in the design), then the more common card, then the code.
 */
internal fun defaultExchangePick(definition: CardEventDefinition, cards: List<PlayerCardView>): Map<String, Int> {
    val spares = cards.associate { it.code to (it.quantity - 1).coerceAtLeast(0) }.toMutableMap()
    val weight = definition.cards.associate { it.code to it.weight }
    val picked = linkedMapOf<String, Int>()
    repeat(definition.exchange.cost) {
        val next = spares.filterValues { it > 0 }.keys.sortedWith(
            compareByDescending<String> { spares.getValue(it) }.thenBy { picked[it] ?: 0 }.thenByDescending { weight[it] ?: 0 }.thenBy { it }
        ).firstOrNull() ?: return picked
        spares[next] = spares.getValue(next) - 1
        picked[next] = (picked[next] ?: 0) + 1
    }
    return picked
}

// ---------------------------------------------------------------- screen

/**
 * Card collection event (design "NoelEvent"): banner with countdown, collection with milestone track and
 * card grid, duplicate swap, milestone rewards and rules. Desktop uses the same single column (max 720dp).
 */
@Composable
fun CardEventScreen(
    state: CardEventUiState,
    imageUrl: (CardEventPlayerView, String, Int) -> String,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onExchange: (List<PlayerCardView>) -> Unit,
    onClaim: (Int) -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
    frozenNow: Long? = null,
    initialSheet: CardEventSheet? = null,
    animate: Boolean = true
) {
    SystemBackHandler(onBack = onBack)
    val view = state.visibleEvent
    val now = rememberEventNow(state, frozenNow)
    var sheet by remember(view?.eventId) { mutableStateOf(initialSheet) }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    var rulesTop by remember { mutableStateOf(0f) }
    var milestonesTop by remember { mutableStateOf(0f) }
    val title = view?.definition?.let { def -> def.theme()?.let { localized(TextKey.CardEventHeader, "theme" to it) } } ?: localized(TextKey.CardEventHeaderGeneric)
    Box(modifier.fillMaxSize().testTag("card_event_screen")) {
        Column(Modifier.fillMaxSize()) {
            FastToWinHeader(
                title = title, gold = 0, gems = 0, unreadNotifications = 0, onNotifications = {}, onBack = onBack,
                showNotifications = false, showBalances = false,
                actions = {
                    if (view != null) ArcadeHeaderIconButton(onClick = { scope.launch { scroll.animateScrollTo(rulesTop.toInt()) } }, modifier = Modifier.testTag("card_event_rules_button")) {
                        Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = localized(TextKey.CardEventRulesA11y))
                    }
                }
            )
            when {
                view == null && (state.isLoading || !state.loaded) -> CenterNote(localized(TextKey.CardEventLoading), loading = true)
                view == null && state.loadError != null -> CenterNote(localized(TextKey.CardEventErrorGeneric), onRetry = onRefresh)
                view == null -> CenterNote(localized(TextKey.CardEventNone))
                else -> BoxWithConstraints(Modifier.fillMaxSize()) {
                    val wide = maxWidth
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(scroll)
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                            .padding(horizontal = 20.dp)
                            .padding(top = 4.dp, bottom = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Column(Modifier.widthIn(max = 720.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                            EventHero(view, imageUrl(view, "banner", view.definition.bannerVersion), now)
                            CollectionCard(view, imageUrl, wide.value - 40f, onCard = { sheet = CardEventSheet.Card(it) },
                                onExchange = { sheet = CardEventSheet.Exchange }, animate = animate,
                                onMilestones = { scope.launch { scroll.animateScrollTo(milestonesTop.toInt()) } })
                            MilestonesCard(view, state.pendingMilestones, onClaim, Modifier.onGloballyPositioned { milestonesTop = it.positionInParent().y })
                            RulesCard(view, Modifier.onGloballyPositioned { rulesTop = it.positionInParent().y })
                        }
                    }
                }
            }
        }
        when (val open = sheet) {
            CardEventSheet.Exchange -> if (view != null) ExchangeSheet(view, state.exchanging, imageUrl, onDismiss = { sheet = null }) { pick ->
                onExchange(pick); sheet = null
            }
            is CardEventSheet.Card -> view?.definition?.cards?.firstOrNull { it.code == open.code }?.let { card ->
                CardDetailSheet(view, card, imageUrl(view, card.code, card.imageVersion), onDismiss = { sheet = null })
            }
            null -> Unit
        }
        state.actionError?.let { code ->
            com.hienthai.fastowin.ui.components.A1ToastHost(cardEventErrorText(code), onShown = { onDismissError() }, isError = true)
        }
    }
}

sealed interface CardEventSheet {
    data object Exchange : CardEventSheet
    data class Card(val code: String) : CardEventSheet
}

@Composable
internal fun cardEventErrorText(code: String): String = localized(
    when (code) {
        "CARD_EVENT_CLOSED" -> TextKey.CardEventErrorClosed
        "CARD_EXCHANGE_NOTHING_MISSING" -> TextKey.CardEventErrorNothingMissing
        "CARD_EXCHANGE_NOT_ENOUGH" -> TextKey.CardEventErrorNotEnough
        "CARD_MILESTONE_LOCKED" -> TextKey.CardEventErrorLocked
        else -> TextKey.CardEventErrorGeneric
    }
)

@Composable
private fun CenterNote(text: String, loading: Boolean = false, onRetry: (() -> Unit)? = null) {
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)) {
        if (loading) CircularProgressIndicator(color = Color.White)
        Text(text, modifier = Modifier.a1Card(radius = 18.dp, depth = 4.dp).padding(horizontal = 16.dp, vertical = 12.dp),
            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = A1Palette.Ink, textAlign = TextAlign.Center)
        onRetry?.let { ArcadeActionButton(localized(TextKey.Retry), onClick = it) }
    }
}

// ---------------------------------------------------------------- hero

@Composable
private fun EventHero(view: CardEventPlayerView, bannerUrl: String, now: Long) {
    val def = view.definition
    val name = def.displayName()
    Column(Modifier.fillMaxWidth().a1Card().clip(RoundedCornerShape(22.dp)).semantics(mergeDescendants = true) { }) {
        Box(Modifier.fillMaxWidth().aspectRatio(2f).heightIn(max = 250.dp).drawBehind {
            drawLine(A1Palette.Line, Offset(0f, size.height - 1.5.dp.toPx()), Offset(size.width, size.height - 1.5.dp.toPx()), 3.dp.toPx())
        }.padding(bottom = 3.dp)) {
            EventBannerArt(bannerUrl, Modifier.fillMaxSize())
            Column(Modifier.padding(start = 16.dp, top = 14.dp).fillMaxWidth(0.66f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                A1Tag("${vnDayMonth(def.startsAtEpochMillis)} – ${vnDayMonth(lastCountingMinute(def.endsAtEpochMillis))}", A1TagTone.RED)
                A1OutlinedText(name, style = MaterialTheme.typography.headlineLarge.copy(fontSize = 28.sp, lineHeight = 31.sp, fontWeight = FontWeight.ExtraBold),
                    outline = A1Palette.RedDeep, outlineWidth = 4.dp, modifier = Modifier.semantics { heading() })
            }
        }
        FlowRow2(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            CountdownPill(view, now)
            Text(
                if (view.phase == CardEventPhase.CLAIM_ONLY) localized(TextKey.CardEventClaimUntilFull, "time" to vnHourMinute(lastCountingMinute(def.claimEndsAtEpochMillis)), "date" to vnDayMonth(lastCountingMinute(def.claimEndsAtEpochMillis)))
                else localized(TextKey.CardEventClaimUntil, "date" to vnDayMonth(lastCountingMinute(def.claimEndsAtEpochMillis))),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), fontWeight = FontWeight.SemiBold, color = A1Palette.Muted,
                modifier = Modifier.align(Alignment.CenterVertically)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRow2(modifier: Modifier, content: @Composable androidx.compose.foundation.layout.FlowRowScope.() -> Unit) =
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = content)

/** Banner artwork (2:1, no text) cropped to its frame; without an upload the A1 sky shows instead. */
@Composable
internal fun EventBannerArt(url: String, modifier: Modifier) {
    val local = com.hienthai.fastowin.ui.components.LocalCardEventArt.current("banner")
    Box(modifier.background(Brush.verticalGradient(listOf(A1Palette.Sky1, A1Palette.Sky2, A1Palette.Sky3)))) {
        if (local != null) androidx.compose.foundation.Image(local, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else if (url.isNotEmpty()) NetworkImage(url, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
private fun CountdownPill(view: CardEventPlayerView, now: Long) {
    val def = view.definition
    val claimOnly = view.phase == CardEventPhase.CLAIM_ONLY
    val left = (if (claimOnly) def.claimEndsAtEpochMillis else def.endsAtEpochMillis) - now
    val days = (left.coerceAtLeast(0) / DAY_MILLIS).toInt()
    val text = when {
        claimOnly && days >= 1 -> localized(TextKey.CardEventDropsOverDays, "count" to days)
        claimOnly -> localized(TextKey.CardEventDropsOverTime, "time" to clockText(left).dropLast(3))
        days >= 1 -> localized(TextKey.CardEventCountdownDays, "count" to days, "time" to clockText(left))
        else -> localized(TextKey.CardEventCountdownTime, "time" to clockText(left))
    }
    Row(
        Modifier.height(32.dp).background(if (claimOnly) Color(0xFFD0303A) else A1Palette.Ink, RoundedCornerShape(16.dp)).padding(horizontal = 12.dp)
            .testTag("card_event_countdown"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(if (claimOnly) Icons.Rounded.HourglassBottom else Icons.Rounded.Timer, null, tint = Color(0xFFFFE066), modifier = Modifier.size(18.dp))
        // Tabular digits: every second the width stays the same, so the pill does not jitter.
        Text(text, style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp, lineHeight = 18.sp, fontFeatureSettings = "tnum"), fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1)
    }
}

// ---------------------------------------------------------------- collection

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        icon?.let { Icon(it, null, tint = A1Palette.Blue2, modifier = Modifier.size(26.dp)) }
        Text(text, style = MaterialTheme.typography.headlineSmall.copy(fontSize = 22.sp, lineHeight = 25.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink,
            modifier = Modifier.semantics { heading() })
    }
}

@Composable
private fun CollectionCard(
    view: CardEventPlayerView,
    imageUrl: (CardEventPlayerView, String, Int) -> String,
    contentWidthDp: Float,
    onCard: (String) -> Unit,
    onExchange: () -> Unit,
    animate: Boolean,
    onMilestones: () -> Unit
) {
    val def = view.definition
    val total = def.cards.size
    Column(Modifier.fillMaxWidth().a1Card().padding(horizontal = 18.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(localized(TextKey.CardEventCollection), Modifier.weight(1f))
            A1Tag(localized(TextKey.CardEventCollectionCount, "owned" to view.distinctOwned, "total" to total), A1TagTone.BLUE, medium = true)
        }
        MilestoneTrack(view, animate, onMilestones)
        val quantities = view.cards.associate { it.code to it.quantity }
        CardGrid(def.cards.size, contentWidthDp - 36f) { index, modifier ->
            val card = def.cards[index]
            EventCardTile(card, quantities[card.code] ?: 0, imageUrl(view, card.code, card.imageVersion),
                modifier = modifier.clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button) { onCard(card.code) }.testTag("card_event_card:${card.code}"),
                animate = animate)
        }
        ExchangeEntry(view, onExchange)
    }
}

/** Flex grid with centred last row (".cgrid", gaps 12 × 10). */
@Composable
private fun CardGrid(count: Int, widthDp: Float, item: @Composable (Int, Modifier) -> Unit) {
    val columns = cardGridColumns(count, widthDp)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        (0 until count).chunked(columns).forEach { row ->
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val cell = (maxWidth - 10.dp * (columns - 1)) / columns
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.Top) {
                    row.forEach { index -> item(index, Modifier.width(cell)) }
                }
            }
        }
    }
}

/** Progress bar with milestone gift boxes at their card counts (".mtrack"). */
@Composable
private fun MilestoneTrack(view: CardEventPlayerView, animate: Boolean, onMilestones: () -> Unit) {
    val total = view.definition.cards.size.coerceAtLeast(1)
    val description = localized(TextKey.CardEventProgressA11y, "owned" to view.distinctOwned, "total" to total)
    val open = localized(TextKey.CardEventViewMilestones)
    BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 8.dp, end = 20.dp, top = 2.dp).height(82.dp)
        .clearAndSetSemantics { contentDescription = description; onClick(label = open) { onMilestones(); true } }
        .testTag("card_event_milestone_track")) {
        val width = maxWidth
        A1ProgressBar(view.distinctOwned / total.toFloat(), Modifier.padding(top = 20.dp), height = 16.dp)
        val last = view.milestones.maxOfOrNull { it.milestone.distinctCards }
        view.milestones.forEach { item ->
            val n = item.milestone.distinctCards
            val big = n == last && n == total
            val box = if (big) 56.dp else 48.dp
            // Tapping a gift box scrolls to the milestone rewards, where it is claimed.
            Column(
                Modifier.offset(x = width * (n / total.toFloat()) - box / 2, y = if (big) (-2).dp else 2.dp).width(box)
                    .clip(RoundedCornerShape(12.dp)).clickable(onClick = onMilestones).testTag("card_event_milestone_node:$n"),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                MilestoneBox(item.state, if (big) Icons.Rounded.WorkspacePremium else Icons.Rounded.Redeem, box, if (big) 18.dp else 15.dp, animate)
                Text(localized(TextKey.CardEventCardCount, "count" to n), style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp, lineHeight = 13.sp),
                    fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
private fun MilestoneBox(state: CardMilestoneState, icon: ImageVector, size: Dp, radius: Dp, animate: Boolean) {
    val (fill, edge, tint) = when (state) {
        CardMilestoneState.CLAIMED -> Triple(Brush.verticalGradient(listOf(Color(0xFFDFF8D0), Color(0xFFDFF8D0))), A1Palette.GreenDeep, A1Palette.Green2)
        CardMilestoneState.CLAIMABLE -> Triple(Brush.verticalGradient(listOf(Color(0xFFFFE066), Color(0xFFFFC21A))), A1Palette.YellowBorder, A1Palette.YellowBorder)
        CardMilestoneState.LOCKED -> Triple(Brush.verticalGradient(listOf(Color.White, Color.White)), A1Palette.Line, Color(0xFF8AA6C8))
    }
    val shadow = if (state == CardMilestoneState.CLAIMABLE) A1Palette.YellowDeep else edge
    val wiggle = if (state == CardMilestoneState.CLAIMABLE && animate) {
        val t = rememberInfiniteTransition(label = "wig")
        t.animateFloat(0f, 0f, infiniteRepeatable(keyframes {
            durationMillis = 1_600
            0f at 960; -12f at 1_120; 10f at 1_280; -6f at 1_440; 0f at 1_600
        }), label = "a").value
    } else 0f
    Box(
        Modifier.size(size, size + 3.dp).padding(bottom = 3.dp)
            .drawBehind { drawRoundRect(shadow, topLeft = Offset(0f, 3.dp.toPx()), size = this.size, cornerRadius = CornerRadius(radius.toPx())) }
            .background(fill, RoundedCornerShape(radius)).border(3.dp, edge, RoundedCornerShape(radius)),
        contentAlignment = Alignment.Center
    ) {
        Icon(if (state == CardMilestoneState.CLAIMED) Icons.Rounded.CheckCircle else icon, null, tint = tint, modifier = Modifier.size(28.dp).rotate(wiggle))
    }
}

@Composable
private fun ExchangeEntry(view: CardEventPlayerView, onExchange: () -> Unit) {
    val def = view.definition
    // The server may list only owned cards: a card is missing when no copy is owned.
    val missing = def.cards.map { it.code }.toSet() - view.cards.filter { it.quantity > 0 }.map { it.code }.toSet()
    val candidates = def.cards.filter { it.code in missing && it.rarity !in def.exchange.excludedRarities }
    val cost = def.exchange.cost
    val hint = when {
        view.exchangeAvailable -> localized(TextKey.CardEventExchangeHint, "cost" to cost)
        missing.isEmpty() -> localized(TextKey.CardEventExchangeComplete)
        candidates.isEmpty() -> localized(TextKey.CardEventExchangeOnlyLegendary)
        view.phase != CardEventPhase.ACTIVE && view.phase != CardEventPhase.CLAIM_ONLY -> localized(TextKey.CardEventExchangeClosed)
        else -> localized(TextKey.CardEventExchangeNotEnough, "cost" to cost, "count" to view.spareCopies)
    }
    Column(Modifier.fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ArcadeActionButton(
            label = localized(TextKey.CardEventExchangeButton),
            onClick = onExchange,
            icon = Icons.Rounded.SwapHoriz,
            style = ArcadeActionStyle.PRIMARY,
            enabled = view.exchangeAvailable,
            trailing = if (view.spareCopies > 0) ({ SpareTag(view.spareCopies, view.exchangeAvailable) }) else null,
            modifier = Modifier.fillMaxWidth().testTag("card_event_exchange")
        )
        Text(hint, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), fontWeight = FontWeight.SemiBold, color = A1Palette.Muted,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun SpareTag(count: Int, enabled: Boolean) {
    Text(
        localized(TextKey.CardEventSpareTag, "count" to count),
        style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.sp, lineHeight = 16.sp), fontWeight = FontWeight.ExtraBold,
        color = if (enabled) A1Palette.BlueDeep else Color(0xFF4F6685),
        modifier = Modifier.background(Color.White, RoundedCornerShape(11.dp)).padding(horizontal = 9.dp, vertical = 1.dp)
    )
}

// ---------------------------------------------------------------- milestones

@Composable
private fun MilestonesCard(view: CardEventPlayerView, pending: Set<Int>, onClaim: (Int) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().a1Card().testTag("card_event_milestones")) {
        Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 4.dp)) {
            SectionTitle(localized(TextKey.CardEventMilestones))
            Text(localized(TextKey.CardEventMilestonesHint), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), fontWeight = FontWeight.SemiBold,
                color = A1Palette.Muted, modifier = Modifier.padding(top = 2.dp))
        }
        view.milestones.forEachIndexed { index, item ->
            MilestoneRow(item, view.distinctOwned, item.milestone.distinctCards in pending, last = index == view.milestones.lastIndex) { onClaim(item.milestone.distinctCards) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MilestoneRow(item: CardMilestoneView, owned: Int, pending: Boolean, last: Boolean, onClaim: () -> Unit) {
    val m = item.milestone
    val a11y = localized(TextKey.CardEventMilestoneA11y, "count" to m.distinctCards)
    Row(
        Modifier.fillMaxWidth().drawBehind {
            if (!last) drawLine(A1Palette.SurfaceAlt2, Offset(0f, size.height), Offset(size.width, size.height), 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))
        }.padding(horizontal = 14.dp, vertical = 12.dp).semantics(mergeDescendants = true) { contentDescription = a11y }.testTag("card_event_milestone:${m.distinctCards}"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val (fill, edge) = when (item.state) {
            CardMilestoneState.CLAIMABLE -> Brush.verticalGradient(listOf(Color(0xFFFFE066), Color(0xFFFFC21A))) to A1Palette.YellowBorder
            CardMilestoneState.CLAIMED -> Brush.verticalGradient(listOf(Color(0xFFDFF8D0), Color(0xFFDFF8D0))) to A1Palette.GreenDeep
            CardMilestoneState.LOCKED -> Brush.verticalGradient(listOf(A1Palette.SurfaceAlt, A1Palette.SurfaceAlt)) to A1Palette.Line
        }
        Column(
            Modifier.size(54.dp, 58.dp).background(fill, RoundedCornerShape(16.dp)).border(2.dp, edge, RoundedCornerShape(16.dp)),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically)
        ) {
            Text("${m.distinctCards}", style = MaterialTheme.typography.headlineSmall.copy(fontSize = 21.sp, lineHeight = 23.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
            Text(localized(TextKey.CardEventCardsUnit), style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 13.sp), fontWeight = FontWeight.Bold, color = A1Palette.Muted)
        }
        FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MilestoneChips(m, plus = false)
        }
        when (item.state) {
            CardMilestoneState.CLAIMABLE -> ArcadeActionButton(
                label = localized(TextKey.CardEventClaim), onClick = onClaim, style = ArcadeActionStyle.GOLD, compact = true, enabled = !pending,
                modifier = Modifier.width(androidx.compose.foundation.layout.IntrinsicSize.Max).testTag("card_event_claim:${m.distinctCards}")
            )
            CardMilestoneState.CLAIMED -> A1Tag(localized(TextKey.CardEventClaimed), A1TagTone.GREEN, icon = Icons.Rounded.Check)
            CardMilestoneState.LOCKED -> A1Tag("${owned.coerceAtMost(m.distinctCards)}/${m.distinctCards}", A1TagTone.BLUE, icon = Icons.Rounded.Lock)
        }
    }
}

/** Reward chips of a milestone: gold, XP, gems, then the frame and title (gold "special" chips). */
@Composable
internal fun MilestoneChips(m: CardEventMilestone, plus: Boolean) {
    val sign = if (plus) "+" else ""
    if (m.gold > 0) RewardChip("$sign${fullNumber(m.gold.toLong())}") { A1CoinIcon(size = 18.dp) }
    if (m.xp > 0) RewardChip("$sign${fullNumber(m.xp.toLong())} XP") { Icon(Icons.Rounded.Star, null, tint = A1Palette.Blue2, modifier = Modifier.size(18.dp)) }
    if (m.gems > 0) RewardChip("$sign${fullNumber(m.gems.toLong())}") { A1GemIcon(size = 17.dp) }
    m.frameId?.let { frame ->
        RewardChip(localized(TextKey.CardEventFrameReward, "name" to cosmeticLabel(frame, "frame_")), special = true) {
            com.hienthai.fastowin.ui.components.AvatarFrameOnly(frame, 22.dp)
        }
    }
    m.titleId?.let { title ->
        RewardChip(localized(TextKey.CardEventTitleReward, "name" to milestoneTitleName(title)), special = true) {
            Icon(Icons.Rounded.WorkspacePremium, null, tint = Color(0xFFE09A00), modifier = Modifier.size(18.dp))
        }
    }
}

/** Milestone title name from the server catalog (`GET /api/titles`); before it loads, the id turned into words. */
@Composable
internal fun milestoneTitleName(titleId: String): String {
    val titles by com.hienthai.fastowin.data.cosmetics.ServerTitleCatalog.titles.collectAsState()
    return titles[titleId]?.name(LocalLocalization.current.language)?.takeIf { it.isNotBlank() } ?: cosmeticLabel(titleId, "title_")
}

/**
 * Display name made from a frame or title id when no catalog name is known: "title_noel_2026" → "Noel 2026".
 * Frames have no event-specific catalog name yet, so the frame chip always uses this.
 */
internal fun cosmeticLabel(id: String, prefix: String): String =
    id.removePrefix(prefix).split('_').filter { it.isNotBlank() }.joinToString(" ") { part -> part.replaceFirstChar { it.uppercaseChar() } }

// ---------------------------------------------------------------- rules

@Composable
private fun RulesCard(view: CardEventPlayerView, modifier: Modifier) {
    val def = view.definition
    val drops = def.drops
    val modes = localized(when {
        MatchType.CASUAL in drops.matchTypes && MatchType.RANKED in drops.matchTypes -> TextKey.CardEventModesBoth
        MatchType.RANKED in drops.matchTypes -> TextKey.CardEventModeRanked
        else -> TextKey.CardEventModeCasual
    })
    val count = drops.cardsPerMatchDrop
    val leave = localized(TextKey.CardEventRuleLeave)
    val rules = buildList {
        add(Triple(Icons.Rounded.EmojiEvents, Color(0xFFFFC21A), if (drops.winChancePercent >= 100) localized(TextKey.CardEventRuleWinCertain, "modes" to modes, "count" to count)
            else localized(TextKey.CardEventRuleWinChance, "modes" to modes, "percent" to drops.winChancePercent, "count" to count)))
        if (drops.drawChancePercent == drops.lossChancePercent) {
            add(Triple(Icons.Rounded.Balance, A1Palette.Blue2, localized(TextKey.CardEventRuleDrawLoss, "percent" to drops.drawChancePercent, "count" to count) + " " + leave))
        } else {
            add(Triple(Icons.Rounded.Balance, A1Palette.Blue2, localized(TextKey.CardEventRuleDraw, "percent" to drops.drawChancePercent, "count" to count)))
            add(Triple(Icons.Rounded.Balance, A1Palette.Blue2, localized(TextKey.CardEventRuleLoss, "percent" to drops.lossChancePercent, "count" to count) + " " + leave))
        }
        if (drops.checkInCards > 0) add(Triple(Icons.Rounded.CalendarMonth, A1Palette.Green2, localized(TextKey.CardEventRuleCheckIn, "count" to drops.checkInCards)))
        add(Triple(Icons.Rounded.Block, Color(0xFF8AA6C8), localized(TextKey.CardEventRuleNoDrop)))
        add(Triple(Icons.Rounded.SwapHoriz, A1Palette.Purple2, localized(
            if (CardRarity.LEGENDARY in def.exchange.excludedRarities) TextKey.CardEventRuleExchangeNoLegendary else TextKey.CardEventRuleExchange, "cost" to def.exchange.cost)))
        val dropEnd = lastCountingMinute(def.endsAtEpochMillis)
        val claimEnd = lastCountingMinute(def.claimEndsAtEpochMillis)
        add(Triple(Icons.Rounded.Schedule, A1Palette.Red2, localized(TextKey.CardEventRuleSchedule,
            "dropEnd" to localized(TextKey.CardEventDateTime, "time" to vnHourMinute(dropEnd), "date" to vnDayMonth(dropEnd)),
            "claimEnd" to localized(TextKey.CardEventDateTime, "time" to vnHourMinute(claimEnd), "date" to vnDayMonth(claimEnd)))))
    }
    Column(modifier.fillMaxWidth().a1Card().padding(horizontal = 18.dp, vertical = 16.dp).testTag("card_event_rules"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionTitle(localized(TextKey.CardEventRulesTitle), icon = Icons.AutoMirrored.Rounded.MenuBook)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rules.forEach { (icon, color, text) ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                    Box(Modifier.size(30.dp).background(color, RoundedCornerShape(9.dp)).border(2.dp, A1Palette.Line, RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
                        Icon(icon, null, tint = Color.White, modifier = Modifier.size(17.dp))
                    }
                    Text(boldMarked(text), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 21.sp), color = A1Palette.Ink, modifier = Modifier.weight(1f))
                }
            }
        }
        DropRates(def)
    }
}

@Composable
private fun DropRates(def: CardEventDefinition) {
    val vietnamese = LocalLocalization.current.language == com.hienthai.fastowin.localization.AppLanguage.VIETNAMESE
    val total = def.cards.sumOf { it.weight.toLong() }
    Column {
        Text(localized(TextKey.CardEventDropRates), style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp), fontWeight = FontWeight.ExtraBold,
            color = A1Palette.Ink, modifier = Modifier.padding(top = 4.dp, bottom = 2.dp))
        val groups = def.cards.groupBy { it.rarity }.entries.sortedBy { it.key.ordinal }
        groups.forEachIndexed { index, (rarity, cards) ->
            // One rate per rarity when its cards share a weight; otherwise the range.
            val rates = cards.map { ratePercent(it.weight, total, vietnamese) }.distinct()
            Row(
                Modifier.fillMaxWidth().drawBehind {
                    drawLine(A1Palette.SurfaceAlt2, Offset(0f, size.height), Offset(size.width, size.height), 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))
                }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(Modifier.widthIn(min = 94.dp), contentAlignment = Alignment.Center) { RarityTag(rarity) }
                Text(localized(TextKey.CardEventCardCount, "count" to cards.size), style = MaterialTheme.typography.bodyMedium, color = A1Palette.Ink, modifier = Modifier.weight(1f))
                Text(rates.joinToString(" – "), style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
            }
        }
    }
}

// ---------------------------------------------------------------- swap sheet

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExchangeSheet(
    view: CardEventPlayerView,
    busy: Boolean,
    imageUrl: (CardEventPlayerView, String, Int) -> String,
    onDismiss: () -> Unit,
    onConfirm: (List<PlayerCardView>) -> Unit
) {
    val def = view.definition
    val cost = def.exchange.cost
    val weights = def.cards.associate { it.code to it.weight }
    val spares = view.cards.filter { it.quantity > 1 }.sortedWith(compareByDescending<PlayerCardView> { it.quantity }.thenByDescending { weights[it.code] ?: 0 }.thenBy { it.code })
    val picks = remember(view.version, view.cards) { mutableStateMapOf<String, Int>().apply { putAll(defaultExchangePick(def, view.cards)) } }
    val selected = picks.values.sum()
    // The server may list only owned cards: a card is missing when no copy is owned.
    val missing = def.cards.map { it.code }.toSet() - view.cards.filter { it.quantity > 0 }.map { it.code }.toSet()
    val candidates = def.cards.filter { it.code in missing && it.rarity !in def.exchange.excludedRarities }
    A1BottomSheet(
        title = localized(TextKey.CardEventExchangeTitle),
        onDismissRequest = onDismiss,
        titleFontSize = 26.sp,
        titleTrailing = { ArcadeHeaderIconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = localized(TextKey.Close)) } },
        footer = {
            ArcadeActionButton(
                label = if (busy) localized(TextKey.CardEventExchanging) else localized(TextKey.CardEventExchangeCta, "cost" to cost),
                onClick = { onConfirm(picks.filterValues { it > 0 }.map { PlayerCardView(it.key, it.value) }) },
                icon = Icons.Rounded.SwapHoriz,
                style = ArcadeActionStyle.GOLD, large = true,
                enabled = selected == cost && !busy && view.exchangeAvailable,
                modifier = Modifier.fillMaxWidth().testTag("card_exchange_confirm")
            )
        }
    ) {
        Text(boldMarked(localized(if (CardRarity.LEGENDARY in def.exchange.excludedRarities) TextKey.CardEventExchangeIntro else TextKey.CardEventExchangeIntroAny, "cost" to cost)),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 18.sp), color = A1Palette.Muted)
        Row(
            Modifier.fillMaxWidth().a1Card(radius = 18.dp, depth = 0.dp, background = A1Palette.SurfaceAlt).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(cost) { i -> Slot(filled = i < selected) }
            }
            Text(localized(TextKey.CardEventExchangeSelected, "count" to selected, "cost" to cost), style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = A1Palette.Line)
            Box(contentAlignment = Alignment.Center) {
                com.hienthai.fastowin.ui.components.EventCardBackMini(accent = parseAccent(def.accentColor))
                Icon(Icons.Rounded.QuestionMark, null, tint = Color.White, modifier = Modifier.size(20.dp).padding(bottom = 2.dp))
            }
        }
        Column {
            spares.forEachIndexed { index, item ->
                val card = def.cards.firstOrNull { it.code == item.code } ?: return@forEachIndexed
                val chosen = picks[item.code] ?: 0
                val spare = item.quantity - 1
                val name = card.displayName()
                Row(
                    Modifier.fillMaxWidth().drawBehind {
                        if (index < spares.lastIndex) drawLine(A1Palette.SurfaceAlt2, Offset(0f, size.height), Offset(size.width, size.height), 2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))
                    }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EventCardTile(card, item.quantity, imageUrl(view, card.code, card.imageVersion), Modifier.width(48.dp), size = EventCardSize.TINY)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(name, style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, lineHeight = 18.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
                        Text(localized(TextKey.CardEventSpareCount, "count" to spare), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StepButton(Icons.Rounded.Remove, localized(TextKey.CardEventRemoveOne, "name" to name), enabled = chosen > 0) { picks[item.code] = chosen - 1 }
                        Text("$chosen", style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink,
                            textAlign = TextAlign.Center, modifier = Modifier.width(22.dp))
                        StepButton(Icons.Rounded.Add, localized(TextKey.CardEventAddOne, "name" to name), enabled = chosen < spare && selected < cost) { picks[item.code] = chosen + 1 }
                    }
                }
            }
        }
        if (candidates.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(localized(TextKey.CardEventPossible), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), fontWeight = FontWeight.SemiBold,
                color = A1Palette.Muted, modifier = Modifier.align(Alignment.CenterVertically))
            candidates.forEach { A1Tag(it.displayName(), when (it.rarity) { CardRarity.COMMON -> A1TagTone.BLUE; CardRarity.RARE -> A1TagTone.PURPLE; CardRarity.LEGENDARY -> A1TagTone.YELLOW }) }
        }
    }
}

@Composable
private fun Slot(filled: Boolean) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier.size(30.dp, 40.dp).then(
            if (filled) Modifier.background(Brush.verticalGradient(listOf(A1Palette.Blue1, A1Palette.Blue2)), shape).border(2.dp, A1Palette.Line, shape)
            else Modifier.background(Color(0xFFF1F6FC), shape).drawBehind {
                drawRoundRect(Color(0xFF8AA6C8), cornerRadius = CornerRadius(8.dp.toPx()),
                    style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))))
            }
        )
    )
}

@Composable
private fun StepButton(icon: ImageVector, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp, 43.dp).graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .a1Card(radius = 12.dp, depth = 3.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = A1Palette.Line) }
}

// ---------------------------------------------------------------- card details

@Composable
private fun CardDetailSheet(view: CardEventPlayerView, card: CardEventCard, url: String, onDismiss: () -> Unit) {
    val def = view.definition
    val owned = view.cards.firstOrNull { it.code == card.code }?.quantity ?: 0
    val total = def.cards.sumOf { it.weight.toLong() }
    val vietnamese = LocalLocalization.current.language == com.hienthai.fastowin.localization.AppLanguage.VIETNAMESE
    val modes = localized(when {
        MatchType.CASUAL in def.drops.matchTypes && MatchType.RANKED in def.drops.matchTypes -> TextKey.CardEventModesBoth
        MatchType.RANKED in def.drops.matchTypes -> TextKey.CardEventModeRanked
        else -> TextKey.CardEventModeCasual
    })
    A1BottomSheet(title = "", onDismissRequest = onDismiss) {
        Box(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                EventCardTile(card, owned, url, Modifier.width(118.dp))
                Text(card.displayName(), style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink,
                    modifier = Modifier.padding(top = 6.dp).semantics { heading() })
                val other = if (vietnamese) card.nameEn else card.nameVi
                if (other.isNotBlank() && other != card.displayName()) Text(other, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RarityTag(card.rarity, rate = ratePercent(card.weight, total, vietnamese))
                    A1Tag(if (owned > 0) localized(TextKey.CardEventOwnCount, "count" to owned) else localized(TextKey.CardEventNotOwned), A1TagTone.BLUE)
                }
                Text(
                    localized(if (card.rarity in def.exchange.excludedRarities) TextKey.CardEventSourcesNoExchange else TextKey.CardEventSources, "modes" to modes, "cost" to def.exchange.cost),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 18.sp), color = A1Palette.Muted, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            ArcadeHeaderIconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopEnd)) { Icon(Icons.Rounded.Close, contentDescription = localized(TextKey.Close)) }
        }
    }
}

// ---------------------------------------------------------------- milestone reward dialog

/**
 * Reward dialog after claiming a milestone. The full-set milestone (frame) previews the frame on the
 * player's avatar with "Equip frame now"; smaller milestones only list gold, gems and XP.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CardMilestoneDialog(
    milestone: CardEventMilestone,
    theme: String?,
    isFullSet: Boolean,
    displayName: String,
    avatarId: String?,
    avatarImageUrl: String,
    onEquipFrame: ((String) -> Unit)?,
    onDismiss: () -> Unit,
    animate: Boolean = true
) {
    com.hienthai.fastowin.ui.components.StartupAwareDialog(onDismissRequest = onDismiss, properties = arcadeDialogProperties()) {
        CardMilestoneDialogContent(milestone, theme, isFullSet, displayName, avatarId, avatarImageUrl, onEquipFrame, onDismiss, animate)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CardMilestoneDialogContent(
    milestone: CardEventMilestone,
    theme: String?,
    isFullSet: Boolean,
    displayName: String,
    avatarId: String?,
    avatarImageUrl: String,
    onEquipFrame: ((String) -> Unit)?,
    onDismiss: () -> Unit,
    animate: Boolean = true
) {
    val frame = milestone.frameId
    val spin = if (animate) rememberInfiniteTransition(label = "rays").animateFloat(0f, 360f, infiniteRepeatable(tween(16_000, easing = LinearEasing)), label = "s").value else 0f
    Box(Modifier.fillMaxSize().background(A1Palette.Scrim).padding(horizontal = 22.dp, vertical = 24.dp).testTag("card_milestone_dialog"), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 420.dp).fillMaxWidth().a1Card(radius = 26.dp, depth = 6.dp).clip(RoundedCornerShape(26.dp))
                .drawBehind { drawRotate(spin, Offset(size.width / 2, size.height * 0.36f)) { drawGoldRays(Offset(size.width / 2, size.height * 0.36f), 260.dp.toPx()) } }
                .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val ribbon = when {
                isFullSet && theme != null -> localized(TextKey.CardEventFullSet, "theme" to theme.uppercase())
                isFullSet -> localized(TextKey.CardEventFullSetGeneric)
                else -> localized(TextKey.CardEventMilestoneRibbon)
            }
            Ribbon(ribbon)
            if (frame != null) {
                PlayerAvatar(displayName = displayName, avatarId = avatarId, frameId = frame, size = 148.dp, imageUrl = avatarImageUrl)
            }
            Text(localized(TextKey.CardEventMilestoneReward, "count" to milestone.distinctCards), style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MilestoneChips(milestone.copy(titleId = null), plus = true)
            }
            milestone.titleId?.let { title ->
                Column(Modifier.padding(top = 12.dp, bottom = 4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(localized(TextKey.CardEventNewTitle), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
                    Row(
                        Modifier.background(Color(0xFFECE3FF), RoundedCornerShape(14.dp)).border(2.dp, Color(0xFFA98AF0), RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.WorkspacePremium, null, tint = Color(0xFFE09A00), modifier = Modifier.size(18.dp))
                        Text(milestoneTitleName(title), style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.PurpleDeep)
                    }
                }
            }
            Column(Modifier.fillMaxWidth().padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (frame != null && onEquipFrame != null) {
                    ArcadeActionButton(localized(TextKey.CardEventWearFrame), onClick = { onEquipFrame(frame) }, style = ArcadeActionStyle.GOLD, large = true,
                        modifier = Modifier.fillMaxWidth().testTag("card_milestone_equip"))
                    ArcadeActionButton(localized(TextKey.LaterSentence), onClick = onDismiss, style = ArcadeActionStyle.OUTLINE, modifier = Modifier.fillMaxWidth())
                } else {
                    ArcadeActionButton(localized(TextKey.Continue), onClick = onDismiss, style = ArcadeActionStyle.GOLD, large = true, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

/** Red ribbon heading of reward dialogs (".ribbon", 50dp high, 26sp). */
@Composable
private fun Ribbon(text: String) {
    Box(
        Modifier.fillMaxWidth().padding(bottom = 14.dp).heightIn(min = 50.dp).padding(bottom = 5.dp)
            .drawBehind { drawRoundRect(A1Palette.RedDeep, topLeft = Offset(0f, 5.dp.toPx()), size = size, cornerRadius = CornerRadius(12.dp.toPx())) }
            .background(Brush.verticalGradient(listOf(A1Palette.Red1, A1Palette.Red2)), RoundedCornerShape(12.dp))
            .border(3.dp, A1Palette.RedDeep, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MaterialTheme.typography.displayMedium.copy(fontSize = 26.sp, lineHeight = 32.sp, shadow = Shadow(A1Palette.RedDeep, com.hienthai.fastowin.ui.components.a1ShadowOffset(3.dp), 0f)),
            color = Color.White, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
    }
}

/** Pale gold rays behind the milestone avatar (".dialog .rays", #fff5b0): white rays would vanish on the white card. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawGoldRays(center: Offset, radius: Float) {
    val brush = Brush.radialGradient(0f to Color(0xB3FFF1A8), 0.5f to Color(0x66FFF5B0), 1f to Color.Transparent, center = center, radius = radius)
    for (i in 0 until 36 step 2) {
        val a0 = i * 10.0 * kotlin.math.PI / 180
        val a1 = (i + 1) * 10.0 * kotlin.math.PI / 180
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(center.x, center.y)
            lineTo(center.x + radius * kotlin.math.cos(a0).toFloat(), center.y + radius * kotlin.math.sin(a0).toFloat())
            lineTo(center.x + radius * kotlin.math.cos(a1).toFloat(), center.y + radius * kotlin.math.sin(a1).toFloat())
            close()
        }
        drawPath(path, brush)
    }
}
