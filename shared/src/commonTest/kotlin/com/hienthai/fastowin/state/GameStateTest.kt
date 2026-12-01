package com.hienthai.fastowin.state

import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.LocalizationService
import com.hienthai.fastowin.localization.LocalizedMessageMapper
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.data.network.toAvatarImageUrl
import com.hienthai.fastowin.data.network.InMemoryResumeTokenStore
import com.hienthai.fastowin.data.network.SocketSession
import com.hienthai.fastowin.data.network.SocketTransport
import com.hienthai.fastowin.data.network.GiftGateway
import com.hienthai.fastowin.data.network.StorePurchaseGateway
import com.hienthai.fastowin.platform.*
import com.hienthai.fastowin.protocol.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import com.hienthai.fastowin.protocol.ClientMessage
import com.hienthai.fastowin.protocol.FriendRequestSnapshot
import com.hienthai.fastowin.protocol.FriendSnapshot
import com.hienthai.fastowin.protocol.FriendsSnapshot
import com.hienthai.fastowin.protocol.GameSnapshot
import com.hienthai.fastowin.protocol.GiftClaimAllResult
import com.hienthai.fastowin.protocol.GiftClaimItem
import com.hienthai.fastowin.protocol.GiftClaimResult
import com.hienthai.fastowin.protocol.GiftMailboxPage
import com.hienthai.fastowin.protocol.GiftState
import com.hienthai.fastowin.protocol.MailboxGift
import com.hienthai.fastowin.protocol.PlayerProfileSnapshot
import com.hienthai.fastowin.protocol.PlayerProgressionSnapshot
import com.hienthai.fastowin.protocol.PlayerSnapshot
import com.hienthai.fastowin.protocol.PlayQuotaSnapshot
import com.hienthai.fastowin.protocol.ProtocolGameMode
import com.hienthai.fastowin.protocol.ProtocolJson
import com.hienthai.fastowin.protocol.PublicTournamentQuery
import com.hienthai.fastowin.protocol.PublicTournamentSummary
import com.hienthai.fastowin.protocol.RecentPlayerSnapshot
import com.hienthai.fastowin.protocol.RewardedAdAvailability
import com.hienthai.fastowin.protocol.RewardedAdBonusStatus
import com.hienthai.fastowin.protocol.RoomPhase
import com.hienthai.fastowin.protocol.ServerMessage
import com.hienthai.fastowin.protocol.TournamentFeeFilter
import com.hienthai.fastowin.protocol.TournamentVisibility
import com.hienthai.fastowin.navigation.GameMode
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import com.hienthai.fastowin.ui.screens.AvatarEditSelection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class GameStateTest {
    @Test
    fun `live moderation refresh cannot acknowledge or discard an unsubmitted profile editor draft`() = runTest {
        val fixture = publicTournamentFixture()
        fixture.session.server(ServerMessage.SessionReady("player-1"))
        fixture.session.server(ServerMessage.ProfileData(PlayerProfileSnapshot("player-1", "Original", "CODE")))
        runCurrent()
        val editor = com.hienthai.fastowin.ui.screens.ProfileEditorState()
        editor.begin("Unsubmitted nickname")
        editor.avatarSelection.beginPreparation()
        val avatarOwner = editor.avatarSelection
        fixture.session.server(ServerMessage.ContentModerationChanged(UgcTargetType.PLAYER_AVATAR, "player-1"))
        runCurrent()
        fixture.session.server(ServerMessage.ProfileData(PlayerProfileSnapshot("player-1", "Authoritative name", "CODE",
            avatarId = MODERATED_AVATAR_ID)))
        runCurrent()
        assertNull(fixture.controller.uiState.value.profileNotice)
        assertFalse(fixture.controller.uiState.value.isProfileSaving)
        assertEquals("Unsubmitted nickname", editor.displayName)
        assertTrue(editor.isEditing)
        assertTrue(avatarOwner === editor.avatarSelection)
        assertTrue(editor.avatarSelection.isPreparing)
        fixture.controller.close()
    }

    @Test
    fun `resetting a game keeps removed avatar bytes hidden for the same identity`() = runTest {
        val fixture = publicTournamentFixture()
        fixture.session.server(ServerMessage.SessionReady("player-1"))
        runCurrent()
        fixture.session.server(ServerMessage.ContentModerationChanged(UgcTargetType.PLAYER_AVATAR, "target"))
        runCurrent()
        val revision = fixture.controller.uiState.value.avatarRevision
        fixture.controller.resetGame()
        assertEquals(revision, fixture.controller.uiState.value.avatarRevision)
        assertEquals(setOf("target"), fixture.controller.uiState.value.suppressedAvatarIds)
        assertEquals(setOf("target"), fixture.controller.uiState.value.invalidatedAvatarIds)
        fixture.controller.close()
    }

    @Test
    fun `a changed socket identity cannot inherit the previous account's avatar suppression or report draft`() = runTest {
        val fixture = publicTournamentFixture()
        fixture.session.server(ServerMessage.SessionReady("old-identity"))
        runCurrent()
        fixture.controller.ugc.openReport(UgcTargetType.ROOM, "room", "Room")
        fixture.controller.ugc.editReport(UgcReportReason.OTHER, "Private note")
        fixture.session.server(ServerMessage.ContentModerationChanged(UgcTargetType.PLAYER_AVATAR, "target"))
        runCurrent()
        assertTrue("target" in fixture.controller.uiState.value.suppressedAvatarIds)
        fixture.session.server(ServerMessage.SessionReady("new-identity"))
        runCurrent()
        assertTrue(fixture.controller.uiState.value.suppressedAvatarIds.isEmpty())
        assertTrue(fixture.controller.uiState.value.invalidatedAvatarIds.isEmpty())
        assertNull(fixture.controller.ugc.state.value.report)
        fixture.controller.close()
    }

    @Test
    fun `live moderation hides an avatar immediately and requests only authoritative reads without publishing drafts`() = runTest {
        val fixture = publicTournamentFixture()
        fixture.session.server(ServerMessage.SessionReady("player-1"))
        runCurrent()
        assertEquals(1, fixture.session.sent.count { it == ClientMessage.GetContentTerms })
        fixture.controller.ugc.openReport(UgcTargetType.ROOM, "report-target", "Room")
        fixture.controller.ugc.editReport(UgcReportReason.OTHER, "Keep private note")
        fixture.session.sent.clear()
        fixture.session.server(ServerMessage.ContentModerationChanged(UgcTargetType.PLAYER_AVATAR, "player-1"))
        runCurrent()
        assertTrue("player-1" in fixture.controller.uiState.value.suppressedAvatarIds)
        assertTrue(fixture.session.sent.any { it == ClientMessage.GetProfile })
        assertTrue(fixture.session.sent.any { it == ClientMessage.ListRooms })
        assertFalse(fixture.session.sent.any { it.publishesUserContent() || it is ClientMessage.ReportContent })
        assertEquals("Keep private note", fixture.controller.ugc.state.value.report?.note)
        fixture.controller.close()
    }

    @Test
    fun `editing a moderated profile can replace its nickname without submitting the sentinel avatar`() = runTest {
        val fixture = publicTournamentFixture()
        fixture.session.server(ServerMessage.SessionReady("player-1"))
        runCurrent()
        fixture.controller.saveProfile("Updated nickname", MODERATED_AVATAR_ID)
        runCurrent()
        val update = fixture.session.sent.filterIsInstance<ClientMessage.UpdateProfile>().singleOrNull()
        assertEquals("Updated nickname", update?.displayName)
        assertNull(update?.avatarId)
        fixture.controller.close()
    }

    @Test
    fun `daily reward refresh cannot acknowledge avatar or hide a later profile write failure`() = runTest {
        assertRewardRefreshDuringSave(ServerMessage.DailyCheckInResult(true, 5, 10), profileFails = true)
    }

    @Test
    fun `mission reward refresh cannot complete a paired save before its profile acknowledgement`() = runTest {
        assertRewardRefreshDuringSave(ServerMessage.MissionRewardResult("DAILY_WIN_1", true, 15, 20), profileFails = false)
    }

    private suspend fun TestScope.assertRewardRefreshDuringSave(reward: ServerMessage, profileFails: Boolean) {
        val fixture = publicTournamentFixture()
        try {
            fixture.session.server(ServerMessage.SessionReady("player-1"))
            runCurrent()
            fixture.controller.saveProfile("New name", null, byteArrayOf(7))
            runCurrent()
            val profile = PlayerProfileSnapshot(userId = "player-1", displayName = "Old name", playerCode = "PLAYER01")
            fixture.session.server(ServerMessage.ProfileData(profile, isBackgroundRefresh = true))
            fixture.session.server(reward)
            runCurrent()
            assertTrue(fixture.controller.uiState.value.isProfileSaving)
            assertTrue(fixture.session.sent.none { it is ClientMessage.UpdateProfile })
            // Only the avatar write's foreground reply admits the companion write.
            fixture.session.server(ServerMessage.ProfileData(profile))
            runCurrent()
            assertEquals(1, fixture.session.sent.filterIsInstance<ClientMessage.UpdateProfile>().size)
            assertTrue(fixture.controller.uiState.value.isProfileSaving)
            fixture.session.server(ServerMessage.ProfileData(profile, isBackgroundRefresh = true))
            runCurrent()
            assertTrue(fixture.controller.uiState.value.isProfileSaving)
            assertNull(fixture.controller.uiState.value.profileNotice)
            if (profileFails) {
                fixture.session.server(ServerMessage.Error("PROFILE_UPDATE_UNAVAILABLE", "Profile write failed"))
            } else {
                fixture.session.server(ServerMessage.ProfileData(profile.copy(displayName = "New name")))
            }
            runCurrent()
            assertFalse(fixture.controller.uiState.value.isProfileSaving)
            if (profileFails) {
                assertTrue(!fixture.controller.uiState.value.profileSaveError.isNullOrBlank())
                assertNull(fixture.controller.uiState.value.profileNotice)
            } else {
                assertNull(fixture.controller.uiState.value.profileSaveError)
                assertTrue(!fixture.controller.uiState.value.profileNotice.isNullOrBlank())
            }
        } finally { fixture.controller.close() }
    }

    @Test
    fun `paired avatar upload failure remains visible after successful profile and later refreshes`() = runTest {
        assertPairedAvatarFailure("UPLOAD_FAILED")
    }

    @Test
    fun `paired avatar rate limit remains visible after successful profile and later refreshes`() = runTest {
        assertPairedAvatarFailure("RATE_LIMITED")
    }

    private suspend fun TestScope.assertPairedAvatarFailure(code: String) {
        val fixture = publicTournamentFixture()
        try {
            fixture.session.server(ServerMessage.SessionReady("player-1"))
            runCurrent()
            val selection = AvatarEditSelection<String>()
            val bytes = byteArrayOf(7)
            selection.finishPreparation(bytes, "chosen preview")
            selection.save("New name", null, false, fixture.controller::saveProfile)
            runCurrent()
            assertEquals(1, fixture.session.sent.filterIsInstance<ClientMessage.UpdateAvatar>().size)
            assertEquals(0, fixture.session.sent.filterIsInstance<ClientMessage.UpdateProfile>().size)
            fixture.session.server(ServerMessage.Error(code, "Avatar failed"))
            runCurrent()
            val failure = fixture.controller.uiState.value.error
            assertTrue(!failure.isNullOrBlank())
            val profile = PlayerProfileSnapshot(userId = "player-1", displayName = "New name", playerCode = "PLAYER01")
            fixture.session.server(ServerMessage.ProfileData(profile))
            runCurrent()
            assertEquals(failure, fixture.controller.uiState.value.error, code)
            assertFalse(fixture.controller.uiState.value.isProfileSaving)
            assertNull(fixture.controller.uiState.value.profileNotice)
            assertEquals("chosen preview", selection.preview)
            assertTrue(selection.bytes === bytes)
            assertTrue(selection.canSave("New name", fixture.controller.uiState.value.isProfileSaving))
            fixture.controller.refreshProfile()
            runCurrent()
            assertEquals(failure, fixture.controller.uiState.value.error)
            fixture.session.server(ServerMessage.ProfileData(profile, isBackgroundRefresh = true))
            fixture.session.server(ServerMessage.ProfileData(profile))
            fixture.session.server(ServerMessage.SessionReady("player-1"))
            runCurrent()
            fixture.session.server(ServerMessage.ProfileData(profile))
            runCurrent()
            assertEquals(failure, fixture.controller.uiState.value.error)
            assertNull(fixture.controller.uiState.value.profileNotice)
            fixture.controller.updateProfile("Retry name", null)
            runCurrent()
            fixture.session.server(ServerMessage.ProfileData(profile.copy(displayName = "Retry name")))
            runCurrent()
            assertNull(fixture.controller.uiState.value.error)
            assertFalse(fixture.controller.uiState.value.isProfileSaving)
            assertTrue(!fixture.controller.uiState.value.profileNotice.isNullOrBlank())
        } finally { fixture.controller.close() }
    }

    @Test
    fun `paired save waits for both acknowledgements and ignores foreground and background refresh`() = runTest {
        val fixture = publicTournamentFixture()
        try {
            fixture.session.server(ServerMessage.SessionReady("player-1"))
            runCurrent()
            fixture.controller.openProfile()
            fixture.controller.saveProfile("New name", null, byteArrayOf(7))
            runCurrent()
            val profile = PlayerProfileSnapshot(userId = "player-1", displayName = "New name", playerCode = "PLAYER01")
            assertTrue(fixture.session.sent.none { it is ClientMessage.UpdateAvatar })
            // GetProfile was sent before the pair; finish it before sending the avatar.
            fixture.session.server(ServerMessage.ProfileData(profile))
            fixture.session.server(ServerMessage.ProfileData(profile, isBackgroundRefresh = true))
            runCurrent()
            assertTrue(fixture.controller.uiState.value.isProfileSaving)
            assertNull(fixture.controller.uiState.value.profileNotice)
            fixture.session.server(ServerMessage.ProfileData(profile))
            runCurrent()
            assertTrue(fixture.controller.uiState.value.isProfileSaving)
            assertNull(fixture.controller.uiState.value.profileNotice)
            fixture.session.server(ServerMessage.ProfileData(profile))
            runCurrent()
            assertFalse(fixture.controller.uiState.value.isProfileSaving)
            assertNull(fixture.controller.uiState.value.error)
            assertTrue(!fixture.controller.uiState.value.profileNotice.isNullOrBlank())
        } finally { fixture.controller.close() }
    }

    @Test
    fun `name only selection saves with one acknowledgement`() = runTest {
        val fixture = publicTournamentFixture()
        try {
            fixture.session.server(ServerMessage.SessionReady("player-1"))
            runCurrent()
            AvatarEditSelection<String>().save("Name only", null, false, fixture.controller::saveProfile)
            runCurrent()
            assertTrue(fixture.session.sent.none { it is ClientMessage.UpdateAvatar })
            assertTrue(fixture.controller.uiState.value.isProfileSaving)
            fixture.session.server(ServerMessage.ProfileData(PlayerProfileSnapshot(userId = "player-1", displayName = "Name only", playerCode = "PLAYER01")))
            runCurrent()
            assertFalse(fixture.controller.uiState.value.isProfileSaving)
            assertTrue(!fixture.controller.uiState.value.profileNotice.isNullOrBlank())
        } finally { fixture.controller.close() }
    }

    @Test
    fun `reconnect does not report an interrupted paired save as success`() = runTest {
        val fixture = publicTournamentFixture()
        try {
            fixture.session.server(ServerMessage.SessionReady("player-1"))
            runCurrent()
            fixture.controller.saveProfile("New name", null, byteArrayOf(7))
            runCurrent()
            fixture.session.server(ServerMessage.SessionReady("player-1"))
            fixture.session.server(ServerMessage.ProfileData(PlayerProfileSnapshot(userId = "player-1", displayName = "Old name", playerCode = "PLAYER01")))
            runCurrent()
            assertFalse(fixture.controller.uiState.value.isProfileSaving)
            assertNull(fixture.controller.uiState.value.profileNotice)
        } finally { fixture.controller.close() }
    }

    @Test
    fun `paired save defers refresh and ignores unrelated errors until both writes finish`() = runTest {
        val fixture = publicTournamentFixture()
        try {
            fixture.session.server(ServerMessage.SessionReady("player-1"))
            runCurrent()
            fixture.controller.saveProfile("New name", null, byteArrayOf(7))
            runCurrent()
            fixture.controller.refreshProfile()
            fixture.controller.updatePushPreferences(PushPreferencesSnapshot())
            fixture.controller.equipCosmetic("legacy-item")
            runCurrent()
            assertTrue(fixture.session.sent.none { it is ClientMessage.GetProfile || it is ClientMessage.UpdatePushPreferences || it is ClientMessage.EquipCosmetic })
            assertFalse(fixture.controller.uiState.value.isProfileLoading)
            fixture.session.server(ServerMessage.Error("FRIEND_NOT_FOUND", "Unrelated friend failure"))
            runCurrent()
            assertTrue(fixture.controller.uiState.value.isProfileSaving)
            val profile = PlayerProfileSnapshot(userId = "player-1", displayName = "New name", playerCode = "PLAYER01")
            fixture.session.server(ServerMessage.ProfileData(profile))
            runCurrent()
            assertEquals(1, fixture.session.sent.filterIsInstance<ClientMessage.UpdateProfile>().size)
            assertTrue(fixture.controller.uiState.value.isProfileSaving)
            assertNull(fixture.controller.uiState.value.profileNotice)
            fixture.session.server(ServerMessage.ProfileData(profile))
            runCurrent()
            assertFalse(fixture.controller.uiState.value.isProfileSaving)
            assertTrue(!fixture.controller.uiState.value.profileNotice.isNullOrBlank())
            assertEquals(1, fixture.session.sent.filterIsInstance<ClientMessage.GetProfile>().size)
        } finally { fixture.controller.close() }
    }

    @Test
    fun `paired save cancels when preceding refresh fails and can retry`() = runTest {
        val fixture = publicTournamentFixture()
        try {
            fixture.session.server(ServerMessage.SessionReady("player-1"))
            runCurrent()
            fixture.controller.openProfile()
            fixture.controller.saveProfile("New name", null, byteArrayOf(7))
            runCurrent()
            assertTrue(fixture.session.sent.none { it is ClientMessage.UpdateAvatar })
            fixture.session.server(ServerMessage.Error("RATE_LIMITED", "Refresh limited"))
            runCurrent()
            assertFalse(fixture.controller.uiState.value.isProfileSaving)
            assertFalse(fixture.controller.uiState.value.isProfileLoading)
            assertTrue(!fixture.controller.uiState.value.error.isNullOrBlank())
            fixture.controller.saveProfile("Retry", null, byteArrayOf(7))
            runCurrent()
            assertEquals(1, fixture.session.sent.filterIsInstance<ClientMessage.UpdateAvatar>().size)
            assertTrue(fixture.controller.uiState.value.isProfileSaving)
        } finally { fixture.controller.close() }
    }

    @Test
    fun `paired save waits for preexisting push preference write before avatar`() = runTest {
        val fixture = publicTournamentFixture()
        try {
            fixture.session.server(ServerMessage.SessionReady("player-1"))
            runCurrent()
            fixture.controller.updatePushPreferences(PushPreferencesSnapshot())
            fixture.controller.saveProfile("New name", null, byteArrayOf(7))
            runCurrent()
            assertTrue(fixture.session.sent.none { it is ClientMessage.UpdateAvatar })
            fixture.session.server(ServerMessage.ProfileData(PlayerProfileSnapshot(userId = "player-1", displayName = "Old name", playerCode = "PLAYER01")))
            runCurrent()
            assertEquals(1, fixture.session.sent.filterIsInstance<ClientMessage.UpdateAvatar>().size)
            assertTrue(fixture.controller.uiState.value.isProfileSaving)
            assertNull(fixture.controller.uiState.value.profileNotice)
        } finally { fixture.controller.close() }
    }

    @Test
    fun `paired profile failure after avatar success remains retryable`() = runTest {
        val fixture = publicTournamentFixture()
        try {
            fixture.session.server(ServerMessage.SessionReady("player-1"))
            runCurrent()
            fixture.controller.saveProfile("New name", null, byteArrayOf(7))
            runCurrent()
            val profile = PlayerProfileSnapshot(userId = "player-1", displayName = "Old name", playerCode = "PLAYER01")
            fixture.session.server(ServerMessage.ProfileData(profile))
            runCurrent()
            fixture.session.server(ServerMessage.Error("PROFILE_UPDATE_UNAVAILABLE", "Profile failed"))
            runCurrent()
            val error = fixture.controller.uiState.value.profileSaveError
            fixture.session.server(ServerMessage.ProfileData(profile, isBackgroundRefresh = true))
            fixture.session.server(ServerMessage.ProfileData(profile))
            runCurrent()
            assertTrue(!error.isNullOrBlank())
            assertEquals(error, fixture.controller.uiState.value.profileSaveError)
            assertFalse(fixture.controller.uiState.value.isProfileSaving)
            assertNull(fixture.controller.uiState.value.profileNotice)
        } finally { fixture.controller.close() }
    }
    @Test
    fun `paired avatar failure survives reconnect social and leaderboard replies until explicit retry`() = runTest {
        val fixture = publicTournamentFixture()
        try {
            fixture.session.server(ServerMessage.SessionReady("player-1"))
            runCurrent()
            fixture.controller.saveProfile("Draft name", null, byteArrayOf(7))
            runCurrent()
            fixture.session.server(ServerMessage.Error("RATE_LIMITED", "Avatar limited"))
            runCurrent()
            val failure = fixture.controller.uiState.value.error
            assertTrue(!failure.isNullOrBlank())
            fixture.session.server(ServerMessage.SessionReady("player-1"))
            fixture.session.server(ServerMessage.ProfileData(PlayerProfileSnapshot(userId = "player-1", displayName = "Old name", playerCode = "PLAYER01")))
            fixture.session.server(ServerMessage.FriendsData(FriendsSnapshot()))
            fixture.session.server(ServerMessage.LeaderboardData(LeaderboardSnapshot()))
            fixture.session.server(ServerMessage.NotificationsData(emptyList()))
            runCurrent()
            // Reconnect's other reducers clear generic error; profile feedback must survive independently.
            assertNull(fixture.controller.uiState.value.error)
            assertEquals(failure, fixture.controller.uiState.value.profileSaveError)
            assertNull(fixture.controller.uiState.value.profileNotice)
            assertFalse(fixture.controller.uiState.value.isProfileSaving)
            fixture.controller.saveProfile("Retry name", null)
            runCurrent()
            assertNull(fixture.controller.uiState.value.profileSaveError)
        } finally { fixture.controller.close() }
    }
    @Test
    fun `explicit paired retry validation replaces stale avatar failure`() = runTest {
        val fixture = publicTournamentFixture()
        try {
            fixture.session.server(ServerMessage.SessionReady("player-1"))
            runCurrent()
            fixture.controller.saveProfile("Draft", null, byteArrayOf(7))
            runCurrent()
            fixture.session.server(ServerMessage.Error("RATE_LIMITED", "Avatar limited"))
            runCurrent()
            val oldFailure = fixture.controller.uiState.value.error
            fixture.controller.saveProfile("", null)
            runCurrent()
            assertNull(fixture.controller.uiState.value.profileSaveError)
            assertTrue(!fixture.controller.uiState.value.error.isNullOrBlank())
            assertNotEquals(oldFailure, fixture.controller.uiState.value.error)
            fixture.controller.saveProfile("Draft", null, byteArrayOf(7))
            runCurrent()
            fixture.session.server(ServerMessage.Error("RATE_LIMITED", "Avatar limited"))
            runCurrent()
            fixture.controller.saveProfile("Retry", null, ByteArray(45 * 1024 + 1))
            runCurrent()
            assertNull(fixture.controller.uiState.value.profileSaveError)
            assertTrue(!fixture.controller.uiState.value.error.isNullOrBlank())
            assertNotEquals(oldFailure, fixture.controller.uiState.value.error)
            assertFalse(fixture.controller.uiState.value.isProfileSaving)
        } finally { fixture.controller.close() }
    }
    @Test
    fun `avatar upload accepts exactly 45 KiB without exceeding websocket frame budget`() = runTest {
        val fixture = publicTournamentFixture()
        try {
            fixture.session.server(ServerMessage.SessionReady("player-1"))
            runCurrent()
            fixture.controller.updateAvatar(ByteArray(45 * 1024))
            runCurrent()
            val upload = fixture.session.sent.filterIsInstance<ClientMessage.UpdateAvatar>().single()
            assertTrue(ProtocolJson.encodeToString<ClientMessage>(upload).length < 64 * 1024)
            assertTrue(fixture.controller.uiState.value.isProfileSaving)
            assertNull(fixture.controller.uiState.value.error)
        } finally { fixture.controller.close() }
    }

    @Test
    fun `empty and oversized avatar bytes fail locally without sending or entering saving state`() = runTest {
        for (size in listOf(0, 45 * 1024 + 1)) {
            val fixture = publicTournamentFixture()
            try {
                fixture.session.server(ServerMessage.SessionReady("player-1"))
                runCurrent()
                fixture.controller.updateAvatar(ByteArray(size))
                runCurrent()
                assertTrue(fixture.session.sent.none { it is ClientMessage.UpdateAvatar }, "Sent invalid size $size")
                assertFalse(fixture.controller.uiState.value.isProfileSaving)
                assertTrue(!fixture.controller.uiState.value.error.isNullOrBlank())
            } finally { fixture.controller.close() }
        }
    }

    @Test
    fun `rejected avatar bytes preserve an existing in-flight save`() = runTest {
        val fixture = publicTournamentFixture()
        try {
            fixture.session.server(ServerMessage.SessionReady("player-1"))
            runCurrent()
            fixture.controller.updateAvatar(ByteArray(1024))
            runCurrent()
            fixture.controller.updateAvatar(ByteArray(45 * 1024 + 1))
            runCurrent()
            assertEquals(1, fixture.session.sent.filterIsInstance<ClientMessage.UpdateAvatar>().size)
            assertTrue(fixture.controller.uiState.value.isProfileSaving)
            assertTrue(!fixture.controller.uiState.value.error.isNullOrBlank())
            val profile = PlayerProfileSnapshot(userId = "player-1", displayName = "Player", playerCode = "PLAYER01")
            fixture.session.server(ServerMessage.ProfileData(profile, isBackgroundRefresh = true))
            runCurrent()
            assertTrue(fixture.controller.uiState.value.isProfileSaving)
            fixture.session.server(ServerMessage.ProfileData(profile))
            runCurrent()
            assertFalse(fixture.controller.uiState.value.isProfileSaving)
            assertNull(fixture.controller.uiState.value.error)
            assertTrue(!fixture.controller.uiState.value.profileNotice.isNullOrBlank())
        } finally { fixture.controller.close() }
    }

    @Test
    fun `authoritative profile refresh changes avatar URL even when no save is pending`() = runTest {
        val fixture = publicTournamentFixture()
        try {
            fixture.session.server(ServerMessage.SessionReady("player-1"))
            runCurrent()
            val profile = PlayerProfileSnapshot(userId = "player-1", displayName = "Player", playerCode = "PLAYER01")
            for (background in listOf(false, true)) {
                val oldRevision = fixture.controller.uiState.value.avatarRevision
                fixture.session.server(ServerMessage.ProfileData(profile, isBackgroundRefresh = background))
                runCurrent()
                assertNotEquals(
                    "ws://test".toAvatarImageUrl("player-1", oldRevision),
                    "ws://test".toAvatarImageUrl("player-1", fixture.controller.uiState.value.avatarRevision)
                )
                assertFalse(fixture.controller.uiState.value.isProfileSaving)
            }
        } finally { fixture.controller.close() }
    }

    @Test
    fun `recovering a finished match does not replace its result with an expired loss`() = runTest {
        val result = recoverFinishedMatch(winner = "player-1")
        assertTrue(result.isGameOver)
        assertEquals("player-1", result.winnerPlayerId)
        assertNull(result.message)
    }

    @Test
    fun `recovering a voluntary forfeit preserves the reason for the player who left`() = runTest {
        val result = recoverFinishedMatch(
            winner = "opponent", forfeit = MatchForfeitSnapshot("player-1", MatchForfeitReason.VOLUNTARY_LEAVE)
        )
        assertEquals("opponent", result.winnerPlayerId)
        assertTrue(result.didForfeitLastMatch)
        assertNull(result.message)
    }

    @Test
    fun `disconnect expiry notice is shown to the disconnected player`() = runTest {
        val loser = recoverFinishedMatch(
            winner = "opponent", forfeit = MatchForfeitSnapshot("player-1", MatchForfeitReason.DISCONNECT_TIMEOUT)
        )
        assertEquals(LocalizationService(AppLanguage.VIETNAMESE).text(TextKey.MatchExpiredOfficialLoss), loser.message)
        assertFalse(loser.didForfeitLastMatch)
    }

    @Test
    fun `winner does not see the opponent's disconnect expiry notice`() = runTest {
        val winner = recoverFinishedMatch(
            winner = "player-1", forfeit = MatchForfeitSnapshot("opponent", MatchForfeitReason.DISCONNECT_TIMEOUT)
        )
        assertNull(winner.message)
        assertFalse(winner.didForfeitLastMatch)
    }

    private suspend fun TestScope.recoverFinishedMatch(
        winner: String,
        forfeit: MatchForfeitSnapshot? = null
    ): GameState {
        val fixture = publicTournamentFixture()
        val game = GameSnapshot(
            roomId = "reconnect-room", roomName = "Reconnect room", hostId = "player-1",
            gameMode = ProtocolGameMode.ORDER, phase = RoomPhase.PLAYING,
            players = listOf(PlayerSnapshot("player-1", "Tester", 0), PlayerSnapshot("opponent", "Opponent", 0)),
            sequence = 4
        )
        try {
            fixture.session.server(ServerMessage.SessionReady("player-1", currentGame = game))
            runCurrent()
            assertTrue(fixture.controller.uiState.value.isMatchStarted)

            fixture.session.close()
            runCurrent()
            advanceTimeBy(1_000)
            runCurrent()
            fixture.transport.sessions.last().server(ServerMessage.SessionReady(
                "player-1", currentGame = game.copy(
                    phase = RoomPhase.FINISHED, winnerPlayerId = winner, sequence = 5, forfeit = forfeit
                )
            ))
            runCurrent()
            return fixture.controller.uiState.value
        } finally { fixture.controller.close() }
    }

    @Test
    fun `reconnected session refreshes avatar URL and requests authoritative profile`() = runTest {
        val fixture = publicTournamentFixture()
        try {
            fixture.session.server(ServerMessage.SessionReady("player-1"))
            fixture.session.server(ServerMessage.ProfileData(PlayerProfileSnapshot(
                userId = "player-1", displayName = "Player", playerCode = "PLAYER01")))
            runCurrent()
            val oldRevision = fixture.controller.uiState.value.avatarRevision
            fixture.session.close()
            runCurrent()
            advanceTimeBy(1_000)
            runCurrent()
            val replacement = fixture.transport.sessions.last()
            replacement.server(ServerMessage.SessionReady("player-1"))
            runCurrent()
            assertNotEquals(
                "ws://test".toAvatarImageUrl("player-1", oldRevision),
                "ws://test".toAvatarImageUrl("player-1", fixture.controller.uiState.value.avatarRevision)
            )
            assertEquals(1, replacement.sent.filterIsInstance<ClientMessage.GetProfile>().size)
        } finally { fixture.controller.close() }
    }

    @Test
    fun `maintenance rematch rejection clears pending action and gives localized new room recovery`() {
        val error = ServerMessage.Error("MAINTENANCE_REMATCH_UNAVAILABLE", "legacy")
        for ((language, expected) in listOf(
            AppLanguage.ENGLISH to "This match was stopped for maintenance. Leave this room and create or join a new room.",
            AppLanguage.VIETNAMESE to "Trận này đã dừng do bảo trì. Hãy rời phòng rồi tạo hoặc tham gia phòng mới."
        )) {
            val localized = LocalizedMessageMapper(LocalizationService(language)).message(error)
            val failed = GameState(isGameOver = true, isRematchActionPending = true).withRematchError(error, localized)
            assertFalse(failed.isRematchActionPending)
            assertEquals(expected, failed.rematchNotice)
        }
    }

    @Test
    fun `conflated durable then failed receipt queues final profile behind older response`() = runTest {
        val controllers = mutableListOf<GameController>()
        try {
            for (durable in listOf(StorePurchaseStatus.GRANTED, StorePurchaseStatus.ALREADY_GRANTED)) {
                for (nondurable in listOf(StorePurchaseStatus.FAILED, StorePurchaseStatus.UNAVAILABLE)) {
                    val fixture = publicTournamentFixture()
                    controllers += fixture.controller
                    fixture.session.server(ServerMessage.SessionReady("player-1"))
                    runCurrent()
                    fixture.controller.refreshProfile()
                    runCurrent()
                    assertEquals(1, fixture.session.sent.filterIsInstance<ClientMessage.GetProfile>().size)
                    val finished = mutableListOf<String>()
                    val billing = object : StoreBillingGateway {
                        override val state = MutableStateFlow(StoreBillingState(StorePlatform.GOOGLE_PLAY))
                        override val purchases = emptyFlow<PlatformStorePurchase>()
                        override fun connect(packages: List<GemPackageSnapshot>, sandboxEnabled: Boolean) = Unit
                        override fun purchase(productId: String, accountId: String?) = Unit
                        override fun finishPurchase(purchaseToken: String) { finished += purchaseToken }
                        override fun close() = Unit
                    }
                    val finalizer = StorePurchaseFinalizer(billing)
                    finalizer.setAccount("player-1", StorePurchaseGateway { request ->
                        ServerMessage.StorePurchaseResult(request.requestId, request.productId,
                            if (request.requestId == "paid-a") durable else nondurable, message = "", messageKey = "ServerUnavailable")
                    })
                    finalizer.enqueue(PlatformStorePurchase("paid-a", StorePlatform.GOOGLE_PLAY, "fasttowin_gems_80", "receipt-a"))
                    finalizer.enqueue(PlatformStorePurchase("paid-b", StorePlatform.GOOGLE_PLAY, "fasttowin_gems_80", "receipt-b"))
                    finalizer.retryPending() // No UI observation between A and B.
                    val observed = finalizer.state.value
                    assertEquals(1, observed.profileRevision)
                    assertEquals(nondurable, observed.result?.status)
                    assertEquals(listOf("receipt-a"), finished)
                    assertEquals(1, finalizer.pendingCount)
                    fixture.controller.onStorePurchaseFinalizationObserved("other-account", observed)
                    runCurrent()
                    assertNull(fixture.controller.uiState.value.storePurchaseResult)
                    assertEquals(1, fixture.session.sent.filterIsInstance<ClientMessage.GetProfile>().size)
                    fixture.controller.onStorePurchaseFinalizationObserved("player-1", observed)
                    runCurrent()
                    assertEquals(nondurable, fixture.controller.uiState.value.storePurchaseResult?.status)
                    assertEquals(1, fixture.session.sent.filterIsInstance<ClientMessage.GetProfile>().size)
                    fixture.session.server(ServerMessage.ProfileData(PlayerProfileSnapshot(
                        userId = "player-1", displayName = "Player", playerCode = "PLAYER01",
                        progression = PlayerProgressionSnapshot(gems = 0))))
                    runCurrent()
                    assertEquals(2, fixture.session.sent.filterIsInstance<ClientMessage.GetProfile>().size)
                    fixture.session.server(ServerMessage.ProfileData(PlayerProfileSnapshot(
                        userId = "player-1", displayName = "Player", playerCode = "PLAYER01",
                        progression = PlayerProgressionSnapshot(gems = 80))))
                    runCurrent()
                    assertEquals(80, fixture.controller.uiState.value.profile?.progression?.gems)
                    finalizer.retryPending() // B failure changes feedback, never the durable revision.
                    fixture.controller.onStorePurchaseFinalizationObserved("player-1", finalizer.state.value)
                    runCurrent()
                    assertEquals(2, fixture.session.sent.filterIsInstance<ClientMessage.GetProfile>().size)
                }
            }
        } finally { controllers.forEach(GameController::close) }
    }
    @Test
    fun `HTTP receipt refresh waits for earlier profile response and then requests authoritative balances`() = runTest {
        val fixture = publicTournamentFixture()
        fixture.session.server(ServerMessage.SessionReady("player-1"))
        runCurrent()
        fixture.controller.refreshProfile()
        runCurrent()
        assertEquals(1, fixture.session.sent.filterIsInstance<ClientMessage.GetProfile>().size)
        val observed = StoreFinalizationState("player-1", 1, ServerMessage.StorePurchaseResult("paid", "fasttowin_gems_80",
            com.hienthai.fastowin.protocol.StorePurchaseStatus.GRANTED, 80, "", "BillingGemsAdded"))
        fixture.controller.onStorePurchaseFinalizationObserved("player-1", observed)
        runCurrent()
        assertEquals(1, fixture.session.sent.filterIsInstance<ClientMessage.GetProfile>().size)
        fixture.session.server(ServerMessage.ProfileData(PlayerProfileSnapshot(userId = "player-1", displayName = "Player", playerCode = "PLAYER01",
            progression = PlayerProgressionSnapshot(gems = 0))))
        runCurrent()
        assertEquals(2, fixture.session.sent.filterIsInstance<ClientMessage.GetProfile>().size)
        fixture.session.server(ServerMessage.ProfileData(PlayerProfileSnapshot(userId = "player-1", displayName = "Player", playerCode = "PLAYER01",
            progression = PlayerProgressionSnapshot(gems = 80))))
        runCurrent()
        assertEquals(80, fixture.controller.uiState.value.profile?.progression?.gems)
        fixture.controller.onStorePurchaseFinalizationObserved("player-1", observed)
        runCurrent()
        assertEquals(2, fixture.session.sent.filterIsInstance<ClientMessage.GetProfile>().size)
        fixture.controller.close()
    }
    @Test
    fun `route away during second claim batch still refreshes final authoritative profile`() = runTest {
        val fixture = publicTournamentFixture()
        fixture.session.server(ServerMessage.SessionReady("player-1"))
        runCurrent()
        val gifts = (1..101).map { id ->
            MailboxGift("gift-$id", "Quà", "Gift", "Nội dung", "Message", 1, 0, 1000, 9000, GiftState.AVAILABLE)
        }
        val secondEntered = CompletableDeferred<Unit>()
        val releaseSecond = CompletableDeferred<Unit>()
        val gateway = object : GiftGateway {
            var batches = 0
            override suspend fun page(page: Int, pageSize: Int) = GiftMailboxPage(
                gifts.drop(page * pageSize).take(pageSize), page, pageSize, gifts.size.toLong()
            )
            override suspend fun claim(id: String) = error("unused")
            override suspend fun claimAll(ids: List<String>): GiftClaimAllResult {
                batches++
                if (batches == 2) {
                    secondEntered.complete(Unit)
                    withContext(NonCancellable) { releaseSecond.await() }
                }
                return GiftClaimAllResult(ids.map { id ->
                    GiftClaimItem(id, result = GiftClaimResult(
                        gifts.first { it.campaignId == id }.copy(state = GiftState.CLAIMED), 1, 0, batches, 0
                    ))
                })
            }
        }
        fixture.controller.refreshProfile()
        runCurrent()
        assertTrue(fixture.controller.uiState.value.isProfileLoading)
        assertEquals(1, fixture.session.sent.filterIsInstance<ClientMessage.GetProfile>().size)

        val mailbox = GiftMailboxController(gateway, fixture.controller::refreshProfileAfterGiftClaim)
        mailbox.open()
        val claim = async { mailbox.claimAll() }
        secondEntered.await()
        try {
            runCurrent()
            assertEquals(2, gateway.batches)
            assertEquals(1, fixture.session.sent.filterIsInstance<ClientMessage.GetProfile>().size)
            // The first 100 receipts already belong to this account while batch 2 is pending.
            fixture.session.server(ServerMessage.ProfileData(
                PlayerProfileSnapshot(userId = "player-1", displayName = "Me", playerCode = "ME000001")
            ))
            runCurrent()
            assertEquals(2, fixture.session.sent.filterIsInstance<ClientMessage.GetProfile>().size)
            mailbox.reset() // Same-account route away: clear the view but retain wallet refreshes.
        } finally {
            releaseSecond.complete(Unit)
        }
        claim.await()
        runCurrent()
        assertFalse(mailbox.state.value.isOpen)
        assertTrue(mailbox.state.value.items.isEmpty())
        assertTrue(fixture.controller.uiState.value.isProfileLoading)
        fixture.session.server(ServerMessage.ProfileData(
            PlayerProfileSnapshot(
                userId = "player-1", displayName = "Me", playerCode = "ME000001",
                progression = PlayerProgressionSnapshot(gold = 100, experiencePoints = 100)
            )
        ))
        runCurrent()
        assertEquals(3, fixture.session.sent.filterIsInstance<ClientMessage.GetProfile>().size)
        assertTrue(fixture.controller.uiState.value.isProfileLoading)
        fixture.session.server(ServerMessage.ProfileData(
            PlayerProfileSnapshot(
                userId = "player-1", displayName = "Me", playerCode = "ME000001",
                progression = PlayerProgressionSnapshot(gold = 101, experiencePoints = 101)
            )
        ))
        runCurrent()
        assertEquals(101, fixture.controller.uiState.value.profile?.progression?.gold)
        assertEquals(101, fixture.controller.uiState.value.profile?.progression?.experiencePoints)
        assertFalse(fixture.controller.uiState.value.isProfileLoading)
        mailbox.close()
        fixture.controller.close()
    }

    @Test
    fun `public tournament data replaces list without clearing active tournament loading`() = runTest {
        val fixture = publicTournamentFixture()
        fixture.controller.openTournament()
        runCurrent()
        assertTrue(fixture.controller.uiState.value.isPublicTournamentsLoading)
        val first = publicTournament("first")
        fixture.session.server(ServerMessage.PublicTournamentsData(listOf(first)))
        runCurrent()
        assertEquals(listOf(first), fixture.controller.uiState.value.publicTournaments)
        assertFalse(fixture.controller.uiState.value.isPublicTournamentsLoading)
        assertTrue(fixture.controller.uiState.value.isTournamentLoading)

        val second = publicTournament("second")
        fixture.session.server(ServerMessage.PublicTournamentsData(listOf(second)))
        runCurrent()
        assertEquals(listOf(second), fixture.controller.uiState.value.publicTournaments)
        fixture.controller.close()
    }

    @Test
    fun `public tournament screen requests friends hub and unfiltered list`() = runTest {
        val fixture = publicTournamentFixture()
        fixture.controller.openTournament()
        runCurrent()
        assertTrue(ClientMessage.GetFriends in fixture.session.sent)
        assertTrue(ClientMessage.GetTournamentHub in fixture.session.sent)
        assertEquals(
            listOf(ClientMessage.GetPublicTournaments(PublicTournamentQuery())),
            fixture.session.sent.filterIsInstance<ClientMessage.GetPublicTournaments>()
        )
        fixture.controller.close()
    }

    @Test
    fun `public tournament invalidation requests latest filters only while screen open`() = runTest {
        val fixture = publicTournamentFixture()
        fixture.controller.openTournament()
        runCurrent()
        fixture.controller.updatePublicTournamentFilters(
            PublicTournamentFilters(nameQuery = "  Sunday  ", gameMode = ProtocolGameMode.ORDER, fee = TournamentFeeFilter.FREE)
        )
        fixture.session.server(ServerMessage.PublicTournamentsInvalidated)
        runCurrent()
        val expected = ClientMessage.GetPublicTournaments(
            PublicTournamentQuery("Sunday", ProtocolGameMode.ORDER, null, TournamentFeeFilter.FREE)
        )
        assertEquals(expected, fixture.session.sent.filterIsInstance<ClientMessage.GetPublicTournaments>().last())
        assertEquals(2, fixture.session.sent.filterIsInstance<ClientMessage.GetPublicTournaments>().size)
        fixture.controller.closeTournament()
        fixture.session.server(ServerMessage.PublicTournamentsInvalidated)
        advanceTimeBy(250)
        runCurrent()
        assertEquals(2, fixture.session.sent.filterIsInstance<ClientMessage.GetPublicTournaments>().size)
        fixture.controller.close()
    }

    @Test
    fun `public tournament rapid search emits only final query after 250 milliseconds`() = runTest {
        val fixture = publicTournamentFixture()
        fixture.controller.openTournament()
        runCurrent()
        fixture.controller.updatePublicTournamentFilters(PublicTournamentFilters(nameQuery = "S"))
        runCurrent()
        advanceTimeBy(100)
        fixture.controller.updatePublicTournamentFilters(PublicTournamentFilters(nameQuery = "Su"))
        runCurrent()
        advanceTimeBy(100)
        fixture.controller.updatePublicTournamentFilters(PublicTournamentFilters(nameQuery = "Sun"))
        runCurrent()
        advanceTimeBy(249)
        runCurrent()
        assertEquals(1, fixture.session.sent.filterIsInstance<ClientMessage.GetPublicTournaments>().size)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(
            listOf(
                ClientMessage.GetPublicTournaments(PublicTournamentQuery()),
                ClientMessage.GetPublicTournaments(PublicTournamentQuery(nameQuery = "Sun"))
            ),
            fixture.session.sent.filterIsInstance<ClientMessage.GetPublicTournaments>()
        )
        fixture.controller.close()
    }

    @Test
    fun `public tournament refresh bypasses pending debounce and join and create use visibility`() = runTest {
        val fixture = publicTournamentFixture()
        fixture.controller.openTournament()
        runCurrent()
        fixture.controller.updatePublicTournamentFilters(PublicTournamentFilters(nameQuery = " Finals "))
        fixture.controller.refreshPublicTournaments()
        fixture.controller.joinPublicTournament("tournament-1")
        fixture.controller.createTournament("Private", GameMode.ORDER, visibility = TournamentVisibility.PRIVATE)
        runCurrent()
        assertEquals(
            ClientMessage.GetPublicTournaments(PublicTournamentQuery(nameQuery = "Finals")),
            fixture.session.sent.filterIsInstance<ClientMessage.GetPublicTournaments>().last()
        )
        assertEquals(2, fixture.session.sent.filterIsInstance<ClientMessage.GetPublicTournaments>().size)
        assertTrue(ClientMessage.JoinPublicTournament("tournament-1") in fixture.session.sent)
        assertTrue(
            fixture.session.sent.filterIsInstance<ClientMessage.CreateTournament>()
                .any { it.visibility == TournamentVisibility.PRIVATE }
        )
        advanceTimeBy(250)
        runCurrent()
        assertEquals(2, fixture.session.sent.filterIsInstance<ClientMessage.GetPublicTournaments>().size)
        fixture.controller.close()
    }

    @Test
    fun `public tournament creation defaults to public while explicit private remains private`() = runTest {
        val fixture = publicTournamentFixture()
        fixture.controller.createTournament("Open", GameMode.ORDER)
        runCurrent() // Complete the server terms check before a separate creation intent.
        fixture.controller.createTournament("Invite only", GameMode.ORDER, visibility = TournamentVisibility.PRIVATE)
        runCurrent()

        assertEquals(
            listOf(TournamentVisibility.PUBLIC, TournamentVisibility.PRIVATE),
            fixture.session.sent.filterIsInstance<ClientMessage.CreateTournament>().map { it.visibility }
        )
        fixture.controller.close()
    }

    @Test
    fun `public tournament send failure clears public list loading`() = runTest {
        val fixture = publicTournamentFixture()
        fixture.session.close()
        runCurrent()

        fixture.controller.openTournament()
        assertTrue(fixture.controller.uiState.value.isPublicTournamentsLoading)
        runCurrent()

        assertFalse(fixture.controller.uiState.value.isPublicTournamentsLoading)
        assertEquals(emptyList(), fixture.session.sent.filterIsInstance<ClientMessage.GetPublicTournaments>())
        fixture.controller.close()
    }

    @Test
    fun `public tournament unrelated server error keeps list loading`() = runTest {
        val fixture = publicTournamentFixture()
        fixture.controller.openTournament()
        runCurrent()
        fixture.session.server(ServerMessage.Error("UNRELATED_ERROR", "Unrelated action failed"))
        runCurrent()

        assertTrue(fixture.controller.uiState.value.isPublicTournamentsLoading)
        fixture.controller.close()
    }

    @Test
    fun `public tournament clean close recovers loading and refreshes latest query once on reconnect`() = runTest {
        val fixture = publicTournamentFixture()
        fixture.session.server(ServerMessage.SessionReady("player-1"))
        runCurrent()
        fixture.controller.openTournament()
        runCurrent()
        assertEquals(1, fixture.session.sent.filterIsInstance<ClientMessage.GetPublicTournaments>().size)
        assertTrue(fixture.controller.uiState.value.isPublicTournamentsLoading)

        fixture.session.close()
        runCurrent()
        assertFalse(fixture.controller.uiState.value.isPublicTournamentsLoading)
        fixture.controller.updatePublicTournamentFilters(PublicTournamentFilters(nameQuery = "Old"))
        fixture.controller.updatePublicTournamentFilters(PublicTournamentFilters(
            nameQuery = "  Finals  ", gameMode = ProtocolGameMode.ORDER, fee = TournamentFeeFilter.PAID
        ))
        advanceTimeBy(1_000)
        runCurrent()
        val reconnectedSession = fixture.transport.sessions.last()
        reconnectedSession.server(ServerMessage.SessionReady("player-1"))
        runCurrent()
        assertEquals(
            listOf(ClientMessage.GetPublicTournaments(PublicTournamentQuery(
                nameQuery = "Finals", gameMode = ProtocolGameMode.ORDER, fee = TournamentFeeFilter.PAID
            ))),
            reconnectedSession.sent.filterIsInstance<ClientMessage.GetPublicTournaments>()
        )
        assertTrue(fixture.controller.uiState.value.isPublicTournamentsLoading)
        advanceTimeBy(250)
        runCurrent()
        assertEquals(1, reconnectedSession.sent.filterIsInstance<ClientMessage.GetPublicTournaments>().size)
        reconnectedSession.server(ServerMessage.PublicTournamentsData(emptyList()))
        runCurrent()
        assertFalse(fixture.controller.uiState.value.isPublicTournamentsLoading)
        fixture.controller.close()
    }

    @Test
    fun `tournament creation sends the selected fee without a schedule`() = runTest {
        val fixture = publicTournamentFixture()
        fixture.controller.createTournament("Manual", GameMode.ORDER, entryFee = 50)
        runCurrent()
        val command = fixture.session.sent.filterIsInstance<ClientMessage.CreateTournament>().single()
        assertEquals(50, command.entryFee)
        assertNull(command.schedule)
        fixture.controller.close()
    }

    @Test
    fun `leaving clears the creation notice before a reply or reconnect`() = runTest {
        val fixture = publicTournamentFixture()
        val tournament = scheduledLobby("active")
        fixture.session.server(ServerMessage.TournamentUpdated(tournament))
        fixture.session.server(ServerMessage.TournamentNotice("Created", code = "TOURNAMENT_CREATED"))
        runCurrent()
        assertNotNull(fixture.controller.uiState.value.tournamentNotice)

        fixture.controller.leaveTournament()
        runCurrent()
        assertNull(fixture.controller.uiState.value.tournamentNotice)
        assertEquals(ClientMessage.LeaveTournament("active"), fixture.session.sent.filterIsInstance<ClientMessage.LeaveTournament>().single())
        fixture.controller.close()
    }

    @Test
    fun `hub refresh and delayed creation notices cannot revive a cancelled tournament notice`() = runTest {
        val fixture = publicTournamentFixture()
        val tournament = scheduledLobby("active")
        val created = ServerMessage.TournamentNotice("Created", code = "TOURNAMENT_CREATED")
        fixture.session.server(ServerMessage.TournamentUpdated(tournament))
        fixture.session.server(created)
        runCurrent()
        assertNotNull(fixture.controller.uiState.value.tournamentNotice)

        fixture.session.server(ServerMessage.TournamentHubData(TournamentHubSnapshot(
            recentTournaments = listOf(tournament.copy(phase = TournamentPhase.CANCELLED))
        )))
        runCurrent()
        assertNull(fixture.controller.uiState.value.tournamentNotice)
        fixture.session.server(created)
        runCurrent()
        assertNull(fixture.controller.uiState.value.tournamentNotice)
        fixture.session.server(ServerMessage.TournamentUpdated(scheduledLobby("replacement")))
        fixture.session.server(created.copy(messageArgs = mapOf("tournamentId" to "active")))
        runCurrent()
        assertNull(fixture.controller.uiState.value.tournamentNotice)
        fixture.controller.close()
    }

    @Test
    fun `check in targets active lobby and prevents concurrent duplicate requests`() = runTest {
        val fixture = publicTournamentFixture()
        fixture.session.server(ServerMessage.SessionReady("player-1"))
        val now = epochMillis()
        val tournament = TournamentSnapshot(
            "scheduled", "Cup", "player-1", ProtocolGameMode.ORDER, TournamentPhase.LOBBY,
            players = listOf(TournamentPlayerSnapshot("player-1", "Tester", true, true)),
            schedule = TournamentScheduleSnapshot(now + 60_000, "UTC", now - 840_000, now - 840_000),
            serverTimeEpochMillis = now, createdAtEpochMillis = now
        )
        fixture.session.server(ServerMessage.TournamentUpdated(tournament))
        runCurrent()
        fixture.controller.checkInTournament()
        fixture.controller.checkInTournament()
        runCurrent()
        assertEquals(listOf(ClientMessage.CheckInTournament("scheduled")), fixture.session.sent.filterIsInstance<ClientMessage.CheckInTournament>())
        assertTrue(fixture.controller.uiState.value.isTournamentLoading)
        fixture.controller.close()
    }

    @Test
    fun `check in without scheduled lobby or after disconnect does not start loading`() = runTest {
        val fixture = publicTournamentFixture()
        fixture.controller.checkInTournament()
        runCurrent()
        assertFalse(fixture.controller.uiState.value.isTournamentLoading)
        fixture.session.close()
        runCurrent()
        fixture.controller.checkInTournament()
        runCurrent()
        assertTrue(fixture.session.sent.filterIsInstance<ClientMessage.CheckInTournament>().isEmpty())
        assertFalse(fixture.controller.uiState.value.isTournamentLoading)
        fixture.controller.close()
    }

    @Test
    fun `completion of a departed tournament preserves current tournament and pending action`() = runTest {
        val fixture = publicTournamentFixture()
        fixture.session.server(ServerMessage.SessionReady("player-1"))
        val a = scheduledLobby("A")
        val b = scheduledLobby("B")
        fixture.session.server(ServerMessage.TournamentUpdated(a))
        runCurrent()
        fixture.controller.leaveTournament()
        fixture.session.server(ServerMessage.TournamentHubData(TournamentHubSnapshot()))
        runCurrent()
        fixture.controller.joinPublicTournament("B")
        fixture.session.server(ServerMessage.TournamentUpdated(b))
        runCurrent()
        fixture.controller.checkInTournament()
        runCurrent()
        val pending = fixture.controller.uiState.value
        assertTrue(pending.isTournamentLoading)
        val cancelled = a.copy(phase = TournamentPhase.CANCELLED, serverTimeEpochMillis = 1L)
        repeat(2) { fixture.session.server(ServerMessage.TournamentUpdated(cancelled)) }
        runCurrent()
        val updated = fixture.controller.uiState.value
        assertEquals(b, updated.tournamentHub.activeTournament)
        assertEquals(listOf(cancelled), updated.tournamentHub.recentTournaments)
        assertEquals(pending.isTournamentLoading, updated.isTournamentLoading)
        assertEquals(pending.tournamentNotice, updated.tournamentNotice)
        assertEquals(pending.error, updated.error)
        assertEquals(pending.tournamentServerClock, updated.tournamentServerClock)
        assertEquals(listOf(ClientMessage.CheckInTournament("B")), fixture.session.sent.filterIsInstance<ClientMessage.CheckInTournament>())
        fixture.session.server(ServerMessage.TournamentUpdated(b.copy(players = b.players.map { it.copy(isCheckedIn = true) })))
        runCurrent()
        assertFalse(fixture.controller.uiState.value.isTournamentLoading)
        assertTrue(fixture.controller.uiState.value.tournamentHub.activeTournament!!.players.single().isCheckedIn)
        fixture.controller.close()
    }

    @Test
    fun `history only hub refresh preserves pending check in until its own response`() = runTest {
        val fixture = publicTournamentFixture()
        fixture.session.server(ServerMessage.SessionReady("player-1"))
        val b = scheduledLobby("B")
        val cancelled = scheduledLobby("A").copy(phase = TournamentPhase.CANCELLED)
        fixture.session.server(ServerMessage.TournamentUpdated(b))
        runCurrent()
        fixture.controller.checkInTournament()
        runCurrent()
        fixture.session.server(historyRefresh(TournamentHubSnapshot(
            activeTournament = b.copy(serverTimeEpochMillis = b.serverTimeEpochMillis!! + 100),
            recentTournaments = listOf(cancelled)
        )))
        fixture.session.server(backgroundProfile(PlayerProfileSnapshot("player-1", "Tester", "TEST",
            progression = PlayerProgressionSnapshot(gold = 900))))
        runCurrent()
        assertEquals("B", fixture.controller.uiState.value.tournamentHub.activeTournament?.tournamentId)
        assertEquals(listOf(cancelled), fixture.controller.uiState.value.tournamentHub.recentTournaments)
        assertEquals(900, fixture.controller.uiState.value.profile?.progression?.gold)
        assertEquals(b.serverTimeEpochMillis!! + 100, fixture.controller.uiState.value.tournamentServerClock?.serverEpochMillis)
        assertTrue(fixture.controller.uiState.value.isTournamentLoading)
        fixture.controller.checkInTournament()
        runCurrent()
        assertEquals(listOf(ClientMessage.CheckInTournament("B")), fixture.session.sent.filterIsInstance<ClientMessage.CheckInTournament>())
        fixture.session.server(ServerMessage.Error("TOURNAMENT_CHECK_IN_CLOSED", "Closed"))
        runCurrent()
        assertFalse(fixture.controller.uiState.value.isTournamentLoading)
        assertTrue(fixture.controller.uiState.value.error != null)
        fixture.controller.close()
    }

    @Test
    fun `unrelated completion preserves existing notice and error but current completion settles action`() = runTest {
        val fixture = publicTournamentFixture()
        val b = scheduledLobby("B")
        fixture.session.server(ServerMessage.TournamentUpdated(b))
        fixture.session.server(ServerMessage.TournamentNotice("Waiting"))
        fixture.session.server(ServerMessage.Error("UNKNOWN", "Existing error"))
        runCurrent()
        val before = fixture.controller.uiState.value
        val cancelled = scheduledLobby("A").copy(phase = TournamentPhase.CANCELLED)
        fixture.session.server(ServerMessage.TournamentUpdated(cancelled))
        runCurrent()
        assertEquals(before.tournamentNotice, fixture.controller.uiState.value.tournamentNotice)
        assertEquals(before.error, fixture.controller.uiState.value.error)
        fixture.session.server(historyRefresh(TournamentHubSnapshot(activeTournament = b,
            recentTournaments = listOf(cancelled.copy(finishedAtEpochMillis = 42L)))))
        runCurrent()
        assertEquals(before.tournamentNotice, fixture.controller.uiState.value.tournamentNotice)
        assertEquals(before.error, fixture.controller.uiState.value.error)
        fixture.controller.leaveTournament()
        runCurrent()
        assertTrue(fixture.controller.uiState.value.isTournamentLoading)
        fixture.session.server(ServerMessage.TournamentUpdated(b.copy(phase = TournamentPhase.CANCELLED)))
        runCurrent()
        assertNull(fixture.controller.uiState.value.tournamentHub.activeTournament)
        assertFalse(fixture.controller.uiState.value.isTournamentLoading)
        assertNull(fixture.controller.uiState.value.tournamentNotice)
        assertNull(fixture.controller.uiState.value.error)
        assertEquals(listOf("B", "A"), fixture.controller.uiState.value.tournamentHub.recentTournaments.map { it.tournamentId })
        fixture.controller.close()
    }

    @Test
    fun `explicit hub response settles loading even when only completed history changed`() = runTest {
        val fixture = publicTournamentFixture()
        val b = scheduledLobby("B")
        fixture.session.server(ServerMessage.TournamentUpdated(b))
        runCurrent()
        fixture.controller.openTournament()
        runCurrent()
        assertTrue(fixture.controller.uiState.value.isTournamentLoading)
        fixture.session.server(ServerMessage.TournamentHubData(TournamentHubSnapshot(activeTournament = b,
            recentTournaments = listOf(scheduledLobby("A").copy(phase = TournamentPhase.CANCELLED)))))
        runCurrent()
        assertFalse(fixture.controller.uiState.value.isTournamentLoading)
        assertEquals("B", fixture.controller.uiState.value.tournamentHub.activeTournament?.tournamentId)
        fixture.controller.close()
    }

    @Test
    fun `background refund updates wallet without dismissing the current tournament error`() = runTest {
        val fixture = publicTournamentFixture()
        fixture.session.server(ServerMessage.SessionReady("player-1"))
        val b = scheduledLobby("B")
        val cancelled = scheduledLobby("A").copy(phase = TournamentPhase.CANCELLED)
        fixture.session.server(ServerMessage.TournamentUpdated(b))
        runCurrent()
        fixture.controller.checkInTournament()
        runCurrent()
        fixture.session.server(ServerMessage.TournamentNotice("Waiting for B"))
        fixture.session.server(ServerMessage.Error("TOURNAMENT_CHECK_IN_CLOSED", "Closed"))
        runCurrent()
        val before = fixture.controller.uiState.value
        assertTrue(before.error != null)
        assertFalse(before.isTournamentLoading)
        val refund = PlayerProfileSnapshot("player-1", "Tester", "TEST",
            progression = PlayerProgressionSnapshot(gold = 900))
        // Real cancellation sends history then refund. The profile marker is self-contained:
        // replaying the refund without a preceding hub must also preserve the displayed error.
        fixture.session.server(historyRefresh(TournamentHubSnapshot(activeTournament = b,
            recentTournaments = listOf(cancelled))))
        runCurrent()
        val historyClock = fixture.controller.uiState.value.tournamentServerClock
        repeat(2) { fixture.session.server(backgroundProfile(refund)) }
        runCurrent()
        val after = fixture.controller.uiState.value
        assertEquals(before.error, after.error)
        assertEquals(before.tournamentNotice, after.tournamentNotice)
        assertEquals(before.isTournamentLoading, after.isTournamentLoading)
        assertEquals(b, after.tournamentHub.activeTournament)
        assertEquals(listOf(cancelled), after.tournamentHub.recentTournaments)
        assertEquals(900, after.profile?.progression?.gold)
        assertEquals(before.tournamentServerClock?.serverEpochMillis, after.tournamentServerClock?.serverEpochMillis)
        assertEquals(historyClock, after.tournamentServerClock)
        fixture.controller.checkInTournament()
        runCurrent()
        assertEquals(listOf(ClientMessage.CheckInTournament("B"), ClientMessage.CheckInTournament("B")),
            fixture.session.sent.filterIsInstance<ClientMessage.CheckInTournament>())
        fixture.session.server(ServerMessage.TournamentUpdated(b.copy(players = b.players.map { it.copy(isCheckedIn = true) })))
        runCurrent()
        assertNull(fixture.controller.uiState.value.error)
        assertFalse(fixture.controller.uiState.value.isTournamentLoading)
        fixture.controller.close()
    }

    @Test
    fun `explicit profile response still dismisses the error after a background refund`() = runTest {
        val fixture = publicTournamentFixture()
        fixture.session.server(ServerMessage.SessionReady("player-1"))
        fixture.session.server(ServerMessage.Error("TOURNAMENT_CHECK_IN_CLOSED", "Closed"))
        runCurrent()
        fixture.controller.refreshProfile()
        runCurrent()
        assertTrue(fixture.controller.uiState.value.isProfileLoading)
        fixture.session.server(ServerMessage.Error("TOURNAMENT_CHECK_IN_CLOSED", "Closed during refresh"))
        runCurrent()
        val errorDuringRefresh = fixture.controller.uiState.value.error
        assertTrue(errorDuringRefresh != null)
        val profile = PlayerProfileSnapshot("player-1", "Tester", "TEST")
        fixture.session.server(backgroundProfile(profile))
        runCurrent()
        assertTrue(fixture.controller.uiState.value.isProfileLoading)
        assertEquals(errorDuringRefresh, fixture.controller.uiState.value.error)
        fixture.session.server(ServerMessage.ProfileData(profile))
        runCurrent()
        assertFalse(fixture.controller.uiState.value.isProfileLoading)
        assertNull(fixture.controller.uiState.value.error)
        fixture.controller.close()
    }

    private fun backgroundProfile(profile: PlayerProfileSnapshot): ServerMessage =
        ProtocolJson.decodeFromString(
            """{"type":"profile_data","profile":${ProtocolJson.encodeToString(profile)},"isBackgroundRefresh":true}""")

    private fun historyRefresh(hub: TournamentHubSnapshot): ServerMessage =
        ServerMessage.TournamentHubData(hub, isHistoryRefresh = true)

    @Test
    fun `historical finished update does not settle admission while no active tournament exists`() = runTest {
        val fixture = publicTournamentFixture()
        fixture.controller.joinPublicTournament("B")
        runCurrent()
        assertTrue(fixture.controller.uiState.value.isTournamentLoading)
        val finished = scheduledLobby("A").copy(phase = TournamentPhase.FINISHED)
        fixture.session.server(ServerMessage.TournamentUpdated(finished))
        runCurrent()
        assertNull(fixture.controller.uiState.value.tournamentHub.activeTournament)
        assertTrue(fixture.controller.uiState.value.isTournamentLoading)
        assertEquals(listOf(finished), fixture.controller.uiState.value.tournamentHub.recentTournaments)
        fixture.session.server(ServerMessage.TournamentUpdated(scheduledLobby("B")))
        runCurrent()
        assertEquals("B", fixture.controller.uiState.value.tournamentHub.activeTournament?.tournamentId)
        assertFalse(fixture.controller.uiState.value.isTournamentLoading)
        fixture.controller.close()
    }

    private fun scheduledLobby(id: String): TournamentSnapshot {
        val now = epochMillis()
        return TournamentSnapshot(id, "Cup $id", "player-1", ProtocolGameMode.ORDER, TournamentPhase.LOBBY,
            players = listOf(TournamentPlayerSnapshot("player-1", "Tester", true, true)),
            schedule = TournamentScheduleSnapshot(now + 60_000, "UTC", now - 840_000, now - 840_000),
            serverTimeEpochMillis = now, createdAtEpochMillis = now)
    }

    private fun TestScope.publicTournamentFixture(): PublicTournamentFixture {
        val transport = PublicTournamentTransport()
        val controller = GameController(
            "ws://test", InMemoryResumeTokenStore().apply { save("ws://test", "existing-guest-session") },
            transport = transport, controllerScope = backgroundScope
        )
        controller.openRoomBrowser("Tester")
        runCurrent()
        return PublicTournamentFixture(controller, transport)
    }

    private fun publicTournament(id: String) = PublicTournamentSummary(
        tournamentId = id,
        name = id,
        hostPlayerId = "host",
        hostDisplayName = "Host",
        gameMode = ProtocolGameMode.ORDER,
        playerCount = 1,
        maxPlayers = 4,
        entryFee = 0,
        prizePool = 0,
        createdAtEpochMillis = 1L
    )

    @Test
    fun `matchmaking rejection stops search and preserves actionable reason`() {
        val rejected = GameState(
            lobbyStage = LobbyStage.MATCHMAKING,
            isSearching = true,
            isMatchmaking = true,
            matchmakingStartedAtMillis = 123L,
            error = "stale"
        ).withPlayFlowRejection(
            code = "TOURNAMENT_ACTIVE",
            message = "Hãy rời hoặc hoàn tất giải đấu hiện tại trước."
        )

        assertEquals(LobbyStage.SELECT_MODE, rejected.lobbyStage)
        assertFalse(rejected.isSearching)
        assertFalse(rejected.isMatchmaking)
        assertNull(rejected.matchmakingStartedAtMillis)
        assertEquals(
            PlayFlowRejection(
                code = "TOURNAMENT_ACTIVE",
                message = "Hãy rời hoặc hoàn tất giải đấu hiện tại trước."
            ),
            rejected.playFlowRejection
        )
        assertNull(rejected.error)
    }

    @Test
    fun `room creation rejection stops loading without changing room browser`() {
        val rejected = GameState(
            lobbyStage = LobbyStage.ROOM_BROWSER,
            isSearching = true,
            error = "stale"
        ).withPlayFlowRejection(
            code = "TOURNAMENT_ACTIVE",
            message = "Hãy rời hoặc hoàn tất giải đấu hiện tại trước khi tiếp tục."
        )

        assertEquals(LobbyStage.ROOM_BROWSER, rejected.lobbyStage)
        assertFalse(rejected.isSearching)
        assertEquals("TOURNAMENT_ACTIVE", rejected.playFlowRejection?.code)
        assertNull(rejected.error)
    }

    @Test
    fun `authoritative room snapshot keeps avatar and frame synchronized for every player`() {
        val snapshot = GameSnapshot(
            roomId = "room-1",
            roomName = "Avatar room",
            hostId = "player-1",
            gameMode = ProtocolGameMode.ORDER,
            phase = RoomPhase.WAITING,
            players = listOf(
                PlayerSnapshot(
                    id = "player-1",
                    name = "Me",
                    score = 0,
                    avatarId = "avatar-uploaded",
                    frameId = "frame_lightning"
                ),
                PlayerSnapshot(
                    id = "player-2",
                    name = "Opponent",
                    score = 0,
                    avatarId = "avatar-opponent",
                    frameId = "frame_wildfire"
                )
            )
        )

        val synchronized = GameState(
            player = PlayerState(
                name = "Stale",
                id = "player-1",
                avatarId = "avatar-stale",
                frameId = "frame_default"
            )
        ).applyAuthoritativeSnapshot(snapshot, "player-1")

        assertEquals("avatar-uploaded", synchronized.player.avatarId)
        assertEquals("frame_lightning", synchronized.player.frameId)
        assertEquals("avatar-opponent", synchronized.opponent.avatarId)
        assertEquals("frame_wildfire", synchronized.opponent.frameId)
    }

    @Test
    fun `returning home clears a failed room deep link and its error`() {
        val state = GameState(
            pendingRoomLinkId = "expired-room",
            pendingRoomLinkListVersion = 7,
            error = "Room no longer exists",
            isSearching = true,
            lobbyStage = LobbyStage.ROOM_BROWSER
        )

        val home = state.returnHome()

        assertNull(home.pendingRoomLinkId)
        assertEquals(home.roomListVersion, home.pendingRoomLinkListVersion)
        assertNull(home.error)
        assertFalse(home.isSearching)
        assertEquals(LobbyStage.SELECT_MODE, home.lobbyStage)
    }

    @Test
    fun `quota messages replace local snapshot with server truth`() {
        val staleQuota = quota(remaining = 3)
        val refreshedQuota = quota(remaining = 5)

        val loaded = GameState().withPlayQuota(ServerMessage.PlayQuotaData(staleQuota))
        val rewarded = loaded.withRewardedAdBonus(
            ServerMessage.RewardedAdBonusResult(
                requestId = "request-1",
                status = RewardedAdBonusStatus.GRANTED,
                quota = refreshedQuota
            ),
            notice = "2 online matches added"
        )

        assertEquals(5, rewarded.playQuota?.remainingMatches)
        assertEquals(RewardedAdBonusStatus.GRANTED, rewarded.rewardedAdBonusResult?.status)
        assertEquals("2 online matches added", rewarded.profileNotice)
        assertFalse(rewarded.showPlayQuotaExhaustedDialog)
    }

    @Test
    fun `play quota exhausted opens dialog without changing lobby destination`() {
        val state = GameState(
            lobbyStage = LobbyStage.ROOM_BROWSER,
            currentRoomId = null,
            isProfileOpen = false
        )

        val updated = state.withPlayQuotaError(
            ServerMessage.Error("PLAY_QUOTA_EXHAUSTED", "No online matches left"),
            localizedMessage = "No online matches left"
        )

        assertTrue(updated.showPlayQuotaExhaustedDialog)
        assertEquals(LobbyStage.ROOM_BROWSER, updated.lobbyStage)
        assertFalse(updated.isProfileOpen)
        assertEquals("No online matches left", updated.error)
    }

    @Test
    fun `rematch failure reducer uses localized message instead of legacy fallback`() {
        val error = ServerMessage.Error(
            code = "OPPONENT_LEFT",
            message = "Đối thủ đã rời phòng.",
        )
        val localized = LocalizedMessageMapper(LocalizationService(AppLanguage.ENGLISH)).message(error)

        val failed = GameState(isGameOver = true, isRematchActionPending = true)
            .withRematchError(error, localized)

        assertEquals("The action could not be completed. Please try again.", failed.rematchNotice)
        assertEquals("OPPONENT_LEFT", failed.rematchNoticeErrorCode)
    }

    @Test
    fun `older snapshot from current room cannot overwrite rematch state`() {
        val state = GameState(
            currentRoomId = "room-1",
            latestGameSequence = 42L,
            isRematchRequestedByOpponent = true
        )

        assertFalse(state.canApplyGameSnapshot("room-1", 41L))
        assertTrue(state.canApplyGameSnapshot("room-1", 42L))
        assertTrue(state.canApplyGameSnapshot("room-2", 1L))
    }

    @Test
    fun `pending social badge counts incoming friend and room invitations only`() {
        val incoming = listOf(
            friendRequest("incoming-1", "player-1"),
            friendRequest("incoming-2", "player-2")
        )
        val outgoing = listOf(friendRequest("outgoing-1", "player-3"))
        val roomInvitation = ServerMessage.RoomInvitation(
            invitationId = "room-invitation-1",
            fromUserId = "player-4",
            fromDisplayName = "Player 4",
            roomId = "room-1",
            roomName = "Test room",
            expiresAtEpochMillis = 10_000L
        )
        val state = GameState(
            social = FriendsSnapshot(incomingRequests = incoming, outgoingRequests = outgoing),
            roomInvitations = listOf(roomInvitation)
        )

        assertEquals(3, state.pendingSocialInvitationCount)
    }

    @Test
    fun `match start closes overlays and pending room invitation prompt`() {
        val invitation = ServerMessage.RoomInvitation(
            invitationId = "room-invitation-1",
            fromUserId = "player-1",
            fromDisplayName = "Player 1",
            roomId = "room-1",
            roomName = "Test room",
            expiresAtEpochMillis = 10_000L
        )
        val state = GameState(
            isProfileOpen = true,
            isProfileLoading = true,
            isLeaderboardOpen = true,
            isLeaderboardLoading = true,
            isFriendsOpen = true,
            isFriendsLoading = true,
            roomInvitationPrompt = invitation
        )

        val prepared = state.prepareForMatchStart()

        assertFalse(prepared.isProfileOpen)
        assertFalse(prepared.isProfileLoading)
        assertFalse(prepared.isLeaderboardOpen)
        assertFalse(prepared.isLeaderboardLoading)
        assertFalse(prepared.isFriendsOpen)
        assertFalse(prepared.isFriendsLoading)
        assertNull(prepared.roomInvitationPrompt)
    }

    @Test
    fun `notifications preserve the previous destination when opened and closed`() {
        val previous = GameState(
            isProfileOpen = true,
            isFriendsOpen = true,
            isClanOpen = true,
            isShopOpen = true,
            error = "Old error"
        )

        val opened = previous.openNotificationsOverlay()

        assertTrue(opened.isNotificationsOpen)
        assertTrue(opened.isProfileOpen)
        assertTrue(opened.isFriendsOpen)
        assertTrue(opened.isClanOpen)
        assertTrue(opened.isShopOpen)
        assertNull(opened.error)

        val closed = opened.closeNotificationsOverlay()

        assertFalse(closed.isNotificationsOpen)
        assertTrue(closed.isProfileOpen)
        assertTrue(closed.isFriendsOpen)
        assertTrue(closed.isClanOpen)
        assertTrue(closed.isShopOpen)
    }

    @Test
    fun `post match friend action recognizes recent opponent and pending requests`() {
        val opponentId = "player-2"
        val recent = RecentPlayerSnapshot(
            userId = opponentId,
            displayName = "Opponent",
            playerCode = "OPPONENT",
            lastPlayedAtEpochMillis = 1_000L,
            matchesPlayed = 1
        )
        val base = GameState(
            profile = PlayerProfileSnapshot(userId = "player-1", displayName = "Me", playerCode = "ME000001"),
            opponent = PlayerState("Opponent", id = opponentId),
            social = FriendsSnapshot(recentPlayers = listOf(recent))
        )
        assertEquals(PostMatchFriendStatus.AVAILABLE, base.postMatchFriendStatus)

        val outgoing = base.copy(
            social = base.social.copy(outgoingRequests = listOf(friendRequest("request-1", opponentId)))
        )
        assertEquals(PostMatchFriendStatus.REQUEST_SENT, outgoing.postMatchFriendStatus)

        val incoming = base.copy(
            social = base.social.copy(incomingRequests = listOf(friendRequest("request-2", opponentId)))
        )
        assertEquals(PostMatchFriendStatus.REQUEST_RECEIVED, incoming.postMatchFriendStatus)
    }

    @Test
    fun `friend relationship takes priority over recent opponent`() {
        val opponentId = "player-2"
        val state = GameState(
            profile = PlayerProfileSnapshot(userId = "player-1", displayName = "Me", playerCode = "ME000001"),
            opponent = PlayerState("Opponent", id = opponentId),
            social = FriendsSnapshot(
                friends = listOf(FriendSnapshot(opponentId, "Opponent", "OPPONENT")),
                recentPlayers = listOf(
                    RecentPlayerSnapshot(opponentId, "Opponent", "OPPONENT", lastPlayedAtEpochMillis = 1_000L, matchesPlayed = 2)
                )
            )
        )

        assertEquals(PostMatchFriendStatus.FRIEND, state.postMatchFriendStatus)
    }

    @Test
    fun `wrong selection updates local mistake count immediately`() {
        val state = GameState(
            currentTarget = 7,
            player = PlayerState("Me", currentTarget = 7, wrongSelections = 2, combo = 4)
        )

        val updated = state.registerOptimisticNumberSelection(9)

        assertEquals(3, updated.player.wrongSelections)
        assertEquals(0, updated.player.combo)
        assertEquals(state, state.registerOptimisticNumberSelection(7))
    }

    @Test
    fun `connection loss during play cannot leak a rematch notice into results`() {
        val playing = GameState(
            isMatchStarted = true,
            currentRoomId = "room-1",
            currentTarget = 4,
            player = PlayerState("Me", score = 20),
            opponent = PlayerState("Opponent", score = 10)
        )

        for (code in listOf("CONNECTION_NOT_READY", "CONNECTION_FAILED", "SEND_FAILED")) {
            val disconnected = playing.withRematchError(ServerMessage.Error(code, "Connection failed"))
            assertEquals(playing, disconnected)

            val recovered = disconnected.withReadySession("player-1")
            val result = recovered.copy(isGameOver = true)
            assertNull(result.rematchNotice)
            assertNull(result.rematchNoticeErrorCode)
            assertEquals("room-1", result.currentRoomId)
            assertEquals(4, result.currentTarget)
            assertEquals(20, result.player.score)
            assertEquals(10, result.opponent.score)
        }
    }

    @Test
    fun `background connection errors preserve confirmed rematch invitations`() {
        for (requestedByMe in listOf(true, false)) {
            val waiting = GameState(
                isGameOver = true,
                isRematchRequestedByMe = requestedByMe,
                isRematchRequestedByOpponent = !requestedByMe,
                rematchExpiresAtEpochMillis = 10_000L,
                rematchNotice = "Confirmed invitation"
            )
            val updated = waiting.withRematchError(
                ServerMessage.Error("CONNECTION_NOT_READY", "Connection failed")
            )

            assertEquals(waiting, updated)
            assertEquals("Confirmed invitation", updated.withReadySession("me").rematchNotice)
        }
    }

    @Test
    fun `failed pending rematch becomes retryable and clears its network notice on resume`() {
        for (code in listOf("CONNECTION_NOT_READY", "CONNECTION_FAILED", "SEND_FAILED")) {
            val pending = GameState(
                isGameOver = true,
                isRematchActionPending = true,
                isRematchRequestedByMe = true,
                rematchNotice = "Sending request",
                error = "Old error"
            )
            val failed = pending.withRematchError(ServerMessage.Error(code, "Connection failed"))

            assertFalse(failed.isRematchActionPending)
            assertFalse(failed.isRematchRequestedByMe)
            assertEquals("Connection failed", failed.rematchNotice)
            assertEquals(code, failed.rematchNoticeErrorCode)

            val recovered = failed.withReadySession("me")
            assertNull(recovered.rematchNotice)
            assertNull(recovered.rematchNoticeErrorCode)
            assertNull(recovered.error)
            assertFalse(recovered.isSearching)
            assertEquals("me", recovered.player.id)
        }
    }

    @Test
    fun `session recovery preserves non network rematch failures`() {
        val failed = GameState(isGameOver = true, isRematchActionPending = true)
            .withRematchError(ServerMessage.Error("OPPONENT_LEFT", "Opponent left"))

        val recovered = failed.withReadySession("me")

        assertFalse(recovered.isRematchActionPending)
        assertEquals("Opponent left", recovered.rematchNotice)
        assertEquals("OPPONENT_LEFT", recovered.rematchNoticeErrorCode)
    }

    @Test
    fun `session recovery does not classify rematch notices by their text`() {
        val state = GameState(isGameOver = true, rematchNotice = "Connection failed")
        assertEquals("Connection failed", state.withReadySession("me").rematchNotice)
    }

    @Test
    fun `temporary connection and service failures use recovery feedback instead of global red text`() {
        for (code in listOf("CONNECTION_NOT_READY", "CONNECTION_FAILED", "SEND_FAILED")) {
            val failed = GameState(error = globalErrorMessage(ServerMessage.Error(code, "Connection failed"), "Unavailable"))
            assertNull(failed.error)
            assertNull(failed.withReadySession("me").error)
        }
        assertNull(globalErrorMessage(ServerMessage.Error("LEADERBOARD_UNAVAILABLE", "Unavailable"), "Unavailable"))
        assertEquals(
            "Wrong password",
            globalErrorMessage(ServerMessage.Error("WRONG_PASSWORD", "Wrong password"), "Wrong password")
        )
    }

    @Test
    fun `background transport failure does not put unavailable text on the playing screen`() = runTest {
        val fixture = publicTournamentFixture()
        val game = GameSnapshot(
            roomId = "room-1", roomName = "My room", hostId = "player-1",
            gameMode = ProtocolGameMode.ORDER, phase = RoomPhase.PLAYING,
            players = listOf(PlayerSnapshot("player-1", "Tester", 50), PlayerSnapshot("peer", "Peer", 0)),
            selectedNumbers = listOf(1, 2, 3, 4, 5), sequence = 8
        )
        try {
            fixture.session.server(ServerMessage.SessionReady("player-1", currentGame = game))
            runCurrent()
            fixture.session.server(ServerMessage.Error("CONNECTION_NOT_READY", "Unavailable"))
            runCurrent()
            val state = fixture.controller.uiState.value
            assertNull(state.error)
            assertEquals("room-1", state.currentRoomId)
            assertTrue(state.isMatchStarted)
            assertEquals(50, state.score)
        } finally { fixture.controller.close() }
    }

    @Test
    fun `service recovery reloads reads without resubmitting a failed action`() = runTest {
        val fixture = publicTournamentFixture()
        try {
            fixture.session.server(ServerMessage.SessionReady("player-1"))
            fixture.session.server(ServerMessage.ProfileData(PlayerProfileSnapshot("player-1", "Tester", "CODE")))
            runCurrent()
            fixture.session.server(ServerMessage.Error("PROFILE_UPDATE_UNAVAILABLE", "Unavailable"))
            runCurrent()
            assertNull(fixture.controller.uiState.value.error)
            assertTrue(fixture.controller.uiState.value.serviceRecoveryAvailable)
            val before = fixture.session.sent.size

            fixture.controller.retryServiceReads()
            runCurrent()

            val retried = fixture.session.sent.drop(before)
            assertTrue(ClientMessage.ListRooms in retried)
            assertTrue(ClientMessage.GetProfile in retried)
            assertTrue(retried.all { it == ClientMessage.ListRooms || it == ClientMessage.GetProfile || it == ClientMessage.GetPlayQuota })
            assertFalse(fixture.controller.uiState.value.serviceRecoveryAvailable)
        } finally { fixture.controller.close() }
    }

    @Test
    fun `an unsaved profile does not replace a later unrelated action error`() = runTest {
        val fixture = publicTournamentFixture()
        try {
            fixture.session.server(ServerMessage.SessionReady("player-1"))
            runCurrent()
            fixture.controller.saveProfile("New name", null)
            runCurrent()
            fixture.session.server(ServerMessage.Error("PROFILE_UPDATE_UNAVAILABLE", "Unavailable"))
            runCurrent()
            assertTrue(!fixture.controller.uiState.value.profileSaveError.isNullOrBlank())
            fixture.controller.closeProfile()
            fixture.session.server(ServerMessage.Error("INVALID_PLAYER_CODE", "Invalid code"))
            runCurrent()
            assertEquals("Thông tin đã nhập không hợp lệ.", fixture.controller.uiState.value.error)
            assertTrue(!fixture.controller.uiState.value.profileSaveError.isNullOrBlank())
        } finally { fixture.controller.close() }
    }

    @Test
    fun `session setup errors from a reconnect show no screen text`() = runTest {
        val fixture = publicTournamentFixture()
        try {
            fixture.session.server(ServerMessage.SessionReady("player-1"))
            runCurrent()
            for (code in listOf("AUTH_REQUIRED", "INVALID_NAME", "INVALID_ACCESS_TOKEN", "INVALID_RESUME_TOKEN")) {
                fixture.session.server(ServerMessage.Error(code, "Setup failed"))
                runCurrent()
                assertEquals(null, fixture.controller.uiState.value.error, code)
            }
        } finally { fixture.controller.close() }
    }

    @Test
    fun `unavailable leaderboard stops loading while reload keeps the screen retryable`() = runTest {
        val fixture = publicTournamentFixture()
        try {
            fixture.session.server(ServerMessage.SessionReady("player-1"))
            fixture.session.server(ServerMessage.ProfileData(PlayerProfileSnapshot("player-1", "Tester", "CODE")))
            runCurrent()
            fixture.controller.openLeaderboard()
            runCurrent()
            assertTrue(fixture.controller.uiState.value.isLeaderboardLoading)
            fixture.session.server(ServerMessage.Error("LEADERBOARD_UNAVAILABLE", "Unavailable"))
            runCurrent()
            assertFalse(fixture.controller.uiState.value.isLeaderboardLoading)
            assertTrue(fixture.controller.uiState.value.isLeaderboardOpen)
            assertTrue(fixture.controller.uiState.value.serviceRecoveryAvailable)
            fixture.controller.retryServiceReads()
            runCurrent()
            assertTrue(fixture.controller.uiState.value.isLeaderboardLoading)
        } finally { fixture.controller.close() }
    }

    @Test
    fun `latency monitoring waits for session restoration after disconnect`() = runTest {
        val fixture = publicTournamentFixture()
        try {
            fixture.session.server(ServerMessage.SessionReady("player-1"))
            runCurrent()
            fixture.session.close()
            runCurrent()
            advanceTimeBy(10_000)
            runCurrent()
            val attempts = fixture.transport.sessions.drop(1)
            assertTrue(attempts.isNotEmpty())
            assertTrue(attempts.flatMap { it.sent }.none { it is ClientMessage.MeasureLatency })
            assertNull(fixture.controller.uiState.value.error)
        } finally { fixture.controller.close() }
    }

    @Test
    fun `unrelated server errors leave rematch state unchanged`() {
        val state = GameState(
            isGameOver = true,
            isRematchActionPending = true,
            isRematchRequestedByOpponent = true,
            rematchNotice = "Accepting invitation"
        )
        assertEquals(state, state.withRematchError(ServerMessage.Error("WRONG_PASSWORD", "Wrong password")))
    }

    private fun friendRequest(requestId: String, userId: String) = FriendRequestSnapshot(
        requestId = requestId,
        userId = userId,
        displayName = userId,
        playerCode = userId.uppercase()
    )

    private fun quota(remaining: Int) = PlayQuotaSnapshot(
        quotaDate = "2026-09-12",
        matchesConsumed = 10 - remaining,
        remainingMatches = remaining,
        nextResetAtEpochMillis = 1_789_148_400_000L,
        rewardedAdAvailability = RewardedAdAvailability.DEV_SIMULATED
    )
}

private data class PublicTournamentFixture(
    val controller: GameController,
    val transport: PublicTournamentTransport
) {
    val session get() = transport.sessions.first()
}

private class PublicTournamentTransport : SocketTransport {
    val sessions = mutableListOf(PublicTournamentSession())
    private var firstAttempt = true

    override suspend fun webSocket(url: String, block: suspend (SocketSession) -> Unit) {
        val session = if (firstAttempt) {
            firstAttempt = false
            sessions.first()
        } else {
            PublicTournamentSession().also(sessions::add)
        }
        block(session)
    }
}

private class PublicTournamentSession : SocketSession {
    override val incoming = Channel<Frame>(Channel.UNLIMITED)
    val sent = mutableListOf<ClientMessage>()

    override suspend fun send(frame: Frame) {
        val message = ProtocolJson.decodeFromString<ClientMessage>((frame as Frame.Text).readText())
        sent += message
        if (message == ClientMessage.GetContentTerms) {
            server(ServerMessage.ContentTermsData(ContentTermsStatus("2026-10-20", null, enforced = false)))
        }
    }

    override suspend fun close() { incoming.close() }

    override suspend fun closeReason(): String? = null

    suspend fun server(message: ServerMessage) {
        incoming.send(Frame.Text(ProtocolJson.encodeToString(message)))
    }
}
