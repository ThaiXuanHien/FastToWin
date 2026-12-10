package com.hienthai.fastowin.state

import com.hienthai.fastowin.data.network.GameSocketClient
import com.hienthai.fastowin.data.network.ResumeTokenStore
import com.hienthai.fastowin.data.network.SocketConnectionState
import com.hienthai.fastowin.data.network.SocketTransport
import com.hienthai.fastowin.navigation.GameMode
import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.LocalizationService
import com.hienthai.fastowin.localization.LocalizedMessageMapper
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.platform.AVATAR_UPLOAD_MAX_BYTES
import com.hienthai.fastowin.platform.epochMillis
import com.hienthai.fastowin.platform.RewardedAdReceipt
import com.hienthai.fastowin.protocol.ClientMessage
import com.hienthai.fastowin.protocol.FriendPresence
import com.hienthai.fastowin.protocol.ClanDonationCurrency
import com.hienthai.fastowin.protocol.ClanDonationStatus
import com.hienthai.fastowin.protocol.CosmeticType
import com.hienthai.fastowin.protocol.DailyCheckInSnapshot
import com.hienthai.fastowin.protocol.GameSnapshot
import com.hienthai.fastowin.protocol.MatchForfeitReason
import com.hienthai.fastowin.protocol.GoldExchangeStatus
import com.hienthai.fastowin.protocol.MAX_PROFILE_DISPLAY_NAME_LENGTH
import com.hienthai.fastowin.protocol.PROFILE_AVATAR_IDS
import com.hienthai.fastowin.protocol.ProtocolGameMode
import com.hienthai.fastowin.protocol.PushPreferencesSnapshot
import com.hienthai.fastowin.protocol.MatchType
import com.hienthai.fastowin.protocol.RewardedAdProvider
import com.hienthai.fastowin.protocol.RematchEvent
import com.hienthai.fastowin.protocol.RoomPhase
import com.hienthai.fastowin.protocol.ServerMessage
import com.hienthai.fastowin.protocol.TournamentVisibility
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.random.Random
import kotlin.time.TimeMark
import kotlin.time.TimeSource

class GameController private constructor(
    serverUrl: String,
    resumeTokenStore: ResumeTokenStore,
    accountDisplayName: String?,
    accessTokenProvider: (suspend (forceRefresh: Boolean) -> String?)?,
    onAccountSessionExpired: ((String) -> Unit)?,
    initialLanguage: AppLanguage,
    private val onProfileDisplayNameChanged: (String) -> Unit,
    transport: SocketTransport?,
    controllerScope: CoroutineScope?
) {
    constructor(
        serverUrl: String,
        resumeTokenStore: ResumeTokenStore,
        accountDisplayName: String? = null,
        accessTokenProvider: (suspend (forceRefresh: Boolean) -> String?)? = null,
        onAccountSessionExpired: ((String) -> Unit)? = null,
        initialLanguage: AppLanguage = AppLanguage.VIETNAMESE,
        onProfileDisplayNameChanged: (String) -> Unit = {}
    ) : this(
        serverUrl, resumeTokenStore, accountDisplayName, accessTokenProvider,
        onAccountSessionExpired, initialLanguage, onProfileDisplayNameChanged, null, null
    )

    internal constructor(
        serverUrl: String,
        resumeTokenStore: ResumeTokenStore,
        transport: SocketTransport,
        controllerScope: CoroutineScope,
        accountDisplayName: String? = null,
        accessTokenProvider: (suspend (Boolean) -> String?)? = null
    ) : this(
        serverUrl, resumeTokenStore, accountDisplayName, accessTokenProvider, null, AppLanguage.VIETNAMESE,
        {}, transport, controllerScope
    )

    private var localization = LocalizationService(initialLanguage)
    private val messageMapper = LocalizedMessageMapper(localization)
    private var accountDisplayName = accountDisplayName
    private val _uiState = MutableStateFlow(GameState())
    val uiState: StateFlow<GameState> = _uiState.asStateFlow()

    private val socket = GameSocketClient(
        serverUrl,
        resumeTokenStore,
        accessTokenProvider,
        onAccountSessionExpired = { code, fallback ->
            onAccountSessionExpired?.invoke(
                messageMapper.message(code, null, emptyMap(), fallback)
            )
        },
        // SCL-05: a deploy drops every socket at once; random spread stops all clients
        // from reconnecting in the same instant. Injected test transports keep exact timing.
        retryJitter = if (transport == null) {
            com.hienthai.fastowin.data.network.RetryJitter { Random.nextLong(0, RECONNECT_JITTER_MILLIS) }
        } else {
            com.hienthai.fastowin.data.network.RetryJitter { 0L }
        },
        transport = transport
    )
    private val scope = controllerScope ?: CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    /** APP-02: the server no longer accepts this app version. */
    val updateRequired: StateFlow<Boolean> get() = socket.updateRequired
    /** #221: epoch time of the next automatic retry while the server is full, else null. */
    val serverBusyRetryAtMillis: StateFlow<Long?> get() = socket.serverBusyRetryAtMillis

    val ugc = UgcController { socket.sendMessage(it) }
    private val termsApi = com.hienthai.fastowin.data.network.ContentTermsApiClient(serverUrl)
    val guestContentConsent = ContentEntryConsent(termsApi::fetch)
    private val hasStoredGuestSession = resumeTokenStore.load(serverUrl) != null
    private suspend fun sendMessage(message: ClientMessage) {
        if (message == ClientMessage.GetNotifications) {
            _uiState.update { it.copy(isNotificationsLoading = true, notificationsError = null) }
        }
        if (message.publishesUserContent()) ugc.publish(message) else socket.sendMessage(message)
    }
    fun dismissContentTerms() {
        ugc.dismissTerms()
        interruptEditorProfileSave()
        _uiState.update { it.copy(isSearching = false, isTournamentLoading = false) }
    }
    private var playerId: String? = null
    private var requestedClanId: String? = null
    private data class PendingRewardedAdClaim(val receipt: RewardedAdReceipt, val playerId: String?)
    // HTTP GRANTED is already committed. Keep its idempotent handoff until the socket acknowledges it.
    private var pendingRewardedAdClaim: PendingRewardedAdClaim? = null
    private enum class EditorSaveStage { WAITING, AVATAR, PROFILE }
    private data class EditorProfileSave(
        val profile: ClientMessage.UpdateProfile,
        val avatar: ClientMessage.UpdateAvatar?,
        var stage: EditorSaveStage = EditorSaveStage.WAITING
    )
    private var editorProfileSave: EditorProfileSave? = null
    private var editorProfileSaveFailure: String?
        get() = _uiState.value.profileSaveError
        set(value) { _uiState.update { it.copy(profileSaveError = value) } }
    private var pendingProfileRefreshes = 0
    private var profileRefreshAfterSave = false
    private var profileRefreshAfterGiftPending = false
    private var observedStoreProfileRevision = 0
    private var sessionJob: Job? = null
    private var resettingSocket = false
    private var messageJob: Job? = null
    private var connectionJob: Job? = null
    private var timerJob: Job? = null
    private var dailyCheckInRefreshJob: Job? = null
    private var countdownJob: Job? = null
    private var latencyJob: Job? = null
    private var publicTournamentFilterJob: Job? = null
    private var gameStarted = false
    private var lastFcmToken: String? = null

    fun updateLanguage(language: AppLanguage) {
        if (localization.language == language) return
        localization = LocalizationService(language)
        messageMapper.updateLanguage(language)
        _uiState.update {
            it.copy(
                error = null,
                rematchNotice = null,
                rematchNoticeErrorCode = null,
                clanNotice = null,
                profileNotice = null,
                socialNotice = null,
                tournamentNotice = null,
                message = null,
                notifications = it.notifications.map { notification -> notification.relocalized(localization) }
            )
        }
        lastFcmToken?.let(::sendFcmToken)
    }

    init {
        accountDisplayName?.let { displayName ->
            _uiState.update { it.copy(player = PlayerState(displayName)) }
            ensureSocketSession(displayName)
        }
    }

    fun selectMode(mode: GameMode) {
        val displayName = accountDisplayName
        if (displayName == null) {
            _uiState.update { it.copy(gameMode = mode, lobbyStage = LobbyStage.ENTER_NAME) }
        } else {
            _uiState.update { it.copy(gameMode = mode) }
            enterRoomBrowser(displayName)
        }
    }

    fun backToModeSelection() {
        _uiState.update { it.copy(lobbyStage = LobbyStage.SELECT_MODE, error = null) }
    }

    fun openRoomBrowser(playerName: String) {
        val normalizedName = playerName.trim()
        if (normalizedName.isEmpty()) return

        enterRoomBrowser(normalizedName)
    }

    fun openRoomLink(roomId: String) {
        val state = _uiState.value
        if (state.currentRoomId != null || state.isMatchStarted || state.isGameOver) {
            _uiState.update { it.copy(error = messageMapper.text(TextKey.OpenRoomLinkBlocked)) }
            return
        }
        _uiState.update {
            it.copy(
                pendingRoomLinkId = roomId,
                pendingRoomLinkListVersion = it.roomListVersion,
                isProfileOpen = false,
                isLeaderboardOpen = false,
                isFriendsOpen = false,
                isClanOpen = false,
                isNotificationsOpen = false,
                error = null
            )
        }
        val displayName = accountDisplayName
        if (displayName == null) {
            _uiState.update { it.copy(lobbyStage = LobbyStage.ENTER_NAME) }
        } else {
            enterRoomBrowser(displayName)
        }
    }

    fun resolvePendingRoomLink(error: String? = null) {
        _uiState.update {
            it.copy(
                pendingRoomLinkId = null,
                pendingRoomLinkListVersion = it.roomListVersion,
                error = error
            )
        }
    }

    private fun enterRoomBrowser(normalizedName: String) {

        _uiState.update {
            it.copy(
                player = PlayerState(normalizedName),
                opponent = PlayerState(DEFAULT_OPPONENT_NAME),
                lobbyStage = LobbyStage.ROOM_BROWSER,
                isSearching = true,
                availableRooms = emptyList(),
                currentRoomId = null,
                currentRoomName = null,
                isRoomHost = false,
                isProfileOpen = false,
                isLeaderboardOpen = false,
                isFriendsOpen = false,
                isClanOpen = false,
                isNotificationsOpen = false,
                error = null
            )
        }
        ensureSocketSession(normalizedName)
    }

    private fun ensureSocketSession(displayName: String = _uiState.value.player.name) {
        if (resettingSocket) return
        if (accountDisplayName == null && playerId == null && !hasStoredGuestSession && socket.acceptedContentTermsVersion == null) {
            scope.launch { guestContentConsent.begin { version ->
                socket.acceptedContentTermsVersion = version
                ensureSocketSession(displayName)
            } }
            return
        }
        if (sessionJob?.isActive == true) {
            requestRoomList()
            return
        }

        messageJob?.cancel()
        messageJob = scope.launch {
            socket.messages.collect(::handleMessage)
        }
        connectionJob?.cancel()
        connectionJob = scope.launch {
            socket.connectionState.collect(::handleConnectionState)
        }
        sessionJob = scope.launch {
            socket.connect(displayName)
        }
    }

    private fun handleConnectionState(socketState: SocketConnectionState) {
        val status = when (socketState) {
            SocketConnectionState.DISCONNECTED -> ConnectionStatus.DISCONNECTED
            SocketConnectionState.CONNECTING -> ConnectionStatus.CONNECTING
            SocketConnectionState.AUTHENTICATING -> ConnectionStatus.AUTHENTICATING
            SocketConnectionState.CONNECTED -> ConnectionStatus.CONNECTED
            SocketConnectionState.RECONNECTING -> ConnectionStatus.RECONNECTING
            SocketConnectionState.TERMINAL -> ConnectionStatus.TERMINAL
        }
        if (status == ConnectionStatus.RECONNECTING || status == ConnectionStatus.DISCONNECTED ||
            status == ConnectionStatus.TERMINAL
        ) {
            pendingPresenceRequest = null
            if (editorProfileSave != null) ugc.dismissTerms()
            ugc.disconnected()
            interruptEditorProfileSave()
            publicTournamentFilterJob?.cancel()
        }
        _uiState.update { state ->
            val waitingForConnection = status != ConnectionStatus.CONNECTED &&
                state.lobbyStage in setOf(LobbyStage.ROOM_BROWSER, LobbyStage.ROOM_WAITING)
            val reconnectMessage = when {
                status == ConnectionStatus.RECONNECTING && state.isMatchStarted ->
                    messageMapper.text(TextKey.ReconnectingMatch)
                status == ConnectionStatus.CONNECTED &&
                    state.connectionStatus == ConnectionStatus.RECONNECTING && state.isMatchStarted -> null
                else -> state.message
            }
            state.copy(
                connectionStatus = status,
                isSessionRestored = state.isSessionRestored && status == ConnectionStatus.CONNECTED,
                isClanSocialReady = state.isClanSocialReady && status == ConnectionStatus.CONNECTED,
                isNotificationsLoading = state.isNotificationsLoading && status == ConnectionStatus.CONNECTED,
                notificationsError = if (state.isNotificationsLoading && status != ConnectionStatus.CONNECTED)
                    messageMapper.text(TextKey.ConnectionDisconnected) else state.notificationsError,
                isFriendsLoading = state.isFriendsLoading && status == ConnectionStatus.CONNECTED,
                currentClan = if (status == ConnectionStatus.CONNECTED) state.currentClan else state.currentClan?.let { clan ->
                    clan.copy(members = clan.members.map { it.copy(presence = FriendPresence.OFFLINE) })
                },
                isPublicTournamentsLoading = state.isPublicTournamentsLoading &&
                    status != ConnectionStatus.RECONNECTING &&
                    status != ConnectionStatus.DISCONNECTED &&
                    status != ConnectionStatus.TERMINAL,
                isSearching = waitingForConnection,
                message = reconnectMessage
            )
        }
    }

    fun requestRoomList() {
        if (sessionJob?.isActive != true) {
            _uiState.update { it.copy(isSearching = true, error = null) }
            ensureSocketSession()
            return
        }
        scope.launch { sendMessage(ClientMessage.ListRooms) }
    }

    fun retryConnection() {
        _uiState.update { it.copy(error = null, message = null) }
        socket.retryNow()
    }

    fun dismissServiceRecovery() {
        _uiState.update { it.copy(serviceRecoveryAvailable = false) }
    }

    /** Refresh visible reads only; never replay a purchase, claim, join or unpublished edit. */
    fun retryServiceReads() {
        val state = _uiState.value
        if (state.connectionStatus != ConnectionStatus.CONNECTED || !state.isSessionRestored || playerId == null) {
            retryConnection()
            return
        }
        dismissServiceRecovery()
        _uiState.update { it.copy(isLeaderboardLoading = state.isLeaderboardOpen) }
        scope.launch {
            sendMessage(ClientMessage.ListRooms)
            if (accountDisplayName != null) {
                requestProfileRefresh()
                sendMessage(ClientMessage.GetPlayQuota)
                if (state.isFriendsOpen || state.isClanOpen) sendMessage(ClientMessage.GetFriends)
                if (state.isLeaderboardOpen) sendMessage(ClientMessage.GetLeaderboard)
                if (state.isNotificationsOpen) sendMessage(ClientMessage.GetNotifications)
                if (state.isTournamentOpen) {
                    sendMessage(ClientMessage.GetTournamentHub)
                    sendMessage(ClientMessage.GetPublicTournaments(state.publicTournamentFilters.toQuery()))
                }
                if (state.isClanOpen) {
                    sendMessage(ClientMessage.GetClanList())
                    (requestedClanId ?: state.currentClan?.id)?.let { sendMessage(ClientMessage.GetClanInfo(it)) }
                }
                // Lines sent while the socket was away arrive with the fresh first page.
                state.clanChat.clanId?.let { sendMessage(ClientMessage.GetClanChat(it)) }
                if (state.isShopOpen) {
                    sendMessage(ClientMessage.GetGemStoreCatalog)
                    sendMessage(ClientMessage.GetWalletHistory)
                }
                state.viewedFriendUserId?.let { sendMessage(ClientMessage.GetFriendProfile(it)) }
                state.matchDetail?.summary?.matchId?.let { sendMessage(ClientMessage.GetMatchDetail(it)) }
            }
        }
    }

    fun openProfile() {
        _uiState.update {
            it.copy(
                isProfileOpen = true,
                isProfileLoading = true,
                isLeaderboardOpen = false,
                isFriendsOpen = false,
                isClanOpen = false,
                isNotificationsOpen = false,
                error = editorProfileSaveFailure
            )
        }
        if (sessionJob?.isActive != true) {
            ensureSocketSession(accountDisplayName ?: _uiState.value.player.name)
            return
        }
        if (playerId == null) return
        scope.launch { requestProfileRefresh() }
    }

    fun refreshProfile() {
        if (editorProfileSave != null) {
            profileRefreshAfterSave = true
            return
        }
        if (_uiState.value.isProfileLoading || playerId == null) return
        _uiState.update { it.copy(isProfileLoading = true, error = editorProfileSaveFailure) }
        scope.launch { requestProfileRefresh() }
    }

    fun refreshProfileAfterGiftClaim() {
        profileRefreshAfterGiftPending = true
        dispatchPendingGiftProfileRefresh()
    }

    fun onStorePurchaseFinalized(result: ServerMessage.StorePurchaseResult) {
        _uiState.update {
            it.copy(
                storePurchaseResult = result,
                profileNotice = if (result.status == com.hienthai.fastowin.protocol.StorePurchaseStatus.GRANTED) {
                    null
                } else {
                    messageMapper.message(result)
                }
            )
        }
    }

    fun onStorePurchaseFinalizationObserved(accountUserId: String?, finalization: StoreFinalizationState) {
        if (accountUserId != null && finalization.accountId == accountUserId) {
            // Feedback can be a newer failed receipt after StateFlow conflates an earlier grant.
            finalization.result?.let(::onStorePurchaseFinalized)
            if (finalization.profileRevision > observedStoreProfileRevision) {
                observedStoreProfileRevision = finalization.profileRevision
                // Keep the durable refresh signal independent of latest-result status and ordered after old requests.
                refreshProfileAfterGiftClaim()
            }
        }
    }

    private fun dispatchPendingGiftProfileRefresh() {
        if (!profileRefreshAfterGiftPending || _uiState.value.isProfileLoading || playerId == null) return
        profileRefreshAfterGiftPending = false
        refreshProfile()
    }

    fun closeProfile() {
        _uiState.update {
            it.copy(
                isProfileOpen = false,
                isProfileLoading = false,
                isProfileSaving = false,
                equippingCosmeticId = null,
                profileNotice = null
            )
        }
    }

    fun openFriendProfile(friendUserId: String) {
        if (_uiState.value.social.friends.none { it.userId == friendUserId }) return
        _uiState.update {
            it.copy(
                viewedFriendUserId = friendUserId,
                friendProfile = null,
                isFriendProfileOpen = true,
                isFriendProfileLoading = true,
                error = null
            )
        }
        if (sessionJob?.isActive != true) {
            ensureSocketSession(accountDisplayName ?: _uiState.value.player.name)
            return
        }
        if (playerId == null) return
        scope.launch { sendMessage(ClientMessage.GetFriendProfile(friendUserId)) }
    }

    fun refreshFriendProfile() {
        val friendUserId = _uiState.value.viewedFriendUserId ?: return
        _uiState.update { it.copy(isFriendProfileLoading = true, error = null) }
        scope.launch { sendMessage(ClientMessage.GetFriendProfile(friendUserId)) }
    }

    fun closeFriendProfile() {
        _uiState.update {
            it.copy(
                viewedFriendUserId = null,
                friendProfile = null,
                isFriendProfileOpen = false,
                isFriendProfileLoading = false,
                error = null
            )
        }
    }

    /** One editor Save, with the existing protocol's two writes serialized by their replies. */
    @OptIn(ExperimentalEncodingApi::class)
    fun saveProfile(displayName: String, avatarId: String?, avatarBytes: ByteArray? = null) {
        val safeAvatarId = avatarId.takeUnless { it == com.hienthai.fastowin.protocol.MODERATED_AVATAR_ID }
        if (editorProfileSave != null || _uiState.value.isProfileSaving) return
        editorProfileSaveFailure = null
        val safeName = displayName.trim()
        if (safeName.isEmpty() || safeName.length > MAX_PROFILE_DISPLAY_NAME_LENGTH ||
            (safeAvatarId != null && safeAvatarId !in PROFILE_AVATAR_IDS)) {
            updateProfile(displayName, safeAvatarId) // Preserve existing localized validation.
            return
        }
        if (avatarBytes != null && (avatarBytes.isEmpty() || avatarBytes.size > AVATAR_UPLOAD_MAX_BYTES)) {
            updateAvatar(avatarBytes)
            return
        }
        editorProfileSave = EditorProfileSave(
            ClientMessage.UpdateProfile(safeName, safeAvatarId),
            avatarBytes?.let { ClientMessage.UpdateAvatar(Base64.Default.encode(it)) }
        )
        _uiState.update { it.copy(isProfileSaving = true, profileNotice = null, error = null) }
        dispatchEditorProfileSave()
    }

    private fun dispatchEditorProfileSave() {
        val save = editorProfileSave ?: return
        val state = _uiState.value
        if (save.stage != EditorSaveStage.WAITING || pendingProfileRefreshes > 0 ||
            state.isProfileLoading || state.equippingCosmeticId != null || state.isPushPreferencesSaving) return
        save.stage = if (save.avatar != null) EditorSaveStage.AVATAR else EditorSaveStage.PROFILE
        scope.launch {
            if (editorProfileSave === save) sendMessage(save.avatar ?: save.profile)
        }
    }

    private suspend fun requestProfileRefresh() {
        val save = editorProfileSave
        // An already-requested load must finish before the editor starts its writes.
        if (save != null && (save.stage != EditorSaveStage.WAITING || !_uiState.value.isProfileLoading)) {
            profileRefreshAfterSave = true
            return
        }
        pendingProfileRefreshes++
        sendMessage(ClientMessage.GetProfile)
    }

    private fun scheduleDailyCheckInRefresh(checkIn: DailyCheckInSnapshot, clock: ServerClock?) {
        dailyCheckInRefreshJob?.cancel()
        val resetAt = checkIn.nextResetAtEpochMillis ?: return
        if (clock == null || clock.serverEpochMillis >= resetAt) return
        dailyCheckInRefreshJob = scope.launch {
            var remaining = resetAt - clock.now()
            while (remaining > 0) {
                delay(remaining)
                remaining = resetAt - clock.now()
            }
            if (_uiState.value.connectionStatus == ConnectionStatus.CONNECTED) {
                requestProfileRefresh()
                requestPlayQuota()
            }
        }
    }

    private fun interruptEditorProfileSave() {
        if (editorProfileSave != null) {
            editorProfileSaveFailure = editorProfileSaveFailure ?: messageMapper.text(TextKey.ConnectionDisconnected)
            editorProfileSave = null
            _uiState.update { it.copy(isProfileSaving = false, profileNotice = null, error = editorProfileSaveFailure) }
        }
        pendingProfileRefreshes = 0
        profileRefreshAfterSave = false
    }

    fun updateProfile(displayName: String, avatarId: String?) {
        val safeAvatarId = avatarId.takeUnless { it == com.hienthai.fastowin.protocol.MODERATED_AVATAR_ID }
        if (editorProfileSave != null) return
        editorProfileSaveFailure = null
        val safeName = displayName.trim()
        if (safeName.isEmpty() || safeName.length > MAX_PROFILE_DISPLAY_NAME_LENGTH) {
            _uiState.update {
                it.copy(
                    error = messageMapper.text(
                        TextKey.InvalidProfileName,
                        mapOf("maximum" to MAX_PROFILE_DISPLAY_NAME_LENGTH)
                    )
                )
            }
            return
        }
        if (safeAvatarId != null && safeAvatarId !in PROFILE_AVATAR_IDS) {
            _uiState.update { it.copy(error = messageMapper.text(TextKey.InvalidAvatar)) }
            return
        }
        _uiState.update { it.copy(isProfileSaving = true, profileNotice = null, error = null) }
        scope.launch { sendMessage(ClientMessage.UpdateProfile(safeName, safeAvatarId)) }
    }

    @OptIn(ExperimentalEncodingApi::class)
    fun updateAvatar(bytes: ByteArray) {
        if (editorProfileSave != null) return
        editorProfileSaveFailure = null
        if (bytes.isEmpty() || bytes.size > AVATAR_UPLOAD_MAX_BYTES) {
            _uiState.update {
                it.copy(profileNotice = null, error = messageMapper.text(TextKey.InvalidAvatar))
            }
            return
        }
        val base64String = Base64.Default.encode(bytes)
        _uiState.update { it.copy(isProfileSaving = true, profileNotice = null, error = null) }
        scope.launch { sendMessage(ClientMessage.UpdateAvatar(base64String)) }
    }

    private fun currentChatUserId(): String? = _uiState.value.profile?.userId ?: playerId

    /** The own clan's chat is loaded once per clan so the Chat tab can show unread lines. */
    private suspend fun ensureClanChatLoaded() {
        val clanId = _uiState.value.profile?.clanId ?: return
        if (_uiState.value.clanChat.clanId == clanId) return
        _uiState.update { it.copy(clanChat = it.clanChat.loading(clanId)) }
        sendMessage(ClientMessage.GetClanChat(clanId))
    }

    private fun markClanChatReadIfVisible() {
        val chat = _uiState.value.clanChat
        val clanId = chat.clanId ?: return
        val newest = chat.newestMessageId ?: return
        if (!chat.isVisible || newest == lastMarkedClanChatId) return
        lastMarkedClanChatId = newest
        scope.launch { sendMessage(ClientMessage.MarkClanChatRead(clanId, newest)) }
    }

    private var lastMarkedClanChatId: String? = null

    fun setClanChatVisible(visible: Boolean) {
        _uiState.update { it.copy(clanChat = it.clanChat.shown(visible)) }
        if (visible) {
            scope.launch { ensureClanChatLoaded() }
            markClanChatReadIfVisible()
        }
    }

    fun sendClanChatMessage(text: String): Boolean {
        val chat = _uiState.value.clanChat
        val clanId = chat.clanId ?: return false
        val normalized = com.hienthai.fastowin.protocol.normalizeClanChatText(text)
        if (normalized.isEmpty() || normalized.length > com.hienthai.fastowin.protocol.CLAN_CHAT_MAX_LENGTH) return false
        val requestId = randomUuid().replace("-", "")
        _uiState.update { it.copy(clanChat = it.clanChat.sending(requestId, normalized, epochMillis())) }
        scope.launch { sendMessage(ClientMessage.SendClanChatMessage(clanId, requestId, normalized)) }
        return true
    }

    /** Resends a failed line with its original request, so a line the server did store is not doubled. */
    fun retryClanChatMessage(requestId: String) {
        val chat = _uiState.value.clanChat
        val clanId = chat.clanId ?: return
        val line = chat.pending.firstOrNull { it.requestId == requestId } ?: return
        _uiState.update { it.copy(clanChat = it.clanChat.discard(requestId).sending(requestId, line.text, line.createdAtEpochMillis)) }
        scope.launch { sendMessage(ClientMessage.SendClanChatMessage(clanId, requestId, line.text)) }
    }

    /** Blocks a chat sender with the shared block flow and hides their lines immediately. */
    fun blockClanChatSender(senderId: String) {
        if (senderId == currentChatUserId()) return
        _uiState.update { it.copy(clanChat = it.clanChat.withoutSender(senderId)) }
        blockPlayer(senderId)
    }

    fun discardClanChatMessage(requestId: String) {
        _uiState.update { it.copy(clanChat = it.clanChat.discard(requestId)) }
    }

    fun loadOlderClanChat() {
        val chat = _uiState.value.clanChat
        val clanId = chat.clanId ?: return
        val oldest = chat.messages.firstOrNull()?.id ?: return
        if (!chat.hasMore || chat.isLoadingOlder) return
        _uiState.update { it.copy(clanChat = it.clanChat.copy(isLoadingOlder = true)) }
        scope.launch { sendMessage(ClientMessage.GetClanChat(clanId, oldest)) }
    }

    fun deleteClanChatMessage(messageId: String) {
        val clanId = _uiState.value.clanChat.clanId ?: return
        scope.launch { sendMessage(ClientMessage.DeleteClanChatMessage(clanId, messageId)) }
    }

    fun muteClanChatMember(memberId: String, durationMinutes: Int) {
        val clanId = _uiState.value.clanChat.clanId ?: return
        _uiState.update { it.copy(error = null, clanNotice = null) }
        scope.launch { sendMessage(ClientMessage.MuteClanChatMember(clanId, memberId, durationMinutes)) }
    }

    fun setClanMemberRole(clanId: String, memberId: String, role: com.hienthai.fastowin.protocol.ClanRole) {
        _uiState.update { it.copy(error = null, clanNotice = null) }
        scope.launch { sendMessage(ClientMessage.SetClanMemberRole(clanId, memberId, role)) }
    }

    @OptIn(ExperimentalEncodingApi::class)
    fun uploadClanLogo(clanId: String, bytes: ByteArray) {
        if (bytes.isEmpty() || bytes.size > AVATAR_UPLOAD_MAX_BYTES) {
            _uiState.update { it.copy(error = messageMapper.text(TextKey.ServerClanLogoUploadFailed)) }
            return
        }
        _uiState.update { it.copy(isClanLogoUploading = true, error = null, clanNotice = null) }
        scope.launch { sendMessage(ClientMessage.UploadClanLogo(clanId, Base64.Default.encode(bytes))) }
    }

    fun removeClanLogo(clanId: String) {
        _uiState.update { it.copy(error = null, clanNotice = null) }
        scope.launch { sendMessage(ClientMessage.RemoveClanLogo(clanId)) }
    }

    fun updateClanLogo(clanId: String, logoId: String) {
        _uiState.update { it.copy(error = null) }
        scope.launch { sendMessage(ClientMessage.UpdateClanLogo(clanId, logoId)) }
    }

    fun openLeaderboard() {
        _uiState.update {
            it.copy(
                isLeaderboardOpen = true,
                isLeaderboardLoading = true,
                isProfileOpen = false,
                isFriendsOpen = false,
                isClanOpen = false,
                isNotificationsOpen = false,
                error = editorProfileSaveFailure
            )
        }
        if (sessionJob?.isActive != true) {
            ensureSocketSession(accountDisplayName ?: _uiState.value.player.name)
            return
        }
        if (playerId == null) return
        scope.launch { sendMessage(ClientMessage.GetLeaderboard) }
    }

    fun closeLeaderboard() {
        _uiState.update { it.copy(isLeaderboardOpen = false, isLeaderboardLoading = false) }
    }

    fun openFriends() {
        _uiState.update {
            it.copy(
                isFriendsOpen = true,
                isFriendsLoading = true,
                isProfileOpen = false,
                isLeaderboardOpen = false,
                isClanOpen = false,
                isNotificationsOpen = false,
                error = editorProfileSaveFailure
            )
        }
        if (sessionJob?.isActive != true) {
            ensureSocketSession(accountDisplayName ?: _uiState.value.player.name)
            return
        }
        if (playerId == null) return
        scope.launch {
            sendMessage(ClientMessage.GetFriends)
            sendMessage(ClientMessage.GetRoomInvitations)
        }
    }

    /** Thông báo nhanh đã hiện xong: xoá để lần sau cùng câu vẫn hiện lại. */
    fun consumeNotice(text: String) {
        _uiState.update { state ->
            state.copy(
                socialNotice = state.socialNotice.takeUnless { it == text },
                tournamentNotice = state.tournamentNotice.takeUnless { it == text },
                clanNotice = state.clanNotice.takeUnless { it == text }
            )
        }
    }

    fun dismissImportantNotice() {
        _uiState.update { it.copy(importantNotice = null) }
    }

    fun closeFriends() {
        _uiState.update { it.copy(isFriendsOpen = false, isFriendsLoading = false, error = null) }
    }

    fun openHome() {
        _uiState.update(GameState::returnHome)
    }

    fun openNotifications() {
        _uiState.update(GameState::openNotificationsOverlay)
        if (accountDisplayName != null) {
            scope.launch { sendMessage(ClientMessage.GetNotifications) }
        }
    }

    fun closeNotifications() {
        _uiState.update(GameState::closeNotificationsOverlay)
    }

    fun openTournament() {
        publicTournamentFilterJob?.cancel()
        _uiState.update {
            it.copy(
                isTournamentOpen = true,
                isTournamentLoading = true,
                isPublicTournamentsLoading = true,
                publicTournamentFilters = PublicTournamentFilters(),
                isProfileOpen = false,
                isLeaderboardOpen = false,
                isFriendsOpen = false,
                isNotificationsOpen = false,
                tournamentNotice = null,
                error = null
            )
        }
        scope.launch { sendMessage(ClientMessage.GetFriends) }
        scope.launch { sendMessage(ClientMessage.GetTournamentHub) }
        scope.launch { sendMessage(ClientMessage.GetPublicTournaments()) }
    }

    fun closeTournament() {
        publicTournamentFilterJob?.cancel()
        _uiState.update {
            it.copy(
                isTournamentOpen = false,
                isTournamentLoading = false,
                isPublicTournamentsLoading = false,
                tournamentNotice = null
            )
        }
    }

    fun updatePublicTournamentFilters(filters: PublicTournamentFilters) {
        publicTournamentFilterJob?.cancel()
        _uiState.update { it.copy(publicTournamentFilters = filters, isPublicTournamentsLoading = it.isTournamentOpen) }
        if (!_uiState.value.isTournamentOpen) return
        publicTournamentFilterJob = scope.launch {
            delay(250)
            if (_uiState.value.isTournamentOpen) {
                sendMessage(ClientMessage.GetPublicTournaments(_uiState.value.publicTournamentFilters.toQuery()))
            }
        }
    }

    fun refreshPublicTournaments() {
        publicTournamentFilterJob?.cancel()
        if (!_uiState.value.isTournamentOpen) return
        _uiState.update { it.copy(isPublicTournamentsLoading = true) }
        scope.launch {
            if (_uiState.value.isTournamentOpen) {
                sendMessage(ClientMessage.GetPublicTournaments(_uiState.value.publicTournamentFilters.toQuery()))
            }
        }
    }

    fun joinPublicTournament(tournamentId: String) {
        _uiState.update { it.copy(isTournamentLoading = true, tournamentNotice = null, error = null) }
        scope.launch { sendMessage(ClientMessage.JoinPublicTournament(tournamentId)) }
    }

    fun createTournament(
        name: String,
        mode: GameMode,
        entryFee: Int = 0,
        maxPlayers: Int = 4,
        visibility: TournamentVisibility = TournamentVisibility.PUBLIC
    ) {
        _uiState.update { it.copy(isTournamentLoading = true, tournamentNotice = null, error = null) }
        scope.launch {
            sendMessage(ClientMessage.CreateTournament(name, mode.toProtocol(), entryFee, maxPlayers, visibility))
        }
    }

    fun inviteTournamentPlayer(friendPlayerId: String) {
        val tournamentId = _uiState.value.tournamentHub.activeTournament?.tournamentId ?: return
        scope.launch { sendMessage(ClientMessage.InviteTournamentPlayer(tournamentId, friendPlayerId)) }
    }

    fun respondTournamentInvitation(invitationId: String, accept: Boolean) {
        _uiState.update { state ->
            state.copy(
                tournamentInvitationPrompt = state.tournamentInvitationPrompt
                    ?.takeUnless { it.invitationId == invitationId },
                tournamentHub = state.tournamentHub.copy(
                    invitations = state.tournamentHub.invitations.filterNot { it.invitationId == invitationId }
                ),
                isTournamentLoading = accept,
                tournamentNotice = state.tournamentNotice.takeUnless { accept },
                error = null
            )
        }
        scope.launch { sendMessage(ClientMessage.RespondTournamentInvitation(invitationId, accept)) }
    }

    fun dismissTournamentInvitationPrompt() {
        _uiState.update { it.copy(tournamentInvitationPrompt = null) }
    }

    fun startTournament() {
        val tournamentId = _uiState.value.tournamentHub.activeTournament?.tournamentId ?: return
        _uiState.update { it.copy(isTournamentLoading = true, tournamentNotice = null, error = null) }
        scope.launch { sendMessage(ClientMessage.StartTournament(tournamentId)) }
    }

    fun checkInTournament() {
        val state = _uiState.value
        val tournament = state.tournamentHub.activeTournament ?: return
        val schedule = tournament.schedule ?: return
        val now = state.tournamentServerClock?.now() ?: epochMillis()
        if (state.connectionStatus != ConnectionStatus.CONNECTED || state.isTournamentLoading ||
            state.currentRoomId != null || state.isSearching || state.isMatchmaking ||
            tournament.phase != com.hienthai.fastowin.protocol.TournamentPhase.LOBBY ||
            schedule.stageAt(now) != TournamentScheduleStage.CHECK_IN ||
            tournament.players.none { it.playerId == state.player.id && !it.isCheckedIn }) return
        _uiState.update { it.copy(isTournamentLoading = true, tournamentNotice = null, error = null) }
        scope.launch { sendMessage(ClientMessage.CheckInTournament(tournament.tournamentId)) }
    }

    /** Lỗi đã hiện bằng thông báo nhanh: xoá đúng câu đó (lỗi mới đến sau vẫn giữ). */
    fun dismissError(message: String) {
        _uiState.update { if (it.error == message) it.copy(error = null) else it }
    }

    /** Bấm SẴN SÀNG cho trận giải đang chờ; hiện ngay trên giao diện, server xác nhận bằng TournamentUpdated. */
    fun readyTournamentMatch(matchId: String) {
        val state = _uiState.value
        val tournament = state.tournamentHub.activeTournament ?: return
        val myId = state.player.id ?: return
        _uiState.update { current ->
            current.copy(tournamentHub = current.tournamentHub.copy(activeTournament = tournament.copy(matches = tournament.matches.map {
                if (it.matchId == matchId && myId !in it.readyPlayerIds) it.copy(readyPlayerIds = it.readyPlayerIds + myId) else it
            })))
        }
        scope.launch { sendMessage(ClientMessage.ReadyTournamentMatch(tournament.tournamentId, matchId)) }
    }

    /** Giải mà chính người chơi này (chủ giải) vừa huỷ: không cần popup "Giải đấu đã huỷ" báo lại cho họ. */
    private var selfCancelledTournamentId: String? = null

    fun leaveTournament() {
        val active = _uiState.value.tournamentHub.activeTournament ?: return
        val tournamentId = active.tournamentId
        if (active.hostPlayerId == _uiState.value.player.id) selfCancelledTournamentId = tournamentId
        _uiState.update { it.copy(isTournamentLoading = true, tournamentNotice = null, error = null) }
        scope.launch { sendMessage(ClientMessage.LeaveTournament(tournamentId)) }
    }

    fun sendEmoji(emojiId: String) {
        val roomId = _uiState.value.currentRoomId ?: return
        scope.launch { sendMessage(ClientMessage.SendEmoji(roomId, emojiId)) }
    }

    fun openTournamentAfterMatch() {
        publicTournamentFilterJob?.cancel()
        gameStarted = false
        timerJob?.cancel()
        countdownJob?.cancel()
        _uiState.update {
            it.copy(
                numbers = emptyList(),
                currentTarget = 1,
                score = 0,
                timeLeftMillis = 0,
                isGameOver = false,
                isMatchStarted = false,
                lobbyStage = LobbyStage.SELECT_MODE,
                currentRoomId = null,
                currentRoomName = null,
                currentMatchId = null,
                eventRewards = null,
                rewardBreakdowns = emptyMap(),
                winnerPlayerId = null,
                didForfeitLastMatch = false,
                isTournamentOpen = true,
                isTournamentLoading = true,
                isPublicTournamentsLoading = true,
                tournamentNotice = null,
                error = null
            )
        }
        scope.launch { sendMessage(ClientMessage.GetTournamentHub) }
        scope.launch { sendMessage(ClientMessage.GetPublicTournaments(_uiState.value.publicTournamentFilters.toQuery())) }
    }

    fun markAllNotificationsRead() {
        _uiState.update { state ->
            state.copy(notifications = state.notifications.map { it.copy(isRead = true) })
        }
        if (accountDisplayName != null) {
            scope.launch { sendMessage(ClientMessage.MarkNotificationsRead()) }
        }
    }

    fun dismissNotification(notificationId: String) {
        _uiState.update { state ->
            state.copy(
                notifications = state.notifications.filterNot { it.id == notificationId },
                dismissedNotificationIds = state.dismissedNotificationIds + notificationId
            )
        }
        if (accountDisplayName != null) {
            scope.launch { sendMessage(ClientMessage.DismissNotifications(notificationId)) }
        }
    }

    fun clearNotifications() {
        _uiState.update { state ->
            state.copy(
                notifications = emptyList(),
                dismissedNotificationIds = state.dismissedNotificationIds + state.notifications.map { it.id }
            )
        }
        if (accountDisplayName != null) {
            scope.launch { sendMessage(ClientMessage.DismissNotifications()) }
        }
    }

    fun dismissProgressionReward() {
        _uiState.update { state ->
            state.copy(progressionRewardQueue = state.progressionRewardQueue.drop(1))
        }
    }

    fun openNotification(notificationId: String) {
        val notification = _uiState.value.notifications.firstOrNull { it.id == notificationId } ?: return
        if (notification.isServerAnnouncement() || _uiState.value.isMatchStarted) return
        _uiState.update { state ->
            state.copy(
                notifications = state.notifications.map {
                    if (it.id == notificationId) it.copy(isRead = true) else it
                },
                isNotificationsOpen = false
            )
        }
        if (accountDisplayName != null) {
            scope.launch { sendMessage(ClientMessage.MarkNotificationsRead(notificationId)) }
        }
        when (notification.destination) {
            AppNotificationDestination.FRIENDS -> openFriends()
            AppNotificationDestination.PROFILE -> openProfile()
            AppNotificationDestination.CLAN -> {
                val clanId = notification.actionData
                if (clanId != null) {
                    openClan()
                    viewClan(clanId)
                }
            }
        }
    }

    fun sendFriendRequest(playerCode: String) {
        _uiState.update { it.copy(isFriendsLoading = true, error = null, socialNotice = null) }
        scope.launch { sendMessage(ClientMessage.SendFriendRequest(playerCode)) }
    }

    fun respondFriendRequest(requestId: String, accept: Boolean) {
        _uiState.update { state ->
            state.copy(
                isFriendsLoading = true,
                error = null,
                socialNotice = null,
                notifications = state.notifications.map {
                    if (it.id == "friend:$requestId") it.copy(isRead = true) else it
                }
            )
        }
        scope.launch { sendMessage(ClientMessage.RespondFriendRequest(requestId, accept)) }
    }

    fun cancelFriendRequest(requestId: String) {
        _uiState.update { it.copy(isFriendsLoading = true, error = null, socialNotice = null) }
        scope.launch { sendMessage(ClientMessage.CancelFriendRequest(requestId)) }
    }

    fun removeFriend(friendUserId: String) {
        _uiState.update { it.copy(isFriendsLoading = true, error = null, socialNotice = null) }
        scope.launch { sendMessage(ClientMessage.RemoveFriend(friendUserId)) }
    }

    fun blockPlayer(playerUserId: String) {
        _uiState.update { it.copy(isFriendsLoading = true, error = null, socialNotice = null) }
        scope.launch { sendMessage(ClientMessage.BlockPlayer(playerUserId)) }
    }

    fun unblockPlayer(playerUserId: String) {
        _uiState.update { it.copy(isFriendsLoading = true, error = null, socialNotice = null) }
        scope.launch { sendMessage(ClientMessage.UnblockPlayer(playerUserId)) }
    }

    fun inviteFriend(friendUserId: String) {
        val roomId = _uiState.value.currentRoomId ?: return
        _uiState.update {
            it.copy(
                sendingRoomInviteFriendIds = it.sendingRoomInviteFriendIds + friendUserId,
                socialNotice = null,
                error = null
            )
        }
        scope.launch { sendMessage(ClientMessage.InviteFriend(friendUserId, roomId)) }
    }

    fun respondRoomInvitation(invitationId: String, accept: Boolean) {
        val invitationExists = _uiState.value.roomInvitations.any { it.invitationId == invitationId }
        if (!invitationExists) return
        _uiState.update { state ->
            state.copy(
                roomInvitations = state.roomInvitations.filterNot { it.invitationId == invitationId },
                roomInvitationPrompt = state.roomInvitationPrompt?.takeUnless { it.invitationId == invitationId },
                notifications = state.notifications.map {
                    if (it.id == "room:$invitationId") it.copy(isRead = true) else it
                },
                error = null
            )
        }
        scope.launch { sendMessage(ClientMessage.RespondRoomInvitation(invitationId, accept)) }
    }

    fun dismissRoomInvitationPrompt() {
        _uiState.update { it.copy(roomInvitationPrompt = null) }
    }

    fun createRoom(roomName: String, password: String) {
        createRoom(_uiState.value.gameMode, roomName, password)
    }

    fun createRoom(mode: GameMode, roomName: String, password: String) {
        createRoom(mode, MatchType.CASUAL, roomName, password)
    }

    fun createRoom(mode: GameMode, matchType: MatchType, roomName: String, password: String) {
        if (roomName.isBlank()) {
            _uiState.update { it.copy(error = messageMapper.text(TextKey.RoomNameRequired)) }
            return
        }
        _uiState.update {
            it.copy(
                gameMode = mode,
                matchType = matchType,
                isSearching = true,
                playFlowRejection = null,
                error = null
            )
        }
        scope.launch {
            sendMessage(
                ClientMessage.CreateRoom(
                    roomName = roomName,
                    password = password,
                    gameMode = mode.toProtocol(),
                    matchType = matchType
                )
            )
        }
    }

    fun joinRoom(roomId: String, password: String) {
        val room = _uiState.value.availableRooms.firstOrNull { it.id == roomId }
        if (room == null) {
            _uiState.update { it.copy(error = messageMapper.text(TextKey.RoomUnavailable)) }
            return
        }
        _uiState.update {
            it.copy(
                gameMode = room.gameMode,
                lobbyStage = LobbyStage.ROOM_WAITING,
                currentRoomId = room.id,
                currentRoomName = room.name,
                isRoomHost = false,
                isSearching = true,
                playFlowRejection = null,
                error = null
            )
        }
        scope.launch { sendMessage(ClientMessage.JoinRoom(roomId, password)) }
    }

    fun leaveRoom() {
        val state = _uiState.value
        val roomId = state.currentRoomId
        if (roomId != null) scope.launch { sendMessage(ClientMessage.LeaveRoom(roomId)) }
        if (roomId != null && state.isMatchStarted && !state.isGameOver) {
            _uiState.update {
                it.copy(
                    isGameOver = true,
                    isMatchStarted = false,
                    winnerPlayerId = it.opponent.id ?: "opponent-forfeit-winner",
                    didForfeitLastMatch = true,
                    isRematchRequestedByMe = false,
                    isRematchRequestedByOpponent = false,
                    isRematchActionPending = false,
                    rematchNotice = messageMapper.text(TextKey.ForfeitResultDescription),
                    rematchNoticeErrorCode = null,
                    error = null
                )
            }
        } else {
            returnToRoomBrowser()
        }
    }

    fun requestRematch() {
        val state = _uiState.value
        val roomId = state.currentRoomId ?: return
        if (!state.isGameOver || state.isRematchRequestedByMe || state.isRematchActionPending) return
        val isAcceptingInvitation = state.isRematchRequestedByOpponent
        _uiState.update {
            it.copy(
                isRematchActionPending = true,
                isRematchRequestedByMe = !isAcceptingInvitation,
                rematchNotice = if (isAcceptingInvitation) {
                    messageMapper.text(TextKey.RematchAccepting)
                } else {
                    messageMapper.text(TextKey.RematchSent)
                },
                rematchNoticeErrorCode = null,
                error = null
            )
        }
        scope.launch {
            sendMessage(
                if (isAcceptingInvitation) {
                    ClientMessage.RespondRematch(roomId, accept = true)
                } else {
                    ClientMessage.RequestRematch(roomId)
                }
            )
        }
    }

    fun declineRematch() = respondToRematch(accept = false)

    fun cancelRematch() = respondToRematch(accept = false)

    private fun respondToRematch(accept: Boolean) {
        val state = _uiState.value
        val roomId = state.currentRoomId ?: return
        if (
            !state.isGameOver ||
            state.isRematchActionPending ||
            (!state.isRematchRequestedByMe && !state.isRematchRequestedByOpponent)
        ) return
        _uiState.update { it.copy(isRematchActionPending = true, error = null) }
        scope.launch { sendMessage(ClientMessage.RespondRematch(roomId, accept)) }
    }

    fun connectWithOpponent() {
        val state = _uiState.value
        val opponentId = state.opponent.id ?: return
        when (state.postMatchFriendStatus) {
            PostMatchFriendStatus.REQUEST_RECEIVED -> {
                val request = state.social.incomingRequests.firstOrNull { it.userId == opponentId } ?: return
                respondFriendRequest(request.requestId, accept = true)
            }
            PostMatchFriendStatus.AVAILABLE -> {
                val recent = state.social.recentPlayers.firstOrNull { it.userId == opponentId } ?: return
                sendFriendRequest(recent.playerCode)
            }
            else -> Unit
        }
    }

    /** Kết bạn với một người chơi từ lịch sử đấu (#197): chấp nhận nếu họ đã mời, không thì gửi lời mời. */
    fun connectWithPlayer(userId: String) {
        val social = _uiState.value.social
        social.incomingRequests.firstOrNull { it.userId == userId }?.let {
            respondFriendRequest(it.requestId, accept = true)
            return
        }
        if (social.friends.any { it.userId == userId } || social.outgoingRequests.any { it.userId == userId }) return
        social.recentPlayers.firstOrNull { it.userId == userId }?.let { sendFriendRequest(it.playerCode) }
    }

    fun blockOpponentAfterMatch() {
        val state = _uiState.value
        val opponentId = state.opponent.id ?: return
        val roomId = state.currentRoomId
        scope.launch {
            sendMessage(ClientMessage.BlockPlayer(opponentId))
            if (roomId != null) sendMessage(ClientMessage.LeaveRoom(roomId))
            returnToRoomBrowser()
            _uiState.update { it.copy(socialNotice = messageMapper.text(TextKey.PlayerBlockedAndLeft)) }
        }
    }

    fun openMatchDetail(matchId: String) {
        _uiState.update { it.copy(matchDetail = null, isMatchDetailLoading = true, error = null) }
        scope.launch { sendMessage(ClientMessage.GetMatchDetail(matchId)) }
    }

    fun closeMatchDetail() {
        _uiState.update { it.copy(matchDetail = null, isMatchDetailLoading = false) }
    }

    fun equipCosmetics(frameId: String, titleId: String) {
        if (editorProfileSave != null) return
        val state = _uiState.value
        if (state.equippingCosmeticId != null) return
        val cosmetics = state.profile?.progression?.cosmetics ?: return
        val frame = cosmetics.firstOrNull { it.type == CosmeticType.FRAME && it.id == frameId && it.unlocked }
            ?: return
        val title = cosmetics.firstOrNull { it.type == CosmeticType.TITLE && it.id == titleId && it.unlocked }
            ?: return
        val currentFrameId = cosmetics.firstOrNull { it.type == CosmeticType.FRAME && it.equipped }?.id
        val currentTitleId = cosmetics.firstOrNull { it.type == CosmeticType.TITLE && it.equipped }?.id
        val changingCosmeticId = when {
            frame.id != currentFrameId -> frame.id
            title.id != currentTitleId -> title.id
            else -> return
        }
        _uiState.update { it.copy(equippingCosmeticId = changingCosmeticId, error = null) }
        scope.launch { sendMessage(ClientMessage.EquipCosmetics(frameId, titleId)) }
    }

    fun claimDailyCheckIn() {
        val checkIn = _uiState.value.profile?.progression?.dailyCheckIn ?: return
        if (checkIn.claimedToday || _uiState.value.isDailyCheckInClaiming) return
        _uiState.update {
            it.copy(isDailyCheckInClaiming = true, dailyCheckInResult = null, error = null)
        }
        scope.launch { sendMessage(ClientMessage.ClaimDailyCheckIn) }
    }

    fun clearDailyCheckInResult() {
        _uiState.update { it.copy(dailyCheckInResult = null) }
    }

    fun clearMissionRewardResult(missionCode: String) {
        _uiState.update {
            if (it.missionRewardResult?.missionCode == missionCode) {
                it.copy(missionRewardResult = null)
            } else {
                it
            }
        }
    }

    fun claimMissionReward(missionCode: String) {
        val progression = _uiState.value.profile?.progression ?: return
        val mission = (progression.dailyMissions + progression.weeklyMissions)
            .firstOrNull { it.code == missionCode } ?: return
        if (!mission.completed || mission.rewardClaimed || _uiState.value.claimingMissionCode != null) return
        _uiState.update {
            it.copy(claimingMissionCode = missionCode, missionRewardResult = null, profileNotice = null, error = null)
        }
        scope.launch { sendMessage(ClientMessage.ClaimMissionReward(missionCode)) }
    }

    fun acknowledgeSeasonReward(seasonNumber: Int) {
        if (seasonNumber <= 0) return
        val receipt = _uiState.value.profile?.progression?.latestSeasonReward ?: return
        if (receipt.seasonNumber != seasonNumber || receipt.acknowledged) return
        _uiState.update { state ->
            val profile = state.profile ?: return@update state
            val progression = profile.progression
            val latestReward = progression.latestSeasonReward ?: return@update state
            state.copy(
                profile = profile.copy(
                    progression = progression.copy(
                        latestSeasonReward = latestReward.copy(acknowledged = true)
                    )
                )
            )
        }
        scope.launch { sendMessage(ClientMessage.AcknowledgeSeasonReward(seasonNumber)) }
    }

    fun refreshWalletHistory() {
        if (accountDisplayName == null || _uiState.value.isWalletHistoryLoading) return
        _uiState.update { it.copy(isWalletHistoryLoading = true, error = null) }
        scope.launch { sendMessage(ClientMessage.GetWalletHistory) }
    }

    fun setReady(ready: Boolean) {
        val roomId = _uiState.value.currentRoomId ?: return
        scope.launch { sendMessage(ClientMessage.SetReady(roomId, ready)) }
    }

    fun startMatchmaking(mode: GameMode, matchType: MatchType) {
        if (accountDisplayName == null) return
        _uiState.update {
            it.copy(
                gameMode = mode,
                matchType = matchType,
                lobbyStage = LobbyStage.MATCHMAKING,
                isMatchmaking = true,
                matchmakingStartedAtMillis = epochMillis(),
                matchmakingRatingRange = if (matchType == MatchType.RANKED) 100 else 0,
                playFlowRejection = null,
                error = null
            )
        }
        scope.launch { sendMessage(ClientMessage.JoinMatchmaking(mode.toProtocol(), matchType)) }
    }

    fun cancelMatchmaking() {
        _uiState.update {
            it.copy(
                lobbyStage = LobbyStage.SELECT_MODE,
                isMatchmaking = false,
                matchmakingStartedAtMillis = null,
                playFlowRejection = null,
                error = null
            )
        }
        scope.launch { sendMessage(ClientMessage.CancelMatchmaking) }
    }

    fun kickOpponent() {
        val state = _uiState.value
        val roomId = state.currentRoomId ?: return
        val opponentId = state.opponent.id ?: return
        scope.launch { sendMessage(ClientMessage.KickPlayer(roomId, opponentId)) }
    }

    private suspend fun handleMessage(message: ServerMessage) {
        ugc.receive(message)
        if (message !is ServerMessage.SessionReady) {
            _uiState.update { it.withAuthoritativeAvatars(message.authoritativeAvatars()) }
        }
        when (message) {
            is ServerMessage.ContentModerationChanged -> {
                if (playerId != null) {
                    _uiState.update { it.withContentModerationChange(message.targetType, message.targetId) }
                    // Reads only: an administrative refresh must never resume an unpublished draft.
                    requestProfileRefresh()
                    sendMessage(ClientMessage.ListRooms)
                    if (accountDisplayName != null) {
                        sendMessage(ClientMessage.GetFriends)
                        sendMessage(ClientMessage.GetRoomInvitations)
                        sendMessage(ClientMessage.GetNotifications)
                        sendMessage(ClientMessage.GetLeaderboard)
                        sendMessage(ClientMessage.GetTournamentHub)
                    }
                    val state = _uiState.value
                    if (state.isTournamentOpen) sendMessage(ClientMessage.GetPublicTournaments(state.publicTournamentFilters.toQuery()))
                    state.viewedFriendUserId?.let { sendMessage(ClientMessage.GetFriendProfile(it)) }
                    (state.viewedLeaderboardClanId ?: state.currentClan?.id)?.let { sendMessage(ClientMessage.GetClanInfo(it)) }
                    if (state.isClanOpen) sendMessage(ClientMessage.GetClanList())
                    state.matchDetail?.summary?.matchId?.let { sendMessage(ClientMessage.GetMatchDetail(it)) }
                }
            }
            is ServerMessage.SessionReady -> {
                pendingPresenceRequest = null
                val wasRecoveringRoom = _uiState.value.currentRoomId != null
                if (editorProfileSave != null) ugc.dismissTerms()
                interruptEditorProfileSave()
                pendingRewardedAdClaim?.let { pending ->
                    pendingRewardedAdClaim = when {
                        pending.playerId == null -> pending.copy(playerId = message.playerId)
                        pending.playerId == message.playerId -> pending
                        else -> null
                    }
                    if (pendingRewardedAdClaim == null) {
                        _uiState.update { it.copy(claimingRewardedAdRequestId = null) }
                    }
                }
                if (playerId != null && playerId != message.playerId) {
                    ugc.clearSession()
                    _uiState.update { it.copy(notifications = emptyList(), hasLoadedNotifications = false,
                        isNotificationsLoading = false, notificationsError = null, dismissedNotificationIds = emptySet(),
                        progressionRewardQueue = emptyList()) }
                    _uiState.update { it.copy(suppressedAvatarIds = emptySet(), invalidatedAvatarIds = emptySet()) }
                }
                sendMessage(ClientMessage.GetContentTerms)
                playerId = message.playerId
                _uiState.update {
                    it.withReadySession(message.playerId).withAuthoritativeAvatars(message.authoritativeAvatars()).copy(
                        avatarRevision = it.avatarRevision + 1, error = editorProfileSaveFailure
                    )
                }
                pendingRewardedAdClaim?.let(::sendPendingRewardedAdClaim)
                if (accountDisplayName == null) dispatchPendingGiftProfileRefresh()
                if (_uiState.value.isTournamentOpen) refreshPublicTournaments()
                startLatencyMonitoring()
                if (accountDisplayName != null) {
                    scope.launch {
                        sendMessage(ClientMessage.ListRooms)
                        requestProfileRefresh()
                        sendMessage(ClientMessage.GetFriends)
                        sendMessage(ClientMessage.GetRoomInvitations)
                        sendMessage(ClientMessage.GetNotifications)
                        sendMessage(ClientMessage.GetLeaderboard)
                        sendMessage(ClientMessage.GetTournamentHub)
                        sendMessage(ClientMessage.GetPlayQuota)
                        if (_uiState.value.isClanOpen) {
                        (_uiState.value.viewedLeaderboardClanId ?: _uiState.value.currentClan?.id)
                            ?.let { sendMessage(ClientMessage.GetClanInfo(it)) }
                        }
                        _uiState.value.viewedFriendUserId?.let { friendUserId ->
                            sendMessage(ClientMessage.GetFriendProfile(friendUserId))
                        }
                    }
                }
                val currentGame = message.currentGame
                if (currentGame != null) {
                    val game = currentGame
                    if (game.phase == RoomPhase.PLAYING || game.phase == RoomPhase.FINISHED) {
                        startGameWithSnapshot(game)
                    } else {
                        applyWaitingSnapshot(game)
                    }
                } else if (wasRecoveringRoom) {
                    returnToRoomBrowser(messageMapper.text(TextKey.RoomDisconnectedTooLongNotice))
                }
                // A connected socket can be observed before the restored room is applied.
                if (socket.connectionState.value == SocketConnectionState.CONNECTED) {
                    _uiState.update { it.copy(isSessionRestored = true) }
                }
            }

            is ServerMessage.RoomList -> {
                val availableRooms = message.rooms.map { room ->
                    AvailableRoom(
                        id = room.id,
                        name = room.name,
                        hostName = room.hostName,
                        gameMode = room.gameMode.toUi(),
                        matchType = room.matchType,
                        requiresPassword = room.requiresPassword,
                        lastSeenAtMillis = epochMillis(),
                        hostId = room.hostId
                    )
                }
                _uiState.update { state ->
                    val pendingRoomUnavailable = state.pendingRoomLinkId?.let { pendingRoomId ->
                        availableRooms.none { it.id == pendingRoomId }
                    } == true
                    state.copy(
                        isSearching = false,
                        roomListVersion = state.roomListVersion + 1,
                        availableRooms = availableRooms,
                        pendingRoomLinkId = if (pendingRoomUnavailable) null else state.pendingRoomLinkId,
                        pendingRoomLinkListVersion = if (pendingRoomUnavailable) {
                            state.roomListVersion + 1
                        } else {
                            state.pendingRoomLinkListVersion
                        },
                        error = if (pendingRoomUnavailable) {
                            messageMapper.text(TextKey.RoomLinkUnavailable)
                        } else {
                            state.error
                        }
                    )
                }
            }

            is ServerMessage.ProfileData -> {
                val checkIn = message.profile.progression.dailyCheckIn
                val profileClock = checkIn.serverTimeEpochMillis?.let { ServerClock(it) }
                scheduleDailyCheckInRefresh(checkIn, profileClock)
                val save = editorProfileSave
                val refreshResponse = !message.isBackgroundRefresh && pendingProfileRefreshes > 0
                if (refreshResponse) pendingProfileRefreshes--
                val editorCompleted = !message.isBackgroundRefresh && !refreshResponse && save?.stage == EditorSaveStage.PROFILE
                val avatarCompleted = !message.isBackgroundRefresh && !refreshResponse && save?.stage == EditorSaveStage.AVATAR
                val wasSaving = !message.isBackgroundRefresh && _uiState.value.isProfileSaving &&
                    (save == null || editorCompleted) && editorProfileSaveFailure == null
                if (editorCompleted) editorProfileSave = null
                val previousClanId = _uiState.value.profile?.clanId
                val newNotifications = progressionNotifications(
                    previous = _uiState.value.profile,
                    current = message.profile,
                    nowMillis = epochMillis(),
                    localization = localization
                )
                accountDisplayName = message.profile.displayName
                onProfileDisplayNameChanged(message.profile.displayName)
                _uiState.update { state ->
                    val equippedFrameId = message.profile.progression.cosmetics
                        .firstOrNull { it.type == CosmeticType.FRAME && it.equipped }
                        ?.id
                        ?: state.player.frameId
                    val completedMatch = state.currentMatchId?.takeIf { state.isGameOver }?.let { matchId ->
                        message.profile.recentMatches.firstOrNull { it.matchId == matchId }
                    }
                    state.copy(
                        profile = message.profile,
                        profileServerClock = profileClock,
                        currentClan = state.currentClan?.takeUnless {
                            previousClanId != message.profile.clanId && it.id == previousClanId
                        },
                        clanLoadError = state.clanLoadError.takeIf { previousClanId == message.profile.clanId },
                        clanChat = state.clanChat.takeIf { it.clanId == null || it.clanId == message.profile.clanId }
                            ?: ClanChatState(isVisible = state.clanChat.isVisible),
                        // Phản hồi của thao tác đổi khung/danh hiệu (avatar không đổi) giữ nguyên ảnh, để danh sách
                        // khung/danh hiệu không tải lại toàn bộ ảnh; mọi lần làm mới hồ sơ khác vẫn làm mới ảnh avatar.
                        avatarRevision = if (state.equippingCosmeticId != null && !avatarCompleted &&
                            state.profile?.avatarId == message.profile.avatarId && state.profile?.userId == message.profile.userId
                        ) state.avatarRevision else state.avatarRevision + 1,
                        player = state.player.copy(
                            name = message.profile.displayName,
                            id = message.profile.userId,
                            avatarId = message.profile.avatarId,
                            frameId = equippedFrameId
                        ),
                        isProfileLoading = state.isProfileLoading && message.isBackgroundRefresh,
                        isProfileSaving = state.isProfileSaving && (if (save != null) !editorCompleted else message.isBackgroundRefresh),
                        isPushPreferencesSaving = state.isPushPreferencesSaving && message.isBackgroundRefresh,
                        equippingCosmeticId = state.equippingCosmeticId.takeIf { message.isBackgroundRefresh },
                        profileNotice = if (message.isBackgroundRefresh) state.profileNotice
                            else if (wasSaving) messageMapper.text(TextKey.ProfileSaved) else null,
                        lastMatchEloChange = completedMatch?.eloChange ?: state.lastMatchEloChange,
                        lastMatchEloRating = if (completedMatch != null) {
                            message.profile.statistics.eloRating
                        } else {
                            state.lastMatchEloRating
                        },
                        notifications = mergeNotifications(
                            state.notifications,
                            newNotifications,
                            state.dismissedNotificationIds
                        ),
                        progressionRewardQueue = state.progressionRewardQueue + newNotifications
                            .filter { it.kind == AppNotificationKind.ACHIEVEMENT || it.kind == AppNotificationKind.COSMETIC }
                            .filterNot { notification ->
                                state.progressionRewardQueue.any { it.id == notification.id }
                            },
                        error = editorProfileSaveFailure ?: state.error.takeIf { message.isBackgroundRefresh }
                    )
                }
                if (newNotifications.isNotEmpty()) {
                    sendMessage(ClientMessage.SyncNotifications(
                        newNotifications.clientSyncSnapshots()
                    ))
                }
                // Auto-load clan details when clanId changes while clan screen is open
                val newClanId = message.profile.clanId
                if (newClanId != null && newClanId != previousClanId && _uiState.value.isClanOpen &&
                    _uiState.value.viewedLeaderboardClanId == null
                ) {
                    requestedClanId = newClanId
                    sendMessage(ClientMessage.GetClanInfo(newClanId))
                }
                if (avatarCompleted) {
                    save.stage = EditorSaveStage.PROFILE
                    sendMessage(save.profile)
                }
                dispatchEditorProfileSave()
                if (editorProfileSave == null && profileRefreshAfterSave) {
                    profileRefreshAfterSave = false
                    requestProfileRefresh()
                }
                dispatchPendingGiftProfileRefresh()
                ensureClanChatLoaded()
            }
            is ServerMessage.WalletHistory -> {
                _uiState.update {
                    it.copy(
                        walletTransactions = message.transactions,
                        isWalletHistoryLoading = false,
                        error = null
                    )
                }
            }
            is ServerMessage.GemStoreCatalog -> {
                _uiState.update {
                    it.copy(
                        gemStorePackages = message.packages,
                        storeSandboxEnabled = message.sandboxEnabled,
                        isGemStoreCatalogLoading = false,
                        error = null
                    )
                }
            }
            is ServerMessage.PlayQuotaData -> {
                _uiState.update { it.withPlayQuota(message) }
            }
            is ServerMessage.RewardedAdBonusResult -> {
                val pending = pendingRewardedAdClaim
                if (pending != null && message.requestId != pending.receipt.requestId) return
                pendingRewardedAdClaim = null
                val notice = messageMapper.message(message)
                _uiState.update {
                    it.withRewardedAdBonus(
                        message,
                        notice
                    ).copy(
                        profileNotice = notice.takeUnless {
                            message.status == com.hienthai.fastowin.protocol.RewardedAdBonusStatus.GRANTED
                        }
                    )
                }
            }
            is ServerMessage.GoldExchangeResult -> {
                _uiState.update {
                    it.copy(
                        exchangingGoldRequestId = null,
                        goldExchangeResult = message,
                        profileNotice = when (message.status) {
                            GoldExchangeStatus.GRANTED -> null
                            GoldExchangeStatus.ALREADY_GRANTED -> messageMapper.text(TextKey.GoldExchangeAlreadyGranted)
                            GoldExchangeStatus.INSUFFICIENT_GEMS -> messageMapper.text(TextKey.NotEnoughGems)
                            GoldExchangeStatus.INVALID_OFFER,
                            GoldExchangeStatus.FAILED -> messageMapper.text(TextKey.GoldExchangeFailed)
                        },
                        error = null
                    )
                }
            }
            is ServerMessage.StorePurchaseResult -> {
                _uiState.update {
                    it.copy(
                        verifyingStorePurchaseRequestId = null,
                        storePurchaseResult = message,
                        profileNotice = messageMapper.message(message),
                        error = null
                    )
                }
            }
            is ServerMessage.DailyCheckInResult -> {
                _uiState.update {
                    it.copy(
                        isDailyCheckInClaiming = false,
                        dailyCheckInResult = message.takeIf { result -> result.claimed },
                        profileNotice = if (message.claimed) rewardNotice(
                            message.rewardGold,
                            message.rewardXp,
                            message.rewardGems
                        ) else null,
                        error = null
                    )
                }
            }
            is ServerMessage.MissionRewardResult -> {
                _uiState.update {
                    it.copy(
                        claimingMissionCode = null,
                        missionRewardResult = message.takeIf { result -> result.claimed },
                        profileNotice = null,
                        error = null
                    )
                }
            }
            is ServerMessage.FriendProfileData -> {
                _uiState.update { state ->
                    if (state.viewedFriendUserId != message.friendUserId) state else state.copy(
                        friendProfile = message.profile,
                        isFriendProfileLoading = false,
                        error = null
                    )
                }
            }
            is ServerMessage.MatchDetailData -> {
                _uiState.update {
                    it.copy(matchDetail = message.detail, isMatchDetailLoading = false, error = null)
                }
            }

            is ServerMessage.LeaderboardData -> {
                _uiState.update {
                    it.copy(leaderboard = message.leaderboard, isLeaderboardLoading = false, error = null)
                }
            }

            is ServerMessage.FriendsData -> {
                _uiState.update { state ->
                    state.copy(
                        social = message.social,
                        isFriendsLoading = false,
                        isClanSocialReady = true,
                        notifications = if (accountDisplayName == null) mergeNotifications(
                            state.notifications,
                            friendRequestNotifications(message.social.incomingRequests, epochMillis(), localization),
                            state.dismissedNotificationIds
                        ) else state.notifications,
                        error = null
                    )
                }
            }
            is ServerMessage.PresenceData -> {
                val request = pendingPresenceRequest
                if (request?.requestId == message.requestId && request.clanId == message.clanId) {
                    pendingPresenceRequest = null
                    _uiState.update { it.withPresenceRefresh(request, message) }
                }
            }

            is ServerMessage.RoomInvitation -> {
                _uiState.update { state ->
                    state.copy(
                        roomInvitations = (state.roomInvitations.filterNot {
                            it.invitationId == message.invitationId || it.fromUserId == message.fromUserId
                        } + message),
                        roomInvitationPrompt = state.roomInvitationPrompt?.takeUnless {
                            it.fromUserId == message.fromUserId
                        } ?: message,
                        notifications = mergeNotifications(
                            state.notifications,
                            listOf(roomInvitationNotification(message, epochMillis(), localization)),
                            state.dismissedNotificationIds
                        ),
                        socialNotice = null
                    )
                }
            }

            is ServerMessage.RoomInvitationsData -> {
                _uiState.update { state ->
                    val invitationIds = message.invitations.mapTo(mutableSetOf()) { it.invitationId }
                    val invitedFriendIds = message.outgoingFriendUserIds.toSet()
                    state.copy(
                        roomInvitations = message.invitations,
                        sendingRoomInviteFriendIds = state.sendingRoomInviteFriendIds - invitedFriendIds,
                        invitedRoomFriendIds = invitedFriendIds,
                        notifications = if (accountDisplayName == null) mergeNotifications(
                            state.notifications,
                            message.invitations.map { roomInvitationNotification(it, epochMillis(), localization) },
                            state.dismissedNotificationIds
                        ) else state.notifications,
                        roomInvitationPrompt = state.roomInvitationPrompt?.takeIf {
                            it.invitationId in invitationIds
                        }
                    )
                }
            }

            is ServerMessage.NotificationsData -> {
                _uiState.update { state ->
                    state.copy(
                        notifications = message.notifications.map { it.toAppNotification(localization) },
                        hasLoadedNotifications = true,
                        isNotificationsLoading = false,
                        notificationsError = null,
                        dismissedNotificationIds = emptySet()
                    )
                }
            }

            is ServerMessage.SocialNotice -> {
                _uiState.update { it.copy(socialNotice = messageMapper.message(message), isFriendsLoading = false, error = null) }
                // Blocking anywhere changes whose lines the clan chat may show.
                if (message.code == "PLAYER_BLOCKED" || message.code == "PLAYER_UNBLOCKED") {
                    _uiState.value.clanChat.clanId?.let { sendMessage(ClientMessage.GetClanChat(it)) }
                }
            }

            is ServerMessage.TournamentHubData -> {
                _uiState.update { state ->
                    val invitationIds = message.hub.invitations.mapTo(mutableSetOf()) { it.invitationId }
                    val previousTournament = state.tournamentHub.activeTournament
                    val activeTournament = message.hub.activeTournament
                    state.copy(
                        tournamentHub = message.hub,
                        tournamentNotice = state.tournamentNotice.takeIf {
                            previousTournament?.tournamentId == activeTournament?.tournamentId &&
                                previousTournament?.phase == activeTournament?.phase
                        },
                        tournamentServerClock = (message.hub.activeTournament?.serverTimeEpochMillis
                            ?: message.hub.invitations.mapNotNull { it.serverTimeEpochMillis }.maxOrNull())?.let {
                            ServerClock(it)
                        } ?: state.tournamentServerClock,
                        tournamentInvitationPrompt = state.tournamentInvitationPrompt?.takeIf {
                            it.invitationId in invitationIds
                        } ?: message.hub.invitations.firstOrNull(),
                        isTournamentLoading = state.isTournamentLoading && message.isHistoryRefresh,
                        error = state.error.takeIf { message.isHistoryRefresh }
                    )
                }
            }

            is ServerMessage.PublicTournamentsData -> {
                _uiState.update {
                    it.copy(publicTournaments = message.tournaments, isPublicTournamentsLoading = false,
                        tournamentServerClock = message.tournaments.mapNotNull { item -> item.serverTimeEpochMillis }
                            .maxOrNull()?.let { server -> ServerClock(server) } ?: it.tournamentServerClock)
                }
            }

            ServerMessage.PublicTournamentsInvalidated -> refreshPublicTournaments()

            is ServerMessage.TournamentUpdated -> {
                _uiState.update { state ->
                    val completed = message.tournament.phase == com.hienthai.fastowin.protocol.TournamentPhase.FINISHED ||
                        message.tournament.phase == com.hienthai.fastowin.protocol.TournamentPhase.CANCELLED
                    val unrelatedCompletion = completed &&
                        state.tournamentHub.activeTournament?.tournamentId != message.tournament.tournamentId
                    state.copy(
                        tournamentServerClock = message.tournament.serverTimeEpochMillis?.takeUnless { unrelatedCompletion }?.let {
                            ServerClock(it)
                        } ?: state.tournamentServerClock,
                        tournamentHub = state.tournamentHub.copy(
                            activeTournament = if (unrelatedCompletion) state.tournamentHub.activeTournament
                                else message.tournament.takeUnless { completed },
                            recentTournaments = if (completed) {
                                (listOf(message.tournament) + state.tournamentHub.recentTournaments)
                                    .distinctBy { it.tournamentId }
                                    .take(10)
                            } else {
                                state.tournamentHub.recentTournaments
                            }
                        ),
                        isTournamentLoading = state.isTournamentLoading && unrelatedCompletion,
                        tournamentNotice = state.tournamentNotice.takeIf { unrelatedCompletion },
                        error = state.error.takeIf { unrelatedCompletion }
                    )
                }
            }

            is ServerMessage.TournamentInvitation -> {
                _uiState.update { state ->
                    val invitations = state.tournamentHub.invitations
                        .filterNot { it.invitationId == message.invitation.invitationId } + message.invitation
                    state.copy(
                        tournamentServerClock = message.invitation.serverTimeEpochMillis?.let {
                            ServerClock(it)
                        } ?: state.tournamentServerClock,
                        tournamentHub = state.tournamentHub.copy(invitations = invitations),
                        tournamentInvitationPrompt = state.tournamentInvitationPrompt ?: message.invitation,
                        tournamentNotice = null
                    )
                }
            }

            is ServerMessage.TournamentNotice -> {
                _uiState.update { state ->
                    if (message.code == "TOURNAMENT_CREATED") {
                        val activeTournament = state.tournamentHub.activeTournament
                        val createdTournamentId = message.messageArgs["tournamentId"]
                        if (state.isTournamentLoading ||
                            activeTournament?.phase != com.hienthai.fastowin.protocol.TournamentPhase.LOBBY ||
                            (createdTournamentId != null && activeTournament.tournamentId != createdTournamentId)
                        ) return@update state
                    }
                    if (message.code == "TOURNAMENT_CANCELLED" && selfCancelledTournamentId != null &&
                        (message.messageArgs["tournamentId"] == null || message.messageArgs["tournamentId"] == selfCancelledTournamentId)
                    ) {
                        selfCancelledTournamentId = null
                        state.copy(isTournamentLoading = false, error = null)
                    } else if (message.code == "TOURNAMENT_CANCELLED") {
                        state.copy(importantNotice = ImportantNotice(ImportantNoticeKind.TOURNAMENT_CANCELLED, messageMapper.message(message)),
                            isTournamentLoading = false, error = null)
                    } else {
                        state.copy(tournamentNotice = messageMapper.message(message), isTournamentLoading = false, error = null)
                    }
                }
            }

            is ServerMessage.RoomCreated -> applyWaitingSnapshot(message.game)
            is ServerMessage.RoomUpdated -> applyWaitingSnapshot(message.game)
            is ServerMessage.GameStarted -> startMatchCountdown(message.game)
            is ServerMessage.GameStateUpdated -> {
                applyGameSnapshot(message.game)
                // ADR 0003: bot matches pay rewards too, so refresh the wallet after them as well.
                if (message.game.phase == RoomPhase.FINISHED && accountDisplayName != null) {
                    requestProfileRefresh()
                    sendMessage(ClientMessage.GetFriends)
                }
            }
            is ServerMessage.GameFinished -> {
                applyGameSnapshot(message.game)
                if (accountDisplayName != null) {
                    requestProfileRefresh()
                    sendMessage(ClientMessage.GetFriends)
                }
            }
            is ServerMessage.EmojiBroadcast -> {
                val emojiEvent = EmojiEvent(
                    id = epochMillis(),
                    emojiId = message.emojiId,
                    playerId = message.senderPlayerId
                )
                _uiState.update { state ->
                    state.copy(activeEmojis = state.activeEmojis + emojiEvent)
                }
                scope.launch {
                    delay(3000)
                    _uiState.update { state ->
                        state.copy(activeEmojis = state.activeEmojis.filter { it.id != emojiEvent.id })
                    }
                }
            }
            
            is ServerMessage.ClanInfoData -> {
                _uiState.update { state ->
                    when {
                        state.isClanOpen && state.viewedLeaderboardClanId?.let { it != message.clan.id } == true -> state
                        message.isPresenceRefresh -> {
                            val current = state.currentClan
                            if (current?.id != message.clan.id) state else {
                                val presences = message.clan.members.associate { it.userId to it.presence }
                                state.copy(currentClan = current.copy(members = current.members.map { member ->
                                    member.copy(presence = presences[member.userId] ?: FriendPresence.OFFLINE)
                                }))
                            }
                        }
                        state.currentClan != null && state.currentClan.id != message.clan.id &&
                            requestedClanId != message.clan.id -> state
                        else -> state.copy(
                            currentClan = message.clan,
                            clanLoadError = state.clanLoadError.takeIf {
                                requestedClanId != null && requestedClanId != message.clan.id
                            }
                        )
                    }
                }
                if (!message.isPresenceRefresh && requestedClanId == message.clan.id) requestedClanId = null
                if (!message.isPresenceRefresh) {
                    _uiState.update { it.copy(isClanLogoUploading = false) }
                    ensureClanChatLoaded()
                }
            }
            is ServerMessage.ClanChatHistory -> {
                _uiState.update { it.copy(clanChat = it.clanChat.withHistory(message)) }
                if (!message.isOlderPage) markClanChatReadIfVisible()
            }
            is ServerMessage.ClanChatMessageReceived -> {
                _uiState.update { it.copy(clanChat = it.clanChat.withMessage(message.message, message.requestId, currentChatUserId())) }
                markClanChatReadIfVisible()
            }
            is ServerMessage.ClanChatMessageRemoved -> _uiState.update {
                it.copy(clanChat = it.clanChat.withoutMessage(message.clanId, message.messageId))
            }
            is ServerMessage.ClanChatMuteChanged -> _uiState.update {
                it.copy(clanChat = it.clanChat.withMute(message, currentChatUserId()))
            }
            is ServerMessage.ClanListData -> {
                _uiState.update {
                    it.copy(
                        clanList = message.clans,
                        pendingClanJoinIds = message.pendingJoinClanIds.toSet()
                    )
                }
            }
            is ServerMessage.ClanActionResult -> {
                val importantKind = when (message.messageKey) {
                    TextKey.ClanJoinApprovedNotice.name -> ImportantNoticeKind.CLAN_JOIN_APPROVED
                    TextKey.ClanJoinRejectedNotice.name -> ImportantNoticeKind.CLAN_JOIN_REJECTED
                    else -> null
                }
                _uiState.update {
                    if (importantKind != null) it.copy(importantNotice = ImportantNotice(importantKind, messageMapper.message(message)), error = null)
                    else it.copy(clanNotice = messageMapper.message(message), error = null)
                }
                if (message.success) {
                    when (message.action) {
                        "create_clan", "join_clan_approved" -> {
                            requestProfileRefresh()
                            sendMessage(ClientMessage.GetClanList())
                        }
                        "request_join_clan", "join_clan_rejected" -> {
                            sendMessage(ClientMessage.GetClanList())
                        }
                        "respond_clan_join_request" -> {
                            _uiState.value.currentClan?.id?.let {
                                sendMessage(ClientMessage.GetClanInfo(it))
                            }
                        }
                        "leave_clan" -> {
                            requestProfileRefresh()
                            sendMessage(ClientMessage.GetClanList())
                        }
                    }
                }
            }
            is ServerMessage.ClanDonationResult -> {
                val donationCurrency = messageMapper.text(
                    if (message.currency == ClanDonationCurrency.GOLD) TextKey.Gold else TextKey.Gems
                )
                val notice = when (message.status) {
                    ClanDonationStatus.APPLIED -> messageMapper.text(
                        TextKey.DonationApplied,
                        mapOf("xp" to message.experienceGranted.toString())
                    )
                    ClanDonationStatus.DUPLICATE -> messageMapper.text(TextKey.DonationDuplicate)
                    ClanDonationStatus.INVALID_AMOUNT -> messageMapper.text(TextKey.DonationInvalidAmount)
                    ClanDonationStatus.INSUFFICIENT_FUNDS -> messageMapper.text(
                        TextKey.DonationInsufficientFunds,
                        mapOf("currency" to donationCurrency)
                    )
                    ClanDonationStatus.NOT_MEMBER -> messageMapper.text(TextKey.DonationMembershipRequired)
                    ClanDonationStatus.PLAYER_NOT_FOUND,
                    ClanDonationStatus.CLAN_NOT_FOUND,
                    ClanDonationStatus.FAILED -> messageMapper.text(TextKey.DonationFailed)
                }
                _uiState.update {
                    it.copy(
                        donatingClanRequestId = null,
                        clanDonationResult = message,
                        clanNotice = notice,
                        error = null
                    )
                }
            }

            is ServerMessage.ClanQuestRewardResult -> {
                _uiState.update { state -> state.copy(clanQuestRewardResult = message.takeIf { it.claimed }) }
            }

            is ServerMessage.TournamentRewardResult -> {
                _uiState.update { state ->
                    state.copy(tournamentRewardResult = message)
                }
            }

            is ServerMessage.RematchStatus -> {
                if (applyGameSnapshot(message.game)) {
                    _uiState.update { state ->
                        val localPlayerId = playerId ?: state.player.id
                        val actorIsMe = message.actorPlayerId?.let { it == localPlayerId }
                            ?: (localPlayerId != null && localPlayerId in message.game.rematchRequestedPlayerIds)
                        val requestStillPending = message.event == RematchEvent.REQUESTED
                        state.copy(
                            isRematchActionPending = false,
                            isRematchRequestedByMe = requestStillPending && actorIsMe,
                            isRematchRequestedByOpponent = requestStillPending && !actorIsMe,
                            rematchNotice = when (message.event) {
                                RematchEvent.REQUESTED -> if (actorIsMe) {
                                    messageMapper.text(TextKey.RematchRequestedByYou)
                                } else {
                                    messageMapper.text(TextKey.RematchRequestedByOpponent)
                                }
                                RematchEvent.CANCELLED -> if (actorIsMe) {
                                    messageMapper.text(TextKey.RematchCancelledByYou)
                                } else {
                                    messageMapper.text(TextKey.RematchCancelledByOpponent)
                                }
                                RematchEvent.DECLINED -> if (actorIsMe) {
                                    messageMapper.text(TextKey.RematchDeclinedByYou)
                                } else {
                                    messageMapper.text(TextKey.RematchDeclinedByOpponent)
                                }
                                RematchEvent.EXPIRED -> messageMapper.text(TextKey.RematchExpired)
                            },
                            rematchNoticeErrorCode = null
                        )
                    }
                }
            }
            is ServerMessage.LatencyPong -> {
                val ping = (epochMillis() - message.clientSentAtEpochMillis).coerceAtLeast(0L)
                _uiState.update { it.copy(latencyMillis = ping) }
                scope.launch { sendMessage(ClientMessage.UpdateLatency(ping)) }
            }
            is ServerMessage.MatchmakingStatus -> {
                _uiState.update {
                    it.copy(
                        lobbyStage = if (message.isSearching) LobbyStage.MATCHMAKING else LobbyStage.SELECT_MODE,
                        isMatchmaking = message.isSearching,
                        gameMode = message.gameMode?.toUi() ?: it.gameMode,
                        matchType = message.matchType,
                        matchmakingStartedAtMillis = if (message.isSearching) {
                            it.matchmakingStartedAtMillis ?: epochMillis()
                        } else {
                            null
                        },
                        matchmakingRatingRange = message.ratingRange,
                        error = null
                    )
                }
            }
            is ServerMessage.RoomClosed -> {
                if (_uiState.value.currentRoomId == message.roomId) {
                    if (_uiState.value.didForfeitLastMatch && _uiState.value.isGameOver) {
                        _uiState.update {
                            it.copy(
                                currentRoomId = null,
                                isRoomHost = false,
                                rematchNotice = messageMapper.message(message),
                                rematchNoticeErrorCode = null,
                                error = null
                            )
                        }
                    } else {
                        returnToRoomBrowser(messageMapper.message(message))
                    }
                }
            }

            is ServerMessage.ContentTermsData, is ServerMessage.ContentReportResult -> Unit
            is ServerMessage.Error -> handleServerError(message)
        }
    }

    private fun applyWaitingSnapshot(game: GameSnapshot) {
        val currentState = _uiState.value
        if (!currentState.canApplyGameSnapshot(game.roomId, game.sequence)) return
        gameStarted = false

        _uiState.update { state ->
            val enteredRoom = state.currentRoomId != game.roomId
            val opponentJoinedRoom = game.hostId == playerId && !state.hasOpponent &&
                game.players.any { it.id != playerId }
            val preparedState = if (enteredRoom || opponentJoinedRoom) {
                state.prepareForRoomWaiting()
            } else {
                state
            }
            preparedState.applyAuthoritativeSnapshot(game, requireNotNull(playerId)).copy(
                roomInvitations = emptyList(),
                roomInvitationPrompt = null,
                lobbyStage = LobbyStage.ROOM_WAITING
            )
        }
    }

    private fun startMatchCountdown(game: GameSnapshot) {
        if (gameStarted && _uiState.value.currentRoomId == game.roomId) return
        val receivedAt = TimeSource.Monotonic.markNow()
        gameStarted = true
        _uiState.update { it.prepareForMatchStart() }
        countdownJob?.cancel()
        countdownJob = scope.launch {
            applyWaitingSnapshot(game)
            gameStarted = true
            _uiState.update { it.copy(lobbyStage = LobbyStage.MATCHED) }
            for (count in 3 downTo 1) {
                _uiState.update { it.copy(countdown = count) }
                delay(1_000)
            }
            startGameWithSnapshot(game, receivedAt)
        }
    }

    private fun startGameWithSnapshot(game: GameSnapshot, receivedAt: TimeMark = TimeSource.Monotonic.markNow()) {
        countdownJob?.cancel()
        gameStarted = game.phase == RoomPhase.PLAYING
        applyGameSnapshot(game, receivedAt)
    }

    private fun applyGameSnapshot(game: GameSnapshot, receivedAt: TimeMark = TimeSource.Monotonic.markNow()): Boolean {
        val currentState = _uiState.value
        if (!currentState.canApplyGameSnapshot(game.roomId, game.sequence)) return false
        val finished = game.phase == RoomPhase.FINISHED
        val localPlayerId = requireNotNull(playerId)
        val disconnectLoss = finished && game.forfeit?.let {
            it.playerId == localPlayerId && it.reason == MatchForfeitReason.DISCONNECT_TIMEOUT
        } == true
        val snapshotClock = game.serverTimeEpochMillis?.let { ServerClock(it, receivedAt) }
        _uiState.update { state ->
            val result = state.applyAuthoritativeSnapshot(game, localPlayerId, snapshotClock)
            if (disconnectLoss) result.copy(message = messageMapper.text(TextKey.MatchExpiredOfficialLoss)) else result
        }
        if (game.phase == RoomPhase.PLAYING && game.gameMode.isTimed()) {
            startTimer(_uiState.value.timeLeftMillis, receivedAt)
        } else if (!finished) {
            timerJob?.cancel()
            _uiState.update { it.copy(timeLeftMillis = 0L) }
        }
        if (finished) {
            gameStarted = false
            timerJob?.cancel()
        }
        return true
    }

    private fun handleServerError(error: ServerMessage.Error) {
        val localizedError = messageMapper.message(error)
        val chatRequest = error.requestId
        if (chatRequest != null && _uiState.value.clanChat.hasPending(chatRequest)) {
            _uiState.update { it.copy(clanChat = it.clanChat.failed(chatRequest, localizedError)) }
            return
        }
        if (error.code in CLAN_LOGO_ERROR_CODES) _uiState.update { it.copy(isClanLogoUploading = false) }
        if (error.code == "INVITE_SENT" && pendingClanInviteCode != null) {
            // Thành công, không phải lỗi: nút đổi sang "Đã mời", không hiện chữ đỏ.
            val code = checkNotNull(pendingClanInviteCode)
            pendingClanInviteCode = null
            _uiState.update { it.copy(invitedClanPlayerCodes = it.invitedClanPlayerCodes + code, error = null) }
            return
        }
        when (error.code) {
            "FRIENDS_PRESENCE_UNAVAILABLE" -> {
                _uiState.update { state ->
                    if ((state.isFriendsOpen || state.isClanOpen || state.isLeaderboardOpen) && state.isFriendsLoading) {
                        state.copy(isFriendsLoading = false, error = null, serviceRecoveryAvailable = true)
                    } else state
                }
                return
            }
            "CLAN_PRESENCE_UNAVAILABLE", "CLAN_NOT_FOUND" -> {
                if (error.code == "CLAN_NOT_FOUND" && error.requestId == null) {
                    _uiState.update { it.copy(error = localizedError) }
                    return
                }
                _uiState.update { state ->
                    val clanId = requestedClanId ?: state.currentClan?.id
                    if (state.isClanOpen && clanId != null && error.requestId == clanId) {
                        state.copy(clanLoadError = localizedError, serviceRecoveryAvailable = true)
                    } else state
                }
                return
            }
        }
        if (error.requestId == pendingRewardedAdClaim?.receipt?.requestId &&
            error.code !in setOf("CONNECTION_NOT_READY", "CONNECTION_FAILED", "SEND_FAILED")) {
            pendingRewardedAdClaim = null
        }
        if (error.code in setOf("CONTENT_TERMS_REQUIRED", "CONTENT_TERMS_VERSION_INVALID") &&
            accountDisplayName == null && playerId == null) {
            scope.launch {
                socket.disconnect()
                sessionJob?.cancelAndJoin()
                sessionJob = null
                guestContentConsent.begin { version ->
                    socket.acceptedContentTermsVersion = version
                    ensureSocketSession()
                }
            }
            return
        }
        if (error.code in setOf("NOTIFICATIONS_UNAVAILABLE", "NOT_NOTIFICATIONS_UNAVAILABLE")) {
            _uiState.update { it.copy(isNotificationsLoading = false, notificationsError = localizedError, serviceRecoveryAvailable = true) }
            return
        }
        if (error.code in setOf("CONNECTION_NOT_READY", "CONNECTION_FAILED", "SEND_FAILED") && _uiState.value.isNotificationsLoading) {
            _uiState.update { it.copy(isNotificationsLoading = false, notificationsError = localizedError) }
        }
        val profileError = error.code in setOf(
            "UPLOAD_FAILED", "RATE_LIMITED", "INVALID_DISPLAY_NAME", "INVALID_AVATAR", "AVATAR_LOCKED",
            "PROFILE_UPDATE_UNAVAILABLE", "PUSH_PREFERENCES_UNAVAILABLE", "COSMETIC_LOCKED",
            "ACCOUNT_REQUIRED", "SESSION_NOT_FOUND", "CONNECTION_NOT_READY", "CONNECTION_FAILED", "SEND_FAILED"
        )
        if (profileError && editorProfileSave != null) {
            editorProfileSaveFailure = if (error.usesServiceRecovery()) messageMapper.text(TextKey.RecoveryDraftNotSaved) else localizedError
            editorProfileSave = null
            profileRefreshAfterSave = false
        }
        if (pendingProfileRefreshes > 0 && error.code in setOf(
                "RATE_LIMITED", "SESSION_NOT_FOUND", "CONNECTION_NOT_READY", "CONNECTION_FAILED", "SEND_FAILED")) {
            pendingProfileRefreshes--
            _uiState.update { it.copy(isProfileLoading = false) }
        }
        if (error.code == "WRONG_NUMBER") {
            return
        }
        if (error.code == "PLAY_QUOTA_EXHAUSTED") {
            _uiState.update { it.withPlayQuotaError(error, localizedError) }
            requestPlayQuota()
            return
        }

        val currentLobbyStage = _uiState.value.lobbyStage
        val opponentIsUnavailable = error.code in setOf("OPPONENT_LEFT", "NOT_IN_ROOM", "ROOM_NOT_FOUND")
        val rejectedRoomAction = error.code in ROOM_BROWSER_REJECTION_CODES ||
            (error.code == "TOURNAMENT_ACTIVE" && currentLobbyStage in ROOM_ACTION_STAGES)
        if (rejectedRoomAction) {
            returnToRoomBrowser(
                rejection = PlayFlowRejection(error.code, localizedError)
            )
        } else {
            _uiState.update {
                val wasMatchmaking = it.lobbyStage == LobbyStage.MATCHMAKING
                val shouldPresentRejection = !error.usesServiceRecovery() &&
                    (wasMatchmaking || error.code in PLAY_FLOW_CONFLICT_ERROR_CODES)
                val updated = it.withRematchError(error, localizedError).let { state ->
                    if (shouldPresentRejection) {
                        state.withPlayFlowRejection(error.code, localizedError)
                    } else {
                        state
                    }
                }
                updated
                    .copy(
                        isSearching = false,
                        isMatchmaking = false,
                        matchmakingStartedAtMillis = null,
                        lobbyStage = if (it.lobbyStage == LobbyStage.MATCHMAKING) {
                            LobbyStage.SELECT_MODE
                        } else {
                            it.lobbyStage
                        },
                        isProfileSaving = editorProfileSave != null,
                        isPushPreferencesSaving = false,
                        equippingCosmeticId = null,
                        isFriendProfileLoading = false,
                        isMatchDetailLoading = false,
                        isFriendsLoading = false,
                        isLeaderboardLoading = it.isLeaderboardLoading && error.code != "LEADERBOARD_UNAVAILABLE",
                        isPublicTournamentsLoading = it.isPublicTournamentsLoading &&
                            error.code !in PUBLIC_TOURNAMENT_TRANSPORT_ERROR_CODES,
                        sendingRoomInviteFriendIds = if (error.code in ROOM_INVITATION_ERROR_CODES) {
                            emptySet()
                        } else {
                            it.sendingRoomInviteFriendIds
                        },
                        isTournamentLoading = false,
                        isWalletHistoryLoading = false,
                        isGemStoreCatalogLoading = false,
                        verifyingStorePurchaseRequestId = null,
                        exchangingGoldRequestId = null,
                        claimingRewardedAdRequestId = if (
                            pendingRewardedAdClaim == null &&
                                error.requestId != null && error.requestId == it.claimingRewardedAdRequestId
                        ) null else it.claimingRewardedAdRequestId,
                        storePurchaseResult = if (
                            error.requestId != null && error.requestId == it.verifyingStorePurchaseRequestId
                        ) {
                            ServerMessage.StorePurchaseResult(
                                requestId = error.requestId.orEmpty(),
                                productId = "",
                                status = com.hienthai.fastowin.protocol.StorePurchaseStatus.FAILED,
                                message = localizedError
                            )
                        } else {
                            it.storePurchaseResult
                        },
                        isDailyCheckInClaiming = false,
                        claimingMissionCode = null,
                        serviceRecoveryAvailable = it.serviceRecoveryAvailable ||
                            (error.usesServiceRecovery() && error.code !in setOf("CONNECTION_NOT_READY", "CONNECTION_FAILED", "SEND_FAILED")),
                        hasOpponent = if (opponentIsUnavailable) false else it.hasOpponent,
                        error = if (shouldPresentRejection) null else globalErrorMessage(error, localizedError)
                    )
            }
        }
    }

    fun dismissPlayFlowRejection() {
        _uiState.update { it.copy(playFlowRejection = null, error = null) }
    }

    private fun startTimer(initialRemainingMillis: Long, receivedAt: TimeMark) {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (gameStarted) {
                val remaining = (initialRemainingMillis - receivedAt.elapsedNow().inWholeMilliseconds).coerceAtLeast(0L)
                _uiState.update { it.copy(timeLeftMillis = remaining) }
                if (remaining == 0L) {
                    _uiState.update { it.copy(message = messageMapper.text(TextKey.WaitingForServerResult)) }
                    break
                }
                delay(250)
            }
        }
    }

    fun onNumberClicked(number: Int) {
        val state = _uiState.value
        val roomId = state.currentRoomId ?: return
        if (!gameStarted || state.isGameOver || state.connectionStatus != ConnectionStatus.CONNECTED) return
        _uiState.update { current ->
            if (current.currentRoomId == roomId && current.isMatchStarted && !current.isGameOver) {
                current.registerOptimisticNumberSelection(number)
            } else {
                current
            }
        }
        scope.launch {
            sendMessage(
                ClientMessage.SelectNumber(
                    roomId = roomId,
                    number = number,
                    requestId = randomId()
                )
            )
        }
    }

    fun resetGame() {
        interruptEditorProfileSave()
        editorProfileSaveFailure = null
        if (resettingSocket) return
        resettingSocket = true
        profileRefreshAfterGiftPending = false
        publicTournamentFilterJob?.cancel()
        val roomId = _uiState.value.currentRoomId
        val displayName = accountDisplayName ?: _uiState.value.player.name
        val activeSession = sessionJob
        timerJob?.cancel()
        dailyCheckInRefreshJob?.cancel()
        countdownJob?.cancel()
        gameStarted = false
        _uiState.value = GameState(player = PlayerState(displayName),
            avatarRevision = _uiState.value.avatarRevision,
            suppressedAvatarIds = _uiState.value.suppressedAvatarIds,
            invalidatedAvatarIds = _uiState.value.invalidatedAvatarIds)

        scope.launch {
            try {
                if (roomId != null) sendMessage(ClientMessage.LeaveRoom(roomId))
                socket.disconnect()
                activeSession?.cancelAndJoin()
                sessionJob = null
            } finally {
                resettingSocket = false
            }
            ensureSocketSession(displayName)
        }
    }
    fun sendFcmToken(token: String) {
        val normalizedToken = token.trim()
        if (normalizedToken.isEmpty()) {
            // Disabling push deletes the device token (iOS). Tell the server once so it stops targeting a
            // dead token; an empty token before any real token was sent is just "not registered yet".
            if (lastFcmToken == null) return
            lastFcmToken = null
            scope.launch {
                sendMessage(ClientMessage.UpdateFcmToken(token = "", languageTag = localization.language.languageTag))
            }
            return
        }
        lastFcmToken = normalizedToken
        scope.launch {
            sendMessage(
                ClientMessage.UpdateFcmToken(
                    token = normalizedToken,
                    languageTag = localization.language.languageTag
                )
            )
        }
    }

    fun updatePushPreferences(preferences: PushPreferencesSnapshot) {
        if (editorProfileSave != null) return
        if (_uiState.value.isPushPreferencesSaving) return
        _uiState.update { it.copy(isPushPreferencesSaving = true) }
        scope.launch { sendMessage(ClientMessage.UpdatePushPreferences(preferences)) }
    }

    fun close() {
        pendingRewardedAdClaim = null
        guestContentConsent.dismiss()
        termsApi.close()
        ugc.clearSession()
        profileRefreshAfterGiftPending = false
        publicTournamentFilterJob?.cancel()
        timerJob?.cancel()
        dailyCheckInRefreshJob?.cancel()
        countdownJob?.cancel()
        latencyJob?.cancel()
        messageJob?.cancel()
        connectionJob?.cancel()
        sessionJob?.cancel()
        socket.close()
        scope.cancel()
    }

    private fun startLatencyMonitoring() {
        latencyJob?.cancel()
        latencyJob = scope.launch {
            while (true) {
                if (socket.connectionState.value == SocketConnectionState.CONNECTED && _uiState.value.isSessionRestored) {
                    sendMessage(ClientMessage.MeasureLatency(epochMillis()))
                }
                delay(5_000)
            }
        }
    }

    private fun returnToRoomBrowser(
        error: String? = null,
        rejection: PlayFlowRejection? = null
    ) {
        gameStarted = false
        timerJob?.cancel()
        countdownJob?.cancel()
        _uiState.update {
            it.copy(
                numbers = emptyList(),
                opponent = PlayerState(DEFAULT_OPPONENT_NAME),
                lobbyStage = LobbyStage.ROOM_BROWSER,
                currentRoomId = null,
                currentRoomName = null,
                latestGameSequence = -1L,
                eventRewards = null,
                rewardBreakdowns = emptyMap(),
                isBotMatch = false,
                isRoomHost = false,
                hasOpponent = false,
                sendingRoomInviteFriendIds = emptySet(),
                invitedRoomFriendIds = emptySet(),
                isSearching = false,
                isMatchStarted = false,
                isGameOver = false,
                winnerPlayerId = null,
                didForfeitLastMatch = false,
                countdown = null,
                playFlowRejection = rejection,
                error = if (rejection == null) error else null
            )
        }
        requestRoomList()
    }

    private fun GameMode.toProtocol(): ProtocolGameMode = when (this) {
        GameMode.ORDER -> ProtocolGameMode.ORDER
        GameMode.RANDOM_TARGET -> ProtocolGameMode.RANDOM_TARGET
        GameMode.TIME_BONUS -> ProtocolGameMode.TIME_BONUS
        GameMode.SPEED_UP -> ProtocolGameMode.SPEED_UP
        GameMode.SURVIVAL -> ProtocolGameMode.SURVIVAL
        GameMode.COMBO -> ProtocolGameMode.COMBO
        GameMode.TIME_ATTACK -> ProtocolGameMode.TIME_ATTACK
        GameMode.TEAM_2V2 -> ProtocolGameMode.TEAM_2V2
    }

    private fun ProtocolGameMode.toUi(): GameMode = when (this) {
        ProtocolGameMode.ORDER -> GameMode.ORDER
        ProtocolGameMode.RANDOM_TARGET -> GameMode.RANDOM_TARGET
        ProtocolGameMode.TIME_BONUS -> GameMode.TIME_BONUS
        ProtocolGameMode.SPEED_UP -> GameMode.SPEED_UP
        ProtocolGameMode.SURVIVAL -> GameMode.SURVIVAL
        ProtocolGameMode.COMBO -> GameMode.COMBO
        ProtocolGameMode.TIME_ATTACK -> GameMode.TIME_ATTACK
        ProtocolGameMode.TEAM_2V2 -> GameMode.TEAM_2V2
    }

    private fun ProtocolGameMode.isTimed(): Boolean = this == ProtocolGameMode.TIME_ATTACK ||
        this == ProtocolGameMode.TIME_BONUS || this == ProtocolGameMode.SPEED_UP || this == ProtocolGameMode.TEAM_2V2

    private fun randomId(): String = buildString {
        repeat(2) { append(Random.nextLong().toULong().toString(16).padStart(16, '0')) }
    }

    private var presenceRequestSequence = 0L
    private var pendingPresenceRequest: ClientMessage.GetPresence? = null

    internal suspend fun refreshVisiblePresence(clanId: String?) {
        var issued: ClientMessage.GetPresence? = null
        try {
            while (currentCoroutineContext().isActive) {
                delay(15_000)
                if (_uiState.value.connectionStatus != ConnectionStatus.CONNECTED) continue
                val request = ClientMessage.GetPresence((++presenceRequestSequence).toString(), clanId)
                issued = request
                pendingPresenceRequest = request
                if (!socket.trySendPresence(request) && pendingPresenceRequest === request) pendingPresenceRequest = null
            }
        } finally {
            if (pendingPresenceRequest === issued) pendingPresenceRequest = null
        }
    }

    /** Reloads the friend list after a change made outside the socket, e.g. an invite code (#187). */
    fun refreshFriendList() {
        if (playerId == null) return
        _uiState.update { it.copy(isFriendsLoading = it.isFriendsOpen) }
        scope.launch { sendMessage(ClientMessage.GetFriends) }
    }

    fun refreshClanSocial() {
        _uiState.update { it.copy(isClanSocialReady = false, isFriendsLoading = true, socialNotice = null, error = null) }
        scope.launch { sendMessage(ClientMessage.GetFriends) }
    }

    fun openClan() = openClan(null)

    fun openClan(clanId: String?) {
        requestedClanId = clanId
        _uiState.update {
            it.copy(
                isClanOpen = true,
                viewedLeaderboardClanId = clanId,
                currentClan = it.currentClan?.takeIf { clan -> clan.id == (clanId ?: it.profile?.clanId) },
                isProfileOpen = false,
                isProfileLoading = false,
                isLeaderboardOpen = false,
                isLeaderboardLoading = false,
                isFriendsOpen = false,
                isFriendsLoading = false,
                isNotificationsOpen = false,
                clanNotice = null,
                clanLoadError = null,
                error = null
            )
        }
        refreshClanSocial()
        scope.launch {
            if (clanId == null) sendMessage(ClientMessage.GetClanList())
            else sendMessage(ClientMessage.GetClanInfo(clanId))
        }
    }

    fun closeClan() {
        requestedClanId = null
        _uiState.update { it.copy(isClanOpen = false, clanLoadError = null, viewedLeaderboardClanId = null) }
    }

    fun createClan(name: String, description: String) = createClan(name, description, null)

    fun createClan(name: String, description: String, logoId: String?) {
        scope.launch { sendMessage(ClientMessage.CreateClan(name, description, logoId)) }
    }

    fun joinClan(clanId: String) {
        _uiState.update { it.copy(clanNotice = null, error = null) }
        scope.launch { sendMessage(ClientMessage.JoinClan(clanId)) }
    }

    fun respondClanJoinRequest(clanId: String, userId: String, accept: Boolean) {
        _uiState.update { it.copy(clanNotice = null, error = null) }
        scope.launch {
            sendMessage(ClientMessage.RespondClanJoinRequest(clanId, userId, accept))
        }
    }

    fun leaveClan() {
        scope.launch { sendMessage(ClientMessage.LeaveClan) }
        requestedClanId = null
        _uiState.update { it.copy(currentClan = null, clanLoadError = null) }
    }

    fun viewClan(clanId: String) {
        requestedClanId = clanId
        _uiState.update { it.copy(clanLoadError = null) }
        scope.launch { sendMessage(ClientMessage.GetClanInfo(clanId)) }
    }

    fun searchClan(query: String?) {
        scope.launch { sendMessage(ClientMessage.GetClanList(query)) }
    }

    /** Lời mời vào bang đang chờ server xác nhận (server báo thành công bằng mã INVITE_SENT). */
    private var pendingClanInviteCode: String? = null

    fun inviteToClan(playerCode: String) {
        pendingClanInviteCode = playerCode
        _uiState.update { it.copy(error = null) }
        scope.launch { sendMessage(ClientMessage.InviteToClan(playerCode)) }
    }

    fun kickClanMember(clanId: String, memberId: String) {
        scope.launch { sendMessage(ClientMessage.KickClanMember(clanId, memberId)) }
    }


    fun claimClanQuestReward(clanId: String) {
        val requestId = randomUuid()
        _uiState.update { it.copy(clanQuestRewardResult = null, error = null) }
        scope.launch { sendMessage(ClientMessage.ClaimClanQuestReward(clanId, requestId)) }
    }

    fun clearClanQuestRewardResult(requestId: String) {
        _uiState.update {
            if (it.clanQuestRewardResult?.requestId == requestId) it.copy(clanQuestRewardResult = null) else it
        }
    }

    fun requestPlayQuota() {
        if (accountDisplayName == null) return
        scope.launch { sendMessage(ClientMessage.GetPlayQuota) }
    }

    fun claimRewardedAdBonus(receipt: RewardedAdReceipt): Boolean {
        if (accountDisplayName == null || !scope.isActive) return false
        pendingRewardedAdClaim?.let { return it.receipt == receipt }
        val pending = if (receipt.provider == RewardedAdProvider.ADMOB_ANDROID || receipt.provider == RewardedAdProvider.ADMOB_IOS) {
            PendingRewardedAdClaim(receipt, playerId).also { pendingRewardedAdClaim = it }
        } else null
        _uiState.update {
            it.copy(
                rewardedAdBonusResult = null,
                claimingRewardedAdRequestId = receipt.requestId,
                profileNotice = null,
                error = null
            )
        }
        if (pending != null) sendPendingRewardedAdClaim(pending)
        else scope.launch { socket.sendMessage(receipt.toClaimMessage()) }
        return true
    }

    fun clearRewardedAdBonusResult(requestId: String) {
        _uiState.update {
            if (it.rewardedAdBonusResult?.requestId == requestId) {
                it.copy(rewardedAdBonusResult = null)
            } else {
                it
            }
        }
    }

    private fun sendPendingRewardedAdClaim(pending: PendingRewardedAdClaim) {
        _uiState.update { it.copy(claimingRewardedAdRequestId = pending.receipt.requestId) }
        scope.launch {
            // A queued send must still belong to this controller, account and pending session.
            if (pendingRewardedAdClaim === pending &&
                (pending.playerId == null || pending.playerId == playerId)) {
                socket.sendMessage(pending.receipt.toClaimMessage())
            }
        }
    }

    private fun RewardedAdReceipt.toClaimMessage() = ClientMessage.ClaimRewardedAdBonus(
        requestId = requestId,
        provider = provider,
        providerTransactionId = providerTransactionId,
        proof = proof
    )

    fun dismissPlayQuotaDialog() {
        _uiState.update { it.copy(showPlayQuotaExhaustedDialog = false, error = null) }
    }

    fun showPlayQuotaDialog() {
        _uiState.update { it.copy(showPlayQuotaExhaustedDialog = true, error = null) }
    }

    fun donateToClan(clanId: String, currency: ClanDonationCurrency, amount: Int): Boolean {
        if (_uiState.value.donatingClanRequestId != null) return false
        val requestId = randomUuid()
        _uiState.update {
            it.copy(
                donatingClanRequestId = requestId,
                clanDonationResult = null,
                clanNotice = null,
                error = null
            )
        }
        scope.launch {
            sendMessage(
                ClientMessage.DonateToClan(
                    clanId = clanId,
                    requestId = requestId,
                    currency = currency,
                    amount = amount
                )
            )
        }
        return true
    }

    fun clearClanDonationResult(requestId: String) {
        _uiState.update {
            if (it.clanDonationResult?.requestId == requestId) {
                it.copy(clanDonationResult = null)
            } else {
                it
            }
        }
    }

    fun clearTournamentRewardResult(requestId: String) {
        _uiState.update {
            if (it.tournamentRewardResult?.requestId == requestId) {
                it.copy(tournamentRewardResult = null)
            } else {
                it
            }
        }
    }

    fun openShop() {
        _uiState.update {
            it.copy(
                isShopOpen = true,
                isGemStoreCatalogLoading = true,
                goldExchangeResult = it.goldExchangeResult?.takeIf { result -> result.status == GoldExchangeStatus.GRANTED },
                profileNotice = null,
                error = null
            )
        }
        scope.launch { sendMessage(ClientMessage.GetGemStoreCatalog) }
        requestPlayQuota()
    }

    fun closeShop() {
        _uiState.update { it.copy(isShopOpen = false) }
    }

    fun verifyStorePurchase(
        requestId: String,
        store: com.hienthai.fastowin.protocol.StorePlatform,
        productId: String,
        purchaseToken: String
    ): Boolean {
        if (_uiState.value.verifyingStorePurchaseRequestId != null) return false
        _uiState.update {
            it.copy(
                verifyingStorePurchaseRequestId = requestId,
                storePurchaseResult = null,
                error = null
            )
        }
        scope.launch {
            sendMessage(ClientMessage.VerifyStorePurchase(
                requestId = requestId,
                store = store,
                productId = productId,
                purchaseToken = purchaseToken
            ))
        }
        return true
    }

    fun clearStorePurchaseResult(requestId: String? = null) {
        _uiState.update {
            if (requestId == null || it.storePurchaseResult?.requestId == requestId) {
                it.copy(storePurchaseResult = null)
            } else {
                it
            }
        }
    }

    fun clearGoldExchangeResult(requestId: String) {
        _uiState.update { if (it.goldExchangeResult?.requestId == requestId) it.copy(goldExchangeResult = null) else it }
    }

    fun exchangeGemsForGold(offerId: String): Boolean {
        if (_uiState.value.exchangingGoldRequestId != null) return false
        val requestId = randomUuid()
        _uiState.update {
            it.copy(
                exchangingGoldRequestId = requestId,
                goldExchangeResult = null,
                profileNotice = null,
                error = null
            )
        }
        scope.launch {
            sendMessage(ClientMessage.ExchangeGemsForGold(requestId, offerId))
        }
        return true
    }

    fun buyCosmetic(cosmeticId: String) {
        scope.launch { sendMessage(ClientMessage.BuyCosmetic(cosmeticId)) }
    }

    fun equipCosmetic(cosmeticId: String) {
        if (editorProfileSave != null) return
        scope.launch { sendMessage(ClientMessage.EquipCosmetic(cosmeticId)) }
    }

    private fun rewardNotice(gold: Int, xp: Int, gems: Int): String {
        val rewards = buildList {
            if (gold > 0) add("$gold ${messageMapper.text(TextKey.Gold)}")
            if (xp > 0) add("$xp XP")
            if (gems > 0) add("$gems ${messageMapper.text(TextKey.Gems)}")
        }.joinToString(" + ")
        return messageMapper.text(TextKey.RewardReceivedSummary, mapOf("rewards" to rewards))
    }

    private fun randomUuid(): String {
        val raw = randomId()
        return "${raw.take(8)}-${raw.substring(8, 12)}-${raw.substring(12, 16)}-" +
            "${raw.substring(16, 20)}-${raw.substring(20, 32)}"
    }

    private companion object {
        /** Upper bound of the random delay added to every automatic reconnect backoff. */
        const val RECONNECT_JITTER_MILLIS = 2_000L
        val ROOM_BROWSER_REJECTION_CODES = setOf(
            "WRONG_PASSWORD",
            "ROOM_NOT_FOUND",
            "ROOM_FULL",
            "ALREADY_IN_ROOM"
        )
        val ROOM_ACTION_STAGES = setOf(LobbyStage.ROOM_BROWSER, LobbyStage.ROOM_WAITING)
        val PLAY_FLOW_CONFLICT_ERROR_CODES = setOf(
            "TOURNAMENT_ACTIVE",
            "TOURNAMENT_ALREADY_ACTIVE",
            "PLAYER_BUSY"
        )
        val ROOM_INVITATION_ERROR_CODES = setOf(
            "INTERACTION_BLOCKED",
            "NOT_FRIENDS",
            "SESSION_NOT_FOUND",
            "ROOM_NOT_INVITABLE",
            "FRIEND_BUSY"
        )
        val PUBLIC_TOURNAMENT_TRANSPORT_ERROR_CODES = setOf(
            "CONNECTION_NOT_READY",
            "CONNECTION_FAILED",
            "SEND_FAILED"
        )
    }
}

private val CLAN_LOGO_ERROR_CODES = setOf(
    "CLAN_LOGO_DAILY_LIMIT", "CLAN_LOGO_UPLOAD_FAILED", "CLAN_PERMISSION_DENIED", "RATE_LIMITED",
    "CONTENT_TERMS_REQUIRED", "NOT_IN_CLAN", "CONNECTION_NOT_READY", "CONNECTION_FAILED", "SEND_FAILED"
)
