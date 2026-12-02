package com.hienthai.fastowin

import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollTo
import com.hienthai.fastowin.protocol.ClanJoinRequestSnapshot
import com.hienthai.fastowin.protocol.ClanDonationCurrency
import com.hienthai.fastowin.protocol.ClanMemberSnapshot
import com.hienthai.fastowin.protocol.ClanRole
import com.hienthai.fastowin.protocol.ClanSnapshot
import com.hienthai.fastowin.protocol.ClanSummarySnapshot
import com.hienthai.fastowin.ui.screens.ClanScreen
import com.hienthai.fastowin.ui.screens.CreateClanDialog
import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.ProvideLocalization
import com.hienthai.fastowin.ui.theme.FastToWinTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ClanScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun applicantCanRequestAnotherClanWhileExistingRequestStaysPending() {
        var requestedClanId: String? = null

        composeRule.setContent {
            FastToWinTheme {
                ClanScreen(
                    serverUrl = "ws://127.0.0.1:8080/game",
                    currentUserId = "applicant",
                    myClanId = null,
                    clanList = listOf(
                        ClanSummarySnapshot("clan-a", "Bang Tốc Độ", 3, 50, 120),
                        ClanSummarySnapshot("clan-b", "Bang Phản Xạ", 5, 50, 240)
                    ),
                    pendingJoinClanIds = setOf("clan-a"),
                    currentClan = null,
                    notice = null,
                    onCreateClan = { _, _ -> },
                    onJoinClan = { requestedClanId = it },
                    onLeaveClan = {},
                    onSearch = {},
                    onKickMember = { _, _ -> },
                    onRespondJoinRequest = { _, _, _ -> },
                    onUpdateLogo = { _, _ -> },
                    onClaimQuest = {},
                    onViewClan = {},
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithText("Đang chờ").assertIsDisplayed().assertIsNotEnabled()
        composeRule.onNodeWithText("Xin vào").performClick()
        composeRule.runOnIdle { assertEquals("clan-b", requestedClanId) }
    }

    @Test
    fun clanOwnerCanApprovePendingApplicant() {
        var approval: Triple<String, String, Boolean>? = null
        val clan = ClanSnapshot(
            id = "clan-a",
            name = "Bang Tốc Độ",
            description = "Nhanh và chuẩn",
            ownerId = "owner",
            members = listOf(
                ClanMemberSnapshot("owner", "Bang chủ", ClanRole.LEADER, trophies = 100)
            ),
            trophies = 100,
            joinRequests = listOf(
                ClanJoinRequestSnapshot(
                    userId = "applicant",
                    displayName = "Người xin vào",
                    playerCode = "PLAYER01",
                    requestedAtEpochMillis = 1L
                )
            )
        )

        composeRule.setContent {
            FastToWinTheme {
                ClanScreen(
                    serverUrl = "ws://127.0.0.1:8080/game",
                    currentUserId = "owner",
                    myClanId = clan.id,
                    clanList = emptyList(),
                    pendingJoinClanIds = emptySet(),
                    currentClan = clan,
                    notice = null,
                    onCreateClan = { _, _ -> },
                    onJoinClan = {},
                    onLeaveClan = {},
                    onSearch = {},
                    onKickMember = { _, _ -> },
                    onRespondJoinRequest = { clanId, userId, accept ->
                        approval = Triple(clanId, userId, accept)
                    },
                    onUpdateLogo = { _, _ -> },
                    onClaimQuest = {},
                    onViewClan = {},
                    onBack = {}
                )
            }
        }

        // Yêu cầu vào bang mở từ ô "Yêu cầu tham gia" (có huy hiệu số), duyệt trên màn riêng.
        composeRule.onNodeWithTag("clan_detail_list")
            .performScrollToNode(hasTestTag("clan_join_requests_entry"))
        composeRule.onNodeWithTag("clan_join_requests_entry").performClick()
        composeRule.onNodeWithTag("clan_join_requests_screen").assertIsDisplayed()
        composeRule.onNodeWithText("Người xin vào").assertIsDisplayed()
        composeRule.onNodeWithTag("clan_join_approve:applicant").performClick()
        composeRule.runOnIdle {
            assertEquals(Triple("clan-a", "applicant", true), approval)
        }
    }

    @Test
    fun playerCanCreateClanFromArcadeDialog() {
        var createdClan: Pair<String, String>? = null

        composeRule.setContent {
            FastToWinTheme {
                ClanScreen(
                    serverUrl = "ws://127.0.0.1:8080/game",
                    currentUserId = "player",
                    myClanId = null,
                    clanList = emptyList(),
                    pendingJoinClanIds = emptySet(),
                    currentClan = null,
                    notice = null,
                    gold = 10_000,
                    gems = 100,
                    playerLevel = 10,
                    onCreateClan = { name, description -> createdClan = name to description },
                    onJoinClan = {},
                    onLeaveClan = {},
                    onSearch = {},
                    onKickMember = { _, _ -> },
                    onRespondJoinRequest = { _, _, _ -> },
                    onUpdateLogo = { _, _ -> },
                    onClaimQuest = {},
                    onViewClan = {},
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("open_create_clan").performClick()
        composeRule.onNodeWithTag("create_clan_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("create_clan_name").performTextInput("Tia Chớp")
        composeRule.onNodeWithTag("create_clan_description").performTextInput("Nhanh và chính xác")
        // Bàn phím thu nhỏ hộp thoại; đóng nó để nút không bị đẩy ra ngoài vùng nhìn khi chạm.
        closeSoftKeyboard()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("create_clan_submit").performScrollTo().assertIsEnabled().performClick()

        composeRule.runOnIdle {
            assertEquals("Tia Chớp" to "Nhanh và chính xác", createdClan)
        }
    }

    @Test
    fun createClanShowsBothCostsAndDisablesSubmitWhenEitherBalanceIsMissing() {
        composeRule.setContent {
            FastToWinTheme {
                ClanScreen(
                    serverUrl = "ws://127.0.0.1:8080/game",
                    currentUserId = "player",
                    myClanId = null,
                    clanList = emptyList(),
                    pendingJoinClanIds = emptySet(),
                    currentClan = null,
                    notice = null,
                    gold = 10_000,
                    gems = 99,
                    playerLevel = 10,
                    onCreateClan = { _, _ -> },
                    onJoinClan = {}, onLeaveClan = {}, onSearch = {},
                    onKickMember = { _, _ -> },
                    onRespondJoinRequest = { _, _, _ -> },
                    onUpdateLogo = { _, _ -> }, onClaimQuest = {}, onViewClan = {}, onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("open_create_clan").performClick()
        composeRule.onNodeWithTag("create_clan_cost").assertIsDisplayed()
        composeRule.onNodeWithTag("create_clan_name").performTextInput("Thiếu Gem")
        composeRule.onNodeWithTag("create_clan_submit").assertIsNotEnabled()
    }

    @Test
    fun richPlayerCannotCreateBeforeLevelTenAndCanCreateWhenProfileLevelUpdates() {
        val level = mutableIntStateOf(9)
        var created: Pair<String, String>? = null
        composeRule.setContent {
            ProvideLocalization(AppLanguage.VIETNAMESE) {
                FastToWinTheme {
                    CreateClanDialog(gold = 10_000, gems = 100, playerLevel = level.intValue,
                        onDismiss = {}, onCreate = { name, description -> created = name to description })
                }
            }
        }
        composeRule.onNodeWithTag("create_clan_name").performTextInput("Bang cấp mười")
        composeRule.onNodeWithTag("create_clan_level_requirement").performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("create_clan_submit").performScrollTo().assertIsNotEnabled()
        composeRule.runOnIdle { level.intValue = 10 }
        composeRule.onNodeWithTag("create_clan_submit").performScrollTo().assertIsEnabled().performClick()
        composeRule.runOnIdle { assertEquals("Bang cấp mười" to "", created) }
    }

    @Test
    fun clanOwnerCanSelectLogoByTappingHero() {
        var selectedLogo: String? = null
        val clan = ClanSnapshot(
            id = "clan-a",
            name = "Bang Tốc Độ",
            description = "Nhanh và chuẩn",
            ownerId = "owner",
            members = listOf(ClanMemberSnapshot("owner", "Bang chủ", ClanRole.LEADER, trophies = 100)),
            trophies = 100,
            logoId = "shield",
            level = 3
        )

        composeRule.setContent {
            FastToWinTheme {
                ClanScreen(
                    serverUrl = "ws://127.0.0.1:8080/game",
                    currentUserId = "owner",
                    myClanId = clan.id,
                    clanList = emptyList(),
                    pendingJoinClanIds = emptySet(),
                    currentClan = clan,
                    notice = null,
                    onCreateClan = { _, _ -> },
                    onJoinClan = {},
                    onLeaveClan = {},
                    onSearch = {},
                    onKickMember = { _, _ -> },
                    onRespondJoinRequest = { _, _, _ -> },
                    onUpdateLogo = { _, logoId -> selectedLogo = logoId },
                    onClaimQuest = {},
                    onViewClan = {},
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription("Chọn logo bang").performClick()
        composeRule.onNodeWithTag("clan_logo_dialog").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Logo Song kiếm").performClick()

        composeRule.runOnIdle { assertEquals("sword", selectedLogo) }
    }

    @Test
    fun clanOwnerMustConfirmBeforeKickingMember() {
        var kickedMember: Pair<String, String>? = null
        val clan = ClanSnapshot(
            id = "clan-a",
            name = "Bang Tốc Độ",
            description = "Nhanh và chuẩn",
            ownerId = "owner",
            members = listOf(
                ClanMemberSnapshot("owner", "Bang chủ", ClanRole.LEADER, trophies = 100),
                ClanMemberSnapshot("member", "Thành viên thử", ClanRole.MEMBER, trophies = 25)
            ),
            trophies = 125
        )

        composeRule.setContent {
            FastToWinTheme {
                ClanScreen(
                    serverUrl = "ws://127.0.0.1:8080/game",
                    currentUserId = "owner",
                    myClanId = clan.id,
                    clanList = emptyList(),
                    pendingJoinClanIds = emptySet(),
                    currentClan = clan,
                    notice = null,
                    onCreateClan = { _, _ -> },
                    onJoinClan = {},
                    onLeaveClan = {},
                    onSearch = {},
                    onKickMember = { clanId, memberId -> kickedMember = clanId to memberId },
                    onRespondJoinRequest = { _, _, _ -> },
                    onUpdateLogo = { _, _ -> },
                    onClaimQuest = {},
                    onViewClan = {},
                    onBack = {}
                )
            }
        }

        // Nút ba chấm của dòng thành viên mở bảng thao tác có lệnh mời rời bang.
        composeRule.onNodeWithTag("clan_detail_list")
            .performScrollToNode(hasContentDescription("Thao tác với Thành viên thử"))
        composeRule.onNodeWithContentDescription("Thao tác với Thành viên thử").performClick()
        composeRule.onNodeWithTag("clan_kick:member").performClick()
        composeRule.onNodeWithTag("kick_clan_member_dialog").assertIsDisplayed()
        composeRule.runOnIdle { assertEquals(null, kickedMember) }

        composeRule.onNodeWithTag("confirm_kick_clan_member").performClick()
        composeRule.runOnIdle { assertEquals("clan-a" to "member", kickedMember) }
    }

    @Test
    fun clanMemberMustConfirmBeforeLeavingClan() {
        var leftClan = false
        val clan = ClanSnapshot(
            id = "clan-a",
            name = "Bang Tốc Độ",
            description = "Nhanh và chuẩn",
            ownerId = "owner",
            members = listOf(
                ClanMemberSnapshot("owner", "Bang chủ", ClanRole.LEADER, trophies = 100),
                ClanMemberSnapshot("member", "Thành viên", ClanRole.MEMBER, trophies = 25)
            ),
            trophies = 125
        )

        // Rời bang nằm trong menu ⋮ ở thanh tiêu đề; nút ⋮ tăng settingsRequest để mở menu.
        val menuRequest = androidx.compose.runtime.mutableStateOf(0)
        composeRule.setContent {
            FastToWinTheme {
                ClanScreen(
                    serverUrl = "ws://127.0.0.1:8080/game",
                    currentUserId = "member",
                    myClanId = clan.id,
                    clanList = emptyList(),
                    pendingJoinClanIds = emptySet(),
                    currentClan = clan,
                    notice = null,
                    onCreateClan = { _, _ -> },
                    onJoinClan = {},
                    onLeaveClan = { leftClan = true },
                    onSearch = {},
                    onKickMember = { _, _ -> },
                    onRespondJoinRequest = { _, _, _ -> },
                    onUpdateLogo = { _, _ -> },
                    onClaimQuest = {},
                    onViewClan = {},
                    onBack = {},
                    settingsRequest = menuRequest.value
                )
            }
        }

        composeRule.runOnIdle { menuRequest.value += 1 }
        composeRule.onNodeWithTag("leave_clan").performClick()
        composeRule.runOnIdle { assertEquals(false, leftClan) }
        composeRule.onNodeWithTag("leave_clan_confirmation_dialog").assertIsDisplayed()

        composeRule.onNodeWithTag("confirm_leave_clan").performClick()
        composeRule.runOnIdle { assertEquals(true, leftClan) }
    }

    @Test
    fun clanMemberPreviewsDonationBeforeConfirmingIt() {
        var donation: Pair<ClanDonationCurrency, Int>? = null
        val clan = ClanSnapshot(
            id = "clan-a",
            name = "Bang Tốc Độ",
            description = "Nhanh và chuẩn",
            ownerId = "owner",
            members = listOf(
                ClanMemberSnapshot("member", "Thành viên", ClanRole.MEMBER, trophies = 25)
            ),
            trophies = 25,
            level = 1,
            experiencePoints = 200,
            currentLevelExperience = 200,
            nextLevelExperience = 1_000
        )

        composeRule.setContent {
            FastToWinTheme {
                ClanScreen(
                    serverUrl = "ws://127.0.0.1:8080/game",
                    currentUserId = "member",
                    myClanId = clan.id,
                    clanList = emptyList(),
                    pendingJoinClanIds = emptySet(),
                    currentClan = clan,
                    notice = null,
                    onCreateClan = { _, _ -> },
                    onJoinClan = {},
                    onLeaveClan = {},
                    onSearch = {},
                    onKickMember = { _, _ -> },
                    onRespondJoinRequest = { _, _, _ -> },
                    onUpdateLogo = { _, _ -> },
                    onClaimQuest = {},
                    onViewClan = {},
                    onBack = {},
                    gold = 500,
                    gems = 2,
                    onDonate = { _, currency, amount -> donation = currency to amount }
                )
            }
        }

        composeRule.onNodeWithTag("open_clan_donation").performScrollTo().performClick()
        composeRule.onNodeWithTag("clan_donation_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("donate_gold_500").performClick()
        composeRule.runOnIdle { assertEquals(null, donation) }
        composeRule.onNodeWithTag("confirm_clan_donation").performClick()
        composeRule.runOnIdle { assertEquals(ClanDonationCurrency.GOLD to 500, donation) }
    }

    @Test
    fun visitorOpeningAClanFromTheLeaderboardMustRequestToJoin() {
        var requestedClanId: String? = null
        val pending = mutableStateOf(emptySet<String>())
        val clan = ClanSnapshot(
            id = "clan-a",
            name = "Bang Tốc Độ",
            description = "Nhanh và chuẩn",
            ownerId = "owner",
            members = listOf(ClanMemberSnapshot("owner", "Bang chủ", ClanRole.LEADER, trophies = 25)),
            trophies = 25,
            level = 1,
            experiencePoints = 200,
            currentLevelExperience = 200,
            nextLevelExperience = 1_000
        )

        composeRule.setContent {
            FastToWinTheme {
                ClanScreen(
                    serverUrl = "ws://127.0.0.1:8080/game",
                    currentUserId = "visitor",
                    myClanId = null,
                    clanList = emptyList(),
                    pendingJoinClanIds = pending.value,
                    currentClan = clan,
                    notice = null,
                    onCreateClan = { _, _ -> },
                    onJoinClan = { requestedClanId = it },
                    onLeaveClan = {},
                    onSearch = {},
                    onKickMember = { _, _ -> },
                    onRespondJoinRequest = { _, _, _ -> },
                    onUpdateLogo = { _, _ -> },
                    onClaimQuest = {},
                    onViewClan = {},
                    onBack = {},
                    viewedClanId = clan.id
                )
            }
        }

        // A visitor sees the clan but has no member actions.
        composeRule.onAllNodesWithTag("open_clan_donation").assertCountEquals(0)
        composeRule.onAllNodesWithTag("leave_clan").assertCountEquals(0)
        composeRule.onNodeWithTag("clan_view_join").assertIsDisplayed().performClick()
        composeRule.runOnIdle { assertEquals("clan-a", requestedClanId) }
        pending.value = setOf("clan-a")
        composeRule.onNodeWithTag("clan_view_join_pending").assertIsDisplayed()
        composeRule.onAllNodesWithTag("clan_view_join").assertCountEquals(0)
    }
}
