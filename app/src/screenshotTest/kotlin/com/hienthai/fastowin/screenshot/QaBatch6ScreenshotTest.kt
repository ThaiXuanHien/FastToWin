package com.hienthai.fastowin.screenshot

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.hienthai.fastowin.protocol.ClanJoinRequestSnapshot
import com.hienthai.fastowin.protocol.ProtocolGameMode
import com.hienthai.fastowin.protocol.TournamentInvitationSnapshot
import com.hienthai.fastowin.ui.screens.ClanDonationSheet
import com.hienthai.fastowin.ui.screens.ClanJoinRequestsScreen
import com.hienthai.fastowin.ui.screens.TournamentInvitationDialog
import com.hienthai.fastowin.ui.components.ConnectionRecoveryCard
import com.hienthai.fastowin.ui.components.RecoveryNoticeKind
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp

/** QA đợt 6: bảng Quyên góp, màn Yêu cầu tham gia và popup lời mời giải theo thiết kế A1. */
@PreviewTest
@Preview(name = "vi_phone", widthDp = 375, heightDp = 812)
@Preview(name = "vi_small_large_text", widthDp = 360, heightDp = 900, fontScale = 1.6f)
@Composable
fun clanDonationSheetA1() = ArcadeScreenshotFrame {
    ClanDonationSheet(gold = 12_500, gems = 40, isPending = false, onConfirm = { _, _ -> }, onDismiss = {})
}

@PreviewTest
@Preview(name = "vi_phone", widthDp = 375, heightDp = 812)
@Composable
fun clanJoinRequestsA1() = ArcadeScreenshotFrame {
    ClanJoinRequestsScreen(
        requests = listOf(
            ClanJoinRequestSnapshot("u1", "VyVy", "VYVY01", 1L, rating = 1931, level = 38),
            ClanJoinRequestSnapshot("u2", "Dũng Tia Chớp", "DUNG02", 2L, rating = 1904, level = 33)
        ),
        onBack = {}, onRespond = { _, _ -> }
    )
}

@PreviewTest
@Preview(name = "vi_phone", widthDp = 375, heightDp = 812)
@Preview(name = "vi_small_large_text", widthDp = 360, heightDp = 900, fontScale = 1.6f)
@Composable
fun tournamentInvitationA1() = ArcadeScreenshotFrame {
    TournamentInvitationDialog(
        invitation = TournamentInvitationSnapshot(
            invitationId = "i1", tournamentId = "t1", tournamentName = "Combo Masters", hostPlayerId = "h",
            hostDisplayName = "Khoa", gameMode = ProtocolGameMode.COMBO, maxPlayers = 8,
            expiresAtEpochMillis = 1_900_000_000_000L, entryFee = 500
        ),
        onRespond = {}, onDefer = {}, nowEpochMillis = 1_800_000_000_000L
    )
}

/** Ba trạng thái kết nối (thiết kế A1 bản 2): đang kết nối lại, ngoại tuyến, đã kết nối lại — nằm ở đáy màn. */
@PreviewTest
@Preview(name = "vi_phone", widthDp = 375, heightDp = 812)
@Preview(name = "vi_small_large_text", widthDp = 360, heightDp = 900, fontScale = 1.6f)
@Composable
fun connectionStatusA1() = ArcadeScreenshotFrame {
    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
        androidx.compose.foundation.layout.Column(
            androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.BottomCenter).padding(14.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp)
        ) {
            listOf(RecoveryNoticeKind.CONNECTING, RecoveryNoticeKind.OFFLINE, RecoveryNoticeKind.RESTORED).forEach { kind ->
                ConnectionRecoveryCard(kind, onReconnect = {}, onReload = {}, onDismiss = {}, onPractice = {})
            }
        }
    }
}

/** #221: máy chủ đang đông người — thẻ tím đếm ngược tới lần tự thử lại, nút "Thử ngay". */
@PreviewTest
@Preview(name = "vi_phone", widthDp = 375, heightDp = 812)
@Preview(name = "vi_small_large_text", widthDp = 360, heightDp = 900, fontScale = 1.6f)
@Composable
fun connectionServerBusyA1() = ArcadeScreenshotFrame {
    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
        ConnectionRecoveryCard(
            RecoveryNoticeKind.SERVER_BUSY, onReconnect = {}, onReload = {}, onDismiss = {}, onPractice = null,
            modifier = androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.BottomCenter).padding(14.dp),
            serverBusyRetryAtMillis = 28_000L, nowMillis = 0L
        )
    }
}
