package com.hienthai.fastowin

import com.hienthai.fastowin.ui.components.dismissKeyboardOnTapOutside
import androidx.compose.material.icons.rounded.Info
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.MoreVert
import com.hienthai.fastowin.protocol.canModerateClan
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.hienthai.fastowin.ui.theme.ArcadePalette
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlinx.coroutines.flow.first
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.hienthai.fastowin.state.waitingTournamentMatch
import com.hienthai.fastowin.state.GameController
import com.hienthai.fastowin.state.canOpenPushInbox
import com.hienthai.fastowin.state.GiftMailboxController
import com.hienthai.fastowin.state.GiftMailboxState
import androidx.compose.runtime.rememberUpdatedState
import com.hienthai.fastowin.state.AnnouncementController
import com.hienthai.fastowin.state.AnnouncementState
import com.hienthai.fastowin.state.AnnouncementView
import com.hienthai.fastowin.state.AnnouncementNavigation
import com.hienthai.fastowin.state.isAnnouncementUuid
import com.hienthai.fastowin.state.isServerAnnouncement
import com.hienthai.fastowin.state.toAppNotification
import com.hienthai.fastowin.data.network.AnnouncementApiClient
import com.hienthai.fastowin.ui.screens.AnnouncementDetailScreen
import com.hienthai.fastowin.ui.screens.AnnouncementUpdateScreen
import com.hienthai.fastowin.state.AuthController
import com.hienthai.fastowin.state.AuthStage
import com.hienthai.fastowin.state.AuthDiagnosticSink
import com.hienthai.fastowin.state.AuthExpirySource
import com.hienthai.fastowin.state.NoOpAuthDiagnosticSink
import com.hienthai.fastowin.data.network.AuthSessionStore
import com.hienthai.fastowin.data.network.ResumeTokenStore
import com.hienthai.fastowin.data.network.ServiceStatusClient
import com.hienthai.fastowin.data.network.localizedMaintenanceMessage
import com.hienthai.fastowin.data.network.GiftApiClient
import com.hienthai.fastowin.data.preferences.AppPreferences
import com.hienthai.fastowin.data.preferences.AppPreferencesStore
import com.hienthai.fastowin.platform.GameFeedbackEffect
import com.hienthai.fastowin.platform.supportsWatchAdMission
import com.hienthai.fastowin.platform.AppNavigationBridge
import com.hienthai.fastowin.platform.NoOpAppNavigationBridge
import com.hienthai.fastowin.platform.AppUpdateBridge
import com.hienthai.fastowin.platform.NoOpAppUpdateBridge
import com.hienthai.fastowin.platform.AppInstallBridge
import com.hienthai.fastowin.platform.NoOpAppInstallBridge
import com.hienthai.fastowin.platform.AppPushBridge
import com.hienthai.fastowin.state.PushOptInPolicy
import com.hienthai.fastowin.ui.components.PushOptInDialog
import com.hienthai.fastowin.platform.NoOpAppPushBridge
import com.hienthai.fastowin.platform.ChallengeDeepLinkRouter
import com.hienthai.fastowin.platform.playFeedbackSound
import com.hienthai.fastowin.ui.screens.AuthScreen
import com.hienthai.fastowin.ui.screens.GameScreen
import com.hienthai.fastowin.ui.screens.ClanScreen
import com.hienthai.fastowin.ui.screens.FriendsScreen
import com.hienthai.fastowin.ui.screens.FriendRequestDialog
import com.hienthai.fastowin.ui.screens.nextFriendRequestPrompt
import com.hienthai.fastowin.ui.screens.RoomInvitationDialog
import com.hienthai.fastowin.ui.screens.LobbyScreen
import com.hienthai.fastowin.ui.screens.ProfileScreen
import com.hienthai.fastowin.ui.screens.rememberProfileEditorState
import com.hienthai.fastowin.ui.screens.ProfileSection
import com.hienthai.fastowin.ui.screens.ACCOUNT_PAGE_DEVICES
import com.hienthai.fastowin.ui.screens.ACCOUNT_PAGE_SECURITY
import com.hienthai.fastowin.ui.screens.ProfileSectionScreen
import com.hienthai.fastowin.ui.screens.LeaderboardScreen
import com.hienthai.fastowin.ui.screens.LeaderboardSeasonTag
import com.hienthai.fastowin.ui.screens.ResultScreen
import com.hienthai.fastowin.ui.screens.SeasonHistoryScreen
import com.hienthai.fastowin.ui.screens.FastToWinBottomBar
import com.hienthai.fastowin.ui.screens.GameModePickerDialog
import com.hienthai.fastowin.ui.screens.MainTab
import com.hienthai.fastowin.ui.screens.ShopScreen
import com.hienthai.fastowin.ui.screens.ShopTab
import com.hienthai.fastowin.ui.screens.SettingsScreen
import com.hienthai.fastowin.ui.screens.TutorialScreen
import com.hienthai.fastowin.ui.screens.PracticeScreen
import com.hienthai.fastowin.ui.screens.PracticeLauncherDialog
import com.hienthai.fastowin.ui.screens.NotificationsScreen
import com.hienthai.fastowin.ui.screens.GiftMailboxScreen
import com.hienthai.fastowin.ui.screens.TournamentInvitationDialog
import com.hienthai.fastowin.ui.screens.TournamentScreen
import com.hienthai.fastowin.ui.screens.MaintenanceScreen
import com.hienthai.fastowin.ui.screens.OfflineScreen
import com.hienthai.fastowin.ui.theme.FastToWinTheme
import com.hienthai.fastowin.localization.ProvideLocalization
import com.hienthai.fastowin.localization.LocalLocalization
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.applyPlatformLanguageTag
import com.hienthai.fastowin.localization.localized
import com.hienthai.fastowin.localization.platformLanguageTags
import com.hienthai.fastowin.localization.resolveSavedLanguage
import com.hienthai.fastowin.platform.epochMillis
import com.hienthai.fastowin.data.network.toAvatarImageUrl
import com.hienthai.fastowin.platform.RoomDeepLink
import com.hienthai.fastowin.platform.AppDeepLinkRouter
import com.hienthai.fastowin.platform.RoomDeepLinkRouter
import com.hienthai.fastowin.platform.buildRoomDeepLink
import com.hienthai.fastowin.platform.buildRoomShareText
import com.hienthai.fastowin.platform.buildChallengeDeepLink
import com.hienthai.fastowin.platform.parseRoomDeepLink
import com.hienthai.fastowin.platform.rememberTextSharer
import com.hienthai.fastowin.platform.rememberStoreBillingGateway
import com.hienthai.fastowin.platform.rememberRewardedAdGateway
import com.hienthai.fastowin.data.network.StorePurchaseApiClient
import com.hienthai.fastowin.state.StorePurchaseFinalizer
import com.hienthai.fastowin.state.StoreFinalizationState
import com.hienthai.fastowin.platform.StoreBillingGateway
import com.hienthai.fastowin.protocol.STORE_PRODUCT_CATALOG
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import com.hienthai.fastowin.navigation.ResultNavigationActions
import com.hienthai.fastowin.navigation.AppRouteRequests
import com.hienthai.fastowin.state.PracticeChallenge
import com.hienthai.fastowin.state.createPracticeChallenge
import kotlinx.datetime.toLocalDateTime
import com.hienthai.fastowin.state.parsePracticeChallenge
import com.hienthai.fastowin.data.network.AuthRequestConfigurator
import com.hienthai.fastowin.data.network.NoOpAuthRequestConfigurator
import com.hienthai.fastowin.ui.components.FastToWinHeader
import com.hienthai.fastowin.ui.components.HeaderRefreshAction
import com.hienthai.fastowin.ui.components.HeaderWalletNavigationProvider
import com.hienthai.fastowin.ui.components.ArcadeBackdrop
import com.hienthai.fastowin.ui.components.SeasonRewardSummaryDialog
import com.hienthai.fastowin.ui.components.UpdateAvailableDialog
import com.hienthai.fastowin.ui.components.PlayQuotaExhaustedDialog
import com.hienthai.fastowin.ui.components.ProgressionUnlockDialog
import com.hienthai.fastowin.ui.components.RewardReceiptDialog
import com.hienthai.fastowin.ui.components.RewardReceiptAmounts
import com.hienthai.fastowin.ui.components.ArcadeActionButton
import com.hienthai.fastowin.ui.components.ArcadeActionStyle
import com.hienthai.fastowin.ui.components.ArcadeDialog
import com.hienthai.fastowin.ui.components.SystemBackHandler
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun FastToWinApp(
    serverUrl: String,
    resumeTokenStore: ResumeTokenStore,
    authSessionStore: AuthSessionStore,
    preferencesStore: AppPreferencesStore,
    devicePlatform: String,
    authRequestConfigurator: AuthRequestConfigurator = NoOpAuthRequestConfigurator,
    fcmToken: String? = null,
    navigationBridge: AppNavigationBridge = NoOpAppNavigationBridge,
    updateBridge: AppUpdateBridge = NoOpAppUpdateBridge,
    installBridge: AppInstallBridge = NoOpAppInstallBridge,
    pushBridge: AppPushBridge = NoOpAppPushBridge,
    authDiagnosticSink: AuthDiagnosticSink = NoOpAuthDiagnosticSink,
    /** #215: called once when the startup splash goes away (Home or the login screen is usable). */
    onStartupComplete: () -> Unit = {}
) {
    val currentOnStartupComplete by rememberUpdatedState(onStartupComplete)
    val serviceStatusClient = remember(serverUrl) { ServiceStatusClient(serverUrl) }
    var serviceObservation by remember(serverUrl) { mutableStateOf(com.hienthai.fastowin.data.network.ServiceStatusState()) }
    val serviceStatus = serviceObservation.status
    val serviceReachable = serviceObservation.reachable
    var serviceStatusRefreshKey by rememberSaveable(serverUrl) { mutableStateOf(0) }
    val authController = remember(serverUrl, authSessionStore, devicePlatform, authRequestConfigurator) {
        // Must run before AuthController reads the store, so a domain move keeps players signed in.
        com.hienthai.fastowin.data.network.migrateServerScopedSessions(serverUrl,
            com.hienthai.fastowin.platform.PublicEndpoints.previousGameServerUrls, authSessionStore, resumeTokenStore)
        AuthController(
            serverUrl = serverUrl,
            store = authSessionStore,
            resumeTokenStore = resumeTokenStore,
            devicePlatform = devicePlatform,
            requestConfigurator = authRequestConfigurator,
            diagnosticSink = authDiagnosticSink
        )
    }
    val authState by authController.state.collectAsState()
    // Billing and receipt ownership outlive GameContent/MaintenanceScreen transitions.
    val storeBillingGateway = rememberStoreBillingGateway()
    val storeFinalizer = remember(storeBillingGateway) { StorePurchaseFinalizer(storeBillingGateway) }
    val storeFinalization by storeFinalizer.state.collectAsState()
    DisposableEffect(storeBillingGateway) { onDispose { storeBillingGateway.close() } }
    LaunchedEffect(storeBillingGateway, storeFinalizer) {
        storeBillingGateway.purchases.collect { purchase ->
            storeFinalizer.enqueue(purchase)
            launch { storeFinalizer.retryPending() }
        }
    }
    LaunchedEffect(storeBillingGateway) {
        // Query unfinished real purchases on a maintenance-only cold launch. Never enables sandbox checkout.
        storeBillingGateway.connect(STORE_PRODUCT_CATALOG, sandboxEnabled = false)
    }
    LaunchedEffect(authController, storeFinalizer, serverUrl, authRequestConfigurator) {
        var api: StorePurchaseApiClient? = null
        try {
            authController.state.map { it.session?.userId }.distinctUntilChanged().collect { accountId ->
                api?.close()
                api = accountId?.let { owner ->
                    StorePurchaseApiClient(serverUrl, { force ->
                        if (authController.state.value.session?.userId != owner) null else {
                            val token = authController.validAccessToken(force)
                            token.takeIf { authController.state.value.session?.userId == owner }
                        }
                    }, authRequestConfigurator)
                }
                storeFinalizer.setAccount(accountId, api)
                launch { storeFinalizer.retryPending() }
            }
        } finally {
            storeFinalizer.setAccount(null, null)
            api?.close()
        }
    }
    LaunchedEffect(storeFinalizer) {
        while (true) {
            delay(30_000)
            storeFinalizer.retryPending()
        }
    }
    val pendingRoomLink by RoomDeepLinkRouter.pendingLink.collectAsState()
    val pendingChallenge by ChallengeDeepLinkRouter.pendingChallenge.collectAsState()
    var appPreferences by remember(preferencesStore) {
        mutableStateOf(preferencesStore.load())
    }
    val updatePreferences: (AppPreferences) -> Unit = { updated ->
        preferencesStore.save(updated)
        appPreferences = updated
    }

    DisposableEffect(authController) {
        onDispose { authController.close() }
    }

    DisposableEffect(serviceStatusClient) {
        onDispose { serviceStatusClient.close() }
    }

    LaunchedEffect(serviceStatusClient, serviceStatusRefreshKey) {
        while (true) {
            val fetchedStatus = serviceStatusClient.fetchOrNull()
            serviceObservation = serviceObservation.received(fetchedStatus)
            delay(serviceObservation.pollSeconds * 1_000L)
        }
    }

    val resolvedLanguage = resolveSavedLanguage(appPreferences.languageCode, platformLanguageTags())
    LaunchedEffect(resolvedLanguage) {
        applyPlatformLanguageTag(resolvedLanguage.languageTag)
        authController.updateLanguage(resolvedLanguage)
    }

    ProvideLocalization(resolvedLanguage) {
        FastToWinTheme(preferences = appPreferences) {
            Surface(
                // Chạm ra chỗ trống ở mọi màn: đóng bàn phím.
                modifier = Modifier.fillMaxSize().then(Modifier.dismissKeyboardOnTapOutside()),
                color = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.onBackground
            ) {
            androidx.compose.runtime.CompositionLocalProvider(
                com.hienthai.fastowin.ui.components.LocalNewOnlineIntentAllowed provides serviceObservation.newIntentAllowed
            ) {
            com.hienthai.fastowin.ui.components.MaintenanceRoot(
                bannerStatus = serviceStatus.takeIf { serviceObservation.showBanner },
                reachable = serviceReachable == true,
                serverClock = serviceObservation.serverClock
            ) {
            // Màn khởi động A1: chờ lần kiểm tra máy chủ đầu tiên (tối đa 2,5 giây), rồi nếu đã đăng nhập thì phủ lên
            // Home đang dựng bên dưới cho tới khi có hồ sơ người chơi và Home đã vẽ xong, để người chơi không thấy
            // khung hình nặng đầu tiên. Chỉ hiện một lần lúc mở app; tối đa STARTUP_SPLASH_MAX_MILLIS.
            var splashTimedOut by remember { mutableStateOf(false) }
            var startupSplashDone by remember { mutableStateOf(false) }
            var homeReady by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                kotlinx.coroutines.delay(2_500)
                splashTimedOut = true
                kotlinx.coroutines.delay(STARTUP_SPLASH_MAX_MILLIS - 2_500)
                startupSplashDone = true
            }
            val startupResolved = serviceReachable != null || splashTimedOut
            val waitingForHome = serviceReachable == true && authState.stage == AuthStage.PLAYING &&
                !serviceObservation.fullyClosed && !homeReady
            val showSplash = !startupSplashDone && (!startupResolved || waitingForHome)
            LaunchedEffect(showSplash) {
                if (!showSplash) {
                    startupSplashDone = true
                    currentOnStartupComplete()
                }
            }
            Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().then(if (showSplash) Modifier.clearAndSetSemantics {} else Modifier)) {
            androidx.compose.runtime.CompositionLocalProvider(
                com.hienthai.fastowin.ui.components.LocalStartupSplashVisible provides showSplash
            ) {
            if (!startupResolved) {
                Unit
            } else if (serviceObservation.fullyClosed) {
                ArcadeBackdrop(modifier = Modifier.fillMaxSize()) {
                    MaintenanceScreen(
                        message = serviceStatus?.localizedMaintenanceMessage(resolvedLanguage),
                        expectedEndEpochMillis = serviceStatus?.expectedEndEpochMillis,
                        statusReachable = serviceReachable == true
                    )
                }
            } else if (authState.stage == AuthStage.WELCOME) {
                // ADR 0005: signed out, the player may try the game first (practice stays on the device and works
                // offline too); online play and every account feature lead to sign-up or login.
                PlayFirstFlow(
                    preferences = appPreferences,
                    onPreferencesChange = updatePreferences,
                    pendingChallenge = pendingChallenge,
                    onChallengeLinkConsumed = ChallengeDeepLinkRouter::consume,
                    onOpenLogin = authController::openLogin,
                    onOpenRegister = authController::openRegister,
                    buildChallengeLink = { code -> navigationBridge.publicUrl("/challenge/$code") ?: buildChallengeDeepLink(code) }
                )
            } else if (serviceReachable == false && authState.stage != AuthStage.PLAYING) {
                ArcadeBackdrop(modifier = Modifier.fillMaxSize()) {
                    // Chưa đăng nhập thì không còn lối chơi khách (kể cả luyện tập offline).
                    OfflineScreen(onRetry = { serviceStatusRefreshKey += 1 })
                }
            } else if (authState.stage != AuthStage.PLAYING) {
                val entryState by authController.contentEntryConsent.state.collectAsState()
                val entryScope = rememberCoroutineScope()
                if (entryState.showTerms) com.hienthai.fastowin.ui.components.ContentTermsDialog(entryState,
                    authController.contentEntryConsent::check,
                    { entryScope.launch { authController.contentEntryConsent.accept() } },
                    { entryScope.launch { authController.contentEntryConsent.retry() } },
                    authController.contentEntryConsent::dismiss, dismissWhileSubmitting = false)
                val humanVerification by authController.humanVerification.collectAsState()
                humanVerification?.let { request ->
                    com.hienthai.fastowin.ui.components.HumanVerificationDialog(
                        request = request,
                        onToken = authController::completeHumanVerification,
                        onCancel = authController::cancelHumanVerification
                    )
                }
                AuthScreen(
                    state = authState,
                    serverUrl = serverUrl,
                    onOpenLogin = authController::openLogin,
                    onOpenRegister = authController::openRegister,
                    onOpenPasswordReset = authController::openPasswordReset,
                    onLogin = authController::login,
                    onRegister = authController::register,
                    onUpgradeGuest = authController::upgradeGuest,
                    onRequestPasswordReset = authController::requestPasswordReset,
                    onConfirmPasswordReset = authController::confirmPasswordReset,
                    onRequestEmailVerification = authController::requestEmailVerification,
                    onConfirmEmailVerification = authController::confirmEmailVerification,
                    onBack = authController::backToWelcome,
                    onCancelUpgrade = { cancelGuestUpgradeNavigation(navigationBridge, authController::cancelGuestUpgrade) },
                    onCancelEmailVerification = authController::logout,
                    languageCode = appPreferences.languageCode,
                    onLanguageSelected = { code -> updatePreferences(appPreferences.copy(languageCode = code)) }
                )
            } else {
                GameContent(
                    serverUrl = serverUrl,
                    resumeTokenStore = resumeTokenStore,
                    accountUserId = authState.session?.userId,
                    accountDisplayName = authState.session?.displayName,
                    accessTokenProvider = authState.session?.let {
                        val owner = it.userId
                        { forceRefresh ->
                            if (authController.state.value.session?.userId != owner) null
                            else authController.validAccessToken(forceRefresh).takeIf { authController.state.value.session?.userId == owner }
                        }
                    },
                    authRequestConfigurator = authRequestConfigurator,
                    storeBillingGateway = storeBillingGateway,
                    storeFinalization = storeFinalization,
                    newCheckoutAllowed = serviceObservation.newIntentAllowed,
                    onLogout = authController::logout,
                    isGuest = authState.isGuest,
                    fcmToken = fcmToken,
                    onUpgradeGuest = authController::openGuestUpgrade,
                    onChangePassword = authController::changePassword,
                    onDeleteAccount = authController::deleteAccount,
                    onClearAccountFeedback = authController::clearFeedback,
                    onLoadSessions = authController::loadSessions,
                    onRevokeSession = authController::revokeSession,
                    onRevokeAllSessions = authController::revokeAllSessions,
                    authState = authState,
                    onSessionExpired = { message -> authController.expireSession(message, AuthExpirySource.GAME_CONNECTION) },
                    onProfileDisplayNameChanged = authController::updateStoredDisplayName,
                    appPreferences = appPreferences,
                    onPreferencesChange = updatePreferences,
                    pendingRoomLink = pendingRoomLink,
                    onRoomLinkConsumed = RoomDeepLinkRouter::consume,
                    pendingChallenge = pendingChallenge,
                    onChallengeLinkConsumed = ChallengeDeepLinkRouter::consume,
                    navigationBridge = navigationBridge,
                    updateBridge = updateBridge,
                    installBridge = installBridge,
                    serviceReachable = serviceReachable,
                    onRetryService = { serviceStatusRefreshKey += 1 },
                    pushBridge = pushBridge,
                    language = resolvedLanguage,
                    updateUrl = com.hienthai.fastowin.platform.PublicEndpoints.updateUrl(devicePlatform),
                    onHomeReady = { homeReady = true }
                )
            }
            }
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = showSplash,
                enter = androidx.compose.animation.EnterTransition.None,
                exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(220))
            ) {
                // Chặn chạm xuống Home bên dưới trong lúc splash còn hiện.
                com.hienthai.fastowin.ui.screens.SplashScreen(Modifier.pointerInput(Unit) {
                    awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
                })
            }
            }
            }
            }
            }
        }
    }
}

/** ADR 0005: welcome → tutorial (first time) → guest lobby → practice, with the sign-up sheets. */
@Composable
private fun PlayFirstFlow(
    preferences: AppPreferences,
    onPreferencesChange: (AppPreferences) -> Unit,
    pendingChallenge: PracticeChallenge?,
    onChallengeLinkConsumed: (String) -> Unit,
    onOpenLogin: () -> Unit,
    onOpenRegister: () -> Unit,
    buildChallengeLink: (String) -> String
) {
    var started by rememberSaveable { mutableStateOf(preferences.playFirstStarted) }
    var showTutorial by rememberSaveable { mutableStateOf(false) }
    var practiceRoute by rememberSaveable { mutableStateOf<String?>(null) }
    var prompt by rememberSaveable { mutableStateOf<com.hienthai.fastowin.ui.screens.SignupPromptReason?>(null) }
    val latestPreferences by androidx.compose.runtime.rememberUpdatedState(preferences)
    // A challenge link opens straight into that practice board, signed in or not.
    LaunchedEffect(pendingChallenge?.code) {
        val challenge = pendingChallenge ?: return@LaunchedEffect
        if (challenge.mode in com.hienthai.fastowin.ui.screens.GUEST_PRACTICE_MODES) {
            started = true
            showTutorial = false
            practiceRoute = challenge.code
            if (!latestPreferences.playFirstStarted) onPreferencesChange(latestPreferences.copy(playFirstStarted = true))
        }
        onChallengeLinkConsumed(challenge.code)
    }
    val practice = practiceRoute?.let(::parsePracticeChallenge)
    val startPlaying = {
        started = true
        if (!preferences.playFirstStarted) onPreferencesChange(preferences.copy(playFirstStarted = true))
        showTutorial = !preferences.hasCompletedTutorial
    }
    val finishTutorial = {
        showTutorial = false
        if (!latestPreferences.hasCompletedTutorial) onPreferencesChange(latestPreferences.copy(hasCompletedTutorial = true))
    }
    val onPracticeFinished: (com.hienthai.fastowin.navigation.GameMode, Long, Boolean) -> Unit = { mode, millis, fullBoard ->
        val current = latestPreferences
        val today = kotlinx.datetime.Instant.fromEpochMilliseconds(epochMillis())
            .toLocalDateTime(kotlinx.datetime.TimeZone.of("Asia/Ho_Chi_Minh")).date.toString()
        val invitesToday = if (current.signupInviteDay == today) current.signupInvitesToday else 0
        val games = current.guestPracticeGames + 1
        val best = current.practiceBestMillis[mode.name]
        val invite = com.hienthai.fastowin.ui.screens.shouldShowSignupInvite(games, invitesToday)
        onPreferencesChange(current.copy(
            guestPracticeGames = games,
            practiceBestMillis = if (fullBoard && (best == null || millis < best)) current.practiceBestMillis + (mode.name to millis)
                else current.practiceBestMillis,
            signupInviteDay = today,
            signupInvitesToday = invitesToday + if (invite) 1 else 0
        ))
        if (invite) prompt = com.hienthai.fastowin.ui.screens.SignupPromptReason.AFTER_PRACTICE
    }
    SystemBackHandler(enabled = practice != null || showTutorial) {
        when {
            practice != null -> practiceRoute = null
            showTutorial -> finishTutorial()
        }
    }
    when {
        !started -> com.hienthai.fastowin.ui.screens.PlayFirstWelcomeScreen(
            onPlayNow = startPlaying,
            onLogin = onOpenLogin,
            languageCode = preferences.languageCode,
            onLanguageSelected = { code -> onPreferencesChange(preferences.copy(languageCode = code)) }
        )
        showTutorial -> ArcadeBackdrop(modifier = Modifier.fillMaxSize()) {
            TutorialScreen(onComplete = finishTutorial, onSkip = finishTutorial)
        }
        practice != null -> PracticeScreen(
            mode = practice.mode,
            challenge = practice,
            preferences = preferences,
            onBack = { practiceRoute = null },
            buildChallengeLink = buildChallengeLink,
            onCompleted = onPracticeFinished
        )
        else -> com.hienthai.fastowin.ui.screens.GuestLobbyScreen(
            bestMillis = preferences.practiceBestMillis,
            onPractice = { mode -> practiceRoute = createPracticeChallenge(mode, (epochMillis() xor (epochMillis() ushr 32)).toInt()).code },
            onNeedAccount = { prompt = com.hienthai.fastowin.ui.screens.SignupPromptReason.ONLINE_PLAY },
            onTutorial = { showTutorial = true }
        )
    }
    prompt?.let { reason ->
        com.hienthai.fastowin.ui.screens.SignupPromptSheet(
            reason = reason,
            onCreateAccount = { prompt = null; onOpenRegister() },
            onLogin = { prompt = null; onOpenLogin() },
            onDismiss = { prompt = null }
        )
    }
}

@Composable
private fun GameContent(
    serverUrl: String,
    resumeTokenStore: ResumeTokenStore,
    accountUserId: String?,
    accountDisplayName: String?,
    accessTokenProvider: (suspend (forceRefresh: Boolean) -> String?)?,
    authRequestConfigurator: AuthRequestConfigurator,
    storeBillingGateway: StoreBillingGateway,
    storeFinalization: StoreFinalizationState,
    newCheckoutAllowed: Boolean,
    onLogout: () -> Unit,
    isGuest: Boolean,
    fcmToken: String?,
    onUpgradeGuest: () -> Unit,
    onChangePassword: (String, String) -> Unit,
    onDeleteAccount: () -> Unit,
    onClearAccountFeedback: () -> Unit,
    onLoadSessions: () -> Unit,
    onRevokeSession: (String) -> Unit,
    onRevokeAllSessions: () -> Unit,
    authState: com.hienthai.fastowin.state.AuthState,
    onSessionExpired: (String) -> Unit,
    onProfileDisplayNameChanged: (String) -> Unit,
    appPreferences: AppPreferences,
    onPreferencesChange: (AppPreferences) -> Unit,
    pendingRoomLink: RoomDeepLink?,
    onRoomLinkConsumed: (String) -> Unit,
    pendingChallenge: PracticeChallenge?,
    onChallengeLinkConsumed: (String) -> Unit,
    navigationBridge: AppNavigationBridge,
    updateBridge: AppUpdateBridge,
    installBridge: AppInstallBridge,
    serviceReachable: Boolean?,
    onRetryService: () -> Unit,
    pushBridge: AppPushBridge,
    language: com.hienthai.fastowin.localization.AppLanguage,
    updateUrl: String?,
    onHomeReady: () -> Unit = {}
) {
    val controller = remember(serverUrl, resumeTokenStore, accountUserId) {
        GameController(
            serverUrl = serverUrl,
            resumeTokenStore = resumeTokenStore,
            accountDisplayName = accountDisplayName,
            accessTokenProvider = accessTokenProvider,
            onAccountSessionExpired = onSessionExpired,
            initialLanguage = language,
            onProfileDisplayNameChanged = onProfileDisplayNameChanged
        )
    }
    val state by controller.uiState.collectAsState()
    val currentOnHomeReady by rememberUpdatedState(onHomeReady)
    LaunchedEffect(controller) {
        // Home sẵn sàng khi đã có hồ sơ (hoặc kết nối dừng hẳn), rồi chờ thêm hai khung để Home vẽ xong dưới splash.
        // A full server (#221) also ends the wait: the busy banner then explains the empty Home.
        kotlinx.coroutines.flow.combine(controller.uiState, controller.serverBusyRetryAtMillis) { state, busyRetryAt ->
            state.profile != null || state.connectionStatus == com.hienthai.fastowin.state.ConnectionStatus.TERMINAL || busyRetryAt != null
        }.first { it }
        androidx.compose.runtime.withFrameNanos { }
        androidx.compose.runtime.withFrameNanos { }
        currentOnHomeReady()
    }
    val updateRequired by controller.updateRequired.collectAsState()
    // #221: when the server is full, the connection notice says so and counts down to the next retry.
    val serverBusyRetryAt by controller.serverBusyRetryAtMillis.collectAsState()
    if (updateRequired) {
        // APP-02: blocks the online UI until the player installs a compatible build.
        val updateUriHandler = androidx.compose.ui.platform.LocalUriHandler.current
        UpdateAvailableDialog(
            onUpdate = { updateUrl?.let(updateUriHandler::openUri) ?: updateBridge.applyUpdate() },
            onDismiss = {},
            required = true
        )
    }
    val guestConsent by controller.guestContentConsent.state.collectAsState()
    val guestConsentScope = rememberCoroutineScope()
    if (guestConsent.showTerms) com.hienthai.fastowin.ui.components.ContentTermsDialog(guestConsent,
        controller.guestContentConsent::check,
        { guestConsentScope.launch { controller.guestContentConsent.accept() } },
        { guestConsentScope.launch { controller.guestContentConsent.retry() } },
        { controller.guestContentConsent.dismiss(); controller.backToModeSelection() })
    val rewardEventController = remember(serverUrl, accountUserId, isGuest) {
        com.hienthai.fastowin.state.RewardEventController(com.hienthai.fastowin.data.network.RewardEventApiClient(serverUrl))
    }
    val rewardEventState by rewardEventController.state.collectAsState()
    val rewardEventScope = rememberCoroutineScope()
    var showRewardEvents by remember(accountUserId, isGuest) { mutableStateOf(false) }
    var selectedRewardEventId by remember(accountUserId, isGuest) { mutableStateOf<String?>(null) }
    DisposableEffect(rewardEventController) { onDispose { rewardEventController.close() } }
    val currentGiftTokenProvider by rememberUpdatedState(accessTokenProvider)
    val currentGiftOwner by rememberUpdatedState(accountUserId)
    val giftClient = remember(serverUrl, accountUserId, isGuest, authRequestConfigurator) {
        if (isGuest || accountUserId == null || accessTokenProvider == null) null else
            GiftApiClient(serverUrl, { force ->
                if (currentGiftOwner != accountUserId) null
                else currentGiftTokenProvider?.invoke(force)?.takeIf { currentGiftOwner == accountUserId }
            }, authRequestConfigurator)
    }
    val mailboxController = remember(giftClient, controller) {
        giftClient?.let {
            GiftMailboxController(it, refreshProfile = {
                controller.refreshProfileAfterGiftClaim()
                controller.requestPlayQuota()
            })
        }
    }
    val mailboxState by key(mailboxController) {
        mailboxController?.state?.collectAsState() ?: remember { mutableStateOf(GiftMailboxState()) }
    }
    val mailboxScope = rememberCoroutineScope()
    val announcementToken = authState.session?.accessToken
    val currentAnnouncementTokenProvider by rememberUpdatedState(accessTokenProvider)
    val announcementScope = rememberCoroutineScope()
    var selectedAnnouncementId by rememberSaveable(accountUserId) { mutableStateOf<String?>(null) }
    var showAnnouncementUpdate by rememberSaveable(accountUserId) { mutableStateOf(false) }
    DisposableEffect(mailboxController) { onDispose { mailboxController?.close() } }
    LaunchedEffect(controller, language) {
        controller.updateLanguage(language)
    }
    val storeBillingState by storeBillingGateway.state.collectAsState()
    var deferredFriendRequestIds by rememberSaveable(accountUserId) {
        mutableStateOf(emptyList<String>())
    }
    val currentAdTokenProvider by rememberUpdatedState(accessTokenProvider)
    val currentAdOwner by rememberUpdatedState(accountUserId)
    val rewardedAdSessionGateway = remember(serverUrl, accountUserId, isGuest, authRequestConfigurator) {
        if (isGuest || accountUserId == null || accessTokenProvider == null) null else
            com.hienthai.fastowin.data.network.RewardedAdApiClient(
                serverUrl, accountUserId, { force -> if (currentAdOwner == accountUserId) currentAdTokenProvider?.invoke(force) else null }, authRequestConfigurator)
    }
    DisposableEffect(rewardedAdSessionGateway) { onDispose { rewardedAdSessionGateway?.close() } }
    val rewardedAdGateway = rememberRewardedAdGateway(rewardedAdSessionGateway)
    val adPrivacyOptionsRequired by rewardedAdGateway.privacyOptionsRequired.collectAsState()
    val rewardedAdState by rewardedAdGateway.state.collectAsState()
    val textSharer = rememberTextSharer()
    val sessionStartedAtMillis = rememberSaveable { epochMillis() }
    var showPracticeLauncher by rememberSaveable { mutableStateOf(false) }
    var showPracticeModePicker by rememberSaveable { mutableStateOf(false) }
    // Offline practice from the connection notice or the offline screen opens the A1 mode select
    // on its Practice tab (same as Home), not the older launcher dialog and mode picker.
    var openPracticeModeSelect by rememberSaveable { mutableStateOf(false) }
    var openPlayModeSelect by rememberSaveable { mutableStateOf(false) }
    var lobbyModeSelectVisible by remember { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showSeasonHistory by rememberSaveable { mutableStateOf(false) }
    /** Trang con của tab Tôi đang mở: ACCOUNT_PAGE_DEVICES / ACCOUNT_PAGE_SECURITY. */
    var accountPage by rememberSaveable { mutableStateOf<String?>(null) }
    /** Bạn bè mở từ tab Tôi: Back quay về Tôi chứ không về Trang chủ. */
    var friendsOpenedFromProfile by rememberSaveable { mutableStateOf(false) }
    // Hộp quà / Cửa hàng mở từ tab Tôi: quay lại thì về Tôi chứ không về Trang chủ.
    var giftOpenedFromProfile by rememberSaveable { mutableStateOf(false) }
    var shopOpenedFromProfile by rememberSaveable { mutableStateOf(false) }
    var showGiftMailbox by rememberSaveable(accountUserId) { mutableStateOf(false) }
    LaunchedEffect(showGiftMailbox, mailboxController) {
        if (showGiftMailbox) mailboxController?.open()
    }
    DisposableEffect(showGiftMailbox, mailboxController) {
        onDispose { if (showGiftMailbox) mailboxController?.reset() }
    }

    LaunchedEffect(state.gemStorePackages, state.storeSandboxEnabled) {
        if (state.gemStorePackages.isNotEmpty()) {
            storeBillingGateway.connect(state.gemStorePackages, state.storeSandboxEnabled)
        }
    }

    LaunchedEffect(rewardedAdGateway, state.playQuota?.rewardedAdAvailability) {
        rewardedAdGateway.configure(
            state.playQuota?.rewardedAdAvailability
                ?: com.hienthai.fastowin.protocol.RewardedAdAvailability.UNAVAILABLE
        )
    }

    // #189: a wheel ad was already paid as a spin credit by the server; the wheel only reloads.
    val luckyWheelAdCredits = remember { kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
    LaunchedEffect(rewardedAdGateway) {
        rewardedAdGateway.receipts.collect { receipt ->
            if (receipt.purpose == com.hienthai.fastowin.protocol.RewardedAdPurpose.LUCKY_WHEEL) luckyWheelAdCredits.tryEmit(Unit)
            else controller.claimRewardedAdBonus(receipt)
        }
    }

    LaunchedEffect(controller, accountUserId, storeFinalization.profileRevision, storeFinalization.result) {
        controller.onStorePurchaseFinalizationObserved(accountUserId, storeFinalization)
    }
    var profileSection by remember { mutableStateOf<ProfileSection?>(null) }
    var profileSectionExternal by remember { mutableStateOf(false) }
    var homeSectionOpenedFromHome by remember { mutableStateOf(false) }
    var checkInDetailMonth by remember(accountUserId) { mutableStateOf<String?>(null) }
    val homeSection = profileSection?.takeIf { !profileSectionExternal && homeProfileSectionRoute(it) != null }
    val collectionOpen = profileSection == ProfileSection.COLLECTION
    LaunchedEffect(controller, collectionOpen, profileSectionExternal, state.connectionStatus) {
        if (collectionOpen && !profileSectionExternal &&
            state.connectionStatus == com.hienthai.fastowin.state.ConnectionStatus.CONNECTED
        ) {
            controller.refreshProfile()
        }
    }
    val missionScope = rememberCoroutineScope()
    // #194: WATCH_AD only when this build can really play a rewarded ad (not in AdMob DISABLED builds).
    // ADR 0006: every build shows the play-time card, so PLAY_TIME is always declared.
    val watchAdMissionFeatures: () -> List<com.hienthai.fastowin.protocol.MissionAction> = remember(rewardedAdGateway) {
        {
            listOfNotNull(
                com.hienthai.fastowin.protocol.MissionAction.WATCH_AD.takeIf { rewardedAdGateway.supportsWatchAdMission() },
                com.hienthai.fastowin.protocol.MissionAction.PLAY_TIME
            )
        }
    }
    val currentMissionOwner by rememberUpdatedState(accountUserId)
    val missionSessionEpoch = authState.session?.accessToken
    val personalMissions = remember(serverUrl, accountUserId, isGuest, authRequestConfigurator, controller) {
        if (isGuest || accountUserId == null || accessTokenProvider == null) null else
            com.hienthai.fastowin.state.MissionController(
                com.hienthai.fastowin.data.network.MissionApiClient(serverUrl, accessTokenProvider, authRequestConfigurator, missionFeatures = watchAdMissionFeatures),
                { if (currentMissionOwner == accountUserId) controller.refreshProfileAfterGiftClaim() }
            )
    }
    // #194: quảng cáo vừa sẵn sàng (server bật) thì tải lại để nhiệm vụ "Xem 1 quảng cáo" hiện ra.
    LaunchedEffect(personalMissions, rewardedAdState.availability) {
        if (rewardedAdGateway.supportsWatchAdMission()) personalMissions?.refresh()
    }
    // #194: sau khi xem quảng cáo, server cộng nhiệm vụ khi nhận SSV; tải lại danh sách để thẻ cập nhật.
    LaunchedEffect(rewardedAdGateway, personalMissions) {
        rewardedAdGateway.receipts.collect {
            kotlinx.coroutines.delay(2_500)
            personalMissions?.refresh()
        }
    }

    val clanMissions = remember(serverUrl, accountUserId, isGuest, authRequestConfigurator, controller) {
        if (isGuest || accountUserId == null || accessTokenProvider == null) null else
            com.hienthai.fastowin.state.MissionController(
                com.hienthai.fastowin.data.network.MissionApiClient(serverUrl, accessTokenProvider, authRequestConfigurator, missionFeatures = watchAdMissionFeatures),
                { if (currentMissionOwner == accountUserId) controller.refreshProfileAfterGiftClaim() }
            )
    }
    val personalMissionState by key(personalMissions) {
        personalMissions?.state?.collectAsState() ?: remember { mutableStateOf(com.hienthai.fastowin.state.MissionState()) }
    }
    val clanMissionState by key(clanMissions) {
        clanMissions?.state?.collectAsState() ?: remember { mutableStateOf(com.hienthai.fastowin.state.MissionState()) }
    }
    var showClanRace by rememberSaveable(accountUserId) { mutableStateOf(false) }
    var clanSettingsRequest by remember { mutableStateOf(0) }
    val currentRaceTokenProvider by rememberUpdatedState(accessTokenProvider)
    val raceController = remember(serverUrl, accountUserId, isGuest, authRequestConfigurator) {
        if (isGuest || accountUserId == null || accessTokenProvider == null) null else
            com.hienthai.fastowin.state.ClanRaceController(
                com.hienthai.fastowin.data.network.ClanRaceApiClient(serverUrl,
                    { force -> if (currentMissionOwner == accountUserId) currentRaceTokenProvider?.invoke(force) else null }, authRequestConfigurator))
    }
    val raceState by key(raceController) {
        raceController?.state?.collectAsState() ?: remember { mutableStateOf(com.hienthai.fastowin.state.ClanRaceUiState()) }
    }
    val raceOpen = showClanRace && state.isClanOpen && !state.isMatchStarted
    androidx.compose.runtime.SideEffect {
        raceController?.setContext(accountUserId, state.profile?.clanId, if (raceOpen) "open" else "closed", missionSessionEpoch)
    }
    LaunchedEffect(raceController, raceOpen, missionSessionEpoch, state.profile?.clanId, state.connectionStatus) {
        raceController?.setContext(accountUserId, state.profile?.clanId, if (raceOpen) "open" else "closed", missionSessionEpoch)
        if (raceOpen) raceController?.refresh()
    }
    DisposableEffect(raceController) { onDispose { raceController?.close() } }
    // #173 card collection event: one controller per signed-in account; guests see no event.
    var showCardEvent by rememberSaveable(accountUserId) { mutableStateOf(false) }
    val cardEventScope = rememberCoroutineScope()
    val currentCardPreferences by rememberUpdatedState(appPreferences)
    val currentCardPreferencesChange by rememberUpdatedState(onPreferencesChange)
    val cardEventController = remember(serverUrl, accountUserId, isGuest, authRequestConfigurator, controller) {
        if (isGuest || accountUserId == null || accessTokenProvider == null) null else
            com.hienthai.fastowin.state.CardEventController(
                gateway = com.hienthai.fastowin.data.network.CardEventApiClient(serverUrl,
                    { force -> if (currentMissionOwner == accountUserId) currentRaceTokenProvider?.invoke(force) else null }, authRequestConfigurator),
                seenStore = object : com.hienthai.fastowin.state.CardGrantSeenStore {
                    override fun load(): Set<String> = currentCardPreferences.seenCardGrants.toSet()
                    override fun save(keys: Set<String>) {
                        currentCardPreferencesChange(currentCardPreferences.copy(seenCardGrants = keys.toList()))
                    }
                },
                refreshProfile = { if (currentMissionOwner == accountUserId) controller.refreshProfileAfterGiftClaim() },
                nowMillis = ::epochMillis
            )
    }
    val cardEventState by key(cardEventController) {
        cardEventController?.state?.collectAsState() ?: remember { mutableStateOf(com.hienthai.fastowin.state.CardEventUiState()) }
    }
    androidx.compose.runtime.SideEffect { cardEventController?.setContext(accountUserId) }
    DisposableEffect(cardEventController) { onDispose { cardEventController?.close() } }
    // #189 lucky wheel: one controller per account; guests spin too (owner decision).
    var showLuckyWheel by rememberSaveable(accountUserId) { mutableStateOf(false) }
    val luckyWheelScope = rememberCoroutineScope()
    val luckyWheelController = remember(serverUrl, accountUserId, authRequestConfigurator, controller) {
        if (accountUserId == null || accessTokenProvider == null) null else
            com.hienthai.fastowin.state.LuckyWheelController(
                gateway = com.hienthai.fastowin.data.network.LuckyWheelApiClient(serverUrl,
                    { force -> if (currentMissionOwner == accountUserId) currentRaceTokenProvider?.invoke(force) else null }, authRequestConfigurator),
                onPaid = { if (currentMissionOwner == accountUserId) controller.refreshProfileAfterGiftClaim() },
                nowMillis = ::epochMillis
            )
    }
    val luckyWheelState by key(luckyWheelController) {
        luckyWheelController?.state?.collectAsState() ?: remember { mutableStateOf(com.hienthai.fastowin.state.LuckyWheelUiState()) }
    }
    androidx.compose.runtime.SideEffect { luckyWheelController?.setContext(accountUserId) }
    DisposableEffect(luckyWheelController) { onDispose { luckyWheelController?.close() } }
    LaunchedEffect(luckyWheelController) {
        luckyWheelAdCredits.collect { luckyWheelController?.onAdCredited() }
    }
    // ADR 0004 clan perks: the player's own clan perks and daily chest, read when the clan page opens.
    val clanPerksScope = rememberCoroutineScope()
    val clanPerksController = remember(serverUrl, accountUserId, isGuest, authRequestConfigurator) {
        if (isGuest || accountUserId == null || accessTokenProvider == null) null else
            com.hienthai.fastowin.state.ClanPerksController(
                com.hienthai.fastowin.data.network.ClanPerksApiClient(serverUrl,
                    { force -> if (currentMissionOwner == accountUserId) currentRaceTokenProvider?.invoke(force) else null }, authRequestConfigurator))
    }
    val clanPerksState by key(clanPerksController) {
        clanPerksController?.state?.collectAsState() ?: remember { mutableStateOf(com.hienthai.fastowin.state.ClanPerksUiState()) }
    }
    androidx.compose.runtime.SideEffect { clanPerksController?.setContext(accountUserId, state.profile?.clanId) }
    val clanPerksOpen = state.isClanOpen && !state.isMatchStarted && state.viewedLeaderboardClanId == null
    LaunchedEffect(clanPerksController, clanPerksOpen, state.profile?.clanId) {
        clanPerksController?.setContext(accountUserId, state.profile?.clanId)
        if (clanPerksOpen) clanPerksController?.refresh()
    }
    DisposableEffect(clanPerksController) { onDispose { clanPerksController?.close() } }
    // #187 friend invites: the player's invite code, invitees and the new player's code field.
    val referralScope = rememberCoroutineScope()
    val currentReferralPreferences by rememberUpdatedState(appPreferences)
    val currentReferralPreferencesChange by rememberUpdatedState(onPreferencesChange)
    val referralController = remember(serverUrl, accountUserId, isGuest, authRequestConfigurator, controller) {
        if (isGuest || accountUserId == null || accessTokenProvider == null) null else
            com.hienthai.fastowin.state.ReferralController(
                gateway = com.hienthai.fastowin.data.network.ReferralApiClient(serverUrl,
                    { force -> if (currentMissionOwner == accountUserId) currentRaceTokenProvider?.invoke(force) else null }, authRequestConfigurator),
                pendingStore = object : com.hienthai.fastowin.state.PendingReferralCodeStore {
                    override fun load(): String? = currentReferralPreferences.pendingReferralCode
                    override fun save(code: String?) {
                        if (currentReferralPreferences.pendingReferralCode != code) {
                            currentReferralPreferencesChange(currentReferralPreferences.copy(pendingReferralCode = code))
                        }
                    }
                },
                onClaimed = {
                    if (currentMissionOwner == accountUserId) {
                        controller.refreshFriendList()
                        controller.refreshProfileAfterGiftClaim()
                    }
                }
            )
    }
    val referralState by key(referralController) {
        referralController?.state?.collectAsState() ?: remember { mutableStateOf(com.hienthai.fastowin.state.ReferralUiState()) }
    }
    androidx.compose.runtime.SideEffect { referralController?.setContext(accountUserId) }
    DisposableEffect(referralController) { onDispose { referralController?.close() } }
    // A code from a link (or Play's install referrer) is kept even before sign-in.
    val pendingReferralLinkCode by com.hienthai.fastowin.platform.ReferralDeepLinkRouter.pendingCode.collectAsState()
    LaunchedEffect(pendingReferralLinkCode, referralController) {
        val code = pendingReferralLinkCode ?: return@LaunchedEffect
        if (referralController != null) referralController.offerCode(code)
        else if (appPreferences.pendingReferralCode != code) onPreferencesChange(appPreferences.copy(pendingReferralCode = code))
        com.hienthai.fastowin.platform.ReferralDeepLinkRouter.consumeCode(code)
    }
    // Summary on sign-in (menu hint, red dot, auto-claim of a linked code) and after each finished match.
    LaunchedEffect(referralController, state.connectionStatus, state.isGameOver) {
        if (state.connectionStatus == com.hienthai.fastowin.state.ConnectionStatus.CONNECTED && !state.isMatchStarted) {
            referralController?.refresh()
        }
    }
    val referralNow = epochMillis()
    val referralSummary = referralState.summary
    val referralMenuHint = when {
        referralSummary == null -> null
        referralState.canClaim -> referralState.claimDaysLeft(referralNow)?.let {
            localized(TextKey.ReferralMenuClaimHint, "count" to it)
        }
        referralSummary.invitedBy?.let { !it.rewarded } == true -> localized(TextKey.ReferralMenuProgress,
            "count" to referralSummary.invitedBy!!.matches.coerceAtMost(referralSummary.requiredMatches),
            "total" to referralSummary.requiredMatches)
        else -> null
    }
    val referralDot = referralState.canClaim && accountUserId != null &&
        accountUserId !in appPreferences.referralPromptSeenUsers
    LaunchedEffect(state.isFriendsOpen, referralState.canClaim, accountUserId) {
        if (state.isFriendsOpen && referralState.canClaim && accountUserId != null &&
            accountUserId !in appPreferences.referralPromptSeenUsers
        ) {
            onPreferencesChange(appPreferences.copy(
                referralPromptSeenUsers = (appPreferences.referralPromptSeenUsers + accountUserId).takeLast(20)))
        }
    }
    // #193: hộp thoại "Mở khoá Thần Tài" hiện một lần cho mỗi tài khoản khi thành tựu vừa mở (kể cả cấp bù).
    val godOfWealthAchievement = state.profile?.achievements?.firstOrNull {
        it.code == com.hienthai.fastowin.ui.components.GOD_OF_WEALTH_ACHIEVEMENT && it.unlocked
    }
    var showGodOfWealth by remember(accountUserId) { mutableStateOf(false) }
    LaunchedEffect(godOfWealthAchievement != null, accountUserId, state.isMatchStarted) {
        if (godOfWealthAchievement != null && accountUserId != null && !state.isMatchStarted &&
            accountUserId !in appPreferences.godOfWealthCelebratedUsers
        ) {
            showGodOfWealth = true
            onPreferencesChange(appPreferences.copy(
                godOfWealthCelebratedUsers = (appPreferences.godOfWealthCelebratedUsers + accountUserId).takeLast(20)))
        }
    }
    if (showGodOfWealth && godOfWealthAchievement != null) {
        val profile = state.profile
        com.hienthai.fastowin.ui.components.GodOfWealthUnlockDialog(
            displayName = profile?.displayName.orEmpty(),
            avatarId = profile?.avatarId,
            userId = profile?.userId,
            rewardGold = godOfWealthAchievement.rewardGold,
            rewardGems = godOfWealthAchievement.rewardGems,
            rewardXp = godOfWealthAchievement.rewardXp,
            onWearNow = {
                showGodOfWealth = false
                controller.equipCosmetics(
                    com.hienthai.fastowin.ui.components.GOD_OF_WEALTH_FRAME,
                    com.hienthai.fastowin.ui.components.GOD_OF_WEALTH_TITLE
                )
            },
            onLater = { showGodOfWealth = false }
        )
    }
    val referralShareTitle = localized(TextKey.ReferralShareTitle)
    val referralCopiedNotice = localized(TextKey.ReferralCopiedNotice)
    val referralShareText = referralSummary?.let { localized(TextKey.ReferralShareText, "link" to it.link, "code" to it.code) }
    val cardEventOpen = showCardEvent && !state.isMatchStarted && !state.isGameOver && cardEventController != null
    val luckyWheelOpen = showLuckyWheel && !state.isMatchStarted && !state.isGameOver && luckyWheelController != null
    // Shop › Wheel needs today's spin state (bought spins, price) even if the wheel screen was never opened.
    LaunchedEffect(state.isShopOpen, luckyWheelController) {
        if (state.isShopOpen) luckyWheelController?.refresh()
    }
    // Drops come only from finished online casual/ranked matches that were not tournament or bot matches.
    val finishedCardMatchId = state.currentMatchId?.takeIf {
        state.isGameOver && !state.isBotMatch && state.currentTournamentMatchId == null && !state.didForfeitLastMatch &&
            cardEventState.visibleEvent?.definition?.drops?.matchTypes?.contains(state.matchType) != false
    }
    LaunchedEffect(cardEventController, finishedCardMatchId) {
        val matchId = finishedCardMatchId ?: return@LaunchedEffect
        cardEventController?.onMatchFinished(matchId)
    }
    LaunchedEffect(cardEventController, state.isGameOver) {
        if (!state.isGameOver) cardEventController?.clearMatch()
    }
    val claimedCheckIn = state.dailyCheckInResult?.takeIf { it.claimed }
    LaunchedEffect(cardEventController, claimedCheckIn) {
        if (claimedCheckIn == null) return@LaunchedEffect
        val date = state.profile?.progression?.dailyCheckIn?.todayDate ?: return@LaunchedEffect
        cardEventController?.onCheckInClaimed(date)
    }
    val personalMissionsOpen = profileSection == ProfileSection.MISSIONS && !profileSectionExternal
    val clanMissionsOpen = state.isClanOpen && state.profile?.clanId != null && state.currentClan?.id == state.profile?.clanId
    // Context changes fence suspended HTTP completions before launching a new request.
    androidx.compose.runtime.SideEffect {
        clanMissions?.setContext(accountUserId, com.hienthai.fastowin.protocol.MissionScope.CLAN, state.profile?.clanId,
            view = if (clanMissionsOpen) "open" else "closed", sessionEpoch = missionSessionEpoch)
    }
    LaunchedEffect(clanMissions, clanMissionsOpen, missionSessionEpoch, state.profile?.clanId, state.connectionStatus, state.currentClan, state.donatingClanRequestId) {
        clanMissions?.setContext(accountUserId, com.hienthai.fastowin.protocol.MissionScope.CLAN, state.profile?.clanId,
            view = if (clanMissionsOpen) "open" else "closed", sessionEpoch = missionSessionEpoch)
        if (clanMissionsOpen) clanMissions?.refresh()
    }
    DisposableEffect(personalMissions, clanMissions) {
        onDispose { personalMissions?.close(); clanMissions?.close() }
    }

    var showTutorial by rememberSaveable { mutableStateOf(!appPreferences.hasCompletedTutorial) }
    var savedPracticeRoute by rememberSaveable { mutableStateOf<String?>(null) }
    val practiceChallenge = savedPracticeRoute?.let(::parsePracticeChallenge)
    val practiceMode = practiceChallenge?.mode
    var challengeLinkError by rememberSaveable { mutableStateOf<String?>(null) }
    var shopInitialTab by rememberSaveable { mutableStateOf(ShopTab.GEMS) }
    val localization = LocalLocalization.current
    val routeRequests = remember(navigationBridge) { AppRouteRequests() }
    var requestedAppRoute by remember(navigationBridge) {
        mutableStateOf(
            navigationBridge.currentRoute?.let(::normalizeAppRoute)?.takeUnless { it == "/" }
                ?.let(routeRequests::request)
        )
    }
    fun navigateToAppRoute(route: String, navigate: () -> Unit) {
        routeRequests.supersede()
        requestedAppRoute = null
        navigateToRoute(navigationBridge, route, navigate)
    }
    var webUpdateAvailable by remember(updateBridge) {
        mutableStateOf(updateBridge.updateAvailable)
    }
    var installStatus by remember(installBridge) { mutableStateOf(installBridge.status) }
    var pushStatus by remember(pushBridge) { mutableStateOf(pushBridge.status) }
    var pendingPushToken by remember(pushBridge) { mutableStateOf<String?>(null) }
    var continueOffline by rememberSaveable { mutableStateOf(false) }
    val screenStateHolder = rememberSaveableStateHolder()
    val activePracticeStateKey = practiceChallenge?.code?.let { code -> "practice:$code" }
    val clearPracticeSession = {
        activePracticeStateKey?.let(screenStateHolder::removeState)
        savedPracticeRoute = null
    }
    val closeLocalScreens = {
        accountPage = null
        showClanRace = false
        showCardEvent = false
        showLuckyWheel = false
        selectedAnnouncementId = null
        showAnnouncementUpdate = false
        showRewardEvents = false
        selectedRewardEventId = null
        rewardEventController.reset()
        showPracticeLauncher = false
        showPracticeModePicker = false
        showSettings = false
        showSeasonHistory = false
        showGiftMailbox = false
        mailboxController?.reset()
        showTutorial = false
        profileSection = null
        homeSectionOpenedFromHome = false
        checkInDetailMonth = null
        clearPracticeSession()
        controller.closeNotifications()
        controller.closeFriendProfile()
        controller.closeProfile()
        controller.closeLeaderboard()
        controller.closeFriends()
        controller.closeTournament()
        controller.closeShop()
        controller.closeClan()
    }
    val openShopTab: (ShopTab) -> Unit = { tab ->
        val fromProfile = state.isProfileOpen
        navigateToAppRoute("/shop") {
            shopInitialTab = tab
            closeLocalScreens()
            shopOpenedFromProfile = fromProfile
            controller.openHome()
            controller.openShop()
        }
    }
    
    LaunchedEffect(fcmToken, pendingPushToken, state.connectionStatus) {
        if (state.connectionStatus == com.hienthai.fastowin.state.ConnectionStatus.CONNECTED) {
            val token = pendingPushToken ?: fcmToken
            if (token != null) controller.sendFcmToken(token)
        }
    }

    DisposableEffect(navigationBridge) {
        val stopObserving = navigationBridge.observe { route ->
            requestedAppRoute = routeRequests.request(normalizeAppRoute(route))
        }
        onDispose { stopObserving() }
    }

    DisposableEffect(updateBridge) {
        val stopObserving = updateBridge.observe { webUpdateAvailable = true }
        onDispose { stopObserving() }
    }

    DisposableEffect(installBridge) {
        val stopObserving = installBridge.observe { installStatus = it }
        onDispose { stopObserving() }
    }

    DisposableEffect(pushBridge) {
        val stopObserving = pushBridge.observe(
            onStatusChanged = { pushStatus = it },
            onTokenChanged = { pendingPushToken = it }
        )
        onDispose { stopObserving() }
    }

    LaunchedEffect(serviceReachable) {
        if (serviceReachable != false) continueOffline = false
    }

    // A reconnected socket proves the server is reachable again: re-check status right away so
    // online actions unlock together with the "back online" notice, not one poll later.
    var socketWasDown by remember { mutableStateOf(false) }
    LaunchedEffect(state.connectionStatus) {
        if (state.connectionStatus != com.hienthai.fastowin.state.ConnectionStatus.CONNECTED) socketWasDown = true
        else if (socketWasDown) { socketWasDown = false; onRetryService() }
    }

    // After any outage, refresh what failed while offline instead of leaving stale error copy.
    var refreshAfterReconnect by remember { mutableStateOf(false) }
    val sessionUsable = state.connectionStatus == com.hienthai.fastowin.state.ConnectionStatus.CONNECTED &&
        state.isSessionRestored && serviceReachable != false
    LaunchedEffect(controller, homeSection, sessionUsable) {
        if (homeSection != null && sessionUsable && state.profile == null && !state.isProfileLoading) {
            controller.refreshProfile()
        }
    }
    LaunchedEffect(sessionUsable) {
        if (!sessionUsable) { refreshAfterReconnect = true; return@LaunchedEffect }
        if (!refreshAfterReconnect) return@LaunchedEffect
        refreshAfterReconnect = false
        if (controller.uiState.value.serviceRecoveryAvailable) controller.retryServiceReads()
        if (rewardEventController.state.value.load == com.hienthai.fastowin.state.RewardEventLoad.ERROR) {
            rewardEventScope.launch { rewardEventController.refresh() }
        }
    }

    LaunchedEffect(pendingRoomLink?.roomId, controller) {
        pendingRoomLink?.let { link ->
            controller.openRoomLink(link.roomId)
            onRoomLinkConsumed(link.roomId)
        }
    }

    LaunchedEffect(state.currentRoomId) {
        if (state.currentRoomId != null) {
            showPracticeLauncher = false
            showPracticeModePicker = false
            showSettings = false
            showSeasonHistory = false
            profileSection = null
            showTutorial = false
            clearPracticeSession()
            challengeLinkError = null
        }
    }

    LaunchedEffect(
        pendingChallenge?.code,
        state.profile?.progression?.level,
        state.currentRoomId,
        state.isMatchStarted,
        state.isGameOver,
        state.isMatchmaking,
        isGuest,
        localization.language
    ) {
        val challenge = pendingChallenge ?: return@LaunchedEffect
        if (!isGuest && state.profile == null) return@LaunchedEffect

        val playerLevel = state.profile?.progression?.level ?: 1
        challengeLinkError = when {
            state.currentRoomId != null || state.isMatchStarted || state.isGameOver || state.isMatchmaking ->
                localization.text(TextKey.FinishCurrentMatchBeforeChallenge)
            playerLevel < challenge.mode.unlockLevel ->
                localization.text(
                    TextKey.ModeUnlockLevel,
                    mapOf("mode" to localization.text(challenge.mode.titleKey), "level" to challenge.mode.unlockLevel)
                )
            else -> null
        }

        if (challengeLinkError == null) {
            controller.backToModeSelection()
            controller.openHome()
            showPracticeLauncher = false
            showPracticeModePicker = false
            showSettings = false
            showSeasonHistory = false
            showTutorial = false
            clearPracticeSession()
            savedPracticeRoute = challenge.code
        }
        onChallengeLinkConsumed(challenge.code)
    }

    DisposableEffect(controller) {
        onDispose { controller.close() }
    }

    val friendRequestPrompt = nextFriendRequestPrompt(
        incomingRequests = state.social.incomingRequests,
        deferredRequestIds = deferredFriendRequestIds.toSet()
    )?.takeIf {
        state.currentRoomId == null &&
            !state.isMatchmaking &&
            !state.isMatchStarted &&
            !state.isGameOver
    }
    val pendingSeasonReward = state.profile?.progression?.latestSeasonReward?.takeIf {
        !it.acknowledged && it.seasonNumber > 0
    }
    val pendingProgressionReward = state.progressionRewardQueue.firstOrNull()
    val canShowProgressionReward = pendingProgressionReward != null &&
        state.currentRoomId == null &&
        !state.isMatchmaking &&
        !state.isMatchStarted &&
        !state.isGameOver &&
        !showTutorial &&
        !showSettings &&
        !showSeasonHistory &&
        !showPracticeLauncher &&
        !showPracticeModePicker &&
        practiceMode == null
    val pendingRewardedAdReward = state.rewardedAdBonusResult?.takeIf {
        it.status == com.hienthai.fastowin.protocol.RewardedAdBonusStatus.GRANTED && it.grantedMatches > 0
    }
    val pendingMissionReward = state.missionRewardResult?.takeIf {
        it.claimed && (it.rewardGold > 0 || it.rewardXp > 0 || it.rewardGems > 0)
    }
    val canShowRewardedAdReward = pendingRewardedAdReward != null &&
        state.currentRoomId == null &&
        !state.isMatchmaking &&
        !state.isMatchStarted &&
        !state.isGameOver &&
        !showTutorial &&
        !showSettings &&
        !showSeasonHistory &&
        !showPracticeLauncher &&
        !showPracticeModePicker &&
        practiceMode == null
    val canShowMissionReward = pendingMissionReward != null &&
        state.currentRoomId == null && !state.isMatchmaking && !state.isMatchStarted && !state.isGameOver &&
        !showTutorial && !showSettings && !showSeasonHistory && !showPracticeLauncher &&
        !showPracticeModePicker && practiceMode == null
    val pendingClanExperienceReward = state.clanDonationResult?.takeIf {
        it.status == com.hienthai.fastowin.protocol.ClanDonationStatus.APPLIED && it.experienceGranted > 0
    }
    val pendingClanQuestReward = state.clanQuestRewardResult?.takeIf {
        it.claimed && (it.rewardGold > 0 || it.rewardXp > 0 || it.rewardGems > 0)
    }
    val pendingTournamentReward = state.tournamentRewardResult?.takeIf { it.goldGranted > 0 }
    val canShowClanExperienceReward = pendingClanExperienceReward != null &&
        state.currentRoomId == null && !state.isMatchmaking && !state.isMatchStarted && !state.isGameOver &&
        !showTutorial && !showSettings && !showSeasonHistory && !showPracticeLauncher &&
        !showPracticeModePicker && practiceMode == null
    val canShowClanQuestReward = pendingClanQuestReward != null &&
        state.currentRoomId == null && !state.isMatchmaking && !state.isMatchStarted && !state.isGameOver &&
        !showTutorial && !showSettings && !showSeasonHistory && !showPracticeLauncher &&
        !showPracticeModePicker && practiceMode == null
    val canShowTournamentReward = pendingTournamentReward != null &&
        state.currentRoomId == null && !state.isMatchmaking && !state.isMatchStarted && !state.isGameOver &&
        !showTutorial && !showSettings && !showSeasonHistory && !showPracticeLauncher &&
        !showPracticeModePicker && practiceMode == null
    val canShowWebUpdate = serviceReachable != false &&
        webUpdateAvailable &&
        state.currentRoomId == null &&
        !state.isMatchmaking &&
        !state.isMatchStarted &&
        !state.isGameOver
    val canShowSeasonSummary = pendingSeasonReward != null &&
        state.currentRoomId == null &&
        !state.isMatchmaking &&
        !showTutorial &&
        !showSettings &&
        !showSeasonHistory &&
        !showPracticeLauncher &&
        !showPracticeModePicker &&
        practiceMode == null
    // Lowest priority: only when the player is idle in the lobby with nothing else to answer.
    val canShowPushOptIn = !isGuest &&
        state.connectionStatus == com.hienthai.fastowin.state.ConnectionStatus.CONNECTED &&
        state.currentRoomId == null && !state.isMatchmaking && !state.isMatchStarted && !state.isGameOver &&
        !showTutorial && !showSettings && !showSeasonHistory && !showPracticeLauncher &&
        !showPracticeModePicker && practiceMode == null &&
        PushOptInPolicy.shouldPrompt(pushStatus, appPreferences, isSignedIn = true, nowMillis = epochMillis())
    val waitingTournamentMatch = state.waitingTournamentMatch
    var dismissedReadyPromptMatchId by remember { mutableStateOf<String?>(null) }
    val inLiveMatch = state.currentRoomId != null && !state.isGameOver
    val canShowTournamentReady = waitingTournamentMatch != null && state.player.id !in waitingTournamentMatch.readyPlayerIds &&
        waitingTournamentMatch.matchId != dismissedReadyPromptMatchId && !state.isTournamentOpen && !inLiveMatch
    val globalPrompt = selectGlobalPrompt(
        hasPlayQuotaDialog = state.showPlayQuotaExhaustedDialog,
        hasPlayFlowRejection = state.playFlowRejection != null,
        hasTournamentReady = canShowTournamentReady,
        hasPracticeModePicker = showPracticeModePicker,
        hasPracticeLauncher = showPracticeLauncher,
        hasRoomInvitation = state.roomInvitationPrompt != null,
        hasTournamentInvitation = state.tournamentInvitationPrompt != null,
        hasChallengeError = challengeLinkError != null,
        hasFriendRequest = friendRequestPrompt != null,
        canShowWebUpdate = canShowWebUpdate,
        canShowSeasonSummary = canShowSeasonSummary,
        canShowProgressionReward = canShowProgressionReward,
        canShowRewardedAdReward = canShowRewardedAdReward,
        canShowMissionReward = canShowMissionReward,
        canShowClanExperienceReward = canShowClanExperienceReward,
        canShowClanQuestReward = canShowClanQuestReward,
        canShowTournamentReward = canShowTournamentReward,
        canShowPushOptIn = canShowPushOptIn
    )
    GlobalPromptSlot(globalPrompt, GlobalPrompt.PUSH_OPT_IN) {
        val recordPushOptIn = {
            onPreferencesChange(PushOptInPolicy.recordPrompt(appPreferences, epochMillis()))
        }
        PushOptInDialog(
            onEnable = {
                recordPushOptIn()
                pushBridge.enable()
            },
            onLater = recordPushOptIn
        )
    }

    GlobalPromptSlot(globalPrompt, GlobalPrompt.PLAY_QUOTA) {
        PlayQuotaExhaustedDialog(
            quota = state.playQuota,
            rewardedAdState = rewardedAdState,
            isClaiming = state.claimingRewardedAdRequestId != null,
            onWatchAd = {
                (state.profile?.userId ?: accountUserId)?.let(rewardedAdGateway::show)
            },
            onDismiss = { rewardedAdGateway.cancel(); controller.dismissPlayQuotaDialog() },
            onBuyPlays = if (isGuest || !newCheckoutAllowed) null else ({
                rewardedAdGateway.cancel(); controller.dismissPlayQuotaDialog(); openShopTab(ShopTab.PLAYS)
            }),
            // Out of ranked plays outside a room: the same mode as a casual match costs nothing.
            onPlayCasual = if (state.currentRoomId != null) null else ({
                rewardedAdGateway.cancel(); controller.dismissPlayQuotaDialog()
                controller.startMatchmaking(state.gameMode, com.hienthai.fastowin.protocol.MatchType.CASUAL)
            })
        )
    }
    GlobalPromptSlot(globalPrompt, GlobalPrompt.TOURNAMENT_READY) {
        waitingTournamentMatch?.let { match ->
            val tournament = state.tournamentHub.activeTournament
            val opponentId = if (match.playerOneId == state.player.id) match.playerTwoId else match.playerOneId
            val openBracket = {
                dismissedReadyPromptMatchId = match.matchId
                if (state.isTournamentMatch && state.isGameOver) controller.openTournamentAfterMatch()
                else navigateToAppRoute("/tournament", controller::openTournament)
            }
            com.hienthai.fastowin.ui.screens.TournamentReadyPromptDialog(
                opponentName = tournament?.players?.firstOrNull { it.playerId == opponentId }?.displayName ?: localized(TextKey.Player),
                deadlineEpochMillis = checkNotNull(match.readyDeadlineEpochMillis),
                serverClock = state.tournamentServerClock,
                onReady = {
                    controller.readyTournamentMatch(match.matchId)
                    openBracket()
                },
                onViewBracket = openBracket,
                onDismiss = { dismissedReadyPromptMatchId = match.matchId }
            )
        }
    }
    GlobalPromptSlot(globalPrompt, GlobalPrompt.PLAY_FLOW_REJECTION) {
        state.playFlowRejection?.let { rejection ->
            PlayFlowRejectionDialog(
                code = rejection.code,
                message = rejection.message,
                onDismiss = controller::dismissPlayFlowRejection,
                onOpenTournament = {
                    controller.dismissPlayFlowRejection()
                    navigateToAppRoute("/tournament", controller::openTournament)
                }
            )
        }
    }
    GlobalPromptSlot(globalPrompt, GlobalPrompt.PRACTICE_MODE_PICKER) {
        GameModePickerDialog(
            title = localized(TextKey.ChoosePracticeMode),
            playerLevel = state.profile?.progression?.level ?: 1,
            requiresOnlineAdmission = false,
            onDismiss = { showPracticeModePicker = false },
            onSelect = { mode ->
                showPracticeModePicker = false
                val now = epochMillis()
                clearPracticeSession()
                savedPracticeRoute = createPracticeChallenge(
                    mode = mode,
                    seed = (now xor (now ushr 32)).toInt()
                ).code
            }
        )
    }
    GlobalPromptSlot(globalPrompt, GlobalPrompt.PRACTICE_LAUNCHER) {
        PracticeLauncherDialog(
            onDismiss = { showPracticeLauncher = false },
            onStartNew = {
                showPracticeLauncher = false
                showPracticeModePicker = true
            },
            onOpenChallenge = { challenge ->
                showPracticeLauncher = false
                clearPracticeSession()
                savedPracticeRoute = challenge.code
            },
            playerLevel = state.profile?.progression?.level ?: 1
        )
    }
    GlobalPromptSlot(globalPrompt, GlobalPrompt.FRIEND_REQUEST) {
        friendRequestPrompt?.let { request ->
            FriendRequestDialog(
                request = request,
                isResponding = state.isFriendsLoading,
                onAccept = { controller.respondFriendRequest(request.requestId, accept = true) },
                onDefer = {
                    if (request.requestId !in deferredFriendRequestIds) {
                        deferredFriendRequestIds = deferredFriendRequestIds + request.requestId
                    }
                },
                onDecline = { controller.respondFriendRequest(request.requestId, accept = false) }
            )
        }
    }
    GlobalPromptSlot(globalPrompt, GlobalPrompt.ROOM_INVITATION) {
        state.roomInvitationPrompt?.let { invitation ->
            RoomInvitationDialog(
                invitation = invitation,
                onRespond = { accept -> controller.respondRoomInvitation(invitation.invitationId, accept) },
                onDefer = controller::dismissRoomInvitationPrompt
            )
        }
    }
    // Thông báo nhanh dùng chung (thiết kế "Thông báo nhanh"): thay cho các dòng chữ chen trong trang.
    com.hienthai.fastowin.ui.components.A1ToastHost(
        message = state.socialNotice ?: state.tournamentNotice ?: state.clanNotice,
        onShown = controller::consumeNotice
    )
    // Thông báo của hồ sơ (đã lưu, đã nhận thưởng) hiện riêng: trường này còn dùng để đóng trang chỉnh sửa nên không xoá.
    com.hienthai.fastowin.ui.components.A1ToastHost(message = state.profileNotice, onShown = {})
    state.importantNotice?.let { notice ->
        com.hienthai.fastowin.ui.components.ImportantNoticeDialog(
            notice = notice,
            onPrimary = {
                controller.dismissImportantNotice()
                navigateToAppRoute("/clan") { controller.backToModeSelection(); controller.openClan() }
            },
            onDismiss = controller::dismissImportantNotice
        )
    }
    GlobalPromptSlot(globalPrompt, GlobalPrompt.TOURNAMENT_INVITATION) {
        state.tournamentInvitationPrompt?.let { invitation ->
            TournamentInvitationDialog(
                invitation = invitation,
                onRespond = { accept -> controller.respondTournamentInvitation(invitation.invitationId, accept) },
                onDefer = controller::dismissTournamentInvitationPrompt,
                serverClock = state.tournamentServerClock
            )
        }
    }
    GlobalPromptSlot(globalPrompt, GlobalPrompt.CHALLENGE_ERROR) {
        challengeLinkError?.takeIf { !com.hienthai.fastowin.ui.components.LocalStartupSplashVisible.current }?.let { message ->
            AlertDialog(
                onDismissRequest = { challengeLinkError = null },
                modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
                title = { Text(localized(TextKey.CannotOpenChallenge)) },
                text = { Text(message) },
                confirmButton = {
                    TextButton(onClick = { challengeLinkError = null }) { Text(localized(TextKey.Understood)) }
                }
            )
        }
    }
    GlobalPromptSlot(globalPrompt, GlobalPrompt.WEB_UPDATE) {
        val dismissUpdate = {
            webUpdateAvailable = false
            updateBridge.dismissUpdate()
        }
        UpdateAvailableDialog(
            onUpdate = {
                webUpdateAvailable = false
                updateBridge.applyUpdate()
            },
            onDismiss = dismissUpdate
        )
    }
    GlobalPromptSlot(globalPrompt, GlobalPrompt.SEASON_SUMMARY) {
        pendingSeasonReward?.let { receipt ->
            SeasonRewardSummaryDialog(
                receipt = receipt,
                onAcknowledge = {
                    controller.acknowledgeSeasonReward(receipt.seasonNumber)
                }
            )
        }
    }
    GlobalPromptSlot(globalPrompt, GlobalPrompt.PROGRESSION_REWARD) {
        pendingProgressionReward?.let { notification ->
            ProgressionUnlockDialog(
                notification = notification,
                onDismiss = controller::dismissProgressionReward
            )
        }
    }
    GlobalPromptSlot(globalPrompt, GlobalPrompt.REWARDED_AD_REWARD) {
        pendingRewardedAdReward?.let { result ->
            RewardReceiptDialog(
                reward = RewardReceiptAmounts(plays = result.grantedMatches.toLong()),
                onDismiss = { controller.clearRewardedAdBonusResult(result.requestId) }
            )
        }
    }
    GlobalPromptSlot(globalPrompt, GlobalPrompt.MISSION_REWARD) {
        pendingMissionReward?.let { result ->
            RewardReceiptDialog(
                reward = RewardReceiptAmounts(
                    gold = result.rewardGold.toLong(),
                    xp = result.rewardXp.toLong(),
                    gems = result.rewardGems.toLong()
                ),
                onDismiss = { controller.clearMissionRewardResult(result.missionCode) }
            )
        }
    }
    GlobalPromptSlot(globalPrompt, GlobalPrompt.CLAN_EXPERIENCE_REWARD) {
        pendingClanExperienceReward?.let { result ->
            RewardReceiptDialog(
                reward = RewardReceiptAmounts(xp = result.experienceGranted.toLong()),
                subtitle = localized(TextKey.DonationApplied, "xp" to result.experienceGranted),
                xpLabel = "${localized(TextKey.Clan)} XP",
                onDismiss = { controller.clearClanDonationResult(result.requestId) }
            )
        }
    }
    GlobalPromptSlot(globalPrompt, GlobalPrompt.CLAN_QUEST_REWARD) {
        pendingClanQuestReward?.let { result ->
            RewardReceiptDialog(
                reward = RewardReceiptAmounts(
                    gold = result.rewardGold.toLong(),
                    xp = result.rewardXp.toLong(),
                    gems = result.rewardGems.toLong()
                ),
                onDismiss = { controller.clearClanQuestRewardResult(result.requestId) }
            )
        }
    }
    GlobalPromptSlot(globalPrompt, GlobalPrompt.TOURNAMENT_REWARD) {
        pendingTournamentReward?.let { result ->
            val rewardedTournament = state.tournamentHub.activeTournament?.takeIf { it.tournamentId == result.tournamentId }
                ?: state.tournamentHub.recentTournaments.firstOrNull { it.tournamentId == result.tournamentId }
            if (result.type == com.hienthai.fastowin.protocol.TournamentRewardType.PRIZE) {
                // Thiết kế "Kết quả giải": màn VÔ ĐỊCH toàn màn hình thay cho popup nhận thưởng chung.
                com.hienthai.fastowin.ui.screens.TournamentChampionScreen(
                    tournamentName = rewardedTournament?.name ?: localized(TextKey.HomeTournament),
                    rank = 1,
                    maxPlayers = rewardedTournament?.maxPlayers ?: 4,
                    prize = result.goldGranted.toLong(),
                    onClaim = { controller.clearTournamentRewardResult(result.requestId) }
                )
                return@let
            }
            val title = localized(
                if (result.type == com.hienthai.fastowin.protocol.TournamentRewardType.PRIZE) {
                    TextKey.TournamentPrizeReceived
                } else {
                    TextKey.TournamentEntryRefundReceived
                }
            )
            RewardReceiptDialog(
                reward = RewardReceiptAmounts(gold = result.goldGranted.toLong()),
                title = title,
                onDismiss = { controller.clearTournamentRewardResult(result.requestId) }
            )
        }
    }

    val showTopLevelNavigation = state.lobbyStage == com.hienthai.fastowin.state.LobbyStage.SELECT_MODE
    val openHome = {
        navigateToAppRoute("/") {
            profileSection = null
            showSeasonHistory = false
            controller.openHome()
        }
    }
    val openLeaderboardTab = {
        navigateToAppRoute("/leaderboard") {
            profileSection = null
            showSeasonHistory = false
            controller.backToModeSelection()
            controller.openLeaderboard()
        }
    }
    val openRoomsTab = {
        navigateToAppRoute("/rooms") {
            profileSection = null
            showSeasonHistory = false
            controller.openRoomBrowser(state.profile?.displayName ?: state.player.name)
        }
    }
    val openFriendsTab = {
        if (isGuest) onUpgradeGuest() else {
            val fromProfile = state.isProfileOpen
            navigateToAppRoute("/friends") {
                profileSection = null
                showSeasonHistory = false
                accountPage = null
                friendsOpenedFromProfile = fromProfile
                controller.openFriends()
            }
        }
    }
    val openAccountTab = {
        if (isGuest) onUpgradeGuest() else {
            navigateToAppRoute("/account") {
                profileSection = null
                showSeasonHistory = false
                accountPage = null
                controller.backToModeSelection()
                controller.openProfile()
            }
        }
    }
    val openClanTab = {
        if (isGuest) onUpgradeGuest() else {
            navigateToAppRoute("/clan") {
                profileSection = null
                showSeasonHistory = false
                controller.backToModeSelection()
                controller.openClan()
            }
        }
    }
    val openNotifications = {
        navigateToAppRoute("/notifications", controller::openNotifications)
    }
    val notificationInboxRequested by AppDeepLinkRouter.notificationInboxRequested.collectAsState()
    val canOpenPushInbox = !isGuest && serviceReachable != false &&
        state.canOpenPushInbox && practiceMode == null
    LaunchedEffect(notificationInboxRequested, canOpenPushInbox) {
        if (notificationInboxRequested && canOpenPushInbox && AppDeepLinkRouter.consumeNotificationInboxRequest()) {
            closeLocalScreens()
            openNotifications()
        }
    }
    val cardEventRequested by AppDeepLinkRouter.cardEventRequested.collectAsState()
    LaunchedEffect(cardEventRequested, canOpenPushInbox) {
        if (cardEventRequested && canOpenPushInbox && AppDeepLinkRouter.consumeCardEventRequest()) {
            navigateToAppRoute("/card-event") { closeLocalScreens(); controller.openHome(); showCardEvent = true }
        }
    }
    // An invite link opens Friends once the account is signed in (the code itself waits in the controller).
    val referralFriendsRequested by com.hienthai.fastowin.platform.ReferralDeepLinkRouter.friendsRequested.collectAsState()
    LaunchedEffect(referralFriendsRequested, canOpenPushInbox, referralController) {
        if (referralFriendsRequested && canOpenPushInbox && referralController != null &&
            com.hienthai.fastowin.platform.ReferralDeepLinkRouter.consumeFriendsRequest()
        ) {
            closeLocalScreens()
            openFriendsTab()
        }
    }
    val openGiftMailbox = {
        // Mở từ tab Tôi thì giữ tab Tôi bên dưới, để nút quay lại trở về Tôi thay vì Trang chủ.
        val fromProfile = state.isProfileOpen
        navigateToAppRoute("/gifts") {
            closeLocalScreens()
            controller.openHome()
            giftOpenedFromProfile = fromProfile
            showGiftMailbox = true
        }
    }
    val openAnnouncement: (String) -> Unit = { id ->
        if (!state.isMatchStarted && !state.isGameOver && !state.isMatchmaking && isAnnouncementUuid(id)) {
            navigateToAppRoute("/announcements/$id") {
                closeLocalScreens()
                controller.openHome()
                selectedAnnouncementId = id
            }
        }
    }
    val openRewardEvents = {
        navigateToAppRoute("/events") {
            closeLocalScreens()
            controller.openHome()
            showRewardEvents = true
        }
    }
    val openRewardEvent: (String) -> Unit = { id ->
        if (!state.isMatchStarted) navigateToAppRoute("/events/$id") {
            if (state.currentRoomId != null) controller.leaveRoom()
            controller.closeMatchDetail()
            closeLocalScreens()
            controller.openHome()
            showRewardEvents = true
            selectedRewardEventId = id
        }
    }
    val announcementNavigation = object : AnnouncementNavigation {
        override fun event(id: String) = openRewardEvent(id)
        override fun mailbox() = openGiftMailbox()
        override fun update() {
            navigateToAppRoute("/announcements/update") {
                closeLocalScreens(); controller.openHome(); showAnnouncementUpdate = true
            }
        }
        override fun correction(id: String) = openAnnouncement(id)
    }
    val currentAnnouncementNavigation by rememberUpdatedState(announcementNavigation)
    val announcementController = remember(serverUrl, accountUserId, isGuest, announcementToken, language, authRequestConfigurator) {
        if (isGuest || accountUserId == null || accessTokenProvider == null) null else AnnouncementController(
            AnnouncementApiClient(serverUrl, { force -> currentAnnouncementTokenProvider?.invoke(force) }, authRequestConfigurator),
            navigation = object : AnnouncementNavigation {
                override fun event(id: String) = currentAnnouncementNavigation.event(id)
                override fun mailbox() = currentAnnouncementNavigation.mailbox()
                override fun update() = currentAnnouncementNavigation.update()
                override fun correction(id: String) = currentAnnouncementNavigation.correction(id)
            }, updateBridge = updateBridge
        )
    }
    val announcementState by (announcementController?.state?.collectAsState() ?: remember { mutableStateOf(AnnouncementState()) })
    DisposableEffect(announcementController) { onDispose { announcementController?.close() } }
    val openSettingsTab = {
        navigateToAppRoute("/settings") { showSettings = true }
    }
    val openTutorial = {
        navigateToAppRoute("/tutorial") { showTutorial = true }
    }
    val openTournament = {
        navigateToAppRoute("/tournament", controller::openTournament)
    }
    val openShop = {
        navigateToAppRoute("/shop", controller::openShop)
    }
    val openPractice = {
        navigateToAppRoute("/practice") { showPracticeLauncher = true }
    }
    /** Tab Luyện tập của màn Chọn chế độ: vào thẳng ván luyện tập với chế độ đã chọn (thiết kế A1). */
    val startPracticeMode: (com.hienthai.fastowin.navigation.GameMode) -> Unit = { mode ->
        val now = epochMillis()
        clearPracticeSession()
        savedPracticeRoute = createPracticeChallenge(mode = mode, seed = (now xor (now ushr 32)).toInt()).code
    }
    val openSeasonHistory = {
        navigateToAppRoute("/season-history") { showSeasonHistory = true }
    }
    val openFriendProfile: (String) -> Unit = { userId ->
        navigateToAppRoute("/friends/$userId") {
            controller.openFriendProfile(userId)
        }
    }
    fun openHomeProfileSection(section: ProfileSection, openedFromHome: Boolean = false, checkInMonth: String? = null) {
        closeLocalScreens()
        controller.openHome()
        profileSectionExternal = false
        profileSection = section
        homeSectionOpenedFromHome = openedFromHome
        checkInDetailMonth = checkInMonth
    }
    val openMissions = {
        if (isGuest) onUpgradeGuest() else {
            navigateToAppRoute(checkNotNull(homeProfileSectionRoute(ProfileSection.MISSIONS))) {
                openHomeProfileSection(ProfileSection.MISSIONS, openedFromHome = true)
            }
        }
    }
    val openCheckInDetails: (String) -> Unit = { month ->
        navigateToAppRoute("/check-in/$month") {
            openHomeProfileSection(ProfileSection.DAILY_CHECK_IN, openedFromHome = true, checkInMonth = month)
        }
    }
    val backFromHomeSection = {
        if (!homeSectionOpenedFromHome || !navigationBridge.goBack()) {
            routeRequests.supersede()
            requestedAppRoute = null
            navigationBridge.replace("/")
            profileSection = null
            homeSectionOpenedFromHome = false
            checkInDetailMonth = null
            controller.openHome()
        }
    }
    val openOwnProfileSection: (ProfileSection) -> Unit = { section ->
        navigateToAppRoute("/account/${profileSectionRoute(section)}") {
            profileSectionExternal = false
            profileSection = section
            if (section == ProfileSection.WALLET) controller.refreshWalletHistory()
        }
    }
    val openExternalProfileSection: (ProfileSection) -> Unit = { section ->
        if (isExternalProfileSection(section)) {
            val userId = state.viewedFriendUserId.orEmpty()
            navigateToAppRoute("/friends/$userId/${profileSectionRoute(section)}") {
                profileSectionExternal = true
                profileSection = section
            }
        }
    }
    val navigateBack: (() -> Unit) -> Unit = { fallback ->
        if (!navigationBridge.goBack()) fallback()
    }
    val resultNavigation = ResultNavigationActions(
        leaveRoom = controller::leaveRoom,
        openTournament = controller::openTournamentAfterMatch,
        navigateBack = navigateBack,
        isTournamentMatch = state.isTournamentMatch
    )
    val finishTutorial = {
        routeRequests.supersede()
        requestedAppRoute = null
        onPreferencesChange(appPreferences.copy(hasCompletedTutorial = true))
        showTutorial = false
        navigationBridge.replace("/")
    }

    LaunchedEffect(
        requestedAppRoute,
        state.profile,
        state.isProfileLoading,
        state.friendProfile,
        state.isFriendProfileLoading,
        state.social.friends,
        state.isFriendsOpen,
        state.isFriendsLoading,
        state.currentRoomId,
        state.isMatchStarted,
        state.isGameOver
    ) {
        val requested = requestedAppRoute ?: return@LaunchedEffect
        if (!routeRequests.isCurrent(requested)) return@LaunchedEffect
        val route = requested.route
        val requestedCheckInMonth = route.removePrefix("/check-in/")
            .takeIf { route.startsWith("/check-in/") && checkInRouteMonth.matches(it) }
        val requestedHomeSection = if (requestedCheckInMonth != null) ProfileSection.DAILY_CHECK_IN
            else profileSectionFromRoute(route.removePrefix("/"))?.takeIf { homeProfileSectionRoute(it) != null }
        fun finishRequest(): Boolean {
            if (!routeRequests.clear(requested)) return false
            requestedAppRoute = null
            return true
        }
        fun redirectRequest(route: String, publish: (String) -> Unit = navigationBridge::replace) {
            if (!routeRequests.isCurrent(requested)) return
            requestedAppRoute = routeRequests.request(route)
            publish(route)
        }
        // Browser history already owns this destination. Apply UI state without
        // publishing another entry through the tap-action navigation helpers.
        fun openRequestedAccount() {
            if (isGuest) onUpgradeGuest() else {
                profileSection = null
                showSeasonHistory = false
                controller.backToModeSelection()
                controller.openProfile()
            }
        }
        fun openRequestedFriends() {
            if (isGuest) onUpgradeGuest() else {
                profileSection = null
                showSeasonHistory = false
                controller.openFriends()
            }
        }
        if (route != "/clan/race") showClanRace = false
        if (route != "/card-event") showCardEvent = false
        if (route != "/lucky-wheel") showLuckyWheel = false
        if (route != "/events" && !route.startsWith("/events/")) {
            showRewardEvents = false
            selectedRewardEventId = null
            rewardEventController.reset()
        }
        if (route != "/gifts" && showGiftMailbox) {
            showGiftMailbox = false
            mailboxController?.reset()
        }
        if (!route.startsWith("/announcements/")) selectedAnnouncementId = null
        if (route != "/announcements/update") showAnnouncementUpdate = false
        val activeRoomRoute = state.currentRoomId?.let { "/room/$it" }

        if (state.isMatchStarted && !state.isGameOver && route != activeRoomRoute) {
            if (activeRoomRoute != null) redirectRequest(activeRoomRoute, navigationBridge::publish)
            else finishRequest()
            return@LaunchedEffect
        }

        if (state.currentRoomId != null && route != activeRoomRoute) {
            if (state.isTournamentMatch && state.isGameOver && route == "/tournament") {
                controller.openTournamentAfterMatch()
            } else {
                controller.leaveRoom()
            }
        }

        when {
            route == "/events" || route.startsWith("/events/") -> {
                closeLocalScreens()
                controller.openHome()
                showRewardEvents = true
                selectedRewardEventId = route.removePrefix("/events").removePrefix("/").takeIf { it.isNotBlank() }
            }
            route == "/" -> {
                closeLocalScreens()
                controller.backToModeSelection()
                controller.openHome()
            }
            route == "/rooms" -> {
                closeLocalScreens()
                controller.openRoomBrowser(state.profile?.displayName ?: state.player.name)
            }
            route == "/leaderboard" -> {
                closeLocalScreens()
                controller.backToModeSelection()
                controller.openLeaderboard()
            }
            route == "/clan" -> {
                closeLocalScreens()
                if (isGuest) onUpgradeGuest() else {
                    controller.backToModeSelection()
                    controller.openClan()
                }
            }
            route == "/card-event" -> {
                closeLocalScreens()
                controller.backToModeSelection()
                controller.openHome()
                showCardEvent = true
            }
            route == "/lucky-wheel" -> {
                closeLocalScreens()
                controller.backToModeSelection()
                controller.openHome()
                showLuckyWheel = true
            }
            route == "/clan/race" -> {
                closeLocalScreens()
                controller.openClan()
                showClanRace = true
            }
            route.startsWith("/clan/") -> {
                closeLocalScreens()
                controller.backToModeSelection()
                controller.openClan(route.substringAfter("/clan/"))
            }
            route == "/account" -> {
                closeLocalScreens()
                accountPage = null
                openRequestedAccount()
            }
            route == "/account/$ACCOUNT_PAGE_DEVICES" || route == "/account/$ACCOUNT_PAGE_SECURITY" -> {
                closeLocalScreens()
                if (isGuest) onUpgradeGuest() else {
                    if (!state.isProfileOpen) openRequestedAccount()
                    accountPage = route.substringAfter("/account/")
                }
            }
            requestedHomeSection != null -> {
                val canonicalRoute = checkNotNull(homeProfileSectionRoute(requestedHomeSection)) +
                    requestedCheckInMonth?.let { "/$it" }.orEmpty()
                when {
                    isGuest -> redirectRequest("/")
                    route != canonicalRoute -> redirectRequest(canonicalRoute)
                    else -> openHomeProfileSection(
                        requestedHomeSection,
                        openedFromHome = homeSection == requestedHomeSection && homeSectionOpenedFromHome,
                        checkInMonth = requestedCheckInMonth
                    )
                }
            }
            route.startsWith("/account/") -> {
                val section = profileSectionFromRoute(route.substringAfter("/account/"))
                val homeSectionRoute = section?.let(::homeProfileSectionRoute)
                if (homeSectionRoute != null) {
                    redirectRequest(homeSectionRoute)
                    return@LaunchedEffect
                }
                if (section != null && route != "/account/${profileSectionRoute(section)}") {
                    redirectRequest("/account/${profileSectionRoute(section)}")
                    return@LaunchedEffect
                }
                if (section == null) {
                    openRequestedAccount()
                    redirectRequest("/account")
                } else if (state.profile == null) {
                    if (state.isProfileOpen && !state.isProfileLoading) {
                        redirectRequest("/account")
                        return@LaunchedEffect
                    }
                    openRequestedAccount()
                    return@LaunchedEffect
                } else {
                    showSettings = false
                    profileSectionExternal = false
                    profileSection = section
                    if (section == ProfileSection.WALLET) controller.refreshWalletHistory()
                }
            }
            route == "/friends" -> {
                closeLocalScreens()
                openRequestedFriends()
            }
            // Web "play" button on fasttowin.xyz/invite/CODE: keep the code, then show Friends.
            route.startsWith("/join/") -> {
                com.hienthai.fastowin.platform.ReferralDeepLinkRouter.openUri(
                    com.hienthai.fastowin.protocol.REFERRAL_APP_LINK_PREFIX + route.substringAfter("/join/").substringBefore('/'))
                closeLocalScreens()
                redirectRequest("/friends")
            }
            route.startsWith("/friends/") -> {
                val friendPath = route.substringAfter("/friends/")
                val friendId = friendPath.substringBefore('/')
                val section = friendPath.substringAfter('/', missingDelimiterValue = "")
                    .takeIf(String::isNotBlank)
                    ?.let(::profileSectionFromRoute)
                    ?.takeIf(::isExternalProfileSection)
                val canonicalRoute = "/friends/$friendId" +
                    (section?.let { "/${profileSectionRoute(it)}" } ?: "")
                if (route != canonicalRoute) {
                    redirectRequest(canonicalRoute)
                    return@LaunchedEffect
                }
                val friend = state.social.friends.firstOrNull { it.userId == friendId }
                if (friend == null) {
                    if (state.isFriendsOpen && !state.isFriendsLoading) {
                        redirectRequest("/friends")
                        return@LaunchedEffect
                    }
                    openRequestedFriends()
                    return@LaunchedEffect
                }
                showSettings = false
                showSeasonHistory = false
                clearPracticeSession()
                if (!state.isFriendProfileOpen || state.viewedFriendUserId != friend.userId) {
                    profileSection = null
                    controller.openFriendProfile(friend.userId)
                    return@LaunchedEffect
                }
                if (section != null) {
                    if (state.friendProfile == null) {
                        if (!state.isFriendProfileLoading) {
                            redirectRequest("/friends/$friendId")
                        }
                        return@LaunchedEffect
                    }
                    profileSectionExternal = true
                    profileSection = section
                } else {
                    profileSection = null
                }
            }
            route == "/notifications" -> {
                showSettings = false
                profileSection = null
                controller.openNotifications()
            }
            route == "/announcements/update" && !isGuest -> {
                closeLocalScreens(); controller.openHome(); showAnnouncementUpdate = true
            }
            route.startsWith("/announcements/") && !isGuest && isAnnouncementUuid(route.removePrefix("/announcements/")) -> {
                val id = route.removePrefix("/announcements/")
                closeLocalScreens(); controller.openHome(); selectedAnnouncementId = id
            }
            route == "/gifts" -> {
                if (!showGiftMailbox) {
                    closeLocalScreens()
                    controller.openHome()
                    showGiftMailbox = true
                }
            }
            route == "/settings" -> {
                controller.closeNotifications()
                profileSection = null
                showSettings = true
            }
            route == "/tutorial" -> {
                showSettings = false
                profileSection = null
                showTutorial = true
            }
            route == "/shop" -> {
                closeLocalScreens()
                controller.openHome()
                shopInitialTab = ShopTab.GEMS
                controller.openShop()
            }
            route == "/tournament" -> {
                closeLocalScreens()
                controller.openHome()
                controller.openTournament()
            }
            route == "/season-history" -> {
                closeLocalScreens()
                controller.openLeaderboard()
                showSeasonHistory = true
            }
            route == "/practice" -> {
                closeLocalScreens()
                controller.backToModeSelection()
                controller.openHome()
                showPracticeLauncher = true
            }
            route.startsWith("/challenge/") -> {
                val code = route.substringAfter("/challenge/")
                val challenge = parsePracticeChallenge(code)
                if (challenge == null) {
                    closeLocalScreens()
                    controller.openHome()
                    redirectRequest("/")
                } else {
                    closeLocalScreens()
                    controller.backToModeSelection()
                    controller.openHome()
                    savedPracticeRoute = challenge.code
                    if (route != "/challenge/${challenge.code}") redirectRequest("/challenge/${challenge.code}")
                }
            }
            route.startsWith("/room/") -> {
                val roomId = route.substringAfter("/room/").substringBefore('/')
                closeLocalScreens()
                val validRoomId = parseRoomDeepLink("fasttowin://room/$roomId")?.roomId
                if (validRoomId != null && route != "/room/$validRoomId") {
                    redirectRequest("/room/$validRoomId")
                    return@LaunchedEffect
                }
                if (validRoomId != null && state.currentRoomId != validRoomId) {
                    controller.openRoomLink(validRoomId)
                } else if (validRoomId == null) {
                    controller.openRoomBrowser(state.profile?.displayName ?: state.player.name)
                    redirectRequest("/rooms")
                }
            }
            else -> {
                closeLocalScreens()
                controller.backToModeSelection()
                controller.openHome()
                redirectRequest("/")
            }
        }
        // Acknowledge only after appRoute reflects the requested destination.
    }

    val screenStateKey = when {
        raceOpen -> "clan_race"
        cardEventOpen -> "card_event"
        luckyWheelOpen -> "lucky_wheel"
        selectedAnnouncementId != null && !state.isMatchStarted -> "announcement:$selectedAnnouncementId"
        showAnnouncementUpdate && !state.isMatchStarted -> "announcement_update"
        showRewardEvents && !state.isMatchStarted && !state.isGameOver -> "reward_events"
        showGiftMailbox -> "gifts"
        state.isNotificationsOpen -> "notifications"
        showTutorial -> "tutorial"
        showSettings -> "settings"
        state.isFriendProfileOpen && profileSection == null ->
            "friend_profile:${state.friendProfile?.userId.orEmpty()}"
        profileSection != null ->
            "profile_section:${if (profileSectionExternal) state.friendProfile?.userId.orEmpty() else "self"}:${profileSection?.name}"
        state.isTournamentOpen -> "tournament"
        showSeasonHistory -> "season_history"
        state.isFriendsOpen -> "friends"
        state.isLeaderboardOpen -> "leaderboard"
        state.isProfileOpen -> "profile"
        state.isShopOpen -> "shop"
        state.isClanOpen -> "clan"
        state.isGameOver -> "result"
        state.isMatchStarted -> "game"
        activePracticeStateKey != null -> activePracticeStateKey
        else -> "lobby"
    }
    val presenceClanId = state.currentClan?.id?.takeIf { it == state.profile?.clanId }
    LaunchedEffect(controller, screenStateKey, presenceClanId, state.connectionStatus) {
        if (screenStateKey == "friends" || (screenStateKey == "clan" && presenceClanId != null)) {
            controller.refreshVisiblePresence(presenceClanId.takeIf { screenStateKey == "clan" })
        }
    }
    // The account/controller owns the draft even while OfflineScreen replaces the profile.
    val profileEditor = rememberProfileEditorState(controller, state.profileNotice, screenStateKey == "profile")
    val appRoute = when {
        raceOpen -> "/clan/race"
        cardEventOpen -> "/card-event"
        luckyWheelOpen -> "/lucky-wheel"
        selectedAnnouncementId != null && !state.isMatchStarted -> "/announcements/$selectedAnnouncementId"
        showAnnouncementUpdate && !state.isMatchStarted -> "/announcements/update"
        showRewardEvents && !state.isMatchStarted && !state.isGameOver -> selectedRewardEventId?.let { "/events/$it" } ?: "/events"
        showGiftMailbox -> "/gifts"
        state.isNotificationsOpen -> "/notifications"
        showTutorial -> "/tutorial"
        showSettings -> "/settings"
        homeSection != null -> checkNotNull(homeProfileSectionRoute(homeSection)) +
            checkInDetailMonth?.takeIf { homeSection == ProfileSection.DAILY_CHECK_IN }?.let { "/$it" }.orEmpty()
        profileSection != null && !profileSectionExternal ->
            "/account/${profileSectionRoute(checkNotNull(profileSection))}"
        profileSection != null && profileSectionExternal ->
            "/friends/${state.viewedFriendUserId.orEmpty()}/${profileSectionRoute(checkNotNull(profileSection))}"
        state.isFriendProfileOpen -> "/friends/${state.viewedFriendUserId.orEmpty()}"
        state.isTournamentOpen -> "/tournament"
        showSeasonHistory -> "/season-history"
        state.isFriendsOpen -> "/friends"
        state.isLeaderboardOpen -> "/leaderboard"
        state.isProfileOpen && accountPage != null -> "/account/$accountPage"
        state.isProfileOpen -> "/account"
        state.isShopOpen -> "/shop"
        state.isClanOpen -> state.viewedLeaderboardClanId?.let { "/clan/$it" } ?: "/clan"
        state.currentRoomId != null -> "/room/${state.currentRoomId}"
        state.pendingRoomLinkId != null -> "/room/${state.pendingRoomLinkId}"
        practiceChallenge != null -> "/challenge/${practiceChallenge.code}"
        showPracticeLauncher || showPracticeModePicker -> "/practice"
        state.lobbyStage == com.hienthai.fastowin.state.LobbyStage.ROOM_BROWSER -> "/rooms"
        else -> "/"
    }
    val cardEventBinding = cardEventController?.let { events ->
        com.hienthai.fastowin.ui.components.CardEventBinding(
            state = cardEventState,
            imageUrl = events::imageUrl,
            onOpen = { navigateToAppRoute("/card-event") { closeLocalScreens(); controller.openHome(); showCardEvent = true } }
        )
    }
    // The home banner and the event screen read fresh progress; other screens keep the last copy.
    val cardEventRefreshView = appRoute == "/" || appRoute == "/card-event"
    val luckyWheelBinding = luckyWheelController?.let {
        com.hienthai.fastowin.ui.screens.LuckyWheelBinding(
            available = luckyWheelState.available,
            hasWaitingSpin = luckyWheelState.hasWaitingSpin,
            onOpen = { navigateToAppRoute("/lucky-wheel") { closeLocalScreens(); controller.openHome(); showLuckyWheel = true } }
        )
    }
    val luckyWheelRefreshView = appRoute == "/" || appRoute == "/lucky-wheel"
    LaunchedEffect(luckyWheelController, luckyWheelRefreshView, missionSessionEpoch, state.connectionStatus) {
        if (luckyWheelRefreshView) luckyWheelController?.refresh()
    }
    LaunchedEffect(cardEventController, cardEventRefreshView, missionSessionEpoch, state.connectionStatus) {
        if (cardEventRefreshView) cardEventController?.refresh()
    }
    val personalMissionView = if (sessionUsable && (appRoute == "/" || appRoute == "/missions")) "open" else "closed"
    androidx.compose.runtime.SideEffect {
        personalMissions?.setContext(accountUserId, com.hienthai.fastowin.protocol.MissionScope.PERSONAL,
            view = personalMissionView, sessionEpoch = missionSessionEpoch)
    }
    LaunchedEffect(personalMissions, personalMissionView, appRoute, missionSessionEpoch, state.profile?.progression) {
        val missions = personalMissions ?: return@LaunchedEffect
        if (personalMissionView == "closed") return@LaunchedEffect
        missions.refresh()
        while (appRoute == "/") {
            delay(60_000)
            missions.refresh()
        }
    }
    // One tiny first-page request discovers gifts across the whole mailbox. Reconnect and
    // returning Home refresh immediately; the timer also catches new gifts and expiry.
    LaunchedEffect(mailboxController, state.connectionStatus, appRoute == "/") {
        val mailbox = mailboxController ?: return@LaunchedEffect
        if (state.connectionStatus == com.hienthai.fastowin.state.ConnectionStatus.CONNECTED) {
            while (true) {
                mailbox.refreshAvailableCount()
                delay(60_000)
            }
        }
    }
    val rewardEventView = com.hienthai.fastowin.state.rewardEventViewForRoute(appRoute, state)
    val announcementView = when {
        state.isMatchStarted || state.isGameOver || state.isMatchmaking -> AnnouncementView.INACTIVE
        selectedAnnouncementId != null -> AnnouncementView.DETAIL
        showAnnouncementUpdate -> AnnouncementView.UPDATE
        state.isNotificationsOpen -> AnnouncementView.INBOX
        showSettings -> AnnouncementView.SETTINGS
        appRoute == "/" -> AnnouncementView.HOME
        else -> AnnouncementView.INACTIVE
    }
    LaunchedEffect(announcementController, announcementView, language, announcementToken, selectedAnnouncementId) {
        val announcements = announcementController ?: return@LaunchedEffect
        announcements.context(accountUserId, announcementToken, language, announcementView)
        if (announcementView == AnnouncementView.INACTIVE) return@LaunchedEffect
        while (true) {
            if (announcementView == AnnouncementView.DETAIL) selectedAnnouncementId?.let { announcements.select(it) }
            else announcements.refresh()
            delay(30_000)
        }
    }
    // Ticking is independent from HTTP waits so the local exclusive-end boundary always applies.
    LaunchedEffect(announcementController) {
        while (true) { delay(1000); announcementController?.tick() }
    }
    LaunchedEffect(rewardEventController, accountUserId, isGuest, language, rewardEventView, selectedRewardEventId) {
        val view = rewardEventView
        if (view == null) { rewardEventController.reset(); return@LaunchedEffect }
        com.hienthai.fastowin.state.runRewardEventPolling(
            rewardEventController, accountUserId, language, view, selectedRewardEventId)
    }
    DisposableEffect(rewardEventController, rewardEventView, language, selectedRewardEventId) {
        onDispose { rewardEventController.reset() }
    }
    val routeRevision = routeRequests.revision
    LaunchedEffect(appRoute, requestedAppRoute, routeRevision) {
        val requested = requestedAppRoute
        if (requested != null) {
            if (routeRequests.acknowledge(requested, appRoute)) requestedAppRoute = null
        } else {
            // Several top-level actions update related state fields in quick succession.
            // Publish only the settled route so browser Back does not stop on a transient screen.
            // A popstate callback can arrive while this coroutine is suspended, before Compose
            // has recomposed with the new request and cancelled this effect.
            delay(64)
            if (requestedAppRoute == null && routeRequests.canPublish(routeRevision)) {
                navigationBridge.publish(appRoute)
            }
        }
    }

    com.hienthai.fastowin.ui.components.UgcSafetyProvider(serverUrl, state.avatarRevision, controller, isGuest, state.player.id,
        state.suppressedAvatarIds, state.invalidatedAvatarIds,
        connected = state.connectionStatus == com.hienthai.fastowin.state.ConnectionStatus.CONNECTED,
        collectionOpen = collectionOpen) {
        HeaderWalletNavigationProvider(
            onGold = { openShopTab(ShopTab.GOLD) },
            onGems = { openShopTab(ShopTab.GEMS) }
        ) {
            androidx.compose.runtime.CompositionLocalProvider(
                com.hienthai.fastowin.ui.components.LocalCardEvent provides cardEventBinding,
                com.hienthai.fastowin.ui.screens.LocalLuckyWheel provides luckyWheelBinding,
                com.hienthai.fastowin.ui.screens.LocalReferralAccountDot provides referralDot
            ) {
            screenStateHolder.SaveableStateProvider(screenStateKey) {
                Box(modifier = Modifier.fillMaxSize()) {
                    ArcadeBackdrop(modifier = Modifier.fillMaxSize()) {
                        when {
                showRewardEvents && !state.isMatchStarted && !state.isGameOver -> com.hienthai.fastowin.ui.screens.RewardEventDetailsScreen(
                    state = rewardEventState,
                    onBack = { navigateBack { showRewardEvents = false; selectedRewardEventId = null; rewardEventController.reset() } },
                    onRefresh = { rewardEventScope.launch { selectedRewardEventId?.let { rewardEventController.select(it) } ?: rewardEventController.refresh() } },
                    onSelect = { id -> navigateToAppRoute("/events/$id") { selectedRewardEventId = id } },
                    onMore = { rewardEventScope.launch { rewardEventController.loadMore() } }
                )
                luckyWheelOpen -> com.hienthai.fastowin.ui.screens.LuckyWheelScreen(
                    state = luckyWheelState,
                    ad = com.hienthai.fastowin.ui.screens.LuckyWheelAdUi(
                        // Only a verified store ad can pay a wheel spin; simulated and web ads cannot.
                        supported = rewardedAdState.isReady &&
                            rewardedAdState.availability == com.hienthai.fastowin.protocol.RewardedAdAvailability.MOBILE_PRODUCTION,
                        busy = rewardedAdState.isLoading || rewardedAdState.isPendingVerification,
                        // The ad button itself now says it is loading, so the duplicate notice line is dropped.
                        feedback = com.hienthai.fastowin.platform.rewardedAdFeedback(rewardedAdState)
                            .filterNot { it.key == com.hienthai.fastowin.localization.TextKey.RewardedAdLoading }
                            .map { localized(it) }
                    ),
                    player = com.hienthai.fastowin.ui.screens.LuckyWheelPlayer(
                        displayName = state.profile?.displayName ?: state.player.name,
                        avatarId = state.profile?.avatarId ?: state.player.avatarId,
                        avatarImageUrl = state.profile?.userId?.let { serverUrl.toAvatarImageUrl(it, state.avatarRevision) }.orEmpty()
                    ),
                    // #215 C: the wheel's sound player (Android SoundPool) is built only while the wheel is open,
                    // not in the Home frame.
                    sounds = com.hienthai.fastowin.platform.rememberWheelSoundPlayer(appPreferences.soundEnabled),
                    onBack = { navigateBack { showLuckyWheel = false } },
                    onRefresh = { luckyWheelScope.launch { luckyWheelController.refresh() } },
                    onSpin = { luckyWheelScope.launch { luckyWheelController.spin() } },
                    onWatchAd = {
                        (state.profile?.userId ?: accountUserId)?.let {
                            rewardedAdGateway.show(it, com.hienthai.fastowin.protocol.RewardedAdPurpose.LUCKY_WHEEL)
                        }
                    },
                    onLanded = { luckyWheelController.onLanded() },
                    onDismissResult = { luckyWheelController.dismissResult() },
                    onEquipFrame = { frame -> controller.equipCosmetic(frame) },
                    onDismissError = { luckyWheelController.clearError() },
                    gems = state.profile?.progression?.gems ?: 0,
                    onBuySpins = if (isGuest || !newCheckoutAllowed) null else ({ spins -> luckyWheelController.purchase(spins) }),
                    onOpenShop = { tab -> showLuckyWheel = false; openShopTab(tab) }
                )
                cardEventOpen -> com.hienthai.fastowin.ui.screens.CardEventScreen(
                    state = cardEventState,
                    imageUrl = { view, imageKey, version -> cardEventController.imageUrl(view, imageKey, version) },
                    onBack = { navigateBack { showCardEvent = false } },
                    onRefresh = { cardEventScope.launch { cardEventController.refresh() } },
                    onExchange = { consume -> cardEventScope.launch { cardEventController.exchange(consume) } },
                    onClaim = { distinct -> cardEventScope.launch { cardEventController.claim(distinct) } },
                    onDismissError = { cardEventController.clearActionError() }
                )
                raceOpen -> com.hienthai.fastowin.ui.screens.ClanRaceScreen(
                    state = raceState, isGuest = isGuest,
                    onBack = { navigateBack { showClanRace = false } },
                    onRefresh = { missionScope.launch { raceController?.refresh(raceState.standings?.page ?: 0, raceState.history?.page ?: 0) } },
                    onStandingsPage = { page -> missionScope.launch { raceController?.refresh(page, raceState.history?.page ?: 0) } },
                    onHistoryPage = { page -> missionScope.launch { raceController?.refresh(raceState.standings?.page ?: 0, page) } }
                )
                showGiftMailbox -> GiftMailboxScreen(
                    state = mailboxState,
                    isGuest = isGuest,
                    onBack = {
                        navigateBack {
                            showGiftMailbox = false
                            mailboxController?.reset()
                            if (giftOpenedFromProfile) controller.openProfile()
                            giftOpenedFromProfile = false
                        }
                    },
                    onRefresh = { mailboxController?.let { mailboxScope.launch { it.refresh() } } },
                    onLoadMore = { mailboxController?.let { mailboxScope.launch { it.loadNextPage() } } },
                    onClaim = { id -> mailboxController?.let { mailboxScope.launch { it.claim(id) } } },
                    onClaimAll = { mailboxController?.let { mailboxScope.launch { it.claimAll() } } },
                    onDismissClaimedGift = { mailboxController?.dismissLastClaimedGift() },
                    onUpgradeGuest = onUpgradeGuest
                )

                selectedAnnouncementId != null && !state.isMatchStarted -> AnnouncementDetailScreen(
                    state = announcementState,
                    onBack = { navigateBack { selectedAnnouncementId = null; controller.openNotifications() } },
                    onRefresh = { selectedAnnouncementId?.let { id -> announcementScope.launch { announcementController?.select(id) } } },
                    onAction = { announcementController?.action(state.isMatchStarted || state.isGameOver || state.isMatchmaking) },
                    onCorrection = { id -> announcementController?.correction(id, state.isMatchStarted || state.isGameOver || state.isMatchmaking) }
                )
                showAnnouncementUpdate && !state.isMatchStarted -> AnnouncementUpdateScreen(
                    supported = updateBridge !== NoOpAppUpdateBridge,
                    available = webUpdateAvailable,
                    onBack = { navigateBack { showAnnouncementUpdate = false; controller.openNotifications() } },
                    onApply = { announcementController?.applyUpdate(state.isMatchStarted || state.isGameOver || state.isMatchmaking) }
                )
                state.isNotificationsOpen -> NotificationsScreen(
                    notifications = (announcementState.items.map { it.notification.copy(announcement = it.announcement).toAppNotification(localization) } +
                        state.notifications.filterNot { it.isServerAnnouncement() }).distinctBy { it.id }.sortedByDescending { it.createdAtEpochMillis },
                    onBack = { navigateBack(controller::closeNotifications) },
                    onOpen = { id -> if (id.startsWith("admin-announcement:")) openAnnouncement(id.removePrefix("admin-announcement:")) else controller.openNotification(id) },
                    onDismiss = { id -> if (id.startsWith("admin-announcement:")) announcementScope.launch { announcementController?.dismiss(id.removePrefix("admin-announcement:")) } else controller.dismissNotification(id) },
                    onMarkAllRead = { controller.markAllNotificationsRead(); announcementScope.launch { announcementController?.read() } },
                    onClearAll = { controller.clearNotifications(); announcementScope.launch { announcementController?.dismiss() } },
                    announcementState = if (isGuest) null else announcementState,
                    onAnnouncementMore = { announcementScope.launch { announcementController?.more() } },
                    hasLoadedNotifications = isGuest || state.hasLoadedNotifications,
                    notificationsError = state.notificationsError,
                    onNotificationsRetry = controller::openNotifications,
                    onAnnouncementRetry = { announcementScope.launch { announcementController?.refresh() } }
                )

                showTutorial -> TutorialScreen(
                    onComplete = finishTutorial,
                    onSkip = finishTutorial
                )

                showSettings -> SettingsScreen(
                    preferences = appPreferences,
                    onPreferencesChange = onPreferencesChange,
                    onPreviewSound = { playFeedbackSound(GameFeedbackEffect.CORRECT) },
                    onOpenTutorial = {
                        openTutorial()
                    },
                    onBack = { navigateBack { showSettings = false } },
                    gold = state.profile?.progression?.gold ?: 0,
                    gems = state.profile?.progression?.gems ?: 0,
                    unreadNotifications = state.unreadNotificationCount,
                    onOpenNotifications = openNotifications,
                    pushStatus = pushStatus,
                    onEnablePush = pushBridge::enable,
                    onDisablePush = pushBridge::disable,
                    pushPreferences = state.profile?.pushPreferences,
                    pushPreferencesSaving = state.isPushPreferencesSaving ||
                        state.connectionStatus != com.hienthai.fastowin.state.ConnectionStatus.CONNECTED,
                    onPushPreferencesChange = controller::updatePushPreferences,
                    installStatus = installStatus,
                    onInstallApp = installBridge::install,
                    adPrivacyOptionsRequired = adPrivacyOptionsRequired,
                    onAdPrivacyOptions = rewardedAdGateway::showPrivacyOptions,
                    announcementState = if (isGuest) null else announcementState,
                    onAnnouncementPreferences = { admin, event -> announcementScope.launch { announcementController?.savePreferences(admin, event) } },
                    onAnnouncementRetry = { announcementScope.launch {
                        if (announcementState.preferenceIntent != null) announcementController?.retryPreferences() else announcementController?.refresh()
                    } }
                )

                state.isFriendProfileOpen && profileSection == null && !state.isNotificationsOpen -> ProfileScreen(
                    serverUrl = serverUrl,
                    state = state,
                    profileOverride = state.friendProfile,
                    isExternalProfile = true,
                    onBack = { navigateBack(controller::closeFriendProfile) },
                    onRefresh = controller::refreshFriendProfile,
                    onOpenMatchDetail = {},
                    onCloseMatchDetail = {},
                    onEquipCosmetics = { _, _ -> },
                    onClaimMissionReward = {},
                    onSave = { _, _, _ -> },
                    onInviteToClan = controller::inviteToClan,
                    onOpenNotifications = openNotifications,
                    onOpenSection = openExternalProfileSection,
                    canEdit = false,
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
                    showBackButton = true
                )

                profileSection != null -> {
                    val sectionProfile = if (profileSectionExternal) state.friendProfile else state.profile
                    if (sectionProfile == null) {
                        if (homeSection == null) {
                            profileSection = null
                        } else {
                            SystemBackHandler(onBack = backFromHomeSection)
                            Column(Modifier.fillMaxSize()) {
                                FastToWinHeader(
                                    title = localized(if (homeSection == ProfileSection.MISSIONS) TextKey.MissionsTitle else TextKey.CheckIn),
                                    gold = 0,
                                    gems = 0,
                                    unreadNotifications = 0,
                                    onNotifications = {},
                                    onBack = backFromHomeSection,
                                    showBalances = false,
                                    showNotifications = false
                                )
                                Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                                    if (!sessionUsable || state.isProfileLoading) {
                                        CircularProgressIndicator()
                                    } else {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(localized(TextKey.ProfileLoadError), textAlign = TextAlign.Center)
                                            TextButton(onClick = controller::refreshProfile) {
                                                Text(localized(TextKey.Retry))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        ProfileSectionScreen(
                            state = state,
                            profile = sectionProfile,
                            section = checkNotNull(profileSection),
                            isExternalProfile = profileSectionExternal,
                            canEdit = !profileSectionExternal && !isGuest,
                            onBack = if (homeSection != null) backFromHomeSection else ({ navigateBack { profileSection = null } }),
                            onRefresh = when {
                                profileSectionExternal -> controller::refreshFriendProfile
                                profileSection == ProfileSection.WALLET -> controller::refreshWalletHistory
                                profileSection == ProfileSection.MISSIONS -> { { missionScope.launch { personalMissions?.refresh() }; Unit } }
                                profileSection == ProfileSection.DAILY_CHECK_IN -> controller::refreshProfile
                                else -> controller::openProfile
                            },
                            onOpenMatchDetail = controller::openMatchDetail,
                            onOpenRewardEvent = openRewardEvent,
                            onCloseMatchDetail = controller::closeMatchDetail,
                            onFriendAction = { userId, relation ->
                                when (relation) {
                                    com.hienthai.fastowin.ui.components.FriendRelation.FRIEND -> { controller.closeMatchDetail(); openFriendProfile(userId) }
                                    com.hienthai.fastowin.ui.components.FriendRelation.SENT -> Unit
                                    else -> controller.connectWithPlayer(userId)
                                }
                            },
                            onEquipCosmetics = controller::equipCosmetics,
                            onClaimMissionReward = controller::claimMissionReward,
                            onSave = controller::updateProfile,
                            onOpenNotifications = openNotifications,
                            missionState = if (personalMissionsOpen) personalMissionState else com.hienthai.fastowin.state.MissionState(),
                            onRefreshMissions = { missionScope.launch { personalMissions?.refresh() } },
                            onClaimMissionInstance = { id -> missionScope.launch { personalMissions?.claim(id) } },
                            onDismissMissionReward = { personalMissions?.clearLastClaimedReward() },
                            onWatchAdMission = if (rewardedAdGateway.supportsWatchAdMission()) {
                                { (state.profile?.userId ?: accountUserId)?.let(rewardedAdGateway::show) }
                            } else null,
                            onClaimNewbieMission = { code -> missionScope.launch { personalMissions?.claimNewbie(code) } },
                            onNewbieMissionAction = { code ->
                                // Mỗi nhiệm vụ Tân thủ mở nơi làm được nó (#195).
                                when (code) {
                                    com.hienthai.fastowin.protocol.NewbieMissionCodes.AVATAR -> openAccountTab()
                                    com.hienthai.fastowin.protocol.NewbieMissionCodes.FRIEND,
                                    com.hienthai.fastowin.protocol.NewbieMissionCodes.INVITE,
                                    com.hienthai.fastowin.protocol.NewbieMissionCodes.CHALLENGE -> openFriendsTab()
                                    com.hienthai.fastowin.protocol.NewbieMissionCodes.CLAN,
                                    com.hienthai.fastowin.protocol.NewbieMissionCodes.DONATE -> openClanTab()
                                    com.hienthai.fastowin.protocol.NewbieMissionCodes.PURCHASE -> openShop()
                                    else -> openHome()
                                }
                            },
                            onOpenWheel = if (luckyWheelController != null) ({
                                navigateToAppRoute("/lucky-wheel") { closeLocalScreens(); controller.openHome(); showLuckyWheel = true }
                            }) else null,
                            checkInMonth = checkInDetailMonth
                        )
                    }
                }

                state.isTournamentOpen -> TournamentScreen(
                    state = state,
                    onBack = { navigateBack(controller::closeTournament) },
                    onCreate = controller::createTournament,
                    onCheckIn = controller::checkInTournament,
                    onPublicFiltersChange = controller::updatePublicTournamentFilters,
                    onRefreshPublic = controller::refreshPublicTournaments,
                    onJoinPublic = controller::joinPublicTournament,
                    onInvite = controller::inviteTournamentPlayer,
                    onRespondInvitation = controller::respondTournamentInvitation,
                    onStart = controller::startTournament,
                    onLeave = controller::leaveTournament,
                    onOpenFriendProfile = openFriendProfile,
                    onOpenNotifications = openNotifications,
                    onReady = controller::readyTournamentMatch
                )

                showSeasonHistory -> SeasonHistoryScreen(
                    state = state,
                    onBack = {
                        navigateBack {
                            showSeasonHistory = false
                            // Mở từ tab Tôi thì quay về Tôi; còn lại về tab Xếp hạng.
                            if (!state.isLeaderboardOpen && !state.isProfileOpen) controller.openLeaderboard()
                        }
                    },
                    onRefresh = controller::refreshProfile,
                    onOpenNotifications = openNotifications
                )

                state.isFriendsOpen -> FriendsScreen(
                    state = state,
                    onDismissError = controller::dismissError,
                    onBack = {
                        navigateBack {
                            controller.closeFriends()
                            if (friendsOpenedFromProfile) controller.openProfile()
                            friendsOpenedFromProfile = false
                        }
                    },
                    onRefresh = controller::openFriends,
                    onSendRequest = controller::sendFriendRequest,
                    onRespondRequest = controller::respondFriendRequest,
                    onCancelRequest = controller::cancelFriendRequest,
                    onRemoveFriend = controller::removeFriend,
                    onBlockPlayer = controller::blockPlayer,
                    onUnblockPlayer = controller::unblockPlayer,
                    onInviteFriend = controller::inviteFriend,
                    onRespondRoomInvitation = controller::respondRoomInvitation,
                    onOpenFriendProfile = openFriendProfile,
                    onOpenNotifications = openNotifications,
                    showBackButton = true,
                    modifier = Modifier.fillMaxSize(),
                    referral = referralController?.let { referrals ->
                        com.hienthai.fastowin.ui.screens.ReferralBinding(
                            state = referralState,
                            nowMillis = referralNow,
                            onDraftChange = referrals::updateDraft,
                            onClaim = { referralScope.launch { referrals.claim() } },
                            onShare = {
                                referralShareText?.let { textSharer.share(it, referralShareTitle, referralCopiedNotice) }
                            },
                            onPlayNow = { controller.closeFriends(); openRoomsTab() },
                            onDismissClaimed = referrals::dismissClaimed
                        )
                    }
                )

                // Cửa hàng phủ lên các tab (mở từ mục "Cửa hàng" ở tab Tôi thì Back quay lại Tôi).
                state.isShopOpen -> ShopScreen(
                    progression = state.profile?.progression,
                    gemPackages = state.gemStorePackages,
                    billingState = storeBillingState.copy(isReady = storeBillingState.isReady && newCheckoutAllowed),
                    isCatalogLoading = state.isGemStoreCatalogLoading,
                    isAccount = !isGuest,
                    onBuyGems = { productId ->
                        if (newCheckoutAllowed) storeBillingGateway.purchase(productId, accountUserId)
                    },
                    onExchangeGold = { offerId -> controller.exchangeGemsForGold(offerId) },
                    quota = state.playQuota,
                    onExchangePlays = giftClient?.takeIf { newCheckoutAllowed }?.let { client ->
                        { offerId, requestId ->
                            client.exchangePlays(offerId, requestId)
                            controller.refreshProfileAfterGiftClaim()
                            controller.requestPlayQuota()
                        }
                    },
                    isGoldExchangePending = state.exchangingGoldRequestId != null,
                    exchangeNotice = state.profileNotice,
                    goldExchangeResult = state.goldExchangeResult,
                    onDismissGoldExchangeResult = controller::clearGoldExchangeResult,
                    storePurchaseResult = state.storePurchaseResult,
                    onDismissStorePurchaseResult = { requestId -> controller.clearStorePurchaseResult(requestId) },
                    onClose = {
                        navigateBack {
                            controller.closeShop()
                            if (shopOpenedFromProfile) controller.openProfile()
                            shopOpenedFromProfile = false
                        }
                    },
                    unreadNotifications = state.unreadNotificationCount,
                    onNotifications = openNotifications,
                    initialTab = shopInitialTab,
                    onOpenPurchaseHistory = if (isGuest) null else ({ openOwnProfileSection(ProfileSection.WALLET) }),
                    wheel = luckyWheelState,
                    onBuySpins = luckyWheelController?.takeIf { !isGuest && newCheckoutAllowed }?.let { wheelController ->
                        { spins -> wheelController.purchase(spins) }
                    },
                    onOpenWheel = { navigateToAppRoute("/lucky-wheel") { closeLocalScreens(); controller.openHome(); showLuckyWheel = true } }
                )

                state.isLeaderboardOpen -> TopLevelTabIfNeeded(
                    enabled = showTopLevelNavigation,
                    state = state,
                    selected = MainTab.LEADERBOARD,
                    friendNotificationCount = state.pendingSocialInvitationCount,
                    unclaimedGiftCount = mailboxState.availableCount,
                    onHome = openHome,
                    onRooms = openRoomsTab,
                    onLeaderboard = controller::openLeaderboard,
                    onClan = openClanTab,
                    onAccount = openAccountTab,
                    onNotifications = openNotifications,
                    isRefreshing = state.isLeaderboardLoading,
                    onRefresh = controller::openLeaderboard,
                    headerActions = { LeaderboardSeasonTag(state, openSeasonHistory) }
                ) { contentModifier -> LeaderboardScreen(
                    state = state,
                    onBack = {
                        navigateBack(if (showTopLevelNavigation) openHome else controller::closeLeaderboard)
                    },
                    onRefresh = controller::openLeaderboard,
                    onOpenClan = { clanId ->
                        navigateToAppRoute("/clan/$clanId") { controller.openClan(clanId) }
                    },
                    onRefreshSocial = controller::refreshClanSocial,
                    onSendFriendRequest = controller::sendFriendRequest,
                    onRespondFriendRequest = controller::respondFriendRequest,
                    onUpgradeGuest = if (isGuest) onUpgradeGuest else null,
                    onOpenSeasonHistory = openSeasonHistory,
                    onOpenNotifications = openNotifications,
                    showBackButton = !showTopLevelNavigation,
                    modifier = contentModifier
                ) }

                state.isProfileOpen -> TopLevelTabIfNeeded(
                    enabled = showTopLevelNavigation,
                    state = state,
                    selected = MainTab.ACCOUNT,
                    friendNotificationCount = state.pendingSocialInvitationCount,
                    unclaimedGiftCount = mailboxState.availableCount,
                    onHome = openHome,
                    onRooms = openRoomsTab,
                    onLeaderboard = openLeaderboardTab,
                    onClan = openClanTab,
                    onAccount = controller::openProfile,
                    onNotifications = openNotifications,
                    isRefreshing = state.isProfileLoading,
                    onRefresh = controller::openProfile,
                    showHeaderNotifications = false
                ) { contentModifier -> ProfileScreen(
                    serverUrl = serverUrl,
                    state = state,
                    onOpenFriends = if (isGuest) null else openFriendsTab,
                    friendBadgeCount = state.pendingSocialInvitationCount,
                    friendsSubtitle = referralMenuHint,
                    friendsDot = referralDot,
                    onOpenSeasonHistory = openSeasonHistory,
                    onOpenGifts = openGiftMailbox,
                    giftBadgeCount = mailboxState.availableCount,
                    onOpenShop = openShop,
                    onBack = {
                        navigateBack(if (showTopLevelNavigation) openHome else controller::closeProfile)
                    },
                    onRefresh = controller::openProfile,
                    onOpenMatchDetail = controller::openMatchDetail,
                    onOpenRewardEvent = openRewardEvent,
                    onCloseMatchDetail = controller::closeMatchDetail,
                    onFriendAction = { userId, relation ->
                        when (relation) {
                            com.hienthai.fastowin.ui.components.FriendRelation.FRIEND -> { controller.closeMatchDetail(); openFriendProfile(userId) }
                            com.hienthai.fastowin.ui.components.FriendRelation.SENT -> Unit
                            else -> controller.connectWithPlayer(userId)
                        }
                    },
                    onEquipCosmetics = controller::equipCosmetics,
                    onClaimMissionReward = controller::claimMissionReward,
                    onSave = controller::saveProfile,
                    canEdit = !isGuest,
                    isAccountLoading = authState.isLoading,
                    accountError = authState.error,
                    accountNotice = authState.notice,
                    accountSessions = authState.accountSessions,
                    areSessionsLoading = authState.areSessionsLoading,
                    onChangePassword = onChangePassword,
                    onDeleteAccount = onDeleteAccount,
                    onClearAccountFeedback = onClearAccountFeedback,
                    onLoadSessions = onLoadSessions,
                    onRevokeSession = onRevokeSession,
                    onRevokeAllSessions = onRevokeAllSessions,
                    onLogout = onLogout,
                    sessionStartedAtMillis = sessionStartedAtMillis,
                    onOpenNotifications = openNotifications,
                    onOpenSettings = openSettingsTab,
                    onOpenSection = openOwnProfileSection,
                    showBackButton = !showTopLevelNavigation,
                    modifier = contentModifier,
                    profileEditState = profileEditor,
                    accountPage = accountPage,
                    onAccountPageChange = { page ->
                        if (page == null) navigateBack { accountPage = null }
                        else navigateToAppRoute("/account/$page") { accountPage = page }
                    }
                ) }
                
                state.isClanOpen -> TopLevelTabIfNeeded(
                    enabled = showTopLevelNavigation && state.viewedLeaderboardClanId == null,
                    state = state,
                    selected = MainTab.CLAN,
                    friendNotificationCount = state.pendingSocialInvitationCount,
                    unclaimedGiftCount = mailboxState.availableCount,
                    onHome = openHome,
                    onRooms = openRoomsTab,
                    onLeaderboard = openLeaderboardTab,
                    onClan = controller::openClan,
                    onAccount = openAccountTab,
                    onNotifications = openNotifications,
                    // Thiết kế A1: tab Bang chỉ có tiêu đề (không tiền tệ, chuông) và nút bánh răng cho bang chủ/phó bang.
                    headerActions = {
                        val clan = state.currentClan
                        val userId = state.profile?.userId
                        val isOwnClan = clan != null && clan.id == state.profile?.clanId && userId != null
                        // Menu ⋮ của bang (thiết kế "Menu bang"): đổi logo, báo cáo, rời bang — mục hiện theo quyền.
                        if (isOwnClan) {
                            com.hienthai.fastowin.ui.components.ArcadeHeaderIconButton(
                                onClick = { clanSettingsRequest += 1 },
                                modifier = Modifier.testTag("clan_settings")
                            ) {
                                androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Rounded.MoreVert, contentDescription = localized(TextKey.ClanMenu),
                                    tint = com.hienthai.fastowin.ui.theme.A1Palette.Ink)
                            }
                        }
                    }
                ) { contentModifier -> ClanScreen(
                     serverUrl = serverUrl,
                     currentUserId = state.profile?.userId,
                     myClanId = state.profile?.clanId,
                     clanList = state.clanList,
                     pendingJoinClanIds = state.pendingClanJoinIds,
                     currentClan = state.currentClan,
                     viewedClanId = state.viewedLeaderboardClanId,
                     notice = state.error,
                    loadError = state.clanLoadError,
                    social = state.social,
                    isSocialLoading = state.isFriendsLoading,
                    socialNotice = null,
                    socialError = state.error,
                    onSendFriendRequest = controller::sendFriendRequest,
                    onRespondFriendRequest = controller::respondFriendRequest,
                    isSocialReady = state.isClanSocialReady,
                    onRefreshSocial = controller::refreshClanSocial,
                    onCreateClan = controller::createClan,
                    onCreateClanWithLogo = { name, desc, logoId -> controller.createClan(name, desc, logoId) },
                    onJoinClan = controller::joinClan,
                    onLeaveClan = controller::leaveClan,
                    onSearch = controller::searchClan,
                     onKickMember = controller::kickClanMember,
                     onRespondJoinRequest = controller::respondClanJoinRequest,
                    onUpdateLogo = controller::updateClanLogo,
                    onClaimQuest = controller::claimClanQuestReward,
                    onDonate = controller::donateToClan,
                    isDonationPending = state.donatingClanRequestId != null,
                    onViewClan = controller::viewClan,
                    onBack = {
                        navigateBack(when {
                            state.viewedLeaderboardClanId != null -> openLeaderboardTab
                            showTopLevelNavigation -> openHome
                            else -> controller::closeClan
                        })
                    },
                    gold = state.profile?.progression?.gold ?: 0,
                    gems = state.profile?.progression?.gems ?: 0,
                    playerLevel = state.profile?.progression?.level ?: 1,
                    unreadNotifications = state.unreadNotificationCount,
                    onOpenNotifications = openNotifications,
                    showBackButton = !showTopLevelNavigation || state.viewedLeaderboardClanId != null,
                    modifier = contentModifier,
                    missionState = if (clanMissionsOpen) clanMissionState else null,
                    onRefreshMissions = { missionScope.launch { clanMissions?.refresh() } },
                    onClaimMissionInstance = { id -> missionScope.launch { clanMissions?.claim(id) } },
                    onDismissMissionReward = { clanMissions?.clearLastClaimedReward() },
                    settingsRequest = clanSettingsRequest,
                    clanRank = state.leaderboard?.let { it.currentLevelClan ?: it.currentClan }
                        ?.takeIf { it.clanId == state.profile?.clanId }?.rank,
                    onOpenRace = if (state.viewedLeaderboardClanId == null && !isGuest) {
                        { navigateToAppRoute("/clan/race") { showClanRace = true } }
                    } else null,
                    clanChat = state.clanChat.takeUnless { isGuest },
                    chatActions = remember(controller) {
                        com.hienthai.fastowin.ui.screens.ClanChatActions(
                            onVisible = controller::setClanChatVisible,
                            onSend = controller::sendClanChatMessage,
                            onRetry = controller::retryClanChatMessage,
                            onDiscard = controller::discardClanChatMessage,
                            onLoadOlder = controller::loadOlderClanChat,
                            onDelete = controller::deleteClanChatMessage,
                            onMute = controller::muteClanChatMember,
                            onBlock = controller::blockClanChatSender
                        )
                    },
                    onUploadLogo = controller::uploadClanLogo,
                    onRemoveLogo = controller::removeClanLogo,
                    onSetMemberRole = controller::setClanMemberRole,
                    isLogoUploading = state.isClanLogoUploading,
                    clanPerks = clanPerksState.takeIf { clanPerksController != null },
                    onClaimClanChest = {
                        clanPerksScope.launch {
                            if (clanPerksController?.claimChest() != null) controller.refreshProfileAfterGiftClaim()
                        }
                    },
                    onDismissClanChestReward = { clanPerksController?.dismissReward() },
                    onClanChestPlayNow = {
                        navigateToAppRoute("/") { closeLocalScreens(); controller.backToModeSelection(); controller.openHome() }
                        openPlayModeSelect = true
                    }
                ) }

                state.isGameOver -> ResultScreen(
                    state = state,
                    onRestart = resultNavigation.returnToLobby,
                    onBack = resultNavigation.back,
                    onRematch = controller::requestRematch,
                    onCancelRematch = controller::cancelRematch,
                    onDeclineRematch = controller::declineRematch,
                    onConnectOpponent = controller::connectWithOpponent,
                    onBlockOpponent = controller::blockOpponentAfterMatch,
                    onOpenFriendProfile = openFriendProfile,
                    onOpenTournament = controller::openTournamentAfterMatch,
                    onOpenRewardEvent = openRewardEvent,
                    onPlayAgain = {
                        // Rời phòng vừa đấu rồi tìm trận mới cùng chế độ và loại trận.
                        val mode = state.gameMode
                        val matchType = state.matchType
                        controller.leaveRoom()
                        controller.startMatchmaking(mode, matchType)
                    },
                    onPractice = {
                        controller.leaveRoom()
                        openPractice()
                    },
                    preferences = appPreferences
                )

                state.isMatchStarted -> GameScreen(
                    state = state,
                    onNumberClick = controller::onNumberClicked,
                    onFinish = {},
                    onOpenFriendProfile = openFriendProfile,
                    onExit = controller::leaveRoom,
                    allowExit = !state.isTournamentMatch,
                    onSendEmoji = controller::sendEmoji,
                    preferences = appPreferences
                )

                practiceMode != null -> PracticeScreen(
                    mode = checkNotNull(practiceMode),
                    challenge = practiceChallenge,
                    preferences = appPreferences,
                    onBack = {
                        navigateBack { clearPracticeSession() }
                    },
                    buildChallengeLink = { code ->
                        navigationBridge.publicUrl("/challenge/$code") ?: buildChallengeDeepLink(code)
                    }
                )

                            else -> LobbyScreen(
                    state = state,
                    openPracticeModeSelect = openPracticeModeSelect,
                    onPracticeModeSelectOpened = { openPracticeModeSelect = false },
                    openPlayModeSelect = openPlayModeSelect,
                    onPlayModeSelectOpened = { openPlayModeSelect = false },
                    onModeSelectVisibleChange = { lobbyModeSelectVisible = it },
                    serverUrl = serverUrl,
                    onModeSelected = controller::selectMode,
                    onStartMatchmaking = controller::startMatchmaking,
                    onCancelMatchmaking = controller::cancelMatchmaking,
                    onOpenRoomBrowser = { openRoomsTab() },
                    onCreateRoom = controller::createRoom,
                    onJoinRoom = controller::joinRoom,
                    onLeaveRoom = { navigateBack(controller::leaveRoom) },
                    onSetReady = controller::setReady,
                    onKickOpponent = controller::kickOpponent,
                    onRefreshRooms = controller::requestRoomList,
                    onOpenProfile = openAccountTab,
                    onOpenLeaderboard = openLeaderboardTab,
                    onOpenFriends = openFriendsTab,
                    onOpenFriendProfile = openFriendProfile,
                    onBackToMode = openHome,
                    onLogout = onLogout,
                    isGuest = isGuest,
                    onUpgradeGuest = onUpgradeGuest,
                    onOpenNotifications = openNotifications,
                    onOpenGifts = openGiftMailbox,
                    onOpenMissions = openMissions,
                    claimableMissionCount = personalMissionState.claimableCount,
                    onOpenCheckInDetails = openCheckInDetails,
                    unclaimedGiftCount = mailboxState.availableCount,
                    rewardEventState = rewardEventState,
                    announcementState = if (isGuest) null else announcementState,
                    onOpenAnnouncement = openAnnouncement,
                    onHideAnnouncement = { id -> announcementScope.launch { announcementController?.hide(id) } },
                    onOpenRewardEvents = openRewardEvents,
                    onRefreshRewardEvents = { rewardEventScope.launch { rewardEventController.refresh() } },
                    onOpenClan = openClanTab,
                    onOpenPractice = openPractice,
                    onStartPractice = startPracticeMode,
                    onOpenTournament = openTournament,
                    onOpenShop = openShop,
                    onShareRoom = { roomId, roomName ->
                        val deepLink = navigationBridge.publicUrl("/room/$roomId")
                        textSharer.share(
                            buildRoomShareText(
                                roomName = roomName,
                                roomId = roomId,
                                deepLink = deepLink ?: buildRoomDeepLink(roomId),
                                localization = localization
                            ),
                            localization.text(TextKey.ShareRoom),
                            localization.text(TextKey.RoomInviteCopiedNotice)
                        )
                    },
                    onResolveRoomLink = controller::resolvePendingRoomLink,
                    onInviteFriend = if (isGuest) null else controller::inviteFriend,
                    onRefreshFriends = controller::refreshClanSocial,
                    onClaimDailyCheckIn = controller::claimDailyCheckIn,
                    onDismissDailyCheckInReward = controller::clearDailyCheckInResult,
                    onPlayQuotaExhausted = controller::showPlayQuotaDialog
                            )
                        }
                    }
                    // One non-modal notice for connectivity everywhere outside a match (the match keeps
                    // its blocking reconnect overlay). It replaced the full-screen offline takeover.
                    if (!state.isMatchStarted && !state.isGameOver && !showPracticeLauncher && !lobbyModeSelectVisible) {
                        com.hienthai.fastowin.ui.components.ConnectionRecoveryNotice(
                            connectionStatus = state.connectionStatus,
                            serviceRecoveryAvailable = state.serviceRecoveryAvailable,
                            serviceReachable = serviceReachable,
                            serverBusyRetryAtMillis = serverBusyRetryAt,
                            onReconnect = { controller.retryConnection(); onRetryService() },
                            onReload = controller::retryServiceReads,
                            onDismiss = controller::dismissServiceRecovery,
                            onPractice = {
                                continueOffline = true
                                closeLocalScreens()
                                controller.backToModeSelection()
                                controller.openHome()
                                openPracticeModeSelect = true
                            },
                            // Thanh trạng thái kết nối nổi ở đáy màn, ngay trên thanh điều hướng (cao hơn khi chữ lớn).
                            modifier = Modifier.align(Alignment.BottomCenter)
                                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                                .padding(start = 14.dp, end = 14.dp, bottom = 96.dp +
                                    40.dp * (androidx.compose.ui.platform.LocalDensity.current.fontScale - 1f).coerceAtLeast(0f))
                        )
                    }
                }
            }
            if (cardEventController != null) com.hienthai.fastowin.ui.components.CardEventOverlays(
                state = cardEventState,
                imageUrl = cardEventController::imageUrl,
                checkInReward = state.dailyCheckInResult?.takeIf { it.claimed },
                holdReveals = state.isMatchStarted && !state.isGameOver,
                displayName = state.profile?.displayName ?: state.player.name,
                avatarId = state.profile?.avatarId ?: state.player.avatarId,
                avatarImageUrl = state.profile?.userId?.let { serverUrl.toAvatarImageUrl(it, state.avatarRevision) }.orEmpty(),
                onDismissReveal = cardEventController::dismissReveal,
                onCheckInRevealsDone = controller::clearDailyCheckInResult,
                onDismissMilestone = cardEventController::dismissMilestone,
                onEquipFrame = { frameId -> controller.equipCosmetic(frameId); cardEventController.dismissMilestone() }
            )
            }
        }
    }
}

internal fun cancelGuestUpgradeNavigation(navigationBridge: AppNavigationBridge, cancel: () -> Unit) {
    val route = navigationBridge.currentRoute?.let(::normalizeAppRoute)
    if (route != null && listOf("/account", "/friends", "/clan").any {
            route == it || route.startsWith("$it/")
        }) {
        // Replace the gated destination before remounting GameContent so it
        // cannot request upgrade again. Keep a newer guest-accessible Back route.
        navigationBridge.replace("/")
    }
    cancel()
}

internal fun navigateToRoute(
    navigationBridge: AppNavigationBridge,
    route: String,
    navigate: () -> Unit
) {
    // Safari captures the outgoing page for its edge-swipe preview when pushState runs.
    // Publish first so it stores the screen the player is actually leaving, not the
    // destination that Compose has already painted.
    navigationBridge.publish(route)
    navigate()
}

@Composable
internal fun PlayFlowRejectionDialog(
    code: String,
    message: String,
    onDismiss: () -> Unit,
    onOpenTournament: () -> Unit
) {
    val canOpenTournament = code == "TOURNAMENT_ACTIVE" || code == "TOURNAMENT_ALREADY_ACTIVE"
    ArcadeDialog(
        title = localized(TextKey.PlayActionBlockedTitle),
        subtitle = message,
        onDismissRequest = onDismiss,
        heroIcon = androidx.compose.material.icons.Icons.Rounded.Info,
        heroTone = com.hienthai.fastowin.ui.components.A1HeroTone.BLUE,
        modifier = Modifier.testTag("play_flow_rejection_dialog")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (canOpenTournament) {
                ArcadeActionButton(
                    label = localized(TextKey.Tournament).uppercase(),
                    onClick = onOpenTournament,
                    style = ArcadeActionStyle.GOLD,
                    modifier = Modifier.fillMaxWidth().testTag("play_flow_rejection_open_tournament")
                )
            }
            ArcadeActionButton(
                label = localized(TextKey.Understood).uppercase(),
                onClick = onDismiss,
                style = if (canOpenTournament) ArcadeActionStyle.OUTLINE else ArcadeActionStyle.PRIMARY,
                modifier = Modifier.fillMaxWidth().testTag("play_flow_rejection_dismiss")
            )
        }
    }
}

internal enum class GlobalPrompt {
    PLAY_QUOTA,
    PLAY_FLOW_REJECTION,
    TOURNAMENT_READY,
    PRACTICE_MODE_PICKER,
    PRACTICE_LAUNCHER,
    ROOM_INVITATION,
    TOURNAMENT_INVITATION,
    CHALLENGE_ERROR,
    FRIEND_REQUEST,
    WEB_UPDATE,
    SEASON_SUMMARY,
    PROGRESSION_REWARD,
    REWARDED_AD_REWARD,
    MISSION_REWARD,
    CLAN_EXPERIENCE_REWARD,
    CLAN_QUEST_REWARD,
    TOURNAMENT_REWARD,
    PUSH_OPT_IN
}

internal fun selectGlobalPrompt(
    hasPlayQuotaDialog: Boolean = false,
    hasPlayFlowRejection: Boolean = false,
    hasTournamentReady: Boolean = false,
    hasPracticeModePicker: Boolean = false,
    hasPracticeLauncher: Boolean = false,
    hasRoomInvitation: Boolean,
    hasTournamentInvitation: Boolean,
    hasChallengeError: Boolean,
    hasFriendRequest: Boolean,
    canShowWebUpdate: Boolean,
    canShowSeasonSummary: Boolean,
    canShowProgressionReward: Boolean = false,
    canShowRewardedAdReward: Boolean = false,
    canShowMissionReward: Boolean = false,
    canShowClanExperienceReward: Boolean = false,
    canShowClanQuestReward: Boolean = false,
    canShowTournamentReward: Boolean = false,
    canShowPushOptIn: Boolean = false
): GlobalPrompt? = when {
    hasPlayQuotaDialog -> GlobalPrompt.PLAY_QUOTA
    hasPlayFlowRejection -> GlobalPrompt.PLAY_FLOW_REJECTION
    hasTournamentReady -> GlobalPrompt.TOURNAMENT_READY
    hasPracticeModePicker -> GlobalPrompt.PRACTICE_MODE_PICKER
    hasPracticeLauncher -> GlobalPrompt.PRACTICE_LAUNCHER
    hasRoomInvitation -> GlobalPrompt.ROOM_INVITATION
    hasTournamentInvitation -> GlobalPrompt.TOURNAMENT_INVITATION
    hasChallengeError -> GlobalPrompt.CHALLENGE_ERROR
    hasFriendRequest -> GlobalPrompt.FRIEND_REQUEST
    canShowWebUpdate -> GlobalPrompt.WEB_UPDATE
    canShowSeasonSummary -> GlobalPrompt.SEASON_SUMMARY
    canShowProgressionReward -> GlobalPrompt.PROGRESSION_REWARD
    canShowRewardedAdReward -> GlobalPrompt.REWARDED_AD_REWARD
    canShowMissionReward -> GlobalPrompt.MISSION_REWARD
    canShowClanExperienceReward -> GlobalPrompt.CLAN_EXPERIENCE_REWARD
    canShowClanQuestReward -> GlobalPrompt.CLAN_QUEST_REWARD
    canShowTournamentReward -> GlobalPrompt.TOURNAMENT_REWARD
    canShowPushOptIn -> GlobalPrompt.PUSH_OPT_IN
    else -> null
}

@Composable
internal fun GlobalPromptSlot(
    selectedPrompt: GlobalPrompt?,
    prompt: GlobalPrompt,
    content: @Composable () -> Unit
) {
    if (selectedPrompt == prompt) content()
}

private fun normalizeAppRoute(route: String): String {
    val path = route.trim().substringBefore('?').substringBefore('#')
    val normalized = when {
        path.isBlank() -> "/"
        path.startsWith('/') -> path
        else -> "/$path"
    }
    return normalized.takeUnless { it.length > 1 && it.endsWith('/') } ?: normalized.dropLast(1)
}

private fun profileSectionRoute(section: ProfileSection): String = when (section) {
    ProfileSection.STATISTICS -> "statistics"
    ProfileSection.WALLET -> "wallet"
    ProfileSection.DAILY_CHECK_IN -> "check-in"
    ProfileSection.MISSIONS -> "missions"
    ProfileSection.COLLECTION -> "collection"
    ProfileSection.RECENT_MATCHES -> "matches"
}

private fun profileSectionFromRoute(route: String): ProfileSection? = when (route.lowercase()) {
    "statistics" -> ProfileSection.STATISTICS
    "wallet" -> ProfileSection.WALLET
    "check-in" -> ProfileSection.DAILY_CHECK_IN
    "missions" -> ProfileSection.MISSIONS
    "collection" -> ProfileSection.COLLECTION
    "matches" -> ProfileSection.RECENT_MATCHES
    else -> null
}

private val checkInRouteMonth = Regex("[0-9]{4}-(0[1-9]|1[0-2])")

private fun homeProfileSectionRoute(section: ProfileSection): String? = when (section) {
    ProfileSection.MISSIONS, ProfileSection.DAILY_CHECK_IN -> "/${profileSectionRoute(section)}"
    else -> null
}

private fun isExternalProfileSection(section: ProfileSection): Boolean =
    homeProfileSectionRoute(section) == null

@Composable
internal fun TopLevelTabIfNeeded(
    enabled: Boolean,
    state: com.hienthai.fastowin.state.GameState,
    selected: MainTab,
    friendNotificationCount: Int,
    unclaimedGiftCount: Long = 0,
    onHome: () -> Unit,
    onRooms: () -> Unit,
    onLeaderboard: () -> Unit,
    onClan: () -> Unit,
    onAccount: () -> Unit,
    onNotifications: () -> Unit,
    isRefreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    /** Nội dung riêng bên phải tiêu đề (vd. nhãn mùa ở tab Xếp hạng); khi có thì ẩn tiền tệ và chuông như thiết kế. */
    headerActions: (@Composable RowScope.() -> Unit)? = null,
    /** Tab Tôi trong thiết kế A1 chỉ có tiêu đề và tiền tệ, không có chuông. */
    showHeaderNotifications: Boolean = true,
    content: @Composable (Modifier) -> Unit
) {
    if (!enabled) {
        content(Modifier.fillMaxSize())
        return
    }
    // Consume the IME once above both siblings: otherwise the bottom bar's safeDrawing
    // and the editor's imePadding each reserve the keyboard height, collapsing the form.
    BoxWithConstraints(modifier = Modifier.fillMaxSize().imePadding()) {
        // Landscape IMEs can leave less room than the header and navigation together.
        val compactKeyboard = maxHeight < 320.dp && WindowInsets.ime.getBottom(LocalDensity.current) > 0
        val compactSafeArea = if (compactKeyboard) {
            Modifier.windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
        } else Modifier
        Column(modifier = Modifier.fillMaxSize().then(compactSafeArea)) {
            if (!compactKeyboard) FastToWinHeader(
                title = when (selected) {
                    MainTab.HOME -> ""
                    MainTab.ROOMS -> localized(TextKey.Rooms)
                    MainTab.LEADERBOARD -> localized(TextKey.Leaderboard)
                    MainTab.CLAN -> localized(TextKey.Clan)
                    MainTab.ACCOUNT -> localized(TextKey.TabMe)
                },
                gold = state.profile?.progression?.gold ?: 0,
                gems = state.profile?.progression?.gems ?: 0,
                unreadNotifications = state.unreadNotificationCount,
                onNotifications = onNotifications,
                onBack = null,
                showBalances = headerActions == null,
                showNotifications = headerActions == null && showHeaderNotifications,
                actions = headerActions ?: {
                    if (onRefresh != null) HeaderRefreshAction(isRefreshing = isRefreshing, onRefresh = onRefresh)
                }
            )
            content(Modifier.weight(1f))
            if (!compactKeyboard) FastToWinBottomBar(
                selected = selected,
                friendNotificationCount = friendNotificationCount,
                unclaimedGiftCount = unclaimedGiftCount,
                clanJoinRequestCount = state.currentClan
                    ?.takeIf { it.id == state.profile?.clanId && it.ownerId == state.player.id }
                    ?.joinRequests?.size ?: 0,
                onHome = onHome,
                onRooms = onRooms,
                onLeaderboard = onLeaderboard,
                onClan = onClan,
                onAccount = onAccount
            )
        }
    }
}

/** Splash lúc mở app hiện lâu nhất bấy nhiêu, kể cả khi Home chưa có hồ sơ. */
private const val STARTUP_SPLASH_MAX_MILLIS = 6_000L
