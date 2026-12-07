package com.hienthai.fastowin.screenshot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.ProvideLocalization
import com.hienthai.fastowin.data.preferences.AppPreferences
import com.hienthai.fastowin.protocol.FriendPresence
import com.hienthai.fastowin.protocol.FriendRequestSnapshot
import com.hienthai.fastowin.protocol.FriendSnapshot
import com.hienthai.fastowin.protocol.FriendsSnapshot
import com.hienthai.fastowin.protocol.MatchDetailSnapshot
import com.hienthai.fastowin.protocol.MatchHistoryOutcome
import com.hienthai.fastowin.protocol.MatchType
import com.hienthai.fastowin.protocol.RecentPlayerSnapshot
import com.hienthai.fastowin.ui.components.FriendRelation
import com.hienthai.fastowin.ui.components.FriendStatusBadge
import com.hienthai.fastowin.ui.components.FriendStatusPill
import com.hienthai.fastowin.ui.components.PlayerAvatar
import com.hienthai.fastowin.ui.screens.FriendsScreen
import com.hienthai.fastowin.ui.screens.ProfileSection
import com.hienthai.fastowin.ui.screens.ProfileSectionScreen
import com.hienthai.fastowin.ui.screens.ResultScreen
import com.hienthai.fastowin.ui.theme.FastToWinTheme

/** #197: icon kết bạn trên màn kết quả, dòng đối thủ ở chi tiết trận, mục "Đối thủ gần đây". */
private val now = ArcadeScreenshotFixtures.NOW_MILLIS
private fun recent(id: String, name: String, code: String, minutesAgo: Long, outcome: MatchHistoryOutcome, type: MatchType, avatar: String, frame: String = "frame_default") =
    RecentPlayerSnapshot(id, name, code, avatar, now - minutesAgo * 60_000L, 1, frame, outcome, type)

private val social = FriendsSnapshot(
    friends = listOf(FriendSnapshot("p-khoa", "Khoa", "KHOA02", "male", FriendPresence.ONLINE, "frame_platinum")),
    incomingRequests = listOf(
        FriendRequestSnapshot("r1", "u9", "VyVy", "VYVY09", "female", "frame_silver"),
        FriendRequestSnapshot("r2", "p-toc", "TocDoAnh", "TOCDO7", "male")
    ),
    outgoingRequests = listOf(FriendRequestSnapshot("o1", "p-lan", "Lan", "LAN001", "female", "frame_gold")),
    recentPlayers = listOf(
        recent("player-2", "Minh Anh", "MINHA1", 5, MatchHistoryOutcome.WIN, MatchType.CASUAL, "female", "frame_fire"),
        recent("p-lan", "Lan", "LAN001", 60, MatchHistoryOutcome.WIN, MatchType.RANKED, "female", "frame_gold"),
        recent("p-toc", "TocDoAnh", "TOCDO7", 60 * 26, MatchHistoryOutcome.LOSS, MatchType.RANKED, "male"),
        recent("p-khoa", "Khoa", "KHOA02", 60 * 27, MatchHistoryOutcome.DRAW, MatchType.CASUAL, "male", "frame_platinum"),
        recent("p-kenji", "Kenji", "KENJI5", 60 * 50, MatchHistoryOutcome.LOSS, MatchType.CASUAL, "male")
    )
)

@PreviewTest
@Preview(name = "small_360", widthDp = 360, heightDp = 800)
@Preview(name = "design_390", widthDp = 390, heightDp = 844)
@Composable
fun resultFriendBadge() = ArcadeScreenshotFrame {
    val win = ArcadeScreenshotFixtures.rankedWinState()
    ResultScreen(
        state = win.copy(social = social, opponent = win.opponent.copy(score = 43), player = win.player.copy(score = 50)),
        onRestart = {}, onBack = {}, onRematch = {}, onCancelRematch = {}, onDeclineRematch = {},
        onConnectOpponent = {}, onBlockOpponent = {},
        preferences = AppPreferences(soundEnabled = false, vibrationEnabled = false, visualEffectsEnabled = false)
    )
}

@PreviewTest
@Preview(name = "states_360", widthDp = 360, heightDp = 300)
@Composable
fun friendRelationStates() = ProvideLocalization(AppLanguage.VIETNAMESE) {
    FastToWinTheme {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    FriendRelation.entries.forEach { relation ->
                        Box {
                            PlayerAvatar("Minh Anh", "female", "player-2", "frame_default", size = 56.dp)
                            Box(Modifier.align(Alignment.BottomEnd).padding(start = 0.dp)) { FriendStatusBadge(relation, "Minh Anh", {}) }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { FriendRelation.entries.take(2).forEach { FriendStatusPill(it, "Minh Anh", {}) } }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { FriendRelation.entries.drop(2).forEach { FriendStatusPill(it, "Minh Anh", {}) } }
            }
        }
    }
}

@PreviewTest
@Preview(name = "small_360", widthDp = 360, heightDp = 1100)
@Preview(name = "design_390", widthDp = 390, heightDp = 1100)
@Composable
fun friendsRecentOpponents() = ArcadeScreenshotFrame {
    FriendsScreen(
        state = ArcadeScreenshotFixtures.homeState().copy(social = social),
        onBack = {}, onRefresh = {}, onSendRequest = {}, onRespondRequest = { _, _ -> }, onCancelRequest = {},
        onRemoveFriend = {}, onBlockPlayer = {}, onUnblockPlayer = {}, onInviteFriend = {},
        onRespondRoomInvitation = { _, _ -> }, onOpenFriendProfile = {},
        nowEpochMillis = { now }
    )
}

@PreviewTest
@Preview(name = "small_360", widthDp = 360, heightDp = 800)
@Composable
fun matchDetailFriendRow() = ArcadeScreenshotFrame {
    // The history list behind the sheet shows "x ngày trước" against the real clock, so keep the fixture's
    // matches at the same age instead of letting the image drift by a day every day.
    val shift = System.currentTimeMillis() - ArcadeScreenshotFixtures.NOW_MILLIS
    val fixture = ArcadeScreenshotFixtures.profile()
    val profile = fixture.copy(recentMatches = fixture.recentMatches.map { it.copy(endedAtEpochMillis = it.endedAtEpochMillis + shift) })
    val match = profile.recentMatches.first().copy(opponentUserId = "player-2", matchType = MatchType.CASUAL, eloChange = 0)
    ProfileSectionScreen(
        state = ArcadeScreenshotFixtures.homeState().copy(profile = profile, social = social, matchDetail = MatchDetailSnapshot(match, 74_000L)),
        profile = profile, section = ProfileSection.RECENT_MATCHES, isExternalProfile = false,
        canEdit = true, onBack = {}, onRefresh = {}, onOpenMatchDetail = {},
        onCloseMatchDetail = {}, onEquipCosmetics = { _, _ -> }, onClaimMissionReward = {},
        onSave = { _, _ -> }, onOpenNotifications = {}
    )
}
