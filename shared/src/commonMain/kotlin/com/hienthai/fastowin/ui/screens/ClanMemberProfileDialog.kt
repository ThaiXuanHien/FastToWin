package com.hienthai.fastowin.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.ui.text.style.TextAlign
import com.hienthai.fastowin.ui.theme.A1Palette
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.protocol.ClanMemberSnapshot
import com.hienthai.fastowin.protocol.FriendsSnapshot
import com.hienthai.fastowin.ui.components.ArcadeActionButton
import com.hienthai.fastowin.ui.components.ArcadeActionStyle
import com.hienthai.fastowin.ui.components.ArcadeDialog
import com.hienthai.fastowin.ui.components.FriendPresenceIndicator
import com.hienthai.fastowin.ui.components.PlayerAvatar
import com.hienthai.fastowin.ui.components.accessibilityLabel

internal enum class ClanMemberFriendActionType { SEND, ACCEPT, ALREADY_FRIENDS, REQUEST_SENT, BLOCKED }

internal data class ClanMemberFriendAction(
    val type: ClanMemberFriendActionType,
    val enabled: Boolean,
    val requestId: String? = null
)

internal val ClanMemberFriendAction.textKey: TextKey
    get() = when (type) {
        ClanMemberFriendActionType.SEND -> TextKey.AddFriend
        ClanMemberFriendActionType.ACCEPT -> TextKey.AcceptFriend
        ClanMemberFriendActionType.ALREADY_FRIENDS -> TextKey.AlreadyFriends
        ClanMemberFriendActionType.REQUEST_SENT -> TextKey.FriendRequestSent
        ClanMemberFriendActionType.BLOCKED -> TextKey.Blocked
    }

internal fun clanMemberFriendAction(
    userId: String,
    playerCode: String,
    currentUserId: String?,
    social: FriendsSnapshot,
    isLoading: Boolean,
    isSocialReady: Boolean = true
): ClanMemberFriendAction? {
    if (userId == currentUserId) return null
    val enabled = isSocialReady && !isLoading && playerCode.isNotBlank()
    return when {
        social.blockedPlayers.any { it.userId == userId } ->
            ClanMemberFriendAction(ClanMemberFriendActionType.BLOCKED, false)
        social.friends.any { it.userId == userId } ->
            ClanMemberFriendAction(ClanMemberFriendActionType.ALREADY_FRIENDS, false)
        social.incomingRequests.any { it.userId == userId } ->
            ClanMemberFriendAction(ClanMemberFriendActionType.ACCEPT, enabled,
                social.incomingRequests.first { it.userId == userId }.requestId)
        social.outgoingRequests.any { it.userId == userId } ->
            ClanMemberFriendAction(ClanMemberFriendActionType.REQUEST_SENT, false)
        else -> ClanMemberFriendAction(ClanMemberFriendActionType.SEND, enabled)
    }
}

/**
 * Hồ sơ thành viên bang (A1): avatar lớn có khung, tên, nhãn chức vụ, trạng thái; 4 ô số liệu
 * (Elo, góp nhiệm vụ, Vàng, Gem); nút Kết bạn xanh lá khi còn kết bạn được.
 */
@Composable
fun ClanMemberProfileDialog(
    member: ClanMemberSnapshot,
    currentUserId: String?,
    social: FriendsSnapshot,
    isSocialLoading: Boolean,
    socialNotice: String?,
    socialError: String?,
    onSendFriendRequest: (String) -> Unit,
    onRespondFriendRequest: (String, Boolean) -> Unit,
    onDismiss: () -> Unit,
    isSocialReady: Boolean = true,
    onRefreshSocial: () -> Unit = {},
    roleAction: ClanMemberRoleAction? = null
) {
    val action = clanMemberFriendAction(member.userId, member.playerCode, currentUserId, social, isSocialLoading, isSocialReady)
    ArcadeDialog(
        title = "",
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("clan_member_profile_dialog"),
        scrollableContent = true,
        // Avatar nhô lên: nửa trên ngoài thẻ, nửa dưới trên nền trắng.
        heroContent = { PlayerAvatar(member.displayName, member.avatarId, member.userId, member.frameId, size = 112.dp) },
        heroOverlap = 56.dp,
        fixedActions = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                roleAction?.let { role ->
                    ArcadeActionButton(
                        label = localized(if (role.appoint) TextKey.ClanAppointCoLeader else TextKey.ClanDismissCoLeader),
                        enabled = role.enabled,
                        onClick = { role.onClick(); onDismiss() },
                        style = if (role.appoint) ArcadeActionStyle.GOLD else ArcadeActionStyle.OUTLINE,
                        modifier = Modifier.fillMaxWidth().testTag("clan_member_role_action")
                    )
                }
                action?.takeIf { it.type == ClanMemberFriendActionType.SEND || it.type == ClanMemberFriendActionType.ACCEPT }?.let {
                    ArcadeActionButton(
                        label = localized(if (isSocialLoading) TextKey.Processing else it.textKey),
                        enabled = it.enabled,
                        icon = Icons.Rounded.PersonAdd,
                        style = ArcadeActionStyle.SUCCESS,
                        onClick = {
                            when (it.type) {
                                ClanMemberFriendActionType.SEND -> onSendFriendRequest(member.playerCode)
                                ClanMemberFriendActionType.ACCEPT -> it.requestId?.let { id -> onRespondFriendRequest(id, true) }
                                else -> Unit
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("clan_member_friend_action")
                    )
                }
                if (action != null && !isSocialReady && !isSocialLoading) {
                    ArcadeActionButton(
                        label = localized(TextKey.Retry),
                        onClick = onRefreshSocial,
                        style = ArcadeActionStyle.OUTLINE,
                        modifier = Modifier.fillMaxWidth().testTag("clan_member_social_retry")
                    )
                }
                ArcadeActionButton(localized(TextKey.Close), onDismiss,
                    style = ArcadeActionStyle.OUTLINE, modifier = Modifier.fillMaxWidth())
            }
        }
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(member.displayName, style = MaterialTheme.typography.titleLarge, color = A1Palette.Ink,
                textAlign = TextAlign.Center, maxLines = 2)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ClanRoleTag(member.role, member.role.localizedName())
                FriendPresenceIndicator(member.presence)
                Text(member.presence.accessibilityLabel(), style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold, color = A1Palette.Muted)
            }
            if (member.playerCode.isNotBlank()) {
                Text(localized(TextKey.PlayerCodeShort, "code" to member.playerCode),
                    style = MaterialTheme.typography.bodyMedium, color = A1Palette.Muted)
            }
        }
        (socialError ?: socialNotice)?.let { message ->
            Text(message, modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                color = if (socialError != null) A1Palette.RedText else A1Palette.GreenText)
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MemberStatTile(localized(TextKey.MemberTrophies), member.trophies.toString(), Modifier.weight(1f))
                MemberStatTile(localized(TextKey.ClanQuestContribution), member.questContribution.toString(), Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MemberStatTile(localized(TextKey.ClanDonatedGold), member.donatedGold.toString(), Modifier.weight(1f))
                MemberStatTile(localized(TextKey.ClanDonatedGems), member.donatedGems.toString(), Modifier.weight(1f))
            }
        }
    }
}

/** Ô số liệu nhỏ viền navy (".stat" của thiết kế): nhãn nhỏ trên, số to dưới. */
@Composable
private fun MemberStatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .background(A1Palette.SurfaceAlt, RoundedCornerShape(16.dp))
            .border(2.dp, A1Palette.Line, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = A1Palette.Ink, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = A1Palette.Muted,
            textAlign = TextAlign.Center, maxLines = 2)
    }
}

/** Leader-only appointment shown in a member's profile. */
data class ClanMemberRoleAction(val appoint: Boolean, val enabled: Boolean, val onClick: () -> Unit)
