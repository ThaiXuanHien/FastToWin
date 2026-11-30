package com.hienthai.fastowin.screenshot

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.ProvideLocalization
import com.hienthai.fastowin.protocol.ProtocolGameMode
import com.hienthai.fastowin.protocol.PublicTournamentSummary
import com.hienthai.fastowin.protocol.TournamentHubSnapshot
import com.hienthai.fastowin.protocol.TournamentMatchPhase
import com.hienthai.fastowin.protocol.TournamentMatchSnapshot
import com.hienthai.fastowin.protocol.TournamentPhase
import com.hienthai.fastowin.protocol.TournamentPlayerSnapshot
import com.hienthai.fastowin.protocol.TournamentScheduleSnapshot
import com.hienthai.fastowin.protocol.TournamentSnapshot
import com.hienthai.fastowin.state.ConnectionStatus
import com.hienthai.fastowin.state.GameState
import com.hienthai.fastowin.state.PlayerState
import com.hienthai.fastowin.ui.components.A1SkyBackdrop
import com.hienthai.fastowin.ui.screens.TournamentScreen
import com.hienthai.fastowin.ui.theme.FastToWinTheme

private const val T_NOW = 1_800_000_000_000L
private const val T_HOUR = 3_600_000L

/** Dữ liệu giống bảng thiết kế "Giải đấu". */
private fun designPublic() = listOf(
    PublicTournamentSummary("sys", "Giải Tốc Độ Tối Nay", "system", "Fast To Win", ProtocolGameMode.ORDER, 12, 16, 0, 8_000, T_NOW,
        schedule = TournamentScheduleSnapshot(T_NOW + 3 * T_HOUR, "Asia/Ho_Chi_Minh", T_NOW + 2 * T_HOUR, T_NOW + 2 * T_HOUR)),
    PublicTournamentSummary("t1", "Cúp Lớp 12A", "lan", "Lan", ProtocolGameMode.SPEED_UP, 5, 8, 0, 1_000, T_NOW),
    PublicTournamentSummary("t2", "Combo Masters", "khoa", "Khoa", ProtocolGameMode.COMBO, 7, 8, 500, 3_500, T_NOW)
)

private val designPlayers = listOf("HienTX", "Vy", "Khoa", "Bảo", "Lan", "Dũng", "Minh", "Tú").mapIndexed { i, name ->
    TournamentPlayerSnapshot(if (i == 0) "player-1" else "p$i", name, isHost = i == 2, isOnline = true)
}

private fun designRunning(finished: Boolean = false): TournamentSnapshot {
    val ids = designPlayers.map { it.playerId }
    val r1 = listOf(0 to 1, 2 to 3, 4 to 5, 6 to 7).mapIndexed { pos, (a, b) ->
        val winner = if (pos == 0 || pos == 3) ids[a] else ids[b]
        val (scoreA, scoreB) = listOf(380 to 240, 310 to 330, 290 to 300, 400 to 200)[pos]
        TournamentMatchSnapshot("r1-$pos", 1, pos, ids[a], ids[b], winner, phase = TournamentMatchPhase.FINISHED,
            playerOneScore = scoreA, playerTwoScore = scoreB)
    }
    val r2 = listOf(
        TournamentMatchSnapshot("r2-0", 2, 0, ids[0], ids[3], if (finished) ids[0] else null, phase = if (finished) TournamentMatchPhase.FINISHED else TournamentMatchPhase.PENDING),
        TournamentMatchSnapshot("r2-1", 2, 1, ids[5], ids[6], if (finished) ids[6] else null, phase = if (finished) TournamentMatchPhase.FINISHED else TournamentMatchPhase.PLAYING)
    )
    val r3 = TournamentMatchSnapshot("r3-0", 3, 0, if (finished) ids[0] else null, if (finished) ids[6] else null,
        if (finished) ids[0] else null, phase = if (finished) TournamentMatchPhase.FINISHED else TournamentMatchPhase.PENDING)
    return TournamentSnapshot(
        "t2", "Combo Masters", "p2", ProtocolGameMode.COMBO,
        if (finished) TournamentPhase.FINISHED else TournamentPhase.RUNNING,
        maxPlayers = 8, entryFee = 500, prizePool = 4_000, players = designPlayers, matches = r1 + r2 + r3,
        championPlayerId = if (finished) ids[0] else null, createdAtEpochMillis = T_NOW
    )
}

@Composable
private fun TournamentFrame(state: GameState) {
    ProvideLocalization(AppLanguage.VIETNAMESE) {
        FastToWinTheme {
            A1SkyBackdrop(Modifier.fillMaxSize(), showHills = false) {
                TournamentScreen(
                    state = state,
                    onBack = {}, onCreate = { _, _, _, _, _ -> }, onInvite = {}, onRespondInvitation = { _, _ -> },
                    onStart = {}, onLeave = {}, onOpenFriendProfile = {}, nowEpochMillis = T_NOW
                )
            }
        }
    }
}

private fun baseState() = GameState(
    player = PlayerState("HienTX", id = "player-1"),
    profile = ArcadeScreenshotFixtures.profile(),
    connectionStatus = ConnectionStatus.CONNECTED
)

@PreviewTest
@Preview(name = "design_390", widthDp = 390, heightDp = 844)
@Preview(name = "small_large_text", widthDp = 360, heightDp = 740, fontScale = 1.6f)
@Composable
fun tournamentListA1() = TournamentFrame(baseState().copy(publicTournaments = designPublic()))

@PreviewTest
@Preview(name = "design_390", widthDp = 390, heightDp = 1100)
@Composable
fun tournamentRunningA1() = TournamentFrame(baseState().copy(tournamentHub = TournamentHubSnapshot(activeTournament = designRunning())))

@PreviewTest
@Preview(name = "design_390", widthDp = 390, heightDp = 1100)
@Composable
fun tournamentFinishedA1() = TournamentFrame(baseState().copy(tournamentHub = TournamentHubSnapshot(activeTournament = designRunning(finished = true))))

/** Màn "Kết quả giải" (VÔ ĐỊCH!) hiện khi server trao giải thưởng giải đấu. */
@PreviewTest
@Preview(name = "design_390", widthDp = 390, heightDp = 844)
@Preview(name = "small_large_text", widthDp = 360, heightDp = 740, fontScale = 1.6f)
@Composable
fun tournamentChampionA1() {
    ProvideLocalization(AppLanguage.VIETNAMESE) {
        FastToWinTheme {
            com.hienthai.fastowin.ui.screens.TournamentChampionScreen(
                tournamentName = "Combo Masters", rank = 1, maxPlayers = 8, prize = 3_500, onClaim = {}
            )
        }
    }
}

/** Thiết kế "Giải đang diễn ra": bán kết HienTX – Bảo chờ SẴN SÀNG (còn 0:45, Bảo đã sẵn sàng ở biến thể thứ hai). */
private fun designReady(opponentReady: Boolean, meReady: Boolean = false): TournamentSnapshot = designRunning().let { running ->
    running.copy(matches = running.matches.map {
        if (it.matchId == "r2-0") it.copy(readyDeadlineEpochMillis = T_NOW + 45_000,
            readyPlayerIds = listOfNotNull("p3".takeIf { opponentReady }, "player-1".takeIf { meReady })) else it
    })
}

@PreviewTest
@Preview(name = "design_390", widthDp = 390, heightDp = 1100)
@Preview(name = "small_large_text", widthDp = 360, heightDp = 1400, fontScale = 1.6f)
@Composable
fun tournamentReadyA1() = TournamentFrame(baseState().copy(tournamentHub = TournamentHubSnapshot(activeTournament = designReady(opponentReady = true))))

@PreviewTest
@Preview(name = "design_390", widthDp = 390, heightDp = 1100)
@Composable
fun tournamentReadyDoneA1() = TournamentFrame(baseState().copy(tournamentHub = TournamentHubSnapshot(activeTournament = designReady(opponentReady = false, meReady = true))))

@PreviewTest
@Preview(name = "design_390", widthDp = 390, heightDp = 844)
@Composable
fun tournamentReadyPromptA1() {
    ProvideLocalization(AppLanguage.VIETNAMESE) {
        FastToWinTheme {
            A1SkyBackdrop(Modifier.fillMaxSize(), showHills = true) {
                com.hienthai.fastowin.ui.screens.TournamentReadyPromptDialog(
                    opponentName = "Bảo", deadlineEpochMillis = T_NOW + 45_000,
                    serverClock = com.hienthai.fastowin.state.ServerClock(T_NOW),
                    onReady = {}, onViewBracket = {}, onDismiss = {}, nowEpochMillis = T_NOW
                )
            }
        }
    }
}
