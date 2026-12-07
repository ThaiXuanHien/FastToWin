package com.hienthai.fastowin.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.ui.theme.A1Palette

const val GOD_OF_WEALTH_ACHIEVEMENT = "GOLD_EARNED_100000"
const val GOD_OF_WEALTH_FRAME = "frame_god_of_wealth"
const val GOD_OF_WEALTH_TITLE = "title_god_of_wealth"

/**
 * Hộp thoại mở khoá "Thần Tài" (#193): avatar đeo khung mới nhô lên mép trên, danh hiệu + khung,
 * phần thưởng, "ĐEO NGAY" gắn cả khung và danh hiệu, "Để sau" chỉ đóng.
 */
@Composable
fun GodOfWealthUnlockDialog(
    displayName: String,
    avatarId: String?,
    userId: String?,
    rewardGold: Int,
    rewardGems: Int,
    rewardXp: Int,
    onWearNow: () -> Unit,
    onLater: () -> Unit
) {
    ArcadeDialog(
        title = "",
        onDismissRequest = onLater,
        // Thẻ hẹp hơn hộp thoại thường: lề 24dp như design.
        modifier = Modifier.padding(horizontal = 14.dp).testTag("god_of_wealth_dialog"),
        heroContent = {
            // Như design: mũ ông Thần Tài cao hơn mép trên thẻ ~93dp, tiêu đề "MỞ KHOÁ" cách ruy băng ~13dp
            // (ảnh khung có lề trong suốt dưới ruy băng nên avatar tràn xuống dưới vùng hero).
            Box(
                Modifier.size(width = 240.dp, height = 240.dp)
                    .drawBehind { drawGoldRays(Offset(size.width / 2, 130.dp.toPx()), 240.dp.toPx() * 0.62f) },
                contentAlignment = Alignment.TopCenter
            ) {
                Box(Modifier.wrapContentSize(Alignment.TopCenter, unbounded = true).padding(top = 19.dp)) {
                    PlayerAvatar(displayName, avatarId, userId, frameId = GOD_OF_WEALTH_FRAME, size = 222.dp)
                }
            }
        },
        heroOverlap = 110.dp
    ) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GoldRibbon(localized(TextKey.GodOfWealthUnlockedTitle))
            Text(
                localized(TextKey.GodOfWealthUnlockedBody),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                color = A1Palette.Ink,
                textAlign = TextAlign.Center
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                GodOfWealthTitleChip(localized(TextKey.TitleGodOfWealthName), large = true)
                A1Tag(localized(TextKey.GodOfWealthFrameChip), A1TagTone.YELLOW, icon = Icons.Rounded.AccountCircle, medium = true)
            }
            GodOfWealthRewardRow(rewardGold, rewardGems, rewardXp)
            ArcadeActionButton(
                label = localized(TextKey.WearNowCaps),
                onClick = onWearNow,
                style = ArcadeActionStyle.GOLD,
                modifier = Modifier.fillMaxWidth().testTag("god_of_wealth_wear")
            )
            ArcadeActionButton(
                label = localized(TextKey.LaterSentence),
                onClick = onLater,
                style = ArcadeActionStyle.OUTLINE,
                modifier = Modifier.fillMaxWidth().testTag("god_of_wealth_later")
            )
        }
    }
}

/** Ruy băng vàng ("MỞ KHOÁ THẦN TÀI!") theo kiểu ".ribbon" của thiết kế A1, nền vàng viền nâu. */
@Composable
private fun GoldRibbon(text: String) {
    Box(
        Modifier.fillMaxWidth().heightIn(min = 50.dp).padding(bottom = 5.dp)
            .drawBehind { drawRoundRect(A1Palette.YellowDeep, topLeft = Offset(0f, 5.dp.toPx()), size = size, cornerRadius = CornerRadius(12.dp.toPx())) }
            .background(Brush.verticalGradient(listOf(A1Palette.Yellow1, A1Palette.Yellow3)), RoundedCornerShape(12.dp))
            .border(3.dp, A1Palette.YellowDeep, RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = MaterialTheme.typography.displayMedium.copy(fontSize = 24.sp, lineHeight = 30.sp,
                shadow = Shadow(A1Palette.YellowDeep, a1ShadowOffset(2.dp), 0f)),
            color = Color.White, textAlign = TextAlign.Center, maxLines = 1,
            modifier = Modifier.semantics { heading() }
        )
    }
}

/** Tia sáng vàng nhạt sau avatar (".dialog .rays", #fff5b0): tia trắng sẽ chìm trên thẻ trắng. */
private fun DrawScope.drawGoldRays(center: Offset, radius: Float) {
    val brush = Brush.radialGradient(0f to Color(0xB3FFF1A8), 0.5f to Color(0x66FFF5B0), 1f to Color.Transparent, center = center, radius = radius)
    for (i in 0 until 36 step 2) {
        val a0 = i * 10.0 * PI / 180
        val a1 = (i + 1) * 10.0 * PI / 180
        val path = Path().apply {
            moveTo(center.x, center.y)
            lineTo(center.x + radius * cos(a0).toFloat(), center.y + radius * sin(a0).toFloat())
            lineTo(center.x + radius * cos(a1).toFloat(), center.y + radius * sin(a1).toFloat())
            close()
        }
        drawPath(path, brush)
    }
}

/**
 * Chip danh hiệu "Thần Tài" (#193, design .titlechip): nền vàng chuyển, viền và đế nâu, chữ đỏ nâu, nổi bật hơn
 * chip danh hiệu thường.
 */
@Composable
fun GodOfWealthTitleChip(
    text: String,
    modifier: Modifier = Modifier,
    large: Boolean = false,
    maxLines: Int = 1,
    overflow: androidx.compose.ui.text.style.TextOverflow = androidx.compose.ui.text.style.TextOverflow.Clip
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier
            .padding(bottom = 2.dp)
            .drawBehind { drawRoundRect(TitleChipEdge, topLeft = Offset(0f, 2.dp.toPx()), size = size, cornerRadius = CornerRadius(12.dp.toPx())) }
            .background(Brush.verticalGradient(listOf(Color(0xFFFFF3A6), Color(0xFFFFC928))), shape)
            .border(2.dp, TitleChipEdge, shape)
            .padding(horizontal = 12.dp, vertical = if (large) 4.dp else 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        androidx.compose.material3.Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = TitleChipInk, modifier = Modifier.size(if (large) 17.dp else 16.dp))
        Text(
            text,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp, lineHeight = 18.sp),
            fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
            color = TitleChipInk,
            maxLines = maxLines,
            overflow = overflow
        )
    }
}

private val TitleChipEdge = Color(0xFFB36B00)
private val TitleChipInk = Color(0xFF7A1A00)

/** Phần thưởng có icon như design: đồng Vàng, Gem, sao XP (hộp thoại mở khoá và chi tiết thành tựu). */
@Composable
fun GodOfWealthRewardRow(rewardGold: Int, rewardGems: Int, rewardXp: Int, modifier: Modifier = Modifier) {
    if (rewardGold <= 0 && rewardGems <= 0 && rewardXp <= 0) return
    val rewardStyle = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, lineHeight = 22.sp)
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
        if (rewardGold > 0) Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            A1CoinIcon(size = 22.dp)
            Text("+${com.hienthai.fastowin.ui.format.fullNumber(rewardGold.toLong())}", style = rewardStyle, color = A1Palette.Ink)
        }
        if (rewardGems > 0) Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            A1GemIcon(size = 21.dp)
            Text("+$rewardGems", style = rewardStyle, color = A1Palette.Ink)
        }
        if (rewardXp > 0) Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Icon(Icons.Rounded.Star, contentDescription = null, tint = A1Palette.Blue2, modifier = Modifier.size(22.dp))
            Text("+" + localized(TextKey.GiftXpReward, "count" to rewardXp), style = rewardStyle, color = A1Palette.Ink)
        }
    }
}

/**
 * Biểu tượng thành tựu Thần Tài (design ThanTai ô 2): ô đỏ viền navy, quầng sáng vàng, thỏi vàng, hai ngôi sao.
 * Vẽ theo SVG viewBox 64.
 */
@Composable
fun GodOfWealthIngotBadge(modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 56.dp) {
    androidx.compose.foundation.Canvas(modifier.size(size)) {
        val u = this.size.minDimension / 64f
        fun p(x: Float, y: Float) = Offset(x * u, y * u)
        val navy = Color(0xFF1C4F86)
        // Ô đỏ bo 17, viền navy 3.
        drawRoundRect(
            Brush.verticalGradient(0f to Color(0xFFFF8A7A), 0.55f to Color(0xFFFF4F5A), 1f to Color(0xFFD42A38), startY = 3 * u, endY = 61 * u),
            topLeft = p(3f, 3f), size = androidx.compose.ui.geometry.Size(58 * u, 58 * u), cornerRadius = CornerRadius(17 * u)
        )
        drawRoundRect(navy, topLeft = p(3f, 3f), size = androidx.compose.ui.geometry.Size(58 * u, 58 * u), cornerRadius = CornerRadius(17 * u),
            style = androidx.compose.ui.graphics.drawscope.Stroke(3 * u))
        // Quầng sáng.
        drawCircle(Brush.radialGradient(0f to Color(0xFFFFF5B0), 0.6f to Color(0x8CFFE066), 1f to Color(0x00FFE066), center = p(32f, 30f), radius = 22 * u),
            radius = 22 * u, center = p(32f, 30f))
        // Thỏi vàng: toạ độ SVG nhân 0.5 rồi dời (32, 38).
        fun q(x: Float, y: Float) = p(32f + x * 0.5f, 38f + y * 0.5f)
        val gold = Brush.linearGradient(0f to Color(0xFFFFF6C2), 0.45f to Color(0xFFFFC928), 1f to Color(0xFFD98A00), start = q(-44f, -36f), end = q(44f, 24f))
        val top = Path().apply {
            moveTo(q(-22f, -6f).x, q(-22f, -6f).y)
            quadraticTo(q(-20f, -36f).x, q(-20f, -36f).y, q(0f, -36f).x, q(0f, -36f).y)
            quadraticTo(q(20f, -36f).x, q(20f, -36f).y, q(22f, -6f).x, q(22f, -6f).y)
            close()
        }
        val stroke = { w: Float -> androidx.compose.ui.graphics.drawscope.Stroke(w * 0.5f * u, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round) }
        drawPath(top, gold); drawPath(top, navy, style = stroke(4.5f))
        val shine1 = Path().apply { moveTo(q(-12f, -14f).x, q(-12f, -14f).y); quadraticTo(q(-10f, -28f).x, q(-10f, -28f).y, q(-2f, -30f).x, q(-2f, -30f).y) }
        drawPath(shine1, Color.White.copy(alpha = 0.75f), style = stroke(4f))
        val body = Path().apply {
            val pts = listOf(
                listOf(-50f, -24f, -30f, -22f), listOf(-20f, -8f, 0f, -9f), listOf(20f, -8f, 30f, -22f),
                listOf(50f, -24f, 44f, -6f), listOf(40f, 22f, 0f, 24f), listOf(-40f, 22f, -44f, -6f)
            )
            moveTo(q(-44f, -6f).x, q(-44f, -6f).y)
            pts.forEach { (cx, cy, x, y) -> quadraticTo(q(cx, cy).x, q(cx, cy).y, q(x, y).x, q(x, y).y) }
            close()
        }
        drawPath(body, gold); drawPath(body, navy, style = stroke(5f))
        val rim = Path().apply { moveTo(q(-34f, 2f).x, q(-34f, 2f).y); quadraticTo(q(0f, 12f).x, q(0f, 12f).y, q(34f, 2f).x, q(34f, 2f).y) }
        drawPath(rim, Color(0xFFC98700), style = stroke(3.5f))
        val shine2 = Path().apply { moveTo(q(-38f, -12f).x, q(-38f, -12f).y); quadraticTo(q(-36f, -18f).x, q(-36f, -18f).y, q(-31f, -17f).x, q(-31f, -17f).y) }
        drawPath(shine2, Color.White.copy(alpha = 0.8f), style = stroke(3.5f))
        // Hai ngôi sao trắng.
        fun star(cx: Float, cy: Float, r: Float) {
            val path = Path()
            for (i in 0 until 10) {
                val rr = if (i % 2 == 0) r else r * 0.4f
                val a = -PI / 2 + i * PI / 5
                val pt = p(cx + rr * cos(a).toFloat(), cy + rr * sin(a).toFloat())
                if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
            }
            path.close(); drawPath(path, Color.White)
        }
        star(14f, 16f, 4.5f); star(50f, 20f, 3.5f)
    }
}
