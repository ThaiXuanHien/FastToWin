package com.hienthai.fastowin.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ScheduleSend
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.protocol.FriendsSnapshot
import com.hienthai.fastowin.state.PostMatchFriendStatus
import com.hienthai.fastowin.ui.theme.A1Palette

/** Quan hệ với một người chơi, dùng chung cho màn kết quả, lịch sử đấu và "Đối thủ gần đây" (#197). */
enum class FriendRelation { ADD, SENT, ACCEPT, FRIEND }

/**
 * Null khi không nên hiện nút: đã chặn, hoặc chưa biết mã người chơi để gửi lời mời
 * (chỉ đối thủ trong danh sách gần đây mới gửi được từ đây).
 */
fun FriendsSnapshot.relationTo(userId: String?): FriendRelation? = when {
    userId == null || blockedPlayers.any { it.userId == userId } -> null
    friends.any { it.userId == userId } -> FriendRelation.FRIEND
    incomingRequests.any { it.userId == userId } -> FriendRelation.ACCEPT
    outgoingRequests.any { it.userId == userId } -> FriendRelation.SENT
    recentPlayers.any { it.userId == userId } -> FriendRelation.ADD
    else -> null
}

fun PostMatchFriendStatus.relation(): FriendRelation? = when (this) {
    PostMatchFriendStatus.AVAILABLE -> FriendRelation.ADD
    PostMatchFriendStatus.REQUEST_SENT -> FriendRelation.SENT
    PostMatchFriendStatus.REQUEST_RECEIVED -> FriendRelation.ACCEPT
    PostMatchFriendStatus.FRIEND -> FriendRelation.FRIEND
    PostMatchFriendStatus.BLOCKED, PostMatchFriendStatus.UNAVAILABLE -> null
}

private val SentFill = Color(0xFF8AA0BD)
private val FriendFill = Color(0xFF2F9E44)

private data class RelationLook(val icon: ImageVector, val label: TextKey, val badge: Color)

private fun FriendRelation.look() = when (this) {
    FriendRelation.ADD -> RelationLook(Icons.Rounded.PersonAdd, TextKey.FriendStateAdd, A1Palette.Blue2)
    FriendRelation.SENT -> RelationLook(Icons.AutoMirrored.Rounded.ScheduleSend, TextKey.FriendStateSent, SentFill)
    FriendRelation.ACCEPT -> RelationLook(Icons.Rounded.HowToReg, TextKey.FriendStateAccept, A1Palette.Green2)
    FriendRelation.FRIEND -> RelationLook(Icons.Rounded.Group, TextKey.FriendStateFriends, FriendFill)
}

@Composable
private fun FriendRelation.description(playerName: String): String = when (this) {
    FriendRelation.ADD -> localized(TextKey.FriendBadgeAdd, "player" to playerName)
    FriendRelation.SENT -> localized(TextKey.FriendBadgeSent)
    FriendRelation.ACCEPT -> localized(TextKey.FriendBadgeAccept, "player" to playerName)
    FriendRelation.FRIEND -> localized(TextKey.FriendBadgeFriends)
}

/**
 * Icon tròn nhỏ ở mép dưới-phải avatar đối thủ trên màn kết quả: 30dp, viền trắng + viền navy,
 * vùng chạm 44dp. "Đã gửi" không bấm được.
 */
@Composable
fun FriendStatusBadge(relation: FriendRelation, playerName: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val look = relation.look()
    val description = relation.description(playerName)
    val enabled = relation != FriendRelation.SENT
    Box(
        modifier
            .size(44.dp)
            .then(if (enabled) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .semantics {
                contentDescription = description
                if (!enabled) disabled()
            }
            .testTag("friend_badge:${relation.name}"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.size(34.dp).background(A1Palette.Line, CircleShape).padding(2.dp)
                .background(Color.White, CircleShape).padding(2.5.dp).background(look.badge, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(look.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }
}

/** Nút có chữ (".fbtn"): Kết bạn xanh dương, Chấp nhận xanh lá, Đã gửi xám, Bạn bè xanh nhạt. */
@Composable
fun FriendStatusPill(relation: FriendRelation, playerName: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val look = relation.look()
    val description = relation.description(playerName)
    val shape = RoundedCornerShape(12.dp)
    val raised = relation == FriendRelation.ADD || relation == FriendRelation.ACCEPT
    val deep = if (relation == FriendRelation.ACCEPT) A1Palette.GreenDeep else A1Palette.BlueDeep
    val (fill, content, border) = when (relation) {
        FriendRelation.ADD -> Triple(Brush.verticalGradient(listOf(A1Palette.Blue1, A1Palette.Blue2)), Color.White, A1Palette.BlueDeep)
        FriendRelation.ACCEPT -> Triple(Brush.verticalGradient(listOf(A1Palette.Green1, A1Palette.Green2)), Color.White, A1Palette.GreenDeep)
        FriendRelation.SENT -> Triple(Brush.verticalGradient(listOf(Color(0xFFEEF3FA), Color(0xFFEEF3FA))), A1Palette.Muted, Color(0xFFC3D3E6))
        FriendRelation.FRIEND -> Triple(Brush.verticalGradient(listOf(Color(0xFFDFF8D0), Color(0xFFDFF8D0))), Color(0xFF1F5A10), Color(0xFF6CC24A))
    }
    val enabled = relation != FriendRelation.SENT
    Row(
        modifier
            .heightIn(min = 44.dp)
            .then(if (enabled) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                if (!enabled) disabled()
            }
            .padding(vertical = 4.dp)
            .then(if (raised) Modifier.drawBehind {
                drawRoundRect(deep, topLeft = Offset(0f, 3.dp.toPx()), size = size, cornerRadius = CornerRadius(12.dp.toPx()))
            } else Modifier)
            .background(fill, shape)
            .border(2.dp, border, shape)
            .heightIn(min = 36.dp)
            .padding(horizontal = 10.dp)
            .testTag("friend_pill:${relation.name}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(look.icon, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
        Text(
            localized(look.label),
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.ExtraBold,
                shadow = if (raised) Shadow(deep, Offset(0f, 3f), 0f) else null
            ),
            color = content,
            maxLines = 1
        )
    }
}
