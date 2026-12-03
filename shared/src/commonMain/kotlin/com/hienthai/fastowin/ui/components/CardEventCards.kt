package com.hienthai.fastowin.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.LocalLocalization
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.protocol.CardEventCard
import com.hienthai.fastowin.protocol.CardEventDefinition
import com.hienthai.fastowin.protocol.CardRarity
import com.hienthai.fastowin.ui.theme.A1Palette

/**
 * Card faces come from the server; screenshot tests and previews provide local art instead.
 * A null painter means "load [url] from the network".
 */
val LocalCardEventArt = staticCompositionLocalOf<(String) -> Painter?> { { null } }

/** The language-specific name of a card or event (Vietnamese for vi, English otherwise). */
internal fun AppLanguage.pick(vi: String, en: String): String = if (this == AppLanguage.VIETNAMESE) vi.ifBlank { en } else en.ifBlank { vi }

@Composable
internal fun CardEventCard.displayName(): String = LocalLocalization.current.language.pick(nameVi, nameEn)

/** Short theme word ("Noel"), or null when the event has none and generic wording is used. */
@Composable
internal fun CardEventDefinition.theme(): String? = LocalLocalization.current.language.pick(themeVi, themeEn).trim().ifBlank { null }

@Composable
internal fun CardEventDefinition.displayName(): String = LocalLocalization.current.language.pick(nameVi, nameEn)

@Composable
internal fun CardRarity.label(): String = localized(
    when (this) {
        CardRarity.COMMON -> TextKey.CardRarityCommon
        CardRarity.RARE -> TextKey.CardRarityRare
        CardRarity.LEGENDARY -> TextKey.CardRarityLegendary
    }
)

internal val CardRarity.stars: Int get() = ordinal + 1

/** Rarity tag tone: blue common, purple rare, gold legendary (".tag.b/.p/.y"). */
internal val CardRarity.tagTone: A1TagTone get() = when (this) {
    CardRarity.COMMON -> A1TagTone.BLUE
    CardRarity.RARE -> A1TagTone.PURPLE
    CardRarity.LEGENDARY -> A1TagTone.YELLOW
}

private class CardSkin(
    val edge: Color, val face: Brush, val artFill: Brush?, val artEdge: Color,
    val name: Color, val chipEdge: Color, val chipFill: Color, val star: Color
)

private val CardBlue = Color(0xFFB9D3F2)
private val MissingEdge = Color(0xFF8AA6C8)

private fun skin(rarity: CardRarity, owned: Boolean): CardSkin = when {
    !owned && rarity == CardRarity.LEGENDARY -> CardSkin(Color(0xFFE0A100), Brush.verticalGradient(listOf(Color(0xFFFFF8DC), Color(0xFFFFF8DC))),
        Brush.verticalGradient(listOf(Color(0xFFFBF1CF), Color(0xFFFBF1CF))), Color(0xFFEFD58A), A1Palette.Muted, Color(0xFF7A4D00), Color(0xFFFFF3C4), Color(0xFFE09A00))
    !owned && rarity == CardRarity.RARE -> CardSkin(Color(0xFFA98AF0), Brush.verticalGradient(listOf(Color(0xFFF1F6FC), Color(0xFFF1F6FC))),
        Brush.verticalGradient(listOf(Color(0xFFE3ECF7), Color(0xFFE3ECF7))), Color(0xFFC9D8EA), A1Palette.Muted, A1Palette.PurpleDeep, Color.White, A1Palette.Purple2)
    !owned -> CardSkin(MissingEdge, Brush.verticalGradient(listOf(Color(0xFFF1F6FC), Color(0xFFF1F6FC))),
        Brush.verticalGradient(listOf(Color(0xFFE3ECF7), Color(0xFFE3ECF7))), Color(0xFFC9D8EA), A1Palette.Muted, A1Palette.Line, Color.White, A1Palette.Blue2)
    rarity == CardRarity.LEGENDARY -> CardSkin(Color(0xFF7A4D00),
        Brush.linearGradient(0f to Color(0xFFFFF7C2), 0.45f to Color(0xFFFFD84A), 1f to Color(0xFFFFB300), start = Offset(0f, 0f), end = Offset(330f, 900f)),
        null, Color(0xFFC98700), Color(0xFF5A2B00), Color(0xFF7A4D00), Color(0xFFFFF3C4), Color(0xFFE09A00))
    rarity == CardRarity.RARE -> CardSkin(A1Palette.PurpleDeep, Brush.verticalGradient(0f to Color(0xFFEFE6FF), 0.46f to Color.White),
        Brush.radialGradient(0f to Color.White, 0.6f to Color(0xFFE7DCFF), 1f to Color(0xFFC5ABFF)), Color(0xFFA98AF0), A1Palette.Ink, A1Palette.PurpleDeep, Color.White, A1Palette.Purple2)
    else -> CardSkin(A1Palette.Line, Brush.verticalGradient(listOf(Color.White, Color.White)),
        Brush.radialGradient(0f to Color.White, 0.62f to Color(0xFFDCEFFF), 1f to CardBlue), CardBlue, A1Palette.Ink, A1Palette.Line, Color.White, A1Palette.Blue2)
}

/** How much of the card is drawn: the full collection tile, or a small art-only tile (result row, swap list). */
enum class EventCardSize { FULL, MINI, TINY }

/**
 * One collection card (".nc" of the design): rarity frame and stars, server art (silhouette + lock when
 * missing), name, and a copy count ("x2") or "NEW" badge. Missing cards keep their rarity frame.
 */
@Composable
fun EventCardTile(
    card: CardEventCard,
    owned: Int,
    imageUrl: String,
    modifier: Modifier = Modifier,
    size: EventCardSize = EventCardSize.FULL,
    isNew: Boolean = false,
    nameFontSize: Float = 13f,
    animate: Boolean = true
) {
    val has = owned > 0
    val s = skin(card.rarity, has)
    val name = card.displayName()
    val rarity = card.rarity.label()
    val description = if (has) localized(TextKey.CardEventCardOwnedA11y, "name" to name, "rarity" to rarity, "count" to owned)
    else localized(TextKey.CardEventCardMissingA11y, "name" to name, "rarity" to rarity)
    val radius = when (size) { EventCardSize.FULL -> 16.dp; EventCardSize.MINI -> 12.dp; EventCardSize.TINY -> 10.dp }
    val border = if (size == EventCardSize.FULL) 3.dp else 2.dp
    val depth = when (size) { EventCardSize.FULL -> 4.dp; EventCardSize.MINI -> 3.dp; EventCardSize.TINY -> 0.dp }
    val artInset = when (size) { EventCardSize.FULL -> 6.dp; EventCardSize.MINI -> 4.dp; EventCardSize.TINY -> 3.dp }
    val artRadius = when (size) { EventCardSize.FULL -> 11.dp; EventCardSize.MINI -> 8.dp; EventCardSize.TINY -> 7.dp }
    val legendaryGlow = has && card.rarity == CardRarity.LEGENDARY && size == EventCardSize.FULL
    Box(
        modifier
            .semantics(mergeDescendants = false) { contentDescription = description }
            .then(if (legendaryGlow) Modifier.drawBehind {
                drawRoundRect(Color(0x99FFC928), topLeft = Offset(-6.dp.toPx(), -6.dp.toPx()),
                    size = Size(this.size.width + 12.dp.toPx(), this.size.height + 12.dp.toPx()), cornerRadius = CornerRadius(radius.toPx() + 6.dp.toPx()))
            } else Modifier)
            .padding(bottom = depth)
            .drawBehind {
                if (depth > 0.dp) drawRoundRect(s.edge, topLeft = Offset(0f, depth.toPx()), size = this.size, cornerRadius = CornerRadius(radius.toPx()))
            }
            .clip(RoundedCornerShape(radius))
            .background(s.face)
            .border(border, s.edge, RoundedCornerShape(radius))
    ) {
        Column(Modifier.fillMaxWidth()) {
            Box(
                Modifier
                    .padding(start = artInset, end = artInset, top = artInset, bottom = if (size == EventCardSize.TINY) artInset else 0.dp)
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(artRadius))
                    .then(if (s.artFill != null) Modifier.background(s.artFill) else Modifier.drawBehind { drawLegendaryRays() })
                    .border(2.dp, s.artEdge, RoundedCornerShape(artRadius)),
                contentAlignment = Alignment.Center
            ) {
                CardArt(card.code, imageUrl, silhouette = !has, modifier = Modifier.fillMaxSize().padding(if (size == EventCardSize.FULL) 7.dp else 3.dp))
                if (legendaryGlow && animate) LegendaryShine()
                if (!has) {
                    Box(
                        Modifier.size(if (size == EventCardSize.FULL) 34.dp else 24.dp).background(Color.White, CircleShape).border(2.dp, MissingEdge, CircleShape),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.Lock, null, tint = Color(0xFF5B7AA3), modifier = Modifier.size(if (size == EventCardSize.FULL) 20.dp else 14.dp)) }
                }
            }
            if (size == EventCardSize.FULL) {
                val nameStyle = MaterialTheme.typography.titleSmall.copy(fontSize = nameFontSize.sp, lineHeight = (nameFontSize * 1.15f).sp)
                Box(Modifier.fillMaxWidth().padding(start = 5.dp, end = 5.dp, top = 5.dp, bottom = 7.dp), contentAlignment = Alignment.Center) {
                    // Invisible two-line placeholder: every tile reserves two name lines at any font scale, so a
                    // one-line name ("Kẹo gậy sọc") is as tall as a two-line one and sits centred.
                    Text(" ", style = nameStyle, fontWeight = FontWeight.ExtraBold, minLines = 2, maxLines = 2,
                        modifier = Modifier.graphicsLayer { alpha = 0f }.clearAndSetSemantics { })
                    Text(
                        name,
                        style = nameStyle,
                        fontWeight = FontWeight.ExtraBold,
                        color = s.name,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        modifier = Modifier.clearAndSetSemantics { }
                    )
                }
            }
        }
        if (size == EventCardSize.FULL) {
            RarityStars(card.rarity, s, Modifier.align(Alignment.TopStart).offset(10.dp, 10.dp).graphicsLayer { alpha = if (has) 1f else 0.85f })
            when {
                isNew -> CornerBadge(localized(TextKey.CardEventNewTag), Color(0xFFFF3B5C), A1Palette.RedDeep, 22.dp, 12.sp, Modifier.align(Alignment.TopEnd).offset((-8).dp, 8.dp))
                owned > 1 -> CornerBadge("x$owned", A1Palette.Blue2, A1Palette.BlueDeep, 24.dp, 13.sp, Modifier.align(Alignment.TopEnd).offset((-8).dp, 8.dp), minWidth = 30.dp)
            }
            if (legendaryGlow && animate) Twinkles()
        }
    }
}

@Composable
private fun RarityStars(rarity: CardRarity, s: CardSkin, modifier: Modifier) {
    Row(
        modifier.height(20.dp).background(s.chipFill, RoundedCornerShape(10.dp)).border(2.dp, s.chipEdge, RoundedCornerShape(10.dp)).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(rarity.stars) { Icon(Icons.Rounded.Star, null, tint = s.star, modifier = Modifier.size(13.dp)) }
    }
}

@Composable
private fun CornerBadge(text: String, fill: Color, ring: Color, height: Dp, fontSize: androidx.compose.ui.unit.TextUnit, modifier: Modifier, minWidth: Dp = 0.dp) {
    Box(
        modifier
            .clearAndSetSemantics { }
            // White 2dp edge plus a 2dp outer ring (".cnt" box-shadow 0 0 0 2px).
            .border(2.dp, ring, RoundedCornerShape(height / 2 + 2.dp))
            .padding(2.dp)
            .height(height)
            .widthIn(min = minWidth)
            .background(fill, RoundedCornerShape(height / 2))
            .border(2.dp, Color.White, RoundedCornerShape(height / 2))
            .padding(horizontal = if (minWidth > 0.dp) 6.dp else 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MaterialTheme.typography.titleSmall.copy(fontSize = fontSize, lineHeight = fontSize), fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1)
    }
}

/** Server art (or local art in previews); missing cards show a faint black silhouette. */
@Composable
internal fun CardArt(code: String, url: String, silhouette: Boolean, modifier: Modifier = Modifier) {
    val local = LocalCardEventArt.current(code)
    val silhouetteModifier = if (silhouette) Modifier
        .graphicsLayer { alpha = 0.16f; compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent { drawContent(); drawRect(Color.Black, blendMode = BlendMode.SrcIn) } else Modifier
    if (local != null) {
        Image(local, contentDescription = null, contentScale = ContentScale.Fit, modifier = modifier.then(silhouetteModifier))
    } else if (url.isNotEmpty()) {
        NetworkImage(url, modifier = modifier.then(silhouetteModifier), contentScale = ContentScale.Fit)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLegendaryRays() {
    drawRect(Color(0xFFFFF6C2))
    val c = Offset(size.width / 2f, size.height * 0.45f)
    val r = size.maxDimension
    for (i in 0 until 30 step 2) {
        val start = i * 12f
        drawArc(Color(0xFFFFE48A), startAngle = start - 90f, sweepAngle = 12f, useCenter = true,
            topLeft = Offset(c.x - r, c.y - r), size = Size(r * 2, r * 2))
    }
}

/** Light sweep across legendary art (".r-ultra .art::after", 3 s loop). */
@Composable
private fun LegendaryShine() {
    val t = rememberInfiniteTransition(label = "legendShine")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(3_000, easing = LinearEasing)), label = "p")
    Canvas(Modifier.fillMaxSize()) {
        val x = -size.width * 0.7f + p * size.width * 2.4f
        val band = size.width * 0.45f
        val skew = size.height * 0.36f
        val path = Path().apply {
            moveTo(x + skew, 0f); lineTo(x + skew + band, 0f); lineTo(x + band, size.height); lineTo(x, size.height); close()
        }
        drawPath(path, Brush.horizontalGradient(listOf(Color.Transparent, Color(0xB0FFFFFF), Color.Transparent), startX = x, endX = x + skew + band))
    }
}

@Composable
private fun Twinkles() {
    val t = rememberInfiniteTransition(label = "twinkle")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1_800, easing = LinearEasing), RepeatMode.Restart), label = "p")
    Canvas(Modifier.fillMaxSize()) {
        listOf(Triple(0.18f, 0.22f, 0f), Triple(0.84f, 0.42f, 0.33f), Triple(0.24f, 0.62f, 0.66f)).forEach { (fx, fy, phase) ->
            val q = ((p + phase) % 1f)
            val k = if (q < 0.5f) q * 2f else (1f - q) * 2f
            val r = 7.dp.toPx() * (0.6f + 0.5f * k)
            drawSparkle(Offset(size.width * fx, size.height * fy), r, Color.White.copy(alpha = 0.2f + 0.8f * k))
        }
    }
}

internal fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSparkle(c: Offset, r: Float, color: Color) {
    val p = Path().apply {
        moveTo(c.x, c.y - r); quadraticTo(c.x + r * 0.12f, c.y - r * 0.12f, c.x + r, c.y)
        quadraticTo(c.x + r * 0.12f, c.y + r * 0.12f, c.x, c.y + r)
        quadraticTo(c.x - r * 0.12f, c.y + r * 0.12f, c.x - r, c.y)
        quadraticTo(c.x - r * 0.12f, c.y - r * 0.12f, c.x, c.y - r); close()
    }
    drawPath(p, color)
}

/**
 * Shared card back (vector, no upload): red card with diagonal stripes, dashed white inset and the
 * lightning badge. [accent] follows the event colour.
 */
@Composable
fun EventCardBack(modifier: Modifier = Modifier, accent: Color = A1Palette.Red2, radius: Dp = 16.dp, borderWidth: Dp = 3.dp, showBadge: Boolean = true) {
    Canvas(modifier.clip(RoundedCornerShape(radius)).clearAndSetSemantics { }) {
        drawRect(accent)
        val stripe = 14.dp.toPx()
        rotate(-35f) {
            var x = -size.maxDimension
            while (x < size.maxDimension * 2) {
                drawRect(Color.White.copy(alpha = 0.12f), topLeft = Offset(x, -size.maxDimension), size = Size(stripe / 2, size.maxDimension * 3))
                x += stripe
            }
        }
        val inset = size.minDimension * 0.1f
        drawRoundRect(Color.White, topLeft = Offset(inset, inset), size = Size(size.width - inset * 2, size.height - inset * 2),
            cornerRadius = CornerRadius(radius.toPx() * 0.5f),
            style = Stroke(width = size.minDimension * 0.035f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(size.minDimension * 0.09f, size.minDimension * 0.06f))))
        if (showBadge) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension * 0.27f
            drawCircle(Color.White, r, c)
            drawCircle(A1Palette.Line, r, c, style = Stroke(size.minDimension * 0.035f))
            val bolt = Path().apply {
                val u = r / 22f
                moveTo(c.x + 3 * u, c.y - 16 * u); lineTo(c.x - 9 * u, c.y + 2 * u); lineTo(c.x - 1 * u, c.y + 2 * u)
                lineTo(c.x - 4 * u, c.y + 16 * u); lineTo(c.x + 9 * u, c.y - 3 * u); lineTo(c.x + 1 * u, c.y - 3 * u); close()
            }
            drawPath(bolt, Color(0xFFFFE066))
            drawPath(bolt, A1Palette.Line, style = Stroke(size.minDimension * 0.025f, join = StrokeJoin.Round))
        }
        drawRoundRect(A1Palette.Line, cornerRadius = CornerRadius(radius.toPx()), style = Stroke(borderWidth.toPx() * 2))
    }
}

/** Small card back (".cback-mini", 34×46) used in the check-in row and the swap summary. */
@Composable
fun EventCardBackMini(modifier: Modifier = Modifier, accent: Color = A1Palette.Red2) {
    Box(modifier.size(34.dp, 48.dp).padding(bottom = 2.dp).drawBehind {
        drawRoundRect(A1Palette.Line, topLeft = Offset(0f, 2.dp.toPx()), size = size, cornerRadius = CornerRadius(8.dp.toPx()))
    }) {
        EventCardBack(Modifier.fillMaxSize(), accent = accent, radius = 8.dp, borderWidth = 2.dp)
    }
}

/** Parses "#RRGGBB" event accents; invalid values keep the Noel red. */
internal fun parseAccent(hex: String): Color {
    val value = hex.removePrefix("#").takeIf { it.length == 6 }?.toLongOrNull(16) ?: return A1Palette.Red2
    return Color(0xFF000000 or value)
}

/** Renders a `**bold**` rule line from the localization catalog as an annotated string. */
internal fun boldMarked(text: String): androidx.compose.ui.text.AnnotatedString = androidx.compose.ui.text.buildAnnotatedString {
    text.split("**").forEachIndexed { index, part ->
        if (index % 2 == 1) pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.ExtraBold))
        append(part)
        if (index % 2 == 1) pop()
    }
}

@Composable
internal fun ProvideCardEventArt(art: (String) -> Painter?, content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalCardEventArt provides art, content = content)
