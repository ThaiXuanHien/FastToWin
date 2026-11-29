package com.hienthai.fastowin.ui.screens

import com.hienthai.fastowin.ui.components.a1ShadowOffset
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.WatchLater
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hienthai.fastowin.data.network.maintenanceBangkokTime
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.platform.epochMillis
import com.hienthai.fastowin.ui.components.A1SkyBackdrop
import com.hienthai.fastowin.ui.components.A1Tag
import com.hienthai.fastowin.ui.components.A1TagTone
import com.hienthai.fastowin.ui.components.SystemBackHandler
import com.hienthai.fastowin.ui.components.TiaMascot
import com.hienthai.fastowin.ui.components.TiaMood
import com.hienthai.fastowin.ui.components.a1Card
import com.hienthai.fastowin.ui.components.a1TrimTextBox
import com.hienthai.fastowin.ui.components.a1StandHills
import com.hienthai.fastowin.ui.components.drawLightRays
import com.hienthai.fastowin.ui.theme.A1Palette
import kotlinx.coroutines.delay

/**
 * Full-screen lock shown only after the server explicitly reports planned
 * maintenance. Connection failures are not a maintenance signal.
 *
 * Thiết kế A1 "Bảo trì": nhãn vàng ĐANG BẢO TRÌ, Tia giữa hai bánh răng, tiêu đề + mô tả,
 * thẻ "Dự kiến mở lại" (khi máy chủ báo giờ) và ghi chú trắng ở đáy.
 */
@Composable
fun MaintenanceScreen(
    message: String? = null,
    modifier: Modifier = Modifier,
    expectedEndEpochMillis: Long? = null,
    statusReachable: Boolean = true,
    /** Đồng hồ cho phần "còn x phút" (ảnh chụp test truyền giá trị cố định). */
    nowEpochMillis: (() -> Long)? = null
) {
    SystemBackHandler(enabled = true, onBack = {})

    A1SkyBackdrop(modifier.fillMaxSize().testTag("maintenance_screen"), showHills = false) {
        Box(
            Modifier
                .fillMaxSize()
                .a1StandHills()
                .drawBehind { drawLightRays(Offset(size.width / 2f, 250.dp.toPx()), 320.dp.toPx()) }
        )
        StatusScreenLayout(
            badge = { A1Tag(text = localized(TextKey.MaintenanceBadge), tone = A1TagTone.YELLOW, medium = true, icon = Icons.Rounded.Construction) },
            contentTop = 120.dp,
            content = {
                MaintenanceIllustration()
                Text(
                    text = localized(TextKey.MaintenanceTitle),
                    style = MaterialTheme.typography.headlineLarge.copy(fontSize = 34.sp, lineHeight = 37.sp),
                    color = A1Palette.Ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 16.dp).a1TrimTextBox(top = 10.dp, bottom = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }
                )
                val body = message?.takeIf { it.isNotBlank() } ?: localized(TextKey.MaintenanceDefaultMessage)
                Text(
                    text = "$body ${localized(TextKey.MaintenanceNoAction)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = A1Palette.Ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp)
                )
                expectedEndEpochMillis?.let { end -> ReopenCard(end, nowEpochMillis ?: ::epochMillis) }
                if (!statusReachable) {
                    Text(
                        localized(TextKey.MaintenanceRecheckUnavailable),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = A1Palette.YellowDeep,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
            },
            actions = {
                Text(
                    localized(TextKey.MaintenanceAutoResume),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.5.sp,
                        shadow = Shadow(A1Palette.GreenDeep, a1ShadowOffset(2.dp), 0f)
                    ),
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
            }
        )
    }
}

/** Tia (vui) với bánh răng vàng lớn và bánh răng tím nhỏ quay chậm. */
@Composable
private fun MaintenanceIllustration() {
    val spin = rememberInfiniteTransition(label = "maintenance_gears")
    val angle by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(6_000, easing = LinearEasing), RepeatMode.Restart), label = "gear")
    Box(Modifier.size(width = 170.dp, height = 150.dp).clearAndSetSemantics { }) {
        TiaMascot(TiaMood.HAPPY, size = 120.dp, modifier = Modifier.offset(x = 25.dp, y = 12.dp))
        Gear(58.dp, A1Palette.Yellow2, Color(0xFF7A3D00), Modifier.align(Alignment.TopEnd).graphicsLayer { rotationZ = angle })
        Gear(40.dp, A1Palette.Purple2, A1Palette.PurpleDeep, Modifier.align(Alignment.BottomStart).graphicsLayer { rotationZ = -angle * 1.5f })
    }
}

/** Bánh răng có viền: vẽ biểu tượng màu viền lớn hơn một chút rồi biểu tượng màu chính lên trên. */
@Composable
private fun Gear(size: Dp, fill: Color, edge: Color, modifier: Modifier) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.Settings, contentDescription = null, tint = edge, modifier = Modifier.size(size))
        Icon(Icons.Rounded.Settings, contentDescription = null, tint = fill, modifier = Modifier.size(size - 6.dp))
    }
}

/** Thẻ nhẹ: ô đồng hồ vàng + "Dự kiến mở lại" / "21:30 · còn 25 phút" (giờ Việt Nam). */
@Composable
private fun ReopenCard(endEpochMillis: Long, clock: () -> Long) {
    val now by produceState(clock(), endEpochMillis) {
        while (true) {
            delay(30_000)
            value = clock()
        }
    }
    val time = maintenanceBangkokTime(endEpochMillis).takeLast(5)
    val minutesLeft = ((endEpochMillis - now + 59_999) / 60_000).toInt()
    Row(
        Modifier
            .padding(top = 18.dp)
            .a1Card(radius = 18.dp, depth = 3.dp)
            .padding(horizontal = 18.dp, vertical = 12.dp)
            .testTag("maintenance_reopen"),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StatusIconTile(Icons.Rounded.WatchLater, A1Palette.Yellow2, Color(0xFF6A3300))
        Column {
            Text(
                localized(TextKey.MaintenanceReopenLabel),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                fontWeight = FontWeight.Bold,
                color = A1Palette.Muted
            )
            Text(
                text = if (minutesLeft > 0) localized(TextKey.MaintenanceReopenValue, "time" to time, "minutes" to minutesLeft) else time,
                style = MaterialTheme.typography.headlineSmall,
                color = A1Palette.Ink
            )
        }
    }
}

/** Ô biểu tượng 40dp bo 12dp viền navy 2dp (".ico"). */
@Composable
internal fun StatusIconTile(icon: ImageVector, background: Color, tint: Color) {
    Box(
        Modifier
            .size(40.dp)
            .background(background, RoundedCornerShape(12.dp))
            .border(2.dp, A1Palette.Line, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
    }
}
