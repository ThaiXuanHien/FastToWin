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
