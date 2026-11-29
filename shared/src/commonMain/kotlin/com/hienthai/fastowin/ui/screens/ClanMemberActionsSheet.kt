package com.hienthai.fastowin.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.protocol.ClanMemberSnapshot
import com.hienthai.fastowin.ui.components.A1ActionList
import com.hienthai.fastowin.ui.components.A1ActionListItem
import com.hienthai.fastowin.ui.components.A1BottomSheet
import com.hienthai.fastowin.ui.components.A1IconTone
import com.hienthai.fastowin.ui.components.A1SheetPlayerHeader
import com.hienthai.fastowin.ui.components.PlayerAvatar

/**
 * Bảng "Thao tác thành viên" (thiết kế A1): đầu bảng là avatar, tên, "vai trò · Elo"; danh sách thao tác
 * Xem hồ sơ (xanh), Kết bạn (xanh lá), Thăng/Hạ Phó bang (tím), Báo cáo (vàng), Chặn và Mời rời bang (đỏ).
 * Thao tác không áp dụng (của chính mình, không đủ quyền) thì không hiện.
 */
@Composable
internal fun ClanMemberActionsSheet(
    member: ClanMemberSnapshot,
    friendAction: ClanMemberFriendAction?,
    roleAction: ClanMemberRoleAction?,
    onViewProfile: () -> Unit,
    onFriendAction: (ClanMemberFriendAction) -> Unit,
    onReport: (() -> Unit)?,
    onBlock: (() -> Unit)?,
    onKick: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    A1BottomSheet(title = "", onDismissRequest = onDismiss, modifier = Modifier.testTag("clan_member_actions_sheet")) {
        A1SheetPlayerHeader(
            avatar = { PlayerAvatar(member.displayName, member.avatarId, member.userId, member.frameId, size = 52.dp) },
            name = member.displayName,
            subtitle = "${member.role.localizedName()} · ${member.trophies} Elo"
        )
        val items = buildList<@Composable (Boolean) -> Unit> {
            add { divider ->
                A1ActionListItem(Icons.Rounded.Person, A1IconTone.BLUE, localized(TextKey.ViewProfile),
                    onClick = { onDismiss(); onViewProfile() }, showDivider = divider,
                    modifier = Modifier.testTag("clan_member_view_profile"))
            }
            friendAction?.takeIf { it.type == ClanMemberFriendActionType.SEND || it.type == ClanMemberFriendActionType.ACCEPT }?.let { action ->
                add { divider ->
                    A1ActionListItem(Icons.Rounded.PersonAdd, A1IconTone.GREEN, localized(action.textKey),
                        onClick = { onFriendAction(action); onDismiss() }, enabled = action.enabled, showDivider = divider,
                        modifier = Modifier.testTag("clan_member_friend_action"))
                }
            }
            roleAction?.let { role ->
                add { divider ->
                    A1ActionListItem(
                        if (role.appoint) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward, A1IconTone.PURPLE,
                        localized(if (role.appoint) TextKey.ClanAppointCoLeader else TextKey.ClanDismissCoLeader),
                        onClick = { role.onClick(); onDismiss() }, enabled = role.enabled, showDivider = divider,
                        subtitle = if (role.appoint && !role.enabled) localized(TextKey.ClanCoLeaderLimitHint,
                            "count" to com.hienthai.fastowin.protocol.CLAN_MAX_CO_LEADERS) else null,
                        modifier = Modifier.testTag("clan_member_role_action"))
                }
            }
            onReport?.let { report ->
                add { divider ->
                    A1ActionListItem(Icons.Rounded.Flag, A1IconTone.YELLOW, localized(TextKey.ReportAction),
                        onClick = { onDismiss(); report() }, showDivider = divider,
                        modifier = Modifier.testTag("clan_member_report"))
                }
            }
            onBlock?.let { block ->
                add { divider ->
                    A1ActionListItem(Icons.Rounded.Block, A1IconTone.RED,
                        localized(TextKey.BlockPlayerAction, "player" to member.displayName),
                        onClick = { onDismiss(); block() }, danger = true, showDivider = divider,
                        modifier = Modifier.testTag("clan_member_block"))
                }
            }
            onKick?.let { kick ->
                add { divider ->
                    A1ActionListItem(Icons.Rounded.PersonRemove, A1IconTone.RED, localized(TextKey.RemoveFromClan),
                        onClick = { onDismiss(); kick() }, danger = true, showDivider = divider,
                        modifier = Modifier.testTag("clan_kick:${member.userId}"))
                }
            }
        }
        A1ActionList {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.Top) {
                items.forEachIndexed { index, item -> item(index > 0) }
            }
        }
    }
}

