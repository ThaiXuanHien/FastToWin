package com.hienthai.fastowin.ui.components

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

internal enum class RecoveryNoticeKind { CONNECTING, OFFLINE, RESTORED, UNAVAILABLE }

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
    modifier: Modifier = Modifier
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
    val shown = kind ?: RecoveryNoticeKind.UNAVAILABLE.takeIf {
        connectionStatus == ConnectionStatus.CONNECTED && serviceRecoveryAvailable
    } ?: return

    // Thiết kế "Thanh trạng thái kết nối" (A1): thẻ sáng viền navy có đế; vàng = đang kết nối lại,
    // đỏ nhạt = ngoại tuyến, xanh lá = đã kết nối lại, xanh dương = bản mới / dịch vụ có vấn đề.
    val (container, accent, icon) = when (shown) {
        RecoveryNoticeKind.CONNECTING -> Triple(Color(0xFFFFF8DD), A1Palette.Yellow3, null)
        RecoveryNoticeKind.OFFLINE -> Triple(Color(0xFFFFF0F0), A1Palette.Red2, Icons.Rounded.WifiOff)
        RecoveryNoticeKind.RESTORED -> Triple(Color(0xFFEAFFDF), A1Palette.Green2, Icons.Rounded.Wifi)
        RecoveryNoticeKind.UNAVAILABLE -> Triple(Color(0xFFEEF5FF), A1Palette.Blue2, Icons.Rounded.Info)
    }
    BoxWithConstraints(modifier.widthIn(max = 560.dp).fillMaxWidth()) {
        val narrow = maxWidth < 480.dp // Offline copy plus two actions needs about 480 dp on one line.
        Surface(
            modifier = Modifier.fillMaxWidth()
                .drawBehind {
                    val r = 16.dp.toPx()
                    drawRoundRect(A1Palette.Line, topLeft = androidx.compose.ui.geometry.Offset(0f, 4.dp.toPx()), size = size,
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r))
                }
                .testTag("connection_recovery_notice")
                .semantics { liveRegion = LiveRegionMode.Polite },
            shape = RoundedCornerShape(16.dp),
            color = container,
            contentColor = A1Palette.Ink,
            border = BorderStroke(3.dp, A1Palette.Line)
        ) {
            Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (icon == null) {
                        // Mũi tên đồng bộ xoay (thiết kế "Đang kết nối lại…") thay cho vòng tròn tải.
                        val spin = androidx.compose.animation.core.rememberInfiniteTransition(label = "reconnect")
                            .animateFloat(0f, 360f, androidx.compose.animation.core.infiniteRepeatable(
                                androidx.compose.animation.core.tween(1_200, easing = androidx.compose.animation.core.LinearEasing)), label = "spin")
                        Icon(Icons.Rounded.Sync, contentDescription = null, tint = accent,
                            modifier = Modifier.size(26.dp).graphicsLayer { rotationZ = -spin.value })
                    } else {
                        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(26.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(localized(when (shown) {
                            RecoveryNoticeKind.CONNECTING -> TextKey.RecoveryConnecting
                            RecoveryNoticeKind.OFFLINE -> TextKey.RecoveryOffline
                            RecoveryNoticeKind.RESTORED -> TextKey.RecoveryRestored
                            RecoveryNoticeKind.UNAVAILABLE -> TextKey.RecoveryUnavailable
                        }), style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp), fontWeight = FontWeight.ExtraBold, color = A1Palette.Ink)
                        when (shown) {
                            RecoveryNoticeKind.OFFLINE -> TextKey.RecoveryOfflineHint
                            RecoveryNoticeKind.CONNECTING -> TextKey.RecoveryConnectingHint
                            else -> null
                        }?.let { hint ->
                            Text(localized(hint), style = MaterialTheme.typography.bodySmall, color = A1Palette.Muted)
                        }
                    }
                    // Wide screens keep every action on one line; a narrow phone moves offline actions
                    // to their own row so the message is never squeezed.
                    if (!narrow || shown != RecoveryNoticeKind.OFFLINE) {
                        NoticeActions(shown, accent, onReconnect, onReload, onDismiss, onPractice.takeIf { !narrow })
                    }
                }
                if (narrow && shown == RecoveryNoticeKind.OFFLINE) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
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
