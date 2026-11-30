package com.hienthai.fastowin

import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.hienthai.fastowin.data.preferences.AppPreferences
import com.hienthai.fastowin.navigation.GameMode
import com.hienthai.fastowin.platform.ResultShareContent
import com.hienthai.fastowin.protocol.MatchType
import com.hienthai.fastowin.protocol.PlayerProfileSnapshot
import com.hienthai.fastowin.protocol.GameModeStatisticsSnapshot
import com.hienthai.fastowin.protocol.ProtocolGameMode
import com.hienthai.fastowin.protocol.DailyCheckInSnapshot
import com.hienthai.fastowin.protocol.PlayerProgressionSnapshot
import com.hienthai.fastowin.protocol.MissionSnapshot
import com.hienthai.fastowin.protocol.GemPackageSnapshot
import com.hienthai.fastowin.protocol.StorePlatform
import com.hienthai.fastowin.platform.StoreBillingState
import com.hienthai.fastowin.platform.StoreProductPrice
import com.hienthai.fastowin.state.AuthStage
import com.hienthai.fastowin.state.AuthState
import com.hienthai.fastowin.state.AvailableRoom
import com.hienthai.fastowin.state.ConnectionStatus
import com.hienthai.fastowin.state.GameState
import com.hienthai.fastowin.state.LobbyStage
import com.hienthai.fastowin.state.PlayerState
import com.hienthai.fastowin.state.PracticeChallenge
import com.hienthai.fastowin.state.createPracticeChallenge
import com.hienthai.fastowin.ui.screens.AuthScreen
import com.hienthai.fastowin.ui.screens.GameScreen
import com.hienthai.fastowin.ui.screens.LobbyScreen
import com.hienthai.fastowin.ui.screens.ProfileScreen
import com.hienthai.fastowin.ui.screens.ProfileSection
import com.hienthai.fastowin.ui.screens.ProfileSectionScreen
import com.hienthai.fastowin.ui.screens.ResultScreen
import com.hienthai.fastowin.ui.screens.ShopScreen
import com.hienthai.fastowin.ui.screens.PracticeLauncherDialog
import com.hienthai.fastowin.ui.screens.TournamentScreen
import com.hienthai.fastowin.ui.theme.FastToWinTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File
import kotlin.math.abs

@OptIn(ExperimentalTestApi::class)
class CriticalFlowsUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun login_acceptsKeyboardInputAndSubmitsCredentials() {
        var submittedEmail: String? = null
        var submittedPassword: String? = null
        composeRule.setContent {
            FastToWinTheme {
                AuthScreen(
                    state = AuthState(stage = AuthStage.LOGIN),
                    onOpenLogin = {},
                    onOpenRegister = {},
                    onOpenPasswordReset = {},
                    onPlayAsGuest = {},
                    onLogin = { email, password ->
                        submittedEmail = email
                        submittedPassword = password
                    },
                    onRegister = { _, _, _, _ -> },
                    onUpgradeGuest = { _, _ -> },
                    onRequestPasswordReset = {},
                    onConfirmPasswordReset = { _, _, _ -> },
                    onRequestEmailVerification = {},
                    onConfirmEmailVerification = {},
                    onBack = {},
                    onCancelUpgrade = {},
                    onCancelEmailVerification = {}
                )
            }
        }

        composeRule.onNodeWithTag("auth_email").performTextInput("hien@example.com")
        composeRule.onNodeWithTag("auth_password").performTextInput("12345678")
        composeRule.onNodeWithTag("auth_password").performImeAction()
        composeRule.onNodeWithTag("auth_login_submit")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) { submittedEmail != null }

        composeRule.runOnIdle {
            assertEquals("hien@example.com", submittedEmail)
            assertEquals("12345678", submittedPassword)
        }
    }

    @Test
    fun home_quickMatchOpensModePickerAndChoosesOrderMode() {
        var selectedMode: GameMode? = null
        var selectedMatchType: MatchType? = null
        composeRule.setContent {
            FastToWinTheme {
                TestLobby(
                    state = homeState(),
                    onStartMatchmaking = { mode, matchType ->
                        selectedMode = mode
                        selectedMatchType = matchType
                    }
                )
            }
        }

        composeRule.onNodeWithTag("home_screen").assertIsDisplayed()
        // "Chơi ngay" mở màn Chọn chế độ (thiết kế A1) ở tab Đấu thường; chọn Xếp hạng, Cổ điển rồi CHƠI.
        composeRule.onNodeWithTag("home_quick_match").performClick()
        composeRule.onNodeWithTag("mode_select_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("play_kind:CASUAL").assertIsSelected()
        composeRule.onNodeWithTag("play_kind:RANKED").performClick()
        composeRule.onNodeWithTag("game_mode:ORDER").performClick()
        composeRule.onNodeWithTag("mode_select_play").performClick()

        composeRule.runOnIdle {
            assertEquals(GameMode.ORDER, selectedMode)
            assertEquals(MatchType.RANKED, selectedMatchType)
        }
    }

    @Test
    fun home_showsMissionsAndMonthlyCheckInAndClaimsToday() {
        var claims = 0
        var missionOpens = 0
        var openedMonth: String? = null
        composeRule.setContent {
            FastToWinTheme {
                TestLobby(
                    state = homeState(),
                    onClaimDailyCheckIn = { claims++ },
                    onOpenMissions = { missionOpens++ },
                    claimableMissionCount = 3,
                    onOpenCheckInDetails = { openedMonth = it }
                )
            }
        }

        composeRule.onNodeWithTag("home_missions").performScrollTo()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "3 nhiệm vụ đã hoàn thành chưa nhận thưởng"))
            .performClick()
        // A1: lịch điểm danh mở từ ô "Điểm danh" cạnh linh vật.
        composeRule.onNodeWithTag("home_check_in").performScrollTo().performClick()
        composeRule.onNodeWithTag("daily_check_in_reward:31").assertDoesNotExist()
        composeRule.onNodeWithTag("daily_check_in_details").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("Tháng trước").performScrollTo().performClick()
        composeRule.onNodeWithTag("daily_check_in_details").performScrollTo().performClick()
        composeRule.onNodeWithTag("daily_check_in_claim").performScrollTo().performClick()
        composeRule.onNodeWithTag("daily_check_in_calendar").assertExists()

        composeRule.runOnIdle {
            assertEquals(1, claims)
            assertEquals(1, missionOpens)
            assertEquals("2026-07", openedMonth)
        }
    }

    @Test
    fun practiceLauncher_opensAValidSharedChallengeCode() {
        var openedChallenge: PracticeChallenge? = null
        val expected = createPracticeChallenge(GameMode.RANDOM_TARGET, seed = 0x12345678)
        composeRule.setContent {
            FastToWinTheme {
                PracticeLauncherDialog(
                    onDismiss = {},
                    onStartNew = {},
                    onOpenChallenge = { openedChallenge = it },
                    playerLevel = 12
                )
            }
        }

        composeRule.onNodeWithTag("challenge_input").performTextInput(expected.code.lowercase())
        // Bàn phím thu nhỏ hộp thoại; đóng nó để nút không bị đẩy ra ngoài vùng nhìn khi chạm.
        closeSoftKeyboard()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("challenge_open").performScrollTo().assertIsEnabled().performClick()

        composeRule.runOnIdle { assertEquals(expected, openedChallenge) }
    }

    @Test
    fun practiceLauncher_keepsDifficultyUnlockProgression() {
        var openedChallenge: PracticeChallenge? = null
        val locked = createPracticeChallenge(GameMode.COMBO, seed = 1234)
        composeRule.setContent {
            FastToWinTheme {
                PracticeLauncherDialog(
                    onDismiss = {},
                    onStartNew = {},
                    onOpenChallenge = { openedChallenge = it },
                    playerLevel = 1
                )
            }
        }

        composeRule.onNodeWithTag("challenge_input").performTextInput(locked.code)
        // Bàn phím thu nhỏ hộp thoại; đóng nó để nút không bị đẩy ra ngoài vùng nhìn khi chạm.
        closeSoftKeyboard()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("challenge_open").performScrollTo().assertIsEnabled().performClick()

        composeRule.onNodeWithText("Chế độ Combo mở khóa ở cấp 12.")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.runOnIdle { assertEquals(null, openedChallenge) }
    }

    @Test
    fun tournament_createSubmitsNameAndMode() {
        var submittedName: String? = null
        var submittedMode: GameMode? = null
        var submittedMaxPlayers: Int? = null
        composeRule.setContent {
            FastToWinTheme {
                TournamentScreen(
                    state = GameState(
                        connectionStatus = ConnectionStatus.CONNECTED,
                        player = PlayerState("Hiền", id = "player-hien"),
                        profile = PlayerProfileSnapshot(
                            userId = "player-hien",
                            displayName = "Hiền",
                            playerCode = "HIEN001",
                            progression = PlayerProgressionSnapshot(level = 20)
                        )
                    ),
                    onBack = {},
                    onCreate = { name, mode, _, maxPlayers, _ ->
                        submittedName = name
                        submittedMode = mode
                        submittedMaxPlayers = maxPlayers
                    },
                    onInvite = {},
                    onRespondInvitation = { _, _ -> },
                    onStart = {},
                    onLeave = {},
                    onOpenFriendProfile = {}
                )
            }
        }

        composeRule.onNodeWithTag("tournament_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("open_create_tournament").performScrollTo().performClick()
        composeRule.onNodeWithTag("tournament_name").performScrollTo().performTextInput("Cúp cuối tuần")
        composeRule.onNodeWithTag("tournament_size_16").performScrollTo().performClick()
        composeRule.onNodeWithTag("create_tournament")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        composeRule.runOnIdle {
            assertEquals("Cúp cuối tuần", submittedName)
            assertEquals(GameMode.ORDER, submittedMode)
            assertEquals(16, submittedMaxPlayers)
        }
    }

    @Test
    fun profile_doesNotShowDailyCheckInSection() {
        composeRule.setContent {
            FastToWinTheme {
                ProfileScreen(
                    serverUrl = "",
                    state = GameState(
                        profile = PlayerProfileSnapshot(
                            userId = "player-hien",
                            displayName = "Hiền",
                            playerCode = "HIEN001",
                            progression = PlayerProgressionSnapshot(
                                dailyMissions = listOf(
                                    MissionSnapshot(
                                        code = "DAILY_PLAY_3",
                                        title = "Chơi 3 trận hôm nay",
                                        progress = 3,
                                        target = 3,
                                        completed = true,
                                        rewardXp = 20
                                    )
                                ),
                                dailyCheckIn = DailyCheckInSnapshot(
                                    bestStreak = 30,
                                    totalCheckIns = 50,
                                    todayDate = "2026-08-17",
                                    historyDates = listOf("2026-08-15", "2026-08-16", "2026-08-17")
                                )
                            )
                        )
                    ),
                    onBack = {},
                    onRefresh = {},
                    onOpenMatchDetail = {},
                    onCloseMatchDetail = {},
                    onEquipCosmetics = { _, _ -> },
                    onClaimMissionReward = {},
                    onSave = { _, _, _ -> },
                    canEdit = true,
                    isAccountLoading = false,
                    accountError = null,
                    accountNotice = null,
                    accountSessions = emptyList(),
                    areSessionsLoading = false,
                    onChangePassword = { _, _ -> },
                    onDeleteAccount = {},
                    onClearAccountFeedback = {},
                    onLoadSessions = {},
                    onRevokeSession = {},
                    onRevokeAllSessions = {},
                    onLogout = {}
                )
            }
        }

        assertTrue(composeRule.onAllNodesWithTag("daily_check_in_milestones").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("daily_check_in_calendar").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("profile_daily_check_in_strip").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("profile_section_missions").assertDoesNotExist()
        composeRule.onNodeWithTag("profile_section_daily_check_in").assertDoesNotExist()
    }

    @Test
    fun profile_showsStatisticsForEachPlayedGameMode() {
        val profile = PlayerProfileSnapshot(
            userId = "player-hien",
            displayName = "Hiền",
            playerCode = "HIEN001",
            modeStatistics = listOf(
                GameModeStatisticsSnapshot(
                    gameMode = ProtocolGameMode.ORDER,
                    totalMatches = 10,
                    wins = 6,
                    losses = 3,
                    draws = 1,
                    highestScore = 50,
                    averageScore = 34
                )
            )
        )
        composeRule.setContent {
            FastToWinTheme {
                ProfileSectionScreen(
                    state = GameState(profile = profile),
                    profile = profile,
                    section = ProfileSection.STATISTICS,
                    isExternalProfile = false,
                    canEdit = true,
                    onBack = {},
                    onRefresh = {},
                    onOpenMatchDetail = {},
                    onCloseMatchDetail = {},
                    onEquipCosmetics = { _, _ -> },
                    onClaimMissionReward = {},
                    onSave = { _, _ -> },
                    onOpenNotifications = {}
                )
            }
        }

        composeRule.onNodeWithTag("mode_statistics:ORDER").performScrollTo().assertIsDisplayed()
        // Dòng chế độ A1: số trận · tỉ lệ thắng, điểm cao nhất ở bên phải.
        composeRule.onNodeWithText("10 trận · thắng 60%", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Điểm cao 50", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun shop_usesGameFriendlyLabelsAndGemCopy() {
        var purchasedProductId: String? = null
        val gemPackage = GemPackageSnapshot("fasttowin_gems_80", "Gói Tân binh", 80)
        composeRule.setContent {
            FastToWinTheme {
                ShopScreen(
                    progression = PlayerProgressionSnapshot(gold = 2_000, gems = 25),
                    onClose = {},
                    gemPackages = listOf(gemPackage),
                    billingState = StoreBillingState(
                        platform = StorePlatform.GOOGLE_PLAY,
                        isReady = true,
                        isSandboxFallback = true,
                        prices = mapOf(
                            gemPackage.productId to StoreProductPrice(gemPackage.productId, "Sandbox")
                        )
                    ),
                    onBuyGems = { purchasedProductId = it }
                )
            }
        }

        composeRule.onNodeWithTag("shop_tab:GEMS").assertIsDisplayed()
        composeRule.onNodeWithTag("shop_tab:GOLD").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("shop_tab:CARD_BACK").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("shop_tab:BOARD_SKIN").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("shop_tab:FRAME").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("shop_tab:EMOJI").fetchSemanticsNodes().isEmpty())
        val shopTabWidths = listOf("GEMS", "GOLD").map { tab ->
            composeRule.onNodeWithTag("shop_tab:$tab").fetchSemanticsNode().boundsInRoot.width
        }
        assertTrue(shopTabWidths.all { width -> abs(width - shopTabWidths.first()) <= 1f })
        composeRule.onNodeWithTag("shop_tab:GEMS").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("80 Gem").assertIsDisplayed()
        composeRule.onNodeWithText("Sandbox").performClick()
        // Thiết kế A1: bảng xác nhận trước khi mở thanh toán của cửa hàng ứng dụng.
        composeRule.runOnIdle { assertEquals(null, purchasedProductId) }
        composeRule.onNodeWithText("MUA · Sandbox").assertIsDisplayed()
        composeRule.onNodeWithTag("gem_purchase_confirm").performClick()
        composeRule.runOnIdle { assertEquals(gemPackage.productId, purchasedProductId) }
    }

    @Test
    fun shop_categoryTabs_keepCompactFixedHeight() {
        composeRule.setContent {
            FastToWinTheme {
                ShopScreen(
                    progression = PlayerProgressionSnapshot(gold = 2_000, gems = 25),
                    onClose = {}
                )
            }
        }

        val density = InstrumentationRegistry.getInstrumentation()
            .targetContext.resources.displayMetrics.density
        val expectedHeightPx = 48f * density
        val shopTabHeights = listOf("GEMS", "GOLD").map { tab ->
            composeRule.onNodeWithTag("shop_tab:$tab").fetchSemanticsNode().boundsInRoot.height
        }

        assertTrue(
            "Shop tabs must stay at 48dp instead of matching the available screen height: $shopTabHeights",
            shopTabHeights.all { height -> abs(height - expectedHeightPx) <= 1f }
        )
    }

    @Test
    fun shop_goldTabShowsOffersAndConfirmsAffordableExchange() {
        var exchangedOfferId: String? = null
        composeRule.setContent {
            FastToWinTheme {
                ShopScreen(
                    progression = PlayerProgressionSnapshot(gold = 2_000, gems = 25),
                    onExchangeGold = { exchangedOfferId = it },
                    onClose = {}
                )
            }
        }

        composeRule.onNodeWithTag("shop_tab:GOLD").performClick()
        // A1: thẻ và nút cao hơn, nên các gói có thể nằm dưới mép màn hình; cuộn tới từng gói.
        listOf("gold_bag", "gold_chest", "gold_vault").forEach { offerId ->
            composeRule.onNodeWithTag("gold_exchange_list").performScrollToNode(hasTestTag("gold_offer:$offerId"))
            composeRule.onNodeWithTag("gold_offer:$offerId").assertIsDisplayed()
        }
        composeRule.onNodeWithTag("gold_exchange_list").performScrollToNode(hasTestTag("gold_exchange:gold_bag"))
        composeRule.onNodeWithTag("gold_exchange:gold_bag").assertIsEnabled().performClick()
        composeRule.onNodeWithTag("gold_exchange_confirmation").assertIsDisplayed()
        composeRule.onNodeWithTag("gold_exchange_confirm").performClick()
        composeRule.runOnIdle { assertEquals("gold_bag", exchangedOfferId) }
    }

    @Test
    fun shop_goldExchangeIsDisabledWhenGemsAreInsufficient() {
        composeRule.setContent {
            FastToWinTheme {
                ShopScreen(
                    progression = PlayerProgressionSnapshot(gold = 0, gems = 5),
                    onClose = {}
                )
            }
        }

        composeRule.onNodeWithTag("shop_tab:GOLD").performClick()
        composeRule.onNodeWithTag("gold_exchange:gold_bag").assertIsNotEnabled()
    }

    @Test
    fun shop_smallPhoneLargeText_keepsExchangeContentWithinViewport() =
        assertResponsiveGoldExchange(width = 360.dp, height = 740.dp, fontScale = 1.6f)

    @Test
    fun shop_largePhone_keepsExchangeContentWithinViewport() =
        assertResponsiveGoldExchange(width = 430.dp, height = 932.dp)

    @Test
    fun shop_tablet_keepsExchangeContentBounded() =
        assertResponsiveGoldExchange(width = 840.dp, height = 1_180.dp)

    @Test
    fun roomBrowser_createsPrivateRoomFromKeyboardInput() {
        var createdRoom: Pair<String, String>? = null
        composeRule.setContent {
            FastToWinTheme {
                TestLobby(
                    state = roomBrowserState(),
                    onCreateRoom = { name, password -> createdRoom = name to password }
                )
            }
        }

        composeRule.onNodeWithTag("create_room_open").performClick()
        composeRule.onNodeWithTag("match_type:CASUAL").performClick()
        composeRule.onNodeWithTag("game_mode:ORDER").performClick()
        withDialogIme("create-private", composeRule.onNodeWithTag("create_room_name"),
            composeRule.onNodeWithTag("create_room_privacy_toggle"), composeRule.onNodeWithTag("create_room_submit")) { ime ->
            composeRule.onNodeWithTag("create_room_name").performTextInput("Phòng của Hiền")
            ime.show()
            composeRule.waitUntil { ime.isSettled(visible = true) }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("create_room_privacy_toggle")
                .performScrollTo().assertFullyVisibleAboveIme().performClick().assertIsSelected()
            composeRule.onNodeWithTag("create_room_password")
                .performScrollTo().assertFullyVisibleAboveIme().performTextInput("12345678")
            composeRule.onNodeWithTag("create_room_submit").performScrollTo().assertFullyVisibleAboveIme()
            composeRule.onNodeWithTag("create_room_password").performImeAction()
            ime.hide()
            composeRule.waitUntil { ime.isSettled(visible = false) }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("create_room_submit")
                .performScrollTo().assertFullyVisibleAboveIme().assertIsEnabled().performClick()

            composeRule.runOnIdle { assertEquals("Phòng của Hiền" to "12345678", createdRoom) }
        }
    }

    @Test
    fun roomBrowser_createsPublicRoomWithoutPassword() {
        var createdRoom: Pair<String, String>? = null
        composeRule.setContent {
            FastToWinTheme {
                TestLobby(
                    state = roomBrowserState(),
                    onCreateRoom = { name, password -> createdRoom = name to password }
                )
            }
        }

        composeRule.onNodeWithTag("create_room_open").performClick()
        composeRule.onNodeWithTag("match_type:CASUAL").performClick()
        composeRule.onNodeWithTag("game_mode:ORDER").performClick()
        withDialogIme("create-public", composeRule.onNodeWithTag("create_room_name"),
            composeRule.onNodeWithTag("create_room_submit")) { ime ->
            composeRule.onNodeWithTag("create_room_name").performTextInput("Phòng công khai")
            ime.show()
            composeRule.waitUntil { ime.isSettled(visible = true) }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("create_room_submit")
                .performScrollTo().assertFullyVisibleAboveIme().assertIsEnabled().performClick()

            composeRule.runOnIdle { assertEquals("Phòng công khai" to "", createdRoom) }
        }
    }

    @Test
    fun roomBrowser_joinsPasswordProtectedRoom() {
        var joinedRoom: Pair<String, String>? = null
        composeRule.setContent {
            FastToWinTheme {
                TestLobby(
                    state = roomBrowserState(),
                    onJoinRoom = { roomId, password -> joinedRoom = roomId to password }
                )
            }
        }

        composeRule.onNodeWithTag("room_item:room-1").performClick()
        withDialogIme("join-private", composeRule.onNodeWithTag("join_room_password"),
            composeRule.onNodeWithTag("join_room_submit")) { ime ->
            composeRule.onNodeWithTag("join_room_password").performTextInput("matkhau")
            ime.show()
            composeRule.waitUntil { ime.isSettled(visible = true) }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("join_room_submit").assertFullyVisibleAboveIme().assertIsEnabled().performClick()

            composeRule.runOnIdle { assertEquals("room-1" to "matkhau", joinedRoom) }
        }
    }

    @Test
    fun roomLink_joinsPublicRoomAfterFreshRoomListLoads() {
        var joinedRoom: Pair<String, String>? = null
        var resolved = false
        composeRule.setContent {
            FastToWinTheme {
                TestLobby(
                    state = roomBrowserState().copy(
                        availableRooms = roomBrowserState().availableRooms.map { it.copy(requiresPassword = false) },
                        roomListVersion = 2,
                        pendingRoomLinkId = "room-1",
                        pendingRoomLinkListVersion = 1
                    ),
                    onJoinRoom = { roomId, password -> joinedRoom = roomId to password },
                    onResolveRoomLink = { resolved = true }
                )
            }
        }

        composeRule.waitUntil { joinedRoom != null }
        composeRule.runOnIdle {
            assertTrue(resolved)
            assertEquals("room-1" to "", joinedRoom)
        }
    }

    @Test
    fun roomLink_promptsForPasswordWithoutPuttingItInTheLink() {
        composeRule.setContent {
            FastToWinTheme {
                TestLobby(
                    state = roomBrowserState().copy(
                        roomListVersion = 2,
                        pendingRoomLinkId = "room-1",
                        pendingRoomLinkListVersion = 1
                    )
                )
            }
        }

        composeRule.onNodeWithTag("join_room_password").assertIsDisplayed()
    }

    @Test
    fun roomWaiting_sharesTheCurrentRoomIdAndName() {
        var sharedRoom: Pair<String, String>? = null
        composeRule.setContent {
            FastToWinTheme {
                TestLobby(
                    state = GameState(
                        lobbyStage = LobbyStage.ROOM_WAITING,
                        connectionStatus = ConnectionStatus.CONNECTED,
                        currentRoomId = "room-123",
                        currentRoomName = "Phòng của Hiền",
                        player = PlayerState("Hiền")
                    ),
                    onShareRoom = { roomId, roomName ->
                        sharedRoom = roomId to roomName
                        Result.success(Unit)
                    }
                )
            }
        }

        composeRule.onNodeWithTag("share_room").performClick()
        composeRule.runOnIdle { assertEquals("room-123" to "Phòng của Hiền", sharedRoom) }
    }

    @Test
    fun game_rendersAllFiftyNumbersWithoutScrolling() {
        val clickedNumbers = mutableListOf<Int>()
        composeRule.setContent {
            FastToWinTheme {
                GameScreen(
                    state = gameState(),
                    onNumberClick = clickedNumbers::add,
                    onFinish = {},
                    preferences = AppPreferences(soundEnabled = false, vibrationEnabled = false)
                )
            }
        }

        composeRule.onNodeWithTag("game_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("avatar_frame:frame_gold").assertIsDisplayed()
        composeRule.onNodeWithTag("avatar_frame:frame_persistent").assertIsDisplayed()
        composeRule.onNodeWithTag("game_number_1").performClick()
        composeRule.onNodeWithTag("game_number_50").assertIsDisplayed()

        composeRule.runOnIdle {
            assertEquals(50, gameState().numbers.size)
            assertEquals(listOf(1), clickedNumbers)
        }
    }

    @Test
    fun game_updatesWrongSelectionMetricWhenSnapshotChanges() {
        val state = mutableStateOf(gameState())
        composeRule.setContent {
            FastToWinTheme {
                GameScreen(
                    state = state.value,
                    onNumberClick = {},
                    onFinish = {},
                    preferences = AppPreferences(soundEnabled = false, vibrationEnabled = false)
                )
            }
        }

        composeRule.onNodeWithText("Đúng 0 · Sai 0", substring = true).assertIsDisplayed()
        composeRule.runOnIdle {
            state.value = state.value.copy(
                player = state.value.player.copy(wrongSelections = 1)
            )
        }
        composeRule.onNodeWithText("Đúng 0 · Sai 1", substring = true).assertIsDisplayed()
    }

    @Test
    fun game_sendsSelectedEmoji() {
        var sentEmoji: String? = null
        composeRule.setContent {
            FastToWinTheme {
                GameScreen(
                    state = gameState(),
                    onNumberClick = {},
                    onFinish = {},
                    onSendEmoji = { sentEmoji = it },
                    preferences = AppPreferences(soundEnabled = false, vibrationEnabled = false)
                )
            }
        }

        composeRule.onNodeWithTag("open_emoji_menu").performClick()
        composeRule.onNodeWithTag("send_emoji:😂").performClick()
        composeRule.runOnIdle { assertEquals("😂", sentEmoji) }
    }

    @Test
    fun result_showsSummaryAndReturnsToLobby() {
        var returnedToLobby = false
        var sharedResult: ResultShareContent? = null
        composeRule.setContent {
            FastToWinTheme {
                ResultScreen(
                    state = resultState(),
                    onRestart = { returnedToLobby = true },
                    onRematch = {},
                    onCancelRematch = {},
                    onDeclineRematch = {},
                    onConnectOpponent = {},
                    onBlockOpponent = {},
                    onShareResult = { sharedResult = it },
                    preferences = AppPreferences(soundEnabled = false, vibrationEnabled = false)
                )
            }
        }

        composeRule.onNodeWithTag("result_screen").assertIsDisplayed()
        composeRule.onNodeWithText("CHIẾN THẮNG!").assertIsDisplayed()
        composeRule.onNodeWithText("Phân tích nhịp chơi").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("share_result").performScrollTo().performClick()
        composeRule.runOnIdle {
            assertEquals("CHIẾN THẮNG!", sharedResult?.result)
            assertEquals("Hiền", sharedResult?.playerName)
            assertEquals(500, sharedResult?.playerScore)
            assertEquals("Hiếu", sharedResult?.opponentName)
            assertEquals(420, sharedResult?.opponentScore)
            assertEquals("Cổ điển", sharedResult?.gameMode)
            assertEquals("0:42", sharedResult?.duration)
            assertEquals("100%", sharedResult?.accuracy)
        }
        composeRule.onNodeWithText("Về sảnh").performScrollTo().performClick()

        composeRule.runOnIdle { assertTrue(returnedToLobby) }
    }

    @Test
    fun result_unequalScoreNeverDisplaysDrawWhenWinnerIsMissing() {
        composeRule.setContent {
            FastToWinTheme {
                ResultScreen(
                    state = GameState(
                        isGameOver = true,
                        player = PlayerState("Hiền", id = "player-hien", score = 21),
                        opponent = PlayerState("Hiếu", id = "player-hieu", score = 29),
                        winnerPlayerId = null
                    ),
                    onRestart = {},
                    onRematch = {},
                    onCancelRematch = {},
                    onDeclineRematch = {},
                    onConnectOpponent = {},
                    onBlockOpponent = {},
                    preferences = AppPreferences(soundEnabled = false, vibrationEnabled = false)
                )
            }
        }

        composeRule.onNodeWithText("THẤT BẠI").assertIsDisplayed()
    }

    @Test
    fun result_forfeitShowsLossInsteadOfReturningStraightToLobby() {
        composeRule.setContent {
            FastToWinTheme {
                ResultScreen(
                    state = GameState(
                        isGameOver = true,
                        didForfeitLastMatch = true,
                        hasOpponent = true,
                        player = PlayerState("Hiền", id = "player-hien", score = 21),
                        opponent = PlayerState("Hiếu", id = "player-hieu", score = 29),
                        winnerPlayerId = "player-hieu"
                    ),
                    onRestart = {},
                    onRematch = {},
                    onCancelRematch = {},
                    onDeclineRematch = {},
                    onConnectOpponent = {},
                    onBlockOpponent = {},
                    preferences = AppPreferences(soundEnabled = false, vibrationEnabled = false)
                )
            }
        }

        composeRule.onNodeWithText("THẤT BẠI").assertIsDisplayed()
        composeRule.onNodeWithText("Bạn đã chủ động rời trận và bị xử thua.").assertIsDisplayed()
        composeRule.onNodeWithText("Tái đấu").performScrollTo().assertIsEnabled()
    }

    @Test
    fun result_rematchInviteDisablesUntilOpponentResponds() {
        val state = mutableStateOf(resultState())
        composeRule.setContent {
            FastToWinTheme {
                ResultScreen(
                    state = state.value,
                    onRestart = {},
                    onRematch = {
                        state.value = state.value.copy(isRematchActionPending = true)
                    },
                    onCancelRematch = {},
                    onDeclineRematch = {},
                    onConnectOpponent = {},
                    onBlockOpponent = {},
                    preferences = AppPreferences(soundEnabled = false, vibrationEnabled = false)
                )
            }
        }

        composeRule.onNodeWithTag("result_rematch_action")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()
        composeRule.onNodeWithTag("result_rematch_action").assertIsNotEnabled()

        composeRule.runOnIdle {
            state.value = state.value.copy(
                isRematchActionPending = false,
                isRematchRequestedByMe = true
            )
        }
        composeRule.onNodeWithTag("result_rematch_action").assertIsNotEnabled()

        composeRule.runOnIdle {
            state.value = state.value.copy(
                isRematchRequestedByMe = false,
                rematchNotice = "Đối thủ đã từ chối đấu lại."
            )
        }
        composeRule.onNodeWithTag("result_rematch_action").assertIsEnabled()

        composeRule.onNodeWithTag("result_rematch_action").performClick()
        composeRule.runOnIdle {
            state.value = state.value.copy(
                isRematchActionPending = false,
                isRematchRequestedByMe = true,
                rematchExpiresAtEpochMillis = Long.MAX_VALUE
            )
        }
        composeRule.onNodeWithTag("result_rematch_action").assertIsNotEnabled()

        composeRule.runOnIdle {
            state.value = state.value.copy(
                isRematchRequestedByMe = false,
                rematchExpiresAtEpochMillis = null,
                rematchNotice = "Yêu cầu đấu lại đã hết thời gian."
            )
        }
        composeRule.onNodeWithText("Yêu cầu đấu lại đã hết thời gian.").assertIsDisplayed()
        composeRule.onNodeWithTag("result_rematch_action").assertIsEnabled()
    }

    @Test
    fun result_receivedRematchInviteShowsImmediateDialog() {
        var accepted = false
        var declined = false
        composeRule.setContent {
            FastToWinTheme {
                ResultScreen(
                    state = resultState().copy(isRematchRequestedByOpponent = true),
                    onRestart = {},
                    onRematch = { accepted = true },
                    onCancelRematch = {},
                    onDeclineRematch = { declined = true },
                    onConnectOpponent = {},
                    onBlockOpponent = {},
                    preferences = AppPreferences(soundEnabled = false, vibrationEnabled = false)
                )
            }
        }

        composeRule.onNodeWithText("MỜI ĐẤU LẠI").assertIsDisplayed()
        composeRule.onNodeWithText("Hiếu muốn đấu lại với bạn.").assertIsDisplayed()
        composeRule.onNodeWithTag("accept_rematch").assertIsEnabled().performClick()
        composeRule.runOnIdle {
            assertTrue(accepted)
            assertTrue(!declined)
        }
    }

    @Test
    fun result_shareCreatesPngForSystemShareSheet() {
        val shareDirectory = File(
            InstrumentationRegistry.getInstrumentation().targetContext.cacheDir,
            "shared_results"
        )
        shareDirectory.listFiles()?.filter { it.isFile }?.forEach(File::delete)
        composeRule.setContent {
            FastToWinTheme {
                ResultScreen(
                    state = resultState(),
                    onRestart = {},
                    onRematch = {},
                    onCancelRematch = {},
                    onDeclineRematch = {},
                    onConnectOpponent = {},
                    onBlockOpponent = {},
                    preferences = AppPreferences(soundEnabled = false, vibrationEnabled = false)
                )
            }
        }

        composeRule.onNodeWithTag("share_result").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            shareDirectory.listFiles()?.any { it.extension == "png" && it.length() > 0L } == true
        }
    }

    private fun homeState() = GameState(
        lobbyStage = LobbyStage.SELECT_MODE,
        connectionStatus = ConnectionStatus.CONNECTED,
        player = PlayerState("Hiền"),
        profile = PlayerProfileSnapshot(
            userId = "player-hien",
            displayName = "Hiền",
            playerCode = "HIEN001",
            progression = PlayerProgressionSnapshot(
                dailyCheckIn = DailyCheckInSnapshot(
                    claimedToday = false,
                    cycleDay = 1,
                    todayRewardXp = 5,
                    todayDate = "2026-08-17"
                )
            )
        )
    )

    private fun roomBrowserState() = GameState(
        lobbyStage = LobbyStage.ROOM_BROWSER,
        connectionStatus = ConnectionStatus.CONNECTED,
        player = PlayerState("Hiền"),
        availableRooms = listOf(
            AvailableRoom(
                id = "room-1",
                name = "Phòng thử nghiệm",
                hostName = "Hiếu",
                gameMode = GameMode.ORDER,
                requiresPassword = true,
                lastSeenAtMillis = 1L
            )
        )
    )

    private fun gameState() = GameState(
        numbers = (1..50).toList(),
        currentTarget = 1,
        connectionStatus = ConnectionStatus.CONNECTED,
        currentRoomName = "Phòng kiểm thử",
        player = PlayerState("Hiền", score = 0, avatarId = "crown", frameId = "frame_gold"),
        opponent = PlayerState("Hiếu", score = 0, avatarId = "target", frameId = "frame_persistent")
    )

    private fun resultState() = GameState(
        isGameOver = true,
        hasOpponent = true,
        lastMatchDurationMillis = 42_000,
        player = PlayerState(
            "Hiền",
            score = 500,
            correctSelections = 50,
            wrongSelections = 0,
            averageReactionMillis = 650,
            fastestSegmentStart = 21,
            fastestSegmentEnd = 30,
            fastestSegmentAverageMillis = 480,
            slowestSegmentStart = 41,
            slowestSegmentEnd = 50,
            slowestSegmentAverageMillis = 820
        ),
        opponent = PlayerState("Hiếu", score = 420)
    )

    private fun assertResponsiveGoldExchange(
        width: Dp,
        height: Dp,
        fontScale: Float = 1f
    ) {
        composeRule.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(width, height)) then
                    DeviceConfigurationOverride.FontScale(fontScale)
            ) {
                FastToWinTheme {
                    ShopScreen(
                        progression = PlayerProgressionSnapshot(gold = 2_000, gems = 250),
                        onClose = {}
                    )
                }
            }
        }

        val tabBounds = listOf("GEMS", "GOLD").map { tab ->
            composeRule.onNodeWithTag("shop_tab:$tab").fetchSemanticsNode().boundsInRoot
        }
        assertTrue(tabBounds.all { bounds -> abs(bounds.height - tabBounds.first().height) <= 1f })
        assertTrue(tabBounds.maxOf { it.right } <= with(composeRule.density) { width.toPx() } + 1f)

        composeRule.onNodeWithTag("shop_tab:GOLD").performClick()
        composeRule.onNodeWithTag("gold_exchange_list")
            .performScrollToNode(hasTestTag("gold_offer:gold_bag"))
        val offer = composeRule.onNodeWithTag("gold_offer:gold_bag")
        offer.assertIsDisplayed()
        val offerBounds = offer.fetchSemanticsNode().boundsInRoot
        assertTrue(offerBounds.left >= -1f)
        assertTrue(offerBounds.right <= with(composeRule.density) { width.toPx() } + 1f)

        composeRule.onNodeWithTag("gold_exchange:gold_bag")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        val dialogBounds = composeRule
            .onNodeWithTag("gold_exchange_confirmation")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot
        // Android Dialog uses a separate platform window, so ForcedSize only constrains
        // the screen content behind it. Validate the dialog against its real host window.
        val displayMetrics = InstrumentationRegistry.getInstrumentation()
            .targetContext.resources.displayMetrics
        // Thiết kế A1: xác nhận đổi là bảng trượt từ đáy, rộng tối đa bằng cửa sổ.
        val expectedMaxDialogWidth = displayMetrics.widthPixels.toFloat()
        val expectedMaxDialogHeight = with(composeRule.density) {
            displayMetrics.heightPixels - 24.dp.toPx()
        }
        assertTrue(
            "Gold dialog width must fit its Android window: ${dialogBounds.width}px > ${expectedMaxDialogWidth}px",
            dialogBounds.width <= expectedMaxDialogWidth + 1f
        )
        assertTrue(
            "Gold dialog height must fit its Android window: ${dialogBounds.height}px > ${expectedMaxDialogHeight}px",
            dialogBounds.height <= expectedMaxDialogHeight + 1f
        )
    }
}

@androidx.compose.runtime.Composable
private fun TestLobby(
    state: GameState,
    onStartMatchmaking: (GameMode, MatchType) -> Unit = { _, _ -> },
    onCreateRoom: (String, String) -> Unit = { _, _ -> },
    onJoinRoom: (String, String) -> Unit = { _, _ -> },
    onClaimDailyCheckIn: () -> Unit = {},
    onOpenMissions: () -> Unit = {},
    claimableMissionCount: Int = 0,
    onOpenCheckInDetails: (String) -> Unit = {},
    onShareRoom: (String, String) -> Result<Unit> = { _, _ -> Result.success(Unit) },
    onResolveRoomLink: (String?) -> Unit = {}
) {
    LobbyScreen(
        state = state,
        onModeSelected = {},
        onStartMatchmaking = onStartMatchmaking,
        onCancelMatchmaking = {},
        onOpenRoomBrowser = {},
        onCreateRoom = { _, _, name, password -> onCreateRoom(name, password) },
        onJoinRoom = onJoinRoom,
        onLeaveRoom = {},
        onSetReady = {},
        onKickOpponent = {},
        onRefreshRooms = {},
        onOpenProfile = {},
        onOpenLeaderboard = {},
        onOpenFriends = {},
        onOpenFriendProfile = {},
        onBackToMode = {},
        onLogout = {},
        isGuest = false,
        onUpgradeGuest = {},
        onOpenNotifications = {},
        onOpenClan = {},
        onOpenPractice = {},
        onOpenTournament = {},
        onOpenShop = {},
        onShareRoom = onShareRoom,
        onResolveRoomLink = onResolveRoomLink,
        onClaimDailyCheckIn = onClaimDailyCheckIn,
        onOpenMissions = onOpenMissions,
        claimableMissionCount = claimableMissionCount,
        onOpenCheckInDetails = onOpenCheckInDetails
    )
}
