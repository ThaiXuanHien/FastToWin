package com.hienthai.fastowin.server
import com.hienthai.fastowin.server.missions.*
import com.hienthai.fastowin.server.clanrace.*
import com.hienthai.fastowin.server.ads.adMobRoutes

import com.hienthai.fastowin.server.moderation.*
import com.hienthai.fastowin.server.gifts.*
import com.hienthai.fastowin.server.compensation.*
import com.hienthai.fastowin.server.events.*
import com.hienthai.fastowin.server.maintenance.*
import com.hienthai.fastowin.server.admin.AdminService
import com.hienthai.fastowin.server.admin.adminRoutes
import com.hienthai.fastowin.server.admin.adminAssets
import com.hienthai.fastowin.server.avatars.AvatarFrameSource
import com.hienthai.fastowin.server.avatars.avatarFrameRoutes
import com.hienthai.fastowin.server.cardevents.cardEventAdminRoutes
import com.hienthai.fastowin.server.titles.TitleSource
import com.hienthai.fastowin.server.titles.titleRoutes
import com.hienthai.fastowin.server.cardevents.cardEventRoutes
import com.hienthai.fastowin.server.luckywheel.luckyWheelAdminRoutes
import com.hienthai.fastowin.server.luckywheel.luckyWheelRoutes
import com.hienthai.fastowin.server.clanperks.clanPerksRoutes
import com.hienthai.fastowin.server.referrals.referralAdminRoutes
import com.hienthai.fastowin.server.referrals.referralRoutes
import com.hienthai.fastowin.server.announcements.AnnouncementService
import com.hienthai.fastowin.server.announcements.AnnouncementPushDelivery
import com.hienthai.fastowin.server.announcements.UnavailableAnnouncementRepository
import com.hienthai.fastowin.server.announcements.announcementRoutes
import com.hienthai.fastowin.server.announcements.startAnnouncementDelivery
import com.hienthai.fastowin.server.analytics.analyticsRoutes
import com.hienthai.fastowin.protocol.ClientMessage
import com.hienthai.fastowin.protocol.HumanVerificationAction
import com.hienthai.fastowin.protocol.HumanVerificationConfigResponse
import com.hienthai.fastowin.protocol.HUMAN_VERIFICATION_CONFIG_PATH
import com.hienthai.fastowin.protocol.HUMAN_VERIFICATION_FAILED_CODE
import com.hienthai.fastowin.protocol.HUMAN_VERIFICATION_REQUIRED_CODE
import com.hienthai.fastowin.protocol.HUMAN_VERIFICATION_UNAVAILABLE_CODE
import com.hienthai.fastowin.protocol.AuthErrorResponse
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.localization.protocolTextKeyForCode
import com.hienthai.fastowin.protocol.AccountActionResponse
import com.hienthai.fastowin.protocol.AccountSessionsRequest
import com.hienthai.fastowin.protocol.AccountSessionsResponse
import com.hienthai.fastowin.protocol.ChangePasswordRequest
import com.hienthai.fastowin.protocol.DeleteAccountRequest
import com.hienthai.fastowin.protocol.EmailVerificationConfirmRequest
import com.hienthai.fastowin.protocol.EmailVerificationRequest
import com.hienthai.fastowin.protocol.LoginRequest
import com.hienthai.fastowin.protocol.LogoutRequest
import com.hienthai.fastowin.protocol.PasswordResetConfirmRequest
import com.hienthai.fastowin.protocol.PasswordResetRequest
import com.hienthai.fastowin.protocol.ProtocolJson
import com.hienthai.fastowin.protocol.RefreshTokenRequest
import com.hienthai.fastowin.protocol.RevokeAccountSessionRequest
import com.hienthai.fastowin.protocol.RevokeAllAccountSessionsRequest
import com.hienthai.fastowin.protocol.RegisterRequest
import com.hienthai.fastowin.protocol.UpgradeGuestRequest
import com.hienthai.fastowin.protocol.ServerMessage
import com.hienthai.fastowin.protocol.ServiceStatusResponse
import com.hienthai.fastowin.protocol.SESSION_REPLACED_CLOSE_REASON
import com.hienthai.fastowin.protocol.TOURNAMENT_REWARD_PROTOCOL_VERSION
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.CookieEncoding
import io.ktor.http.ContentType
import com.hienthai.fastowin.server.avatars.avatarRoutes
import com.hienthai.fastowin.server.avatars.clanLogoRoutes
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.Application
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.forwardedheaders.XForwardedHeaders
import io.ktor.server.plugins.origin
import io.ktor.server.request.receive
import io.ktor.server.request.path
import io.ktor.server.request.header
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.post
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.DefaultWebSocketServerSession
import io.ktor.server.websocket.pingPeriod
import io.ktor.server.websocket.timeout
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.CloseReason
import io.ktor.websocket.close
import io.ktor.websocket.readText
import io.ktor.websocket.send
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

fun Application.gameModule(
    engine: GameEngine = GameEngine(),
    authService: AuthenticationService = AuthenticationService(InMemoryAuthRepository()),
    environment: String = "dev",
    rateLimiter: RateLimiter = InMemoryRateLimiter(),
    rateLimitPolicies: ServerRateLimitPolicies = ServerRateLimitPolicies(),
    authEmailSender: AuthEmailSender = DisabledAuthEmailSender,
    humanVerifier: TurnstileVerifier = DisabledTurnstileVerifier,
    trustProxyHeaders: Boolean = false,
    connectionLimiter: WebSocketConnectionLimiter = WebSocketConnectionLimiter(),
    admissionLimiter: PlayerAdmissionLimiter = PlayerAdmissionLimiter(),
    serverDrain: ServerDrain = ServerDrain(),
    extraMetrics: () -> String = { "" },
    seasonLifecycleRepository: SeasonLifecycleRepository = NoOpSeasonLifecycleRepository,
    pushReminderService: PushReminderService = NoOpPushReminderService,
    serviceStatusProvider: () -> ServiceStatusResponse = ::serviceStatusFromEnvironment,
    allowedWebOriginsValue: String? = System.getenv("FASTTOWIN_WEB_ORIGINS"),
    websocketPingPeriod: Duration = DEFAULT_WEBSOCKET_PING_PERIOD,
    websocketPongTimeout: Duration = DEFAULT_WEBSOCKET_PONG_TIMEOUT,
    adminService: AdminService? = null,
    announcementService: AnnouncementService = AnnouncementService(UnavailableAnnouncementRepository, adminService),
    announcementPushDelivery: AnnouncementPushDelivery? = null,
    giftService: GiftService = GiftService(UnavailableGiftRepository, adminService, newIntentAllowed = engine::newIntentAllowed),
    giftDeliveryEnabled: Boolean = false,
    maintenanceService: MaintenanceService? = null,
    maintenanceRuntime: MaintenanceRuntime = MaintenanceRuntime(engine, maintenanceService, serviceStatusProvider),
    adMobService: com.hienthai.fastowin.server.ads.AdMobService? = null,
    activityTracker: com.hienthai.fastowin.server.activity.ActivityTracker = com.hienthai.fastowin.server.activity.ActivityTracker(),
    /**
     * SCL-01: an account socket re-validates its access token at most this often instead of on every
     * message (0 = every message). Revocation still closes the socket within this bound, and the
     * presence heartbeat and block sweep keep checking independently.
     */
    socketAuthRecheckMillis: Long = 0L,
    financialSyncService: com.hienthai.fastowin.server.analytics.FinancialSyncService? = null,
    appStoreNotifications: AppStoreNotificationService? = null,
    analyticsService: com.hienthai.fastowin.server.analytics.AnalyticsService? = adminService?.let {
        com.hienthai.fastowin.server.analytics.AnalyticsService(com.hienthai.fastowin.server.analytics.UnavailableAnalyticsRepository, it)
    },
    missionService: MissionService = MissionService(null, adminService),
    cardEventService: com.hienthai.fastowin.server.cardevents.CardEventService = com.hienthai.fastowin.server.cardevents.CardEventService(null),
    cardEventAdminService: com.hienthai.fastowin.server.cardevents.CardEventAdminService =
        com.hienthai.fastowin.server.cardevents.CardEventAdminService(null, adminService),
    luckyWheelService: com.hienthai.fastowin.server.luckywheel.LuckyWheelService = com.hienthai.fastowin.server.luckywheel.LuckyWheelService(null),
    clanPerksService: com.hienthai.fastowin.server.clanperks.ClanPerksService = com.hienthai.fastowin.server.clanperks.ClanPerksService(null),
    luckyWheelAdminService: com.hienthai.fastowin.server.luckywheel.LuckyWheelAdminService =
        com.hienthai.fastowin.server.luckywheel.LuckyWheelAdminService(null, adminService),
    clanRaceService: ClanRaceService = ClanRaceService(null, adminService),
    clanRaceSettlement: ClanRaceSettlement? = null,
    clanRaceDelivery: ClanRaceDelivery? = null,
    rewardEventService: RewardEventService = RewardEventService(UnavailableRewardEventRepository, adminService),
    compensationIncidentService: CompensationIncidentService? = adminService?.let { CompensationIncidentService(giftService.repository, it) },
    compensationRoundService: CompensationRoundService? = adminService?.let { CompensationRoundService(giftService.repository, it) },
    avatarFrameSource: AvatarFrameSource? = adminService?.repository,
    titleSource: TitleSource? = adminService?.repository,
    referralService: com.hienthai.fastowin.server.referrals.ReferralService =
        com.hienthai.fastowin.server.referrals.ReferralService(null, adminService)
) {
    authService.useModerationService(engine.moderationService)
    authService.onEmailVerified(referralService::onEmailVerified)
    // The first policy and restored aborts must be applied before any handler/timer can serve game.
    runBlocking { maintenanceRuntime.refresh() }
    runBlocking { financialSyncService?.initialize() }
    launch { activityTracker.run() }
    launch {
        while (isActive) {
            try { engine.avatarService.cleanupBatch() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { System.err.println("Avatar cleanup unavailable") }
            delay(60_000)
        }
    }
    launch {
        while (isActive) {
            try { engine.cleanupClanChat() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { System.err.println("Clan chat cleanup unavailable") }
            delay(60 * 60_000L)
        }
    }
    financialSyncService?.let { service -> launch {
        while (isActive) {
            try { service.runBatch() }
            catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) { System.err.println("Financial synchronization unavailable") }
            delay(60_000)
        }
    } }
    val isProduction = environment != "dev"
    val allowedWebOrigins = buildAllowedWebOrigins(
        environment = environment,
        configuredOrigins = allowedWebOriginsValue
    )
    val webSessionCookies = WebSessionCookieConfiguration(isProduction)
    val metrics = ServerMetrics()
    // CORS can reject before routing, so incident/event errors/preflights must receive the same no-store policy.
    intercept(io.ktor.server.application.ApplicationCallPipeline.Setup) {
        val path = call.request.path()
        if (path.startsWith("/api/rewarded-ads")) call.response.header(HttpHeaders.CacheControl, "no-store")
        if (path == "/api/announcements" || path.startsWith("/api/announcements/") ||
            path == "/admin/api/announcements" || path.startsWith("/admin/api/announcements/") ||
            path == "/api/events" || path.startsWith("/api/events/") ||
            path == "/admin/api/events" || path.startsWith("/admin/api/events/") ||
            path == "/admin/api/card-events" || path.startsWith("/admin/api/card-events/") ||
            path == "/admin/api/incidents" || path.startsWith("/admin/api/incidents/")) {
            call.response.header(HttpHeaders.CacheControl, "no-store")
        }
        if (path == "/api/announcements" || path.startsWith("/api/announcements/") ||
            path == "/admin/api/announcements" || path.startsWith("/admin/api/announcements/")) {
            call.response.header("X-Content-Type-Options", "nosniff")
        }
        if (adminService == null && (path == "/admin/api/announcements" || path.startsWith("/admin/api/announcements/"))) {
            call.respond(HttpStatusCode.NotFound)
            finish()
        }
    }
    if (trustProxyHeaders) {
        install(XForwardedHeaders)
    }
    install(ContentNegotiation) {
        json(ProtocolJson)
    }
    install(CallLogging) {
        filter { call -> call.request.path() !in QUIET_LOG_PATHS && !call.request.path().startsWith("/admin") && !call.request.path().startsWith("/api/rewarded-ads") }
    }
    install(CORS) {
        allowMethod(HttpMethod.Get)
        allowMethod(HttpMethod.Post)
        allowMethod(HttpMethod.Put)
        allowHeader(HttpHeaders.Authorization)
        allowMethod(HttpMethod.Options)
        allowHeader(HttpHeaders.ContentType)
        // Player announcement requests explicitly avoid caching, including across Web origins.
        allowHeader(HttpHeaders.CacheControl)
        allowHeader(WEB_SESSION_HEADER)
        allowHeader(WEB_CSRF_HEADER)
        if (adminService != null) allowHeader("X-Admin-CSRF")
        adminService?.configuration?.origin?.let { value ->
            val origin = java.net.URI(value)
            allowHost(origin.rawAuthority, schemes = listOf(origin.scheme))
        }
        allowCredentials = true
        allowedWebOrigins.forEach { origin ->
            allowHost(origin.authority, schemes = listOf(origin.scheme))
        }
    }
    install(WebSockets) {
        pingPeriod = websocketPingPeriod
        timeout = websocketPongTimeout
        maxFrameSize = 64 * 1024
    }

    adminService?.let { service -> routing { adminAssets(); adminRoutes(service); moderationRoutes(engine.moderationService) } }
    routing { avatarFrameRoutes(avatarFrameSource) }
    routing { titleRoutes(titleSource) }
    if (adminService != null) analyticsService?.let { service -> routing { analyticsRoutes(service) } }

    routing { adMobRoutes(adMobService, authService, rateLimiter, rateLimitPolicies) }
    routing { storePurchaseRoutes(engine.storePurchaseService, authService, rateLimiter, rateLimitPolicies) }
    appStoreNotifications?.let { service -> routing { appStoreNotificationRoutes(service) } }
    routing { giftRoutes(giftService, authService, adminService != null, rateLimiter) }
    if (adminService != null) compensationIncidentService?.let { service -> routing { compensationIncidentRoutes(service) } }
    if (adminService != null) compensationRoundService?.let { service -> routing { compensationRoundRoutes(service) } }
    routing { missionRoutes(missionService, authService, adminService != null); clanRaceRoutes(clanRaceService,authService,adminService != null) }
    routing { rewardEventRoutes(rewardEventService, adminService != null) }
    routing { cardEventRoutes(cardEventService, authService) }
    if (adminService != null) routing { cardEventAdminRoutes(cardEventAdminService) }
    routing { luckyWheelRoutes(luckyWheelService, authService) }
    routing { clanPerksRoutes(clanPerksService, authService) }
    if (adminService != null) routing { luckyWheelAdminRoutes(luckyWheelAdminService) }
    routing { referralRoutes(referralService, authService, rateLimiter) }
    if (adminService != null) routing { referralAdminRoutes(referralService) }
    routing { announcementRoutes(announcementService, authService, adminService != null) }
    if (adminService != null) maintenanceService?.let { service -> routing { maintenanceRoutes(service) } }
    if (giftDeliveryEnabled) startGiftDelivery(giftService)
    if (giftDeliveryEnabled && clanRaceSettlement != null && clanRaceDelivery != null) startClanRaceDelivery(clanRaceSettlement,clanRaceDelivery)

    announcementPushDelivery?.let { startAnnouncementDelivery(announcementService, it) }

    val connections = ConcurrentHashMap<String, SocketConnection>()
    val presenceStore = engine.presenceStore
    // SCL-05: runs inside Ktor's stop sequence, before the engine closes sockets abruptly.
    monitor.subscribe(io.ktor.server.application.ApplicationStopPreparing) {
        runBlocking {
            withTimeoutOrNull(serverDrain.windowMillis + 2_000) {
                serverDrain.drain(connections.values.toList().map { connection ->
                    suspend { connection.session.close(CloseReason(CloseReason.Codes.GOING_AWAY, SERVER_RESTARTING_CLOSE_REASON)) }
                })
            }
        }
    }

    suspend fun publishPresence(playerId: String, connection: SocketConnection, heartbeat: Boolean = false) {
        val store = presenceStore ?: return
        val socketId = connection.presenceId ?: return
        connection.presenceMutex.withLock {
            if (connection.presenceClosed || connections[playerId] !== connection) return
            val state = engine.localPresence(playerId)
            if (state == com.hienthai.fastowin.protocol.FriendPresence.OFFLINE) return
            if ((heartbeat || connection.lastPublishedPresence != state) && store.renew(playerId, socketId, state)) {
                connection.lastPublishedPresence = state
            }
        }
    }

    launch {
        while (isActive) {
            try { engine.moderationService.cleanup() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { this@gameModule.environment.log.warn("Moderation retention cleanup failed") }
            delay(86_400_000L)
        }
    }

    launch {
        while (isActive) {
            runCatching { seasonLifecycleRepository.maintain() }
                .onFailure { System.err.println("Could not maintain season lifecycle: ${it.message}") }
            delay(SEASON_LIFECYCLE_INTERVAL_MILLIS)
        }
    }

    suspend fun deliver(deliveries: List<Delivery>) {
        if (deliveries.isEmpty()) return
        val suppressions = engine.suppressionsForProjection()
        deliveries.forEach { delivery ->
            val message = sanitizeContent(delivery.message, suppressions)
            val connectedTargets = delivery.recipients?.mapNotNull(connections::get) ?: connections.values.toList()
            val targets = when {
                message is ServerMessage.TournamentRewardResult ->
                    connectedTargets.filter { it.protocolVersion >= TOURNAMENT_REWARD_PROTOCOL_VERSION }
                message.requiresClanChatClient() ->
                    connectedTargets.filter { it.protocolVersion >= com.hienthai.fastowin.protocol.CLAN_CHAT_PROTOCOL_VERSION }
                else -> connectedTargets
            }
            if (targets.isEmpty()) return@forEach
            // SCL-01: encode once per delivery, not once per recipient (a lobby broadcast to N sockets).
            val encoded = ProtocolJson.encodeToString<ServerMessage>(message)
            targets.forEach { connection ->
                try {
                    connection.sendEncoded(encoded)
                } catch (_: Exception) {
                    currentCoroutineContext().ensureActive()
                    // The connection cleanup path will remove stale sockets.
                }
            }
        }
    }

    if (presenceStore != null) {
        // Coalesce pending updates and read current state when processed. Heartbeats and roster
        // polling repair presence if the bounded notification queue is saturated.
        val queue = Channel<String>(256)
        val pending = ConcurrentHashMap.newKeySet<String>()
        engine.enqueuePresenceUpdate = { id ->
            if (pending.add(id) && queue.trySend(id).isFailure) pending.remove(id)
        }
        launch {
            for (id in queue) {
                pending.remove(id)
                try {
                    connections[id]?.let { publishPresence(id, it) }
                    val deliveries = engine.presenceDeliveries(id)
                    withTimeoutOrNull(1_000) { deliver(deliveries) }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    this@gameModule.environment.log.warn("Presence notification failed")
                }
            }
        }
    }

    engine.moderationService.onChatMuteRequested = { messageId, until -> deliver(engine.adminClanChatMute(messageId, until)) }
    val previousSuppressionChanged = engine.moderationService.onSuppressionChanged
    engine.moderationService.onSuppressionChanged = { targetType, targetId ->
        try { previousSuppressionChanged(targetType, targetId) }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { /* Other listeners cannot suppress delivery to connected clients. */ }
        val event = ServerMessage.ContentModerationChanged(targetType, targetId)
        val suppressions = engine.suppressionsForProjection()
        try { deliver(engine.moderationDeliveries(targetType, targetId)) }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { /* Projection on the next read still hides the content. */ }
        connections.entries.filter { it.value.moderationAware && event.readableBy(it.value.protocolVersion) }.forEach { (playerId, connection) ->
            try {
                connection.send(event)
                engine.currentModerationSnapshot(playerId)?.let { connection.send(sanitizeContent(it, suppressions)) }
            }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { /* Socket cleanup handles disconnected clients. */ }
        }
    }

    startMaintenanceRuntime(maintenanceRuntime) { applied ->
        deliver(applied.deliveries)
        if (applied.closeSockets) connections.values.toList().forEach { connection ->
            connection.session.close(CloseReason(CloseReason.Codes.GOING_AWAY, "Server maintenance"))
        }
    }

    launch {
        while (isActive) {
            delay(SESSION_CLEANUP_INTERVAL_MILLIS)
            try {
                // One read for every connected player instead of one transaction per socket.
                val snapshot = connections.entries.toList()
                val blocked = engine.moderationService.blockedAmong(snapshot.map { it.key })
                snapshot.filter { it.key in blocked }.forEach { (_, connection) ->
                    connection.session.close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "Account restricted"))
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { this@gameModule.environment.log.warn("Could not check restricted game sessions") }
            try { authService.cleanupRefreshRecoveries() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { this@gameModule.environment.log.warn("Refresh recovery cleanup failed") }
            deliver(engine.cleanupExpiredSessions())
        }
    }

    launch {
        while (isActive) {
            delay(GAME_TIMER_INTERVAL_MILLIS)
            deliver(engine.advanceTimedGames())
        }
    }

    launch {
        while (isActive) {
            try {
                deliver(engine.advanceScheduledTournaments())
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                org.slf4j.LoggerFactory.getLogger("ScheduledTournaments").error("Scheduled tournament tick failed; will retry", failure)
            }
            delay(1_000)
        }
    }

    launch {
        while (isActive) {
            delay(MATCHMAKING_INTERVAL_MILLIS)
            engine.advanceMatchmaking(::deliver)
        }
    }

    launch {
        while (isActive) {
            runCatching { pushReminderService.sendDueReminders() }
                .onSuccess { delivered ->
                    if (delivered > 0) println("Sent $delivered scheduled push reminder(s).")
                }
                .onFailure { error ->
                    System.err.println("Could not send daily push reminders: ${error.message}")
                }
            delay(PUSH_REMINDER_INTERVAL_MILLIS)
        }
    }

    routing {
        publicMaintenanceStatus(maintenanceRuntime::publicStatus)

        get("/health") { call.respondText("OK") }
        // SCL-05: readiness, unlike liveness, turns 503 while the instance drains before shutdown.
        get("/ready") {
            call.response.header(HttpHeaders.CacheControl, "no-store")
            if (serverDrain.draining) call.respondText("DRAINING", status = HttpStatusCode.ServiceUnavailable)
            else call.respondText("OK")
        }

        get("/internal/metrics") {
            call.response.header(HttpHeaders.CacheControl, "no-store")
            call.respondText(
                metrics.render() + ((rateLimiter as? com.hienthai.fastowin.server.ratelimit.RateLimitRuntime)?.renderMetrics() ?: "") +
                    presenceStore?.renderMetrics().orEmpty() +
                    (authEmailSender as? MeteredAuthEmailSender)?.renderMetrics().orEmpty() +
                    connectionLimiter.renderMetrics() + admissionLimiter.renderMetrics(connections.size) +
                    engine.renderSettlementMetrics() + extraMetrics(),
                ContentType.parse("text/plain; version=0.0.4; charset=utf-8")
            )
        }

        get("/api/content-terms") { call.respond(engine.moderationService.publicTerms()) }
        get(HUMAN_VERIFICATION_CONFIG_PATH) {
            call.response.header(HttpHeaders.CacheControl, "no-store")
            val siteKey = humanVerifier.siteKey
            call.respond(HumanVerificationConfigResponse(enabled = siteKey != null, siteKey = siteKey))
        }
        humanVerificationChallengePage(humanVerifier)
        post("/auth/register") {
            if (call.rejectMaintenanceNewIntent(engine.newIntentAllowed())) return@post
            if (!call.consumeHttpRateLimit(rateLimiter, RateLimitBuckets.REGISTER_IP, call.clientRateLimitKey(), rateLimitPolicies.registerPerIp)) return@post
            val request = call.receiveOrReject<RegisterRequest>() ?: return@post
            if (!call.consumeHttpRateLimit(
                    rateLimiter, RateLimitBuckets.REGISTER_ACCOUNT,
                    stableRateLimitKey(request.email.trim().lowercase()), rateLimitPolicies.registerPerAccount
                )) return@post
            val webSession = call.resolveWebSessionRequest(request.devicePlatform, allowedWebOrigins)
                ?: return@post
            // SEC-07: checked after the cheap rate limits and before the password is hashed.
            if (!call.passHumanVerification(humanVerifier, request.humanVerificationToken, HumanVerificationAction.REGISTER)) return@post
            call.respondAuthResult(
                authService.register(
                    request.email,
                    request.password,
                    request.displayName,
                    request.devicePlatform,
                    request.gender,
                    request.acceptedContentTermsVersion,
                    request.avatarId
                ),
                successStatus = HttpStatusCode.Created,
                webSession = webSession,
                cookieConfiguration = webSessionCookies
            )
        }

        post("/auth/login") {
            if (call.rejectMaintenanceNewIntent(engine.newIntentAllowed())) return@post
            val ipAllowed = call.consumeHttpRateLimit(
                rateLimiter,
                RateLimitBuckets.LOGIN_IP,
                call.clientRateLimitKey(),
                rateLimitPolicies.loginPerIp
            )
            if (!ipAllowed) return@post
            val request = call.receiveOrReject<LoginRequest>() ?: return@post
            val accountAllowed = call.consumeHttpRateLimit(
                rateLimiter,
                RateLimitBuckets.LOGIN_ACCOUNT,
                stableRateLimitKey(request.email.trim().lowercase()),
                rateLimitPolicies.loginPerAccount
            )
            if (!accountAllowed) return@post
            val webSession = call.resolveWebSessionRequest(request.devicePlatform, allowedWebOrigins)
                ?: return@post
            val result = authService.login(request.email, request.password, request.devicePlatform)
            if (result is AuthResult.Success) {
                // A successful login owns the account from this point forward.
                // Closing the previous socket makes the old device return to login immediately.
                val previousConnection = connections[result.session.userId]
                if (previousConnection != null) {
                    try {
                        previousConnection.closeForReplacement()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        connections.remove(result.session.userId, previousConnection)
                    }
                }
            }
            call.respondAuthResult(result, webSession = webSession, cookieConfiguration = webSessionCookies)
        }

        post("/auth/upgrade-guest") {
            if (call.rejectMaintenanceNewIntent(engine.newIntentAllowed())) return@post
            // Upgrading a guest hashes a password too, so it shares the registration allowance.
            if (!call.consumeHttpRateLimit(rateLimiter, RateLimitBuckets.REGISTER_IP, call.clientRateLimitKey(), rateLimitPolicies.registerPerIp)) return@post
            val request = call.receiveOrReject<UpgradeGuestRequest>() ?: return@post
            if (!call.consumeHttpRateLimit(
                    rateLimiter, RateLimitBuckets.REGISTER_ACCOUNT,
                    stableRateLimitKey(request.email.trim().lowercase()), rateLimitPolicies.registerPerAccount
                )) return@post
            val webSession = call.resolveWebSessionRequest(request.devicePlatform, allowedWebOrigins)
                ?: return@post
            if (!call.passHumanVerification(humanVerifier, request.humanVerificationToken, HumanVerificationAction.UPGRADE_GUEST)) return@post
            call.respondAuthResult(
                authService.upgradeGuest(
                    request.resumeToken,
                    request.email,
                    request.password,
                    request.devicePlatform,
                    request.acceptedContentTermsVersion
                ),
                webSession = webSession,
                cookieConfiguration = webSessionCookies
            )
        }

        post("/auth/refresh") {
            val request = call.receiveOrReject<RefreshTokenRequest>() ?: return@post
            val webSession = call.resolveWebSessionRequest(null, allowedWebOrigins) ?: return@post
            val refreshToken = if (webSession) {
                call.request.cookies[webSessionCookies.name].orEmpty()
            } else {
                request.refreshToken
            }
            val result = authService.refresh(refreshToken, request.refreshAttemptSecret.takeUnless { webSession })
            call.respondAuthResult(
                result,
                webSession = webSession,
                cookieConfiguration = webSessionCookies,
                clearCookieOnFailure = webSession
            )
        }

        post("/auth/logout") {
            val request = call.receiveOrReject<LogoutRequest>() ?: return@post
            val webSession = call.resolveWebSessionRequest(null, allowedWebOrigins) ?: return@post
            val refreshToken = if (webSession) {
                call.request.cookies[webSessionCookies.name].orEmpty()
            } else {
                request.refreshToken
            }
            authService.logout(refreshToken, request.refreshAttemptSecret.takeUnless { webSession })
            if (webSession) call.clearWebSessionCookie(webSessionCookies)
            call.respond(HttpStatusCode.NoContent)
        }

        post("/auth/sessions") {
            val request = call.receiveOrReject<AccountSessionsRequest>() ?: return@post
            call.respondAccountSessions(authService.listSessions(request.accessToken))
        }

        post("/auth/sessions/revoke") {
            val request = call.receiveOrReject<RevokeAccountSessionRequest>() ?: return@post
            call.respondAccountAction(
                authService.revokeSession(request.accessToken, request.sessionId)
            )
        }

        post("/auth/sessions/revoke-all") {
            val request = call.receiveOrReject<RevokeAllAccountSessionsRequest>() ?: return@post
            call.respondAccountAction(authService.revokeAllSessions(request.accessToken))
        }

        post("/auth/change-password") {
            val request = call.receiveOrReject<ChangePasswordRequest>() ?: return@post
            call.respondAccountAction(
                authService.changePassword(
                    request.accessToken,
                    request.currentPassword,
                    request.newPassword
                )
            )
        }

        post("/auth/password-reset/request") {
            if (environment != "dev" && !authEmailSender.isConfigured) {
                call.respond(
                    HttpStatusCode.ServiceUnavailable,
                    structuredAuthError(
                        "PASSWORD_RESET_DELIVERY_UNAVAILABLE",
                        legacyFallback("Dịch vụ email chưa được cấu hình.")
                    )
                )
                return@post
            }
            val ipAllowed = call.consumeHttpRateLimit(
                rateLimiter,
                RateLimitBuckets.PASSWORD_RESET_IP,
                call.clientRateLimitKey(),
                rateLimitPolicies.passwordResetPerIp
            )
            if (!ipAllowed) return@post
            val request = call.receiveOrReject<PasswordResetRequest>() ?: return@post
            val accountAllowed = call.consumeHttpRateLimit(
                rateLimiter,
                RateLimitBuckets.PASSWORD_RESET_ACCOUNT,
                stableRateLimitKey(request.email.trim().lowercase()),
                rateLimitPolicies.passwordResetPerAccount
            )
            if (!accountAllowed) return@post
            if (!call.passHumanVerification(humanVerifier, request.humanVerificationToken, HumanVerificationAction.PASSWORD_RESET)) return@post
            val result = authService.requestPasswordReset(request.email)
            if (result is AccountActionResult.Success && result.resetToken != null && authEmailSender.isConfigured) {
                runCatching {
                    authEmailSender.sendPasswordReset(
                        request.email.trim().lowercase(),
                        result.resetToken,
                        resolveNotificationLanguage(request.languageTag)
                    )
                }.onFailure { error ->
                    // Keep the response generic so delivery errors cannot reveal registered accounts.
                    // MeteredAuthEmailSender counts the failure for alerting (EML-03).
                    if (error is EmailDailyLimitReachedException) {
                        System.err.println("Password reset email skipped: daily email allowance reached")
                    } else {
                        System.err.println("Could not send password reset email: ${error.message}")
                    }
                }
            }
            call.respondAccountAction(result, exposeResetToken = environment == "dev")
        }

        post("/auth/password-reset/confirm") {
            val ipAllowed = call.consumeHttpRateLimit(
                rateLimiter,
                RateLimitBuckets.PASSWORD_RESET_CONFIRM_IP,
                call.clientRateLimitKey(),
                rateLimitPolicies.passwordResetConfirmPerIp
            )
            if (!ipAllowed) return@post
            val request = call.receiveOrReject<PasswordResetConfirmRequest>() ?: return@post
            val accountAllowed = call.consumeHttpRateLimit(
                rateLimiter,
                RateLimitBuckets.PASSWORD_RESET_CONFIRM_ACCOUNT,
                stableRateLimitKey(request.email.trim().lowercase()),
                rateLimitPolicies.passwordResetConfirmPerAccount
            )
            if (!accountAllowed) return@post
            call.respondAccountAction(
                authService.resetPassword(request.email, request.resetToken, request.newPassword)
            )
        }

        post("/auth/email-verification/request") {
            if (environment != "dev" && !authEmailSender.isConfigured) {
                call.respond(
                    HttpStatusCode.ServiceUnavailable,
                    structuredAuthError("EMAIL_DELIVERY_UNAVAILABLE", legacyFallback("Dịch vụ email chưa được cấu hình."))
                )
                return@post
            }
            val ipAllowed = call.consumeHttpRateLimit(
                rateLimiter,
                RateLimitBuckets.EMAIL_VERIFICATION_REQUEST_IP,
                call.clientRateLimitKey(),
                rateLimitPolicies.emailVerificationRequestPerIp
            )
            if (!ipAllowed) return@post
            val request = call.receiveOrReject<EmailVerificationRequest>() ?: return@post
            val accountAllowed = call.consumeHttpRateLimit(
                rateLimiter,
                RateLimitBuckets.EMAIL_VERIFICATION_REQUEST_ACCOUNT,
                stableRateLimitKey(request.accessToken),
                rateLimitPolicies.emailVerificationRequestPerAccount
            )
            if (!accountAllowed) return@post
            // The first code after sign-up rides on the challenge solved for the account itself;
            // only resends need a new one.
            val firstSendExempt = request.humanVerificationToken.isNullOrBlank() && humanVerifier.siteKey != null &&
                authService.authenticateAccessToken(request.accessToken)?.let { account ->
                    try {
                        rateLimiter.consume(
                            RateLimitBuckets.EMAIL_VERIFICATION_UNCHALLENGED,
                            stableRateLimitKey(account.userId.toString()),
                            rateLimitPolicies.emailVerificationUnchallengedPerAccount
                        ).allowed
                    } catch (_: RateLimitUnavailableException) { false }
                } == true
            if (!firstSendExempt &&
                !call.passHumanVerification(humanVerifier, request.humanVerificationToken, HumanVerificationAction.EMAIL_VERIFICATION)
            ) return@post
            val result = authService.requestEmailVerification(request.accessToken)
            if (result is AccountActionResult.Success &&
                result.emailVerificationCode != null && result.emailRecipient != null &&
                authEmailSender.isConfigured
            ) {
                try {
                    authEmailSender.sendEmailVerification(
                        result.emailRecipient,
                        result.emailVerificationCode,
                        resolveNotificationLanguage(request.languageTag)
                    )
                } catch (_: EmailDailyLimitReachedException) {
                    System.err.println("Email verification skipped: daily email allowance reached")
                    call.respond(
                        HttpStatusCode.ServiceUnavailable,
                        structuredAuthError("EMAIL_DAILY_LIMIT_REACHED", legacyFallback("Chưa thể gửi email. Vui lòng thử lại sau."))
                    )
                    return@post
                } catch (error: Exception) {
                    System.err.println("Could not send email verification: ${error.message}")
                    call.respond(
                        HttpStatusCode.ServiceUnavailable,
                        structuredAuthError("EMAIL_DELIVERY_FAILED", legacyFallback("Chưa thể gửi email. Vui lòng thử lại sau."))
                    )
                    return@post
                }
            }
            call.respondAccountAction(
                result,
                exposeEmailVerificationCode = environment == "dev"
            )
        }

        post("/auth/email-verification/confirm") {
            val ipAllowed = call.consumeHttpRateLimit(
                rateLimiter,
                RateLimitBuckets.EMAIL_VERIFICATION_CONFIRM_IP,
                call.clientRateLimitKey(),
                rateLimitPolicies.emailVerificationConfirmPerIp
            )
            if (!ipAllowed) return@post
            val request = call.receiveOrReject<EmailVerificationConfirmRequest>() ?: return@post
            val accountAllowed = call.consumeHttpRateLimit(
                rateLimiter,
                RateLimitBuckets.EMAIL_VERIFICATION_CONFIRM_ACCOUNT,
                stableRateLimitKey(request.accessToken),
                rateLimitPolicies.emailVerificationConfirmPerAccount
            )
            if (!accountAllowed) return@post
            call.respondAccountAction(
                authService.confirmEmailVerification(request.accessToken, request.verificationCode)
            )
        }

        post("/auth/delete-account") {
            val request = call.receiveOrReject<DeleteAccountRequest>() ?: return@post
            call.respondAccountAction(authService.deleteAccount(request.accessToken))
        }

        avatarRoutes(engine.avatarService)
        clanLogoRoutes(engine.clanLogoService)

        webSocket("/game") {
            metrics.webSocketOpened()
            if (engine.gameConnectionsClosed()) {
                close(CloseReason(CloseReason.Codes.GOING_AWAY, "Server maintenance"))
                metrics.webSocketClosed()
                return@webSocket
            }
            if (serverDrain.draining) {
                close(CloseReason(CloseReason.Codes.GOING_AWAY, SERVER_RESTARTING_CLOSE_REASON))
                metrics.webSocketClosed()
                return@webSocket
            }
            val clientRateLimitKey = stableRateLimitKey(call.request.origin.remoteHost)
            val connectionLease = connectionLimiter.tryAcquire(clientRateLimitKey)
            if (connectionLease == null) {
                metrics.webSocketRateLimited()
                close(CloseReason(CloseReason.Codes.TRY_AGAIN_LATER, "Too many open connections"))
                metrics.webSocketClosed()
                return@webSocket
            }
            var playerId: String? = null
            var playerRateLimitKey: String? = null
            var accountAccessToken: String? = null
            var socketAccount: AuthenticatedAccount? = null
            var moderationAware = false
            var activityConnectionId: java.util.UUID? = null
            var registeredConnection: SocketConnection? = null
            var presenceHeartbeat: kotlinx.coroutines.Job? = null
            var lastPresenceRequestAt: Long? = null
            var accountCheckedAt: Long? = null
            try {
                for (frame in incoming) {
                    val ipMessageLimit = rateLimiter.consume(
                        RateLimitBuckets.WEBSOCKET_MESSAGE_IP,
                        clientRateLimitKey,
                        rateLimitPolicies.websocketMessagesPerIp
                    )
                    if (!ipMessageLimit.allowed) {
                        metrics.webSocketRateLimited()
                        sendRateLimited(ipMessageLimit)
                        close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "WebSocket rate limit exceeded"))
                        break
                    }
                    if (frame !is Frame.Text) continue
                    metrics.webSocketMessageReceived()
                    val message = runCatching {
                        ProtocolJson.decodeFromString<ClientMessage>(frame.readText())
                    }.getOrElse {
                        metrics.invalidWebSocketMessage()
                        send(ProtocolJson.encodeToString<ServerMessage>(
                            structuredServerError("INVALID_MESSAGE", legacyFallback("Dữ liệu gửi lên không hợp lệ."))
                        ))
                        continue
                    }

                    if (playerId == null) {
                        if (message is ClientMessage.GetContentTerms) {
                            moderationAware = true
                            send(ProtocolJson.encodeToString<ServerMessage>(ServerMessage.ContentTermsData(engine.moderationService.publicTerms())))
                            continue
                        }
                        if (message !is ClientMessage.ConnectGuest && message !is ClientMessage.ConnectAccount) {
                            send(ProtocolJson.encodeToString<ServerMessage>(
                                structuredServerError("AUTH_REQUIRED", legacyFallback("Hãy khởi tạo phiên chơi trước."))
                            ))
                            continue
                        }
                        val protocolVersion = when (message) {
                            is ClientMessage.ConnectGuest -> message.protocolVersion
                            is ClientMessage.ConnectAccount -> message.protocolVersion
                        }
                        if (!com.hienthai.fastowin.protocol.isCompatibleProtocolVersion(protocolVersion)) {
                            send(ProtocolJson.encodeToString<ServerMessage>(
                                structuredServerError("PROTOCOL_MISMATCH", legacyFallback("Phiên bản ứng dụng không tương thích."))
                            ))
                            continue
                        }

                        // #221: a full server asks newcomers to wait; players returning to a room always get in.
                        val resumeToken = when (message) {
                            is ClientMessage.ConnectGuest -> message.resumeToken
                            is ClientMessage.ConnectAccount -> message.resumeToken
                        }
                        if (admissionLimiter.maxPlayers > 0 && !admissionLimiter.admits(
                                connections.size,
                                returningPlayer = connections.size >= admissionLimiter.maxPlayers &&
                                    engine.resumeIdentity(resumeToken)?.let { it.holdsRoom || connections.containsKey(it.playerId) } == true
                            )
                        ) {
                            send(ProtocolJson.encodeToString<ServerMessage>(
                                structuredServerError("SERVER_BUSY", legacyFallback("Máy chủ đang đông người. Ứng dụng sẽ tự thử lại."))
                            ))
                            close(CloseReason(CloseReason.Codes.TRY_AGAIN_LATER, SERVER_BUSY_CLOSE_REASON))
                            break
                        }

                        val connectLimit = try {
                            rateLimiter.consume(RateLimitBuckets.WEBSOCKET_CONNECT_IP, clientRateLimitKey, rateLimitPolicies.websocketConnectPerIp)
                        } catch (_: RateLimitUnavailableException) {
                            sendRateLimitUnavailable()
                            close(CloseReason(CloseReason.Codes.TRY_AGAIN_LATER, "Service temporarily unavailable"))
                            break
                        }
                        if (!connectLimit.allowed) {
                            sendRateLimited(connectLimit)
                            close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "Connection rate limit exceeded"))
                            break
                        }

                        val connected = runCatching {
                            when (message) {
                                is ClientMessage.ConnectGuest ->
                                    engine.connectGuest(message.displayName, message.resumeToken, message.acceptedContentTermsVersion)
                                is ClientMessage.ConnectAccount -> {
                                    val account = authService.authenticateAccessToken(message.accessToken)
                                        ?: throw InvalidAccessTokenException()
                                    if (!account.emailVerified && !account.supportEmailVerificationExempt) throw UnverifiedEmailException()
                                    engine.connectAccount(account, message.resumeToken, message.protocolVersion).also {
                                        accountAccessToken = message.accessToken
                                        socketAccount = account
                                    }
                                }
                            }
                        }.getOrElse { error ->
                            send(ProtocolJson.encodeToString<ServerMessage>(
                                when (error) {
                                    is CancellationException -> throw error
                                    is ModerationException -> ServerMessage.Error(error.code, publicModerationMessage(error.code))
                                    is MaintenanceAdmissionException -> ServerMessage.Error("MAINTENANCE",
                                        com.hienthai.fastowin.localization.LocalizationService(com.hienthai.fastowin.localization.AppLanguage.VIETNAMESE).text(TextKey.MaintenanceDefaultMessage),
                                        messageKey = TextKey.MaintenanceDefaultMessage.name)
                                    is InvalidAccessTokenException -> structuredServerError(
                                        "INVALID_ACCESS_TOKEN",
                                        legacyFallback("Phiên đăng nhập không hợp lệ hoặc đã hết hạn.")
                                    )
                                    is UnverifiedEmailException -> structuredServerError(
                                        "EMAIL_NOT_VERIFIED",
                                        legacyFallback("Vui lòng xác minh email trước khi vào game.")
                                    )
                                    is GuestSignupClosedException -> structuredServerError(
                                        "GUEST_SIGNUP_CLOSED",
                                        legacyFallback("Chế độ chơi khách đã ngừng. Hãy đăng nhập hoặc tạo tài khoản để chơi.")
                                    )
                                    is InvalidResumeTokenException -> structuredServerError(
                                        "INVALID_RESUME_TOKEN",
                                        legacyFallback("Token kết nối lại không hợp lệ.")
                                    )
                                    else -> structuredServerError(
                                        "INVALID_NAME",
                                        error.message ?: legacyFallback("Tên người chơi không hợp lệ.")
                                    )
                                }
                            ))
                            continue
                        }
                        playerId = connected.playerId
                        if (message is ClientMessage.ConnectAccount) {
                            val id = java.util.UUID.randomUUID()
                            activityConnectionId = id
                            activityTracker.connected(id, connected.playerId)
                        }
                        metrics.sessionAuthenticated()
                        playerRateLimitKey = stableRateLimitKey(connected.playerId)
                        val connection = SocketConnection(this, protocolVersion, moderationAware,
                            presenceId = activityConnectionId.takeIf { presenceStore != null })
                        registeredConnection = connection
                        connections.put(connected.playerId, connection)?.closeForReplacement()
                        if (connection.presenceId != null) {
                            publishPresence(connected.playerId, connection)
                            val account = checkNotNull(socketAccount)
                            val accessToken = checkNotNull(accountAccessToken)
                            presenceHeartbeat = launch {
                                while (isActive) {
                                    delay(20_000)
                                    if (connections[connected.playerId] !== connection) break
                                    val active = try {
                                        authService.isSocketSessionActive(account, accessToken)
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (_: Exception) {
                                        // A transient auth storage error cannot authorize another lease.
                                        continue
                                    }
                                    if (!active) {
                                        connection.session.close(CloseReason(CloseReason.Codes.NORMAL, "Account session revoked"))
                                        break
                                    }
                                    publishPresence(connected.playerId, connection, heartbeat = true)
                                }
                            }
                        }
                        connection.send(
                            sanitizeContent(ServerMessage.SessionReady(
                                playerId = connected.playerId,
                                resumeToken = connected.resumeToken,
                                currentGame = connected.currentGame,
                                presenceRefreshSupported = connection.presenceId != null
                            ), engine.suppressionsForProjection())
                        )
                        // Everyone's lobby changes only when a returning host makes a waiting room listed
                        // again; otherwise only this socket needs the list (was a broadcast per connect).
                        val lobbyChanged = engine.hostsListedRoom(connected.playerId)
                        deliver(listOf(Delivery(engine.roomList(), if (lobbyChanged) null else setOf(connected.playerId))))
                        deliver(engine.presenceUpdates(connected.playerId))
                        continue
                    }

                    val activePlayerId = playerId
                    if (message is ClientMessage.GetContentTerms) connections[activePlayerId]
                        ?.takeIf { it.session === this }?.moderationAware = true
                    if (engine.moderationService.isBlocked(activePlayerId)) {
                        send(ProtocolJson.encodeToString<ServerMessage>(ServerMessage.Error("ACCOUNT_BLOCKED", "Account is restricted.")))
                        close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "Account restricted"))
                        break
                    }
                    val activePlayerRateLimitKey = checkNotNull(playerRateLimitKey)
                    val playerMessageLimit = rateLimiter.consume(
                        RateLimitBuckets.WEBSOCKET_MESSAGE_PLAYER,
                        activePlayerRateLimitKey,
                        rateLimitPolicies.websocketMessagesPerPlayer
                    )
                    if (!playerMessageLimit.allowed) {
                        metrics.webSocketRateLimited()
                        sendRateLimited(playerMessageLimit)
                        close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "Player rate limit exceeded"))
                        break
                    }
                    val actionLimit = try {
                        rateLimiter.consumeActionLimit(clientRateLimitKey, activePlayerRateLimitKey, message, rateLimitPolicies)
                    } catch (_: RateLimitUnavailableException) {
                        sendRateLimitUnavailable()
                        continue
                    }
                    if (actionLimit != null) {
                        metrics.webSocketRateLimited()
                        if (message is ClientMessage.ReportContent) {
                            send(ProtocolJson.encodeToString<ServerMessage>(ServerMessage.ContentReportResult(message.request.requestId, errorCode = "REPORT_RATE_LIMITED")))
                            continue
                        }
                        sendRateLimited(
                            actionLimit,
                            requestId = when (message) {
                                is ClientMessage.SelectNumber -> message.requestId
                                is ClientMessage.VerifyStorePurchase -> message.requestId
                                is ClientMessage.SendClanChatMessage -> message.requestId
                                else -> null
                            }
                        )
                        continue
                    }

                    val currentAccountToken = accountAccessToken
                    val checkNow = System.nanoTime()
                    val accountCheckDue = accountCheckedAt?.let { checkNow - it >= socketAuthRecheckMillis * 1_000_000L } ?: true
                    if (currentAccountToken != null && accountCheckDue) {
                        if (authService.authenticateAccessToken(currentAccountToken) != null) accountCheckedAt = checkNow
                        else accountCheckedAt = null
                    }
                    if (currentAccountToken != null && accountCheckedAt == null) {
                        send(ProtocolJson.encodeToString<ServerMessage>(
                            structuredServerError(
                                "INVALID_ACCESS_TOKEN",
                                legacyFallback("Phiên đăng nhập không hợp lệ hoặc đã hết hạn.")
                            )
                        ))
                        close(CloseReason(CloseReason.Codes.NORMAL, "Account session revoked"))
                        break
                    }
                    if (message is ClientMessage.GetPresence) {
                        val connection = registeredConnection ?: continue
                        if (connection.presenceId == null || connections[activePlayerId] !== connection ||
                            !message.requestId.matches(PRESENCE_REQUEST_ID)) continue
                        val now = System.nanoTime()
                        if (lastPresenceRequestAt?.let { now - it < 10_000_000_000L } == true) continue
                        lastPresenceRequestAt = now
                        val snapshot = try {
                            engine.presenceSnapshot(activePlayerId, message)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            null
                        }
                        if (snapshot != null && connections[activePlayerId] === connection) connection.send(snapshot)
                        continue
                    }
                    deliver(engine.handle(activePlayerId, message))
                }
            } finally {
                metrics.webSocketClosed()
                connectionLease.release()
                kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                    presenceHeartbeat?.cancelAndJoin()
                    val connection = registeredConnection
                    val socketId = connection?.presenceId
                    val id = playerId
                    if (presenceStore != null && connection != null && socketId != null && id != null) {
                        connection.presenceMutex.withLock {
                            connection.presenceClosed = true
                            presenceStore.revoke(id, socketId)
                        }
                    }
                    activityConnectionId?.let { activityTracker.disconnected(it) }
                }
                playerId?.let { id ->
                    val connection = connections[id]
                    if (connection?.session === this && connections.remove(id, connection)) {
                        deliver(engine.markDisconnected(id))
                    }
                }
            }
        }
    }
}

private fun ApplicationCall.clientRateLimitKey(): String =
    stableRateLimitKey(request.origin.remoteHost)

/** SEC-07: answers the call and returns false unless the Turnstile token passes (or Turnstile is off). */
private suspend fun ApplicationCall.passHumanVerification(
    verifier: TurnstileVerifier,
    token: String?,
    action: HumanVerificationAction
): Boolean {
    if (verifier.siteKey == null) return true
    if (token.isNullOrBlank()) {
        respond(HttpStatusCode.BadRequest, structuredAuthError(
            HUMAN_VERIFICATION_REQUIRED_CODE, legacyFallback("Vui lòng xác minh bạn không phải robot.")
        ))
        return false
    }
    return when (verifier.verify(token, action, request.origin.remoteHost)) {
        TurnstileOutcome.PASSED -> true
        TurnstileOutcome.REJECTED -> {
            respond(HttpStatusCode.Forbidden, structuredAuthError(
                HUMAN_VERIFICATION_FAILED_CODE, legacyFallback("Xác minh không thành công. Vui lòng thử lại.")
            ))
            false
        }
        TurnstileOutcome.UNAVAILABLE -> {
            respond(HttpStatusCode.ServiceUnavailable, structuredAuthError(
                HUMAN_VERIFICATION_UNAVAILABLE_CODE, legacyFallback("Chưa thể xác minh lúc này. Vui lòng thử lại sau.")
            ))
            false
        }
    }
}

private suspend fun ApplicationCall.consumeHttpRateLimit(
    rateLimiter: RateLimiter,
    bucket: String,
    key: String,
    policy: RateLimitPolicy
): Boolean {
    val result = try { rateLimiter.consume(bucket, key, policy) } catch (_: RateLimitUnavailableException) {
        respond(HttpStatusCode.ServiceUnavailable, AuthErrorResponse(
            code = "RATE_LIMIT_UNAVAILABLE", message = legacyFallback("Dịch vụ tạm thời không khả dụng."),
            messageKey = TextKey.ServerUnavailable.name
        ))
        return false
    }
    if (result.allowed) return true
    val retryAfterSeconds = result.retryAfterSeconds()
    response.header(HttpHeaders.RetryAfter, retryAfterSeconds.toString())
    respond(
        HttpStatusCode.TooManyRequests,
        AuthErrorResponse(
            code = "RATE_LIMITED",
            message = legacyFallback("Bạn thao tác quá nhanh. Vui lòng thử lại sau $retryAfterSeconds giây."),
            messageKey = TextKey.ServerRateLimited.name,
            messageArgs = mapOf("seconds" to retryAfterSeconds.toString())
        )
    )
    return false
}

private suspend fun RateLimiter.consumeActionLimit(
    clientKey: String,
    playerKey: String,
    message: ClientMessage,
    policies: ServerRateLimitPolicies
): RateLimitResult? {
    return when (message) {
        is ClientMessage.ReportContent -> consume("content-report-ip", clientKey, policies.reportPerIp).takeUnless(RateLimitResult::allowed)
        is ClientMessage.CreateRoom -> consume(
            RateLimitBuckets.CREATE_ROOM_PLAYER,
            playerKey,
            policies.createRoomPerPlayer
        ).takeUnless(RateLimitResult::allowed) ?: consume(
            RateLimitBuckets.CREATE_ROOM_IP,
            clientKey,
            policies.createRoomPerIp
        ).takeUnless(RateLimitResult::allowed)

        is ClientMessage.JoinRoom -> {
            consume(
                RateLimitBuckets.JOIN_ROOM_PLAYER,
                playerKey,
                policies.joinRoomPerPlayer
            ).takeUnless(RateLimitResult::allowed) ?: consume(
                RateLimitBuckets.JOIN_ROOM_IP,
                clientKey,
                policies.joinRoomPerIp
            ).takeUnless(RateLimitResult::allowed) ?: consume(
                RateLimitBuckets.JOIN_ROOM_IP_AND_ROOM,
                stableRateLimitKey("$clientKey:${message.roomId}"),
                policies.joinRoomPerIpAndRoom
            ).takeUnless(RateLimitResult::allowed)
        }

        is ClientMessage.SelectNumber -> consume(
            RateLimitBuckets.SELECT_NUMBER_PLAYER,
            playerKey,
            policies.selectNumberPerPlayer
        ).takeUnless(RateLimitResult::allowed) ?: consume(
            RateLimitBuckets.SELECT_NUMBER_IP,
            clientKey,
            policies.selectNumberPerIp
        ).takeUnless(RateLimitResult::allowed)

        is ClientMessage.UpdateAvatar, is ClientMessage.UploadClanLogo -> consume(
            RateLimitBuckets.AVATAR_PLAYER, playerKey, policies.avatarPerPlayer
        ).takeUnless(RateLimitResult::allowed) ?: consume(
            RateLimitBuckets.AVATAR_IP, clientKey, policies.avatarPerIp
        ).takeUnless(RateLimitResult::allowed)

        is ClientMessage.SendClanChatMessage -> consume(
            RateLimitBuckets.CLAN_CHAT_BURST_PLAYER, playerKey, policies.clanChatBurstPerPlayer
        ).takeUnless(RateLimitResult::allowed) ?: consume(
            RateLimitBuckets.CLAN_CHAT_MINUTE_PLAYER, playerKey, policies.clanChatPerMinutePerPlayer
        ).takeUnless(RateLimitResult::allowed)

        is ClientMessage.VerifyStorePurchase -> consume(
            RateLimitBuckets.VERIFY_PURCHASE_PLAYER,
            playerKey,
            policies.verifyPurchasePerPlayer
        ).takeUnless(RateLimitResult::allowed) ?: consume(
            RateLimitBuckets.VERIFY_PURCHASE_IP,
            clientKey,
            policies.verifyPurchasePerIp
        ).takeUnless(RateLimitResult::allowed)

        else -> null
    }
}

private suspend fun DefaultWebSocketServerSession.sendRateLimitUnavailable() {
    send(ProtocolJson.encodeToString<ServerMessage>(ServerMessage.Error(
        code = "RATE_LIMIT_UNAVAILABLE", message = legacyFallback("Dịch vụ tạm thời không khả dụng."),
        messageKey = TextKey.ServerUnavailable.name
    )))
}

private suspend fun DefaultWebSocketServerSession.sendRateLimited(
    result: RateLimitResult,
    requestId: String? = null
) {
    val retryAfterSeconds = result.retryAfterSeconds()
    send(ProtocolJson.encodeToString<ServerMessage>(
        ServerMessage.Error(
            code = "RATE_LIMITED",
            message = legacyFallback("Bạn thao tác quá nhanh. Vui lòng thử lại sau $retryAfterSeconds giây."),
            requestId = requestId,
            messageKey = TextKey.ServerRateLimited.name,
            messageArgs = mapOf("seconds" to retryAfterSeconds.toString())
        )
    ))
}

private fun RateLimitResult.retryAfterSeconds(): Long =
    ((retryAfterMillis + 999L) / 1_000L).coerceAtLeast(1L)

private class InvalidAccessTokenException : RuntimeException()
private class UnverifiedEmailException : RuntimeException()

private suspend inline fun <reified T : Any> ApplicationCall.receiveOrReject(): T? =
    runCatching { receive<T>() }.getOrElse {
        respond(
            HttpStatusCode.BadRequest,
            structuredAuthError("INVALID_REQUEST", legacyFallback("Dữ liệu gửi lên không hợp lệ."))
        )
        null
    }

private suspend fun ApplicationCall.respondAuthResult(
    result: AuthResult,
    successStatus: HttpStatusCode = HttpStatusCode.OK,
    webSession: Boolean = false,
    cookieConfiguration: WebSessionCookieConfiguration? = null,
    clearCookieOnFailure: Boolean = false
) {
    when (result) {
        is AuthResult.Success -> {
            response.header(HttpHeaders.CacheControl, "no-store")
            if (webSession) {
                val configuration = requireNotNull(cookieConfiguration)
                setWebSessionCookie(configuration, result.session)
                respond(successStatus, result.session.copy(refreshToken = ""))
            } else {
                respond(successStatus, result.session)
            }
        }
        is AuthResult.Failure -> {
            if (clearCookieOnFailure && cookieConfiguration != null) {
                clearWebSessionCookie(cookieConfiguration)
            }
            respond(
                when (result.code) {
                    "EMAIL_ALREADY_EXISTS" -> HttpStatusCode.Conflict
                    "INVALID_CREDENTIALS", "INVALID_REFRESH_TOKEN", "INVALID_GUEST_SESSION" ->
                        HttpStatusCode.Unauthorized
                    "DATABASE_REQUIRED" -> HttpStatusCode.ServiceUnavailable
                    else -> HttpStatusCode.BadRequest
                },
                structuredAuthError(result.code, result.message)
            )
        }
    }
}

private data class WebSessionCookieConfiguration(val production: Boolean) {
    val name: String = if (production) "__Host-fasttowin_refresh" else "fasttowin_refresh_dev"
}

private fun buildAllowedWebOrigins(
    environment: String,
    configuredOrigins: String?
): List<AllowedWebOrigin> {
    val configured = parseAllowedWebOrigins(configuredOrigins, requireHttps = environment != "dev")
    if (environment != "dev") return configured
    return (configured + DEV_WEB_ORIGINS).distinct()
}

private suspend fun ApplicationCall.resolveWebSessionRequest(
    devicePlatform: String?,
    allowedOrigins: List<AllowedWebOrigin>
): Boolean? {
    val hasWebHeader = request.header(WEB_SESSION_HEADER) == WEB_SESSION_HEADER_VALUE
    val isWebPlatform = devicePlatform?.trim()?.equals("web", ignoreCase = true) == true
    if (isWebPlatform && !hasWebHeader) {
        rejectWebSessionRequest()
        return null
    }
    if (!hasWebHeader) return false

    val origin = request.header(HttpHeaders.Origin)
    val csrfHeader = request.header(WEB_CSRF_HEADER)
    val allowed = origin != null &&
        csrfHeader == WEB_CSRF_HEADER_VALUE &&
        allowedOrigins.any { "${it.scheme}://${it.authority}".equals(origin, ignoreCase = true) }
    if (!allowed) {
        rejectWebSessionRequest()
        return null
    }
    return true
}

private suspend fun ApplicationCall.rejectWebSessionRequest() {
    respond(
        HttpStatusCode.Forbidden,
        structuredAuthError(
            code = "INVALID_WEB_SESSION_REQUEST",
            message = legacyFallback("Yêu cầu phiên Web không hợp lệ. Vui lòng tải lại trang.")
        )
    )
}

private fun ApplicationCall.setWebSessionCookie(
    configuration: WebSessionCookieConfiguration,
    session: com.hienthai.fastowin.protocol.AuthSessionResponse
) {
    val maxAgeSeconds = ((session.refreshExpiresAtEpochMillis - System.currentTimeMillis()) / 1_000L)
        .coerceAtLeast(1L)
    response.cookies.append(
        name = configuration.name,
        value = session.refreshToken,
        encoding = CookieEncoding.RAW,
        maxAge = maxAgeSeconds,
        path = "/",
        secure = configuration.production,
        httpOnly = true,
        extensions = mapOf("SameSite" to "Strict")
    )
}

private fun ApplicationCall.clearWebSessionCookie(configuration: WebSessionCookieConfiguration) {
    response.cookies.append(
        name = configuration.name,
        value = "",
        encoding = CookieEncoding.RAW,
        maxAge = 0,
        path = "/",
        secure = configuration.production,
        httpOnly = true,
        extensions = mapOf("SameSite" to "Strict")
    )
}

private const val WEB_SESSION_HEADER = "X-FastToWin-Web-Session"
private const val WEB_SESSION_HEADER_VALUE = "1"
private const val WEB_CSRF_HEADER = "X-FastToWin-CSRF"
private const val WEB_CSRF_HEADER_VALUE = "1"
private val DEV_WEB_ORIGINS = listOf(
    AllowedWebOrigin("localhost:8081", "http"),
    AllowedWebOrigin("localhost:8082", "http"),
    AllowedWebOrigin("127.0.0.1:8081", "http"),
    AllowedWebOrigin("127.0.0.1:8082", "http")
)
private val QUIET_LOG_PATHS = setOf("/health", "/internal/metrics")

private suspend fun ApplicationCall.respondAccountAction(
    result: AccountActionResult,
    exposeResetToken: Boolean = false,
    exposeEmailVerificationCode: Boolean = false
) {
    when (result) {
        is AccountActionResult.Success -> respond(
            HttpStatusCode.OK,
            AccountActionResponse(
                message = result.message,
                devResetToken = result.resetToken.takeIf { exposeResetToken },
                devEmailVerificationCode = result.emailVerificationCode
                    .takeIf { exposeEmailVerificationCode },
                emailVerified = result.emailVerified,
                messageKey = result.messageKey,
                messageArgs = result.messageArgs
            )
        )
        is AccountActionResult.Failure -> respond(
            when (result.code) {
                "INVALID_ACCESS_TOKEN" -> HttpStatusCode.Unauthorized
                else -> HttpStatusCode.BadRequest
            },
            structuredAuthError(result.code, result.message)
        )
    }
}

private suspend fun ApplicationCall.respondAccountSessions(result: AccountSessionsResult) {
    when (result) {
        is AccountSessionsResult.Success -> respond(
            HttpStatusCode.OK,
            AccountSessionsResponse(result.sessions)
        )
        is AccountSessionsResult.Failure -> respond(
            HttpStatusCode.Unauthorized,
            structuredAuthError(result.code, result.message)
        )
    }
}

private class SocketConnection(
    val session: io.ktor.server.websocket.DefaultWebSocketServerSession,
    val protocolVersion: Int,
    @Volatile var moderationAware: Boolean = false,
    val presenceId: java.util.UUID? = null
) {
    private val sendMutex = Mutex()
    val presenceMutex = Mutex()
    var lastPublishedPresence: com.hienthai.fastowin.protocol.FriendPresence? = null
    var presenceClosed = false

    suspend fun send(message: ServerMessage) = sendEncoded(ProtocolJson.encodeToString<ServerMessage>(message))

    suspend fun sendEncoded(text: String) = sendMutex.withLock {
        session.send(text)
    }

    suspend fun closeForReplacement() {
        session.close(CloseReason(CloseReason.Codes.NORMAL, SESSION_REPLACED_CLOSE_REASON))
    }
}

internal const val SERVER_RESTARTING_CLOSE_REASON = "Server restarting"
private const val SESSION_CLEANUP_INTERVAL_MILLIS = 5_000L
private val PRESENCE_REQUEST_ID = Regex("[A-Za-z0-9_-]{1,64}")
internal const val GAME_TIMER_INTERVAL_MILLIS = 250L
private const val MATCHMAKING_INTERVAL_MILLIS = 1_000L
private const val PUSH_REMINDER_INTERVAL_MILLIS = 15L * 60L * 1_000L
private const val SEASON_LIFECYCLE_INTERVAL_MILLIS = 60_000L
private val DEFAULT_WEBSOCKET_PING_PERIOD = 10.seconds
private val DEFAULT_WEBSOCKET_PONG_TIMEOUT = 8.seconds

internal fun serviceStatusFromEnvironment(): ServiceStatusResponse {
    val maintenance = System.getenv("FASTTOWIN_MAINTENANCE")
        ?.trim()
        ?.equals("true", ignoreCase = true) == true
    val configuredMessage = System.getenv("FASTTOWIN_MAINTENANCE_MESSAGE")
        ?.trim()
        ?.takeIf(String::isNotEmpty)
    return ServiceStatusResponse(
        maintenance = maintenance,
        message = configuredMessage.takeIf { maintenance },
        pollAfterSeconds = if (maintenance) 60 else 30
    )
}

private fun structuredAuthError(
    code: String,
    message: String,
    messageArgs: Map<String, String> = emptyMap()
) = AuthErrorResponse(
    code = code,
    message = message,
    messageKey = protocolTextKeyForCode(code)?.name,
    messageArgs = messageArgs
)

private fun structuredServerError(
    code: String,
    message: String,
    requestId: String? = null,
    messageArgs: Map<String, String> = emptyMap()
) = ServerMessage.Error(
    code = code,
    message = message,
    requestId = requestId,
    messageKey = protocolTextKeyForCode(code)?.name,
    messageArgs = messageArgs
)
