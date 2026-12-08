package com.hienthai.fastowin.ui.components

import androidx.compose.material.icons.rounded.Info
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.GroupOff
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.state.ImportantNotice
import com.hienthai.fastowin.state.ImportantNoticeKind
import com.hienthai.fastowin.ui.theme.A1Palette
import kotlinx.coroutines.delay

/** Thời gian thông báo nhanh nằm trên màn trước khi tự ẩn (thiết kế "Thông báo nhanh"). */
const val A1_TOAST_DURATION_MILLIS = 2_500L

/**
 * Thông báo nhanh A1: thẻ trắng viền navy nổi ở đầu màn, biểu tượng xanh lá và một dòng chữ, tự ẩn sau
 * [A1_TOAST_DURATION_MILLIS]. Thay cho các dòng chữ "Đã gửi lời mời…", "Đã duyệt…" nằm chen trong trang.
 * [onShown] được gọi khi đã hiện xong để bên giữ trạng thái xoá câu đó (lần sau cùng câu vẫn hiện lại).
 */
@Composable
fun A1ToastHost(message: String?, onShown: (String) -> Unit, isError: Boolean = false) {
    // Toast là cửa sổ riêng: chờ splash mở app tắt rồi mới hiện (và mới bắt đầu đếm giờ).
    if (LocalStartupSplashVisible.current) return
    var current by remember { mutableStateOf<String?>(null) }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(message) {
        if (message.isNullOrBlank()) return@LaunchedEffect
        current = message
        visible = true
        delay(A1_TOAST_DURATION_MILLIS)
        visible = false
        delay(250)
        onShown(message)
    }
    val text = current ?: return
    Popup(alignment = Alignment.TopCenter, properties = PopupProperties(focusable = false)) {
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut()
        ) {
            Row(
                Modifier
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .drawBehind {
                        val r = 18.dp.toPx()
                        drawRoundRect(A1Palette.Line, topLeft = Offset(0f, 5.dp.toPx()), size = size, cornerRadius = CornerRadius(r, r))
                    }
                    .background(Color.White, RoundedCornerShape(18.dp))
                    .border(3.dp, A1Palette.Line, RoundedCornerShape(18.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .testTag("a1_toast"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Báo lỗi nhẹ (vd. "Hai người đã là bạn bè.") dùng cùng thẻ nhưng biểu tượng cảnh báo màu cam.
                Icon(if (isError) Icons.Rounded.Info else Icons.Rounded.CheckCircle, contentDescription = null,
                    tint = if (isError) A1Palette.Yellow3 else A1Palette.Green2, modifier = Modifier.size(28.dp))
                Text(text, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = A1Palette.Ink)
            }
        }
    }
}

/**
 * Popup cho việc quan trọng (thiết kế "Thông báo nhanh & popup quan trọng"): ô icon nhô lên, tiêu đề, câu
 * thông báo từ máy chủ, nút hành động chính (vd. VÀO BANG) và nút phụ.
 */
@Composable
fun ImportantNoticeDialog(notice: ImportantNotice, onPrimary: () -> Unit, onDismiss: () -> Unit) {
    val (icon, tone, title) = when (notice.kind) {
        ImportantNoticeKind.CLAN_JOIN_APPROVED -> Triple(Icons.Rounded.Shield, A1HeroTone.GREEN, localized(TextKey.ClanWelcomeTitle))
        ImportantNoticeKind.CLAN_JOIN_REJECTED -> Triple(Icons.Rounded.GroupOff, A1HeroTone.BLUE, localized(TextKey.ClanJoinRejectedTitle))
        ImportantNoticeKind.TOURNAMENT_CANCELLED -> Triple(Icons.Rounded.EventBusy, A1HeroTone.RED, localized(TextKey.TournamentCancelledTitle))
    }
    ArcadeDialog(
        title = title,
        subtitle = notice.message,
        onDismissRequest = onDismiss,
        heroIcon = icon,
        heroTone = tone,
        modifier = Modifier.testTag("important_notice_dialog")
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (notice.kind == ImportantNoticeKind.CLAN_JOIN_APPROVED) {
                ArcadeActionButton(localized(TextKey.OpenClanAction), onPrimary, style = ArcadeActionStyle.GOLD, large = true,
                    modifier = Modifier.fillMaxWidth().testTag("important_notice_primary"))
                ArcadeActionButton(localized(TextKey.Later), onDismiss, style = ArcadeActionStyle.OUTLINE,
                    modifier = Modifier.fillMaxWidth())
            } else {
                ArcadeActionButton(localized(TextKey.Close), onDismiss, style = ArcadeActionStyle.OUTLINE,
                    modifier = Modifier.fillMaxWidth().testTag("important_notice_close"))
            }
        }
    }
}
