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
            // Phần thưởng có icon như design: đồng Vàng, Gem, sao XP.
            if (rewardGold > 0 || rewardGems > 0 || rewardXp > 0) {
                val rewardStyle = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, lineHeight = 22.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (rewardGold > 0) Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        A1CoinIcon(size = 22.dp)
                        Text("+${com.hienthai.fastowin.ui.screens.groupThousands(rewardGold.toLong())}", style = rewardStyle, color = A1Palette.Ink)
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
