package com.hienthai.fastowin

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.hienthai.fastowin.protocol.ClanChatMessageKind
import com.hienthai.fastowin.protocol.ClanChatMessageSnapshot
import com.hienthai.fastowin.protocol.ClanMemberSnapshot
import com.hienthai.fastowin.protocol.ClanRole
import com.hienthai.fastowin.state.ClanChatState
import com.hienthai.fastowin.ui.screens.ClanChatActions
import com.hienthai.fastowin.ui.screens.ClanChatPanel
import com.hienthai.fastowin.ui.theme.FastToWinTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Menu giữ lâu tin nhắn bang (A1 popover) và popup xác nhận chặn. */
class ClanChatMenuUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val now = 1_900_000_000_000L
    private val members = listOf(
        ClanMemberSnapshot("leader", "HienTX", ClanRole.LEADER, 1_700),
        ClanMemberSnapshot("kenji", "Kenji", ClanRole.MEMBER, 1_500)
    )
    private val chat = ClanChatState(
        clanId = "clan-1",
        messages = listOf(ClanChatMessageSnapshot("m1", "clan-1", ClanChatMessageKind.USER, now - 60_000, "kenji", "Kenji", "Tối nay đánh giải nhé")),
        isVisible = true
    )

    /** Bong bóng tin nhắn: phần bấm được đầu tiên trong hàng (nút ⋮ nằm bên trong bong bóng). */
    private fun openMenu() {
        composeRule.onAllNodes(hasClickAction() and hasAnyAncestor(hasTestTag("clan_chat_message:m1"))).onFirst().performClick()
    }

    @Test
    fun leaderMenuOffersModerationAndBlockAsksForConfirmation() {
        val deleted = mutableListOf<String>()
        val muted = mutableListOf<Pair<String, Int>>()
        val blocked = mutableListOf<String>()
        composeRule.setContent { FastToWinTheme { ClanChatPanel(
            chat = chat, members = members, currentUserId = "leader",
            actions = ClanChatActions(
                onDelete = { deleted += it },
                onMute = { id, minutes -> muted += id to minutes },
                onBlock = { blocked += it }
            ),
            nowMillis = now
        ) } }

        openMenu()
        composeRule.onNodeWithTag("clan_chat_message_actions").assertIsDisplayed()
        composeRule.onNodeWithTag("clan_chat_copy").assertIsDisplayed()
        composeRule.onNodeWithTag("clan_chat_delete").assertIsDisplayed()
        composeRule.onNodeWithTag("clan_chat_mute_hour").performClick()
        composeRule.runOnIdle { assertEquals(listOf("kenji" to 60), muted) }

        openMenu()
        composeRule.onNodeWithTag("clan_chat_block").performClick()
        composeRule.onNodeWithTag("clan_chat_block_confirmation").assertIsDisplayed()
        composeRule.onNodeWithTag("clan_chat_confirm_block").performClick()
        composeRule.runOnIdle { assertEquals(listOf("kenji"), blocked) }

        openMenu()
        composeRule.onNodeWithTag("clan_chat_delete").performClick()
        composeRule.runOnIdle { assertEquals(listOf("m1"), deleted) }
    }

    @Test
    fun ownMessageHasNoReportOrBlock() {
        composeRule.setContent { FastToWinTheme { ClanChatPanel(
            chat = chat, members = members, currentUserId = "kenji", actions = ClanChatActions(),
            nowMillis = now
        ) } }
        openMenu()
        composeRule.onNodeWithTag("clan_chat_delete").assertIsDisplayed()
        composeRule.onNodeWithTag("clan_chat_block").assertDoesNotExist()
        composeRule.onNodeWithTag("clan_chat_report").assertDoesNotExist()
        composeRule.onNodeWithTag("clan_chat_mute_hour").assertDoesNotExist()
    }
}
