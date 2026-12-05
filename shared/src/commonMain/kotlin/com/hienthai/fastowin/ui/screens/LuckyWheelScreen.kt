package com.hienthai.fastowin.ui.screens

import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.material.icons.rounded.Schedule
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
import androidx.compose.ui.window.Dialog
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
    initialSheet: String? = null
) {
    SystemBackHandler(onBack = onBack)
    var sheet by remember { mutableStateOf(initialSheet) }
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
            FastToWinHeader(
                title = localized(TextKey.LuckyWheelTitle), gold = 0, gems = 0, unreadNotifications = 0, onNotifications = {},
                onBack = onBack, showNotifications = false, showBalances = false
            )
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
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                            .padding(horizontal = 20.dp).padding(top = 4.dp, bottom = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (maxWidth < 380.dp) 12.dp else 16.dp)
                    ) {
                        val highlight = state.result?.slotIndex
                        LuckyWheel(view.slots, rotation.value, highlight, state.isSpinning, animate, Modifier.width(wheelWidth))
                        SpinCard(state, ad, now + state.clockOffsetMillis, onSpin, onWatchAd,
                            onOdds = { sheet = "odds" }, onHistory = { sheet = "history" },
                            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth())
                    }
                }
            }
        }
        when (sheet) {
            "odds" -> state.view?.let { OddsSheet(it.slots, it.adSpinsPerDay) { sheet = null } }
            "history" -> state.view?.let { HistorySheet(it.slots, it.recentSpins) { sheet = null } }
        }
        state.result?.let { result ->
            ResultDialog(result, state.view?.slots.orEmpty(), player, onEquipFrame, onDismissResult)
        }
        state.actionError?.let { code -> A1ToastHost(wheelErrorText(code), onShown = { onDismissError() }, isError = true) }
    }
}

// ---------------------------------------------------------------- wheel

/**
 * The wheel of the design ("wheel-art.mjs"), 440×470 units: red rim with 16 bulbs, eight slots,
 * gold hub, red pointer at the top and a purple stand. [rotation] turns only the slots.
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
    val blink = if (animate) rememberInfiniteTransition(label = "bulbs")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(if (spinning) 300 else 1100, easing = LinearEasing), RepeatMode.Restart), label = "b").value else 0f
    val labels = slots.map { slotWheelLabel(it) }
    val a11y = localized(TextKey.LuckyWheelA11y)
    Canvas(modifier.aspectRatio(440f / 470f).semantics { contentDescription = a11y }.testTag("lucky_wheel")) {
        val s = size.width / 440f
        val c = Offset(220f * s, 220f * s)
        fun u(v: Float) = v * s
        // Stand.
        val stand = Path().apply { moveTo(u(150f), u(440f)); lineTo(u(180f), u(360f)); lineTo(u(260f), u(360f)); lineTo(u(290f), u(440f)); close() }
        drawPath(stand, Color(0xFF7A4DFF)); drawPath(stand, Navy, style = Stroke(u(6f), join = StrokeJoin.Round))
        drawRoundRect(Color(0xFFB48CFF), Offset(u(118f), u(432f)), Size(u(204f), u(30f)), CornerRadius(u(15f)))
        drawRoundRect(Navy, Offset(u(118f), u(432f)), Size(u(204f), u(30f)), CornerRadius(u(15f)), style = Stroke(u(6f)))
        // Rim.
        drawCircle(Navy, u(204f), c + Offset(0f, u(8f)))
        drawCircle(Color(0xFFFF4F5A), u(200f), c)
        drawCircle(Navy, u(200f), c, style = Stroke(u(6f)))
        drawCircle(Color(0xFFFF8A7A), u(190f), c, style = Stroke(u(4f)))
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
            slots.forEachIndexed { i, slot ->
                val cosmetic = slot.kind == LuckyWheelRewardKind.COSMETIC
                val fill = if (cosmetic) CosmeticFill else SlotFills[i % SlotFills.size]
                val startAngle = i * SEGMENT - SEGMENT / 2 - 90f
                drawArc(fill, startAngle, SEGMENT, true, c - Offset(u(168f), u(168f)), Size(u(336f), u(336f)))
                if (i == highlight) drawArc(Color(0x8CFFF6B0), startAngle, SEGMENT, true, c - Offset(u(168f), u(168f)), Size(u(336f), u(336f)))
                drawArc(Navy, startAngle, SEGMENT, true, c - Offset(u(168f), u(168f)), Size(u(336f), u(336f)), style = Stroke(u(4f), join = StrokeJoin.Round))
                rotate(i * SEGMENT, c) {
                    translate(c.x, c.y - u(86f)) { drawSlotIcon(slot, u(1f)) }
                    val text = labels[i]
                    val style = TextStyle(
                        fontSize = (if (cosmetic) 17f else if (text.length > 4) 22f else 26f).let { (it * s / (density * fontScale)).sp },
                        fontWeight = FontWeight.ExtraBold, color = if (cosmetic) Color.White else A1Palette.Ink, textAlign = TextAlign.Center
                    )
                    val layout = measurer.measure(text, style)
                    val origin = Offset(c.x - layout.size.width / 2f, c.y - u(168f - 38f) - layout.size.height * 0.78f)
                    val flip = i in 3..5
                    rotate(if (flip) 180f else 0f, Offset(c.x, origin.y + layout.size.height / 2f)) {
                        drawText(layout, topLeft = origin)
                    }
                }
            }
        }
        // Hub and pointer stay still.
        drawCircle(Navy, u(40f), c)
        drawCircle(Color(0xFFFFC928), u(36f), c - Offset(0f, u(3f)))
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

private fun DrawScope.drawStar(center: Offset, outer: Float, inner: Float, fill: Color, stroke: Color, width: Float) {
    val path = Path()
    for (i in 0 until 10) {
        val a = (-PI / 2 + i * PI / 5).toFloat()
        val r = if (i % 2 == 0) outer else inner
        val p = center + Offset(cos(a) * r, sin(a) * r)
        if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
    }
    path.close()
    drawPath(path, fill); drawPath(path, stroke, style = Stroke(width, join = StrokeJoin.Round))
}

private fun DrawScope.drawCoin(center: Offset, r: Float) {
    drawCircle(Color(0xFFFFD23F), r, center)
    drawCircle(Color(0xFF7A4D00), r, center, style = Stroke(r * 0.16f))
    drawCircle(Color(0xFFC98700), r * 0.72f, center, style = Stroke(r * 0.1f))
    drawStar(center, r * 0.42f, r * 0.19f, Color(0xFFFFF7CC), Color(0xFFFFF7CC), 0.5f)
}

private fun DrawScope.drawGem(center: Offset, w: Float) {
    val path = Path().apply {
        moveTo(center.x - w * 0.28f, center.y - w * 0.45f); lineTo(center.x + w * 0.28f, center.y - w * 0.45f)
        lineTo(center.x + w * 0.5f, center.y - w * 0.15f); lineTo(center.x, center.y + w * 0.45f); lineTo(center.x - w * 0.5f, center.y - w * 0.15f); close()
    }
    drawPath(path, Color(0xFF2FCF6A)); drawPath(path, Color(0xFF0B4D24), style = Stroke(w * 0.08f, join = StrokeJoin.Round))
}

/** Icon of a slot, centred on the origin (one unit = [unit] px). */
private fun DrawScope.drawSlotIcon(slot: LuckyWheelSlot, unit: Float) {
    val k = unit * 1.15f
    when (slot.kind) {
        LuckyWheelRewardKind.GOLD -> if (slot.amount >= 300) {
            drawCoin(Offset(-9f * k, 5f * k), 12f * k); drawCoin(Offset(9f * k, 5f * k), 12f * k); drawCoin(Offset(0f, -8f * k), 12f * k)
        } else drawCoin(Offset.Zero, 15f * k)
        LuckyWheelRewardKind.XP -> drawStar(Offset.Zero, 17f * k, 7.5f * k, Color(0xFF2A7DE0), Navy, 3f * k)
        LuckyWheelRewardKind.GEMS -> if (slot.amount >= 3) {
            drawGem(Offset(-10f * k, 4f * k), 22f * k); drawGem(Offset(10f * k, 4f * k), 22f * k); drawGem(Offset(0f, -10f * k), 22f * k)
        } else drawGem(Offset.Zero, 30f * k)
        LuckyWheelRewardKind.PLAYS -> {
            val w = 36f * k; val h = w * 0.66f
            drawRoundRect(Color(0xFFFF5F96), Offset(-w / 2, -h / 2), Size(w, h), CornerRadius(3f * k))
            drawRoundRect(Color(0xFF8A1F55), Offset(-w / 2, -h / 2), Size(w, h), CornerRadius(3f * k), style = Stroke(2.4f * k))
            drawLine(Color.White, Offset(w * 0.14f, -h / 2 + 4f * k), Offset(w * 0.14f, h / 2 - 4f * k), 2f * k,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f * k, 3f * k)))
        }
        LuckyWheelRewardKind.COSMETIC -> {
            val r = 19f * k
            drawCircle(Color(0xFFFFC928), r, Offset.Zero, style = Stroke(7f * k))
            drawCircle(Navy, r + 4f * k, Offset.Zero, style = Stroke(2f * k))
            drawCircle(Color(0xFF3CC226), 4f * k, Offset(-r * 0.7f, -r * 0.7f)); drawCircle(Color(0xFF3CC226), 4f * k, Offset(r * 0.7f, -r * 0.7f))
            drawStar(Offset(0f, -r), 6f * k, 2.5f * k, Color(0xFFFFF6B0), Navy, 1.5f * k)
        }
    }
}

// ---------------------------------------------------------------- spin card

@Composable
private fun SpinCard(
    state: LuckyWheelUiState,
    ad: LuckyWheelAdUi,
    serverNow: Long,
    onSpin: () -> Unit,
    onWatchAd: () -> Unit,
    onOdds: () -> Unit,
    onHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = state.view ?: return
    val free = state.freeSpinsLeft
    val canWatch = ad.supported && state.adSpinsLeft > 0 && state.adCredits == 0
    Column(modifier.a1Card().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SpinCounter(Icons.Rounded.Redeem, "$free/1", localized(TextKey.LuckyWheelFreeLabel), on = free > 0, color = A1Palette.Yellow2, Modifier.weight(1f))
            SpinCounter(Icons.Rounded.SmartDisplay, if (ad.supported) "${state.adSpinsLeft}/${view.adSpinsPerDay}" else "–",
                localized(TextKey.LuckyWheelAdLabel), on = ad.supported && (state.adSpinsLeft > 0 || state.adCredits > 0), color = A1Palette.Blue2, Modifier.weight(1f))
        }
        val adTag = "${state.adSpinsLeft}/${view.adSpinsPerDay}"
        when {
            state.isSpinning -> ArcadeActionButton(localized(TextKey.LuckyWheelSpinning), onClick = {}, enabled = false, large = true,
                style = ArcadeActionStyle.GOLD, modifier = Modifier.fillMaxWidth().testTag("lucky_wheel_spin"))
            free > 0 -> ArcadeActionButton(localized(TextKey.LuckyWheelSpinFree), onClick = onSpin, large = true, hero = true,
                style = ArcadeActionStyle.GOLD, modifier = Modifier.fillMaxWidth().testTag("lucky_wheel_spin"))
            state.adCredits > 0 -> ArcadeActionButton(localized(TextKey.LuckyWheelSpin), onClick = onSpin, large = true, hero = true,
                style = ArcadeActionStyle.GOLD, modifier = Modifier.fillMaxWidth().testTag("lucky_wheel_spin"),
                trailing = { Tag(localized(TextKey.LuckyWheelAdCreditTag, "count" to state.adCredits), A1Palette.YellowDeep) })
            canWatch -> ArcadeActionButton(localized(TextKey.LuckyWheelWatchAdSpin), onClick = onWatchAd, large = true, enabled = !ad.busy,
                icon = Icons.Rounded.SmartDisplay, style = ArcadeActionStyle.GOLD, modifier = Modifier.fillMaxWidth().testTag("lucky_wheel_watch_ad"),
                trailing = { Tag(adTag, A1Palette.YellowDeep) })
            else -> ArcadeActionButton(localized(TextKey.LuckyWheelDoneToday), onClick = {}, enabled = false, large = true,
                style = ArcadeActionStyle.GOLD, modifier = Modifier.fillMaxWidth().testTag("lucky_wheel_spin"))
        }
        if (free > 0 && !state.isSpinning && canWatch) {
            ArcadeActionButton(localized(TextKey.LuckyWheelWatchAdExtra), onClick = onWatchAd, enabled = !ad.busy, icon = Icons.Rounded.SmartDisplay,
                style = ArcadeActionStyle.PRIMARY, modifier = Modifier.fillMaxWidth().testTag("lucky_wheel_watch_ad_extra"),
                trailing = { Tag(adTag, A1Palette.BlueDeep) })
        }
        if (!ad.supported && free == 0 && view.adSpinsPerDay > 0) {
            Row(
                Modifier.fillMaxWidth().background(Color(0xFFDCEBFF), RoundedCornerShape(14.dp)).border(2.dp, Color(0xFF6AA4F0), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(localized(TextKey.LuckyWheelWebAdNote), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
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
                Icon(Icons.Rounded.Schedule, null, tint = A1Palette.Blue2, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(localized(TextKey.LuckyWheelNextFree), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = A1Palette.Muted)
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

@Composable
private fun SpinCounter(icon: androidx.compose.ui.graphics.vector.ImageVector, value: String, label: String, on: Boolean, color: Color, modifier: Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier.background(if (on && color == A1Palette.Yellow2) Color(0xFFFFF8D6) else A1Palette.SurfaceAlt, shape)
            .border(2.dp, if (on && color == A1Palette.Yellow2) Color(0xFFE0A100) else A1Palette.SurfaceAlt2, shape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.size(38.dp).background(if (on) color else Color(0xFFB9C8DC), RoundedCornerShape(12.dp))
            .border(2.dp, if (on) Navy else Color(0xFF7D93B2), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Column {
            Text(value, style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp), fontWeight = FontWeight.ExtraBold,
                color = if (on) A1Palette.Ink else A1Palette.Muted, maxLines = 1)
            // Kept on one line like the design; it shrinks a little on 360dp phones instead of being cut.
            androidx.compose.foundation.text.BasicText(label, maxLines = 1, softWrap = false,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = A1Palette.Muted),
                autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 12.sp, stepSize = 0.5.sp))
        }
    }
}

@Composable
private fun Tag(text: String, color: Color) {
    Text(text, modifier = Modifier.padding(start = 4.dp).background(Color.White, RoundedCornerShape(12.dp)).border(2.dp, color, RoundedCornerShape(12.dp))
        .padding(horizontal = 8.dp, vertical = 1.dp), style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp), fontWeight = FontWeight.ExtraBold, color = color,
        maxLines = 1, softWrap = false)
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

@Composable
private fun slotName(slot: LuckyWheelSlot): String = when (slot.kind) {
    LuckyWheelRewardKind.GOLD -> localized(TextKey.LuckyWheelSlotGold, "amount" to slot.amount)
    LuckyWheelRewardKind.GEMS -> localized(TextKey.LuckyWheelSlotGems, "amount" to slot.amount)
    LuckyWheelRewardKind.XP -> localized(TextKey.LuckyWheelSlotXp, "amount" to slot.amount)
    LuckyWheelRewardKind.PLAYS -> localized(TextKey.LuckyWheelSlotPlays, "amount" to slot.amount)
    LuckyWheelRewardKind.COSMETIC -> localized(
        when { slot.frameId != null && slot.titleId != null -> TextKey.LuckyWheelSlotFrameTitle; slot.frameId != null -> TextKey.LuckyWheelSlotFrame; else -> TextKey.LuckyWheelSlotTitle },
        "name" to cosmeticName(slot.frameId, slot.titleId)
    )
}

@Composable
private fun grantText(grant: LuckyWheelGrant, slot: LuckyWheelSlot?): String = when {
    grant.frameId != null || grant.titleId != null ->
        if ((grant.frameId == null || grant.duplicateFrame) && (grant.titleId == null || grant.duplicateTitle))
            localized(TextKey.LuckyWheelSlotGems, "amount" to grant.gems)
        else slot?.let { slotName(it) } ?: cosmeticName(grant.frameId, grant.titleId)
    grant.gold > 0 -> localized(TextKey.LuckyWheelSlotGold, "amount" to grant.gold)
    grant.gems > 0 -> localized(TextKey.LuckyWheelSlotGems, "amount" to grant.gems)
    grant.xp > 0 -> localized(TextKey.LuckyWheelSlotXp, "amount" to grant.xp)
    else -> localized(TextKey.LuckyWheelSlotPlays, "amount" to grant.plays)
}

@Composable
private fun SlotSwatch(slot: LuckyWheelSlot, index: Int) {
    val cosmetic = slot.kind == LuckyWheelRewardKind.COSMETIC
    Box(Modifier.size(40.dp).background(if (cosmetic) Color(0xFFECE3FF) else SlotFills[index % SlotFills.size], RoundedCornerShape(12.dp))
        .border(2.dp, Navy, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
        if (cosmetic && slot.frameId != null) AvatarFrameOnly(slot.frameId!!, 30.dp)
        else Canvas(Modifier.size(28.dp)) { translate(size.width / 2, size.height / 2) { drawSlotIcon(slot, size.width / 48f) } }
    }
}

// ---------------------------------------------------------------- sheets

@Composable
private fun OddsSheet(slots: List<LuckyWheelSlot>, adSpinsPerDay: Int, onDismiss: () -> Unit) {
    A1BottomSheet(title = localized(TextKey.LuckyWheelOddsTitle), onDismissRequest = onDismiss, titleFontSize = 26.sp) {
        Text(localized(TextKey.LuckyWheelOddsNote), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = A1Palette.Muted,
            modifier = Modifier.padding(bottom = 6.dp))
        slots.withIndex().sortedByDescending { it.value.weight }.forEach { (index, slot) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).testTag("lucky_wheel_odds_row"), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SlotSwatch(slot, index)
                Column(Modifier.weight(1f)) {
                    Text(slotName(slot), style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp), fontWeight = FontWeight.Bold, color = A1Palette.Ink)
                    if (slot.kind == LuckyWheelRewardKind.COSMETIC && slot.duplicateGems > 0) {
                        Text(localized(TextKey.LuckyWheelOwnedGems, "gems" to slot.duplicateGems), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = A1Palette.Muted)
                    }
                }
                Text(percentText(slot.weight), style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
            }
        }
        Text(localized(TextKey.LuckyWheelOddsFooter, "count" to adSpinsPerDay), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
            fontWeight = FontWeight.SemiBold, color = A1Palette.Muted, modifier = Modifier.padding(top = 8.dp))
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
private fun HistorySheet(slots: List<LuckyWheelSlot>, spins: List<LuckyWheelSpinView>, onDismiss: () -> Unit) {
    A1BottomSheet(title = localized(TextKey.LuckyWheelHistoryTitle), onDismissRequest = onDismiss, titleFontSize = 26.sp) {
        Text(localized(TextKey.LuckyWheelHistoryNote), style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp), color = A1Palette.Muted)
        if (spins.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(vertical = 26.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.History, null, tint = Color(0xFF9DB3CF), modifier = Modifier.size(44.dp))
                Text(localized(TextKey.LuckyWheelHistoryEmpty), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
                Text(localized(TextKey.LuckyWheelHistoryEmptyHint), style = MaterialTheme.typography.bodySmall, color = A1Palette.Muted)
            }
        }
        spins.forEach { spin ->
            val slot = slots.getOrNull(spin.slotIndex)
            val converted = (spin.grant.frameId != null || spin.grant.titleId != null) &&
                (spin.grant.frameId == null || spin.grant.duplicateFrame) && (spin.grant.titleId == null || spin.grant.duplicateTitle)
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (slot != null) SlotSwatch(slot, spin.slotIndex)
                Column(Modifier.weight(1f)) {
                    Text("+" + grantText(spin.grant, slot), style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
                    val time = spinTimeText(spin.spunAtEpochMillis)
                    Text(if (converted) localized(TextKey.LuckyWheelConvertedFrom, "name" to cosmeticName(spin.grant.frameId, spin.grant.titleId)) + " · " + time else time,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = A1Palette.Muted)
                }
                val free = spin.source == LuckyWheelSpinSource.FREE
                Text(localized(if (free) TextKey.LuckyWheelSourceFree else TextKey.LuckyWheelSourceAd),
                    modifier = Modifier.background(if (free) Color(0xFFFFF3C4) else Color(0xFFDCEBFF), RoundedCornerShape(11.dp))
                        .border(2.dp, if (free) Color(0xFFE0A100) else Color(0xFF6AA4F0), RoundedCornerShape(11.dp)).padding(horizontal = 10.dp, vertical = 1.dp),
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp), fontWeight = FontWeight.ExtraBold,
                    color = if (free) Color(0xFF7A4D00) else A1Palette.BlueDeep)
            }
        }
    }
}

/** Vietnam-time "dd/MM HH:mm" of a spin. */
private fun spinTimeText(millis: Long): String {
    val local = millis + 7 * 3_600_000L
    val days = floorDiv(local, 86_400_000L)
    val minutes = floorDiv(local, 60_000L) % (24 * 60)
    // Civil date from days since 1970-01-01 (Howard Hinnant's algorithm).
    val z = days + 719_468
    val era = floorDiv(z, 146_097)
    val doe = z - era * 146_097
    val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146_096) / 365
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val day = doy - (153 * mp + 2) / 5 + 1
    val month = if (mp < 10) mp + 3 else mp - 9
    fun two(v: Long) = v.toString().padStart(2, '0')
    return "${two(day)}/${two(month)} ${two(minutes / 60)}:${two(minutes % 60)}"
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
    Dialog(onDismissRequest = onDismiss, properties = arcadeDialogProperties()) {
        LuckyWheelJackpotContent(grant, player, onEquipFrame, onDismiss)
    }
}

/** The "May Mắn" result: the new frame on the player's avatar and the title, or the Gems that replaced items already owned. */
@Composable
fun LuckyWheelJackpotContent(grant: LuckyWheelGrant, player: LuckyWheelPlayer, onEquipFrame: (String) -> Unit, onDismiss: () -> Unit) {
    val name = cosmeticName(grant.frameId, grant.titleId)
    val newFrame = grant.frameId?.takeIf { !grant.duplicateFrame }
    val newTitle = grant.titleId?.takeIf { !grant.duplicateTitle }
    run {
        Box(Modifier.fillMaxSize().background(A1Palette.Scrim).padding(horizontal = 22.dp, vertical = 24.dp).testTag("lucky_wheel_jackpot"), contentAlignment = Alignment.Center) {
            Column(
                Modifier.widthIn(max = 420.dp).fillMaxWidth().a1Card(radius = 26.dp, depth = 6.dp).clip(RoundedCornerShape(26.dp))
                    .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(Modifier.fillMaxWidth().height(50.dp).background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(A1Palette.Purple1, A1Palette.Purple2)), RoundedCornerShape(12.dp))
                    .border(3.dp, A1Palette.PurpleDeep, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                    Text(localized(TextKey.LuckyWheelJackpotRibbon, "name" to name.uppercase()), style = MaterialTheme.typography.headlineSmall.copy(fontSize = 26.sp),
                        fontWeight = FontWeight.ExtraBold, color = Color.White)
                }
                grant.frameId?.let { frame ->
                    PlayerAvatar(displayName = player.displayName, avatarId = player.avatarId, frameId = frame, size = if (newFrame != null) 148.dp else 120.dp, imageUrl = player.avatarImageUrl)
                }
                if (newFrame != null) Text(localized(TextKey.LuckyWheelNewFrame), style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
                if (newTitle != null) {
                    Text(localized(TextKey.CardEventNewTitle), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
                    Row(
                        Modifier.background(Color(0xFFECE3FF), RoundedCornerShape(14.dp)).border(2.dp, Color(0xFFA98AF0), RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.WorkspacePremium, null, tint = Color(0xFFE09A00), modifier = Modifier.size(18.dp))
                        Text(milestoneTitleName(newTitle), style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.PurpleDeep)
                    }
                }
                if (grant.gems > 0) {
                    Text(localized(TextKey.LuckyWheelOwnedBody, "name" to name, "gems" to grant.gems), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                        fontWeight = FontWeight.SemiBold, color = A1Palette.Ink, textAlign = TextAlign.Center)
                    Text("+${grant.gems} ${localized(TextKey.Gems)}", style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
                }
                Column(Modifier.fillMaxWidth().padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (newFrame != null) {
                        ArcadeActionButton(localized(TextKey.CardEventWearFrame), onClick = { onEquipFrame(newFrame); onDismiss() }, style = ArcadeActionStyle.GOLD, large = true,
                            modifier = Modifier.fillMaxWidth().testTag("lucky_wheel_equip"))
                        ArcadeActionButton(localized(TextKey.LaterSentence), onClick = onDismiss, style = ArcadeActionStyle.OUTLINE, modifier = Modifier.fillMaxWidth())
                    } else {
                        ArcadeActionButton(localized(TextKey.ShopAwesome), onClick = onDismiss, style = ArcadeActionStyle.GOLD, large = true, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@Composable
internal fun wheelErrorText(code: String): String = localized(
    when (code) {
        "LUCKY_WHEEL_NO_FREE_SPIN" -> TextKey.LuckyWheelErrorNoFree
        "LUCKY_WHEEL_NO_AD_SPIN" -> TextKey.LuckyWheelErrorNoAd
        "LUCKY_WHEEL_UNAVAILABLE" -> TextKey.LuckyWheelUnavailable
        else -> TextKey.LuckyWheelErrorGeneric
    }
)
