package com.hienthai.fastowin

import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.then
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.hienthai.fastowin.data.preferences.AppPreferences
import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.ProvideLocalization
import com.hienthai.fastowin.navigation.GameMode
import com.hienthai.fastowin.platform.ResultShareContent
import com.hienthai.fastowin.protocol.AccountSessionSnapshot
import com.hienthai.fastowin.protocol.DailyCheckInSnapshot
import com.hienthai.fastowin.protocol.PlayerProfileSnapshot
import com.hienthai.fastowin.protocol.PlayerProgressionSnapshot
import com.hienthai.fastowin.state.GameState
import com.hienthai.fastowin.state.PlayerState
import com.hienthai.fastowin.ui.screens.PracticeScreen
import com.hienthai.fastowin.ui.screens.ProfileScreen
import com.hienthai.fastowin.ui.screens.ResultScreen
import com.hienthai.fastowin.ui.screens.SettingsScreen
import com.hienthai.fastowin.ui.theme.FastToWinTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs

@OptIn(ExperimentalTestApi::class)
class ArcadeProfilePracticeUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun practice_smallPhoneLargeText_keepsFiftyNumberBoardAndBackReachable() {
        var wentBack = false
        setAdaptiveContent(360.dp, 740.dp, 1.4f) {
            PracticeScreen(
                mode = GameMode.ORDER,
                preferences = quietPreferences(),
                onBack = { wentBack = true }
            )
        }

        composeRule.onNodeWithTag("number_grid")
            .assertIsDisplayed()
        composeRule.onNodeWithTag("game_number_50").assertIsDisplayed()
        composeRule.onNodeWithText("KẾT THÚC").performClick()
        composeRule.runOnIdle { assertTrue(wentBack) }
    }

    @Test
    fun practice_landscape_keepsNumberBoardUsable() {
        val mode = mutableStateOf(GameMode.ORDER)
        setAdaptiveContent(700.dp, 360.dp, 1f) {
            PracticeScreen(
                mode = mode.value,
                preferences = quietPreferences(),
                onBack = {}
            )
        }

        composeRule.onNodeWithTag("number_grid")
            .assertIsDisplayed()
        composeRule.onNodeWithTag("game_number_50").assertIsDisplayed()
        composeRule.onNodeWithText("Combo").assertDoesNotExist()
        composeRule.runOnIdle { mode.value = GameMode.COMBO }
        composeRule.onNodeWithText("Combo").assertIsDisplayed()
    }

    @Test
    fun result_smallPhoneLargeText_keepsAnalysisShareAndLobbyActionsReachable() {
        var returnedToLobby = false
        setAdaptiveContent(360.dp, 740.dp, 1.4f) {
            ResultScreen(
                state = resultState(),
                onRestart = { returnedToLobby = true },
                onRematch = {},
                onCancelRematch = {},
                onDeclineRematch = {},
                onConnectOpponent = {},
                onBlockOpponent = {},
                onShareResult = {},
                preferences = quietPreferences()
            )
        }

        composeRule.onNodeWithTag("result_screen").assertIsDisplayed()
        composeRule.onNodeWithText("Phân tích nhịp chơi").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("share_result").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Về sảnh").performScrollTo().performClick()
        composeRule.runOnIdle { assertTrue(returnedToLobby) }
    }

    @Test
    fun result_teamMatch_sharesAggregatedTeamScores() {
        var sharedResult: ResultShareContent? = null
        setAdaptiveContent(360.dp, 720.dp, 1f) {
            ResultScreen(
                state = GameState(
                    isGameOver = true,
                    gameMode = GameMode.TEAM_2V2,
                    winnerPlayerId = "player-hien",
                    player = PlayerState(
                        name = "Hiền",
                        id = "player-hien",
                        score = 10,
                        correctSelections = 10,
                        wrongSelections = 1
                    ),
                    teammates = listOf(
                        PlayerState("Lan", id = "player-lan", score = 12, correctSelections = 12, wrongSelections = 2)
                    ),
                    opponent = PlayerState("Hiếu", id = "player-hieu", score = 9),
                    opponents = listOf(
                        PlayerState("Hiếu", id = "player-hieu", score = 9),
                        PlayerState("Minh", id = "player-minh", score = 8)
                    )
                ),
                onRestart = {},
                onRematch = {},
                onCancelRematch = {},
                onDeclineRematch = {},
                onConnectOpponent = {},
                onBlockOpponent = {},
                onShareResult = { sharedResult = it },
                preferences = quietPreferences()
            )
        }

        composeRule.onNodeWithTag("share_result").performScrollTo().performClick()
        composeRule.runOnIdle {
            assertEquals("ĐỘI CỦA BẠN", sharedResult?.playerName)
            assertEquals(22, sharedResult?.playerScore)
            assertEquals("ĐỘI ĐỐI THỦ", sharedResult?.opponentName)
            assertEquals(17, sharedResult?.opponentScore)
            assertEquals("88%", sharedResult?.accuracy)
        }
    }

    @Test
    fun settings_smallPhoneLargestText_keepsActionsScrollableAndInteractive() {
        val preferences = mutableStateOf(quietPreferences())
        var openedTutorial = false
        setAdaptiveContent(360.dp, 740.dp, 1.6f) {
            SettingsScreen(
                preferences = preferences.value,
                onPreferencesChange = { preferences.value = it },
                onPreviewSound = {},
                onOpenTutorial = { openedTutorial = true },
                onBack = {}
            )
        }

        composeRule.onNodeWithText("Hiệu ứng âm thanh").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Xem lại hướng dẫn").performScrollTo().performClick()
        composeRule.runOnIdle { assertTrue(openedTutorial) }
        composeRule.onNodeWithText("Khôi phục cài đặt mặc định").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun profile_smallPhoneLargeText_opensSessionsAndSecurityDialogs() {
        setAdaptiveContent(360.dp, 740.dp, 1.4f) {
            ProfileScreen(
                serverUrl = "",
                state = GameState(profile = profileFixture()),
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
                accountSessions = listOf(accountSession()),
                areSessionsLoading = false,
                onChangePassword = { _, _ -> },
                onDeleteAccount = {},
                onClearAccountFeedback = {},
                onLoadSessions = {},
                onRevokeSession = {},
                onRevokeAllSessions = {},
                onLogout = {},
                showBackButton = false
            )
        }

        composeRule.onNodeWithTag("profile_sessions")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithTag("account_sessions_screen").assertIsDisplayed()
        composeRule.onNodeWithText("Android · thiết bị này").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Hiện tại").assertIsDisplayed()
        androidx.test.espresso.Espresso.pressBack()
        composeRule.onNodeWithTag("account_sessions_screen").assertDoesNotExist()

        composeRule.onNodeWithTag("profile_security")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithText("Đổi mật khẩu").assertIsDisplayed()
        composeRule.onNodeWithText("Mật khẩu hiện tại").assertIsDisplayed()
    }

    @Test
    fun profileEdit_smallPhoneLargeText_updatesDisplayNameWithoutLosingActions() {
        var savedName: String? = null
        var savedAvatar: String? = null
        val profile = profileFixture().copy(avatarId = "target")
        setAdaptiveContent(360.dp, 740.dp, 1.4f) {
            ProfileScreen(
                serverUrl = "",
                state = GameState(profile = profile),
                onBack = {},
                onRefresh = {},
                onOpenMatchDetail = {},
                onCloseMatchDetail = {},
                onEquipCosmetics = { _, _ -> },
                onClaimMissionReward = {},
                onSave = { name, avatar, bytes ->
                    savedName = name
                    savedAvatar = avatar
                    assertNull(bytes)
                },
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
                onLogout = {},
                showBackButton = false
            )
        }

        val levelBounds = composeRule.onNodeWithTag("profile_level_label").fetchSemanticsNode().boundsInRoot
        val xpBounds = composeRule.onNodeWithTag("profile_xp_count").fetchSemanticsNode().boundsInRoot
        assertTrue(xpBounds.left > levelBounds.left)
        assertTrue(abs(xpBounds.center.y - levelBounds.center.y) <= 1f)

        composeRule.onNodeWithTag("profile_edit").performClick()
        // Trang Chỉnh sửa hồ sơ (A1): ảnh lớn có khung, nút Tải ảnh lên và Đổi khung.
        composeRule.onNodeWithTag("profile_edit_screen").assertIsDisplayed()
        composeRule.onNodeWithText("Tải ảnh lên").assertIsDisplayed()
        composeRule.onNodeWithText("Đổi khung").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Chọn ảnh đại diện").fetchSemanticsNodes().isEmpty())
        val displayNameField = composeRule.onNodeWithTag("profile_display_name")
        displayNameField.performTextClearance()
        displayNameField.performTextInput("Hiền mới")
        composeRule.onNodeWithTag("profile_save").performScrollTo().performClick()
        composeRule.runOnIdle {
            assertEquals("Hiền mới", savedName)
            assertEquals("target", savedAvatar)
        }
    }

    @Test
    fun profileAtLevelOneHundred_showsLocalizedMaximumAndFullProgress() {
        val profile = profileFixture().copy(
            progression = profileFixture().progression.copy(
                level = 100,
                experiencePoints = 58_410,
                currentLevelExperience = 1_080,
                nextLevelExperience = 1_080
            )
        )
        setAdaptiveContent(360.dp, 740.dp, 1f) {
            ProfileScreen(
                serverUrl = "",
                state = GameState(profile = profile),
                onBack = {}, onRefresh = {}, onOpenMatchDetail = {}, onCloseMatchDetail = {},
                onEquipCosmetics = { _, _ -> }, onClaimMissionReward = {}, onSave = { _, _, _ -> }, canEdit = true, isAccountLoading = false,
                accountError = null, accountNotice = null, accountSessions = emptyList(),
                areSessionsLoading = false, onChangePassword = { _, _ -> }, onDeleteAccount = {},
                onClearAccountFeedback = {}, onLoadSessions = {}, onRevokeSession = {},
                onRevokeAllSessions = {}, onLogout = {}, showBackButton = false
            )
        }

        composeRule.onNodeWithTag("profile_level_label").assertIsDisplayed()
        composeRule.onNodeWithText("Cấp tối đa").assertIsDisplayed()
    }

    @Test
    fun profileEdit_selectingAvatarPreviewsWithoutUploadingUntilSave() {
        var uploadedAvatar: ByteArray? = null
        var uploadCount = 0
        val selectedAvatar = onePixelPng()
        val profileState = mutableStateOf(GameState(profile = profileFixture()))
        setAdaptiveContent(360.dp, 720.dp, 1f) {
            ProfileScreen(
                serverUrl = "",
                state = profileState.value,
                onBack = {},
                onRefresh = {},
                onOpenMatchDetail = {},
                onCloseMatchDetail = {},
                onEquipCosmetics = { _, _ -> },
                onClaimMissionReward = {},
                onSave = { _, _, bytes ->
                    if (bytes != null) {
                        uploadCount += 1
                        uploadedAvatar = bytes
                    }
                },
                imagePicker = { onImageSelected, content ->
                    content { onImageSelected(selectedAvatar) }
                },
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
                onLogout = {},
                showBackButton = false
            )
        }

        composeRule.onNodeWithTag("profile_edit").performClick()
        composeRule.onNodeWithTag("profile_avatar_picker").performClick()
        composeRule.onNodeWithTag("profile_avatar_preview").assertIsDisplayed()
        composeRule.runOnIdle {
            assertEquals(0, uploadCount)
            assertNull(uploadedAvatar)
        }

        composeRule.runOnIdle {
            profileState.value = profileState.value.copy(profileNotice = "Đã nhận 10 Vàng + 5 XP.")
        }
        composeRule.onNodeWithTag("profile_avatar_preview").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_display_name").assertExists()

        composeRule.onNodeWithTag("profile_save").performScrollTo().performClick()
        composeRule.runOnIdle {
            assertEquals(1, uploadCount)
            assertArrayEquals(selectedAvatar, uploadedAvatar)
            profileState.value = profileState.value.copy(profileNotice = "Đã lưu hồ sơ.")
        }
        composeRule.onNodeWithTag("profile_display_name").assertDoesNotExist()
    }

    @Test
    fun profileEdit_cancellingAvatarPreviewKeepsStoredAvatar() {
        var uploadedAvatar: ByteArray? = null
        val selectedAvatar = onePixelPng()
        setAdaptiveContent(360.dp, 720.dp, 1f) {
            ProfileScreen(
                serverUrl = "",
                state = GameState(profile = profileFixture()),
                onBack = {},
                onRefresh = {},
                onOpenMatchDetail = {},
                onCloseMatchDetail = {},
                onEquipCosmetics = { _, _ -> },
                onClaimMissionReward = {},
                onSave = { _, _, bytes -> uploadedAvatar = bytes },
                imagePicker = { onImageSelected, content ->
                    content { onImageSelected(selectedAvatar) }
                },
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
                onLogout = {},
                showBackButton = false
            )
        }

        composeRule.onNodeWithTag("profile_edit").performClick()
        composeRule.onNodeWithTag("profile_avatar_picker").performClick()
        composeRule.onNodeWithTag("profile_avatar_preview").assertIsDisplayed()
        // Rời trang bằng nút quay lại thì bỏ ảnh đang xem trước.
        composeRule.onNodeWithContentDescription("Quay lại").performClick()

        composeRule.onNodeWithTag("profile_avatar_preview").assertDoesNotExist()
        composeRule.runOnIdle { assertNull(uploadedAvatar) }
    }

    private fun setAdaptiveContent(
        width: Dp,
        height: Dp,
        fontScale: Float,
        content: @Composable () -> Unit
    ) {
        composeRule.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(width, height)) then
                    DeviceConfigurationOverride.FontScale(fontScale)
            ) {
                ProvideLocalization(AppLanguage.VIETNAMESE) {
                    FastToWinTheme { content() }
                }
            }
        }
    }

    private fun quietPreferences() = AppPreferences(
        soundEnabled = false,
        vibrationEnabled = false,
        visualEffectsEnabled = false
    )

    private fun onePixelPng(): ByteArray = android.util.Base64.decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=",
        android.util.Base64.DEFAULT
    )

    private fun profileFixture() = PlayerProfileSnapshot(
        userId = "arcade-profile",
        displayName = "Hiền",
        playerCode = "HIEN001",
        progression = PlayerProgressionSnapshot(
            level = 12,
            currentLevelExperience = 68,
            nextLevelExperience = 100,
            gold = 1_250,
            gems = 68,
            dailyCheckIn = DailyCheckInSnapshot(
                currentStreak = 5,
                bestStreak = 8,
                totalCheckIns = 42
            )
        )
    )

    private fun accountSession() = AccountSessionSnapshot(
        sessionId = "current-session",
        devicePlatform = "android",
        createdAtEpochMillis = 1_700_000_000_000L,
        lastSeenAtEpochMillis = 1_800_000_000_000L,
        expiresAtEpochMillis = 1_900_000_000_000L,
        isCurrent = true
    )

    private fun resultState() = GameState(
        isGameOver = true,
        winnerPlayerId = "player-hien",
        player = PlayerState("Hiền", id = "player-hien", score = 29),
        opponent = PlayerState("Hiếu", id = "player-hieu", score = 21),
        profile = profileFixture()
    )
}
