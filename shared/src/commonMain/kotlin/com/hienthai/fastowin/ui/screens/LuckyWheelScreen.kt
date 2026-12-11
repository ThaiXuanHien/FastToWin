package com.hienthai.fastowin.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.hienthai.fastowin.resources.Res
import com.hienthai.fastowin.resources.lucky_wheel_frame
import com.hienthai.fastowin.ui.components.ArcadeHeaderIconButton
import org.jetbrains.compose.resources.imageResource
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.material.icons.rounded.WatchLater
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.platform.WheelSound
import com.hienthai.fastowin.platform.WheelSoundPlayer
import com.hienthai.fastowin.platform.epochMillis
import com.hienthai.fastowin.protocol.LuckyWheelGrant
import com.hienthai.fastowin.protocol.LuckyWheelRewardKind
import com.hienthai.fastowin.protocol.LuckyWheelSlot
import com.hienthai.fastowin.protocol.LuckyWheelSpinSource
import com.hienthai.fastowin.protocol.LuckyWheelSpinView
import com.hienthai.fastowin.state.LuckyWheelUiState
import com.hienthai.fastowin.ui.components.A1BottomSheet
import com.hienthai.fastowin.ui.components.A1ToastHost
import com.hienthai.fastowin.ui.components.ArcadeActionButton
import com.hienthai.fastowin.ui.components.ArcadeActionStyle
import com.hienthai.fastowin.ui.components.AvatarFrameOnly
import com.hienthai.fastowin.ui.components.FastToWinHeader
import com.hienthai.fastowin.ui.components.PlayerAvatar
import com.hienthai.fastowin.ui.components.RewardReceiptAmounts
import com.hienthai.fastowin.ui.components.RewardReceiptDialog
import com.hienthai.fastowin.ui.components.SystemBackHandler
import com.hienthai.fastowin.ui.components.a1Card
import com.hienthai.fastowin.ui.components.arcadeDialogProperties
import com.hienthai.fastowin.ui.theme.A1Palette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.material.icons.rounded.ShoppingBag
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

private val Navy = A1Palette.Line
private const val SEGMENT = 45f
/** Slot colours of the approved design, clockwise from the top; cosmetic slots are always purple. */
private val SlotFills = listOf(0xFFFFD84A, 0xFF8CCAFF, 0xFF9CF07A, 0xFFFFB3CF, 0xFFFFFFFF, 0xFFFFB057, 0xFF6FE3C8, 0xFFFFD84A).map(::Color)
private val CosmeticFill = Color(0xFF7A4DFF)

/** Player details for the "May Mắn" frame preview in the jackpot dialog. */
data class LuckyWheelPlayer(val displayName: String, val avatarId: String?, val avatarImageUrl: String)

/** What the rewarded-ad button may do on this platform right now. */
data class LuckyWheelAdUi(
    val supported: Boolean,
    val busy: Boolean = false,
    /** Ad loading / verification feedback, already localized. */
    val feedback: List<String> = emptyList()
)

/**
 * Lucky wheel (issue #189, design docs/design/lucky-wheel): the wheel animates onto the result the
 * server already decided, ticks on every slot boundary, then shows the reward dialog.
 */
@Composable
fun LuckyWheelScreen(
    state: LuckyWheelUiState,
    ad: LuckyWheelAdUi,
    player: LuckyWheelPlayer,
    sounds: WheelSoundPlayer,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSpin: () -> Unit,
    onWatchAd: () -> Unit,
    onLanded: () -> Unit,
    onDismissResult: () -> Unit,
    onEquipFrame: (String) -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    frozenNow: Long? = null,
    /** "odds" or "history" opens that sheet (previews and screenshot tests). */
    initialSheet: String? = null,
    /** Gem balance for the buy-a-spin dialog. */
    gems: Int = 0,
    /** Buys spins with Gems; null hides buying (guests, checkout paused). */
    onBuySpins: (suspend (Int) -> Boolean)? = null,
    /** Opens the Shop on a tab (more spins, or Gems when the balance is short). */
    onOpenShop: (ShopTab) -> Unit = {},
    /** Opens the buy dialog straight away (screenshot tests). */
    initialBuySpins: Int? = null
) {
    SystemBackHandler(onBack = onBack)
    var sheet by remember { mutableStateOf(initialSheet) }
    var buying by remember { mutableStateOf(initialBuySpins) }
    val buyScope = androidx.compose.runtime.rememberCoroutineScope()
    val rotation = remember { Animatable(0f) }
    val haptics = LocalHapticFeedback.current
    val currentLanded by rememberUpdatedState(onLanded)
    // Animate onto the server's slot: five turns plus the rest, slowing down, a tick per boundary.
    LaunchedEffect(state.landing?.id) {
        val landing = state.landing ?: return@LaunchedEffect
        val start = rotation.value
        val base = ((start % 360f) + 360f) % 360f
        val target = ((-landing.slotIndex * SEGMENT % 360f) + 360f) % 360f
        val end = start + 5 * 360f + ((target - base + 360f) % 360f)
        if (animate) {
            var lastSlot = floor((start + SEGMENT / 2) / SEGMENT)
            var lastTick = 0L
            rotation.animateTo(end, tween(3000, easing = CubicBezierEasing(0.15f, 0.75f, 0.25f, 1f))) {
                val slot = floor((value + SEGMENT / 2) / SEGMENT)
                if (slot != lastSlot) {
                    lastSlot = slot
                    val now = epochMillis()
                    if (now - lastTick >= 35) {
                        lastTick = now
                        sounds.play(WheelSound.TICK)
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
            }
        } else rotation.snapTo(end)
        val jackpot = landing.grant.frameId != null || landing.grant.titleId != null
        sounds.play(if (jackpot) WheelSound.JACKPOT else WheelSound.WIN)
        if (jackpot) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        currentLanded()
    }
    val now by produceState(frozenNow ?: epochMillis(), frozenNow) {
        if (frozenNow != null) return@produceState
        while (true) { value = epochMillis(); delay(1_000) }
    }
    Box(modifier.fillMaxSize().testTag("lucky_wheel_screen")) {
        Column(Modifier.fillMaxSize()) {
            // Wide screens: the header lines up with the 720dp column like the design (".hdr" max-width 720).
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                FastToWinHeader(
                    title = localized(TextKey.LuckyWheelTitle), gold = 0, gems = 0, unreadNotifications = 0, onNotifications = {},
                    onBack = onBack, showNotifications = false, showBalances = false, modifier = Modifier.widthIn(max = 760.dp)
                )
            }
            val view = state.view
            when {
                view == null && (state.isLoading || !state.loaded) -> WheelNote(localized(TextKey.LuckyWheelLoading), loading = true)
                view == null && state.loadError != null -> WheelNote(localized(TextKey.LuckyWheelErrorGeneric), onRetry = onRefresh)
                view == null || !view.available -> WheelNote(localized(TextKey.LuckyWheelUnavailable))
                else -> BoxWithConstraints(Modifier.fillMaxSize()) {
                    val wheelWidth = when {
                        maxWidth >= 900.dp -> 400.dp
                        maxWidth >= 600.dp -> 380.dp
                        maxWidth < 380.dp -> 292.dp
                        else -> 316.dp
                    }
                    val narrow = maxWidth < 380.dp
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                            .padding(horizontal = 20.dp).padding(top = 13.dp, bottom = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (maxWidth < 380.dp) 12.dp else 16.dp)
                    ) {
                        val highlight = state.result?.slotIndex
                        LuckyWheel(view.slots, rotation.value, highlight, state.isSpinning, animate, Modifier.width(wheelWidth))
                        SpinCard(state, ad, now + state.clockOffsetMillis, narrow, onSpin, onWatchAd,
                            onOdds = { sheet = "odds" }, onHistory = { sheet = "history" },
                            onBuy = onBuySpins?.let { { buying = 1 } },
                            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth())
                    }
                }
            }
        }
        when (sheet) {
            "odds" -> state.view?.let { OddsSheet(it.slots, it.adSpinsPerDay) { sheet = null } }
            "history" -> state.view?.let { HistorySheet(it.slots, it.recentSpins, now + state.clockOffsetMillis) { sheet = null } }
        }
        state.result?.let { result ->
            ResultDialog(result, state.view?.slots.orEmpty(), player, onEquipFrame, onDismissResult)
        }
        buying?.takeIf { state.spinPriceGems > 0 }?.let { spins ->
            BuySpinsDialog(
                spins = spins, priceGems = state.spinPriceGems, gems = gems, pending = state.isPurchasing,
                onConfirm = { buyScope.launch { onBuySpins?.invoke(spins); buying = null } },
                onTopUp = { buying = null; onOpenShop(ShopTab.GEMS) },
                onOdds = { sheet = "odds" },
                onDismiss = { buying = null },
                onMoreInShop = { buying = null; onOpenShop(ShopTab.WHEEL) }
            )
        }
        state.actionError?.let { code -> A1ToastHost(wheelErrorText(code), onShown = { onDismissError() }, isError = true) }
    }
}

// ---------------------------------------------------------------- wheel

/** Units the pointer rises above the wheel's 440×470 box ("overflow:visible" in the design). */
private const val WHEEL_TOP = 12f
private val WheelInk = Color(0xFF173B66)

/**
 * The wheel of the design ("wheel-art.mjs"), 440×470 units: red rim with 16 bulbs, eight slots,
 * gold hub, red pointer at the top and a purple stand. [rotation] turns only the slots.
 * The soft gold glow and the slow sun rays behind it are ".wheelstage::before" and ".burst".
 */
@Composable
internal fun LuckyWheel(
    slots: List<LuckyWheelSlot>,
    rotation: Float,
    highlight: Int?,
    spinning: Boolean,
    animate: Boolean,
    modifier: Modifier = Modifier
) {
    val measurer = rememberTextMeasurer()
    val transition = if (animate) rememberInfiniteTransition(label = "wheel") else null
    val blink = transition?.animateFloat(0f, 1f, infiniteRepeatable(tween(if (spinning) 300 else 1100, easing = LinearEasing), RepeatMode.Restart), label = "b")?.value ?: 0f
    val rays = transition?.animateFloat(0f, 360f, infiniteRepeatable(tween(30_000, easing = LinearEasing), RepeatMode.Restart), label = "rays")?.value ?: 0f
    val pulse = transition?.animateFloat(1f, 0.35f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "win")?.value ?: 1f
    val labels = slots.map { slotWheelLabel(it) }
    val display = MaterialTheme.typography.titleLarge.fontFamily
    val frameArt = imageResource(Res.drawable.lucky_wheel_frame)
    val a11y = localized(TextKey.LuckyWheelA11y)
    Canvas(modifier.aspectRatio(440f / (470f + WHEEL_TOP)).semantics { contentDescription = a11y }.testTag("lucky_wheel")) {
        val s = size.width / 440f
        fun u(v: Float) = v * s
        translate(0f, u(WHEEL_TOP)) {
            val c = Offset(u(220f), u(220f))
            // Sun rays (".burst": white 25%, 10° on / 10° off, fading out) and the gold glow behind the wheel.
            rotate(rays, Offset(c.x, u(300f))) {
                val center = Offset(c.x, u(300f))
                val radius = u(480f)
                val brush = Brush.radialGradient(0f to Color(0x40FFFFFF), 0.1f to Color(0x40FFFFFF), 0.55f to Color.Transparent,
                    center = center, radius = radius)
                for (i in 0 until 36 step 2) {
                    val a0 = (i * 10.0 * PI / 180).toFloat(); val a1 = ((i + 1) * 10.0 * PI / 180).toFloat()
                    val ray = Path().apply {
                        moveTo(center.x, center.y)
                        lineTo(center.x + cos(a0) * radius, center.y + sin(a0) * radius)
                        lineTo(center.x + cos(a1) * radius, center.y + sin(a1) * radius); close()
                    }
                    drawPath(ray, brush)
                }
            }
            drawCircle(Brush.radialGradient(0f to Color(0xFFFFF8C8), 0.62f to Color(0x00FFF8C8), center = Offset(c.x, u(216f)), radius = u(286f)),
                u(286f), Offset(c.x, u(216f)))
            // Stand.
            val stand = Path().apply { moveTo(u(150f), u(440f)); lineTo(u(180f), u(360f)); lineTo(u(260f), u(360f)); lineTo(u(290f), u(440f)); close() }
            drawPath(stand, Color(0xFF7A4DFF)); drawPath(stand, Navy, style = Stroke(u(6f), join = StrokeJoin.Round))
            drawRoundRect(Color(0xFFB48CFF), Offset(u(118f), u(432f)), Size(u(204f), u(30f)), CornerRadius(u(15f)))
            drawRoundRect(Navy, Offset(u(118f), u(432f)), Size(u(204f), u(30f)), CornerRadius(u(15f)), style = Stroke(u(6f)))
            // Rim.
            drawCircle(Navy, u(204f), c + Offset(0f, u(8f)))
            drawCircle(Color(0xFFFF4F5A), u(200f), c)
            drawCircle(Navy, u(200f), c, style = Stroke(u(6f)))
            drawCircle(Color(0xCCFF8A7A), u(190f), c, style = Stroke(u(4f)))
            for (i in 0 until 16) {
                val a = ((i * 22.5f - 90f) * PI / 180f).toFloat()
                val p = c + Offset(cos(a) * u(184f), sin(a) * u(184f))
                val on = (i % 2 == 0) == (blink < 0.5f)
                drawCircle(if (on) Color(0xFFFFE066) else Color.White, u(7f), p)
                drawCircle(Color(0xFF7A3D00), u(7f), p, style = Stroke(u(2.5f)))
            }
            // Slots.
            rotate(rotation, c) {
                drawCircle(Navy, u(170f), c)
                val wedge = Size(u(336f), u(336f))
                val wedgeAt = c - Offset(u(168f), u(168f))
                slots.forEachIndexed { i, slot ->
                    val cosmetic = slot.kind == LuckyWheelRewardKind.COSMETIC
                    val startAngle = i * SEGMENT - SEGMENT / 2 - 90f
                    if (cosmetic) drawArc(cosmeticBrush(i, c, s), startAngle, SEGMENT, true, wedgeAt, wedge)
                    else drawArc(slotFill(slot, i), startAngle, SEGMENT, true, wedgeAt, wedge)
                    if (i == highlight) drawArc(Color(0x8CFFF6B0), startAngle, SEGMENT, true, wedgeAt, wedge)
                    drawArc(Navy, startAngle, SEGMENT, true, wedgeAt, wedge, style = Stroke(u(4f), join = StrokeJoin.Round))
                    rotate(i * SEGMENT, c) {
                        translate(c.x, c.y - u(86f)) { drawSlotIcon(slot, s, if (cosmetic) 1.25f else 1.15f, frameArt) }
                        val text = labels[i]
                        val style = TextStyle(
                            fontFamily = display, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.sp,
                            fontSize = (if (cosmetic) 17f else if (text.length > 4) 22f else 26f).let { (it * s / (density * fontScale)).sp }
                        )
                        val layout = measurer.measure(text, style)
                        // SVG text: baseline 130 units above the centre, white (or deep purple) outline under the fill.
                        val origin = Offset(c.x - layout.size.width / 2f, c.y - u(130f) - layout.firstBaseline)
                        rotate(if (i in 3..5) 180f else 0f, Offset(c.x, c.y - u(139f))) {
                            drawText(layout, color = if (cosmetic) Color(0xFF3A1A8A) else Color.White, topLeft = origin,
                                drawStyle = Stroke(u(5f), join = StrokeJoin.Round))
                            drawText(layout, color = if (cosmetic) Color.White else WheelInk, topLeft = origin, drawStyle = androidx.compose.ui.graphics.drawscope.Fill)
                        }
                    }
                }
            }
            // The winning slot under the pointer glows.
            if (highlight != null) {
                drawArc(Color(0xFFFFF6B0).copy(alpha = 0.45f * pulse), -90f - SEGMENT / 2, SEGMENT, true, c - Offset(u(170f), u(170f)), Size(u(340f), u(340f)),
                    style = Stroke(u(14f), join = StrokeJoin.Round))
                drawArc(Color(0xFFFFF6B0).copy(alpha = pulse), -90f - SEGMENT / 2, SEGMENT, true, c - Offset(u(170f), u(170f)), Size(u(340f), u(340f)),
                    style = Stroke(u(8f), join = StrokeJoin.Round))
            }
            // Hub and pointer stay still.
            drawCircle(Navy, u(40f), c)
            drawCircle(Brush.radialGradient(0f to Color(0xFFFFF6B0), 0.5f to Color(0xFFFFC928), 1f to Color(0xFFE68A00),
                center = c + Offset(u(-8.6f), u(-16f)), radius = u(57.6f)), u(36f), c - Offset(0f, u(3f)))
            drawCircle(Navy, u(36f), c - Offset(0f, u(3f)), style = Stroke(u(5f)))
            drawStar(c - Offset(0f, u(4f)), u(17f), u(7.5f), Color.White, Color(0xFFA35200), u(3f))
            val pointer = Path().apply {
                moveTo(c.x - u(24f), u(8f)); quadraticTo(c.x - u(24f), u(-8f), c.x, u(-8f)); quadraticTo(c.x + u(24f), u(-8f), c.x + u(24f), u(8f))
                lineTo(c.x, u(56f)); close()
            }
            drawPath(pointer, Color(0xFFFF4F5A)); drawPath(pointer, Navy, style = Stroke(u(6f), join = StrokeJoin.Round))
            drawCircle(Color.White, u(8f), Offset(c.x, u(10f))); drawCircle(Navy, u(8f), Offset(c.x, u(10f)), style = Stroke(u(4f)))
        }
    }
}

/** Slot colour of the design by reward, so an admin reorder keeps each reward's colour. */
private fun slotFill(slot: LuckyWheelSlot, index: Int): Color = when (slot.kind) {
    LuckyWheelRewardKind.GOLD -> if (slot.amount >= 300) Color(0xFFFFB057) else Color(0xFFFFD84A)
    LuckyWheelRewardKind.XP -> if (slot.amount >= 40) Color.White else Color(0xFF8CCAFF)
    LuckyWheelRewardKind.GEMS -> if (slot.amount >= 3) Color(0xFF6FE3C8) else Color(0xFF9CF07A)
    LuckyWheelRewardKind.PLAYS -> Color(0xFFFFB3CF)
    LuckyWheelRewardKind.COSMETIC -> SlotFills[index % SlotFills.size]
}

/**
 * The jackpot slot's radial gradient (cx .5, cy .85, r .9 of the wedge's bounding box: gold low in the
 * wedge, purple at the rim), in the same wheel units as the wedge at [index].
 */
private fun cosmeticBrush(index: Int, c: Offset, s: Float): Brush {
    val a0 = index * SEGMENT - SEGMENT / 2 - 90f
    val angles = buildList {
        add(a0); add(a0 + SEGMENT)
        var k = kotlin.math.ceil(a0 / 90f) * 90f
        while (k < a0 + SEGMENT) { add(k); k += 90f }
    }
    val xs = mutableListOf(0f); val ys = mutableListOf(0f)
    angles.forEach { a -> val r = (a * PI / 180).toFloat(); xs += cos(r) * 168f; ys += sin(r) * 168f }
    val minX = xs.min(); val minY = ys.min(); val w = xs.max() - minX; val h = ys.max() - minY
    val center = c + Offset((minX + 0.5f * w) * s, (minY + 0.85f * h) * s)
    return Brush.radialGradient(0f to Color(0xFFFFE066), 0.35f to Color(0xFFB48CFF), 1f to Color(0xFF5A2ED0),
        center = center, radius = 0.9f * maxOf(w, h) * s)
}

private fun DrawScope.drawStar(center: Offset, outer: Float, inner: Float, fill: Color, stroke: Color?, width: Float) {
    val path = Path()
    for (i in 0 until 10) {
        val a = (-PI / 2 + i * PI / 5).toFloat()
        val r = if (i % 2 == 0) outer else inner
        val p = center + Offset(cos(a) * r, sin(a) * r)
        if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
    }
    path.close()
    drawPath(path, fill)
    if (stroke != null) drawPath(path, stroke, style = Stroke(width, join = StrokeJoin.Round))
}

/** coinG(r) of the design. */
private fun DrawScope.drawCoin(center: Offset, r: Float) {
    drawCircle(Color(0xFFFFD23F), r, center)
    drawCircle(Color(0xFF7A4D00), r, center, style = Stroke(r * 0.16f))
    drawCircle(Color(0xFFC98700), r * 0.72f, center, style = Stroke(r * 0.1f))
    drawStar(center, r * 0.42f, r * 0.42f * 0.45f, Color(0xFFFFF7CC), null, 0f)
}

/** gemG(s) of the design: a cut gem with a pale top facet. */
private fun DrawScope.drawGem(center: Offset, gemSize: Float) {
    val ox = center.x - gemSize / 2; val oy = center.y - gemSize * 0.45f
    fun p(x: Float, y: Float) = Offset(ox + x * gemSize, oy + y * gemSize)
    val body = Path().apply {
        p(0.22f, 0f).let { moveTo(it.x, it.y) }; p(0.78f, 0f).let { lineTo(it.x, it.y) }; p(1f, 0.3f).let { lineTo(it.x, it.y) }
        p(0.5f, 0.9f).let { lineTo(it.x, it.y) }; p(0f, 0.3f).let { lineTo(it.x, it.y) }; close()
    }
    drawPath(body, Color(0xFF2FCF6A)); drawPath(body, Color(0xFF0B4D24), style = Stroke(gemSize * 0.08f, join = StrokeJoin.Round))
    val facet = Path().apply {
        p(0.22f, 0f).let { moveTo(it.x, it.y) }; p(0.78f, 0f).let { lineTo(it.x, it.y) }; p(1f, 0.3f).let { lineTo(it.x, it.y) }
        p(0f, 0.3f).let { lineTo(it.x, it.y) }; close()
    }
    drawPath(facet, Color(0xBFC9FFD9))
}

/** ticketG(w) of the design: a pink ticket with a notch on each side and a dashed tear line. */
private fun DrawScope.drawTicket(w: Float, unit: Float) {
    val h = w * 0.66f; val n = h * 0.22f; val r = 3f * unit
    val ox = -w / 2; val oy = -h / 2
    val path = Path().apply {
        moveTo(ox + r, oy); lineTo(ox + w - r, oy); quadraticTo(ox + w, oy, ox + w, oy + r)
        lineTo(ox + w, oy + h / 2 - n)
        arcTo(androidx.compose.ui.geometry.Rect(Offset(ox + w, oy + h / 2), n), -90f, -180f, false)
        lineTo(ox + w, oy + h - r); quadraticTo(ox + w, oy + h, ox + w - r, oy + h)
        lineTo(ox + r, oy + h); quadraticTo(ox, oy + h, ox, oy + h - r)
        lineTo(ox, oy + h / 2 + n)
        arcTo(androidx.compose.ui.geometry.Rect(Offset(ox, oy + h / 2), n), 90f, -180f, false)
        lineTo(ox, oy + r); quadraticTo(ox, oy, ox + r, oy); close()
    }
    drawPath(path, Color(0xFFFF5F96)); drawPath(path, Color(0xFF8A1F55), style = Stroke(2.4f * unit))
    drawLine(Color.White, Offset(ox + w * 0.64f, oy + 4f * unit), Offset(ox + w * 0.64f, oy + h - 4f * unit), 2f * unit,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f * unit, 3f * unit)))
}

/** iconFor(slot, k) of the design, centred on the origin; one design unit is [unit] px. */
private fun DrawScope.drawSlotIcon(slot: LuckyWheelSlot, unit: Float, scale: Float, frameArt: ImageBitmap) {
    val k = unit * scale
    when (slot.kind) {
        LuckyWheelRewardKind.GOLD -> if (slot.amount >= 300) {
            drawCoin(Offset(-9f * k, 5f * k), 12f * k); drawCoin(Offset(9f * k, 5f * k), 12f * k); drawCoin(Offset(0f, -8f * k), 12f * k)
        } else drawCoin(Offset.Zero, 15f * k)
        LuckyWheelRewardKind.XP -> drawStar(Offset.Zero, 17f * k, 17f * k * 0.45f, Color(0xFF2A7DE0), Navy, 17f * k * 0.18f)
        LuckyWheelRewardKind.GEMS -> if (slot.amount >= 3) {
            drawGem(Offset(-10f * k, 4f * k), 22f * k); drawGem(Offset(10f * k, 4f * k), 22f * k); drawGem(Offset(0f, -10f * k), 22f * k)
        } else drawGem(Offset.Zero, 30f * k)
        LuckyWheelRewardKind.PLAYS -> drawTicket(36f * k, unit)
        LuckyWheelRewardKind.COSMETIC -> {
            val side = (42f * k).toInt()
            drawImage(frameArt, dstOffset = IntOffset(-side / 2, -side / 2), dstSize = IntSize(side, side), filterQuality = FilterQuality.High)
        }
    }
}

// ---------------------------------------------------------------- spin card

@Composable
private fun SpinCard(
    state: LuckyWheelUiState,
    ad: LuckyWheelAdUi,
    serverNow: Long,
    narrow: Boolean,
    onSpin: () -> Unit,
    onWatchAd: () -> Unit,
    onOdds: () -> Unit,
    onHistory: () -> Unit,
    /** Opens the buy-a-spin dialog; null when spins cannot be bought here. */
    onBuy: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val view = state.view ?: return
    val free = state.freeSpinsLeft
    // ADR 0004: 1 free spin a day, more from the clan level (the server counts it when spinning).
    val freePerDay = view.freeSpinsPerDay.coerceAtLeast(1)
    val bought = state.boughtSpins
    val canWatch = ad.supported && state.adSpinsLeft > 0 && state.adCredits == 0
    val buyable = onBuy != null && state.spinPriceGems > 0
    Column(modifier.a1Card().padding(if (narrow) 14.dp else 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (state.spinPriceGems > 0) {
            // Three equal counters (design quota-shop ô 8–9): free, ad, bought.
            Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SpinCounter(Icons.Rounded.Redeem, "$free/$freePerDay", localized(TextKey.LuckyWheelFreeLabel), on = free > 0, yellow = true,
                    Modifier.weight(1f).fillMaxHeight(), compact = true)
                SpinCounter(Icons.Rounded.SmartDisplay, if (ad.supported) "${state.adSpinsLeft}/${view.adSpinsPerDay}" else "–",
                    localized(TextKey.QsAdLabelShort), on = ad.supported && (state.adSpinsLeft > 0 || state.adCredits > 0), yellow = false,
                    Modifier.weight(1f).fillMaxHeight(), compact = true)
                SpinCounter(Icons.Rounded.ShoppingBag, "$bought", localized(TextKey.QsBoughtLabel), on = bought > 0, yellow = true,
                    Modifier.weight(1f).fillMaxHeight().testTag("lucky_wheel_bought"), compact = true)
            }
        } else SpinCounters(
            free = { SpinCounter(Icons.Rounded.Redeem, "$free/$freePerDay", localized(TextKey.LuckyWheelFreeLabel), on = free > 0, yellow = true, Modifier.fillMaxHeight()) },
            ad = {
                SpinCounter(Icons.Rounded.SmartDisplay, if (ad.supported) "${state.adSpinsLeft}/${view.adSpinsPerDay}" else "–",
                    localized(TextKey.LuckyWheelAdLabel), on = ad.supported && (state.adSpinsLeft > 0 || state.adCredits > 0), yellow = false, Modifier.fillMaxHeight())
            }
        )
        if (freePerDay > 1 && view.clanLevel > 0) LuckyWheelClanExtraNote(freePerDay - 1, view.clanLevel)
        if (state.bonusSpins > 0) LuckyWheelBonusNote(state.bonusSpins)
        val adTag = "${state.adSpinsLeft}/${view.adSpinsPerDay}"
        when {
            state.isSpinning -> WheelGoldButton(localized(TextKey.LuckyWheelSpinning), onClick = {}, enabled = false, tag = "lucky_wheel_spin")
            free > 0 -> WheelGoldButton(localized(TextKey.LuckyWheelSpinFree), onClick = onSpin, tag = "lucky_wheel_spin",
                trailing = if (free > 1) ({ Tag(localized(TextKey.LuckyWheelFreeLeftTag, "count" to free), A1Palette.YellowDeep) }) else null)
            state.adCredits > 0 -> WheelGoldButton(localized(TextKey.LuckyWheelSpin), onClick = onSpin, tag = "lucky_wheel_spin",
                trailing = { Tag(localized(TextKey.LuckyWheelAdCreditTag, "count" to state.adCredits), A1Palette.YellowDeep) })
            // ADR 0006: mission bonus spins go before bought ones.
            state.bonusSpins > 0 -> WheelGoldButton(localized(TextKey.LuckyWheelSpin), onClick = onSpin, tag = "lucky_wheel_spin",
                trailing = { Tag(localized(TextKey.LuckyWheelBonusTag, "count" to state.bonusSpins), A1Palette.YellowDeep) })
            bought > 0 -> WheelGoldButton(localized(TextKey.LuckyWheelSpin), onClick = onSpin, tag = "lucky_wheel_spin",
                trailing = { Tag(localized(TextKey.QsBoughtLeftTag, "count" to bought), A1Palette.YellowDeep) })
            // While the ad loads (1-2 s) or is verified, the button stays gold with a spinner instead of turning grey.
            canWatch -> WheelGoldButton(localized(if (ad.busy) TextKey.LuckyWheelAdLoading else TextKey.LuckyWheelWatchAdSpin),
                onClick = onWatchAd, loading = ad.busy, tag = "lucky_wheel_watch_ad",
                icon = Icons.Rounded.SmartDisplay, trailing = { Tag(adTag, A1Palette.YellowDeep) })
            buyable -> ArcadeActionButton(localized(TextKey.QsBuySpinCaps), onClick = { onBuy?.invoke() }, enabled = !state.isPurchasing,
                style = ArcadeActionStyle.SUCCESS, icon = Icons.Rounded.ShoppingBag,
                modifier = Modifier.fillMaxWidth().heightIn(min = 62.dp).testTag("lucky_wheel_buy"),
                trailing = { com.hienthai.fastowin.ui.components.WhitePricePill(state.spinPriceGems.toString(), A1Palette.GreenDeep) })
            else -> WheelGoldButton(localized(TextKey.LuckyWheelDoneToday), onClick = {}, enabled = false, tag = "lucky_wheel_spin")
        }
        if ((free > 0 || bought > 0 || state.bonusSpins > 0) && !state.isSpinning && canWatch) {
            ArcadeActionButton(localized(if (ad.busy) TextKey.LuckyWheelAdLoadingExtra else TextKey.LuckyWheelWatchAdExtra),
                onClick = { if (!ad.busy) onWatchAd() }, icon = if (ad.busy) null else Icons.Rounded.SmartDisplay,
                style = ArcadeActionStyle.PRIMARY, modifier = Modifier.fillMaxWidth().testTag("lucky_wheel_watch_ad_extra"),
                trailing = { if (ad.busy) ButtonSpinner(Color.White, 20.dp) else Tag(adTag, A1Palette.BlueDeep) })
        }
        if (!ad.supported && free == 0 && view.adSpinsPerDay > 0) {
            Row(
                Modifier.fillMaxWidth().background(Color(0xFFDCEBFF), RoundedCornerShape(14.dp)).border(2.dp, Color(0xFF6AA4F0), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.Info, null, tint = A1Palette.BlueDeep, modifier = Modifier.size(20.dp))
                Text(localized(TextKey.LuckyWheelWebAdNote), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
                    fontWeight = FontWeight.SemiBold, color = A1Palette.BlueDeep)
            }
        }
        ad.feedback.forEach { line ->
            Text(line, style = MaterialTheme.typography.bodySmall, color = A1Palette.Muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        if (free == 0 && !state.isSpinning) {
            val left = (view.nextResetEpochMillis - serverNow).coerceAtLeast(0) / 1000
            val clock = "${(left / 3600).toString().padStart(2, '0')}:${(left / 60 % 60).toString().padStart(2, '0')}:${(left % 60).toString().padStart(2, '0')}"
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.WatchLater, null, tint = A1Palette.Blue2, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(localized(TextKey.LuckyWheelNextFree), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
                Spacer(Modifier.width(6.dp))
                Text(clock, style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ArcadeActionButton(localized(TextKey.LuckyWheelOdds), onClick = onOdds, enabled = !state.isSpinning, compact = true, icon = Icons.Rounded.Percent,
                style = ArcadeActionStyle.OUTLINE, modifier = Modifier.weight(1f).testTag("lucky_wheel_odds"))
            ArcadeActionButton(localized(TextKey.LuckyWheelHistory), onClick = onHistory, enabled = !state.isSpinning, compact = true, icon = Icons.Rounded.History,
                style = ArcadeActionStyle.OUTLINE, modifier = Modifier.weight(1f).testTag("lucky_wheel_history"))
        }
    }
}

/** ADR 0006 ".bonus": green note under the counters while mission bonus spins are left (the bold part is the count). */
@Composable
private fun LuckyWheelBonusNote(count: Int) {
    val shape = RoundedCornerShape(14.dp)
    val full = localized(TextKey.LuckyWheelBonusNote, "count" to count)
    val bold = localized(TextKey.LuckyWheelBonusTag, "count" to count)
    val text = androidx.compose.ui.text.buildAnnotatedString {
        val at = full.indexOf(bold)
        if (at < 0) append(full) else {
            append(full.substring(0, at))
            withStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.ExtraBold)) { append(bold) }
            append(full.substring(at + bold.length))
        }
    }
    Row(
        Modifier.fillMaxWidth().background(Color(0xFFEAFBEA), shape).border(2.dp, Color(0xFF4CB85C), shape)
            .padding(horizontal = 12.dp, vertical = 9.dp).testTag("lucky_wheel_bonus_note"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(Icons.Rounded.Redeem, null, tint = Color(0xFF2F9E44), modifier = Modifier.size(20.dp))
        Text(text, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.5.sp),
            fontWeight = FontWeight.SemiBold, color = Color(0xFF24461C))
    }
}

/**
 * The yellow ".btn.y.lg" of the design: 24sp white label with a soft brown drop shadow (not the thick
 * outline of CHƠI NGAY), optional leading icon and trailing count tag.
 */
@Composable
private fun WheelGoldButton(label: String, onClick: () -> Unit, tag: String, enabled: Boolean = true,
                            icon: androidx.compose.ui.graphics.vector.ImageVector? = null, trailing: (@Composable () -> Unit)? = null,
                            /** Keeps the gold look, shows a spinner in place of the icon and ignores taps. */
                            loading: Boolean = false) {
    ArcadeActionButton(label, onClick = { if (!loading) onClick() }, enabled = enabled, large = true, style = ArcadeActionStyle.GOLD,
        modifier = Modifier.fillMaxWidth().testTag(tag)) {
        // ".btn.lg" is 62dp high: the button row adds 6dp above and below this 50dp strut.
        Spacer(Modifier.height(50.dp))
        if (loading) { ButtonSpinner(Color.White, 26.dp); Spacer(Modifier.width(10.dp)) }
        else icon?.let { Icon(it, null, tint = Color.White, modifier = Modifier.size(30.dp)); Spacer(Modifier.width(8.dp)) }
        Text(label, maxLines = 1, softWrap = false,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = 24.sp, lineHeight = 28.sp, fontWeight = FontWeight.ExtraBold,
                shadow = if (enabled) androidx.compose.ui.graphics.Shadow(A1Palette.YellowDeep, Offset(0f, 2f * LocalDensity.current.density), 0f) else null
            ),
            // Nút khoá (Hết lượt hôm nay): chữ xanh đậm trên nền xám nhạt, tương phản ~4.6:1 thay vì chữ trắng ~1.3:1.
            color = if (enabled) Color.White else Color(0xFF4F6F96))
        if (!loading) trailing?.let { Spacer(Modifier.width(8.dp)); it() }
    }
}

/** Small white spinner for a button that is waiting (rewarded ad loading or being verified). */
@Composable
private fun ButtonSpinner(color: Color, size: androidx.compose.ui.unit.Dp) {
    androidx.compose.material3.CircularProgressIndicator(color = color, strokeWidth = 3.dp,
        trackColor = color.copy(alpha = 0.25f), modifier = Modifier.size(size).testTag("lucky_wheel_ad_spinner"))
}

/**
 * The two counters (".spins": two equal columns). When the ad label does not fit half the row (360dp
 * phones), the free counter keeps its own width and the ad counter takes the rest, like the CSS grid.
 * Both always share the taller height.
 */
@Composable
private fun SpinCounters(free: @Composable () -> Unit, ad: @Composable () -> Unit) {
    val gap = 10.dp
    androidx.compose.ui.layout.SubcomposeLayout { constraints ->
        val gapPx = gap.roundToPx()
        val total = constraints.maxWidth
        val probe = subcompose("probe") { free(); ad() }
        val freeWant = probe[0].maxIntrinsicWidth(Int.MAX_VALUE)
        val adWant = probe[1].maxIntrinsicWidth(Int.MAX_VALUE)
        val half = (total - gapPx) / 2
        val freeW = if (freeWant <= half && adWant <= half) half
            else freeWant.coerceAtMost(total - gapPx - adWant.coerceAtMost(total - gapPx)).coerceAtLeast(0)
        val adW = total - gapPx - freeW
        // Real heights at those widths (intrinsics overstate text with trimmed line boxes), then both share the taller one.
        val height = maxOf(
            probe[0].measure(androidx.compose.ui.unit.Constraints(minWidth = freeW, maxWidth = freeW)).height,
            probe[1].measure(androidx.compose.ui.unit.Constraints(minWidth = adW, maxWidth = adW)).height
        )
        val real = subcompose("real") { free(); ad() }
        val f = real[0].measure(androidx.compose.ui.unit.Constraints.fixed(freeW, height))
        val a = real[1].measure(androidx.compose.ui.unit.Constraints.fixed(adW, height))
        layout(total, height) { f.place(0, 0); a.place(freeW + gapPx, 0) }
    }
}

/** ".sp": icon box, the count and its label; yellow when the free spin is there, grey when used. */
@Composable
private fun SpinCounter(icon: androidx.compose.ui.graphics.vector.ImageVector, value: String, label: String, on: Boolean, yellow: Boolean, modifier: Modifier,
                        /** Three counters in a row (360dp): smaller icon box and gaps. */
                        compact: Boolean = false) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier.background(if (on && yellow) Color(0xFFFFF8D6) else A1Palette.SurfaceAlt, shape)
            .border(2.dp, if (on && yellow) Color(0xFFE0A100) else A1Palette.SurfaceAlt2, shape)
            // ".sp": 8dp padding around the 38dp icon box, 2dp border (56dp in all).
            .heightIn(min = 56.dp).padding(start = if (compact) 7.dp else 10.dp, end = if (compact) 4.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 10.dp)
    ) {
        val boxColor = when { !on -> Color(0xFFB9C8DC); yellow -> A1Palette.Yellow2; else -> A1Palette.Blue2 }
        val boxBorder = when { !on -> Color(0xFF7D93B2); yellow -> A1Palette.YellowBorder; else -> A1Palette.BlueDeep }
        val box = if (compact) 26.dp else 38.dp
        Box(Modifier.size(box).background(boxColor, RoundedCornerShape(if (compact) 10.dp else 12.dp))
            .border(2.dp, boxBorder, RoundedCornerShape(if (compact) 10.dp else 12.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(if (compact) 16.dp else 22.dp))
        }
        // CSS line boxes (22px/1 and 12px/1.2, 2px gap): each line sits centred in a box of that height,
        // so the two lines keep the design's spacing whatever the font's own ascent and descent.
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            LineBox(if (compact) 20.dp else 22.dp) {
                Text(value, style = MaterialTheme.typography.titleLarge.copy(fontSize = if (compact) 20.sp else 22.sp), fontWeight = FontWeight.ExtraBold,
                    color = if (on) A1Palette.Ink else A1Palette.Muted, maxLines = 1, softWrap = false, modifier = Modifier.wrapContentHeight(unbounded = true))
            }
            LineBox(if (compact) 13.2.dp else 14.4.dp) {
                Text(label, style = MaterialTheme.typography.bodySmall.copy(fontSize = if (compact) 11.sp else 12.sp, letterSpacing = 0.sp), fontWeight = FontWeight.SemiBold,
                    color = A1Palette.Muted, maxLines = 1, softWrap = false, modifier = Modifier.wrapContentHeight(unbounded = true))
            }
        }
    }
}

/** A CSS line box: [height] tall, the text centred in it and allowed to spill over (glyphs are never clipped). */
@Composable
private fun LineBox(height: androidx.compose.ui.unit.Dp, content: @Composable () -> Unit) =
    Box(Modifier.height(height), contentAlignment = Alignment.CenterStart) { content() }

/** CSS line boxes: no extra font padding above the first and below the last line. */
private val TightLines = androidx.compose.ui.text.style.LineHeightStyle(
    androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center, androidx.compose.ui.text.style.LineHeightStyle.Trim.Both)

/** ".tagc": the white count pill inside a button (24dp high, 2dp border, 13sp). */
@Composable
private fun Tag(text: String, color: Color) {
    Box(Modifier.height(24.dp).background(Color.White, RoundedCornerShape(12.dp)).border(2.dp, color, RoundedCornerShape(12.dp)).padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp, lineHeight = 16.sp, shadow = null), fontWeight = FontWeight.ExtraBold,
            color = color, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun WheelNote(text: String, loading: Boolean = false, onRetry: (() -> Unit)? = null) {
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (loading) CircularProgressIndicator(color = Color.White)
        Text(text, style = MaterialTheme.typography.titleMedium, color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
        onRetry?.let { ArcadeActionButton(localized(TextKey.Retry), onClick = it, modifier = Modifier.padding(top = 16.dp)) }
    }
}

// ---------------------------------------------------------------- names

/** Short label printed on the wheel ("100", "25 XP", "x2", "MAY MẮN"). */
@Composable
private fun slotWheelLabel(slot: LuckyWheelSlot): String = when (slot.kind) {
    LuckyWheelRewardKind.GOLD -> slot.amount.toString()
    LuckyWheelRewardKind.XP -> "${slot.amount} XP"
    LuckyWheelRewardKind.GEMS, LuckyWheelRewardKind.PLAYS -> "x${slot.amount}"
    LuckyWheelRewardKind.COSMETIC -> cosmeticName(slot.frameId, slot.titleId).uppercase()
}

/** Display name of a cosmetic slot: the title's catalog name, else the frame id in words. */
@Composable
private fun cosmeticName(frameId: String?, titleId: String?): String =
    titleId?.let { milestoneTitleName(it) } ?: frameId?.let { cosmeticLabel(it, "frame_") }.orEmpty()

/** Reward name; in the odds list the cosmetic's quoted name starts its own line ("Khung + danh hiệu / “May Mắn”"). */
@Composable
private fun slotName(slot: LuckyWheelSlot, oddsList: Boolean = false): String = when (slot.kind) {
    LuckyWheelRewardKind.GOLD -> localized(TextKey.LuckyWheelSlotGold, "amount" to slot.amount)
    LuckyWheelRewardKind.GEMS -> localized(TextKey.LuckyWheelSlotGems, "amount" to slot.amount)
    LuckyWheelRewardKind.XP -> localized(TextKey.LuckyWheelSlotXp, "amount" to slot.amount)
    LuckyWheelRewardKind.PLAYS -> localized(TextKey.LuckyWheelSlotPlays, "amount" to slot.amount)
    LuckyWheelRewardKind.COSMETIC -> localized(
        when { slot.frameId != null && slot.titleId != null -> TextKey.LuckyWheelSlotFrameTitle; slot.frameId != null -> TextKey.LuckyWheelSlotFrame; else -> TextKey.LuckyWheelSlotTitle },
        "name" to cosmeticName(slot.frameId, slot.titleId)
    ).let { if (oddsList) it.replace(" “", "\n“") else it }
}

@Composable
private fun grantText(grant: LuckyWheelGrant, slot: LuckyWheelSlot?, history: Boolean = false): String = when {
    grant.frameId != null || grant.titleId != null ->
        if ((grant.frameId == null || grant.duplicateFrame) && (grant.titleId == null || grant.duplicateTitle))
            localized(TextKey.LuckyWheelSlotGems, "amount" to grant.gems)
        else slot?.let { slotName(it) } ?: cosmeticName(grant.frameId, grant.titleId)
    grant.gold > 0 -> localized(if (history) TextKey.LuckyWheelHistoryGold else TextKey.LuckyWheelSlotGold, "amount" to grant.gold)
    grant.gems > 0 -> localized(TextKey.LuckyWheelSlotGems, "amount" to grant.gems)
    grant.xp > 0 -> localized(TextKey.LuckyWheelSlotXp, "amount" to grant.xp)
    else -> localized(TextKey.LuckyWheelSlotPlays, "amount" to grant.plays)
}

@Composable
private fun SlotSwatch(slot: LuckyWheelSlot, index: Int) {
    val cosmetic = slot.kind == LuckyWheelRewardKind.COSMETIC
    val frameArt = imageResource(Res.drawable.lucky_wheel_frame)
    Box(Modifier.size(40.dp).background(if (cosmetic) Color(0xFFECE3FF) else slotFill(slot, index), RoundedCornerShape(12.dp))
        .border(2.dp, Navy, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
        // slotIconSvg(slot, 28): a 48-unit box drawn at 28dp, icons at 0.95.
        Canvas(Modifier.size(28.dp)) { translate(size.width / 2, size.height / 2) { drawSlotIcon(slot, size.width / 48f, 0.95f, frameArt) } }
    }
}

/** ".oddrow"/".histrow" separator: 2dp dashed line in the alt colour, none under the last row. */
private fun Modifier.dashedBottom(show: Boolean): Modifier = if (!show) this else drawBehind {
    val y = size.height - 1.dp.toPx()
    drawLine(A1Palette.SurfaceAlt2, Offset(0f, y), Offset(size.width, y), 2.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))
}

@Composable
private fun SheetClose(onDismiss: () -> Unit) =
    ArcadeHeaderIconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = localized(TextKey.Close)) }

// ---------------------------------------------------------------- sheets

/**
 * The sheet body of the design: rows touch (dashed separators, no 14dp gaps) and the note sits 4dp under
 * the title, so this column also takes back the sheet's 8dp top padding.
 */
@Composable
private fun SheetBody(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val lift = 8.dp.roundToPx()
        layout(placeable.width, (placeable.height - lift).coerceAtLeast(0)) { placeable.place(0, -lift) }
    }, content = content)
}

@Composable
internal fun OddsSheet(slots: List<LuckyWheelSlot>, adSpinsPerDay: Int, onDismiss: () -> Unit) {
    A1BottomSheet(title = localized(TextKey.LuckyWheelOddsTitle), onDismissRequest = onDismiss, titleFontSize = 26.sp, titleTrailing = { SheetClose(onDismiss) }) {
      SheetBody {
        Text(localized(TextKey.LuckyWheelOddsNote), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = A1Palette.Muted,
            modifier = Modifier.padding(top = 4.dp, bottom = 6.dp))
        val rows = slots.withIndex().sortedByDescending { it.value.weight }
        rows.forEachIndexed { n, (index, slot) ->
            Row(Modifier.fillMaxWidth().dashedBottom(n < rows.lastIndex).padding(horizontal = 2.dp, vertical = 9.dp).testTag("lucky_wheel_odds_row"),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SlotSwatch(slot, index)
                Column(Modifier.weight(1f)) {
                    Text(slotName(slot, oddsList = true), style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 19.sp, lineHeightStyle = TightLines), fontWeight = FontWeight.Bold, color = A1Palette.Ink)
                    if (slot.kind == LuckyWheelRewardKind.COSMETIC && slot.duplicateGems > 0) {
                        Text(localized(TextKey.LuckyWheelOwnedGems, "gems" to slot.duplicateGems), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 15.sp, lineHeightStyle = TightLines),
                            fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
                    }
                }
                Text(percentText(slot.weight), style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, lineHeight = 20.sp, lineHeightStyle = TightLines), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink,
                    textAlign = TextAlign.End, modifier = Modifier.widthIn(min = 52.dp))
            }
        }
        Text(localized(TextKey.LuckyWheelOddsFooter, "count" to adSpinsPerDay), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
            fontWeight = FontWeight.SemiBold, color = A1Palette.Muted, modifier = Modifier.padding(top = 8.dp))
      }
    }
}

/** Basis points as "36%" or "1,5%" (comma in Vietnamese, dot otherwise). */
@Composable
private fun percentText(weight: Int): String {
    val whole = weight / 100
    val fraction = (weight % 100).toString().padStart(2, '0').trimEnd('0')
    val separator = if (com.hienthai.fastowin.localization.LocalLocalization.current.language == com.hienthai.fastowin.localization.AppLanguage.VIETNAMESE) "," else "."
    return if (fraction.isEmpty()) "$whole%" else "$whole$separator$fraction%"
}

@Composable
private fun HistorySheet(slots: List<LuckyWheelSlot>, spins: List<LuckyWheelSpinView>, now: Long, onDismiss: () -> Unit) {
    A1BottomSheet(title = localized(TextKey.LuckyWheelHistoryTitle), onDismissRequest = onDismiss, titleFontSize = 26.sp, titleTrailing = { SheetClose(onDismiss) }) {
      SheetBody {
        Text(localized(TextKey.LuckyWheelHistoryNote), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = A1Palette.Muted,
            modifier = Modifier.padding(top = 4.dp, bottom = 4.dp))
        if (spins.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(top = 26.dp, bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.History, null, tint = Color(0xFF9DB3CF), modifier = Modifier.size(44.dp))
                Text(localized(TextKey.LuckyWheelHistoryEmpty), style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
                Text(localized(TextKey.LuckyWheelHistoryEmptyHint), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = A1Palette.Muted, textAlign = TextAlign.Center)
            }
        }
        spins.forEachIndexed { n, spin ->
            val slot = slots.getOrNull(spin.slotIndex)
            val converted = (spin.grant.frameId != null || spin.grant.titleId != null) &&
                (spin.grant.frameId == null || spin.grant.duplicateFrame) && (spin.grant.titleId == null || spin.grant.duplicateTitle)
            Row(Modifier.fillMaxWidth().dashedBottom(n < spins.lastIndex).padding(horizontal = 2.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (slot != null) SlotSwatch(slot, spin.slotIndex)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("+" + grantText(spin.grant, slot, history = true), style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, lineHeight = 18.sp, lineHeightStyle = TightLines),
                        fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
                    val time = spinTimeText(spin.spunAtEpochMillis, now)
                    Text(if (converted) localized(TextKey.LuckyWheelConvertedFrom, "name" to cosmeticName(spin.grant.frameId, spin.grant.titleId)) + " · " + time else time,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 15.sp, lineHeightStyle = TightLines), fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
                }
                if (spin.purchased) com.hienthai.fastowin.ui.components.QuotaChip(localized(TextKey.QsBoughtLabel),
                    com.hienthai.fastowin.ui.components.QuotaChipTone.GREEN)
                else if (spin.bonus) com.hienthai.fastowin.ui.components.QuotaChip(localized(TextKey.LuckyWheelHistoryBonus),
                    com.hienthai.fastowin.ui.components.QuotaChipTone.YELLOW)
                else SourceTag(spin.source == LuckyWheelSpinSource.FREE)
            }
        }
      }
    }
}

/** ".tag.y" Miễn phí / ".tag.b" with a play icon for ad spins. */
@Composable
private fun SourceTag(free: Boolean) {
    val shape = RoundedCornerShape(11.dp)
    Row(
        Modifier.height(24.dp).background(if (free) Color(0xFFFFF3C4) else Color(0xFFDCEBFF), shape)
            .border(2.dp, if (free) Color(0xFFE0A100) else Color(0xFF6AA4F0), shape).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        val color = if (free) Color(0xFF7A4D00) else A1Palette.BlueDeep
        if (!free) Icon(Icons.Rounded.SmartDisplay, null, tint = color, modifier = Modifier.size(14.dp))
        Text(localized(if (free) TextKey.LuckyWheelSourceFree else TextKey.LuckyWheelSourceAd),
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.sp, lineHeight = 15.sp), fontWeight = FontWeight.ExtraBold, color = color,
            maxLines = 1, softWrap = false)
    }
}

/** Vietnam time of a spin: "Hôm nay · 08:14", "Hôm qua · 21:40", else "02/12 · 19:25". */
@Composable
private fun spinTimeText(millis: Long, now: Long): String {
    val offset = 7 * 3_600_000L
    val day = floorDiv(millis + offset, 86_400_000L)
    val today = floorDiv(now + offset, 86_400_000L)
    val minutes = floorDiv(millis + offset, 60_000L) % (24 * 60)
    fun two(v: Long) = v.toString().padStart(2, '0')
    val clock = "${two(minutes / 60)}:${two(minutes % 60)}"
    val label = when (today - day) {
        0L -> localized(TextKey.LuckyWheelToday)
        1L -> localized(TextKey.LuckyWheelYesterday)
        else -> {
            // Civil date from days since 1970-01-01 (Howard Hinnant's algorithm).
            val z = day + 719_468
            val era = floorDiv(z, 146_097)
            val doe = z - era * 146_097
            val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146_096) / 365
            val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
            val mp = (5 * doy + 2) / 153
            "${two(doy - (153 * mp + 2) / 5 + 1)}/${two(if (mp < 10) mp + 3 else mp - 9)}"
        }
    }
    return "$label · $clock"
}

private fun floorDiv(a: Long, b: Long): Long { val q = a / b; return if ((a % b != 0L) && ((a < 0) != (b < 0))) q - 1 else q }

// ---------------------------------------------------------------- result

@Composable
private fun ResultDialog(
    spin: LuckyWheelSpinView,
    slots: List<LuckyWheelSlot>,
    player: LuckyWheelPlayer,
    onEquipFrame: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val grant = spin.grant
    if (grant.frameId == null && grant.titleId == null) {
        RewardReceiptDialog(
            RewardReceiptAmounts(gold = grant.gold.toLong(), xp = grant.xp.toLong(), gems = grant.gems.toLong(), plays = grant.plays.toLong()),
            onDismiss = onDismiss, subtitle = localized(TextKey.LuckyWheelTitle)
        )
        return
    }
    com.hienthai.fastowin.ui.components.StartupAwareDialog(onDismissRequest = onDismiss, properties = arcadeDialogProperties()) {
        LuckyWheelJackpotContent(grant, player, onEquipFrame, onDismiss)
    }
}

/** The "May Mắn" result: the new frame on the player's avatar and the title, or the Gems that replaced items already owned. */
@Composable
fun LuckyWheelJackpotContent(grant: LuckyWheelGrant, player: LuckyWheelPlayer, onEquipFrame: (String) -> Unit, onDismiss: () -> Unit, animate: Boolean = true) {
    val name = cosmeticName(grant.frameId, grant.titleId)
    val newFrame = grant.frameId?.takeIf { !grant.duplicateFrame }
    val newTitle = grant.titleId?.takeIf { !grant.duplicateTitle }
    val duplicates = (if (grant.frameId != null && grant.duplicateFrame) 1 else 0) + (if (grant.titleId != null && grant.duplicateTitle) 1 else 0)
    val fall = if (animate) rememberInfiniteTransition(label = "confetti")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart), label = "fall").value else 0.35f
    Box(Modifier.fillMaxSize().background(A1Palette.Scrim).padding(horizontal = 22.dp, vertical = 24.dp).testTag("lucky_wheel_jackpot"), contentAlignment = Alignment.Center) {
        // Confetti over the whole screen (".conf": 14 pieces in five colours).
        Canvas(Modifier.matchParentSize()) {
            val colors = listOf(Color(0xFFFFC21A), Color(0xFFFF4F5A), Color(0xFF3CC226), Color(0xFF7A4DFF), Color(0xFF2A7DE0))
            for (i in 0 until 14) {
                val x = ((i * 37) % 340).dp.toPx() * size.width / 340.dp.toPx()
                val t = (fall + i * 0.33f / 2.6f) % 1f
                val y = -20.dp.toPx() + t * (size.height + 40.dp.toPx())
                rotate(t * 540f + i * 30f, Offset(x, y)) {
                    drawRect(colors[i % 5], Offset(x - 4.dp.toPx(), y - 6.dp.toPx()), Size(8.dp.toPx(), 12.dp.toPx()))
                }
            }
        }
        Column(
            Modifier.widthIn(max = 420.dp).fillMaxWidth().a1Card(radius = 26.dp, depth = 6.dp).clip(RoundedCornerShape(26.dp))
                .drawBehind { drawJackpotRays(Offset(size.width / 2, size.height * 0.36f), 230.dp.toPx()) }
                .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Purple ribbon ("MAY MẮN!") with its 5dp base and dropped text shadow.
            Box(Modifier.fillMaxWidth().height(55.dp)) {
                Box(Modifier.fillMaxWidth().height(50.dp).offset(y = 5.dp).background(A1Palette.PurpleDeep, RoundedCornerShape(12.dp)))
                Box(Modifier.fillMaxWidth().height(50.dp).background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(A1Palette.Purple1, A1Palette.Purple2)), RoundedCornerShape(12.dp))
                    .border(3.dp, A1Palette.PurpleDeep, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                    Text(localized(TextKey.LuckyWheelJackpotRibbon, "name" to name.uppercase()), maxLines = 1,
                        style = MaterialTheme.typography.headlineSmall.copy(fontSize = 26.sp, lineHeight = 30.sp,
                            shadow = androidx.compose.ui.graphics.Shadow(A1Palette.PurpleDeep, Offset(0f, 3f * LocalDensity.current.density), 0f)),
                        fontWeight = FontWeight.ExtraBold, color = Color.White)
                }
            }
            Spacer(Modifier.height(14.dp))
            grant.frameId?.let { frame ->
                PlayerAvatar(displayName = player.displayName, avatarId = player.avatarId, frameId = frame, size = if (newFrame != null) 148.dp else 120.dp, imageUrl = player.avatarImageUrl)
            }
            if (newFrame != null) {
                Text(localized(TextKey.LuckyWheelNewFrame), style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp), fontWeight = FontWeight.ExtraBold,
                    color = A1Palette.Ink, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
            }
            if (newTitle != null) {
                Column(Modifier.padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(localized(TextKey.CardEventNewTitle), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
                    Row(
                        Modifier.background(Color(0xFFECE3FF), RoundedCornerShape(14.dp)).border(2.dp, Color(0xFFA98AF0), RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.WorkspacePremium, null, tint = Color(0xFFE09A00), modifier = Modifier.size(18.dp))
                        Text(milestoneTitleName(newTitle), style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.PurpleDeep)
                    }
                }
            }
            if (grant.gems > 0 && duplicates > 0) {
                val what = localized(when {
                    duplicates == 2 -> TextKey.LuckyWheelOwnedWhatBoth
                    grant.duplicateFrame -> TextKey.LuckyWheelOwnedWhatFrame
                    else -> TextKey.LuckyWheelOwnedWhatTitle
                })
                val body = localized(TextKey.LuckyWheelOwnedBody, "what" to what, "name" to "\u0000", "gems" to grant.gems / duplicates)
                Text(
                    androidx.compose.ui.text.buildAnnotatedString {
                        val parts = body.split("\u0000")
                        append(parts.first())
                        if (parts.size > 1) {
                            withStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.ExtraBold)) { append(name) }
                            append(parts[1])
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 19.sp), fontWeight = FontWeight.SemiBold, color = A1Palette.Ink,
                    textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp, bottom = 10.dp)
                )
                // ".rw" tile: gem, +20, Gem.
                Column(
                    Modifier.widthIn(min = 96.dp).background(A1Palette.SurfaceAlt, RoundedCornerShape(18.dp)).border(2.dp, A1Palette.SurfaceAlt2, RoundedCornerShape(18.dp))
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Canvas(Modifier.size(30.dp)) { drawGem(Offset(size.width / 2, size.height / 2), size.width) }
                    Text("+${grant.gems}", style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp, lineHeight = 24.sp, lineHeightStyle = TightLines), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
                    Text(localized(TextKey.Gems), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 14.sp, lineHeightStyle = TightLines), fontWeight = FontWeight.Bold, color = A1Palette.Muted)
                }
            }
            Column(Modifier.fillMaxWidth().padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (newFrame != null) {
                    WheelGoldButton(localized(TextKey.CardEventWearFrame), onClick = { onEquipFrame(newFrame); onDismiss() }, tag = "lucky_wheel_equip")
                    ArcadeActionButton(localized(TextKey.LaterSentence), onClick = onDismiss, style = ArcadeActionStyle.OUTLINE, modifier = Modifier.fillMaxWidth())
                } else {
                    WheelGoldButton(localized(TextKey.ShopAwesome), onClick = onDismiss, tag = "lucky_wheel_done")
                }
            }
        }
    }
}

/** Pale gold rays behind the avatar (".rays2"): white rays would vanish on the white card. */
private fun DrawScope.drawJackpotRays(center: Offset, radius: Float) {
    val brush = Brush.radialGradient(0f to Color(0xB3FFF1A8), 0.5f to Color(0x66FFF5B0), 1f to Color.Transparent, center = center, radius = radius)
    for (i in 0 until 36 step 2) {
        val a0 = (i * 10.0 * PI / 180).toFloat(); val a1 = ((i + 1) * 10.0 * PI / 180).toFloat()
        val ray = Path().apply {
            moveTo(center.x, center.y)
            lineTo(center.x + radius * cos(a0), center.y + radius * sin(a0))
            lineTo(center.x + radius * cos(a1), center.y + radius * sin(a1)); close()
        }
        drawPath(ray, brush)
    }
}

@Composable
internal fun wheelErrorText(code: String): String = localized(
    when (code) {
        "LUCKY_WHEEL_NO_FREE_SPIN" -> TextKey.LuckyWheelErrorNoFree
        "LUCKY_WHEEL_NO_AD_SPIN" -> TextKey.LuckyWheelErrorNoAd
        "LUCKY_WHEEL_NO_BOUGHT_SPIN" -> TextKey.LuckyWheelErrorNoBought
        "INSUFFICIENT_GEMS" -> TextKey.NotEnoughGems
        "LUCKY_WHEEL_UNAVAILABLE" -> TextKey.LuckyWheelUnavailable
        else -> TextKey.LuckyWheelErrorGeneric
    }
)
