package com.hienthai.fastowin.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.protocol.CardEventPhase
import com.hienthai.fastowin.protocol.CardEventPlayerView
import com.hienthai.fastowin.state.CardReveal
import com.hienthai.fastowin.ui.theme.A1Palette

private const val DAY = 86_400_000L
private const val HOUR = 3_600_000L

/** Short time-left label for the Home banner chip ("9 ngày", "5 giờ"), or "Claim" once drops ended. */
@Composable
internal fun eventTimeLeftShort(view: CardEventPlayerView, now: Long): String {
    if (view.phase == CardEventPhase.CLAIM_ONLY) return localized(TextKey.CardEventDropsOverShort)
    val left = (view.definition.endsAtEpochMillis - now).coerceAtLeast(0)
    return if (left >= DAY) localized(TextKey.CardEventDaysShort, "count" to left / DAY)
    else localized(TextKey.CardEventHoursShort, "count" to ((left + HOUR - 1) / HOUR).coerceAtLeast(1))
}

/**
 * Home banner (".evb"): 2.2:1 artwork with a time-left chip, then the event name, a thin progress bar and
 * "5/8". Replaces the mascot's speech bubble while an event is visible so PLAY NOW stays on screen at 360dp.
 */
@Composable
fun HomeCardEventBanner(view: CardEventPlayerView, bannerUrl: String, now: Long, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val def = view.definition
    val name = def.displayName()
    val total = def.cards.size
    val timeLeft = eventTimeLeftShort(view, now)
    val claimOnly = view.phase == CardEventPhase.CLAIM_ONLY
    val description = localized(TextKey.CardEventBannerA11y, "name" to name, "owned" to view.distinctOwned, "total" to total, "time" to timeLeft)
    Column(
        modifier
            .fillMaxWidth()
            .a1Card(radius = 18.dp, depth = 4.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClick = onOpen)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .testTag("home_card_event_banner")
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(2.2f).drawBehind {
            drawLine(A1Palette.Line, Offset(0f, size.height - 1.5.dp.toPx()), Offset(size.width, size.height - 1.5.dp.toPx()), 3.dp.toPx())
        }.padding(bottom = 3.dp)) {
            com.hienthai.fastowin.ui.screens.EventBannerArt(bannerUrl, Modifier.fillMaxSize())
            Row(
                Modifier.align(Alignment.TopEnd).offset((-6).dp, 6.dp).height(24.dp)
                    .background(if (claimOnly) Color(0xFFD0303A) else A1Palette.Ink, RoundedCornerShape(12.dp))
                    .border(2.dp, Color.White, RoundedCornerShape(12.dp)).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(if (claimOnly) Icons.Rounded.HourglassBottom else Icons.Rounded.Timer, null, tint = Color(0xFFFFE066), modifier = Modifier.size(14.dp))
                Text(timeLeft, style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.sp, lineHeight = 14.sp, fontFeatureSettings = "tnum"), fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1)
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 8.dp, top = 6.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(name, style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, lineHeight = 17.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    com.hienthai.fastowin.ui.screens.A1ProgressBar(view.distinctOwned / total.coerceAtLeast(1).toFloat(), Modifier.weight(1f), height = 10.dp)
                    Text("${view.distinctOwned}/$total", style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp, lineHeight = 15.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink, maxLines = 1)
                }
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = A1Palette.Line, modifier = Modifier.size(24.dp))
        }
    }
}

/**
 * Card row on the match result (".evrow"): the card that dropped with collection progress and a
 * new/duplicate tag, or a light note when a draw/loss did not drop one. Opens the event screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CardEventResultRow(
    view: CardEventPlayerView,
    reveal: CardReveal?,
    imageUrl: String,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val def = view.definition
    val theme = def.theme()
    val total = def.cards.size
    val card = reveal?.let { r -> def.cards.firstOrNull { it.code == r.cardCode } }
    Row(
        modifier.fillMaxWidth().a1Card().padding(horizontal = 14.dp, vertical = 12.dp).testTag(if (card != null) "result_card_event" else "result_card_event_none"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (card != null && reveal != null) {
            EventCardTile(card, reveal.owned, imageUrl, Modifier.width(64.dp), size = EventCardSize.MINI)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    if (theme != null) localized(TextKey.CardEventResultLabel, "theme" to theme, "owned" to reveal.distinctOwned, "total" to total)
                    else localized(TextKey.CardEventResultLabelGeneric, "owned" to reveal.distinctOwned, "total" to total),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), fontWeight = FontWeight.Bold, color = A1Palette.Muted
                )
                Text(card.displayName(), style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, lineHeight = 20.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    RarityTag(card.rarity)
                    A1Tag(if (reveal.isNew) localized(TextKey.CardEventNewTag) else localized(TextKey.CardEventDuplicateTag, "count" to reveal.owned), A1TagTone.RED)
                }
            }
        } else {
            // Grey card back: no card this time.
            EventCardBack(
                Modifier.size(40.dp, 56.dp).graphicsLayer { alpha = 0.55f },
                accent = Color(0xFF9AA9BC), radius = 8.dp, borderWidth = 2.dp
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(if (theme != null) localized(TextKey.CardEventNoCardTitle, "theme" to theme) else localized(TextKey.CardEventNoCardTitleGeneric),
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, lineHeight = 19.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
                val drops = def.drops
                Text(
                    if (drops.winChancePercent >= 100 && drops.drawChancePercent == drops.lossChancePercent) localized(TextKey.CardEventNoCardHint, "percent" to drops.drawChancePercent)
                    else localized(TextKey.CardEventNoCardHintGeneric),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.sp), fontWeight = FontWeight.SemiBold, color = A1Palette.Muted
                )
            }
        }
        if (card != null) ArcadeHeaderIconButton(onClick = onOpen) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = localized(TextKey.CardEventOpenEvent))
        }
    }
}

/** Check-in sheet row: "Noel event · each check-in gives 1 more card" with a "+1 card" tag. */
@Composable
fun CheckInCardEventRow(view: CardEventPlayerView, modifier: Modifier = Modifier) {
    val def = view.definition
    val theme = def.theme()
    val count = def.drops.checkInCards
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier.fillMaxWidth().padding(bottom = 3.dp)
            .drawBehind { drawRoundRect(A1Palette.RedDeep, topLeft = Offset(0f, 3.dp.toPx()), size = size, cornerRadius = androidx.compose.ui.geometry.CornerRadius(18.dp.toPx())) }
            .background(Brush.horizontalGradient(listOf(Color(0xFFFFF0F0), Color.White)), shape)
            .border(2.dp, Color(0xFFC0202C), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("check_in_card_event"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        EventCardBackMini(accent = parseAccent(def.accentColor))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(if (theme != null) localized(TextKey.CardEventHeader, "theme" to theme) else def.displayName(),
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, lineHeight = 18.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
            Text(localized(TextKey.CardEventCheckInBody, "count" to count), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
        }
        A1Tag(localized(TextKey.CardEventPlusCards, "count" to count), A1TagTone.RED, medium = true)
    }
}

/** "+1 🂠" after the gold amount on the check-in button. */
@Composable
fun CheckInCardTrailing(count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        A1CoinIcon(size = 26.dp)
        A1OutlinedText(
            "+$count",
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
            outline = A1Palette.YellowDeep, outlineWidth = 3.dp
        )
        Icon(Icons.Rounded.Style, null, tint = Color.White, modifier = Modifier.size(24.dp))
    }
}


/**
 * What screens outside the event (Home, check-in, match result) need from the card event. Provided once at
 * the app root so those screens do not thread extra parameters; null for guests and in isolated previews.
 */
data class CardEventBinding(
    val state: com.hienthai.fastowin.state.CardEventUiState,
    val imageUrl: (CardEventPlayerView, String, Int) -> String,
    val onOpen: () -> Unit,
    /** Pins countdowns in previews and screenshot tests. */
    val frozenNow: Long? = null
)

val LocalCardEvent = androidx.compose.runtime.compositionLocalOf<CardEventBinding?> { null }

/**
 * App-wide card event dialogs: the queued card flips (match, check-in, exchange) and, once those are gone,
 * the milestone reward dialog. [holdReveals] keeps flips back while a match is being played.
 */
@Composable
fun CardEventOverlays(
    state: com.hienthai.fastowin.state.CardEventUiState,
    imageUrl: (CardEventPlayerView, String, Int) -> String,
    checkInReward: com.hienthai.fastowin.protocol.ServerMessage.DailyCheckInResult?,
    holdReveals: Boolean,
    displayName: String,
    avatarId: String?,
    avatarImageUrl: String,
    onDismissReveal: () -> Unit,
    onCheckInRevealsDone: () -> Unit,
    onDismissMilestone: () -> Unit,
    onEquipFrame: ((String) -> Unit)?
) {
    val view = state.view ?: return
    val reveal = state.reveals.firstOrNull()
    if (reveal != null) {
        if (holdReveals) return
        val card = view.definition.cards.firstOrNull { it.code == reveal.cardCode }
        if (card == null) {
            androidx.compose.runtime.LaunchedEffect(reveal.key) { onDismissReveal() }
            return
        }
        val theme = view.definition.theme()
        val title = when (reveal.source) {
            com.hienthai.fastowin.protocol.CardGrantSource.CHECK_IN -> localized(TextKey.CardEventCheckInRewardTitle)
            com.hienthai.fastowin.protocol.CardGrantSource.EXCHANGE -> localized(TextKey.CardEventExchangeRevealTitle)
            else -> theme?.let { localized(TextKey.CardEventRevealTitle, "theme" to it) } ?: localized(TextKey.CardEventRevealTitleGeneric)
        }
        val chips = if (reveal.source == com.hienthai.fastowin.protocol.CardGrantSource.CHECK_IN) {
            checkInRevealChips(checkInReward, theme, state.reveals.count { it.source == reveal.source })
        } else emptyList()
        androidx.compose.runtime.key(reveal.key) {
            CardRevealOverlay(
                title = title,
                card = card,
                imageUrl = imageUrl(view, card.code, card.imageVersion),
                isNew = reveal.isNew,
                owned = reveal.owned,
                distinctOwned = reveal.distinctOwned,
                totalCards = view.definition.cards.size,
                accent = parseAccent(view.definition.accentColor),
                chips = chips,
                onDismiss = {
                    val checkInDone = reveal.source == com.hienthai.fastowin.protocol.CardGrantSource.CHECK_IN &&
                        state.reveals.drop(1).none { it.source == com.hienthai.fastowin.protocol.CardGrantSource.CHECK_IN }
                    onDismissReveal()
                    if (checkInDone) onCheckInRevealsDone()
                }
            )
        }
        return
    }
    val milestone = state.claimedMilestone ?: return
    com.hienthai.fastowin.ui.screens.CardMilestoneDialog(
        milestone = milestone,
        theme = view.definition.theme(),
        isFullSet = milestone.distinctCards >= view.definition.cards.size,
        displayName = displayName,
        avatarId = avatarId,
        avatarImageUrl = avatarImageUrl,
        onEquipFrame = onEquipFrame,
        onDismiss = onDismissMilestone
    )
}

/** Check-in flip chips (".reveal .pill"): the day's gold/XP/gems, then "+N thẻ Noel". */
@Composable
fun checkInRevealChips(
    reward: com.hienthai.fastowin.protocol.ServerMessage.DailyCheckInResult?,
    theme: String?,
    cards: Int
): List<RevealChip> = buildList {
    if (reward != null) {
        if (reward.rewardGold > 0) add(RevealChip("+${com.hienthai.fastowin.ui.format.fullNumber(reward.rewardGold.toLong())}") { A1CoinIcon(size = 18.dp) })
        if (reward.rewardXp > 0) add(RevealChip("+${com.hienthai.fastowin.ui.format.fullNumber(reward.rewardXp.toLong())} XP") {
            Icon(Icons.Rounded.Star, null, tint = A1Palette.Blue2, modifier = Modifier.size(18.dp))
        })
        if (reward.rewardGems > 0) add(RevealChip("+${com.hienthai.fastowin.ui.format.fullNumber(reward.rewardGems.toLong())}") { A1GemIcon(size = 17.dp) })
    }
    val cardText = theme?.let { localized(TextKey.CardEventPlusThemeCards, "count" to cards.toString(), "theme" to it) }
        ?: localized(TextKey.CardEventPlusCards, "count" to cards.toString())
    add(RevealChip(cardText) { Icon(Icons.Rounded.Style, null, tint = Color(0xFFD0303A), modifier = Modifier.size(18.dp)) })
}
