package com.hienthai.fastowin.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.ui.components.A1Tag
import com.hienthai.fastowin.ui.components.A1TagTone
import com.hienthai.fastowin.ui.components.ArcadeActionButton
import com.hienthai.fastowin.ui.components.ArcadeActionStyle
import com.hienthai.fastowin.ui.components.TiaMascot
import com.hienthai.fastowin.ui.components.TiaMood
import com.hienthai.fastowin.ui.components.a1Card
import com.hienthai.fastowin.ui.components.a1TrimTextBox
import com.hienthai.fastowin.ui.components.a1RoundHill
import com.hienthai.fastowin.ui.theme.A1Palette

/**
 * Shown when the service health endpoint cannot be reached. Unlike maintenance,
 * this state remains actionable and lets the player continue with offline practice.
 *
 * Thiết kế A1 "Mất kết nối": trời xám xanh, Tia buồn cạnh ô Wi-Fi gạch, tiêu đề + mô tả,
 * khung gợi ý và hai nút ở đáy (THỬ KẾT NỐI LẠI vàng, LUYỆN TẬP OFFLINE xanh).
 */
@Composable
fun OfflineScreen(
    onRetry: () -> Unit,
    onPractice: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Box(
        modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(0f to Color(0xFF9FB8D6), 0.55f to Color(0xFFC3D5EA), 1f to Color(0xFFE3EDF8)))
            .a1RoundHill(color = Color(0xFF9FCF9A), highlight = Color(0xFFBFE3B8))
            .testTag("offline_screen")
    ) {
        // Mây mờ trôi phía trên (tĩnh).
        Box(Modifier.offset(x = 28.dp, y = 110.dp).size(width = 140.dp, height = 28.dp).background(Color.White.copy(alpha = 0.69f), RoundedCornerShape(40.dp)))
        Box(Modifier.align(Alignment.TopEnd).offset(x = (-36).dp, y = 220.dp).size(width = 100.dp, height = 28.dp).background(Color.White.copy(alpha = 0.69f), RoundedCornerShape(40.dp)))
        StatusScreenLayout(
            badge = { A1Tag(text = localized(TextKey.OfflineBadge), tone = A1TagTone.INK, medium = true, icon = Icons.Rounded.WifiOff) },
            contentTop = 110.dp,
            content = {
                Box(Modifier.clearAndSetSemantics { }) {
                    TiaMascot(TiaMood.SAD, size = 140.dp)
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 34.dp)
                            .size(57.dp)
                            .a1Card(radius = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.WifiOff, contentDescription = null, tint = A1Palette.Muted, modifier = Modifier.size(30.dp))
                    }
                }
                Text(
                    text = localized(TextKey.OfflineTitle),
                    style = MaterialTheme.typography.headlineLarge.copy(fontSize = 34.sp, lineHeight = 37.sp),
                    color = A1Palette.Ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 22.dp).a1TrimTextBox(top = 10.dp, bottom = 8.dp)
                )
                Text(
                    text = localized(TextKey.OfflineDescription),
                    style = MaterialTheme.typography.bodyMedium,
                    color = A1Palette.Ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp)
                )
                Column(
                    Modifier
                        .padding(top = 16.dp)
                        .statusPanel()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusHintRow(Icons.Rounded.Router, A1Palette.Blue2, localized(TextKey.OfflineCheckNetwork))
                    StatusHintRow(Icons.Rounded.Dns, A1Palette.Green2, localized(TextKey.OfflineNotMaintenance))
                }
            },
            actions = {
                ArcadeActionButton(
                    label = localized(TextKey.RetryConnection),
                    onClick = onRetry,
                    icon = Icons.Rounded.Refresh,
                    style = ArcadeActionStyle.GOLD,
                    large = true,
                    modifier = Modifier.fillMaxWidth().testTag("offline_retry")
                )
                onPractice?.let {
                    ArcadeActionButton(
                        label = localized(TextKey.OfflinePractice),
                        onClick = it,
                        icon = Icons.Rounded.SportsEsports,
                        style = ArcadeActionStyle.PRIMARY,
                        modifier = Modifier.fillMaxWidth().testTag("offline_practice")
                    )
                }
            }
        )
    }
}

/**
 * Bố cục chung của màn trạng thái (Mất kết nối, Bảo trì): nhãn ở góc trên trái, nội dung căn giữa
 * bắt đầu từ [contentTop], nút/ghi chú dính đáy (cách đáy 34dp); cuộn được khi màn thấp hoặc chữ lớn.
 */
@Composable
internal fun StatusScreenLayout(
    badge: @Composable () -> Unit,
    contentTop: androidx.compose.ui.unit.Dp,
    content: @Composable () -> Unit,
    actions: @Composable () -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth().widthIn(max = 520.dp).padding(start = 20.dp, end = 20.dp, top = 18.dp)) { badge() }
            Column(
                Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 26.dp)
                    .padding(top = (contentTop - 40.dp).coerceAtLeast(16.dp)),
                horizontalAlignment = Alignment.CenterHorizontally
            ) { content() }
            Box(Modifier.weight(1f).height(24.dp))
            Column(
                Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .padding(start = 22.dp, end = 22.dp, bottom = 34.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) { actions() }
        }
    }
}

/** Một dòng gợi ý trong khung: biểu tượng màu + chữ nhỏ đậm vừa. */
@Composable
internal fun StatusHintRow(icon: ImageVector, tint: Color, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
            fontWeight = FontWeight.SemiBold,
            color = A1Palette.Ink
        )
    }
}

/** Khung ".panel": nền trắng 90%, viền navy 3dp, bo 20dp. */
internal fun Modifier.statusPanel(): Modifier = this
    .background(Color.White.copy(alpha = 0.9f), RoundedCornerShape(20.dp))
    .border(3.dp, A1Palette.Line, RoundedCornerShape(20.dp))
