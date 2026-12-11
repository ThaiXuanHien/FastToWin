package com.hienthai.fastowin.server

import com.hienthai.fastowin.server.avatars.*
import com.hienthai.fastowin.server.admin.AdminAlertSink
import com.hienthai.fastowin.server.admin.AdminConfiguration
import com.hienthai.fastowin.server.admin.AdminPublishLimits
import com.hienthai.fastowin.server.admin.AdminService
import com.hienthai.fastowin.server.admin.InMemoryAdminRepository
import com.hienthai.fastowin.server.announcements.AnnouncementService
import com.hienthai.fastowin.server.announcements.AnnouncementPushDelivery
import com.hienthai.fastowin.server.maintenance.*
import com.hienthai.fastowin.server.presence.PresenceStore
import com.hienthai.fastowin.server.presence.RedisPresenceStore
import com.hienthai.fastowin.server.presence.presenceConfiguration
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import kotlinx.coroutines.runBlocking

fun main() {
    val environment = System.getenv("FASTTOWIN_ENV")?.lowercase() ?: "dev"
    require(environment in setOf("dev", "prod")) {
        "FASTTOWIN_ENV must be either 'dev' or 'prod'."
    }
    if (environment == "prod") validateProductionEnvironment()
    val host = System.getenv("SERVER_HOST") ?: "0.0.0.0"
    val port = System.getenv("PORT")?.toIntOrNull() ?: 8080
    val trustProxyHeaders = System.getenv("FASTTOWIN_TRUST_PROXY_HEADERS")
        ?.equals("true", ignoreCase = true) == true
    val adminConfiguration = AdminConfiguration.fromEnvironment(environment)
    val avatarConfiguration = AvatarStorageConfiguration.fromEnvironment()
    val databaseSettings = DatabaseSettings.fromEnvironment(environment)
    avatarConfiguration.validateDatabase(databaseSettings != null)
    val adMobConfiguration = com.hienthai.fastowin.server.ads.AdMobConfiguration.fromEnvironment(environment, databaseSettings != null)
    val database = databaseSettings?.let(DatabaseRuntime::open)
    val avatarObjects = try { avatarConfiguration.r2?.let(S3AvatarObjectStore::open) }
        catch (failure: Throwable) { database?.close(); throw failure }
    val rateLimitRuntime = try { com.hienthai.fastowin.server.ratelimit.openRateLimitRuntime() }
        catch (failure: Throwable) {
            try { avatarObjects?.close() } catch (_: Throwable) { /* Preserve the startup failure. */ }
            finally { try { database?.close() } catch (_: Throwable) { /* Preserve the startup failure. */ } }
            throw failure
        }
    var presenceStore: PresenceStore? = null
    try {
        presenceStore = presenceConfiguration(System.getenv()) { java.nio.file.Files.readString(java.nio.file.Path.of(it)) }
            ?.let { RedisPresenceStore(it) }
        val (adminService, moderationService) = createModerationRuntime(database, adminConfiguration, rateLimitRuntime)
        val authService = AuthenticationService(database?.authRepository ?: InMemoryAuthRepository(), moderationService = moderationService)
        adminService?.accountEraser = authService::deleteAccountById
        val authEmailSender = MeteredAuthEmailSender(
            configuredAuthEmailSender(),
            database?.emailDailyBudget ?: InMemoryEmailDailyBudget(),
            EmailDeliverySettings.fromEnvironment()
        )
        val identityRepository = database?.identityRepository ?: InMemoryGuestIdentityRepository()
        val matchResultRepository = database?.matchResultRepository ?: NoOpMatchResultRepository
        val playerProfileRepository = database?.playerProfileRepository ?: NoOpPlayerProfileRepository
        val avatarService = AvatarService(database?.avatarRepository ?: ProfileAvatarRepository(playerProfileRepository),
            avatarObjects, objectWrites = avatarConfiguration.mode == AvatarStorageMode.R2,
            publicationAllowed = { moderationService.requireContentTerms(it) },
            contentSuppressed = { id, revision -> moderationService.isSuppressed(com.hienthai.fastowin.protocol.UgcTargetType.PLAYER_AVATAR, id, revision) })
        val clanLogoService = database?.let { db ->
            com.hienthai.fastowin.server.avatars.ClanLogoService(
                AvatarService(db.clanLogoRepository, avatarObjects, objectWrites = avatarConfiguration.mode == AvatarStorageMode.R2,
                    normalizer = com.hienthai.fastowin.server.avatars.ClanLogoService.normalizer(),
                    contentSuppressed = { id, revision -> moderationService.isSuppressed(com.hienthai.fastowin.protocol.UgcTargetType.CLAN_LOGO, id, revision) },
                    keyPrefix = com.hienthai.fastowin.server.avatars.ClanLogoService.KEY_PREFIX),
                db.clanLogoRepository)
        }
        val leaderboardRepository = database?.leaderboardRepository ?: NoOpLeaderboardRepository
        val friendRepository = database?.friendRepository ?: NoOpFriendRepository
        val notificationRepository = database?.notificationRepository ?: NoOpNotificationRepository
        val activeRoomRepository = database?.activeRoomRepository ?: NoOpActiveRoomRepository
        val tournamentRepository = database?.tournamentRepository ?: InMemoryTournamentRepository()
        val clanRepository = database?.clanRepository ?: NoOpClanRepository
        val seasonLifecycleRepository = database?.seasonLifecycleRepository ?: NoOpSeasonLifecycleRepository
        val storage = if (database == null) "memory" else "postgresql"
        val storePurchaseVerifier = configuredStorePurchaseVerifier(environment)
        val playQuotaRepository = database?.playQuotaRepository ?: InMemoryPlayQuotaRepository()
        val adMobRepository = database?.adMobRepository ?: com.hienthai.fastowin.server.ads.InMemoryAdMobRepository(playQuotaRepository)
        val rewardedAdVerifier = configuredRewardedAdVerifier(environment, adMobConfiguration?.let { com.hienthai.fastowin.server.ads.AdMobRewardedAdVerifier(adMobRepository) })
        val rewardedAdAvailability = configuredRewardedAdAvailability(environment, adMobConfiguration != null)
        val pushNotificationService = FirebasePushNotificationService()
        val pushReminderService = if (database == null) {
            NoOpPushReminderService
        } else {
            CompositePushReminderService(listOf(
                DailyPushReminderService(playerProfileRepository, pushNotificationService),
                ScheduledPushReminderService(playerProfileRepository, pushNotificationService),
                com.hienthai.fastowin.server.cardevents.CardEventPushReminderService(
                    database.cardEventRepository, playerProfileRepository, pushNotificationService)
            ))
        }
        val storePurchaseService = StorePurchaseService(playerProfileRepository, storePurchaseVerifier)
        val financialSync = database?.let {
            val configured = com.hienthai.fastowin.server.analytics.configuredFinancialSource()
            com.hienthai.fastowin.server.analytics.FinancialSyncService(it.financialSyncRepository,
                configured?.first, configured?.second)
        }
        val engine = GameEngine(
            identityRepository,
            matchResultRepository,
            playerProfileRepository,
            leaderboardRepository,
            friendRepository,
            activeRoomRepository,
            notificationRepository,
            tournamentRepository,
            clanRepository,
            pushNotificationService,
            storePurchaseService = storePurchaseService,
            avatarService = avatarService,
            moderationService = moderationService,
            playQuotaRepository = playQuotaRepository,
            testAccountDirectory = database?.testAccountDirectory ?: TestAccountDirectory.NONE,
            rewardedAdVerifier = rewardedAdVerifier,
            rewardedAdAvailability = rewardedAdAvailability,
            storeSandboxEnabled = environment == "dev",
            eventRewardSource = database?.rewardEventRepository ?: com.hienthai.fastowin.server.events.NoRewardEventSource,
            presenceStore = presenceStore,
            productionPresenceFailClosed = environment == "prod",
            clanChatRepository = database?.clanChatRepository ?: InMemoryClanChatRepository(),
            clanLogoService = clanLogoService ?: com.hienthai.fastowin.server.avatars.inMemoryClanLogoService(clanRepository),
            tournamentReadyWindowMillis = TOURNAMENT_READY_WINDOW_MILLIS,
            botMatchWaitMillis = botMatchWaitMillis(System.getenv("FASTTOWIN_BOT_MATCH_WAIT_SECONDS")),
            guestSignupEnabled = guestSignupEnabled(environment, System.getenv("FASTTOWIN_GUEST_SIGNUP")),
            rankedPlayLimit = System.getenv("FASTTOWIN_RANKED_PLAY_LIMIT")?.trim()?.lowercase() == "true"
        )
        runBlocking {
            seasonLifecycleRepository.maintain()
            engine.restoreActiveRooms()
        }
        val environmentStatus = serviceStatusFromEnvironment()
        val maintenanceService = MaintenanceService(database?.maintenanceRepository ?: UnavailableMaintenanceRepository,
            adminService, environmentOverride = environmentStatus.maintenance,
            environmentMessageVi = environmentStatus.message, environmentMessageEn = environmentStatus.message)
        // Memory/dev operation still uses environment policy; durable admin controls explicitly return 503.
        val maintenanceRuntime = MaintenanceRuntime(engine, maintenanceService.takeIf { database != null }, ::serviceStatusFromEnvironment)

        val humanVerifier = configuredTurnstileVerifier()
        val emailDelivery = if (authEmailSender.isConfigured) configuredAuthEmailProvider().name.lowercase() else "disabled"
        println(
            "Starting Fast To Win server: environment=$environment, host=$host, port=$port, " +
                "storage=$storage, email=$emailDelivery, turnstile=${if (humanVerifier.siteKey != null) "enabled" else "disabled"}"
        )
        embeddedServer(Netty, host = host, port = port) {
            gameModule(
                engine = engine,
                rateLimiter = rateLimitRuntime,
                rateLimitPolicies = serverRateLimitPolicies(environment),
                authService = authService,
                authEmailSender = authEmailSender,
                humanVerifier = humanVerifier,
                environment = environment,
                trustProxyHeaders = trustProxyHeaders,
                connectionLimiter = WebSocketConnectionLimiter.fromEnvironment(),
                admissionLimiter = PlayerAdmissionLimiter.fromEnvironment(),
                socketAuthRecheckMillis = if (database == null) 0L else HOT_READ_CACHE_MILLIS,
                serverDrain = ServerDrain.fromEnvironment(),
                extraMetrics = { database?.renderPoolMetrics().orEmpty() },
                seasonLifecycleRepository = seasonLifecycleRepository,
                pushReminderService = pushReminderService,
                adminService = adminService,
                avatarFrameSource = database?.adminRepository ?: adminService?.repository,
                titleSource = database?.adminRepository ?: adminService?.repository,
                announcementService = AnnouncementService(notificationRepository.announcements, adminService,
                    pushConfigured = { pushNotificationService.announcementConfigured }),
                announcementPushDelivery = database?.let {
                    AnnouncementPushDelivery(notificationRepository.announcements, pushNotificationService)
                },
                analyticsService = adminService?.let { com.hienthai.fastowin.server.analytics.AnalyticsService(
                    database?.analyticsRepository ?: com.hienthai.fastowin.server.analytics.UnavailableAnalyticsRepository, it) },
                activityTracker = com.hienthai.fastowin.server.activity.ActivityTracker(
                    database?.activityRepository ?: com.hienthai.fastowin.server.activity.UnavailableActivityRepository),
                financialSyncService = financialSync,
                appStoreNotifications = configuredAppStoreNotifications(database?.storeRefundRepository),
                giftService = com.hienthai.fastowin.server.gifts.GiftService(database?.giftRepository ?: com.hienthai.fastowin.server.gifts.UnavailableGiftRepository, adminService, newIntentAllowed = engine::newIntentAllowed),
                compensationIncidentService = adminService?.let { com.hienthai.fastowin.server.compensation.CompensationIncidentService(
                    database?.giftRepository ?: com.hienthai.fastowin.server.gifts.UnavailableGiftRepository, it) },
                compensationRoundService = adminService?.let { com.hienthai.fastowin.server.compensation.CompensationRoundService(
                    database?.giftRepository ?: com.hienthai.fastowin.server.gifts.UnavailableGiftRepository, it) },
                giftDeliveryEnabled = database != null,
                missionService = com.hienthai.fastowin.server.missions.MissionService(database?.missionRepository, adminService),
                cardEventService = com.hienthai.fastowin.server.cardevents.CardEventService(database?.cardEventRepository),
                cardEventAdminService = com.hienthai.fastowin.server.cardevents.CardEventAdminService(database?.cardEventRepository, adminService),
                luckyWheelService = com.hienthai.fastowin.server.luckywheel.LuckyWheelService(database?.luckyWheelRepository, newIntentAllowed = engine::newIntentAllowed),
                clanPerksService = com.hienthai.fastowin.server.clanperks.ClanPerksService(database?.clanPerksRepository, newIntentAllowed = engine::newIntentAllowed),
                luckyWheelAdminService = com.hienthai.fastowin.server.luckywheel.LuckyWheelAdminService(database?.luckyWheelRepository, adminService),
                referralService = com.hienthai.fastowin.server.referrals.ReferralService(database?.referralRepository, adminService),
                clanRaceService = com.hienthai.fastowin.server.clanrace.ClanRaceService(database?.clanRaceRepository, adminService),
                clanRaceSettlement = database?.clanRaceRepository?.let { com.hienthai.fastowin.server.clanrace.ClanRaceSettlement(it) },
                clanRaceDelivery = database?.clanRaceRepository?.let { com.hienthai.fastowin.server.clanrace.ClanRaceDelivery(it) },
                rewardEventService = com.hienthai.fastowin.server.events.RewardEventService(
                    database?.rewardEventRepository ?: com.hienthai.fastowin.server.events.UnavailableRewardEventRepository, adminService),
                adMobService = adMobConfiguration?.let { com.hienthai.fastowin.server.ads.AdMobService(it, adMobRepository,
                    playQuotaRepository, newIntentAllowed = engine::newIntentAllowed,
                    rewardedAdAvailability = rewardedAdAvailability) },
                maintenanceService = maintenanceService,
                maintenanceRuntime = maintenanceRuntime
            )
        }.start(wait = true)
    } finally {
        try { presenceStore?.close() } finally {
            try { rateLimitRuntime.close() } finally {
                try { avatarObjects?.close() } finally { database?.close() }
            }
        }
    }
}

/** Shared startup assembly for admin and moderation services. */
internal fun createModerationRuntime(
    database: DatabaseRuntime?,
    adminConfiguration: AdminConfiguration?,
    rateLimiter: RateLimiter = InMemoryRateLimiter()
): Pair<AdminService?, com.hienthai.fastowin.server.moderation.ModerationService> {
    val memoryAdmins = if (database == null) InMemoryAdminRepository() else null
    val adminService = adminConfiguration?.let { configuration ->
        AdminService(database?.adminRepository ?: checkNotNull(memoryAdmins), configuration, rateLimiter = rateLimiter,
            alerts = AdminAlertSink.fromEnvironment(), publishLimits = AdminPublishLimits.fromEnvironment())
    }
    val moderationService = com.hienthai.fastowin.server.moderation.ModerationService(
        database?.moderationRepository ?: com.hienthai.fastowin.server.moderation.InMemoryModerationRepository(checkNotNull(memoryAdmins)),
        adminService, enforcementEnabled = { contentTermsEnforced() },
        hotReadCacheMillis = if (database == null) 0L else HOT_READ_CACHE_MILLIS)
    return adminService to moderationService
}

/** SCL-01: bound for per-message auth/moderation re-reads on game sockets (see ModerationService). */
internal const val HOT_READ_CACHE_MILLIS = 5_000L
