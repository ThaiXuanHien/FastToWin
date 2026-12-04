package com.hienthai.fastowin.screenshot

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.hienthai.fastowin.protocol.FriendPresence
import com.hienthai.fastowin.protocol.FriendSnapshot
import com.hienthai.fastowin.protocol.FriendsSnapshot
import com.hienthai.fastowin.protocol.ReferralInviteStatus
import com.hienthai.fastowin.protocol.ReferralInvitee
import com.hienthai.fastowin.protocol.ReferralOwnProgress
import com.hienthai.fastowin.protocol.ReferralReward
import com.hienthai.fastowin.protocol.ReferralSummary
import com.hienthai.fastowin.state.ReferralUiState
import com.hienthai.fastowin.ui.screens.FriendsScreen
import com.hienthai.fastowin.ui.screens.ReferralBinding

/** 4 December 2026, 10:00 in Vietnam. */
private const val NOW = 1_796_353_200_000L
private const val DAY = 24L * 60 * 60 * 1_000

private fun summary(
    code: String = "KHOA2026AB",
    invitees: List<ReferralInvitee> = emptyList(),
    invitedBy: ReferralOwnProgress? = null,
    claimOpen: Boolean = false,
    rewardedThisMonth: Int = 0
) = ReferralSummary(
    enabled = true, code = code, link = "https://fasttowin.xyz/invite/$code",
    inviterReward = ReferralReward(500), newPlayerReward = ReferralReward(300),
    monthlyLimit = 5, rewardedThisMonth = rewardedThisMonth, invitees = invitees, invitedBy = invitedBy,
    claimOpenUntilEpochMillis = if (claimOpen) NOW + 5 * DAY + 3_600_000 else null
)

private val invitees = listOf(
    ReferralInvitee("i1", "Minh Anh", matches = 2, status = ReferralInviteStatus.PLAYING, joinedAtEpochMillis = NOW - DAY),
    ReferralInvitee("i2", "Tuấn Kiệt", matches = 0, status = ReferralInviteStatus.PLAYING, joinedAtEpochMillis = NOW - 3_600_000),
    ReferralInvitee("i3", "Hà Vy", matches = 3, status = ReferralInviteStatus.REWARDED, joinedAtEpochMillis = NOW - 5 * DAY,
        completedAtEpochMillis = NOW - 2 * DAY),
    ReferralInvitee("i4", "Bảo Nam", matches = 3, status = ReferralInviteStatus.COMPLETED_WITHOUT_REWARD,
        joinedAtEpochMillis = NOW - 10 * DAY, completedAtEpochMillis = NOW - 6 * DAY)
)

@Composable
private fun ReferralFriends(state: ReferralUiState) = ArcadeScreenshotFrame {
    val base = ArcadeScreenshotFixtures.homeState()
    FriendsScreen(
        state = base.copy(social = FriendsSnapshot(friends = listOf(
            FriendSnapshot("f1", "Lan", "LAN001", "female", FriendPresence.ONLINE, "frame_gold")
        ))),
        onBack = {}, onRefresh = {}, onSendRequest = {}, onRespondRequest = { _, _ -> }, onCancelRequest = {},
        onRemoveFriend = {}, onBlockPlayer = {}, onUnblockPlayer = {}, onInviteFriend = {},
        onRespondRoomInvitation = { _, _ -> }, onOpenFriendProfile = {},
        referral = ReferralBinding(state, NOW, onDraftChange = {}, onClaim = {}, onShare = {}, onPlayNow = {}, onDismissClaimed = {})
    )
}

/** Board 1: the inviter's card, this month 2/5, and four invitees in every state. */
@PreviewTest
@ArcadeScreenshotDevices
@Preview(name = "desktop", widthDp = 1280, heightDp = 900, showSystemUi = false)
@Composable
fun referralInviter() = ReferralFriends(ReferralUiState(summary = summary(invitees = invitees, rewardedThisMonth = 2), loaded = true))

/** Board 2: a new player in the first 7 days; the add-friend code card is hidden. */
@PreviewTest
@ArcadeScreenshotDevices
@Composable
fun referralNewPlayerClaim() = ReferralFriends(
    ReferralUiState(summary = summary(code = "VY8C21F0D3", claimOpen = true), loaded = true, draftCode = "KHOA2026AB")
)

@PreviewTest
@Preview(name = "small_phone", widthDp = 360, heightDp = 740, showSystemUi = false)
@Composable
fun referralNewPlayerClaimError() = ReferralFriends(
    ReferralUiState(summary = summary(code = "VY8C21F0D3", claimOpen = true), loaded = true, draftCode = "VY8C21F0D3",
        claimError = "REFERRAL_SELF")
)

/** Board 3: 2 of 3 matches played. */
@PreviewTest
@Preview(name = "small_phone", widthDp = 360, heightDp = 740, showSystemUi = false)
@Composable
fun referralNewPlayerProgress() = ReferralFriends(
    ReferralUiState(summary = summary(code = "VY8C21F0D3", invitedBy = ReferralOwnProgress("Khoa", 2, true, false)), loaded = true)
)

@PreviewTest
@Preview(name = "small_phone", widthDp = 360, heightDp = 740, showSystemUi = false)
@Composable
fun referralNewPlayerRewarded() = ReferralFriends(
    ReferralUiState(summary = summary(code = "VY8C21F0D3",
        invitedBy = ReferralOwnProgress("Khoa", 3, true, true, completedAtEpochMillis = NOW - DAY)), loaded = true)
)

/** Board 4: the code was accepted. */
@PreviewTest
@Preview(name = "small_phone", widthDp = 360, heightDp = 740, showSystemUi = false)
@Composable
fun referralClaimedDialog() = ReferralFriends(
    ReferralUiState(summary = summary(code = "VY8C21F0D3", invitedBy = ReferralOwnProgress("Khoa", 0, true, false)), loaded = true,
        claimedInviterName = "Khoa")
)

/** Board 6: the "Me" tab while the invite code can still be entered: red dot and hint on "Friends". */
@PreviewTest
@androidx.compose.ui.tooling.preview.Preview(name = "small_phone_tall", widthDp = 360, heightDp = 1500, showSystemUi = false)
@Composable
fun referralProfileEntry() = ArcadeScreenshotFrame {
    com.hienthai.fastowin.ui.screens.ProfileScreen(
        serverUrl = "", state = ArcadeScreenshotFixtures.homeState(),
        onBack = {}, onRefresh = {}, onOpenMatchDetail = {}, onCloseMatchDetail = {},
        onEquipCosmetics = { _, _ -> }, onClaimMissionReward = {}, onSave = { _, _, _ -> },
        canEdit = true, isAccountLoading = false, accountError = null, accountNotice = null,
        accountSessions = emptyList(), areSessionsLoading = false, onChangePassword = { _, _ -> },
        onDeleteAccount = {}, onClearAccountFeedback = {}, onLoadSessions = {}, onRevokeSession = {},
        onRevokeAllSessions = {}, onLogout = {}, showBackButton = false,
        imagePicker = { _, content -> content({}) },
        onOpenFriends = {},
        friendsSubtitle = "Nhập mã mời · còn 6 ngày",
        friendsDot = true
    )
}
