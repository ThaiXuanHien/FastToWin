package com.hienthai.fastowin.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.protocol.CardEventCard
import com.hienthai.fastowin.protocol.CardRarity
import com.hienthai.fastowin.ui.theme.A1Palette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Extra chip above the card (check-in reward: "+80 gold", "+1 Noel card"). */
data class RevealChip(val text: String, val icon: @Composable () -> Unit)

/**
 * Card flip overlay (".reveal"): the card flies in, wobbles, flips in 0.5 s with light rays, then shows
 * the rarity and "new/duplicate" tags. Tap flips at once; the overlay closes itself after 4 s
 * (legendary: 5 s, with a light haptic). With visual effects off the front shows straight away.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CardRevealOverlay(
    title: String,
    card: CardEventCard,
    imageUrl: String,
    isNew: Boolean,
    owned: Int,
    distinctOwned: Int,
    totalCards: Int,
    accent: Color,
    onDismiss: () -> Unit,
    chips: List<RevealChip> = emptyList(),
    animate: Boolean = true,
    vibrate: Boolean = true,
    /** Previews and screenshot tests pin the animation (0 = back, 1 = front). */
    frozenProgress: Float? = null,
    autoClose: Boolean = frozenProgress == null
) {
    val dismiss by rememberUpdatedState(onDismiss)
    Dialog(onDismissRequest = onDismiss, properties = arcadeDialogProperties()) {
        CardRevealContent(title, card, imageUrl, isNew, owned, distinctOwned, totalCards, accent, { dismiss() }, chips, animate, vibrate, frozenProgress, autoClose)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CardRevealContent(
    title: String,
    card: CardEventCard,
    imageUrl: String,
    isNew: Boolean,
    owned: Int,
    distinctOwned: Int,
    totalCards: Int,
    accent: Color,
    onDismiss: () -> Unit,
    chips: List<RevealChip> = emptyList(),
    animate: Boolean = true,
    vibrate: Boolean = true,
    frozenProgress: Float? = null,
    autoClose: Boolean = frozenProgress == null
) {
    val legendary = card.rarity == CardRarity.LEGENDARY
    val haptics = LocalHapticFeedback.current
    // 0 → 1: enter (0–0.24), wobble (0.24–0.6), flip (0.6–1). Tapping jumps to the front.
    val progress = remember(card.code) { Animatable(if (!animate) 1f else frozenProgress ?: 0f) }
    var tapped by remember(card.code) { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    LaunchedEffect(card.code, animate, frozenProgress) {
        if (frozenProgress != null || !animate) return@LaunchedEffect
        progress.animateTo(1f, tween(1_700, easing = CubicBezierEasing(0.3f, 0.7f, 0.3f, 1f)))
    }
    LaunchedEffect(progress.value >= 1f) {
        if (progress.value >= 1f && legendary && vibrate && frozenProgress == null) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    LaunchedEffect(card.code, autoClose) {
        if (!autoClose) return@LaunchedEffect
        delay(if (legendary) 5_000L else 4_000L)
        onDismiss()
    }
    val description = localized(TextKey.CardEventRevealA11y, "title" to title, "name" to card.displayName())
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Color(0xC40B2447))
            .testTag("card_reveal_overlay")
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                if (progress.value < 1f && !tapped) { tapped = true; scope.launch { progress.snapTo(1f) } }
            }
            .semantics { liveRegion = LiveRegionMode.Polite; contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        val cardWidth = minOf(210.dp, maxWidth * 0.56f)
        val spin = if (animate && frozenProgress == null) {
            val t = rememberInfiniteTransition(label = "rays")
            t.animateFloat(0f, 360f, infiniteRepeatable(tween(16_000, easing = LinearEasing)), label = "spin").value
        } else 0f
        Canvas(Modifier.size(520.dp).graphicsLayer { rotationZ = spin }) {
            val c = Offset(size.width / 2, size.height / 2)
            val r = size.minDimension / 2
            // CSS mask "radial-gradient(circle, #000 8%, transparent 62%)" is sized to the box corner (r·√2).
            val brush = Brush.radialGradient(0f to Color(0x66FFF5B0), 0.08f to Color(0x66FFF5B0), 0.62f to Color.Transparent, center = c, radius = r * 1.4142f)
            for (i in 0 until 36 step 2) {
                val a0 = i * 10.0 * PI / 180; val a1 = (i + 1) * 10.0 * PI / 180
                val p = Path().apply {
                    moveTo(c.x, c.y)
                    lineTo(c.x + r * cos(a0).toFloat(), c.y + r * sin(a0).toFloat())
                    lineTo(c.x + r * cos(a1).toFloat(), c.y + r * sin(a1).toFloat()); close()
                }
                drawPath(p, brush)
            }
        }
        Column(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
        ) {
            A1OutlinedText(
                title,
                style = MaterialTheme.typography.displayMedium.copy(fontSize = 34.sp, lineHeight = 37.sp, fontWeight = FontWeight.ExtraBold),
                outline = A1Palette.Line, outlineWidth = 4.dp, textAlign = TextAlign.Center
            )
            if (chips.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    chips.forEach { chip -> RewardChip(chip.text, icon = chip.icon) }
                }
            }
            FlipCard(progress.value, Modifier.width(cardWidth)) { front ->
                if (front) EventCardTile(card, owned.coerceAtLeast(1), imageUrl, isNew = isNew, nameFontSize = 16f, animate = animate)
                else EventCardBack(Modifier.fillMaxSize(), accent = accent)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.graphicsLayer { alpha = ((progress.value - 0.85f) / 0.15f).coerceIn(0f, 1f) }) {
                RarityTag(card.rarity, large = true)
                A1Tag(
                    if (isNew) localized(TextKey.CardEventNewProgress, "owned" to distinctOwned, "total" to totalCards)
                    else localized(TextKey.CardEventDuplicateTag, "count" to owned),
                    A1TagTone.RED, medium = true
                )
            }
            ArcadeActionButton(
                label = localized(TextKey.Continue),
                onClick = onDismiss,
                style = ArcadeActionStyle.GOLD,
                large = true,
                modifier = Modifier.widthIn(max = 300.dp).fillMaxWidth().testTag("card_reveal_continue")
            )
            Text(
                localized(TextKey.CardEventRevealHint),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * The card's 3D flip for a 0…1 [progress]: rise and grow (≤0.24), wobble ±4° (≤0.6), flip around Y with a
 * 1.12 pop (≤0.9) and settle. Faces swap at 90°.
 */
@Composable
private fun FlipCard(progress: Float, modifier: Modifier, face: @Composable (front: Boolean) -> Unit) {
    val enter = (progress / 0.24f).coerceIn(0f, 1f)
    val wobble = ((progress - 0.24f) / 0.36f).coerceIn(0f, 1f)
    val flip = ((progress - 0.6f) / 0.3f).coerceIn(0f, 1f)
    val settle = ((progress - 0.9f) / 0.1f).coerceIn(0f, 1f)
    val rotationY = 180f * flip
    val front = rotationY > 90f
    val wobbleAngle = when {
        wobble <= 0f || wobble >= 1f -> 0f
        wobble < 0.33f -> -4f * (wobble / 0.33f)
        wobble < 0.66f -> -4f + 8f * ((wobble - 0.33f) / 0.33f)
        else -> 4f * (1f - (wobble - 0.66f) / 0.34f)
    }
    val pop = if (flip < 1f) 1f + 0.12f * flip else 1.12f - 0.12f * settle
    Box(
        modifier
            .graphicsLayer {
                val scale = (0.6f + 0.4f * enter) * pop
                scaleX = scale; scaleY = scale
                alpha = enter
                translationY = (1f - enter) * 40.dp.toPx()
                rotationZ = wobbleAngle
                this.rotationY = if (front) rotationY - 180f else rotationY
                cameraDistance = 12f * density
            }
    ) {
        // The front decides the card height; the back fills the same box.
        Box(Modifier.graphicsLayer { alpha = if (front) 1f else 0f }) { face(true) }
        if (!front) Box(
            Modifier.matchParentSize().padding(bottom = 4.dp).drawBehind {
                drawRoundRect(A1Palette.Line, topLeft = Offset(0f, 4.dp.toPx()), size = size, cornerRadius = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx()))
            }
        ) { face(false) }
    }
}

@Composable
internal fun RarityTag(rarity: CardRarity, large: Boolean = false, rate: String? = null) {
    val tone = rarity.tagTone
    Row(
        Modifier
            .background(tone.background, RoundedCornerShape(11.dp))
            .border(2.dp, tone.border, RoundedCornerShape(11.dp))
            .padding(horizontal = 10.dp, vertical = if (large) 3.dp else 1.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        repeat(rarity.stars) { Icon(Icons.Rounded.Star, null, tint = tone.content, modifier = Modifier.size(if (large) 14.dp else 13.dp)) }
        Text(
            " " + rarity.label() + (rate?.let { " · $it" } ?: ""),
            style = MaterialTheme.typography.titleSmall.copy(fontSize = if (large) 14.sp else 12.sp, lineHeight = if (large) 18.sp else 16.sp),
            fontWeight = FontWeight.ExtraBold, color = tone.content, maxLines = 1
        )
    }
}

/** Reward chip (".rchip"): 28dp pill on the light alt surface; [special] is the gold frame/title chip. */
@Composable
internal fun RewardChip(text: String, modifier: Modifier = Modifier, special: Boolean = false, icon: @Composable () -> Unit) {
    val fill = if (special) Color(0xFFFFF3C4) else A1Palette.SurfaceAlt
    val edge = if (special) Color(0xFFE0A100) else A1Palette.SurfaceAlt2
    Row(
        modifier.heightIn(min = 28.dp).background(fill, RoundedCornerShape(14.dp)).border(2.dp, edge, RoundedCornerShape(14.dp)).padding(start = 5.dp, end = 9.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        icon()
        Text(text, style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp, lineHeight = 16.sp), fontWeight = FontWeight.ExtraBold,
            color = if (special) Color(0xFF7A4D00) else A1Palette.Ink, maxLines = 2)
    }
}
