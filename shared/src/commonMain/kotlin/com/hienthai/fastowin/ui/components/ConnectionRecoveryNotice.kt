package com.hienthai.fastowin.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.drawBehind
import com.hienthai.fastowin.ui.theme.A1Palette
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.state.ConnectionStatus
import com.hienthai.fastowin.ui.theme.ArcadePalette
import kotlinx.coroutines.delay

enum class RecoveryNoticeKind { CONNECTING, OFFLINE, RESTORED, UNAVAILABLE, SERVER_BUSY }

/** Whole seconds left until the automatic retry after a full server (#221), never negative. */
internal fun serverBusySecondsLeft(retryAtMillis: Long, nowMillis: Long): Long =
    ((retryAtMillis - nowMillis).coerceAtLeast(0L) + 999L) / 1_000L

/** Pure timing rules, kept separate from Compose so they can be unit tested. */
internal object RecoveryNoticeTiming {
    /** A blip shorter than this never shows anything. */
    const val CONNECTING_AFTER_MILLIS = 2_000L
    /** Still disconnected after this long reads as offline, with the practice shortcut. */
    const val OFFLINE_AFTER_MILLIS = 10_000L
    const val RESTORED_VISIBLE_MILLIS = 2_000L
}

/**
 * The one place the app talks about connectivity outside a match (the match keeps its own
 * blocking reconnect overlay). Non-modal: the screen underneath stays usable with its last data.
 */
@Composable
fun ConnectionRecoveryNotice(
    connectionStatus: ConnectionStatus,
    serviceRecoveryAvailable: Boolean,
    serviceReachable: Boolean?,
    onReconnect: () -> Unit,
    onReload: () -> Unit,
    onDismiss: () -> Unit,
    onPractice: (() -> Unit)?,
    modifier: Modifier = Modifier,
    // #221: set while the server is full; the epoch time of the next automatic retry.
    serverBusyRetryAtMillis: Long? = null
) {
    val disconnected = connectionStatus != ConnectionStatus.CONNECTED || serviceReachable == false
    var kind by remember { mutableStateOf<RecoveryNoticeKind?>(null) }
    var announcedOutage by remember { mutableStateOf(false) }
    LaunchedEffect(disconnected, serviceReachable) {
        if (disconnected) {
            if (serviceReachable == false) {
                kind = RecoveryNoticeKind.OFFLINE; announcedOutage = true; return@LaunchedEffect
            }
            delay(RecoveryNoticeTiming.CONNECTING_AFTER_MILLIS)
            kind = RecoveryNoticeKind.CONNECTING; announcedOutage = true
            delay(RecoveryNoticeTiming.OFFLINE_AFTER_MILLIS - RecoveryNoticeTiming.CONNECTING_AFTER_MILLIS)
            kind = RecoveryNoticeKind.OFFLINE
        } else if (announcedOutage) {
            announcedOutage = false
            kind = RecoveryNoticeKind.RESTORED
            delay(RecoveryNoticeTiming.RESTORED_VISIBLE_MILLIS)
            kind = null
        } else kind = null
    }
    // A full server is not "offline": say so at once, with the countdown, instead of the usual timeline.
    val busy = serverBusyRetryAtMillis != null && connectionStatus != ConnectionStatus.CONNECTED && serviceReachable != false
    val shown = RecoveryNoticeKind.SERVER_BUSY.takeIf { busy } ?: kind ?: RecoveryNoticeKind.UNAVAILABLE.takeIf {
        connectionStatus == ConnectionStatus.CONNECTED && serviceRecoveryAvailable
    } ?: return
    // Trượt lên + hiện dần mỗi khi thẻ xuất hiện.
    val entered = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { entered.animateTo(1f, androidx.compose.animation.core.tween(220)) }
    ConnectionRecoveryCard(shown, onReconnect, onReload, onDismiss, onPractice,
        modifier.graphicsLayer { alpha = entered.value; translationY = (1f - entered.value) * 24.dp.toPx() },
        serverBusyRetryAtMillis = serverBusyRetryAtMillis)
}

/** Thẻ trạng thái kết nối cho một trạng thái cụ thể (dùng cả cho ảnh chụp thiết kế). */
@Composable
fun ConnectionRecoveryCard(
    shown: RecoveryNoticeKind,
    onReconnect: () -> Unit,
    onReload: () -> Unit,
    onDismiss: () -> Unit,
    onPractice: (() -> Unit)?,
    modifier: Modifier = Modifier,
    serverBusyRetryAtMillis: Long? = null,
    nowMillis: Long? = null
) {
    // Thiết kế "Thanh trạng thái kết nối" (A1, bản 2): thẻ trắng nổi ở đáy màn, ngay trên thanh điều hướng;
    // ô icon màu bên trái (vàng = đang kết nối lại, đỏ = ngoại tuyến, xanh lá = đã kết nối lại,
    // xanh dương = dịch vụ có vấn đề), tiêu đề + gợi ý, nút hành động bên phải. Trượt lên khi hiện.
    val (accent, icon) = when (shown) {
        RecoveryNoticeKind.CONNECTING -> A1Palette.Yellow3 to null
        RecoveryNoticeKind.OFFLINE -> A1Palette.Red2 to Icons.Rounded.WifiOff
        RecoveryNoticeKind.RESTORED -> A1Palette.Green2 to Icons.Rounded.Wifi
        RecoveryNoticeKind.UNAVAILABLE -> A1Palette.Blue2 to Icons.Rounded.Info
        // Tím = máy chủ đang đông người (#221).
        RecoveryNoticeKind.SERVER_BUSY -> A1Palette.Purple2 to Icons.Rounded.Groups
    }
    BoxWithConstraints(modifier.widthIn(max = 560.dp).fillMaxWidth()) {
        val narrow = maxWidth < 480.dp // Offline copy plus two actions needs about 480 dp on one line.
        Surface(
            modifier = Modifier.fillMaxWidth()
                .drawBehind {
                    val r = 20.dp.toPx()
                    drawRoundRect(A1Palette.Line, topLeft = androidx.compose.ui.geometry.Offset(0f, 5.dp.toPx()), size = size,
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r))
                }
                .testTag("connection_recovery_notice")
                .semantics { liveRegion = LiveRegionMode.Polite },
            shape = RoundedCornerShape(20.dp),
            color = Color.White,
            contentColor = A1Palette.Ink,
            border = BorderStroke(3.dp, A1Palette.Line)
        ) {
            Column(Modifier.padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(42.dp).background(accent, RoundedCornerShape(13.dp))
                            .border(2.dp, A1Palette.Line, RoundedCornerShape(13.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (icon == null) {
                            // Mũi tên đồng bộ xoay khi đang kết nối lại.
                            val spin = androidx.compose.animation.core.rememberInfiniteTransition(label = "reconnect")
                                .animateFloat(0f, 360f, androidx.compose.animation.core.infiniteRepeatable(
                                    androidx.compose.animation.core.tween(1_200, easing = androidx.compose.animation.core.LinearEasing)), label = "spin")
                            Icon(Icons.Rounded.Sync, contentDescription = null, tint = Color.White,
                                modifier = Modifier.size(24.dp).graphicsLayer { rotationZ = -spin.value })
                        } else {
                            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(localized(when (shown) {
                            RecoveryNoticeKind.CONNECTING -> TextKey.RecoveryConnecting
                            RecoveryNoticeKind.OFFLINE -> TextKey.RecoveryOffline
                            RecoveryNoticeKind.RESTORED -> TextKey.RecoveryRestored
                            RecoveryNoticeKind.UNAVAILABLE -> TextKey.RecoveryUnavailable
                            RecoveryNoticeKind.SERVER_BUSY -> TextKey.ServerBusyTitle
                        }), style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
                        val busySeconds = if (shown == RecoveryNoticeKind.SERVER_BUSY && serverBusyRetryAtMillis != null) {
                            val now = rememberClockMillis(serverClock = null, nowMillis = nowMillis, deadlineMillis = serverBusyRetryAtMillis)
                            serverBusySecondsLeft(serverBusyRetryAtMillis, now)
                        } else 0L
                        when (shown) {
                            RecoveryNoticeKind.OFFLINE -> localized(TextKey.RecoveryOfflineHint)
                            RecoveryNoticeKind.CONNECTING -> localized(TextKey.RecoveryConnectingHint)
                            RecoveryNoticeKind.SERVER_BUSY ->
                                if (busySeconds > 0) localized(TextKey.ServerBusyRetryIn, "seconds" to busySeconds) else localized(TextKey.ServerBusy)
                            else -> null
                        }?.let { hint ->
                            Text(hint, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                                fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
                        }
                    }
                    // Wide screens keep every action on one line; a narrow phone moves offline actions
                    // to their own row so the message is never squeezed.
                    if (!narrow || shown != RecoveryNoticeKind.OFFLINE) {
                        NoticeActions(shown, accent, onReconnect, onReload, onDismiss, onPractice.takeIf { !narrow })
                    }
                }
                if (narrow && shown == RecoveryNoticeKind.OFFLINE) {
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                        NoticeActions(shown, accent, onReconnect, onReload, onDismiss, onPractice)
                    }
                }
            }
        }
    }
}

@Composable
private fun NoticeActions(
    shown: RecoveryNoticeKind,
    accent: Color,
    onReconnect: () -> Unit,
    onReload: () -> Unit,
    onDismiss: () -> Unit,
    onPractice: (() -> Unit)?
) {
    when (shown) {
        RecoveryNoticeKind.RESTORED -> Unit
        RecoveryNoticeKind.CONNECTING, RecoveryNoticeKind.OFFLINE -> Row(verticalAlignment = Alignment.CenterVertically) {
            onPractice?.takeIf { shown == RecoveryNoticeKind.OFFLINE }?.let { practice ->
                TextButton(onClick = practice, modifier = Modifier.heightIn(min = 48.dp).testTag("connection_recovery_practice")) {
                    Text(localized(TextKey.RecoveryPractice), color = A1Palette.Blue2, fontWeight = FontWeight.Bold)
                }
            }
            ArcadeActionButton(localized(TextKey.Retry), onReconnect, style = ArcadeActionStyle.OUTLINE, compact = true,
                modifier = Modifier.width(IntrinsicSize.Max).testTag("connection_recovery_action"))
        }
        RecoveryNoticeKind.SERVER_BUSY ->
            ArcadeActionButton(localized(TextKey.ServerBusyRetryNow), onReconnect, style = ArcadeActionStyle.OUTLINE, compact = true,
                modifier = Modifier.width(IntrinsicSize.Max).testTag("connection_recovery_action"))
        RecoveryNoticeKind.UNAVAILABLE -> Row(verticalAlignment = Alignment.CenterVertically) {
            ArcadeActionButton(localized(TextKey.RecoveryReload), onReload, style = ArcadeActionStyle.OUTLINE, compact = true,
                modifier = Modifier.width(IntrinsicSize.Max).testTag("connection_recovery_action"))
            IconButton(onClick = onDismiss, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .testTag("connection_recovery_dismiss")) {
                Icon(Icons.Rounded.Close, contentDescription = localized(TextKey.Close), tint = A1Palette.Ink)
            }
        }
    }
}
