package com.hienthai.fastowin.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.protocol.FriendPresence
import com.hienthai.fastowin.protocol.FriendSnapshot
import com.hienthai.fastowin.ui.components.A1BottomSheet
import com.hienthai.fastowin.ui.components.A1Tag
import com.hienthai.fastowin.ui.components.A1TagTone
import com.hienthai.fastowin.ui.components.ArcadeActionButton
import com.hienthai.fastowin.ui.components.ArcadeActionStyle
import com.hienthai.fastowin.ui.components.FriendPresenceIndicator
import com.hienthai.fastowin.ui.components.PlayerAvatar
import com.hienthai.fastowin.ui.theme.A1Palette

/**
 * Bảng "Mời bạn vào phòng" (thiết kế A1): danh sách bạn bè (đang chơi hiện trước), nút xanh "Mời",
 * nhãn "Đã mời" / "Trong trận", và nút trắng "Chia sẻ mã phòng" ở đáy.
 */
@Composable
fun RoomInviteSheet(
    friends: List<FriendSnapshot>,
    invitedIds: Set<String>,
    sendingIds: Set<String>,
    onInvite: (String) -> Unit,
    onShareRoom: () -> Unit,
    onOpenFriends: () -> Unit,
    onDismiss: () -> Unit
) {
    val ordered = friends.sortedBy {
        when (it.presence) {
            FriendPresence.ONLINE -> 0
            FriendPresence.IN_ROOM -> 1
            FriendPresence.PLAYING -> 2
            FriendPresence.OFFLINE -> 3
        }
    }
    A1BottomSheet(
        title = localized(TextKey.InviteFriendsToRoom),
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("room_invite_sheet")
    ) {
        if (ordered.isEmpty()) {
            Text(localized(TextKey.NoFriendsToInvite), style = MaterialTheme.typography.bodyMedium, color = A1Palette.Muted)
            ArcadeActionButton(
                label = localized(TextKey.FindFriendsAction),
                onClick = { onDismiss(); onOpenFriends() },
                icon = Icons.Rounded.PersonAdd,
                style = ArcadeActionStyle.PRIMARY,
                modifier = Modifier.fillMaxWidth().testTag("room_invite_find_friends")
            )
        } else {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Color.White, RoundedCornerShape(18.dp))
                    .border(2.dp, A1Palette.Line, RoundedCornerShape(18.dp))
            ) {
                ordered.forEachIndexed { index, friend ->
                    InviteRow(
                        friend = friend,
                        invited = friend.userId in invitedIds,
                        sending = friend.userId in sendingIds,
                        showDivider = index > 0,
                        onInvite = { onInvite(friend.userId) }
                    )
                }
            }
        }
        ArcadeActionButton(
            label = localized(TextKey.ShareRoomCodeSentence),
            onClick = onShareRoom,
            icon = Icons.Rounded.Share,
            style = ArcadeActionStyle.OUTLINE,
            modifier = Modifier.fillMaxWidth().testTag("room_invite_share")
        )
    }
}

@Composable
private fun InviteRow(friend: FriendSnapshot, invited: Boolean, sending: Boolean, showDivider: Boolean, onInvite: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (showDivider) Modifier.drawBehind {
                val dash = 6.dp.toPx()
                var x = 16.dp.toPx()
                while (x < size.width - 16.dp.toPx()) {
                    drawLine(A1Palette.SurfaceAlt2, Offset(x, 1.dp.toPx()), Offset((x + dash).coerceAtMost(size.width - 16.dp.toPx()), 1.dp.toPx()), 2.dp.toPx())
                    x += dash + 4.dp.toPx()
                }
            } else Modifier)
            .heightIn(min = 60.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("room_invite_friend:${friend.userId}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box {
            PlayerAvatar(friend.displayName, friend.avatarId, friend.userId, friend.frameId, size = 40.dp)
            if (friend.presence != FriendPresence.OFFLINE) {
                FriendPresenceIndicator(friend.presence, Modifier.align(Alignment.BottomEnd))
            }
        }
        Text(
            friend.displayName,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = A1Palette.Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        when {
            friend.presence == FriendPresence.PLAYING -> A1Tag(localized(TextKey.InMatchShort), A1TagTone.INK)
            invited -> A1Tag(localized(TextKey.InviteSent), A1TagTone.GREEN)
            else -> ArcadeActionButton(
                label = localized(if (sending) TextKey.SendingInvitation else TextKey.InviteShort),
                onClick = onInvite,
                enabled = !sending && isInvitablePresence(friend.presence),
                style = ArcadeActionStyle.PRIMARY,
                compact = true,
                modifier = Modifier.width(IntrinsicSize.Max).testTag("room_invite_send:${friend.userId}")
            )
        }
    }
}
