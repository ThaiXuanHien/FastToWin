package com.hienthai.fastowin.screenshot

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.ProvideLocalization
import com.hienthai.fastowin.protocol.FriendPresence
import com.hienthai.fastowin.protocol.FriendSnapshot
import com.hienthai.fastowin.ui.components.A1SkyBackdrop
import com.hienthai.fastowin.ui.screens.RoomInviteSheet
import com.hienthai.fastowin.ui.theme.FastToWinTheme

@Composable
private fun InviteFrame(friends: List<FriendSnapshot>) = ProvideLocalization(AppLanguage.VIETNAMESE) {
    FastToWinTheme {
        A1SkyBackdrop(Modifier.fillMaxSize()) {
            RoomInviteSheet(
                friends = friends,
                invitedIds = setOf("minh"),
                sendingIds = emptySet(),
                onInvite = {}, onShareRoom = {}, onOpenFriends = {}, onDismiss = {}
            )
        }
    }
}

/** Giống bảng thiết kế "Mời bạn vào phòng": Lan (mời được), Minh (đã mời), Khoa Combo (đang trong trận). */
@PreviewTest
@Preview(name = "design_390", widthDp = 390, heightDp = 844)
@Composable
fun roomInviteSheetA1() = InviteFrame(
    listOf(
        FriendSnapshot("lan", "Lan", "LAN001", presence = FriendPresence.ONLINE),
        FriendSnapshot("minh", "Minh", "MINH01", presence = FriendPresence.ONLINE),
        FriendSnapshot("khoa", "Khoa Combo", "KHOA01", presence = FriendPresence.PLAYING)
    )
)

@PreviewTest
@Preview(name = "empty_390", widthDp = 390, heightDp = 844)
@Composable
fun roomInviteSheetEmptyA1() = InviteFrame(emptyList())
