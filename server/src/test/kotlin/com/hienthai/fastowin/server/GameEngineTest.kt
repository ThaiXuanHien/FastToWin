package com.hienthai.fastowin.server

import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.protocol.ClientMessage
import com.hienthai.fastowin.protocol.ClanJoinRequestSnapshot
import com.hienthai.fastowin.protocol.ClanDonationCurrency
import com.hienthai.fastowin.protocol.ClanDonationStatus
import com.hienthai.fastowin.protocol.ClanMemberSnapshot
import com.hienthai.fastowin.protocol.ClanRole
import com.hienthai.fastowin.protocol.ClanSnapshot
import com.hienthai.fastowin.protocol.ClanSummarySnapshot
import com.hienthai.fastowin.protocol.CosmeticSnapshot
import com.hienthai.fastowin.protocol.CosmeticType
import com.hienthai.fastowin.protocol.DAILY_CHECK_IN_AVATAR_ID
import com.hienthai.fastowin.protocol.ProtocolGameMode
import com.hienthai.fastowin.protocol.PublicTournamentQuery
import com.hienthai.fastowin.protocol.TournamentFeeFilter
import com.hienthai.fastowin.protocol.TournamentPhase
import com.hienthai.fastowin.protocol.TournamentPlayerSnapshot
import com.hienthai.fastowin.protocol.TournamentSnapshot
import com.hienthai.fastowin.protocol.TournamentVisibility
import com.hienthai.fastowin.protocol.PlayerProfileSnapshot
import com.hienthai.fastowin.protocol.DailyCheckInSnapshot
import com.hienthai.fastowin.protocol.MissionSnapshot
import com.hienthai.fastowin.protocol.NotificationDestination
import com.hienthai.fastowin.protocol.NotificationKind
import com.hienthai.fastowin.protocol.NotificationSnapshot
import com.hienthai.fastowin.protocol.MatchForfeitReason
import com.hienthai.fastowin.protocol.MatchForfeitSnapshot
import com.hienthai.fastowin.protocol.MatchType
import com.hienthai.fastowin.protocol.PlayQuotaSnapshot
import com.hienthai.fastowin.protocol.PlayerProgressionSnapshot
import com.hienthai.fastowin.protocol.PushPreferencesSnapshot
import com.hienthai.fastowin.protocol.FriendSnapshot
import com.hienthai.fastowin.protocol.RecentPlayerSnapshot
import com.hienthai.fastowin.protocol.RematchEvent
import com.hienthai.fastowin.protocol.ServerMessage
import com.hienthai.fastowin.protocol.WalletTransactionSnapshot
import com.hienthai.fastowin.protocol.StorePlatform
import com.hienthai.fastowin.protocol.StorePurchaseStatus
import com.hienthai.fastowin.protocol.GOLD_EXCHANGE_OFFERS
import com.hienthai.fastowin.protocol.GoldExchangeOffer
import com.hienthai.fastowin.protocol.GoldExchangeStatus
import com.hienthai.fastowin.protocol.RankedTier
import com.hienthai.fastowin.protocol.RewardedAdBonusStatus
import com.hienthai.fastowin.protocol.RewardedAdAvailability
import com.hienthai.fastowin.protocol.RewardedAdProvider
import com.hienthai.fastowin.protocol.SeasonRewardReceiptSnapshot
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import java.util.UUID

class GameEngineTest {
    @Test
    fun `verified rewarded ad grants two online matches exactly once`() = runTest {
        val quota = InMemoryPlayQuotaRepository()
        val engine = GameEngine(rankedPlayLimit = true, 
            playQuotaRepository = quota,
            rewardedAdVerifier = DevRewardedAdVerifier(),
            rewardedAdAvailability = RewardedAdAvailability.DEV_SIMULATED
        )
        val playerId = UUID.randomUUID()
        engine.connectAccount(AuthenticatedAccount(playerId, "Rewarded"))
        val transactionId = UUID.randomUUID().toString()
        val claim = ClientMessage.ClaimRewardedAdBonus(
            requestId = "reward-request-1",
            provider = RewardedAdProvider.DEV_SIMULATED,
            providerTransactionId = transactionId,
            proof = devRewardedAdProof(playerId.toString(), transactionId)
        )

        val first = engine.handle(playerId.toString(), claim).singleRewardedAdResult()
        val duplicate = engine.handle(
            playerId.toString(),
            claim.copy(requestId = "reward-request-2")
        ).singleRewardedAdResult()

        assertEquals(RewardedAdBonusStatus.GRANTED, first.status)
        assertEquals(22, first.quota.remainingMatches)
        assertEquals(RewardedAdAvailability.DEV_SIMULATED, first.quota.rewardedAdAvailability)
        assertEquals(RewardedAdBonusStatus.ALREADY_GRANTED, duplicate.status)
        assertEquals(22, duplicate.quota.remainingMatches)
    }

    @Test
    fun `invalid rewarded ad proof provider and guest never receive quota`() = runTest {
        val quota = InMemoryPlayQuotaRepository()
        val engine = GameEngine(rankedPlayLimit = true, 
            playQuotaRepository = quota,
            rewardedAdVerifier = DevRewardedAdVerifier(),
            rewardedAdAvailability = RewardedAdAvailability.DEV_SIMULATED
        )
        val playerId = UUID.randomUUID()
        engine.connectAccount(AuthenticatedAccount(playerId, "Rewarded"))
        val invalidProof = engine.handle(
            playerId.toString(),
            ClientMessage.ClaimRewardedAdBonus(
                requestId = "invalid-proof",
                provider = RewardedAdProvider.DEV_SIMULATED,
                providerTransactionId = "transaction-invalid-proof",
                proof = "copied-proof"
            )
        ).singleRewardedAdResult()
        val wrongProvider = engine.handle(
            playerId.toString(),
            ClientMessage.ClaimRewardedAdBonus(
                requestId = "invalid-provider",
                provider = RewardedAdProvider.ADMOB_ANDROID,
                providerTransactionId = "transaction-invalid-provider",
                proof = "production-proof"
            )
        ).singleRewardedAdResult()
        val guest = engine.connectGuest("Guest", null)

        assertEquals(RewardedAdBonusStatus.INVALID, invalidProof.status)
        assertEquals(RewardedAdBonusStatus.INVALID, wrongProvider.status)
        assertEquals(20, quota.getSnapshot(playerId.toString(), 0L).remainingMatches)
        assertEquals(
            "ACCOUNT_REQUIRED",
            engine.handle(guest.playerId, ClientMessage.GetPlayQuota).singleErrorCode()
        )
        assertEquals(
            "ACCOUNT_REQUIRED",
            engine.handle(
                guest.playerId,
                ClientMessage.ClaimRewardedAdBonus(
                    requestId = "guest-request",
                    provider = RewardedAdProvider.DEV_SIMULATED,
                    providerTransactionId = "guest-transaction",
                    proof = devRewardedAdProof(guest.playerId, "guest-transaction")
                )
            ).singleErrorCode()
        )
    }

    @Test
    fun `play quota response carries configured rewarded ad availability`() = runTest {
        val engine = GameEngine(rankedPlayLimit = true, 
            rewardedAdAvailability = RewardedAdAvailability.UNAVAILABLE
        )
        val playerId = UUID.randomUUID()
        engine.connectAccount(AuthenticatedAccount(playerId, "Quota"))

        val quota = engine.handle(playerId.toString(), ClientMessage.GetPlayQuota)
            .map(Delivery::message).filterIsInstance<ServerMessage.PlayQuotaData>().single().quota

        assertEquals(20, quota.remainingMatches)
        assertEquals(RewardedAdAvailability.UNAVAILABLE, quota.rewardedAdAvailability)
    }

    @Test
    fun `guest cannot create join or queue for online play`() = runTest {
        val engine = GameEngine(rankedPlayLimit = true)
        val guest = engine.connectGuest("Guest", null)
        val accountId = UUID.randomUUID()
        engine.connectAccount(AuthenticatedAccount(accountId, "Host"))
        val room = engine.handle(
            accountId.toString(),
            ClientMessage.CreateRoom("Account room", "", ProtocolGameMode.ORDER)
        ).map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game

        assertEquals(
            "ACCOUNT_REQUIRED",
            engine.handle(
                guest.playerId,
                ClientMessage.CreateRoom("Guest room", "", ProtocolGameMode.ORDER)
            ).singleErrorCode()
        )
        assertEquals(
            "ACCOUNT_REQUIRED",
            engine.handle(guest.playerId, ClientMessage.JoinRoom(room.roomId, "")).singleErrorCode()
        )
        assertEquals(
            "ACCOUNT_REQUIRED",
            engine.handle(
                guest.playerId,
                ClientMessage.JoinMatchmaking(ProtocolGameMode.ORDER, MatchType.CASUAL)
            ).singleErrorCode()
        )
    }

    @Test
    fun `waiting ranked room costs nothing and first playing transition consumes once`() = runTest {
        val quota = RecordingPlayQuotaRepository()
        val engine = GameEngine(rankedPlayLimit = true, playQuotaRepository = quota)
        val hostId = UUID.randomUUID()
        val guestId = UUID.randomUUID()
        engine.connectAccount(AuthenticatedAccount(hostId, "Host"))
        engine.connectAccount(AuthenticatedAccount(guestId, "Guest"))
        val room = engine.handle(
            hostId.toString(),
            ClientMessage.CreateRoom("Quota room", "", ProtocolGameMode.ORDER, matchType = MatchType.RANKED)
        ).map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
        engine.handle(guestId.toString(), ClientMessage.JoinRoom(room.roomId, ""))

        assertTrue(quota.consumedMatchIds.isEmpty())
        engine.handle(hostId.toString(), ClientMessage.SetReady(room.roomId, true))
        assertTrue(quota.consumedMatchIds.isEmpty())

        val started = engine.handle(guestId.toString(), ClientMessage.SetReady(room.roomId, true))
        assertTrue(started.any { it.message is ServerMessage.GameStarted })
        assertEquals(listOf(room.matchId), quota.consumedMatchIds)

        engine.handle(guestId.toString(), ClientMessage.SetReady(room.roomId, true))
        assertEquals(listOf(room.matchId), quota.consumedMatchIds)
    }

    @Test
    fun `exhausted account cannot create a ranked room but may create a casual one`() = runTest {
        val playerId = UUID.randomUUID()
        val quota = RecordingPlayQuotaRepository(remainingByUser = mutableMapOf(playerId.toString() to 0))
        val engine = GameEngine(rankedPlayLimit = true, playQuotaRepository = quota)
        engine.connectAccount(AuthenticatedAccount(playerId, "No quota"))

        val messages = engine.handle(
            playerId.toString(),
            ClientMessage.CreateRoom("Blocked room", "", ProtocolGameMode.ORDER, matchType = MatchType.RANKED)
        )

        assertEquals("PLAY_QUOTA_EXHAUSTED", messages.singleErrorCode())
        assertEquals(0, messages.map(Delivery::message)
            .filterIsInstance<ServerMessage.PlayQuotaData>().single().quota.remainingMatches)
        val casual = engine.handle(playerId.toString(), ClientMessage.CreateRoom("Free room", "", ProtocolGameMode.ORDER))
        assertTrue(casual.any { it.message is ServerMessage.RoomCreated })
    }

    @Test
    fun `ranked matchmaking consumes one quota for each matched account`() = runTest {
        val quota = RecordingPlayQuotaRepository()
        val engine = GameEngine(rankedPlayLimit = true, playQuotaRepository = quota)
        val firstId = UUID.randomUUID()
        val secondId = UUID.randomUUID()
        engine.connectAccount(AuthenticatedAccount(firstId, "First"))
        engine.connectAccount(AuthenticatedAccount(secondId, "Second"))

        engine.handle(
            firstId.toString(),
            ClientMessage.JoinMatchmaking(ProtocolGameMode.ORDER, MatchType.RANKED)
        )
        val matched = engine.handle(
            secondId.toString(),
            ClientMessage.JoinMatchmaking(ProtocolGameMode.ORDER, MatchType.RANKED)
        ).map(Delivery::message)

        val game = matched.filterIsInstance<ServerMessage.GameStarted>().single().game
        assertEquals(listOf(game.matchId), quota.consumedMatchIds)
        assertEquals(setOf(firstId.toString(), secondId.toString()), quota.consumedUserIds.single())
        assertEquals(
            listOf(19, 19),
            matched.filterIsInstance<ServerMessage.PlayQuotaData>()
                .map { it.quota.remainingMatches }
                .sorted()
        )
    }

    @Test
    fun `a lone ranked player gets a paid casual bot match after the bot wait without spending ranked quota`() = runTest {
        val playerId = UUID.randomUUID()
        val account = AuthenticatedAccount(playerId, "One player")
        val quota = RecordingPlayQuotaRepository()
        val activeRooms = InMemoryActiveRoomRepository()
        val savedMatches = mutableListOf<CompletedMatch>()
        val profiles = object : PlayerProfileRepository by NoOpPlayerProfileRepository {
            override suspend fun findByPlayerId(playerId: String) = PlayerProfileSnapshot(
                playerId, "One player", "PLAYER01", progression = PlayerProgressionSnapshot(level = 7)
            )
        }
        var now = 10_000L
        val engine = GameEngine(rankedPlayLimit = true, nowMillis = { now }, playQuotaRepository = quota,
            activeRoomRepository = activeRooms, playerProfileRepository = profiles,
            matchResultRepository = MatchResultRepository { savedMatches += it })
        engine.connectAccount(account)
        engine.handle(playerId.toString(), ClientMessage.JoinMatchmaking(ProtocolGameMode.SPEED_UP, MatchType.RANKED))

        // ADR 0003: the bot comes after 15 seconds by default (was 120).
        now += DEFAULT_BOT_MATCH_WAIT_MILLIS - 1
        engine.advanceMatchmaking { assertTrue(it.isEmpty()) }
        now++
        val starts = mutableListOf<Delivery>()
        engine.advanceMatchmaking { starts += it }
        val start = starts.single { it.message is ServerMessage.GameStarted }
        val game = assertIs<ServerMessage.GameStarted>(start.message).game
        val bot = game.players.single { it.id != playerId.toString() }
        assertEquals(setOf(playerId.toString()), start.recipients)
        assertTrue(game.isBotMatch)
        assertEquals(MatchType.CASUAL, game.matchType)
        assertEquals(0, bot.score)
        assertEquals(now + 3_000, game.startedAtEpochMillis)
        assertEquals(5_000L, bot.timeLeftMillis)
        val duringCountdown = engine.handle(playerId.toString(), ClientMessage.SelectNumber(game.roomId, 1, "premature-tap"))
        assertEquals("GAME_NOT_PLAYING", duringCountdown.singleErrorCode())

        now += 6_000
        val move = engine.advanceTimedGames().map(Delivery::message)
            .filterIsInstance<ServerMessage.GameStateUpdated>().single()
        assertEquals(bot.id, move.selectedByPlayerId)
        assertTrue(move.game.players.single { it.id == bot.id }.score > 0)

        var result = move.game
        for (number in 2..50) {
            now += 500
            result = engine.handle(playerId.toString(), ClientMessage.SelectNumber(game.roomId, number, "tap-$number"))
                .map(Delivery::message).filterIsInstance<ServerMessage.GameStateUpdated>().single().game
        }
        assertEquals(com.hienthai.fastowin.protocol.RoomPhase.FINISHED, result.phase)
        assertEquals(playerId.toString(), result.winnerPlayerId)
        // ADR 0003: half the casual win reward, shown on the result screen; the bot itself gets nothing.
        val reward = result.rewardBreakdowns.getValue(playerId.toString())
        assertEquals(40, reward.totalGold); assertEquals(12, reward.totalXp)
        assertEquals(setOf(playerId.toString()), result.rewardBreakdowns.keys)
        // No ranked play credit is spent, and the bot room never reaches the active-room store.
        assertTrue(quota.attemptedMatchIds.isEmpty())
        val saved = savedMatches.single()
        assertTrue(saved.botMatch); assertEquals(MatchType.CASUAL, saved.matchType)
        assertEquals(listOf(playerId.toString()), saved.players.map { it.playerId })
        assertEquals(MatchOutcome.WIN, saved.players.single().outcome)
        assertTrue(activeRooms.loadAll().isEmpty())

        engine.handle(playerId.toString(), ClientMessage.LeaveRoom(game.roomId))
        val requeued = engine.handle(playerId.toString(), ClientMessage.JoinMatchmaking(ProtocolGameMode.ORDER))
        assertTrue(requeued.map(Delivery::message).filterIsInstance<ServerMessage.MatchmakingStatus>().single().isSearching)
    }

    @Test
    fun `a refreshed human queue entry is checked before falling back to a bot`() = runTest {
        val firstId = UUID.randomUUID()
        val secondId = UUID.randomUUID()
        val pendingChecks = Channel<CompletableDeferred<Unit>>(Channel.UNLIMITED)
        val profiles = object : PlayerProfileRepository by NoOpPlayerProfileRepository {
            override suspend fun findByPlayerId(playerId: String) = PlayerProfileSnapshot(
                playerId, "Player", "PLAYER01",
                statistics = com.hienthai.fastowin.protocol.PlayerStatisticsSnapshot(
                    eloRating = if (playerId == firstId.toString()) 1_000 else 1_250
                )
            )
        }
        val friends = object : FriendRepository by NoOpFriendRepository {
            override suspend fun isBlockedEitherWay(firstUserId: String, secondUserId: String): Boolean {
                val checked = CompletableDeferred<Unit>()
                pendingChecks.send(checked)
                checked.await()
                return false
            }
        }
        var now = 10_000L
        val engine = GameEngine(rankedPlayLimit = true, nowMillis = { now }, playerProfileRepository = profiles, friendRepository = friends)
        engine.connectAccount(AuthenticatedAccount(firstId, "First"))
        engine.connectAccount(AuthenticatedAccount(secondId, "Second"))
        val enter = ClientMessage.JoinMatchmaking(ProtocolGameMode.ORDER, MatchType.RANKED)
        engine.handle(firstId.toString(), enter)
        engine.handle(secondId.toString(), enter)

        now += 120_000L
        val sweep = async {
            val deliveries = mutableListOf<Delivery>()
            engine.advanceMatchmaking { deliveries += it }
            deliveries
        }
        val staleCheck = pendingChecks.receive()
        val refreshed = async { engine.handle(secondId.toString(), enter) }
        val currentCheck = pendingChecks.receive()
        staleCheck.complete(Unit)
        val sweepDeliveries = sweep.await()
        currentCheck.complete(Unit)
        val refreshedDeliveries = refreshed.await()

        assertTrue(sweepDeliveries.none { it.message is ServerMessage.GameStarted })
        val game = refreshedDeliveries.map(Delivery::message).filterIsInstance<ServerMessage.GameStarted>().single().game
        assertEquals(setOf(firstId.toString(), secondId.toString()), game.players.map { it.id }.toSet())
        assertFalse(game.isBotMatch)
    }

    @Test
    fun `one exhausted player prevents both players from being charged at match start`() = runTest {
        val quota = RecordingPlayQuotaRepository()
        val engine = GameEngine(rankedPlayLimit = true, playQuotaRepository = quota)
        val hostId = UUID.randomUUID()
        val guestId = UUID.randomUUID()
        engine.connectAccount(AuthenticatedAccount(hostId, "Host"))
        engine.connectAccount(AuthenticatedAccount(guestId, "Guest"))
        val room = engine.handle(
            hostId.toString(),
            ClientMessage.CreateRoom("Atomic quota", "", ProtocolGameMode.ORDER, matchType = MatchType.RANKED)
        ).map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
        engine.handle(guestId.toString(), ClientMessage.JoinRoom(room.roomId, ""))
        engine.handle(hostId.toString(), ClientMessage.SetReady(room.roomId, true))
        quota.setRemaining(hostId.toString(), 0)

        val rejected = engine.handle(guestId.toString(), ClientMessage.SetReady(room.roomId, true))
            .map(Delivery::message)

        assertTrue(rejected.none { it is ServerMessage.GameStarted })
        assertTrue(rejected.any { it is ServerMessage.Error && it.code == "PLAY_QUOTA_EXHAUSTED" })
        assertEquals(
            com.hienthai.fastowin.protocol.RoomPhase.WAITING,
            rejected.filterIsInstance<ServerMessage.RoomUpdated>().single().game.phase
        )
        assertTrue(quota.consumedMatchIds.isEmpty())
        assertEquals(20, quota.getSnapshot(guestId.toString(), 0L).remainingMatches)
    }

    @Test
    fun `casual rematch spends no quota`() = runTest {
        val quota = RecordingPlayQuotaRepository()
        val engine = GameEngine(rankedPlayLimit = true, playQuotaRepository = quota)
        val hostId = UUID.randomUUID()
        val guestId = UUID.randomUUID()
        engine.connectAccount(AuthenticatedAccount(hostId, "Host"))
        engine.connectAccount(AuthenticatedAccount(guestId, "Guest"))
        val room = engine.handle(
            hostId.toString(),
            ClientMessage.CreateRoom("Rematch quota", "", ProtocolGameMode.ORDER)
        ).map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
        startRoom(engine, hostId.toString(), guestId.toString(), room.roomId, "")
        repeat(50) { index ->
            engine.handle(
                hostId.toString(),
                ClientMessage.SelectNumber(room.roomId, index + 1, "quota-finish-$index")
            )
        }
        quota.setRemaining(hostId.toString(), 0)

        engine.handle(hostId.toString(), ClientMessage.RequestRematch(room.roomId))
        val rematch = engine.handle(guestId.toString(), ClientMessage.RequestRematch(room.roomId))
            .map(Delivery::message).filterIsInstance<ServerMessage.GameStarted>().single().game

        assertNotEquals(room.matchId, rematch.matchId)
        assertTrue(quota.attemptedMatchIds.isEmpty())
    }

    @Test
    fun `casual rooms and casual matchmaking spend no quota even when ranked plays are used up`() = runTest {
        val firstId = UUID.randomUUID()
        val secondId = UUID.randomUUID()
        val quota = RecordingPlayQuotaRepository(remainingByUser = mutableMapOf(firstId.toString() to 0, secondId.toString() to 0))
        val engine = GameEngine(rankedPlayLimit = true, playQuotaRepository = quota)
        engine.connectAccount(AuthenticatedAccount(firstId, "First"))
        engine.connectAccount(AuthenticatedAccount(secondId, "Second"))

        engine.handle(firstId.toString(), ClientMessage.JoinMatchmaking(ProtocolGameMode.ORDER, MatchType.CASUAL))
        val matched = engine.handle(secondId.toString(), ClientMessage.JoinMatchmaking(ProtocolGameMode.ORDER, MatchType.CASUAL))
            .map(Delivery::message)

        assertEquals(MatchType.CASUAL, matched.filterIsInstance<ServerMessage.GameStarted>().single().game.matchType)
        assertTrue(quota.attemptedMatchIds.isEmpty())
        assertTrue(matched.none { it is ServerMessage.Error })
        assertEquals("PLAY_QUOTA_EXHAUSTED", engine.handle(
            firstId.toString(), ClientMessage.JoinMatchmaking(ProtocolGameMode.ORDER, MatchType.RANKED)
        ).singleErrorCode())
    }

    @Test
    fun `casual matches past the daily rewarded count pay nothing but still save`() = runTest {
        val quota = RecordingPlayQuotaRepository()
        val saved = mutableListOf<CompletedMatch>()
        val engine = GameEngine(rankedPlayLimit = true, playQuotaRepository = quota, matchResultRepository = MatchResultRepository { saved += it })
        val hostId = UUID.randomUUID()
        val guestId = UUID.randomUUID()
        engine.connectAccount(AuthenticatedAccount(hostId, "Host"))
        engine.connectAccount(AuthenticatedAccount(guestId, "Guest"))
        repeat(PlayQuotaRules.CASUAL_REWARDED_MATCHES) { quota.recordCasualRewards(setOf(hostId.toString()), "host-$it", System.currentTimeMillis()) }
        repeat(PlayQuotaRules.CASUAL_REWARDED_MATCHES - 1) { quota.recordCasualRewards(setOf(guestId.toString()), "guest-$it", System.currentTimeMillis()) }
        val room = engine.handle(hostId.toString(), ClientMessage.CreateRoom("Capped", "", ProtocolGameMode.ORDER))
            .map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
        startRoom(engine, hostId.toString(), guestId.toString(), room.roomId, "")
        var finished = room
        repeat(50) { index ->
            engine.handle(hostId.toString(), ClientMessage.SelectNumber(room.roomId, index + 1, "capped-$index"))
                .map(Delivery::message).forEach { message ->
                    when (message) {
                        is ServerMessage.GameStateUpdated -> finished = message.game
                        is ServerMessage.GameFinished -> finished = message.game
                        else -> Unit
                    }
                }
        }

        val host = finished.rewardBreakdowns.getValue(hostId.toString())
        val guest = finished.rewardBreakdowns.getValue(guestId.toString())
        assertTrue(host.dailyCapReached)
        assertEquals(0, host.totalGold)
        assertEquals(0, host.totalXp)
        assertFalse(host.lastDailyReward)
        assertFalse(guest.dailyCapReached)
        // The guest's 20th rewarded casual match: paid normally, flagged as the day's last.
        assertTrue(guest.lastDailyReward)
        assertTrue(guest.totalGold > 0)
        assertTrue(saved.single().players.single { it.playerId == hostId.toString() }.rewardCapped)
        assertEquals(mapOf(guestId.toString() to PlayQuotaRules.CASUAL_REWARDED_MATCHES), quota.casualRewardedToday(setOf(guestId.toString()), System.currentTimeMillis()))
        assertTrue(quota.attemptedMatchIds.isEmpty())
    }

    @Test
    fun `tournament matches do not consume online play quota`() = runTest {
        val quota = RecordingPlayQuotaRepository()
        val fixture = createStartedTournamentFixture(
            maxPlayers = 4,
            playQuotaRepository = quota
        )

        assertEquals(2, fixture.games.size)
        assertTrue(quota.consumedMatchIds.isEmpty())
    }

    @Test
    fun `legacy cosmetic purchase command cannot buy removed shop inventory`() = runTest {
        val playerId = UUID.randomUUID().toString()
        var purchaseAttempted = false
        val repository = object : PlayerProfileRepository {
            override suspend fun buyCosmetic(
                playerId: String,
                cosmeticId: String,
                cosmeticType: String,
                price: Int
            ): Boolean {
                purchaseAttempted = true
                return true
            }

            override suspend fun findByPlayerId(playerId: String): PlayerProfileSnapshot? = null
            override suspend fun updateProfile(playerId: String, displayName: String, avatarId: String?) = false
        }
        val engine = GameEngine(rankedPlayLimit = true, playerProfileRepository = repository)
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(playerId), "Player"))

        val response = engine.handle(playerId, ClientMessage.BuyCosmetic("card_back_gold"))

        assertFalse(purchaseAttempted)
        assertEquals(
            "BUY_FAILED",
            response.map(Delivery::message).filterIsInstance<ServerMessage.Error>().single().code
        )
    }

    @Test
    fun `account fcm token update falls back unsupported notification language to English`() = runTest {
        val playerId = UUID.randomUUID().toString()
        var storedToken: String? = null
        var storedLanguage: String? = null
        val repository = object : PlayerProfileRepository {
            override suspend fun updateFcmToken(
                playerId: String,
                token: String,
                languageTag: String
            ): Boolean {
                storedToken = token
                storedLanguage = languageTag
                return true
            }

            override suspend fun findByPlayerId(playerId: String): PlayerProfileSnapshot? = null
            override suspend fun updateProfile(playerId: String, displayName: String, avatarId: String?) = false
        }
        val engine = GameEngine(rankedPlayLimit = true, playerProfileRepository = repository)
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(playerId), "Player"))

        engine.handle(playerId, ClientMessage.UpdateFcmToken(" token-ja ", "ja-JP"))

        assertEquals("token-ja", storedToken)
        assertEquals("en", storedLanguage)
    }

    @Test
    fun `account notification sync accepts stable progression template arguments`() = runTest {
        val playerId = UUID.randomUUID().toString()
        val notifications = InMemoryNotificationRepository()
        val engine = GameEngine(rankedPlayLimit = true, notificationRepository = notifications)
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(playerId), "Player"))
        val notification = NotificationSnapshot(
            id = "mission:daily:DAILY_WIN_1",
            kind = NotificationKind.MISSION,
            title = "Hoàn thành",
            message = "Thắng một trận • Nhận 150 Vàng + 25 XP + 2 Gem.",
            createdAtEpochMillis = 1L,
            destination = NotificationDestination.PROFILE,
            titleKey = TextKey.MissionCompleted.name,
            messageKey = TextKey.NotificationMissionMessage.name,
            messageArgs = mapOf(
                "code" to "DAILY_WIN_1",
                "title" to "Thắng một trận",
                "rewardGold" to "150",
                "rewardXp" to "25",
                "rewardGems" to "2"
            )
        )

        val response = engine.handle(playerId, ClientMessage.SyncNotifications(listOf(notification)))

        assertTrue(response.map(Delivery::message).any { it is ServerMessage.NotificationsData })
        assertEquals(notification.messageArgs, notifications.loadNotifications(playerId).single().messageArgs)
    }

    @Test fun `account notification sync accepts current catalog mission title keys`() = runTest {
        val playerId = UUID.randomUUID().toString()
        val notifications = InMemoryNotificationRepository()
        val engine = GameEngine(rankedPlayLimit = true, notificationRepository = notifications)
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(playerId), "Player"))
        fun mission(code: String, titleKey: String) = NotificationSnapshot(
            id = "mission:weekly:$code", kind = NotificationKind.MISSION, title = "Done", message = "Mission done",
            createdAtEpochMillis = 1L, destination = NotificationDestination.PROFILE,
            titleKey = TextKey.MissionCompleted.name, messageKey = TextKey.NotificationMissionMessage.name,
            messageArgs = mapOf("code" to code, "title" to "Mission", "titleKey" to titleKey,
                "rewardGold" to "100", "rewardXp" to "10", "rewardGems" to "0")
        )
        val accepted = listOf(TextKey.MissionWeeklyWinFive, TextKey.MissionActionPLAY, TextKey.MissionCasualTwo,
            TextKey.MissionDailyCheckIn).map { mission(it.name, it.name) }
        val response = engine.handle(playerId, ClientMessage.SyncNotifications(accepted))
        assertTrue(response.map(Delivery::message).none { it is ServerMessage.Error })
        assertEquals(accepted.size, notifications.loadNotifications(playerId).size)
        for (bad in listOf("NotAKey", TextKey.AchievementsTitle.name, "MissionDoesNotExist")) {
            val rejected = engine.handle(playerId, ClientMessage.SyncNotifications(listOf(mission("X_$bad", bad))))
            assertEquals("INVALID_NOTIFICATIONS", rejected.map(Delivery::message).filterIsInstance<ServerMessage.Error>().single().code)
        }
    }

    @Test fun `account notification sync rejects forged announcement context and reserved id`() = runTest {
        val playerId = UUID.randomUUID().toString()
        val notifications = InMemoryNotificationRepository()
        val engine = GameEngine(rankedPlayLimit = true, notificationRepository = notifications)
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(playerId), "Player"))
        val valid = NotificationSnapshot(
            id = "achievement:FIRST_WIN", kind = NotificationKind.ACHIEVEMENT,
            title = "Achievement", message = "First win", createdAtEpochMillis = 1,
            destination = NotificationDestination.PROFILE,
            titleKey = TextKey.AchievementsTitle.name,
            messageKey = TextKey.NotificationAchievementMessage.name,
            messageArgs = mapOf("code" to "FIRST_WIN", "title" to "First win", "description" to "Win", "titleKey" to TextKey.AchievementFirstWinTitle.name, "descriptionKey" to TextKey.AchievementFirstWinDescription.name)
        )
        val context = com.hienthai.fastowin.protocol.AdminAnnouncementContext(
            UUID.randomUUID().toString(), "Tiêu đề", "Title", "Nội dung", "Body",
            com.hienthai.fastowin.protocol.AdminAnnouncementCategory.GENERAL, 0, 1, 2,
            com.hienthai.fastowin.protocol.AdminAnnouncementState.ACTIVE,
            com.hienthai.fastowin.protocol.AdminAnnouncementAction.NONE
        )
        for (forged in listOf(valid.copy(announcement = context), valid.copy(id = "admin-announcement:${context.id}"))) {
            val response = engine.handle(playerId, ClientMessage.SyncNotifications(listOf(forged)))
            assertEquals("INVALID_NOTIFICATIONS", response.map(Delivery::message).filterIsInstance<ServerMessage.Error>().single().code)
        }
        assertTrue(notifications.loadNotifications(playerId).isEmpty())
    }

    @Test
    fun `account notification sync accepts localized achievement and cosmetic arguments`() = runTest {
        val playerId = UUID.randomUUID().toString()
        val notifications = InMemoryNotificationRepository()
        val engine = GameEngine(rankedPlayLimit = true, notificationRepository = notifications)
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(playerId), "Player"))
        val achievement = NotificationSnapshot(
            id = "achievement:FIRST_WIN",
            kind = NotificationKind.ACHIEVEMENT,
            title = "Thành tích",
            message = "Khai Chiến: Hoàn thành trận đấu đầu tiên.",
            createdAtEpochMillis = 1L,
            destination = NotificationDestination.PROFILE,
            titleKey = TextKey.AchievementsTitle.name,
            messageKey = TextKey.NotificationAchievementMessage.name,
            messageArgs = mapOf(
                "code" to "FIRST_WIN",
                "title" to "Khai Chiến",
                "description" to "Hoàn thành trận đấu đầu tiên.",
                "titleKey" to TextKey.AchievementFirstWinTitle.name,
                "descriptionKey" to TextKey.AchievementFirstWinDescription.name
            )
        )
        val cosmetic = NotificationSnapshot(
            id = "cosmetic:frame_lightning",
            kind = NotificationKind.COSMETIC,
            title = "Đã mở khóa",
            message = "Bạn đã mở khóa Tia Chớp.",
            createdAtEpochMillis = 1L,
            destination = NotificationDestination.PROFILE,
            titleKey = TextKey.Unlocked.name,
            messageKey = TextKey.NotificationCosmeticMessage.name,
            messageArgs = mapOf(
                "id" to "frame_lightning",
                "name" to "Tia Chớp",
                "nameKey" to TextKey.FrameLightningName.name
            )
        )

        val response = engine.handle(
            playerId,
            ClientMessage.SyncNotifications(listOf(achievement, cosmetic))
        )

        assertTrue(response.map(Delivery::message).any { it is ServerMessage.NotificationsData })
        assertTrue(response.map(Delivery::message).none { it is ServerMessage.Error })
        val stored = notifications.loadNotifications(playerId).associateBy(NotificationSnapshot::id)
        assertEquals(achievement.messageArgs, stored.getValue(achievement.id).messageArgs)
        assertEquals(cosmetic.messageArgs, stored.getValue(cosmetic.id).messageArgs)
    }

    @Test
    fun `account notification sync rejects template keys outside the allowlist`() = runTest {
        val playerId = UUID.randomUUID().toString()
        val notifications = InMemoryNotificationRepository()
        val engine = GameEngine(rankedPlayLimit = true, notificationRepository = notifications)
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(playerId), "Player"))
        val unsafe = NotificationSnapshot(
            id = "mission:unsafe",
            kind = NotificationKind.MISSION,
            title = "Nhiệm vụ",
            message = "Nội dung",
            createdAtEpochMillis = 1L,
            destination = NotificationDestination.PROFILE,
            titleKey = TextKey.PasswordChanged.name,
            messageKey = TextKey.NotificationMissionMessage.name,
            messageArgs = mapOf("mission" to "M", "reward" to "R")
        )

        val response = engine.handle(playerId, ClientMessage.SyncNotifications(listOf(unsafe)))

        assertEquals(
            "INVALID_NOTIFICATIONS",
            response.map(Delivery::message).filterIsInstance<ServerMessage.Error>().single().code
        )
        assertTrue(notifications.loadNotifications(playerId).isEmpty())
    }

    @Test
    fun `account notification sync rejects mismatched localized progression keys`() = runTest {
        val playerId = UUID.randomUUID().toString()
        val notifications = InMemoryNotificationRepository()
        val engine = GameEngine(rankedPlayLimit = true, notificationRepository = notifications)
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(playerId), "Player"))
        val unsafe = NotificationSnapshot(
            id = "achievement:FIRST_WIN",
            kind = NotificationKind.ACHIEVEMENT,
            title = "Achievement",
            message = "First Battle: Win the first online match.",
            createdAtEpochMillis = 1L,
            destination = NotificationDestination.PROFILE,
            titleKey = TextKey.AchievementsTitle.name,
            messageKey = TextKey.NotificationAchievementMessage.name,
            messageArgs = mapOf(
                "code" to "FIRST_WIN",
                "title" to "First Battle",
                "description" to "Win the first online match.",
                "titleKey" to TextKey.PasswordChanged.name,
                "descriptionKey" to TextKey.AchievementFirstWinDescription.name
            )
        )

        val response = engine.handle(playerId, ClientMessage.SyncNotifications(listOf(unsafe)))

        assertEquals(
            "INVALID_NOTIFICATIONS",
            response.map(Delivery::message).filterIsInstance<ServerMessage.Error>().single().code
        )
        assertTrue(notifications.loadNotifications(playerId).isEmpty())
    }

    @Test
    fun `account can update synchronized push preferences`() = runTest {
        val playerId = UUID.randomUUID().toString()
        var storedPreferences = PushPreferencesSnapshot()
        val repository = object : PlayerProfileRepository {
            override suspend fun findByPlayerId(playerId: String) = PlayerProfileSnapshot(
                userId = playerId,
                displayName = "Hiền",
                playerCode = "HIEN001",
                pushPreferences = storedPreferences
            )

            override suspend fun updatePushPreferences(
                playerId: String,
                preferences: PushPreferencesSnapshot
            ): Boolean {
                storedPreferences = preferences
                return true
            }

            override suspend fun updateProfile(
                playerId: String,
                displayName: String,
                avatarId: String?
            ) = false
        }
        val engine = GameEngine(rankedPlayLimit = true, playerProfileRepository = repository)
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(playerId), "Hiền"))
        val updated = storedPreferences.copy(
            tournamentInvitationsEnabled = false,
            dailyCheckInEnabled = false
        )

        val response = engine.handle(playerId, ClientMessage.UpdatePushPreferences(updated))
            .map(Delivery::message)
            .filterIsInstance<ServerMessage.ProfileData>()
            .single()

        assertEquals(updated, response.profile.pushPreferences)
        assertFalse(response.isBackgroundRefresh)
    }

    @Test
    fun `loading an account profile settles season rewards before returning balances`() = runTest {
        val playerId = UUID.randomUUID().toString()
        var settled = false
        val repository = object : PlayerProfileRepository {
            override suspend fun settleCompletedSeasonRewards(playerId: String): Boolean {
                settled = true
                return true
            }

            override suspend fun findByPlayerId(playerId: String) = PlayerProfileSnapshot(
                userId = playerId,
                displayName = "Hiền",
                playerCode = "HIEN001",
                progression = PlayerProgressionSnapshot(gold = if (settled) 1_000 else 0)
            )

            override suspend fun updateProfile(playerId: String, displayName: String, avatarId: String?) = false
        }
        val engine = GameEngine(rankedPlayLimit = true, playerProfileRepository = repository)
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(playerId), "Hiền"))

        val response = engine.handle(playerId, ClientMessage.GetProfile)
            .map(Delivery::message)
            .filterIsInstance<ServerMessage.ProfileData>()
            .single()
        assertFalse(response.isBackgroundRefresh)
        val profile = response.profile

        assertTrue(settled)
        assertEquals(1_000, profile.progression.gold)
    }

    @Test
    fun `acknowledging season reward persists seen state and refreshes account profile`() = runTest {
        val playerId = UUID.randomUUID().toString()
        var acknowledged = false
        val repository = object : PlayerProfileRepository {
            override suspend fun findByPlayerId(playerId: String) = PlayerProfileSnapshot(
                userId = playerId,
                displayName = "Hiền",
                playerCode = "HIEN001",
                progression = PlayerProgressionSnapshot(
                    latestSeasonReward = SeasonRewardReceiptSnapshot(
                        seasonNumber = 3,
                        seasonName = "Mùa Ba",
                        tier = RankedTier.GOLD,
                        peakRating = 1_450,
                        gold = 1_000,
                        awardedAtEpochMillis = 1_000L,
                        acknowledged = acknowledged
                    )
                )
            )

            override suspend fun acknowledgeSeasonReward(playerId: String, seasonNumber: Int): Boolean {
                if (seasonNumber != 3) return false
                acknowledged = true
                return true
            }

            override suspend fun updateProfile(playerId: String, displayName: String, avatarId: String?) = false
        }
        val engine = GameEngine(rankedPlayLimit = true, playerProfileRepository = repository)
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(playerId), "Hiền"))

        val refreshed = engine.handle(playerId, ClientMessage.AcknowledgeSeasonReward(3))
            .map(Delivery::message)
            .filterIsInstance<ServerMessage.ProfileData>()
            .single()

        assertTrue(acknowledged)
        assertTrue(refreshed.profile.progression.latestSeasonReward!!.acknowledged)
        assertTrue(refreshed.isBackgroundRefresh)

        val guest = engine.connectGuest("Khách", null)
        val denied = engine.handle(guest.playerId, ClientMessage.AcknowledgeSeasonReward(3))
        assertEquals("ACCOUNT_REQUIRED", assertIs<ServerMessage.Error>(denied.single().message).code)
    }

    @Test
    fun `account appearance is included in room snapshots and persisted`() = runTest {
        val playerId = UUID.randomUUID().toString()
        val profile = PlayerProfileSnapshot(
            userId = playerId,
            displayName = "Hiền",
            playerCode = "HIEN001",
            avatarId = "crown",
            progression = PlayerProgressionSnapshot(
                cosmetics = listOf(
                    CosmeticSnapshot("frame_gold", "Khung Vàng", CosmeticType.FRAME, unlocked = true, equipped = true)
                )
            )
        )
        val profileRepository = object : PlayerProfileRepository {
            override suspend fun findByPlayerId(playerId: String) = profile
            override suspend fun updateProfile(playerId: String, displayName: String, avatarId: String?) = false
        }
        val activeRoomRepository = InMemoryActiveRoomRepository()
        val engine = GameEngine(rankedPlayLimit = true, 
            playerProfileRepository = profileRepository,
            activeRoomRepository = activeRoomRepository
        )
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(playerId), profile.displayName))

        val room = engine.handle(
            playerId,
            ClientMessage.CreateRoom("Phòng có khung", "", ProtocolGameMode.ORDER)
        ).map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game

        val player = room.players.single()
        assertEquals("crown", player.avatarId)
        assertEquals("frame_gold", player.frameId)
        val storedHost = activeRoomRepository.loadAll().single().host
        assertEquals("crown", storedHost.avatarId)
        assertEquals("frame_gold", storedHost.frameId)
    }

    @Test
    fun `daily check in refreshes profile and duplicate request gives no xp`() = runTest {
        val playerId = UUID.randomUUID().toString()
        var profile = PlayerProfileSnapshot(userId = "user1",
            displayName = "Hiền",
            playerCode = "HIEN001",
            progression = PlayerProgressionSnapshot(
                dailyCheckIn = DailyCheckInSnapshot(todayRewardXp = 5)
            )
        )
        var claimed = false
        val repository = object : PlayerProfileRepository {
            override suspend fun findByPlayerId(playerId: String) = profile
            override suspend fun updateProfile(playerId: String, displayName: String, avatarId: String?) = false
            override suspend fun claimDailyCheckIn(playerId: String): DailyCheckInClaimResult {
                if (claimed) return DailyCheckInClaimResult(claimed = false, rewardXp = 0)
                claimed = true
                profile = profile.copy(
                    progression = profile.progression.copy(
                        experiencePoints = 5,
                        currentLevelExperience = 5,
                        dailyCheckIn = DailyCheckInSnapshot(
                            claimedToday = true,
                            cycleDay = 1,
                            todayRewardXp = 5,
                            nextRewardXp = 10,
                            currentStreak = 1,
                            bestStreak = 1,
                            totalCheckIns = 1
                        )
                    )
                )
                return DailyCheckInClaimResult(claimed = true, rewardXp = 5)
            }
        }
        val engine = GameEngine(rankedPlayLimit = true, playerProfileRepository = repository)
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(playerId), "Hiền"))

        val first = engine.handle(playerId, ClientMessage.ClaimDailyCheckIn).map(Delivery::message)
        assertTrue(first.filterIsInstance<ServerMessage.ProfileData>().single().isBackgroundRefresh)
        assertEquals(5, first.filterIsInstance<ServerMessage.ProfileData>().single().profile.progression.experiencePoints)
        assertEquals(5, first.filterIsInstance<ServerMessage.DailyCheckInResult>().single().rewardXp)
        assertTrue(first.filterIsInstance<ServerMessage.DailyCheckInResult>().single().claimed)

        val duplicate = engine.handle(playerId, ClientMessage.ClaimDailyCheckIn).map(Delivery::message)
            .filterIsInstance<ServerMessage.DailyCheckInResult>().single()
        assertFalse(duplicate.claimed)
        assertEquals(0, duplicate.rewardXp)

        val guest = engine.connectGuest("Khách", null)
        val denied = engine.handle(guest.playerId, ClientMessage.ClaimDailyCheckIn)
        assertEquals("ACCOUNT_REQUIRED", assertIs<ServerMessage.Error>(denied.single().message).code)
    }

    @Test
    fun `mission reward refreshes profile and rejects duplicate claim`() = runTest {
        val playerId = UUID.randomUUID().toString()
        var claimed = false
        var profile = PlayerProfileSnapshot(userId = "user1",
            displayName = "Hiền",
            playerCode = "HIEN001",
            progression = PlayerProgressionSnapshot(
                dailyMissions = listOf(
                    MissionSnapshot("DAILY_WIN_1", "Thắng 1 trận hôm nay", 1, 1, true, 15)
                )
            )
        )
        val repository = object : PlayerProfileRepository {
            override suspend fun findByPlayerId(playerId: String) = profile
            override suspend fun updateProfile(playerId: String, displayName: String, avatarId: String?) = false
            override suspend fun claimMissionReward(playerId: String, missionCode: String): MissionRewardClaimResult {
                if (claimed) return MissionRewardClaimResult(MissionRewardClaimStatus.ALREADY_CLAIMED)
                claimed = true
                profile = profile.copy(
                    progression = profile.progression.copy(
                        experiencePoints = 15,
                        dailyMissions = profile.progression.dailyMissions.map { it.copy(rewardClaimed = true) }
                    )
                )
                return MissionRewardClaimResult(MissionRewardClaimStatus.CLAIMED, 15)
            }
        }
        val engine = GameEngine(rankedPlayLimit = true, playerProfileRepository = repository)
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(playerId), "Hiền"))

        val first = engine.handle(playerId, ClientMessage.ClaimMissionReward("DAILY_WIN_1"))
            .map(Delivery::message)
        assertTrue(first.filterIsInstance<ServerMessage.ProfileData>().single().isBackgroundRefresh)
        assertEquals(15, first.filterIsInstance<ServerMessage.MissionRewardResult>().single().rewardXp)
        assertTrue(first.filterIsInstance<ServerMessage.ProfileData>().single()
            .profile.progression.dailyMissions.single().rewardClaimed)

        val duplicate = engine.handle(playerId, ClientMessage.ClaimMissionReward("DAILY_WIN_1"))
        assertEquals(
            "MISSION_ALREADY_CLAIMED",
            assertIs<ServerMessage.Error>(duplicate.single().message).code
        )
    }

    @Test
    fun `account can load its wallet history while guest is rejected`() = runTest {
        val playerId = UUID.randomUUID().toString()
        val transaction = WalletTransactionSnapshot(
            id = UUID.randomUUID().toString(),
            sourceType = "MATCH",
            sourceId = "match-1",
            goldDelta = 100,
            xpDelta = 30,
            createdAtEpochMillis = 1_000L
        )
        val repository = object : PlayerProfileRepository {
            override suspend fun findByPlayerId(playerId: String) = null
            override suspend fun updateProfile(playerId: String, displayName: String, avatarId: String?) = false
            override suspend fun loadWalletHistory(playerId: String, limit: Int) = listOf(transaction)
        }
        val engine = GameEngine(rankedPlayLimit = true, playerProfileRepository = repository)
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(playerId), "Hiền"))

        val history = engine.handle(playerId, ClientMessage.GetWalletHistory)
            .map(Delivery::message)
            .filterIsInstance<ServerMessage.WalletHistory>()
            .single()
        assertEquals(listOf(transaction), history.transactions)

        val guest = engine.connectGuest("Khách", null)
        val denied = engine.handle(guest.playerId, ClientMessage.GetWalletHistory)
        assertEquals("ACCOUNT_REQUIRED", assertIs<ServerMessage.Error>(denied.single().message).code)
    }

    @Test
    fun `verified store purchase grants gems once and catalog enables sandbox`() = runTest {
        val playerId = UUID.randomUUID().toString()
        var profile = PlayerProfileSnapshot(
            userId = playerId,
            displayName = "Hiền",
            playerCode = "HIEN123",
            progression = PlayerProgressionSnapshot(gems = 5)
        )
        val grantedTransactions = mutableSetOf<String>()
        val repository = object : PlayerProfileRepository {
            override suspend fun findByPlayerId(playerId: String) = profile
            override suspend fun updateProfile(playerId: String, displayName: String, avatarId: String?) = false
            override suspend fun grantStorePurchase(
                playerId: String,
                store: String,
                productId: String,
                transactionId: String,
                gems: Int
            ): StorePurchaseGrantStatus {
                if (!grantedTransactions.add(transactionId)) return StorePurchaseGrantStatus.ALREADY_GRANTED
                profile = profile.copy(progression = profile.progression.copy(gems = profile.progression.gems + gems))
                return StorePurchaseGrantStatus.GRANTED
            }
        }
        val verifier = StorePurchaseVerifier {
            StoreVerificationResult(StoreVerificationStatus.PURCHASED, "OK")
        }
        val engine = GameEngine(rankedPlayLimit = true, 
            playerProfileRepository = repository,
            storePurchaseVerifier = verifier,
            storeSandboxEnabled = true
        )
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(playerId), "Hiền"))

        val catalog = engine.handle(playerId, ClientMessage.GetGemStoreCatalog)
            .map(Delivery::message).filterIsInstance<ServerMessage.GemStoreCatalog>().single()
        assertTrue(catalog.sandboxEnabled)
        assertEquals(listOf(80, 250, 650), catalog.packages.map { it.gems })

        val request = ClientMessage.VerifyStorePurchase(
            requestId = "purchase-1",
            store = StorePlatform.GOOGLE_PLAY,
            productId = "fasttowin_gems_80",
            purchaseToken = "dev:GOOGLE_PLAY:fasttowin_gems_80:test"
        )
        val first = engine.handle(playerId, request).map(Delivery::message)
        val granted = first.filterIsInstance<ServerMessage.StorePurchaseResult>().single()
        assertEquals(StorePurchaseStatus.GRANTED, granted.status)
        assertEquals(TextKey.BillingGemsAdded.name, granted.messageKey)
        assertTrue(first.filterIsInstance<ServerMessage.ProfileData>().single().isBackgroundRefresh)
        assertEquals(85, first.filterIsInstance<ServerMessage.ProfileData>().single().profile.progression.gems)

        val duplicate = engine.handle(playerId, request).map(Delivery::message)
        val alreadyGranted = duplicate.filterIsInstance<ServerMessage.StorePurchaseResult>().single()
        assertEquals(StorePurchaseStatus.ALREADY_GRANTED, alreadyGranted.status)
        assertEquals(TextKey.ServerAlreadyExists.name, alreadyGranted.messageKey)
        assertEquals(1, grantedTransactions.size)
    }

    @Test
    fun `account exchanges gems for gold once and receives refreshed profile`() = runTest {
        val playerId = UUID.randomUUID().toString()
        var profile = PlayerProfileSnapshot(
            userId = playerId,
            displayName = "Hiền",
            playerCode = "HIEN123",
            progression = PlayerProgressionSnapshot(gold = 0, gems = 20)
        )
        val grantedRequests = mutableSetOf<String>()
        val repository = object : PlayerProfileRepository {
            override suspend fun findByPlayerId(playerId: String) = profile
            override suspend fun updateProfile(playerId: String, displayName: String, avatarId: String?) = false

            override suspend fun exchangeGemsForGold(
                playerId: String,
                requestId: String,
                offer: GoldExchangeOffer
            ): GoldExchangeStatus {
                if (requestId in grantedRequests) return GoldExchangeStatus.ALREADY_GRANTED
                if (profile.progression.gems < offer.gemsCost) return GoldExchangeStatus.INSUFFICIENT_GEMS
                grantedRequests += requestId
                profile = profile.copy(
                    progression = profile.progression.copy(
                        gems = profile.progression.gems - offer.gemsCost,
                        gold = profile.progression.gold + offer.goldAmount
                    )
                )
                return GoldExchangeStatus.GRANTED
            }
        }
        val engine = GameEngine(rankedPlayLimit = true, playerProfileRepository = repository)
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(playerId), "Hiền"))
        val offer = GOLD_EXCHANGE_OFFERS.first()
        val request = ClientMessage.ExchangeGemsForGold("exchange-1", offer.id)

        val grantedMessages = engine.handle(playerId, request).map(Delivery::message)
        with(grantedMessages.filterIsInstance<ServerMessage.GoldExchangeResult>().single()) {
            assertEquals(GoldExchangeStatus.GRANTED, status)
            assertEquals(10, spentGems)
            assertEquals(1_000, receivedGold)
        }
        assertTrue(grantedMessages.filterIsInstance<ServerMessage.ProfileData>().single().isBackgroundRefresh)
        with(grantedMessages.filterIsInstance<ServerMessage.ProfileData>().single().profile.progression) {
            assertEquals(10, gems)
            assertEquals(1_000, gold)
        }

        val duplicate = engine.handle(playerId, request).map(Delivery::message)
            .filterIsInstance<ServerMessage.GoldExchangeResult>().single()
        assertEquals(GoldExchangeStatus.ALREADY_GRANTED, duplicate.status)
        assertEquals(1, grantedRequests.size)

        val insufficient = engine.handle(
            playerId,
            ClientMessage.ExchangeGemsForGold("exchange-2", GOLD_EXCHANGE_OFFERS.last().id)
        ).map(Delivery::message).filterIsInstance<ServerMessage.GoldExchangeResult>().single()
        assertEquals(GoldExchangeStatus.INSUFFICIENT_GEMS, insufficient.status)
        assertEquals(0, insufficient.spentGems)
        assertEquals(0, insufficient.receivedGold)
    }

    @Test
    fun `matchmaking pairs connected accounts with nearby elo`() = runTest {
        val firstId = UUID.randomUUID().toString()
        val secondId = UUID.randomUUID().toString()
        val profiles = mapOf(
            firstId to PlayerProfileSnapshot(userId = "user1",
                "First", "FIRST001",
                statistics = com.hienthai.fastowin.protocol.PlayerStatisticsSnapshot(eloRating = 1_020)
            ),
            secondId to PlayerProfileSnapshot(userId = "user1",
                "Second", "SECOND01",
                statistics = com.hienthai.fastowin.protocol.PlayerStatisticsSnapshot(eloRating = 1_080)
            )
        )
        val profileRepository = object : PlayerProfileRepository {
            override suspend fun findByPlayerId(playerId: String) = profiles[playerId]
            override suspend fun updateProfile(playerId: String, displayName: String, avatarId: String?) = false
        }
        val engine = GameEngine(rankedPlayLimit = true, playerProfileRepository = profileRepository)
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(firstId), "First"))
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(secondId), "Second"))

        val waiting = engine.handle(firstId, ClientMessage.JoinMatchmaking(ProtocolGameMode.ORDER))
            .map(Delivery::message).filterIsInstance<ServerMessage.MatchmakingStatus>().single()
        assertTrue(waiting.isSearching)
        assertEquals(100, waiting.ratingRange)

        val matched = engine.handle(secondId, ClientMessage.JoinMatchmaking(ProtocolGameMode.ORDER))
            .map(Delivery::message).filterIsInstance<ServerMessage.GameStarted>().single()
        assertEquals(setOf(firstId, secondId), matched.game.players.map { it.id }.toSet())
        assertEquals(com.hienthai.fastowin.protocol.RoomPhase.PLAYING, matched.game.phase)
        assertEquals(MatchType.RANKED, matched.game.matchType)
        assertEquals(50, matched.game.numbers.size)
    }

    @Test
    fun `public room can be created and joined without password`() = runTest {
        val engine = GameEngine(rankedPlayLimit = true)
        val host = engine.connectOnlineTestPlayer("Host")
        val guest = engine.connectOnlineTestPlayer("Guest")

        val created = engine.handle(
            host.playerId,
            ClientMessage.CreateRoom("Public room", "", ProtocolGameMode.ORDER)
        ).map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
        val summary = engine.handle(guest.playerId, ClientMessage.ListRooms)
            .map(Delivery::message).filterIsInstance<ServerMessage.RoomList>().single()
            .rooms.single { it.id == created.roomId }
        assertFalse(summary.requiresPassword)

        val joined = engine.handle(guest.playerId, ClientMessage.JoinRoom(created.roomId, ""))
            .map(Delivery::message).filterIsInstance<ServerMessage.RoomUpdated>().single().game
        assertEquals(setOf(host.playerId, guest.playerId), joined.players.map { it.id }.toSet())
    }

    @Test
    fun `ranked room keeps match type and requires an account`() = runTest {
        val engine = GameEngine(rankedPlayLimit = true)
        val guest = engine.connectGuest("Guest", null)
        val guestMessages = engine.handle(
            guest.playerId,
            ClientMessage.CreateRoom(
                "Guest ranked room",
                "",
                ProtocolGameMode.ORDER,
                MatchType.RANKED
            )
        ).map(Delivery::message)
        assertEquals("ACCOUNT_REQUIRED", guestMessages.filterIsInstance<ServerMessage.Error>().single().code)

        val accountId = UUID.randomUUID()
        engine.connectAccount(AuthenticatedAccount(accountId, "Ranked host"))
        val created = engine.handle(
            accountId.toString(),
            ClientMessage.CreateRoom(
                "Ranked room",
                "",
                ProtocolGameMode.ORDER,
                MatchType.RANKED
            )
        ).map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game

        assertEquals(MatchType.RANKED, created.matchType)
    }

    @Test
    fun `casual and ranked matchmaking queues never cross match`() = runTest {
        val firstId = UUID.randomUUID()
        val secondId = UUID.randomUUID()
        val thirdId = UUID.randomUUID()
        val engine = GameEngine(rankedPlayLimit = true)
        engine.connectAccount(AuthenticatedAccount(firstId, "Ranked"))
        engine.connectAccount(AuthenticatedAccount(secondId, "Casual one"))
        engine.connectAccount(AuthenticatedAccount(thirdId, "Casual two"))

        engine.handle(
            firstId.toString(),
            ClientMessage.JoinMatchmaking(ProtocolGameMode.ORDER, MatchType.RANKED)
        )
        val casualWaiting = engine.handle(
            secondId.toString(),
            ClientMessage.JoinMatchmaking(ProtocolGameMode.ORDER, MatchType.CASUAL)
        ).map(Delivery::message)
        assertTrue(casualWaiting.filterIsInstance<ServerMessage.GameStarted>().isEmpty())

        val matched = engine.handle(
            thirdId.toString(),
            ClientMessage.JoinMatchmaking(ProtocolGameMode.ORDER, MatchType.CASUAL)
        ).map(Delivery::message).filterIsInstance<ServerMessage.GameStarted>().single().game
        assertEquals(MatchType.CASUAL, matched.matchType)
        assertEquals(setOf(secondId.toString(), thirdId.toString()), matched.players.map { it.id }.toSet())
    }

    @Test
    fun `connecting upgraded account clears guest resume token in memory`() = runTest {
        val repository = InMemoryGuestIdentityRepository()
        val engine = GameEngine(rankedPlayLimit = true, identityRepository = repository)
        val guest = engine.connectGuest("Guest", null)

        val account = engine.connectAccount(
            AuthenticatedAccount(UUID.fromString(guest.playerId), "Guest")
        )

        assertEquals(guest.playerId, account.playerId)
        assertNotNull(account.resumeToken)
    }

    @Test
    fun `guest can resume the same server identity`() = runTest {
        val engine = GameEngine(rankedPlayLimit = true)
        val first = engine.connectGuest("Hiền", null)
        val resumed = engine.connectGuest("Hiền", first.resumeToken)

        assertEquals(first.playerId, resumed.playerId)
        assertEquals(first.resumeToken, resumed.resumeToken)
    }

    @Test
    fun `guest identity survives a game engine restart when repository is persistent`() = runTest {
        val repository = InMemoryGuestIdentityRepository()
        val first = GameEngine(rankedPlayLimit = true, identityRepository = repository).connectGuest("Hiền", null)

        val resumed = GameEngine(rankedPlayLimit = true, identityRepository = repository)
            .connectGuest("Hiền mới", first.resumeToken)

        assertEquals(first.playerId, resumed.playerId)
        assertEquals(first.resumeToken, resumed.resumeToken)
    }

    @Test
    fun `active match survives engine restart and keeps request idempotency`() = runTest {
        val identityRepository = InMemoryGuestIdentityRepository()
        val activeRoomRepository = InMemoryActiveRoomRepository()
        val firstEngine = GameEngine(rankedPlayLimit = true, 
            identityRepository = identityRepository,
            activeRoomRepository = activeRoomRepository
        )
        val host = firstEngine.connectOnlineTestPlayer("Host")
        val guest = firstEngine.connectOnlineTestPlayer("Guest")
        val created = firstEngine.handle(
            host.playerId,
            ClientMessage.CreateRoom("Restart room", PASSWORD, ProtocolGameMode.ORDER)
        ).map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
        startRoom(firstEngine, host.playerId, guest.playerId, created.roomId)

        val rejectedBeforeRestart = firstEngine.handle(
            host.playerId,
            ClientMessage.SelectNumber(created.roomId, 50, "stable-wrong-request")
        ).map(Delivery::message)
        val beforeRestart = firstEngine.handle(
            guest.playerId,
            ClientMessage.SelectNumber(created.roomId, 1, "accepted-before-restart")
        ).map(Delivery::message).filterIsInstance<ServerMessage.GameStateUpdated>().single().game

        val restartedEngine = GameEngine(rankedPlayLimit = true, 
            identityRepository = identityRepository,
            activeRoomRepository = activeRoomRepository
        )
        val resumedHost = restartedEngine.connectOnlineTestPlayer("Host renamed", host.playerId)
        val resumedGuest = restartedEngine.connectOnlineTestPlayer("Guest", guest.playerId)
        val restored = assertNotNull(resumedHost.currentGame)

        assertEquals(created.roomId, restored.roomId)
        assertEquals(com.hienthai.fastowin.protocol.RoomPhase.PLAYING, restored.phase)
        assertEquals(beforeRestart.numbers, restored.numbers)
        assertEquals(listOf(1), restored.selectedNumbers)
        assertEquals(2, restored.currentTarget)
        assertEquals(10, restored.players.single { it.id == guest.playerId }.score)
        assertEquals(1, restored.players.single { it.id == host.playerId }.wrongSelections)
        assertEquals(created.roomId, resumedGuest.currentGame?.roomId)

        val duplicateAfterRestart = restartedEngine.handle(
            host.playerId,
            ClientMessage.SelectNumber(created.roomId, 50, "stable-wrong-request")
        ).map(Delivery::message)
        assertEquals(
            rejectedBeforeRestart.filterIsInstance<ServerMessage.Error>(),
            duplicateAfterRestart.filterIsInstance<ServerMessage.Error>()
        )

        val continued = restartedEngine.handle(
            host.playerId,
            ClientMessage.SelectNumber(created.roomId, 2, "accepted-after-restart")
        ).map(Delivery::message).filterIsInstance<ServerMessage.GameStateUpdated>().single().game
        assertEquals(3, continued.currentTarget)
        assertEquals(listOf(1, 2), continued.selectedNumbers)
    }

    @Test
    fun `only a host of a listed waiting room changes the lobby by reconnecting`() = runTest {
        val engine = GameEngine(rankedPlayLimit = true)
        val host = engine.connectOnlineTestPlayer("Host")
        val guest = engine.connectOnlineTestPlayer("Guest")
        assertFalse(engine.hostsListedRoom(host.playerId))
        val created = engine.handle(host.playerId, ClientMessage.CreateRoom("Listed", "", ProtocolGameMode.ORDER))
            .map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
        assertTrue(engine.hostsListedRoom(host.playerId))
        assertFalse(engine.hostsListedRoom(guest.playerId))
        engine.handle(guest.playerId, ClientMessage.JoinRoom(created.roomId, "", false))
        assertFalse(engine.hostsListedRoom(host.playerId))
    }

    @Test
    fun `room snapshot keeps only recent replays while the abuse cap still counts every request`() = runTest {
        val identityRepository = InMemoryGuestIdentityRepository()
        val activeRoomRepository = InMemoryActiveRoomRepository()
        val engine = GameEngine(rankedPlayLimit = true, identityRepository = identityRepository, activeRoomRepository = activeRoomRepository)
        val host = engine.connectOnlineTestPlayer("Host")
        val guest = engine.connectOnlineTestPlayer("Guest")
        val created = engine.handle(host.playerId, ClientMessage.CreateRoom("Replay room", PASSWORD, ProtocolGameMode.ORDER))
            .map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
        startRoom(engine, host.playerId, guest.playerId, created.roomId)
        var last: List<ServerMessage> = emptyList()
        for (number in 1..40) {
            val actor = if (number % 2 == 1) host.playerId else guest.playerId
            last = engine.handle(actor, ClientMessage.SelectNumber(created.roomId, number, "request-$number")).map(Delivery::message)
        }
        val stored = activeRoomRepository.loadAll().single()
        assertEquals(40, stored.processedRequestCount)
        assertEquals(setOf("${guest.playerId}:request-40", "${guest.playerId}:request-38", "${guest.playerId}:request-36",
            "${guest.playerId}:request-34", "${host.playerId}:request-39", "${host.playerId}:request-37",
            "${host.playerId}:request-35", "${host.playerId}:request-33"), stored.processedRequests.keys)
        assertTrue(com.hienthai.fastowin.protocol.ProtocolJson.encodeToString(StoredActiveRoom.serializer(), stored).length < 40_000,
            "stored room must not grow with every replay")

        val restarted = GameEngine(rankedPlayLimit = true, identityRepository = identityRepository, activeRoomRepository = activeRoomRepository)
        restarted.connectOnlineTestPlayer("Host", host.playerId)
        restarted.connectOnlineTestPlayer("Guest", guest.playerId)
        val replayed = restarted.handle(guest.playerId, ClientMessage.SelectNumber(created.roomId, 40, "request-40")).map(Delivery::message)
        assertEquals(last.filterIsInstance<ServerMessage.GameStateUpdated>().single(),
            replayed.filterIsInstance<ServerMessage.GameStateUpdated>().single())
        restarted.handle(host.playerId, ClientMessage.SelectNumber(created.roomId, 41, "request-41"))
        assertEquals(41, activeRoomRepository.loadAll().single().processedRequestCount)
    }

    @Test
    fun `profile request returns safe empty statistics without database`() = runTest {
        val engine = GameEngine(rankedPlayLimit = true)
        val guest = engine.connectGuest("Hiền", null)

        val response = engine.handle(guest.playerId, ClientMessage.GetProfile)
            .map(Delivery::message)
            .filterIsInstance<ServerMessage.ProfileData>()
            .single()

        assertEquals("Hiền", response.profile.displayName)
        assertTrue(response.profile.playerCode.isNotBlank())
        assertEquals(0, response.profile.statistics.totalMatches)
        assertTrue(response.profile.recentMatches.isEmpty())
    }

    @Test
    fun `account can load full profile of a friend only`() = runTest {
        val firstId = UUID.randomUUID().toString()
        val friendId = UUID.randomUUID().toString()
        val strangerId = UUID.randomUUID().toString()
        val friendProfile = PlayerProfileSnapshot(userId = "user1",
            displayName = "Bạn thân",
            playerCode = "FRIEND01",
            statistics = com.hienthai.fastowin.protocol.PlayerStatisticsSnapshot(
                totalMatches = 12,
                wins = 8,
                eloRating = 1_234
            ),
            achievements = listOf(
                com.hienthai.fastowin.protocol.AchievementSnapshot("FIRST_WIN", "Chiến thắng đầu tiên", "Thắng một trận.", 1L)
            )
        )
        val profileRepository = object : PlayerProfileRepository {
            override suspend fun findByPlayerId(playerId: String) =
                if (playerId == friendId) friendProfile else null

            override suspend fun updateProfile(playerId: String, displayName: String, avatarId: String?) = false
        }
        val friendRepository = object : FriendRepository by NoOpFriendRepository {
            override suspend fun areFriends(firstUserId: String, secondUserId: String) =
                firstUserId == firstId && secondUserId == friendId
        }
        val engine = GameEngine(rankedPlayLimit = true, 
            playerProfileRepository = profileRepository,
            friendRepository = friendRepository
        )
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(firstId), "Người chơi"))

        val response = engine.handle(firstId, ClientMessage.GetFriendProfile(friendId))
            .map(Delivery::message)
            .filterIsInstance<ServerMessage.FriendProfileData>()
            .single()
        assertEquals(friendId, response.friendUserId)
        assertEquals(friendProfile, response.profile)

        val forbidden = engine.handle(firstId, ClientMessage.GetFriendProfile(strangerId))
        assertEquals(
            "FRIEND_PROFILE_FORBIDDEN",
            assertIs<ServerMessage.Error>(forbidden.single().message).code
        )
    }

    @Test
    fun `profile update persists safe name and avatar`() = runTest {
        var storedProfile = PlayerProfileSnapshot(userId = "user1","Tên cũ", "PLAYER123")
        val profileRepository = object : PlayerProfileRepository {
            override suspend fun findByPlayerId(playerId: String) = storedProfile

            override suspend fun updateProfile(
                playerId: String,
                displayName: String,
                avatarId: String?
            ): Boolean {
                storedProfile = storedProfile.copy(displayName = displayName, avatarId = avatarId)
                return true
            }
        }
        val engine = GameEngine(rankedPlayLimit = true, playerProfileRepository = profileRepository)
        val player = engine.connectAccount(AuthenticatedAccount(UUID.randomUUID(), "Tên cũ"))

        val deliveries = engine.handle(
            player.playerId,
            ClientMessage.UpdateProfile("  Tên mới  ", "rocket")
        )
        val response = deliveries.map(Delivery::message)
            .filterIsInstance<ServerMessage.ProfileData>()
            .single()

        assertFalse(response.isBackgroundRefresh)
        assertEquals("Tên mới", response.profile.displayName)
        assertEquals("rocket", response.profile.avatarId)

        val invalid = engine.handle(
            player.playerId,
            ClientMessage.UpdateProfile("Tên khác", "external-url")
        )
        assertEquals("INVALID_AVATAR", assertIs<ServerMessage.Error>(invalid.single().message).code)
        assertEquals("Tên mới", storedProfile.displayName)

        val lockedAvatar = engine.handle(
            player.playerId,
            ClientMessage.UpdateProfile("Tên mới", DAILY_CHECK_IN_AVATAR_ID)
        )
        assertEquals("AVATAR_LOCKED", assertIs<ServerMessage.Error>(lockedAvatar.single().message).code)

        storedProfile = storedProfile.copy(
            progression = PlayerProgressionSnapshot(
                cosmetics = listOf(
                    CosmeticSnapshot(
                        DAILY_CHECK_IN_AVATAR_ID,
                        "Ảnh đại diện Điểm danh",
                        CosmeticType.AVATAR,
                        unlocked = true,
                        equipped = false
                    )
                )
            )
        )
        val unlockedAvatar = engine.handle(
            player.playerId,
            ClientMessage.UpdateProfile("Tên mới", DAILY_CHECK_IN_AVATAR_ID)
        )
        assertEquals(
            DAILY_CHECK_IN_AVATAR_ID,
            unlockedAvatar.map(Delivery::message)
                .filterIsInstance<ServerMessage.ProfileData>()
                .single().profile.avatarId
        )

        val guest = engine.connectGuest("Khách", null)
        val guestUpdate = engine.handle(
            guest.playerId,
            ClientMessage.UpdateProfile("Khách mới", "star")
        )
        assertEquals("ACCOUNT_REQUIRED", assertIs<ServerMessage.Error>(guestUpdate.single().message).code)
    }

    @Test
    fun `leaderboard request returns an empty safe response without database`() = runTest {
        val engine = GameEngine(rankedPlayLimit = true)
        val guest = engine.connectGuest("Hiền", null)

        val response = engine.handle(guest.playerId, ClientMessage.GetLeaderboard)
            .map(Delivery::message)
            .filterIsInstance<ServerMessage.LeaderboardData>()
            .single()

        assertTrue(response.leaderboard.topPlayers.isEmpty())
        assertEquals(null, response.leaderboard.currentPlayer)
    }

    @Test
    fun `online friends can invite and join a waiting room without password`() = runTest {
        val hostId = UUID.randomUUID().toString()
        val guestId = UUID.randomUUID().toString()
        var currentTimeMillis = 10_000L
        val repository = object : FriendRepository {
            override suspend fun load(userId: String) = StoredFriends(
                friends = listOf(
                    if (userId == hostId) FriendSnapshot(guestId, "Guest", "GUEST123")
                    else FriendSnapshot(hostId, "Host", "HOST123")
                ),
                recentPlayers = if (userId == hostId) listOf(
                    RecentPlayerSnapshot(guestId, "Guest", "GUEST123", null, 2_000L, 2)
                ) else emptyList()
            )
            override suspend fun sendRequest(userId: String, playerCode: String, nowMillis: Long) =
                FriendRequestResult.PlayerNotFound
            override suspend fun respond(userId: String, requestId: String, accept: Boolean, nowMillis: Long) =
                FriendResponseResult.NotFound
            override suspend fun cancelRequest(userId: String, requestId: String) =
                FriendCancellationResult.NotFound
            override suspend fun removeFriend(userId: String, friendUserId: String) =
                SocialMutationResult.NotFound
            override suspend fun blockPlayer(userId: String, playerUserId: String, nowMillis: Long) =
                SocialMutationResult.NotFound
            override suspend fun unblockPlayer(userId: String, playerUserId: String) =
                SocialMutationResult.NotFound
            override suspend fun areFriends(firstUserId: String, secondUserId: String) =
                setOf(firstUserId, secondUserId) == setOf(hostId, guestId)
            override suspend fun isBlockedEitherWay(firstUserId: String, secondUserId: String) = false
        }
        val engine = GameEngine(rankedPlayLimit = true, friendRepository = repository, nowMillis = { currentTimeMillis })
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(hostId), "Host"))
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(guestId), "Guest"))
        val recentPlayer = engine.handle(hostId, ClientMessage.GetFriends)
            .map(Delivery::message)
            .filterIsInstance<ServerMessage.FriendsData>()
            .single()
            .social
            .recentPlayers
            .single()
        assertEquals(guestId, recentPlayer.userId)
        assertEquals(2, recentPlayer.matchesPlayed)
        val room = engine.handle(
            hostId,
            ClientMessage.CreateRoom("Friend room", PASSWORD, ProtocolGameMode.ORDER)
        ).map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game

        val invitationResponse = engine.handle(
            hostId,
            ClientMessage.InviteFriend(guestId, room.roomId)
        ).map(Delivery::message)
        val invitation = invitationResponse.filterIsInstance<ServerMessage.RoomInvitation>().single()
        assertEquals(
            listOf(guestId),
            invitationResponse.filterIsInstance<ServerMessage.RoomInvitationsData>()
                .single().outgoingFriendUserIds
        )
        assertTrue(invitationResponse.filterIsInstance<ServerMessage.SocialNotice>().isEmpty())
        val listedInvitation = engine.handle(guestId, ClientMessage.GetRoomInvitations)
            .map(Delivery::message)
            .filterIsInstance<ServerMessage.RoomInvitationsData>()
            .single()
            .invitations
            .single()
        assertEquals(invitation.invitationId, listedInvitation.invitationId)

        currentTimeMillis += 6 * 60_000L
        val expiredInvitations = engine.cleanupExpiredSessions()
            .map(Delivery::message)
            .filterIsInstance<ServerMessage.RoomInvitationsData>()
        assertTrue(expiredInvitations.all { it.invitations.isEmpty() })
        assertTrue(expiredInvitations.all { it.outgoingFriendUserIds.isEmpty() })

        val declinedInvitation = engine.handle(
            hostId,
            ClientMessage.InviteFriend(guestId, room.roomId)
        ).map(Delivery::message).filterIsInstance<ServerMessage.RoomInvitation>().single()
        val declineResponse = engine.handle(
            guestId,
            ClientMessage.RespondRoomInvitation(declinedInvitation.invitationId, accept = false)
        ).map(Delivery::message)
        val invitationStatesAfterDecline =
            declineResponse.filterIsInstance<ServerMessage.RoomInvitationsData>()
        assertTrue(invitationStatesAfterDecline.size >= 2)
        assertTrue(invitationStatesAfterDecline.all { it.invitations.isEmpty() })
        assertTrue(invitationStatesAfterDecline.all { it.outgoingFriendUserIds.isEmpty() })

        val activeInvitation = engine.handle(
            hostId,
            ClientMessage.InviteFriend(guestId, room.roomId)
        ).map(Delivery::message).filterIsInstance<ServerMessage.RoomInvitation>().single()

        val acceptResponse = engine.handle(
            guestId,
            ClientMessage.RespondRoomInvitation(activeInvitation.invitationId, accept = true)
        ).map(Delivery::message)
        assertEquals(1, acceptResponse.filterIsInstance<ServerMessage.RoomUpdated>().size)
        engine.handle(hostId, ClientMessage.SetReady(room.roomId, true))
        val started = engine.handle(guestId, ClientMessage.SetReady(room.roomId, true))
            .map(Delivery::message).filterIsInstance<ServerMessage.GameStarted>()

        assertEquals(1, started.size)
        assertEquals(setOf(hostId, guestId), started.first().game.players.map { it.id }.toSet())
        assertEquals(50, started.first().game.numbers.size)
        assertTrue(
            acceptResponse.filterIsInstance<ServerMessage.RoomInvitationsData>()
                .all { it.invitations.isEmpty() }
        )
        assertTrue(
            acceptResponse.filterIsInstance<ServerMessage.RoomInvitationsData>()
                .all { it.outgoingFriendUserIds.isEmpty() }
        )
    }

    @Test
    fun `when several invitees accept the same room only the first gets the seat`() = runTest {
        val hostId = UUID.randomUUID().toString()
        val firstId = UUID.randomUUID().toString()
        val secondId = UUID.randomUUID().toString()
        val friends = object : FriendRepository {
            override suspend fun load(userId: String) = StoredFriends()
            override suspend fun sendRequest(userId: String, playerCode: String, nowMillis: Long) = FriendRequestResult.PlayerNotFound
            override suspend fun respond(userId: String, requestId: String, accept: Boolean, nowMillis: Long) = FriendResponseResult.NotFound
            override suspend fun cancelRequest(userId: String, requestId: String) = FriendCancellationResult.NotFound
            override suspend fun removeFriend(userId: String, friendUserId: String) = SocialMutationResult.NotFound
            override suspend fun blockPlayer(userId: String, playerUserId: String, nowMillis: Long) = SocialMutationResult.NotFound
            override suspend fun unblockPlayer(userId: String, playerUserId: String) = SocialMutationResult.NotFound
            override suspend fun areFriends(firstUserId: String, secondUserId: String) = hostId in setOf(firstUserId, secondUserId)
            override suspend fun isBlockedEitherWay(firstUserId: String, secondUserId: String) = false
        }
        val engine = GameEngine(rankedPlayLimit = true, friendRepository = friends)
        for ((id, name) in listOf(hostId to "Host", firstId to "First", secondId to "Second")) {
            engine.connectAccount(AuthenticatedAccount(UUID.fromString(id), name))
        }
        val room = engine.handle(hostId, ClientMessage.CreateRoom("Invite race", PASSWORD, ProtocolGameMode.ORDER))
            .map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
        suspend fun invite(id: String) = engine.handle(hostId, ClientMessage.InviteFriend(id, room.roomId))
            .map(Delivery::message).filterIsInstance<ServerMessage.RoomInvitation>().single()
        val firstInvitation = invite(firstId)
        val secondInvitation = invite(secondId)

        val results = coroutineScope {
            listOf(firstId to firstInvitation, secondId to secondInvitation).map { (id, invitation) ->
                async { id to engine.handle(id, ClientMessage.RespondRoomInvitation(invitation.invitationId, accept = true)) }
            }.awaitAll()
        }
        val winners = results.filter { (_, deliveries) -> deliveries.any { it.message is ServerMessage.RoomUpdated } }
        assertEquals(1, winners.size)
        val (loserId, loserDeliveries) = results.single { it !in winners }
        assertEquals("ROOM_FULL", loserDeliveries.map(Delivery::message).filterIsInstance<ServerMessage.Error>().single().code)
        // The winner's accept tells the other invitee to drop the stale invitation.
        val winnerDeliveries = winners.single().second
        assertTrue(winnerDeliveries.any { delivery ->
            val message = delivery.message
            message is ServerMessage.RoomInvitationsData && loserId in delivery.recipients.orEmpty() &&
                message.invitations.isEmpty()
        })
        val seated = winnerDeliveries.map(Delivery::message).filterIsInstance<ServerMessage.RoomUpdated>().single().game
        assertEquals(setOf(hostId, winners.single().first), seated.players.map { it.id }.toSet())
        // The late tap was answered once; the closed invitation is then gone and never grants a second seat.
        val retry = engine.handle(loserId, ClientMessage.RespondRoomInvitation(
            (if (loserId == firstId) firstInvitation else secondInvitation).invitationId, accept = true))
        assertEquals("INVITATION_EXPIRED", retry.map(Delivery::message).filterIsInstance<ServerMessage.Error>().single().code)
    }

    @Test
    fun `player leaving a waiting room closes it for the host`() = runTest {
        val repository = InMemoryActiveRoomRepository()
        val engine = GameEngine(rankedPlayLimit = true, activeRoomRepository = repository)
        val host = engine.connectOnlineTestPlayer("Host")
        val guest = engine.connectOnlineTestPlayer("Guest")
        val room = engine.handle(
            host.playerId,
            ClientMessage.CreateRoom("Waiting room", PASSWORD, ProtocolGameMode.ORDER)
        ).map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
        engine.handle(guest.playerId, ClientMessage.JoinRoom(room.roomId, PASSWORD))

        val leaving = engine.handle(guest.playerId, ClientMessage.LeaveRoom(room.roomId))
        val closedForHost = leaving.single {
            it.recipients?.contains(host.playerId) == true && it.message is ServerMessage.RoomClosed
        }.message as ServerMessage.RoomClosed

        assertEquals(room.roomId, closedForHost.roomId)
        assertTrue(repository.loadAll().isEmpty())
        assertTrue(
            engine.handle(host.playerId, ClientMessage.SetReady(room.roomId, true))
                .map(Delivery::message)
                .filterIsInstance<ServerMessage.Error>()
                .any { it.code == "ROOM_NOT_FOUND" }
        )
    }

    @Test
    fun `clan applicant only becomes a member after owner approval`() = runTest {
        val ownerId = UUID.randomUUID().toString()
        val applicantId = UUID.randomUUID().toString()
        val clanId = UUID.randomUUID().toString()
        val members = linkedSetOf(ownerId)
        val pending = linkedSetOf<String>()
        val notifications = InMemoryNotificationRepository()
        val profiles = mapOf(
            ownerId to PlayerProfileSnapshot(ownerId, "Bang chủ", "OWNER01", clanId = clanId, clanName = "Speed"),
            applicantId to PlayerProfileSnapshot(applicantId, "Tân binh", "NEWBIE01")
        )
        val profileRepository = object : PlayerProfileRepository {
            override suspend fun findByPlayerId(playerId: String): PlayerProfileSnapshot? =
                profiles[playerId]?.copy(
                    clanId = clanId.takeIf { playerId in members },
                    clanName = "Speed".takeIf { playerId in members }
                )
            override suspend fun updateProfile(playerId: String, displayName: String, avatarId: String?) = false
        }
        val clanRepository = object : ClanRepository {
            private fun snapshot() = ClanSnapshot(
                id = clanId,
                name = "Speed",
                description = "Nhanh là thắng",
                ownerId = ownerId,
                members = members.map { memberId ->
                    ClanMemberSnapshot(
                        userId = memberId,
                        displayName = profiles.getValue(memberId).displayName,
                        role = if (memberId == ownerId) ClanRole.LEADER else ClanRole.MEMBER,
                        trophies = 1_000
                    )
                },
                trophies = 1_000,
                joinRequests = pending.map { userId ->
                    val profile = profiles.getValue(userId)
                    ClanJoinRequestSnapshot(userId, profile.displayName, profile.playerCode, 1_000L)
                }
            )

            override suspend fun createClan(ownerId: String, name: String, description: String) =
                ClanCreationResult(ClanCreationStatus.FAILED)
            override suspend fun requestJoinClan(userId: String, clanId: String): ClanJoinRequestResult {
                if (userId in members) return ClanJoinRequestResult.ALREADY_MEMBER
                pending += userId
                return ClanJoinRequestResult.REQUESTED
            }
            override suspend fun respondJoinRequest(
                clanId: String,
                ownerId: String,
                userId: String,
                accept: Boolean
            ): ClanJoinResponseResult {
                if (!pending.remove(userId)) return ClanJoinResponseResult.REQUEST_NOT_FOUND
                if (accept) members += userId
                return if (accept) ClanJoinResponseResult.APPROVED else ClanJoinResponseResult.REJECTED
            }
            override suspend fun getPendingJoinClanIds(userId: String) =
                if (userId in pending) listOf(clanId) else emptyList()
            override suspend fun leaveClan(userId: String) = members.remove(userId)
            override suspend fun getClanByUserId(userId: String) = snapshot().takeIf { userId in members }
            override suspend fun getClanById(clanId: String) = snapshot().takeIf { it.id == clanId }
            override suspend fun getClanList(limit: Int, offset: Int, query: String?) = listOf(
                ClanSummarySnapshot(clanId, "Speed", members.size, 50, 1_000)
            )
            override suspend fun kickMember(clanId: String, currentUserId: String, targetUserId: String) = false
            override suspend fun updateLogoId(clanId: String, ownerId: String, logoId: String) = ClanLogoUpdateStatus.FAILED
            override suspend fun addClanTrophies(clanId: String, amount: Int) = false
            override suspend fun addQuestProgress(clanId: String, userId: String, amount: Int) = false
            override suspend fun claimQuestReward(clanId: String, userId: String) = false
        }
        val engine = GameEngine(rankedPlayLimit = true, 
            playerProfileRepository = profileRepository,
            clanRepository = clanRepository,
            notificationRepository = notifications
        )
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(ownerId), "Bang chủ"))
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(applicantId), "Tân binh"))

        val request = engine.handle(applicantId, ClientMessage.JoinClan(clanId))
        assertTrue(applicantId in pending)
        assertFalse(applicantId in members)
        assertEquals(
            "request_join_clan",
            request.map(Delivery::message).filterIsInstance<ServerMessage.ClanActionResult>().single().action
        )
        val joinRequestNotification = notifications.loadNotifications(ownerId).single()
        assertEquals(TextKey.PendingApproval.name, joinRequestNotification.titleKey)
        assertEquals(TextKey.NotificationClanJoinRequestMessage.name, joinRequestNotification.messageKey)
        assertEquals(
            mapOf("player" to "Tân binh", "playerId" to applicantId, "clanId" to clanId, "clan" to "Speed"),
            joinRequestNotification.messageArgs
        )

        val approval = engine.handle(
            ownerId,
            ClientMessage.RespondClanJoinRequest(clanId, applicantId, accept = true)
        )
        assertFalse(applicantId in pending)
        assertTrue(applicantId in members)
        assertTrue(
            approval.any {
                it.recipients == setOf(applicantId) &&
                    (it.message as? ServerMessage.ClanActionResult)?.action == "join_clan_approved"
            }
        )
        val approvalNotification = notifications.loadNotifications(applicantId).single()
        assertEquals(TextKey.NotificationClanJoinApprovedTitle.name, approvalNotification.titleKey)
        assertEquals(TextKey.ClanJoinApprovedNotice.name, approvalNotification.messageKey)
        assertEquals(mapOf("clanId" to clanId, "clan" to "Speed"), approvalNotification.messageArgs)
    }

    @Test
    fun `account donation returns authoritative result and refreshed clan`() = runTest {
        val playerId = UUID.randomUUID().toString()
        val clanId = UUID.randomUUID().toString()
        val requestId = UUID.randomUUID().toString()
        var recordedDonation: ClientMessage.DonateToClan? = null
        val updatedClan = ClanSnapshot(
            id = clanId,
            name = "Speed",
            description = "Nhanh là thắng",
            ownerId = playerId,
            members = emptyList(),
            trophies = 1_000,
            level = 2,
            experiencePoints = 1_000,
            nextLevelExperience = 1_500,
            donatedGold = 10_000
        )
        val clans = object : ClanRepository by NoOpClanRepository {
            override suspend fun donateToClan(
                userId: String,
                clanId: String,
                requestId: String,
                currency: ClanDonationCurrency,
                amount: Int
            ): ClanDonationResult {
                recordedDonation = ClientMessage.DonateToClan(clanId, requestId, currency, amount)
                return ClanDonationResult(
                    status = ClanDonationStatus.APPLIED,
                    experienceGranted = 1_000,
                    clanLevel = 2
                )
            }

            override suspend fun getClanById(clanId: String) = updatedClan.takeIf { it.id == clanId }
        }
        val engine = GameEngine(rankedPlayLimit = true, clanRepository = clans)
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(playerId), "Donor"))
        val command = ClientMessage.DonateToClan(
            clanId = clanId,
            requestId = requestId,
            currency = ClanDonationCurrency.GOLD,
            amount = 10_000
        )

        val response = engine.handle(playerId, command).map(Delivery::message)

        assertEquals(command, recordedDonation)
        assertEquals(
            ServerMessage.ClanDonationResult(
                requestId = requestId,
                status = ClanDonationStatus.APPLIED,
                currency = ClanDonationCurrency.GOLD,
                experienceGranted = 1_000,
                clanLevel = 2
            ),
            response.filterIsInstance<ServerMessage.ClanDonationResult>().single()
        )
        assertEquals(updatedClan, response.filterIsInstance<ServerMessage.ClanInfoData>().single().clan)
    }

    @Test
    fun `room invitation and notification survive engine restart`() = runTest {
        val hostId = UUID.randomUUID().toString()
        val guestId = UUID.randomUUID().toString()
        val friendRepository = friendRepositoryForPair(hostId, guestId)
        val activeRooms = InMemoryActiveRoomRepository()
        val notifications = InMemoryNotificationRepository()
        val firstEngine = GameEngine(rankedPlayLimit = true, 
            friendRepository = friendRepository,
            activeRoomRepository = activeRooms,
            notificationRepository = notifications,
            nowMillis = { 10_000L }
        )
        firstEngine.connectAccount(AuthenticatedAccount(UUID.fromString(hostId), "Host"))
        firstEngine.connectAccount(AuthenticatedAccount(UUID.fromString(guestId), "Guest"))
        val room = firstEngine.handle(
            hostId,
            ClientMessage.CreateRoom("Restart invitation", PASSWORD, ProtocolGameMode.ORDER)
        ).map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
        val invitation = firstEngine.handle(hostId, ClientMessage.InviteFriend(guestId, room.roomId))
            .map(Delivery::message).filterIsInstance<ServerMessage.RoomInvitation>().single()

        val restartedEngine = GameEngine(rankedPlayLimit = true, 
            friendRepository = friendRepository,
            activeRoomRepository = activeRooms,
            notificationRepository = notifications,
            nowMillis = { 20_000L }
        )
        restartedEngine.connectAccount(AuthenticatedAccount(UUID.fromString(hostId), "Host"))
        restartedEngine.connectAccount(AuthenticatedAccount(UUID.fromString(guestId), "Guest"))

        val restoredInvitation = restartedEngine.handle(guestId, ClientMessage.GetRoomInvitations)
            .map(Delivery::message).filterIsInstance<ServerMessage.RoomInvitationsData>()
            .single().invitations.single()
        assertEquals(invitation.invitationId, restoredInvitation.invitationId)
        val restoredNotification = restartedEngine.handle(guestId, ClientMessage.GetNotifications)
            .map(Delivery::message).filterIsInstance<ServerMessage.NotificationsData>()
            .single().notifications.single()
        assertEquals("room:${invitation.invitationId}", restoredNotification.id)
        assertEquals(TextKey.RoomInvitationTitle.name, restoredNotification.titleKey)
        assertEquals(TextKey.NotificationRoomInvitationMessage.name, restoredNotification.messageKey)
        assertEquals(
            mapOf("player" to "Host", "playerId" to hostId, "roomId" to room.roomId, "room" to "Restart invitation"),
            restoredNotification.messageArgs
        )
    }

    @Test
    fun `blocked players cannot receive room invitations`() = runTest {
        val hostId = UUID.randomUUID().toString()
        val guestId = UUID.randomUUID().toString()
        val repository = object : FriendRepository {
            override suspend fun load(userId: String) = StoredFriends()
            override suspend fun sendRequest(userId: String, playerCode: String, nowMillis: Long) =
                FriendRequestResult.Blocked
            override suspend fun respond(userId: String, requestId: String, accept: Boolean, nowMillis: Long) =
                FriendResponseResult.NotFound
            override suspend fun cancelRequest(userId: String, requestId: String) =
                FriendCancellationResult.NotFound
            override suspend fun removeFriend(userId: String, friendUserId: String) =
                SocialMutationResult.NotFound
            override suspend fun blockPlayer(userId: String, playerUserId: String, nowMillis: Long) =
                SocialMutationResult.NotFound
            override suspend fun unblockPlayer(userId: String, playerUserId: String) =
                SocialMutationResult.NotFound
            override suspend fun areFriends(firstUserId: String, secondUserId: String) = true
            override suspend fun isBlockedEitherWay(firstUserId: String, secondUserId: String) = true
        }
        val engine = GameEngine(rankedPlayLimit = true, friendRepository = repository)
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(hostId), "Host"))
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(guestId), "Guest"))
        val room = engine.handle(
            hostId,
            ClientMessage.CreateRoom("Blocked room", PASSWORD, ProtocolGameMode.ORDER)
        ).map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game

        val response = engine.handle(hostId, ClientMessage.InviteFriend(guestId, room.roomId))

        val error = assertIs<ServerMessage.Error>(response.single().message)
        assertEquals("INTERACTION_BLOCKED", error.code)
    }

    @Test
    fun `wrong password cannot join room`() = runTest {
        val fixture = createRoomFixture()
        val deliveries = fixture.engine.handle(
            fixture.guestId,
            ClientMessage.JoinRoom(fixture.roomId, "sai-mat-khau")
        )

        val error = deliveries.map(Delivery::message).filterIsInstance<ServerMessage.Error>().single()
        assertEquals("WRONG_PASSWORD", error.code)
        assertEquals(TextKey.ServerWrongPassword.name, error.messageKey)
    }

    @Test
    fun `invalid room id returns not found without touching persistence`() = runTest {
        val repository = object : ActiveRoomRepository {
            override suspend fun loadAll() = emptyList<StoredActiveRoom>()
            override suspend fun save(room: StoredActiveRoom) = error("Unexpected snapshot save")
            override suspend fun delete(roomId: String) = error("Unexpected snapshot delete")
        }
        val engine = GameEngine(rankedPlayLimit = true, activeRoomRepository = repository)
        val player = engine.connectOnlineTestPlayer("Player")

        val response = engine.handle(
            player.playerId,
            ClientMessage.JoinRoom("not-a-uuid", PASSWORD)
        )

        assertEquals(
            "ROOM_NOT_FOUND",
            response.map(Delivery::message).filterIsInstance<ServerMessage.Error>().single().code
        )
    }

    @Test
    fun `two simultaneous selections advance target only once`() = runTest {
        val fixture = createRoomFixture()
        startRoom(fixture.engine, fixture.hostId, fixture.guestId, fixture.roomId)

        val hostResult = async {
            fixture.engine.handle(
                fixture.hostId,
                ClientMessage.SelectNumber(fixture.roomId, 1, "host-request")
            )
        }
        val guestResult = async {
            fixture.engine.handle(
                fixture.guestId,
                ClientMessage.SelectNumber(fixture.roomId, 1, "guest-request")
            )
        }

        val messages = (hostResult.await() + guestResult.await()).map(Delivery::message)
        val updates = messages.filterIsInstance<ServerMessage.GameStateUpdated>()
        val accepted = updates.single { it.selectionAccepted }
        val rejectedUpdate = updates.single { !it.selectionAccepted }
        val rejected = messages.filterIsInstance<ServerMessage.Error>().single()

        assertEquals(2, accepted.game.currentTarget)
        assertEquals(10, accepted.game.players.sumOf { it.score })
        assertEquals(1, rejectedUpdate.game.players.sumOf { it.wrongSelections })
        assertEquals("WRONG_NUMBER", rejected.code)
        assertNotEquals(accepted.selectedByPlayerId, "")
    }

    @Test
    fun `wrong selection broadcasts updated mistake count immediately in classic mode`() = runTest {
        val fixture = createRoomFixture()
        startRoom(fixture.engine, fixture.hostId, fixture.guestId, fixture.roomId)

        val messages = fixture.engine.handle(
            fixture.hostId,
            ClientMessage.SelectNumber(fixture.roomId, 2, "wrong-classic")
        ).map(Delivery::message)

        val update = messages.filterIsInstance<ServerMessage.GameStateUpdated>().single()
        val host = update.game.players.single { it.id == fixture.hostId }
        assertFalse(update.selectionAccepted)
        assertEquals(1, host.wrongSelections)
        assertEquals(
            "WRONG_NUMBER",
            messages.filterIsInstance<ServerMessage.Error>().single().code
        )
    }

    @Test
    fun `waiting room is hidden while host disconnects and restored on resume`() = runTest {
        var now = 1_000L
        val engine = GameEngine(rankedPlayLimit = true, nowMillis = { now })
        val host = engine.connectOnlineTestPlayer("Hiền")
        engine.handle(
            host.playerId,
            ClientMessage.CreateRoom("Phòng reconnect", PASSWORD, ProtocolGameMode.ORDER)
        )

        assertEquals(1, engine.roomList().rooms.size)
        engine.markDisconnected(host.playerId)
        assertTrue(engine.roomList().rooms.isEmpty())

        now += 10_000L
        val resumed = engine.connectOnlineTestPlayer("Hiền", host.playerId, host.resumeToken)
        assertEquals(host.playerId, resumed.playerId)
        assertEquals(1, engine.roomList().rooms.size)
        assertEquals("Phòng reconnect", resumed.currentGame?.roomName)
    }

    @Test
    fun `room closes after disconnected player exceeds reconnect grace period`() = runTest {
        var now = 1_000L
        val activeRoomRepository = InMemoryActiveRoomRepository()
        val engine = GameEngine(rankedPlayLimit = true, 
            activeRoomRepository = activeRoomRepository,
            nowMillis = { now }
        )
        val host = engine.connectOnlineTestPlayer("Hiền")
        val created = engine.handle(
            host.playerId,
            ClientMessage.CreateRoom("Phòng hết hạn", PASSWORD, ProtocolGameMode.ORDER)
        ).map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single()
        engine.markDisconnected(host.playerId)
        now += 29_999L
        assertTrue(engine.cleanupExpiredSessions().isEmpty())

        now += 1L
        val cleanupMessages = engine.cleanupExpiredSessions().map(Delivery::message)
        assertEquals(1, cleanupMessages.filterIsInstance<ServerMessage.RoomClosed>().size)

        assertTrue(activeRoomRepository.loadAll().isEmpty())
    }

    @Test
    fun `disconnected player resumes current state after opponent continues playing`() = runTest {
        var now = 1_000L
        val engine = GameEngine(rankedPlayLimit = true, nowMillis = { now })
        val host = engine.connectOnlineTestPlayer("Host")
        val guest = engine.connectOnlineTestPlayer("Guest")
        val room = engine.handle(
            host.playerId,
            ClientMessage.CreateRoom("Reconnect during match", PASSWORD, ProtocolGameMode.ORDER)
        ).map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
        startRoom(engine, host.playerId, guest.playerId, room.roomId)

        engine.markDisconnected(host.playerId)
        engine.handle(
            guest.playerId,
            ClientMessage.SelectNumber(room.roomId, 1, "guest-while-host-offline")
        )
        now += 29_999L

        val resumed = engine.connectOnlineTestPlayer("Host", host.playerId, host.resumeToken)
        val restored = assertNotNull(resumed.currentGame)
        assertEquals(room.roomId, restored.roomId)
        assertEquals(2, restored.currentTarget)
        assertEquals(listOf(1), restored.selectedNumbers)

        val continued = engine.handle(
            host.playerId,
            ClientMessage.SelectNumber(room.roomId, 2, "host-after-resume")
        ).map(Delivery::message).filterIsInstance<ServerMessage.GameStateUpdated>().single().game
        assertEquals(3, continued.currentTarget)
        assertEquals(listOf(1, 2), continued.selectedNumbers)
    }

    @Test
    fun `cancelled and disconnected matchmaking entries cannot create ghost matches`() = runTest {
        val firstId = UUID.randomUUID()
        val secondId = UUID.randomUUID()
        val thirdId = UUID.randomUUID()
        var now = 10_000L
        val engine = GameEngine(rankedPlayLimit = true, nowMillis = { now })
        engine.connectAccount(AuthenticatedAccount(firstId, "First"))
        engine.connectAccount(AuthenticatedAccount(secondId, "Second"))
        engine.connectAccount(AuthenticatedAccount(thirdId, "Third"))

        engine.handle(firstId.toString(), ClientMessage.JoinMatchmaking(ProtocolGameMode.ORDER))
        engine.handle(firstId.toString(), ClientMessage.CancelMatchmaking)
        val secondWaiting = engine.handle(
            secondId.toString(),
            ClientMessage.JoinMatchmaking(ProtocolGameMode.ORDER)
        ).map(Delivery::message)
        assertTrue(secondWaiting.filterIsInstance<ServerMessage.GameStarted>().isEmpty())
        assertTrue(secondWaiting.filterIsInstance<ServerMessage.MatchmakingStatus>().single().isSearching)
        engine.handle(secondId.toString(), ClientMessage.CancelMatchmaking)

        engine.handle(firstId.toString(), ClientMessage.JoinMatchmaking(ProtocolGameMode.ORDER))
        engine.markDisconnected(firstId.toString())
        now += 120_000L
        engine.advanceMatchmaking { assertTrue(it.isEmpty()) }
        val thirdWaiting = engine.handle(
            thirdId.toString(),
            ClientMessage.JoinMatchmaking(ProtocolGameMode.ORDER)
        ).map(Delivery::message)
        assertTrue(thirdWaiting.filterIsInstance<ServerMessage.GameStarted>().isEmpty())
        assertTrue(thirdWaiting.filterIsInstance<ServerMessage.MatchmakingStatus>().single().isSearching)

        engine.connectAccount(AuthenticatedAccount(firstId, "First"))
        val matched = engine.handle(
            firstId.toString(),
            ClientMessage.JoinMatchmaking(ProtocolGameMode.ORDER)
        ).map(Delivery::message).filterIsInstance<ServerMessage.GameStarted>().single().game
        assertEquals(setOf(firstId.toString(), thirdId.toString()), matched.players.map { it.id }.toSet())
    }

    @Test
    fun `a failed result save is counted for alerts (#220)`() = runTest {
        var attempts = 0
        val engine = GameEngine(rankedPlayLimit = true, matchResultRepository = MatchResultRepository {
            attempts++
            if (attempts == 1) error("database unavailable")
        })
        assertTrue(engine.renderSettlementMetrics().contains("fasttowin_match_settlement_failures_total 0"))
        val host = engine.connectOnlineTestPlayer("Host")
        val guest = engine.connectOnlineTestPlayer("Guest")
        val room = engine.handle(
            host.playerId,
            ClientMessage.CreateRoom("Settlement failure", PASSWORD, ProtocolGameMode.ORDER)
        ).map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
        startRoom(engine, host.playerId, guest.playerId, room.roomId)

        engine.handle(host.playerId, ClientMessage.LeaveRoom(room.roomId))

        assertTrue(attempts >= 1)
        assertTrue(engine.renderSettlementMetrics().contains("fasttowin_match_settlement_failures_total 1"))
        assertTrue(engine.renderSettlementMetrics().contains("fasttowin_match_settlement_timeouts_total 0"))
        assertTrue(engine.renderSettlementMetrics().contains("fasttowin_match_settlement_replays_total 0"))
    }

    @Test
    fun `leaving an active room counts as a loss and persists the result`() = runTest {
        val repository = InMemoryActiveRoomRepository()
        val savedMatches = mutableListOf<CompletedMatch>()
        val engine = GameEngine(rankedPlayLimit = true, 
            activeRoomRepository = repository,
            matchResultRepository = MatchResultRepository { savedMatches += it }
        )
        val host = engine.connectOnlineTestPlayer("Host")
        val guest = engine.connectOnlineTestPlayer("Guest")
        val room = engine.handle(
            host.playerId,
            ClientMessage.CreateRoom("Leave active room", PASSWORD, ProtocolGameMode.ORDER)
        ).map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
        startRoom(engine, host.playerId, guest.playerId, room.roomId)
        assertEquals(room.roomId, repository.loadAll().single().roomId)

        val leaveDeliveries = engine.handle(host.playerId, ClientMessage.LeaveRoom(room.roomId))
        val finishedDelivery = leaveDeliveries.single { it.message is ServerMessage.GameFinished }
        val finished = (finishedDelivery.message as ServerMessage.GameFinished).game
        assertEquals(guest.playerId, finished.winnerPlayerId)
        assertEquals(setOf(host.playerId, guest.playerId), finishedDelivery.recipients)
        assertTrue(leaveDeliveries.none { it.message is ServerMessage.RoomClosed })
        assertEquals(com.hienthai.fastowin.protocol.RoomPhase.FINISHED, repository.loadAll().single().phase)
        assertTrue(repository.loadAll().single().departedPlayerIds.isEmpty())
        val saved = savedMatches.single()
        assertEquals(guest.playerId, saved.winnerPlayerId)
        val savedHost = saved.players.single { it.playerId == host.playerId }
        val savedGuest = saved.players.single { it.playerId == guest.playerId }
        assertEquals(MatchOutcome.LOSS, savedHost.outcome)
        assertTrue(savedHost.intentionalLeave)
        assertEquals(MatchOutcome.WIN, savedGuest.outcome)
        assertFalse(savedGuest.intentionalLeave)

        val rejected = engine.handle(
            guest.playerId,
            ClientMessage.SelectNumber(room.roomId, 1, "after-opponent-left")
        ).map(Delivery::message).filterIsInstance<ServerMessage.Error>().single()
        assertEquals("GAME_NOT_PLAYING", rejected.code)

        val hostReconnect = engine.connectOnlineTestPlayer("Host", host.playerId, host.resumeToken)
        val guestReconnect = engine.connectOnlineTestPlayer("Guest", guest.playerId, guest.resumeToken)
        assertEquals(room.roomId, hostReconnect.currentGame?.roomId)
        assertEquals(room.roomId, guestReconnect.currentGame?.roomId)

        val rematchRequested = engine.handle(
            guest.playerId,
            ClientMessage.RespondRematch(room.roomId, accept = true)
        ).map(Delivery::message).filterIsInstance<ServerMessage.RematchStatus>().single()
        assertEquals(RematchEvent.REQUESTED, rematchRequested.event)
        val restarted = engine.handle(
            host.playerId,
            ClientMessage.RespondRematch(room.roomId, accept = true)
        ).map(Delivery::message).filterIsInstance<ServerMessage.GameStarted>().single()
        assertEquals(com.hienthai.fastowin.protocol.RoomPhase.PLAYING, restarted.game.phase)

        engine.handle(host.playerId, ClientMessage.LeaveRoom(room.roomId))
        engine.handle(host.playerId, ClientMessage.LeaveRoom(room.roomId))
        engine.handle(guest.playerId, ClientMessage.LeaveRoom(room.roomId))
        assertTrue(repository.loadAll().isEmpty())
    }

    @Test
    fun `leaving a completed result only returns that player to lobby`() = runTest {
        val repository = InMemoryActiveRoomRepository()
        val engine = GameEngine(rankedPlayLimit = true, activeRoomRepository = repository)
        val host = engine.connectOnlineTestPlayer("Host")
        val guest = engine.connectOnlineTestPlayer("Guest")
        val room = engine.handle(
            host.playerId,
            ClientMessage.CreateRoom("Independent result exit", PASSWORD, ProtocolGameMode.ORDER)
        ).map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
        startRoom(engine, host.playerId, guest.playerId, room.roomId)
        repeat(50) { index ->
            engine.handle(
                host.playerId,
                ClientMessage.SelectNumber(room.roomId, index + 1, "complete-result-$index")
            )
        }

        val hostExit = engine.handle(host.playerId, ClientMessage.LeaveRoom(room.roomId))
        val closed = hostExit.single { it.message is ServerMessage.RoomClosed }
        assertEquals(setOf(host.playerId), closed.recipients)
        assertTrue(hostExit.none { it.recipients?.contains(guest.playerId) == true })
        assertEquals(setOf(host.playerId), repository.loadAll().single().departedPlayerIds)
        assertEquals(
            room.roomId,
            engine.connectOnlineTestPlayer("Guest", guest.playerId, guest.resumeToken).currentGame?.roomId
        )
        assertEquals(null, engine.connectOnlineTestPlayer("Host", host.playerId, host.resumeToken).currentGame)

        engine.handle(guest.playerId, ClientMessage.LeaveRoom(room.roomId))
        assertTrue(repository.loadAll().isEmpty())
    }

    @Test
    fun `emoji is broadcast to both players during a match`() = runTest {
        val engine = GameEngine(rankedPlayLimit = true)
        val host = engine.connectOnlineTestPlayer("Host")
        val guest = engine.connectOnlineTestPlayer("Guest")
        val room = engine.handle(
            host.playerId,
            ClientMessage.CreateRoom("Emoji room", PASSWORD, ProtocolGameMode.ORDER)
        ).map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
        startRoom(engine, host.playerId, guest.playerId, room.roomId)

        val delivery = engine.handle(host.playerId, ClientMessage.SendEmoji(room.roomId, "😂")).single()
        val broadcast = assertIs<ServerMessage.EmojiBroadcast>(delivery.message)
        assertEquals(host.playerId, broadcast.senderPlayerId)
        assertEquals("😂", broadcast.emojiId)
        assertEquals(setOf(host.playerId, guest.playerId), delivery.recipients)
    }

    @Test
    fun `completed match is persisted once with winner and statistics outcome`() = runTest {
        val savedMatches = mutableListOf<CompletedMatch>()
        val repository = MatchResultRepository { match -> savedMatches += match }
        val engine = GameEngine(rankedPlayLimit = true, matchResultRepository = repository)
        val host = engine.connectOnlineTestPlayer("Hiền")
        val guest = engine.connectOnlineTestPlayer("Hiếu")
        val room = engine.handle(
            host.playerId,
            ClientMessage.CreateRoom("Phòng lịch sử", PASSWORD, ProtocolGameMode.ORDER)
        ).map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
        startRoom(engine, host.playerId, guest.playerId, room.roomId)

        val firstWrong = engine.handle(
            host.playerId,
            ClientMessage.SelectNumber(room.roomId, 50, "same-wrong-request")
        )
        val duplicateWrong = engine.handle(
            host.playerId,
            ClientMessage.SelectNumber(room.roomId, 50, "same-wrong-request")
        )
        assertEquals(
            firstWrong.map(Delivery::message).filterIsInstance<ServerMessage.Error>(),
            duplicateWrong.map(Delivery::message).filterIsInstance<ServerMessage.Error>()
        )

        repeat(50) { index ->
            engine.handle(
                host.playerId,
                ClientMessage.SelectNumber(room.roomId, index + 1, "finish-$index")
            )
        }
        engine.handle(
            host.playerId,
            ClientMessage.SelectNumber(room.roomId, 50, "finish-49")
        )

        val saved = assertNotNull(savedMatches.singleOrNull())
        assertEquals(room.roomId, saved.matchId)
        assertEquals(host.playerId, saved.winnerPlayerId)
        assertEquals(MatchOutcome.WIN, saved.players.single { it.playerId == host.playerId }.outcome)
        assertEquals(MatchOutcome.LOSS, saved.players.single { it.playerId == guest.playerId }.outcome)
        assertEquals(500, saved.players.single { it.playerId == host.playerId }.score)
        assertEquals(51, saved.events.size)
        assertEquals(50, saved.events.count { it.result == SelectionResult.ACCEPTED })
        assertEquals(1, saved.events.count { it.result == SelectionResult.REJECTED })
        assertEquals(1, saved.events.single { it.result == SelectionResult.REJECTED }.expectedNumber)
    }

    @Test
    fun `rematch starts only after both players agree and uses a new match id`() = runTest {
        val savedMatches = mutableListOf<CompletedMatch>()
        val engine = GameEngine(rankedPlayLimit = true, matchResultRepository = MatchResultRepository { savedMatches += it })
        val host = engine.connectOnlineTestPlayer("Host")
        val guest = engine.connectOnlineTestPlayer("Guest")
        val room = engine.handle(
            host.playerId,
            ClientMessage.CreateRoom("Rematch room", PASSWORD, ProtocolGameMode.ORDER)
        ).map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
        startRoom(engine, host.playerId, guest.playerId, room.roomId)
        repeat(50) { index ->
            engine.handle(host.playerId, ClientMessage.SelectNumber(room.roomId, index + 1, "round-one-$index"))
        }

        val rematchInvitation = engine.handle(host.playerId, ClientMessage.RequestRematch(room.roomId))
            .single { it.message is ServerMessage.RematchStatus }
        assertEquals(setOf(host.playerId, guest.playerId), rematchInvitation.recipients)
        val waiting = (rematchInvitation.message as ServerMessage.RematchStatus).game
        assertEquals(listOf(host.playerId), waiting.rematchRequestedPlayerIds)
        assertEquals(com.hienthai.fastowin.protocol.RoomPhase.FINISHED, waiting.phase)

        val restarted = engine.handle(guest.playerId, ClientMessage.RequestRematch(room.roomId))
            .map(Delivery::message).filterIsInstance<ServerMessage.GameStarted>().single().game
        assertEquals(com.hienthai.fastowin.protocol.RoomPhase.PLAYING, restarted.phase)
        assertNotEquals(room.matchId, restarted.matchId)
        assertEquals(1, restarted.currentTarget)
        assertTrue(restarted.rematchRequestedPlayerIds.isEmpty())
        assertTrue(restarted.players.all { it.score == 0 })
        assertEquals(1, savedMatches.size)
    }

    @Test
    fun `player can cancel and opponent can decline a pending rematch`() = runTest {
        val engine = GameEngine(rankedPlayLimit = true)
        val host = engine.connectOnlineTestPlayer("Host")
        val guest = engine.connectOnlineTestPlayer("Guest")
        val room = engine.handle(
            host.playerId,
            ClientMessage.CreateRoom("Rematch response", PASSWORD, ProtocolGameMode.ORDER)
        ).map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
        startRoom(engine, host.playerId, guest.playerId, room.roomId)
        repeat(50) { index ->
            engine.handle(host.playerId, ClientMessage.SelectNumber(room.roomId, index + 1, "finish-$index"))
        }

        engine.handle(host.playerId, ClientMessage.RespondRematch(room.roomId, accept = true))
        val cancelled = engine.handle(host.playerId, ClientMessage.RespondRematch(room.roomId, accept = false))
            .map(Delivery::message).filterIsInstance<ServerMessage.RematchStatus>().single()
        assertEquals(RematchEvent.CANCELLED, cancelled.event)
        assertEquals(host.playerId, cancelled.actorPlayerId)
        assertTrue(cancelled.game.rematchRequestedPlayerIds.isEmpty())
        assertEquals(null, cancelled.game.rematchExpiresAtEpochMillis)

        engine.handle(host.playerId, ClientMessage.RespondRematch(room.roomId, accept = true))
        val declined = engine.handle(guest.playerId, ClientMessage.RespondRematch(room.roomId, accept = false))
            .map(Delivery::message).filterIsInstance<ServerMessage.RematchStatus>().single()
        assertEquals(RematchEvent.DECLINED, declined.event)
        assertEquals(guest.playerId, declined.actorPlayerId)
        assertTrue(declined.game.rematchRequestedPlayerIds.isEmpty())
    }

    @Test
    fun `pending rematch expires on the server`() = runTest {
        var now = 10_000L
        val engine = GameEngine(rankedPlayLimit = true, rematchTimeoutMillis = 1_000L, nowMillis = { now })
        val host = engine.connectOnlineTestPlayer("Host")
        val guest = engine.connectOnlineTestPlayer("Guest")
        val room = engine.handle(
            host.playerId,
            ClientMessage.CreateRoom("Expiring rematch", PASSWORD, ProtocolGameMode.ORDER)
        ).map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
        startRoom(engine, host.playerId, guest.playerId, room.roomId)
        repeat(50) { index ->
            engine.handle(host.playerId, ClientMessage.SelectNumber(room.roomId, index + 1, "finish-$index"))
        }

        val requested = engine.handle(host.playerId, ClientMessage.RespondRematch(room.roomId, accept = true))
            .map(Delivery::message).filterIsInstance<ServerMessage.RematchStatus>().single()
        assertEquals(now, requested.game.serverTimeEpochMillis)
        assertEquals(11_000L, requested.game.rematchExpiresAtEpochMillis)

        now = 11_001L
        val expired = engine.advanceTimedGames()
            .map(Delivery::message).filterIsInstance<ServerMessage.RematchStatus>().single()
        assertEquals(RematchEvent.EXPIRED, expired.event)
        assertTrue(expired.game.rematchRequestedPlayerIds.isEmpty())
        assertEquals(null, expired.game.rematchExpiresAtEpochMillis)
    }

    @Test
    fun `game snapshot reports per-player accuracy reaction and duration`() = runTest {
        var now = 1_000L
        val engine = GameEngine(rankedPlayLimit = true, nowMillis = { now })
        val host = engine.connectOnlineTestPlayer("Host")
        val guest = engine.connectOnlineTestPlayer("Guest")
        val room = engine.handle(
            host.playerId,
            ClientMessage.CreateRoom("Performance room", PASSWORD, ProtocolGameMode.ORDER)
        ).map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
        startRoom(engine, host.playerId, guest.playerId, room.roomId)

        now = 1_100L
        engine.handle(host.playerId, ClientMessage.SelectNumber(room.roomId, 2, "wrong"))
        repeat(50) { index ->
            now += 100L
            engine.handle(host.playerId, ClientMessage.SelectNumber(room.roomId, index + 1, "correct-$index"))
        }
        val finished = assertNotNull(
            engine.connectOnlineTestPlayer("Host", host.playerId, host.resumeToken).currentGame
        )
        val hostResult = finished.players.single { it.id == host.playerId }
        assertEquals(50, hostResult.correctSelections)
        assertEquals(1, hostResult.wrongSelections)
        assertEquals(102L, hostResult.averageReactionMillis)
        assertEquals(11, hostResult.fastestSegmentStart)
        assertEquals(20, hostResult.fastestSegmentEnd)
        assertEquals(100L, hostResult.fastestSegmentAverageMillis)
        assertEquals(1, hostResult.slowestSegmentStart)
        assertEquals(10, hostResult.slowestSegmentEnd)
        assertEquals(110L, hostResult.slowestSegmentAverageMillis)
        assertEquals(host.playerId, finished.winnerPlayerId)
        assertEquals(5_100L, assertNotNull(finished.finishedAtEpochMillis) - assertNotNull(finished.startedAtEpochMillis))
    }

    @Test
    fun `rematch vote survives engine restart`() = runTest {
        val identityRepository = InMemoryGuestIdentityRepository()
        val activeRoomRepository = InMemoryActiveRoomRepository()
        val firstEngine = GameEngine(rankedPlayLimit = true, 
            identityRepository = identityRepository,
            activeRoomRepository = activeRoomRepository
        )
        val host = firstEngine.connectOnlineTestPlayer("Host")
        val guest = firstEngine.connectOnlineTestPlayer("Guest")
        val room = firstEngine.handle(
            host.playerId,
            ClientMessage.CreateRoom("Persistent rematch", PASSWORD, ProtocolGameMode.ORDER)
        ).map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
        startRoom(firstEngine, host.playerId, guest.playerId, room.roomId)
        repeat(50) { index ->
            firstEngine.handle(
                host.playerId,
                ClientMessage.SelectNumber(room.roomId, index + 1, "finish-before-restart-$index")
            )
        }
        firstEngine.handle(host.playerId, ClientMessage.RequestRematch(room.roomId))

        val restartedEngine = GameEngine(rankedPlayLimit = true, 
            identityRepository = identityRepository,
            activeRoomRepository = activeRoomRepository
        )
        val resumedHost = restartedEngine.connectOnlineTestPlayer("Host", host.playerId)
        restartedEngine.connectOnlineTestPlayer("Guest", guest.playerId)
        assertEquals(
            listOf(host.playerId),
            assertNotNull(resumedHost.currentGame).rematchRequestedPlayerIds
        )

        val restarted = restartedEngine.handle(guest.playerId, ClientMessage.RequestRematch(room.roomId))
            .map(Delivery::message).filterIsInstance<ServerMessage.GameStarted>().single().game
        assertEquals(com.hienthai.fastowin.protocol.RoomPhase.PLAYING, restarted.phase)
        assertNotEquals(room.matchId, restarted.matchId)
        assertTrue(restarted.rematchRequestedPlayerIds.isEmpty())
    }

    @Test
    fun `server finishes time attack and persists a draw exactly once`() = runTest {
        var now = 10_000L
        val savedMatches = mutableListOf<CompletedMatch>()
        val engine = GameEngine(rankedPlayLimit = true, 
            matchResultRepository = MatchResultRepository { savedMatches += it },
            nowMillis = { now }
        )
        val host = engine.connectOnlineTestPlayer("Hiền")
        val guest = engine.connectOnlineTestPlayer("Hiếu")
        val room = engine.handle(
            host.playerId,
            ClientMessage.CreateRoom("Phòng 60 giây", PASSWORD, ProtocolGameMode.TIME_ATTACK)
        ).map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
        startRoom(engine, host.playerId, guest.playerId, room.roomId)

        now += 59_999L
        assertTrue(engine.advanceTimedGames().isEmpty())
        now += 1L
        val finished = engine.advanceTimedGames().map(Delivery::message)
            .filterIsInstance<ServerMessage.GameFinished>()
            .single()

        assertEquals(com.hienthai.fastowin.protocol.RoomPhase.FINISHED, finished.game.phase)
        assertEquals(2, savedMatches.single().players.size)
        assertTrue(savedMatches.single().players.all { it.outcome == MatchOutcome.DRAW })
        assertTrue(engine.advanceTimedGames().isEmpty())
        assertEquals(1, savedMatches.size)
    }

    @Test
    fun `selection at time limit broadcasts finish and persists result`() = runTest {
        var now = 10_000L
        val savedMatches = mutableListOf<CompletedMatch>()
        val engine = GameEngine(rankedPlayLimit = true, 
            matchResultRepository = MatchResultRepository { savedMatches += it },
            nowMillis = { now }
        )
        val host = engine.connectOnlineTestPlayer("Host")
        val guest = engine.connectOnlineTestPlayer("Guest")
        val room = engine.handle(
            host.playerId,
            ClientMessage.CreateRoom("Timed race", PASSWORD, ProtocolGameMode.TIME_ATTACK)
        ).map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
        startRoom(engine, host.playerId, guest.playerId, room.roomId)

        now += 60_000L
        val finished = engine.handle(
            host.playerId,
            ClientMessage.SelectNumber(room.roomId, 1, "at-time-limit")
        ).map(Delivery::message).filterIsInstance<ServerMessage.GameFinished>().single()

        assertEquals(com.hienthai.fastowin.protocol.RoomPhase.FINISHED, finished.game.phase)
        assertEquals(setOf(host.playerId, guest.playerId), savedMatches.single().players.map { it.playerId }.toSet())
        assertTrue(engine.advanceTimedGames().isEmpty())
        assertEquals(1, savedMatches.size)
    }

    @Test
    fun `locked modes require the configured player level`() = runTest {
        val engine = GameEngine(rankedPlayLimit = true)
        val guest = engine.connectOnlineTestPlayer("Người mới")

        val result = engine.handle(
            guest.playerId,
            ClientMessage.CreateRoom("Phòng ngẫu nhiên", PASSWORD, ProtocolGameMode.RANDOM_TARGET)
        )

        val error = assertIs<ServerMessage.Error>(result.single().message)
        assertEquals("MODE_LOCKED", error.code)
        assertTrue(error.message.contains("cấp 3"))
    }

    @Test
    fun `shared boards award the highest score even when the other player selects last`() = runTest {
        for (mode in listOf(ProtocolGameMode.ORDER, ProtocolGameMode.RANDOM_TARGET,
            ProtocolGameMode.SPEED_UP, ProtocolGameMode.SURVIVAL, ProtocolGameMode.COMBO,
            ProtocolGameMode.TIME_ATTACK)) {
            val fixture = createUnlockedRoomFixture(mode)
            var snapshot = startRoom(fixture.engine, fixture.hostId, fixture.guestId, fixture.roomId)
            repeat(50) { index ->
                val playerId = if (index < 26) fixture.hostId else fixture.guestId
                snapshot = fixture.engine.handle(playerId, ClientMessage.SelectNumber(
                    fixture.roomId, snapshot.currentTarget, "finish-$index"
                )).map(Delivery::message).filterIsInstance<ServerMessage.GameStateUpdated>().single().game
            }
            assertEquals(fixture.hostId, snapshot.winnerPlayerId, "Highest score must win in $mode")
        }
    }

    @Test
    fun `shared board equal scores persist a draw even when guest selects last`() = runTest {
        val savedMatches = mutableListOf<CompletedMatch>()
        val engine = GameEngine(rankedPlayLimit = true, matchResultRepository = MatchResultRepository { savedMatches += it })
        val host = engine.connectOnlineTestPlayer("Host")
        val guest = engine.connectOnlineTestPlayer("Guest")
        val room = engine.handle(host.playerId, ClientMessage.CreateRoom(
            "Draw regression", PASSWORD, ProtocolGameMode.ORDER
        )).map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
        var snapshot = startRoom(engine, host.playerId, guest.playerId, room.roomId)
        repeat(50) { index ->
            val playerId = if (index < 25) host.playerId else guest.playerId
            snapshot = engine.handle(playerId, ClientMessage.SelectNumber(
                room.roomId, index + 1, "draw-$index"
            )).map(Delivery::message).filterIsInstance<ServerMessage.GameStateUpdated>().single().game
        }
        assertEquals(null, snapshot.winnerPlayerId)
        assertEquals(null, savedMatches.single().winnerPlayerId)
        assertTrue(savedMatches.single().players.all { it.outcome == MatchOutcome.DRAW })
        assertTrue(engine.advanceTimedGames().isEmpty())
        assertEquals(1, savedMatches.size)
    }

    @Test
    fun `time bonus still awards the first independent board finisher`() = runTest {
        val fixture = createUnlockedRoomFixture(ProtocolGameMode.TIME_BONUS)
        var snapshot = startRoom(fixture.engine, fixture.hostId, fixture.guestId, fixture.roomId)
        repeat(50) { index ->
            snapshot = fixture.engine.handle(fixture.guestId, ClientMessage.SelectNumber(
                fixture.roomId, index + 1, "bonus-finish-$index"
            )).map(Delivery::message).filterIsInstance<ServerMessage.GameStateUpdated>().single().game
        }
        assertEquals(fixture.guestId, snapshot.winnerPlayerId)
        assertEquals(0, snapshot.players.single { it.id == fixture.hostId }.score)
    }

    @Test
    fun `time bonus gives each player an independent board and adjusts time`() = runTest {
        val fixture = createUnlockedRoomFixture(ProtocolGameMode.TIME_BONUS)
        val started = startRoom(fixture.engine, fixture.hostId, fixture.guestId, fixture.roomId)
        val hostBefore = started.players.single { it.id == fixture.hostId }
        val guestBefore = started.players.single { it.id == fixture.guestId }

        val updated = fixture.engine.handle(
            fixture.hostId,
            ClientMessage.SelectNumber(fixture.roomId, hostBefore.currentTarget, "bonus-correct")
        ).map(Delivery::message).filterIsInstance<ServerMessage.GameStateUpdated>().single().game
        val hostAfter = updated.players.single { it.id == fixture.hostId }
        val guestAfter = updated.players.single { it.id == fixture.guestId }

        assertEquals(2, hostAfter.currentTarget)
        assertEquals(guestBefore.currentTarget, guestAfter.currentTarget)
        assertEquals(listOf(1), hostAfter.selectedNumbers)
        assertTrue(hostAfter.timeLeftMillis > hostBefore.timeLeftMillis)
    }

    @Test
    fun `combo increases multiplier and wrong selection resets it`() = runTest {
        val fixture = createUnlockedRoomFixture(ProtocolGameMode.COMBO)
        var snapshot = startRoom(fixture.engine, fixture.hostId, fixture.guestId, fixture.roomId)

        repeat(5) { index ->
            val target = snapshot.players.single { it.id == fixture.hostId }.currentTarget
            snapshot = fixture.engine.handle(
                fixture.hostId,
                ClientMessage.SelectNumber(fixture.roomId, target, "combo-$index")
            ).map(Delivery::message).filterIsInstance<ServerMessage.GameStateUpdated>().single().game
        }
        val streak = snapshot.players.single { it.id == fixture.hostId }
        assertEquals(5, streak.combo)
        assertEquals(60, streak.score)

        val wrongNumber = if (streak.currentTarget == 1) 2 else 1
        val reset = fixture.engine.handle(
            fixture.hostId,
            ClientMessage.SelectNumber(fixture.roomId, wrongNumber, "combo-wrong")
        ).map(Delivery::message).filterIsInstance<ServerMessage.GameStateUpdated>().single().game
        assertEquals(0, reset.players.single { it.id == fixture.hostId }.combo)
    }

    @Test
    fun `survival ends after three wrong selections`() = runTest {
        val fixture = createUnlockedRoomFixture(ProtocolGameMode.SURVIVAL)
        val started = startRoom(fixture.engine, fixture.hostId, fixture.guestId, fixture.roomId)
        val target = started.players.single { it.id == fixture.hostId }.currentTarget
        val wrongNumber = if (target == 1) 2 else 1
        var snapshot = started

        repeat(3) { index ->
            snapshot = fixture.engine.handle(
                fixture.hostId,
                ClientMessage.SelectNumber(fixture.roomId, wrongNumber, "survival-$index")
            ).map(Delivery::message).filterIsInstance<ServerMessage.GameStateUpdated>().single().game
        }

        assertEquals(com.hienthai.fastowin.protocol.RoomPhase.FINISHED, snapshot.phase)
        assertEquals(0, snapshot.players.single { it.id == fixture.hostId }.lives)
        assertEquals(fixture.guestId, snapshot.winnerPlayerId)
    }

    @Test
    fun `speed up ends when target deadline expires`() = runTest {
        var now = 1_000L
        val fixture = createUnlockedRoomFixture(ProtocolGameMode.SPEED_UP) { now }
        startRoom(fixture.engine, fixture.hostId, fixture.guestId, fixture.roomId)
        now += 5_001L

        val finished = fixture.engine.advanceTimedGames()
            .map(Delivery::message).filterIsInstance<ServerMessage.GameFinished>().single()

        assertEquals(com.hienthai.fastowin.protocol.RoomPhase.FINISHED, finished.game.phase)
        assertTrue(finished.game.players.all { it.isFinished })
    }

    @Test
    fun `tournament creation rejects zero and negative entry fees before saving`() = runTest {
        val repository = InMemoryTournamentRepository()
        val engine = GameEngine(rankedPlayLimit = true, tournamentRepository = repository)
        val host = engine.connectAccount(AuthenticatedAccount(UUID.randomUUID(), "Host")).playerId

        for (fee in listOf(0, -1)) {
            val deliveries = engine.handle(host, ClientMessage.CreateTournament("Open Cup", ProtocolGameMode.ORDER, fee))
            val error = deliveries.map(Delivery::message).filterIsInstance<ServerMessage.Error>().single()
            assertEquals("INVALID_TOURNAMENT_ENTRY_FEE", error.code)
            assertEquals(TextKey.TournamentEntryFeeMustBePositive.name, error.messageKey)
        }

        assertTrue(repository.loadActive().isEmpty())
    }

    @Test
    fun `public tournament discovery filters private and mismatched tournaments`() = runTest {
        val wallet = object : PlayerProfileRepository {
            override suspend fun findByPlayerId(playerId: String): PlayerProfileSnapshot? = null
            override suspend fun updateProfile(playerId: String, displayName: String, avatarId: String?) = false
            override suspend fun applyWalletTransaction(
                playerId: String, sourceType: String, sourceId: String,
                goldDelta: Int, gemsDelta: Int, xpDelta: Int
            ) = WalletMutationStatus.APPLIED
        }
        val repository = InMemoryTournamentRepository()
        val hosts = List(5) { UUID.randomUUID().toString() }
        repository.save(legacyFreeTournament(hosts[2], "Public Free"))
        val engine = GameEngine(rankedPlayLimit = true, playerProfileRepository = wallet, tournamentRepository = repository)
        hosts.forEachIndexed { index, id -> engine.connectAccount(AuthenticatedAccount(UUID.fromString(id), "Host $index")) }
        val public = engine.handle(hosts[0], ClientMessage.CreateTournament(
            "  Public Cup  ", ProtocolGameMode.ORDER, 100, 4, TournamentVisibility.PUBLIC
        )).tournamentUpdate()
        engine.handle(hosts[1], ClientMessage.CreateTournament(
            "Private Cup", ProtocolGameMode.ORDER, 100, 4, TournamentVisibility.PRIVATE
        ))
        engine.handle(hosts[3], ClientMessage.CreateTournament(
            "Public Survival", ProtocolGameMode.SURVIVAL, 100, 8, TournamentVisibility.PUBLIC
        ))
        val list = engine.handle(hosts[4], ClientMessage.GetPublicTournaments(
            PublicTournamentQuery("  pUbLiC  ", ProtocolGameMode.ORDER, 4, TournamentFeeFilter.PAID)
        )).publicTournamentList()
        assertEquals(listOf(public.tournamentId), list.map { it.tournamentId })
        assertEquals("Public Cup", list.single().name)
        assertEquals(1, list.single().playerCount)
        assertEquals(listOf("Public Free"), engine.handle(hosts[4], ClientMessage.GetPublicTournaments(
            PublicTournamentQuery(fee = TournamentFeeFilter.FREE)
        )).publicTournamentList().map { it.name })
        assertEquals(setOf(hosts[4]), engine.handle(hosts[4], ClientMessage.GetPublicTournaments())
            .single().recipients)
    }

    @Test
    fun `public tournament discovery caps at fifty and orders by remaining slots then newest`() = runTest {
        var now = 1_000L
        val engine = GameEngine(rankedPlayLimit = true, nowMillis = { now++ }, playerProfileRepository = TournamentTestWallet)
        val hosts = List(52) { index -> UUID.randomUUID().toString().also {
            engine.connectAccount(AuthenticatedAccount(UUID.fromString(it), "Host $index"))
        } }
        val created = hosts.take(51).mapIndexed { index, host ->
            engine.handle(host, ClientMessage.CreateTournament(
                "Cup $index", ProtocolGameMode.ORDER, 1, 4, TournamentVisibility.PUBLIC
            )).tournamentUpdate()
        }
        val guest = hosts.last()
        val joined = engine.handle(guest, ClientMessage.JoinPublicTournament(created.first().tournamentId))
            .tournamentUpdate()
        assertEquals(2, joined.players.size)
        val list = engine.handle(hosts[1], ClientMessage.GetPublicTournaments()).publicTournamentList()
        assertEquals(50, list.size)
        assertEquals(created.first().tournamentId, list.first().tournamentId)
        assertEquals(created.last().tournamentId, list[1].tournamentId)
        assertFalse(created[1].tournamentId in list.map { it.tournamentId })
    }

    @Test
    fun `legacy free public tournament remains joinable and survives restoration`() = runTest {
        val repository = InMemoryTournamentRepository()
        val host = UUID.randomUUID().toString()
        val guest = UUID.randomUUID().toString()
        val existing = legacyFreeTournament(host, "Open Cup")
        repository.save(existing)
        val engine = GameEngine(rankedPlayLimit = true, tournamentRepository = repository)
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(host), "Host"))
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(guest), "Guest"))
        val joined = engine.handle(guest, ClientMessage.JoinPublicTournament(existing.tournamentId)).tournamentUpdate()
        assertEquals(listOf(host, guest), joined.players.map { it.playerId })
        assertEquals(0, joined.prizePool)
        assertEquals(1, engine.handle(guest, ClientMessage.JoinPublicTournament(existing.tournamentId))
            .filter { it.message is ServerMessage.Error }.size)
        val restarted = GameEngine(rankedPlayLimit = true, tournamentRepository = repository)
        restarted.connectAccount(AuthenticatedAccount(UUID.fromString(host), "Host"))
        assertEquals(listOf(existing.tournamentId), restarted.handle(host, ClientMessage.GetPublicTournaments())
            .publicTournamentList().map { it.tournamentId })
    }

    private fun legacyFreeTournament(host: String, name: String) = TournamentSnapshot(
        tournamentId = UUID.randomUUID().toString(), name = name, hostPlayerId = host,
        gameMode = ProtocolGameMode.ORDER, phase = TournamentPhase.LOBBY,
        players = listOf(TournamentPlayerSnapshot(host, "Host", isHost = true)),
        createdAtEpochMillis = System.currentTimeMillis(), visibility = TournamentVisibility.PUBLIC
    )

    @Test
    fun `public tournament paid join charges once and failed wallet leaves state unchanged`() = runTest {
        data class Charge(val playerId: String, val sourceId: String, val delta: Int)
        val charges = mutableListOf<Charge>()
        val applied = mutableSetOf<Pair<String, String>>()
        val host = UUID.randomUUID().toString()
        val paid = UUID.randomUUID().toString()
        val broke = UUID.randomUUID().toString()
        val repository = object : PlayerProfileRepository {
            override suspend fun findByPlayerId(playerId: String): PlayerProfileSnapshot? = null
            override suspend fun updateProfile(playerId: String, displayName: String, avatarId: String?): Boolean = false
            override suspend fun applyWalletTransaction(
                playerId: String, sourceType: String, sourceId: String,
                goldDelta: Int, gemsDelta: Int, xpDelta: Int
            ): WalletMutationStatus {
                if (sourceType == "TOURNAMENT_ENTRY") charges += Charge(playerId, sourceId, goldDelta)
                return when {
                    playerId == broke -> WalletMutationStatus.INSUFFICIENT_FUNDS
                    !applied.add(playerId to sourceId) -> WalletMutationStatus.DUPLICATE
                    else -> WalletMutationStatus.APPLIED
                }
            }
        }
        val engine = GameEngine(rankedPlayLimit = true, playerProfileRepository = repository)
        listOf(host, paid, broke).forEach { engine.connectAccount(AuthenticatedAccount(UUID.fromString(it), it)) }
        val created = engine.handle(host, ClientMessage.CreateTournament(
            "Paid Cup", ProtocolGameMode.ORDER, 100, 4, TournamentVisibility.PUBLIC
        )).tournamentUpdate()
        val joined = engine.handle(paid, ClientMessage.JoinPublicTournament(created.tournamentId)).tournamentUpdate()
        assertEquals(200, joined.prizePool)
        assertEquals(listOf(Charge(paid, created.tournamentId, -100)), charges.filter { it.playerId == paid })
        engine.handle(paid, ClientMessage.JoinPublicTournament(created.tournamentId))
        assertEquals(1, charges.count { it.playerId == paid })
        val failure = engine.handle(broke, ClientMessage.JoinPublicTournament(created.tournamentId))
        assertEquals("NOT_ENOUGH_GOLD", failure.map(Delivery::message).filterIsInstance<ServerMessage.Error>().single().code)
        val current = engine.handle(host, ClientMessage.GetTournamentHub)
            .map(Delivery::message).filterIsInstance<ServerMessage.TournamentHubData>().single().hub.activeTournament!!
        assertEquals(listOf(host, paid), current.players.map { it.playerId })
        assertEquals(200, current.prizePool)
        engine.handle(paid, ClientMessage.LeaveTournament(created.tournamentId))
        val rejoinRace = List(2) { async(start = CoroutineStart.LAZY) {
            engine.handle(paid, ClientMessage.JoinPublicTournament(created.tournamentId))
        } }.awaitAll()
        val rejoined = rejoinRace.single { deliveries -> deliveries.any { it.message is ServerMessage.TournamentUpdated } }
            .tournamentUpdate()
        assertEquals(listOf("PLAYER_ALREADY_JOINED"), rejoinRace.flatten().map(Delivery::message)
            .filterIsInstance<ServerMessage.Error>().map { it.code })
        assertEquals(listOf(host, paid), rejoined.players.map { it.playerId })
        val afterDuplicate = engine.handle(host, ClientMessage.GetTournamentHub)
            .map(Delivery::message).filterIsInstance<ServerMessage.TournamentHubData>().single().hub.activeTournament!!
        assertEquals(listOf(host, paid), afterDuplicate.players.map { it.playerId })
        assertEquals(200, afterDuplicate.prizePool)
    }

    @Test
    fun `public tournament cancelled request after debit still persists admission`() = runTest {
        val host = UUID.randomUUID().toString()
        val guest = UUID.randomUUID().toString()
        val debited = CompletableDeferred<Unit>()
        val finishDebit = CompletableDeferred<Unit>()
        var guestGold = 100
        val wallet = object : PlayerProfileRepository by NoOpPlayerProfileRepository {
            override suspend fun applyWalletTransaction(
                playerId: String, sourceType: String, sourceId: String,
                goldDelta: Int, gemsDelta: Int, xpDelta: Int
            ): WalletMutationStatus {
                if (playerId == guest) {
                    guestGold += goldDelta
                    debited.complete(Unit)
                    finishDebit.await()
                }
                return WalletMutationStatus.APPLIED
            }
        }
        val repository = InMemoryTournamentRepository()
        val engine = GameEngine(rankedPlayLimit = true, playerProfileRepository = wallet, tournamentRepository = repository)
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(host), "Host"))
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(guest), "Guest"))
        val tournamentId = engine.handle(host, ClientMessage.CreateTournament(
            "Paid Cup", ProtocolGameMode.ORDER, 100, 4, TournamentVisibility.PUBLIC
        )).tournamentUpdate().tournamentId

        val join = launch { engine.handle(guest, ClientMessage.JoinPublicTournament(tournamentId)) }
        debited.await()
        join.cancel()
        finishDebit.complete(Unit)
        join.join()

        assertEquals(0, guestGold)
        assertEquals(listOf(host, guest), repository.loadActive().single().players.map { it.playerId })
        assertEquals(200, repository.loadActive().single().prizePool)
        val hub = engine.handle(guest, ClientMessage.GetTournamentHub).map(Delivery::message)
            .filterIsInstance<ServerMessage.TournamentHubData>().single().hub
        assertEquals(listOf(host, guest), hub.activeTournament!!.players.map { it.playerId })
    }

    @Test
    fun `public tournament cancelled request during save finishes the paid admission`() = runTest {
        val host = UUID.randomUUID().toString()
        val guest = UUID.randomUUID().toString()
        val saving = CompletableDeferred<Unit>()
        val finishSave = CompletableDeferred<Unit>()
        var guestGold = 100
        val wallet = object : PlayerProfileRepository by NoOpPlayerProfileRepository {
            override suspend fun applyWalletTransaction(
                playerId: String, sourceType: String, sourceId: String,
                goldDelta: Int, gemsDelta: Int, xpDelta: Int
            ): WalletMutationStatus {
                if (playerId == guest) guestGold += goldDelta
                return WalletMutationStatus.APPLIED
            }
            override suspend fun reverseTournamentEntry(
                playerId: String, tournamentId: String, entryFee: Int
            ): WalletReversalStatus {
                finishSave.await() // A cancelled caller must not cancel rollback either.
                guestGold += entryFee
                return WalletReversalStatus.REVERSED
            }
        }
        val saved = InMemoryTournamentRepository()
        val repository = object : InMemoryTournamentRepository() {
            override suspend fun loadActive() = saved.loadActive()
            override suspend fun loadRecent(playerId: String, limit: Int) = saved.loadRecent(playerId, limit)
            override suspend fun save(tournament: com.hienthai.fastowin.protocol.TournamentSnapshot) {
                if (tournament.players.size == 2) {
                    saving.complete(Unit)
                    finishSave.await()
                }
                saved.save(tournament)
            }
        }
        val engine = GameEngine(rankedPlayLimit = true, playerProfileRepository = wallet, tournamentRepository = repository)
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(host), "Host"))
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(guest), "Guest"))
        val tournamentId = engine.handle(host, ClientMessage.CreateTournament(
            "Paid Cup", ProtocolGameMode.ORDER, 100, 4, TournamentVisibility.PUBLIC
        )).tournamentUpdate().tournamentId
        val join = launch { engine.handle(guest, ClientMessage.JoinPublicTournament(tournamentId)) }
        saving.await()
        join.cancel()
        finishSave.complete(Unit)
        join.join()

        assertEquals(0, guestGold)
        assertEquals(listOf(host, guest), saved.loadActive().single().players.map { it.playerId })
        assertEquals(200, saved.loadActive().single().prizePool)
    }

    @Test
    fun `public tournament paid creation failure leaves wallet and registry unchanged`() = runTest {
        val host = UUID.randomUUID().toString()
        var gold = 100
        val wallet = object : PlayerProfileRepository by NoOpPlayerProfileRepository {
            override suspend fun applyWalletTransaction(
                playerId: String, sourceType: String, sourceId: String,
                goldDelta: Int, gemsDelta: Int, xpDelta: Int
            ): WalletMutationStatus {
                gold += goldDelta
                return WalletMutationStatus.APPLIED
            }
            override suspend fun reverseTournamentEntry(
                playerId: String, tournamentId: String, entryFee: Int
            ): WalletReversalStatus {
                gold += entryFee
                return WalletReversalStatus.REVERSED
            }
        }
        val repository = object : InMemoryTournamentRepository() {
            override suspend fun save(tournament: com.hienthai.fastowin.protocol.TournamentSnapshot) {
                throw IllegalStateException("save unavailable")
            }
        }
        val engine = GameEngine(rankedPlayLimit = true, playerProfileRepository = wallet, tournamentRepository = repository)
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(host), "Host"))
        val failed = engine.handle(host, ClientMessage.CreateTournament(
            "Paid Cup", ProtocolGameMode.ORDER, 100, 4, TournamentVisibility.PUBLIC
        ))
        assertEquals("TOURNAMENT_SAVE_FAILED", failed.map(Delivery::message)
            .filterIsInstance<ServerMessage.Error>().single().code)
        assertEquals(100, gold)
        assertTrue(repository.loadActive().isEmpty())
        assertTrue(engine.handle(host, ClientMessage.GetPublicTournaments()).publicTournamentList().isEmpty())
    }

    @Test
    fun `public tournament save failure refunds entry and leaves no joined participant`() = runTest {
        val host = UUID.randomUUID().toString()
        val guest = UUID.randomUUID().toString()
        val ledger = mutableListOf<Pair<String, Int>>()
        val usedKeys = mutableSetOf<Triple<String, String, String>>()
        val wallet = object : PlayerProfileRepository {
            override suspend fun findByPlayerId(playerId: String): PlayerProfileSnapshot? = null
            override suspend fun updateProfile(playerId: String, displayName: String, avatarId: String?) = false
            override suspend fun applyWalletTransaction(
                playerId: String, sourceType: String, sourceId: String,
                goldDelta: Int, gemsDelta: Int, xpDelta: Int
            ): WalletMutationStatus {
                if (!usedKeys.add(Triple(playerId, sourceType, sourceId))) return WalletMutationStatus.DUPLICATE
                if (playerId == guest) ledger += sourceType to goldDelta
                return WalletMutationStatus.APPLIED
            }
            override suspend fun reverseTournamentEntry(
                playerId: String, tournamentId: String, entryFee: Int
            ): WalletReversalStatus {
                if (!usedKeys.remove(Triple(playerId, "TOURNAMENT_ENTRY", tournamentId))) {
                    return WalletReversalStatus.NOT_FOUND
                }
                ledger += "TOURNAMENT_ENTRY_REFUND" to entryFee
                return WalletReversalStatus.REVERSED
            }
        }
        val saved = InMemoryTournamentRepository()
        var failNextSave = false
        val repository = object : InMemoryTournamentRepository() {
            override suspend fun loadActive() = saved.loadActive()
            override suspend fun loadRecent(playerId: String, limit: Int) = saved.loadRecent(playerId, limit)
            override suspend fun save(tournament: com.hienthai.fastowin.protocol.TournamentSnapshot) {
                if (failNextSave) {
                    failNextSave = false
                    throw IllegalStateException("tournament storage unavailable")
                }
                saved.save(tournament)
            }
        }
        val engine = GameEngine(rankedPlayLimit = true, playerProfileRepository = wallet, tournamentRepository = repository)
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(host), "Host"))
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(guest), "Guest"))
        val tournamentId = engine.handle(host, ClientMessage.CreateTournament(
            "Paid Cup", ProtocolGameMode.ORDER, 100, 4, TournamentVisibility.PUBLIC
        )).tournamentUpdate().tournamentId
        failNextSave = true

        val failed = engine.handle(guest, ClientMessage.JoinPublicTournament(tournamentId))

        assertEquals("TOURNAMENT_SAVE_FAILED", failed.map(Delivery::message)
            .filterIsInstance<ServerMessage.Error>().single().code)
        assertTrue(failed.none { it.message is ServerMessage.TournamentUpdated })
        assertEquals(listOf("TOURNAMENT_ENTRY" to -100, "TOURNAMENT_ENTRY_REFUND" to 100), ledger)
        val current = engine.handle(host, ClientMessage.GetTournamentHub)
            .map(Delivery::message).filterIsInstance<ServerMessage.TournamentHubData>().single().hub.activeTournament!!
        assertEquals(listOf(host), current.players.map { it.playerId })
        assertEquals(100, current.prizePool)
        assertEquals(listOf(host), saved.loadActive().single().players.map { it.playerId })

        val retried = engine.handle(guest, ClientMessage.JoinPublicTournament(tournamentId)).tournamentUpdate()
        assertEquals(listOf(host, guest), retried.players.map { it.playerId })
        assertEquals(200, retried.prizePool)
        assertEquals(-100, ledger.sumOf { it.second })

        engine.handle(guest, ClientMessage.LeaveTournament(tournamentId))
        failNextSave = true
        val failedRejoin = engine.handle(guest, ClientMessage.JoinPublicTournament(tournamentId))
        assertEquals("TOURNAMENT_SAVE_FAILED", failedRejoin.map(Delivery::message)
            .filterIsInstance<ServerMessage.Error>().single().code)
        // A failure to rejoin must not reverse the previously committed entry fee.
        assertEquals(-100, ledger.sumOf { it.second })
        assertEquals(200, saved.loadActive().single().prizePool)
        val rejoined = engine.handle(guest, ClientMessage.JoinPublicTournament(tournamentId)).tournamentUpdate()
        assertEquals(200, rejoined.prizePool)
        assertEquals(listOf(host, guest), rejoined.players.map { it.playerId })
        assertEquals(-100, ledger.sumOf { it.second })
    }

    @Test
    fun `private invitation remains retryable after paid admission save failure`() = runTest {
        val host = UUID.randomUUID().toString()
        val guest = UUID.randomUUID().toString()
        val ledger = mutableListOf<Int>()
        val usedKeys = mutableSetOf<Triple<String, String, String>>()
        val wallet = object : PlayerProfileRepository {
            override suspend fun findByPlayerId(playerId: String): PlayerProfileSnapshot? = null
            override suspend fun updateProfile(playerId: String, displayName: String, avatarId: String?) = false
            override suspend fun applyWalletTransaction(
                playerId: String, sourceType: String, sourceId: String,
                goldDelta: Int, gemsDelta: Int, xpDelta: Int
            ): WalletMutationStatus {
                if (!usedKeys.add(Triple(playerId, sourceType, sourceId))) return WalletMutationStatus.DUPLICATE
                if (playerId == guest) ledger += goldDelta
                return WalletMutationStatus.APPLIED
            }
            override suspend fun reverseTournamentEntry(
                playerId: String, tournamentId: String, entryFee: Int
            ): WalletReversalStatus {
                if (!usedKeys.remove(Triple(playerId, "TOURNAMENT_ENTRY", tournamentId))) {
                    return WalletReversalStatus.NOT_FOUND
                }
                ledger += entryFee
                return WalletReversalStatus.REVERSED
            }
        }
        val saved = InMemoryTournamentRepository()
        var failNextSave = false
        val repository = object : InMemoryTournamentRepository() {
            override suspend fun loadActive() = saved.loadActive()
            override suspend fun loadRecent(playerId: String, limit: Int) = saved.loadRecent(playerId, limit)
            override suspend fun save(tournament: com.hienthai.fastowin.protocol.TournamentSnapshot) {
                if (failNextSave) {
                    failNextSave = false
                    throw IllegalStateException("tournament storage unavailable")
                }
                saved.save(tournament)
            }
        }
        val engine = GameEngine(rankedPlayLimit = true, 
            playerProfileRepository = wallet,
            friendRepository = friendRepositoryForPair(host, guest),
            tournamentRepository = repository
        )
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(host), "Host"))
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(guest), "Guest"))
        val tournamentId = engine.handle(host, ClientMessage.CreateTournament(
            "Private Cup", ProtocolGameMode.ORDER, 100, 4, TournamentVisibility.PRIVATE
        )).tournamentUpdate().tournamentId
        val invitationId = engine.handle(host, ClientMessage.InviteTournamentPlayer(tournamentId, guest))
            .map(Delivery::message).filterIsInstance<ServerMessage.TournamentInvitation>().single().invitation.invitationId
        failNextSave = true

        val failed = engine.handle(guest, ClientMessage.RespondTournamentInvitation(invitationId, accept = true))
        assertEquals("TOURNAMENT_SAVE_FAILED", failed.map(Delivery::message)
            .filterIsInstance<ServerMessage.Error>().single().code)
        assertEquals(listOf(-100, 100), ledger)
        val pending = engine.handle(guest, ClientMessage.GetTournamentHub)
            .map(Delivery::message).filterIsInstance<ServerMessage.TournamentHubData>().single().hub
        assertEquals(listOf(invitationId), pending.invitations.map { it.invitationId })
        assertEquals(listOf(host), saved.loadActive().single().players.map { it.playerId })

        val joined = engine.handle(guest, ClientMessage.RespondTournamentInvitation(invitationId, accept = true))
            .tournamentUpdate()
        assertEquals(listOf(host, guest), joined.players.map { it.playerId })
        assertEquals(200, joined.prizePool)
        assertEquals(-100, ledger.sum())
        val hub = engine.handle(guest, ClientMessage.GetTournamentHub)
            .map(Delivery::message).filterIsInstance<ServerMessage.TournamentHubData>().single().hub
        assertTrue(hub.invitations.isEmpty())
        assertEquals("TOURNAMENT_INVITATION_EXPIRED", engine.handle(
            guest, ClientMessage.RespondTournamentInvitation(invitationId, accept = true)
        ).map(Delivery::message).filterIsInstance<ServerMessage.Error>().single().code)

        engine.handle(guest, ClientMessage.LeaveTournament(tournamentId))
        val rejoinInvitation = engine.handle(host, ClientMessage.InviteTournamentPlayer(tournamentId, guest))
            .map(Delivery::message).filterIsInstance<ServerMessage.TournamentInvitation>().single().invitation.invitationId
        val rejoined = engine.handle(guest, ClientMessage.RespondTournamentInvitation(rejoinInvitation, accept = true))
            .tournamentUpdate()
        assertEquals(listOf(host, guest), rejoined.players.map { it.playerId })
        assertEquals(200, rejoined.prizePool)
        assertEquals(-100, ledger.sum())
    }

    @Test
    fun `private invitation remains after insufficient gold validation failure`() = runTest {
        val host = UUID.randomUUID().toString()
        val guest = UUID.randomUUID().toString()
        var guestHasGold = false
        val wallet = object : PlayerProfileRepository {
            override suspend fun findByPlayerId(playerId: String): PlayerProfileSnapshot? = null
            override suspend fun updateProfile(playerId: String, displayName: String, avatarId: String?) = false
            override suspend fun applyWalletTransaction(
                playerId: String, sourceType: String, sourceId: String,
                goldDelta: Int, gemsDelta: Int, xpDelta: Int
            ) = if (playerId == guest && !guestHasGold) WalletMutationStatus.INSUFFICIENT_FUNDS
                else WalletMutationStatus.APPLIED
        }
        val engine = GameEngine(rankedPlayLimit = true, playerProfileRepository = wallet, friendRepository = friendRepositoryForPair(host, guest))
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(host), "Host"))
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(guest), "Guest"))
        val tournamentId = engine.handle(host, ClientMessage.CreateTournament(
            "Private Cup", ProtocolGameMode.ORDER, 100, 4, TournamentVisibility.PRIVATE
        )).tournamentUpdate().tournamentId
        val invitationId = engine.handle(host, ClientMessage.InviteTournamentPlayer(tournamentId, guest))
            .map(Delivery::message).filterIsInstance<ServerMessage.TournamentInvitation>().single().invitation.invitationId

        assertEquals("NOT_ENOUGH_GOLD", engine.handle(
            guest, ClientMessage.RespondTournamentInvitation(invitationId, accept = true)
        ).map(Delivery::message).filterIsInstance<ServerMessage.Error>().single().code)
        assertEquals(listOf(invitationId), engine.handle(guest, ClientMessage.GetTournamentHub)
            .map(Delivery::message).filterIsInstance<ServerMessage.TournamentHubData>()
            .single().hub.invitations.map { it.invitationId })
        guestHasGold = true
        assertEquals(listOf(host, guest), engine.handle(
            guest, ClientMessage.RespondTournamentInvitation(invitationId, accept = true)
        ).tournamentUpdate().players.map { it.playerId })
    }

    @Test
    fun `failed reversal after admission save failure never exposes an in memory join`() = runTest {
        val host = UUID.randomUUID().toString()
        val guest = UUID.randomUUID().toString()
        val wallet = object : PlayerProfileRepository {
            override suspend fun findByPlayerId(playerId: String): PlayerProfileSnapshot? = null
            override suspend fun updateProfile(playerId: String, displayName: String, avatarId: String?) = false
            override suspend fun applyWalletTransaction(
                playerId: String, sourceType: String, sourceId: String,
                goldDelta: Int, gemsDelta: Int, xpDelta: Int
            ) = WalletMutationStatus.APPLIED
            override suspend fun reverseTournamentEntry(
                playerId: String, tournamentId: String, entryFee: Int
            ) = WalletReversalStatus.NOT_FOUND
        }
        val saved = InMemoryTournamentRepository()
        var failNextSave = false
        val repository = object : InMemoryTournamentRepository() {
            override suspend fun loadActive() = saved.loadActive()
            override suspend fun loadRecent(playerId: String, limit: Int) = saved.loadRecent(playerId, limit)
            override suspend fun save(tournament: com.hienthai.fastowin.protocol.TournamentSnapshot) {
                if (failNextSave) {
                    failNextSave = false
                    throw IllegalStateException("tournament storage unavailable")
                }
                saved.save(tournament)
            }
        }
        val engine = GameEngine(rankedPlayLimit = true, playerProfileRepository = wallet, tournamentRepository = repository)
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(host), "Host"))
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(guest), "Guest"))
        val tournamentId = engine.handle(host, ClientMessage.CreateTournament(
            "Paid Cup", ProtocolGameMode.ORDER, 100, 4, TournamentVisibility.PUBLIC
        )).tournamentUpdate().tournamentId
        failNextSave = true

        assertFailsWith<IllegalStateException> {
            engine.handle(guest, ClientMessage.JoinPublicTournament(tournamentId))
        }
        val current = engine.handle(host, ClientMessage.GetTournamentHub)
            .map(Delivery::message).filterIsInstance<ServerMessage.TournamentHubData>().single().hub.activeTournament!!
        assertEquals(listOf(host), current.players.map { it.playerId })
        assertEquals(100, current.prizePool)
        assertEquals(listOf(host), saved.loadActive().single().players.map { it.playerId })
    }

    @Test
    fun `public tournament rejects private id and admits only one racer for last slot`() = runTest {
        val charges = mutableListOf<String>()
        val wallet = object : PlayerProfileRepository {
            override suspend fun findByPlayerId(playerId: String): PlayerProfileSnapshot? = null
            override suspend fun updateProfile(playerId: String, displayName: String, avatarId: String?) = false
            override suspend fun applyWalletTransaction(
                playerId: String, sourceType: String, sourceId: String,
                goldDelta: Int, gemsDelta: Int, xpDelta: Int
            ): WalletMutationStatus {
                if (sourceType == "TOURNAMENT_ENTRY") charges += playerId
                return WalletMutationStatus.APPLIED
            }
        }
        val engine = GameEngine(rankedPlayLimit = true, playerProfileRepository = wallet)
        val ids = List(6) { UUID.randomUUID().toString().also { id ->
            engine.connectAccount(AuthenticatedAccount(UUID.fromString(id), id))
        } }
        val private = engine.handle(ids[0], ClientMessage.CreateTournament(
            "Private Cup", ProtocolGameMode.ORDER, 1, 4, TournamentVisibility.PRIVATE
        )).tournamentUpdate()
        assertEquals("TOURNAMENT_NOT_PUBLIC", engine.handle(ids[1], ClientMessage.JoinPublicTournament(private.tournamentId))
            .map(Delivery::message).filterIsInstance<ServerMessage.Error>().single().code)
        val public = engine.handle(ids[1], ClientMessage.CreateTournament(
            "Open Cup", ProtocolGameMode.ORDER, 100, 4, TournamentVisibility.PUBLIC
        )).tournamentUpdate()
        ids.slice(2..3).forEach { id ->
            engine.handle(id, ClientMessage.JoinPublicTournament(public.tournamentId)).tournamentUpdate()
        }
        val attempts = ids.slice(4..5).map { id ->
            async(start = CoroutineStart.LAZY) { engine.handle(id, ClientMessage.JoinPublicTournament(public.tournamentId)) }
        }
        attempts.forEach { it.start() }
        val results = attempts.awaitAll()
        assertEquals(1, results.count { deliveries -> deliveries.any { it.message is ServerMessage.TournamentUpdated } })
        assertEquals(1, results.count { deliveries -> deliveries.any {
            it.message is ServerMessage.Error && it.message.code == "TOURNAMENT_FULL"
        } })
        val winner = results.single { deliveries -> deliveries.any { it.message is ServerMessage.TournamentUpdated } }
            .tournamentUpdate().players.last().playerId
        assertEquals(listOf(winner), charges.filter { it in ids.slice(4..5) })
        assertTrue(engine.handle(ids[0], ClientMessage.GetPublicTournaments()).publicTournamentList().isEmpty())
    }

    @Test
    fun `public tournament join reports distinct visibility phase membership and busy errors`() = runTest {
        val engine = GameEngine(rankedPlayLimit = true, playerProfileRepository = TournamentTestWallet)
        val ids = List(7) { UUID.randomUUID().toString().also { id ->
            engine.connectAccount(AuthenticatedAccount(UUID.fromString(id), id))
        } }
        val privateId = engine.handle(ids[0], ClientMessage.CreateTournament(
            "Private Cup", ProtocolGameMode.ORDER, 1, 4, TournamentVisibility.PRIVATE
        )).tournamentUpdate().tournamentId
        val publicId = engine.handle(ids[1], ClientMessage.CreateTournament(
            "Public Cup", ProtocolGameMode.ORDER, 1, 4, TournamentVisibility.PUBLIC
        )).tournamentUpdate().tournamentId
        fun List<Delivery>.errorCode() = map(Delivery::message).filterIsInstance<ServerMessage.Error>().single().code

        assertEquals("TOURNAMENT_NOT_PUBLIC",
            engine.handle(ids[6], ClientMessage.JoinPublicTournament(privateId)).errorCode())
        assertEquals("PLAYER_BUSY",
            engine.handle(ids[0], ClientMessage.JoinPublicTournament(publicId)).errorCode())
        engine.handle(ids[2], ClientMessage.JoinPublicTournament(publicId)).tournamentUpdate()
        assertEquals("PLAYER_ALREADY_JOINED",
            engine.handle(ids[2], ClientMessage.JoinPublicTournament(publicId)).errorCode())
        ids.slice(3..4).forEach { engine.handle(it, ClientMessage.JoinPublicTournament(publicId)).tournamentUpdate() }
        assertEquals("TOURNAMENT_FULL",
            engine.handle(ids[6], ClientMessage.JoinPublicTournament(publicId)).errorCode())
        engine.handle(ids[1], ClientMessage.StartTournament(publicId))
        assertEquals("TOURNAMENT_ALREADY_STARTED",
            engine.handle(ids[6], ClientMessage.JoinPublicTournament(publicId)).errorCode())
        val cancelledId = engine.handle(ids[5], ClientMessage.CreateTournament(
            "Cancelled Cup", ProtocolGameMode.ORDER, 1, 4, TournamentVisibility.PUBLIC
        )).tournamentUpdate().tournamentId
        engine.handle(ids[5], ClientMessage.LeaveTournament(cancelledId))
        assertEquals("TOURNAMENT_CANCELLED",
            engine.handle(ids[6], ClientMessage.JoinPublicTournament(cancelledId)).errorCode())
    }

    @Test
    fun `host inviting an existing participant receives friend-context error`() = runTest {
        val host = UUID.randomUUID().toString()
        val friend = UUID.randomUUID().toString()
        val engine = GameEngine(rankedPlayLimit = true, friendRepository = friendRepositoryForPair(host, friend), playerProfileRepository = TournamentTestWallet)
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(host), "Host"))
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(friend), "Friend"))
        val tournamentId = engine.handle(host, ClientMessage.CreateTournament(
            "Open Cup", ProtocolGameMode.ORDER, 1, 4, TournamentVisibility.PUBLIC
        )).tournamentUpdate().tournamentId
        engine.handle(friend, ClientMessage.JoinPublicTournament(tournamentId)).tournamentUpdate()

        val error = engine.handle(host, ClientMessage.InviteTournamentPlayer(tournamentId, friend))
            .map(Delivery::message).filterIsInstance<ServerMessage.Error>().single()
        assertEquals("FRIEND_ALREADY_JOINED_TOURNAMENT", error.code)
    }

    @Test
    fun `public tournament creation notice does not call the tournament private`() = runTest {
        val engine = GameEngine(rankedPlayLimit = true, playerProfileRepository = TournamentTestWallet)
        val host = UUID.randomUUID().toString()
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(host), "Host"))
        val notice = engine.handle(host, ClientMessage.CreateTournament(
            "Open Cup", ProtocolGameMode.ORDER, 1, 4, TournamentVisibility.PUBLIC
        )).map(Delivery::message).filterIsInstance<ServerMessage.TournamentNotice>().single()
        assertEquals("TOURNAMENT_CREATED", notice.code)
        assertEquals(TextKey.TournamentCreatedNotice.name, notice.messageKey)
        assertEquals("Đã tạo giải 4 người.", notice.message)
    }

    @Test
    fun `public tournament mutations invalidate connected accounts but private mutations do not`() = runTest {
        val engine = GameEngine(rankedPlayLimit = true, playerProfileRepository = TournamentTestWallet)
        val ids = List(5) { UUID.randomUUID().toString().also { id ->
            engine.connectAccount(AuthenticatedAccount(UUID.fromString(id), id))
        } }
        val privateCreate = engine.handle(ids[0], ClientMessage.CreateTournament(
            "Private Cup", ProtocolGameMode.ORDER, 1, 4, TournamentVisibility.PRIVATE
        ))
        assertTrue(privateCreate.none { it.message is ServerMessage.PublicTournamentsInvalidated })
        val created = engine.handle(ids[1], ClientMessage.CreateTournament(
            "Open Cup", ProtocolGameMode.ORDER, 1, 4, TournamentVisibility.PUBLIC
        ))
        assertEquals(ids.toSet(), created.singlePublicInvalidation().recipients)
        val tournamentId = created.tournamentUpdate().tournamentId
        ids.slice(2..3).forEach { id ->
            assertEquals(ids.toSet(), engine.handle(id, ClientMessage.JoinPublicTournament(tournamentId))
                .singlePublicInvalidation().recipients)
        }
        assertEquals(ids.toSet(), engine.handle(ids[3], ClientMessage.LeaveTournament(tournamentId))
            .singlePublicInvalidation().recipients)
        assertEquals(ids.toSet(), engine.handle(ids[4], ClientMessage.JoinPublicTournament(tournamentId))
            .singlePublicInvalidation().recipients)
        assertEquals(ids.toSet(), engine.handle(ids[3], ClientMessage.JoinPublicTournament(tournamentId))
            .singlePublicInvalidation().recipients)
        assertEquals(ids.toSet(), engine.handle(ids[1], ClientMessage.StartTournament(tournamentId))
            .singlePublicInvalidation().recipients)
        assertTrue(engine.handle(ids[0], ClientMessage.GetPublicTournaments()).publicTournamentList().isEmpty())
        engine.handle(ids[0], ClientMessage.LeaveTournament(privateCreate.tournamentUpdate().tournamentId))
        val cancelledId = engine.handle(ids[0], ClientMessage.CreateTournament(
            "Cancel Cup", ProtocolGameMode.ORDER, 1, 4, TournamentVisibility.PUBLIC
        )).tournamentUpdate().tournamentId
        assertEquals(ids.toSet(), engine.handle(ids[0], ClientMessage.LeaveTournament(cancelledId))
            .singlePublicInvalidation().recipients)
        assertTrue(engine.handle(ids[0], ClientMessage.GetPublicTournaments()).publicTournamentList().isEmpty())
    }

    @Test
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun `public tournament concurrent joins persist the newest participant snapshot`() = runTest {
        val saved = InMemoryTournamentRepository()
        val firstSaveStarted = CompletableDeferred<Unit>()
        val releaseFirstSave = CompletableDeferred<Unit>()
        var blockNextSave = false
        val repository = object : InMemoryTournamentRepository() {
            override suspend fun loadActive() = saved.loadActive()
            override suspend fun loadRecent(playerId: String, limit: Int) = saved.loadRecent(playerId, limit)
            override suspend fun save(tournament: com.hienthai.fastowin.protocol.TournamentSnapshot) {
                if (blockNextSave) {
                    blockNextSave = false
                    firstSaveStarted.complete(Unit)
                    releaseFirstSave.await()
                }
                saved.save(tournament)
            }
        }
        val engine = GameEngine(rankedPlayLimit = true, tournamentRepository = repository, playerProfileRepository = TournamentTestWallet)
        val ids = List(3) { UUID.randomUUID().toString().also { id ->
            engine.connectAccount(AuthenticatedAccount(UUID.fromString(id), id))
        } }
        val tournamentId = engine.handle(ids[0], ClientMessage.CreateTournament(
            "Open Cup", ProtocolGameMode.ORDER, 1, 4, TournamentVisibility.PUBLIC
        )).tournamentUpdate().tournamentId
        blockNextSave = true
        val first = async { engine.handle(ids[1], ClientMessage.JoinPublicTournament(tournamentId)) }
        firstSaveStarted.await()
        val second = async { engine.handle(ids[2], ClientMessage.JoinPublicTournament(tournamentId)) }
        runCurrent()
        releaseFirstSave.complete(Unit)
        first.await()
        second.await()
        assertEquals(3, saved.loadActive().single().players.size)
    }

    private fun List<Delivery>.tournamentUpdate() = map(Delivery::message)
        .filterIsInstance<ServerMessage.TournamentUpdated>().single().tournament

    private fun List<Delivery>.publicTournamentList() = map(Delivery::message)
        .filterIsInstance<ServerMessage.PublicTournamentsData>().single().tournaments

    private fun List<Delivery>.singlePublicInvalidation() = single {
        it.message is ServerMessage.PublicTournamentsInvalidated
    }

    @Test
    fun `private four player tournament advances from semifinals to champion`() = runTest {
        val playerIds = List(4) { UUID.randomUUID().toString() }
        val names = listOf("Hiền", "Hiếu", "An", "Bình")
        val profiles = playerIds.mapIndexed { index, playerId ->
            playerId to PlayerProfileSnapshot(userId = "user1",
                displayName = names[index],
                playerCode = "PLAYER${index + 1}",
                progression = PlayerProgressionSnapshot(level = 20)
            )
        }.toMap()
        val profileRepository = object : PlayerProfileRepository by TournamentTestWallet {
            override suspend fun findByPlayerId(playerId: String) = profiles[playerId]
            override suspend fun updateProfile(
                playerId: String,
                displayName: String,
                avatarId: String?
            ) = false
        }
        val friendRepository = object : FriendRepository {
            override suspend fun load(userId: String) = StoredFriends(
                friends = playerIds.filterNot { it == userId }.map { friendId ->
                    FriendSnapshot(
                        userId = friendId,
                        displayName = profiles.getValue(friendId).displayName,
                        playerCode = profiles.getValue(friendId).playerCode
                    )
                }
            )
            override suspend fun sendRequest(userId: String, playerCode: String, nowMillis: Long) =
                FriendRequestResult.PlayerNotFound
            override suspend fun respond(userId: String, requestId: String, accept: Boolean, nowMillis: Long) =
                FriendResponseResult.NotFound
            override suspend fun cancelRequest(userId: String, requestId: String) =
                FriendCancellationResult.NotFound
            override suspend fun removeFriend(userId: String, friendUserId: String) =
                SocialMutationResult.NotFound
            override suspend fun blockPlayer(userId: String, playerUserId: String, nowMillis: Long) =
                SocialMutationResult.NotFound
            override suspend fun unblockPlayer(userId: String, playerUserId: String) =
                SocialMutationResult.NotFound
            override suspend fun areFriends(firstUserId: String, secondUserId: String) =
                firstUserId != secondUserId && firstUserId in playerIds && secondUserId in playerIds
            override suspend fun isBlockedEitherWay(firstUserId: String, secondUserId: String) = false
        }
        val engine = GameEngine(rankedPlayLimit = true, 
            playerProfileRepository = profileRepository,
            friendRepository = friendRepository
        )
        playerIds.forEachIndexed { index, playerId ->
            engine.connectAccount(AuthenticatedAccount(UUID.fromString(playerId), names[index]))
        }

        val created = engine.handle(
            playerIds[0],
            ClientMessage.CreateTournament("Cúp bạn bè", ProtocolGameMode.SURVIVAL, entryFee = 1,
                visibility = TournamentVisibility.PRIVATE)
        ).map(Delivery::message).filterIsInstance<ServerMessage.TournamentUpdated>().single().tournament
        assertEquals(1, created.players.size)

        playerIds.drop(1).forEach { inviteeId ->
            val invitation = engine.handle(
                playerIds[0],
                ClientMessage.InviteTournamentPlayer(created.tournamentId, inviteeId)
            ).map(Delivery::message).filterIsInstance<ServerMessage.TournamentInvitation>().single().invitation
            engine.handle(
                inviteeId,
                ClientMessage.RespondTournamentInvitation(invitation.invitationId, accept = true)
            )
        }

        val startedDeliveries = engine.handle(
            playerIds[0],
            ClientMessage.StartTournament(created.tournamentId)
        ).map(Delivery::message)
        val semifinals = startedDeliveries.filterIsInstance<ServerMessage.GameStarted>()
            .map(ServerMessage.GameStarted::game)
        assertEquals(2, semifinals.size)
        assertTrue(semifinals.all { it.matchType == MatchType.CASUAL })
        assertTrue(semifinals.all { it.tournamentId == created.tournamentId && it.tournamentRound == 1 })

        val firstSemifinal = semifinals.single { playerIds[0] in it.players.map { player -> player.id } }
        loseSurvivalTournamentMatch(engine, firstSemifinal, playerIds[3], "semi-one")

        val secondSemifinal = semifinals.single { playerIds[1] in it.players.map { player -> player.id } }
        val secondFinish = loseSurvivalTournamentMatch(engine, secondSemifinal, playerIds[2], "semi-two")
        val finalGame = secondFinish.filterIsInstance<ServerMessage.GameStarted>().single().game
        assertEquals(2, finalGame.tournamentRound)
        assertEquals(setOf(playerIds[0], playerIds[1]), finalGame.players.map { it.id }.toSet())

        val finalFinish = loseSurvivalTournamentMatch(engine, finalGame, playerIds[1], "final")
        val completed = finalFinish.filterIsInstance<ServerMessage.TournamentUpdated>()
            .last().tournament
        assertEquals(com.hienthai.fastowin.protocol.TournamentPhase.FINISHED, completed.phase)
        assertEquals(playerIds[0], completed.championPlayerId)
        assertTrue(completed.matches.all {
            it.phase == com.hienthai.fastowin.protocol.TournamentMatchPhase.FINISHED
        })

        val history = engine.handle(playerIds[0], ClientMessage.GetTournamentHub)
            .map(Delivery::message).filterIsInstance<ServerMessage.TournamentHubData>().single().hub
        assertEquals(playerIds[0], history.recentTournaments.single().championPlayerId)
        assertEquals(null, history.activeTournament)
    }

    /** Plays both semifinals of a started 4-player fixture (the lower seed of each match loses) and returns the last messages. */
    private suspend fun finishSemifinals(fixture: StartedTournamentFixture): List<ServerMessage> {
        val seed = fixture.playerIds.withIndex().associate { (index, id) -> id to index }
        var messages = emptyList<ServerMessage>()
        fixture.games.forEachIndexed { index, game ->
            messages = loseSurvivalTournamentMatch(fixture.engine, game, game.players.maxBy { seed.getValue(it.id) }.id, "ready-semi-$index")
        }
        return messages
    }

    @Test
    fun `final waits until both finalists tap ready before its room starts`() = runTest {
        var now = 1_000_000L
        val fixture = createStartedTournamentFixture(maxPlayers = 4, nowMillis = { now }, tournamentReadyWindowMillis = 45_000L)
        val afterSemis = finishSemifinals(fixture)
        assertTrue(afterSemis.filterIsInstance<ServerMessage.GameStarted>().isEmpty())
        val waiting = afterSemis.filterIsInstance<ServerMessage.TournamentUpdated>().last().tournament
        val final = waiting.matches.single { it.round == 2 }
        val finalists = listOf(fixture.playerIds[0], fixture.playerIds[1])
        assertEquals(finalists.toSet(), setOf(final.playerOneId, final.playerTwoId))
        assertEquals(com.hienthai.fastowin.protocol.TournamentMatchPhase.PENDING, final.phase)
        assertEquals(now + 45_000L, final.readyDeadlineEpochMillis)
        assertEquals(null, final.roomId)

        val firstReady = fixture.engine.handle(finalists[0], ClientMessage.ReadyTournamentMatch(fixture.tournamentId, final.matchId))
            .map(Delivery::message)
        assertTrue(firstReady.filterIsInstance<ServerMessage.GameStarted>().isEmpty())
        assertEquals(listOf(finalists[0]),
            firstReady.filterIsInstance<ServerMessage.TournamentUpdated>().single().tournament.matches.single { it.round == 2 }.readyPlayerIds)

        now += 5_000L
        val secondReady = fixture.engine.handle(finalists[1], ClientMessage.ReadyTournamentMatch(fixture.tournamentId, final.matchId))
            .map(Delivery::message)
        val finalGame = secondReady.filterIsInstance<ServerMessage.GameStarted>().single().game
        assertEquals(2, finalGame.tournamentRound)
        assertEquals(finalists.toSet(), finalGame.players.map { it.id }.toSet())
        val started = secondReady.filterIsInstance<ServerMessage.TournamentUpdated>().last().tournament.matches.single { it.round == 2 }
        assertEquals(com.hienthai.fastowin.protocol.TournamentMatchPhase.PLAYING, started.phase)
        assertEquals(null, started.readyDeadlineEpochMillis)
        assertEquals(finalGame.roomId, started.roomId)

        val champion = loseSurvivalTournamentMatch(fixture.engine, finalGame, finalists[1], "ready-final")
            .filterIsInstance<ServerMessage.TournamentUpdated>().last().tournament
        assertEquals(com.hienthai.fastowin.protocol.TournamentPhase.FINISHED, champion.phase)
        assertEquals(finalists[0], champion.championPlayerId)
        assertTrue(champion.matches.all { it.playerOneScore != null && it.playerTwoScore != null })
    }

    @Test
    fun `final starts by itself when the ready window ends`() = runTest {
        var now = 2_000_000L
        val fixture = createStartedTournamentFixture(maxPlayers = 4, nowMillis = { now }, tournamentReadyWindowMillis = 45_000L)
        finishSemifinals(fixture)
        now += 44_000L
        assertTrue(fixture.engine.advanceScheduledTournaments().map(Delivery::message).filterIsInstance<ServerMessage.GameStarted>().isEmpty())
        now += 1_000L
        val finalGame = fixture.engine.advanceScheduledTournaments().map(Delivery::message)
            .filterIsInstance<ServerMessage.GameStarted>().single().game
        assertEquals(setOf(fixture.playerIds[0], fixture.playerIds[1]), finalGame.players.map { it.id }.toSet())
        assertTrue(fixture.engine.advanceScheduledTournaments().map(Delivery::message).filterIsInstance<ServerMessage.GameStarted>().isEmpty())
    }

    @Test
    fun `only finalists can tap ready and only while the match waits`() = runTest {
        var now = 3_000_000L
        val fixture = createStartedTournamentFixture(maxPlayers = 4, nowMillis = { now }, tournamentReadyWindowMillis = 45_000L)
        val semifinalMatchId = fixture.engine.handle(fixture.playerIds[0], ClientMessage.GetTournamentHub).map(Delivery::message)
            .filterIsInstance<ServerMessage.TournamentHubData>().single().hub.activeTournament!!.matches.first { it.round == 1 }.matchId
        val tooEarly = fixture.engine.handle(fixture.playerIds[0], ClientMessage.ReadyTournamentMatch(fixture.tournamentId, semifinalMatchId))
            .map(Delivery::message)
        assertEquals("TOURNAMENT_MATCH_NOT_WAITING", tooEarly.filterIsInstance<ServerMessage.Error>().single().code)

        val final = finishSemifinals(fixture).filterIsInstance<ServerMessage.TournamentUpdated>().last().tournament.matches.single { it.round == 2 }
        val eliminated = fixture.engine.handle(fixture.playerIds[3], ClientMessage.ReadyTournamentMatch(fixture.tournamentId, final.matchId))
            .map(Delivery::message)
        assertEquals("TOURNAMENT_MATCH_NOT_WAITING", eliminated.filterIsInstance<ServerMessage.Error>().single().code)
        assertTrue(eliminated.filterIsInstance<ServerMessage.GameStarted>().isEmpty())
    }

    @Test
    fun `a finalist on an app without the ready step starts the final at once`() = runTest {
        val fixture = createStartedTournamentFixture(maxPlayers = 4, tournamentReadyWindowMillis = 45_000L,
            protocolVersionFor = { index -> if (index == 1) com.hienthai.fastowin.protocol.TOURNAMENT_READY_PROTOCOL_VERSION - 1
                else com.hienthai.fastowin.protocol.PROTOCOL_VERSION })
        val finalGame = finishSemifinals(fixture).filterIsInstance<ServerMessage.GameStarted>().single().game
        assertEquals(2, finalGame.tournamentRound)
    }

    @Test
    fun `eight player semifinals each start when their own pair is ready`() = runTest {
        var now = 4_000_000L
        val fixture = createStartedTournamentFixture(maxPlayers = 8, nowMillis = { now }, tournamentReadyWindowMillis = 45_000L)
        val seed = fixture.playerIds.withIndex().associate { (index, id) -> id to index }
        var messages = emptyList<ServerMessage>()
        fixture.games.forEachIndexed { index, game ->
            messages = loseSurvivalTournamentMatch(fixture.engine, game, game.players.maxBy { seed.getValue(it.id) }.id, "ready8-q-$index")
        }
        val semis = messages.filterIsInstance<ServerMessage.TournamentUpdated>().last().tournament.matches.filter { it.round == 2 }
        assertEquals(2, semis.size)
        assertTrue(semis.all { it.readyDeadlineEpochMillis != null && it.roomId == null })
        val first = semis.first()
        fixture.engine.handle(checkNotNull(first.playerOneId), ClientMessage.ReadyTournamentMatch(fixture.tournamentId, first.matchId))
        val started = fixture.engine.handle(checkNotNull(first.playerTwoId), ClientMessage.ReadyTournamentMatch(fixture.tournamentId, first.matchId))
            .map(Delivery::message)
        val semiGame = started.filterIsInstance<ServerMessage.GameStarted>().single().game
        val bracket = started.filterIsInstance<ServerMessage.TournamentUpdated>().last().tournament.matches.filter { it.round == 2 }
        assertEquals(semiGame.roomId, bracket.single { it.matchId == first.matchId }.roomId)
        assertEquals(null, bracket.single { it.matchId != first.matchId }.roomId)

        // Finishing the first semifinal must not re-pair or restart the other, still-waiting semifinal.
        val afterSemi = loseSurvivalTournamentMatch(fixture.engine, semiGame, semiGame.players.maxBy { seed.getValue(it.id) }.id, "ready8-s")
        assertTrue(afterSemi.filterIsInstance<ServerMessage.GameStarted>().isEmpty())
        val other = afterSemi.filterIsInstance<ServerMessage.TournamentUpdated>().last().tournament.matches.single { it.round == 2 && it.matchId != first.matchId }
        assertEquals(com.hienthai.fastowin.protocol.TournamentMatchPhase.PENDING, other.phase)
        assertEquals(semis.single { it.matchId != first.matchId }.readyDeadlineEpochMillis, other.readyDeadlineEpochMillis)

        now += 45_000L
        val otherGame = fixture.engine.advanceScheduledTournaments().map(Delivery::message)
            .filterIsInstance<ServerMessage.GameStarted>().single().game
        assertEquals(setOf(other.playerOneId, other.playerTwoId), otherGame.players.map { it.id }.toSet())
    }

    @Test
    fun `tournament player reconnects within grace period and keeps match state`() = runTest {
        val fixture = createStartedTournamentFixture(maxPlayers = 4)
        val game = fixture.games.first()
        val reconnectingId = game.players.first().id
        val accepted = fixture.engine.handle(
            reconnectingId,
            ClientMessage.SelectNumber(game.roomId, game.players.first().currentTarget, "before-reconnect")
        ).map(Delivery::message).filterIsInstance<ServerMessage.GameStateUpdated>().single().game
        assertEquals(2, accepted.players.single { it.id == reconnectingId }.currentTarget)

        fixture.engine.markDisconnected(reconnectingId)
        val resumed = fixture.engine.connectAccount(
            AuthenticatedAccount(UUID.fromString(reconnectingId), fixture.names.getValue(reconnectingId))
        )
        val restoredGame = assertNotNull(resumed.currentGame)
        assertEquals(game.roomId, restoredGame.roomId)
        assertEquals(2, restoredGame.players.single { it.id == reconnectingId }.currentTarget)

        val hub = fixture.engine.handle(reconnectingId, ClientMessage.GetTournamentHub)
            .map(Delivery::message).filterIsInstance<ServerMessage.TournamentHubData>().single().hub
        val tournament = assertNotNull(hub.activeTournament)
        assertEquals(com.hienthai.fastowin.protocol.TournamentPhase.RUNNING, tournament.phase)
        assertTrue(tournament.players.single { it.playerId == reconnectingId }.isOnline)
    }

    @Test
    fun `leaving an active tournament match is a loss and advances the bracket`() = runTest {
        val fixture = createStartedTournamentFixture(maxPlayers = 4)
        val game = fixture.games.first()
        val loserId = game.players.last().id
        val winnerId = game.players.first().id

        val messages = fixture.engine.handle(loserId, ClientMessage.LeaveRoom(game.roomId))
            .map(Delivery::message)
        assertTrue(messages.filterIsInstance<ServerMessage.Error>().isEmpty())
        val finishedGame = messages.filterIsInstance<ServerMessage.GameFinished>().single().game
        assertEquals(winnerId, finishedGame.winnerPlayerId)
        val tournament = messages.filterIsInstance<ServerMessage.TournamentUpdated>().last().tournament
        val finishedMatch = tournament.matches.single { it.roomId == game.roomId }
        assertEquals(com.hienthai.fastowin.protocol.TournamentMatchPhase.FINISHED, finishedMatch.phase)
        assertEquals(winnerId, finishedMatch.winnerPlayerId)
    }

    @Test
    fun `expired disconnect in tournament forfeits instead of leaving bracket stuck`() = runTest {
        var now = 1_000L
        val fixture = createStartedTournamentFixture(maxPlayers = 4, nowMillis = { now })
        val game = fixture.games.first()
        val loserId = game.players.last().id
        val winnerId = game.players.first().id

        fixture.engine.markDisconnected(loserId)
        now += 31_000L
        val messages = fixture.engine.cleanupExpiredSessions().map(Delivery::message)

        val finishedGame = messages.filterIsInstance<ServerMessage.GameFinished>().single().game
        assertEquals(winnerId, finishedGame.winnerPlayerId)
        val tournament = messages.filterIsInstance<ServerMessage.TournamentUpdated>().last().tournament
        assertEquals(
            com.hienthai.fastowin.protocol.TournamentMatchPhase.FINISHED,
            tournament.matches.single { it.roomId == game.roomId }.phase
        )
        assertEquals(com.hienthai.fastowin.protocol.TournamentPhase.RUNNING, tournament.phase)
    }

    @Test
    fun `running tournament and match state survive engine restart`() = runTest {
        val activeRoomRepository = InMemoryActiveRoomRepository()
        val tournamentRepository = InMemoryTournamentRepository()
        val fixture = createStartedTournamentFixture(
            maxPlayers = 4,
            activeRoomRepository = activeRoomRepository,
            tournamentRepository = tournamentRepository
        )
        val game = fixture.games.first()
        val selectingId = game.players.first().id
        fixture.engine.handle(
            selectingId,
            ClientMessage.SelectNumber(game.roomId, game.players.first().currentTarget, "before-restart")
        )

        val restarted = GameEngine(rankedPlayLimit = true, 
            playerProfileRepository = fixture.playerProfileRepository,
            friendRepository = fixture.friendRepository,
            activeRoomRepository = activeRoomRepository,
            tournamentRepository = tournamentRepository
        )
        val restoredGames = fixture.playerIds.map { playerId ->
            restarted.connectAccount(
                AuthenticatedAccount(UUID.fromString(playerId), fixture.names.getValue(playerId))
            ).currentGame
        }.filterNotNull().distinctBy { it.roomId }

        assertEquals(2, restoredGames.size)
        val restoredSelectedGame = restoredGames.single { it.roomId == game.roomId }
        assertEquals(2, restoredSelectedGame.players.single { it.id == selectingId }.currentTarget)
        val hub = restarted.handle(selectingId, ClientMessage.GetTournamentHub)
            .map(Delivery::message).filterIsInstance<ServerMessage.TournamentHubData>().single().hub
        val active = assertNotNull(hub.activeTournament)
        assertEquals(fixture.tournamentId, active.tournamentId)
        assertEquals(2, active.matches.count {
            it.phase == com.hienthai.fastowin.protocol.TournamentMatchPhase.PLAYING
        })
    }

    @Test
    fun `tournament champion prize is granted exactly once`() = runTest {
        data class WalletCall(val sourceType: String, val sourceId: String, val goldDelta: Int)
        val calls = mutableListOf<WalletCall>()
        val appliedSources = mutableSetOf<Triple<String, String, String>>()
        val fixture = createStartedTournamentFixture(
            maxPlayers = 4,
            entryFee = 50,
            walletMutation = { playerId, sourceType, sourceId, goldDelta ->
                calls += WalletCall(sourceType, sourceId, goldDelta)
                if (appliedSources.add(Triple(playerId, sourceType, sourceId))) {
                    WalletMutationStatus.APPLIED
                } else {
                    WalletMutationStatus.DUPLICATE
                }
            }
        )

        val entries = calls.filter { it.sourceType == "TOURNAMENT_ENTRY" }
        assertEquals(List(4) { -50 }, entries.map { it.goldDelta })
        val completed = finishStartedTournament(fixture)
        assertEquals(200, completed.prizePool)
        val prizeCalls = calls.filter { it.sourceType == "TOURNAMENT_PRIZE" }
        assertEquals(1, prizeCalls.size)
        assertEquals(fixture.tournamentId, prizeCalls.single().sourceId)
        assertEquals(200, prizeCalls.single().goldDelta)
        assertEquals(fixture.playerIds.first(), completed.championPlayerId)

        fixture.engine.handle(fixture.playerIds.first(), ClientMessage.GetTournamentHub)
        fixture.engine.cleanupExpiredSessions()
        assertEquals(1, calls.count { it.sourceType == "TOURNAMENT_PRIZE" })
    }

    @Test
    fun `private eight player tournament advances through quarterfinals to champion`() = runTest {
        assertPrivateTournamentCompletes(maxPlayers = 8)
    }

    @Test
    fun `private sixteen player tournament advances through every round to champion`() = runTest {
        assertPrivateTournamentCompletes(maxPlayers = 16)
    }

    private suspend fun assertPrivateTournamentCompletes(maxPlayers: Int) {
        val playerIds = List(maxPlayers) { UUID.randomUUID().toString() }
        val names = List(maxPlayers) { index -> "Đấu thủ ${index + 1}" }
        val profiles = playerIds.mapIndexed { index, playerId ->
            playerId to PlayerProfileSnapshot(
                userId = playerId,
                displayName = names[index],
                playerCode = "CUP${maxPlayers}P${index + 1}",
                progression = PlayerProgressionSnapshot(level = 20)
            )
        }.toMap()
        val profileRepository = object : PlayerProfileRepository by TournamentTestWallet {
            override suspend fun findByPlayerId(playerId: String) = profiles[playerId]
            override suspend fun updateProfile(
                playerId: String,
                displayName: String,
                avatarId: String?
            ) = false
        }
        val friendRepository = object : FriendRepository {
            override suspend fun load(userId: String) = StoredFriends(
                friends = playerIds.filterNot { it == userId }.map { friendId ->
                    FriendSnapshot(
                        userId = friendId,
                        displayName = profiles.getValue(friendId).displayName,
                        playerCode = profiles.getValue(friendId).playerCode
                    )
                }
            )
            override suspend fun sendRequest(userId: String, playerCode: String, nowMillis: Long) =
                FriendRequestResult.PlayerNotFound
            override suspend fun respond(userId: String, requestId: String, accept: Boolean, nowMillis: Long) =
                FriendResponseResult.NotFound
            override suspend fun cancelRequest(userId: String, requestId: String) =
                FriendCancellationResult.NotFound
            override suspend fun removeFriend(userId: String, friendUserId: String) =
                SocialMutationResult.NotFound
            override suspend fun blockPlayer(userId: String, playerUserId: String, nowMillis: Long) =
                SocialMutationResult.NotFound
            override suspend fun unblockPlayer(userId: String, playerUserId: String) =
                SocialMutationResult.NotFound
            override suspend fun areFriends(firstUserId: String, secondUserId: String) =
                firstUserId != secondUserId && firstUserId in playerIds && secondUserId in playerIds
            override suspend fun isBlockedEitherWay(firstUserId: String, secondUserId: String) = false
        }
        val engine = GameEngine(rankedPlayLimit = true, 
            playerProfileRepository = profileRepository,
            friendRepository = friendRepository
        )
        playerIds.forEachIndexed { index, playerId ->
            engine.connectAccount(AuthenticatedAccount(UUID.fromString(playerId), names[index]))
        }

        val created = engine.handle(
            playerIds[0],
            ClientMessage.CreateTournament(
                name = "Cúp $maxPlayers người",
                gameMode = ProtocolGameMode.SURVIVAL,
                entryFee = 1,
                maxPlayers = maxPlayers,
                visibility = TournamentVisibility.PRIVATE
            )
        ).map(Delivery::message).filterIsInstance<ServerMessage.TournamentUpdated>().single().tournament
        val expectedMatchesByRound = mutableMapOf<Int, Int>()
        var expectedRound = 1
        var matchesInRound = maxPlayers / 2
        while (matchesInRound >= 1) {
            expectedMatchesByRound[expectedRound] = matchesInRound
            expectedRound += 1
            matchesInRound /= 2
        }
        assertEquals(maxPlayers, created.maxPlayers)
        assertEquals(maxPlayers - 1, created.matches.size)
        assertEquals(expectedMatchesByRound, created.matches.groupingBy { it.round }.eachCount())

        playerIds.drop(1).forEach { inviteeId ->
            val invitation = engine.handle(
                playerIds[0],
                ClientMessage.InviteTournamentPlayer(created.tournamentId, inviteeId)
            ).map(Delivery::message).filterIsInstance<ServerMessage.TournamentInvitation>().single().invitation
            engine.handle(
                inviteeId,
                ClientMessage.RespondTournamentInvitation(invitation.invitationId, accept = true)
            )
        }

        var games = engine.handle(
            playerIds[0],
            ClientMessage.StartTournament(created.tournamentId)
        ).map(Delivery::message).filterIsInstance<ServerMessage.GameStarted>().map(ServerMessage.GameStarted::game)
        val seedByPlayerId = playerIds.withIndex().associate { (index, playerId) -> playerId to index }
        var currentRound = 1
        var completed: com.hienthai.fastowin.protocol.TournamentSnapshot? = null
        while (games.isNotEmpty()) {
            assertEquals(expectedMatchesByRound.getValue(currentRound), games.size)
            assertTrue(games.all { it.tournamentRound == currentRound })
            var roundMessages = emptyList<ServerMessage>()
            games.forEachIndexed { matchIndex, game ->
                val loserId = game.players.maxBy { seedByPlayerId.getValue(it.id) }.id
                roundMessages = loseSurvivalTournamentMatch(
                    engine = engine,
                    game = game,
                    loserId = loserId,
                    requestPrefix = "size-$maxPlayers-round-$currentRound-match-$matchIndex"
                )
            }
            val updated = roundMessages.filterIsInstance<ServerMessage.TournamentUpdated>().last().tournament
            if (updated.phase == com.hienthai.fastowin.protocol.TournamentPhase.FINISHED) {
                completed = updated
            }
            games = roundMessages.filterIsInstance<ServerMessage.GameStarted>()
                .map(ServerMessage.GameStarted::game)
            currentRound += 1
        }

        val completedTournament = checkNotNull(completed)
        assertEquals(com.hienthai.fastowin.protocol.TournamentPhase.FINISHED, completedTournament.phase)
        assertEquals(playerIds[0], completedTournament.championPlayerId)
        assertTrue(completedTournament.matches.all {
            it.phase == com.hienthai.fastowin.protocol.TournamentMatchPhase.FINISHED
        })
    }

    private suspend fun createStartedTournamentFixture(
        maxPlayers: Int,
        entryFee: Int = 1,
        activeRoomRepository: ActiveRoomRepository = NoOpActiveRoomRepository,
        tournamentRepository: TournamentRepository = InMemoryTournamentRepository(),
        playQuotaRepository: PlayQuotaRepository = InMemoryPlayQuotaRepository(),
        nowMillis: () -> Long = System::currentTimeMillis,
        walletMutation: suspend (String, String, String, Int) -> WalletMutationStatus =
            { _, _, _, _ -> WalletMutationStatus.APPLIED },
        tournamentReadyWindowMillis: Long = 0L,
        protocolVersionFor: (index: Int) -> Int = { com.hienthai.fastowin.protocol.PROTOCOL_VERSION }
    ): StartedTournamentFixture {
        val playerIds = List(maxPlayers) { UUID.randomUUID().toString() }
        val names = playerIds.mapIndexed { index, playerId -> playerId to "Đấu thủ ${index + 1}" }.toMap()
        val profiles = playerIds.associateWith { playerId ->
            PlayerProfileSnapshot(
                userId = playerId,
                displayName = names.getValue(playerId),
                playerCode = "REG${playerIds.indexOf(playerId) + 1}",
                progression = PlayerProgressionSnapshot(level = 20, gold = 10_000)
            )
        }
        val playerProfileRepository = object : PlayerProfileRepository {
            override suspend fun findByPlayerId(playerId: String) = profiles[playerId]
            override suspend fun updateProfile(playerId: String, displayName: String, avatarId: String?) = false
            override suspend fun applyWalletTransaction(
                playerId: String,
                sourceType: String,
                sourceId: String,
                goldDelta: Int,
                gemsDelta: Int,
                xpDelta: Int
            ) = walletMutation(playerId, sourceType, sourceId, goldDelta)
        }
        val friendRepository = object : FriendRepository {
            override suspend fun load(userId: String) = StoredFriends(
                friends = playerIds.filterNot { it == userId }.map { friendId ->
                    FriendSnapshot(
                        userId = friendId,
                        displayName = names.getValue(friendId),
                        playerCode = profiles.getValue(friendId).playerCode
                    )
                }
            )
            override suspend fun sendRequest(userId: String, playerCode: String, nowMillis: Long) =
                FriendRequestResult.PlayerNotFound
            override suspend fun respond(userId: String, requestId: String, accept: Boolean, nowMillis: Long) =
                FriendResponseResult.NotFound
            override suspend fun cancelRequest(userId: String, requestId: String) = FriendCancellationResult.NotFound
            override suspend fun removeFriend(userId: String, friendUserId: String) = SocialMutationResult.NotFound
            override suspend fun blockPlayer(userId: String, playerUserId: String, nowMillis: Long) =
                SocialMutationResult.NotFound
            override suspend fun unblockPlayer(userId: String, playerUserId: String) = SocialMutationResult.NotFound
            override suspend fun areFriends(firstUserId: String, secondUserId: String) =
                firstUserId != secondUserId && firstUserId in playerIds && secondUserId in playerIds
            override suspend fun isBlockedEitherWay(firstUserId: String, secondUserId: String) = false
        }
        val engine = GameEngine(rankedPlayLimit = true, 
            playerProfileRepository = playerProfileRepository,
            friendRepository = friendRepository,
            activeRoomRepository = activeRoomRepository,
            tournamentRepository = tournamentRepository,
            playQuotaRepository = playQuotaRepository,
            nowMillis = nowMillis,
            tournamentReadyWindowMillis = tournamentReadyWindowMillis
        )
        playerIds.forEachIndexed { index, playerId ->
            engine.connectAccount(AuthenticatedAccount(UUID.fromString(playerId), names.getValue(playerId)),
                protocolVersion = protocolVersionFor(index))
        }
        val tournament = engine.handle(
            playerIds.first(),
            ClientMessage.CreateTournament(
                name = "Cúp hồi quy $maxPlayers",
                gameMode = ProtocolGameMode.SURVIVAL,
                entryFee = entryFee,
                maxPlayers = maxPlayers,
                visibility = TournamentVisibility.PRIVATE
            )
        ).map(Delivery::message).filterIsInstance<ServerMessage.TournamentUpdated>().single().tournament
        playerIds.drop(1).forEach { inviteeId ->
            val invitation = engine.handle(
                playerIds.first(),
                ClientMessage.InviteTournamentPlayer(tournament.tournamentId, inviteeId)
            ).map(Delivery::message).filterIsInstance<ServerMessage.TournamentInvitation>().single().invitation
            engine.handle(
                inviteeId,
                ClientMessage.RespondTournamentInvitation(invitation.invitationId, accept = true)
            )
        }
        val games = engine.handle(
            playerIds.first(),
            ClientMessage.StartTournament(tournament.tournamentId)
        ).map(Delivery::message).filterIsInstance<ServerMessage.GameStarted>().map(ServerMessage.GameStarted::game)
        return StartedTournamentFixture(
            engine = engine,
            playerIds = playerIds,
            names = names,
            tournamentId = tournament.tournamentId,
            games = games,
            playerProfileRepository = playerProfileRepository,
            friendRepository = friendRepository
        )
    }

    private suspend fun finishStartedTournament(
        fixture: StartedTournamentFixture
    ): com.hienthai.fastowin.protocol.TournamentSnapshot {
        val seedByPlayerId = fixture.playerIds.withIndex().associate { (index, playerId) -> playerId to index }
        var games = fixture.games
        var round = 1
        var completed: com.hienthai.fastowin.protocol.TournamentSnapshot? = null
        while (games.isNotEmpty()) {
            var messages = emptyList<ServerMessage>()
            games.forEachIndexed { matchIndex, game ->
                val loserId = game.players.maxBy { seedByPlayerId.getValue(it.id) }.id
                messages = loseSurvivalTournamentMatch(
                    fixture.engine,
                    game,
                    loserId,
                    "regression-$round-$matchIndex"
                )
            }
            val updated = messages.filterIsInstance<ServerMessage.TournamentUpdated>().last().tournament
            if (updated.phase == com.hienthai.fastowin.protocol.TournamentPhase.FINISHED) completed = updated
            games = messages.filterIsInstance<ServerMessage.GameStarted>().map(ServerMessage.GameStarted::game)
            round += 1
        }
        return checkNotNull(completed)
    }

    private data class StartedTournamentFixture(
        val engine: GameEngine,
        val playerIds: List<String>,
        val names: Map<String, String>,
        val tournamentId: String,
        val games: List<com.hienthai.fastowin.protocol.GameSnapshot>,
        val playerProfileRepository: PlayerProfileRepository,
        val friendRepository: FriendRepository
    )

    private suspend fun loseSurvivalTournamentMatch(
        engine: GameEngine,
        game: com.hienthai.fastowin.protocol.GameSnapshot,
        loserId: String,
        requestPrefix: String
    ): List<ServerMessage> {
        val target = game.players.single { it.id == loserId }.currentTarget
        val wrongNumber = if (target == 1) 2 else 1
        var messages = emptyList<ServerMessage>()
        repeat(3) { index ->
            messages = engine.handle(
                loserId,
                ClientMessage.SelectNumber(game.roomId, wrongNumber, "$requestPrefix-$index")
            ).map(Delivery::message)
        }
        return messages
    }

    private suspend fun createRoomFixture(): Fixture {
        val engine = GameEngine(rankedPlayLimit = true)
        val host = engine.connectOnlineTestPlayer("Hiền")
        val guest = engine.connectOnlineTestPlayer("Hiếu")
        val deliveries = engine.handle(
            host.playerId,
            ClientMessage.CreateRoom("Phòng test", PASSWORD, ProtocolGameMode.ORDER)
        )
        val created = deliveries.map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single()
        assertTrue(created.game.numbers.isEmpty())
        return Fixture(engine, host.playerId, guest.playerId, created.game.roomId)
    }

    private fun List<Delivery>.singleErrorCode(): String =
        map(Delivery::message).filterIsInstance<ServerMessage.Error>().single().code

    private fun List<Delivery>.singleRewardedAdResult(): ServerMessage.RewardedAdBonusResult =
        map(Delivery::message).filterIsInstance<ServerMessage.RewardedAdBonusResult>().single()

    private class RecordingPlayQuotaRepository(
        private val remainingByUser: MutableMap<String, Int> = mutableMapOf()
    ) : PlayQuotaRepository {
        private val repository = InMemoryPlayQuotaRepository()
        override suspend fun casualRewardedToday(userIds: Set<String>, nowMillis: Long) = repository.casualRewardedToday(userIds, nowMillis)
        override suspend fun recordCasualRewards(userIds: Set<String>, matchId: String, nowMillis: Long) = repository.recordCasualRewards(userIds, matchId, nowMillis)
        val consumedMatchIds = mutableListOf<String>()
        val consumedUserIds = mutableListOf<Set<String>>()
        val attemptedMatchIds = mutableListOf<String>()
        var exhaustNextConsumption = false

        fun setRemaining(userId: String, remaining: Int) {
            remainingByUser[userId] = remaining
        }

        override suspend fun getSnapshot(userId: String, nowMillis: Long): PlayQuotaSnapshot =
            repository.getSnapshot(userId, nowMillis).let { quota ->
                remainingByUser[userId]?.let { quota.copy(remainingMatches = it) } ?: quota
            }

        override suspend fun canPlay(userIds: Set<String>, nowMillis: Long): PlayQuotaCheck {
            val quotas = userIds.associateWith { getSnapshot(it, nowMillis) }
            val exhausted = quotas.filterValues { it.remainingMatches <= 0 }.keys
            return PlayQuotaCheck(exhausted.isEmpty(), quotas, exhausted)
        }

        override suspend fun consumeMatch(
            userIds: Set<String>,
            matchId: String,
            nowMillis: Long
        ): PlayQuotaConsumption = consumeRecorded(userIds, matchId, nowMillis, prepared = false)

        override suspend fun prepareMatch(userIds: Set<String>, matchId: String, nowMillis: Long): PlayQuotaConsumption =
            consumeRecorded(userIds, matchId, nowMillis, prepared = true)

        override suspend fun finalizeMatch(userIds: Set<String>, matchId: String) = repository.finalizeMatch(userIds, matchId)
        override suspend fun releaseMatch(userIds: Set<String>, matchId: String, durableMatchIds: Set<String>) =
            repository.releaseMatch(userIds, matchId, durableMatchIds)
        override suspend fun recoverPreparedMatches(durableMatchIds: Set<String>) = repository.recoverPreparedMatches(durableMatchIds)

        private suspend fun consumeRecorded(userIds: Set<String>, matchId: String, nowMillis: Long, prepared: Boolean): PlayQuotaConsumption {
            attemptedMatchIds += matchId
            if (exhaustNextConsumption) {
                exhaustNextConsumption = false
                return PlayQuotaConsumption(
                    PlayQuotaConsumptionStatus.EXHAUSTED,
                    userIds.associateWith { getSnapshot(it, nowMillis) },
                    userIds
                )
            }
            val quotas = userIds.associateWith { getSnapshot(it, nowMillis) }
            val exhausted = quotas.filterValues { it.remainingMatches <= 0 }.keys
            if (exhausted.isNotEmpty()) {
                return PlayQuotaConsumption(
                    PlayQuotaConsumptionStatus.EXHAUSTED,
                    quotas,
                    exhausted
                )
            }
            val result = if (prepared) repository.prepareMatch(userIds, matchId, nowMillis) else repository.consumeMatch(userIds, matchId, nowMillis)
            if (result.status == PlayQuotaConsumptionStatus.CONSUMED) {
                consumedMatchIds += matchId
                consumedUserIds += userIds
            }
            return result
        }

        override suspend fun grantRewardedAd(
            userId: String,
            provider: RewardedAdProvider,
            providerTransactionId: String,
            nowMillis: Long
        ) = repository.grantRewardedAd(userId, provider, providerTransactionId, nowMillis)
    }

    @Test
    fun `expired playing room records official forfeit`() = runTest {
        var now = 1_000L
        val savedMatches = mutableListOf<CompletedMatch>()
        val engine = GameEngine(rankedPlayLimit = true, 
            matchResultRepository = MatchResultRepository { savedMatches += it },
            nowMillis = { now }
        )
        val host = engine.connectOnlineTestPlayer("Host")
        val guest = engine.connectOnlineTestPlayer("Guest")
        val room = engine.handle(
            host.playerId,
            ClientMessage.CreateRoom("Reconnect expiry", PASSWORD, ProtocolGameMode.ORDER)
        ).map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
        startRoom(engine, host.playerId, guest.playerId, room.roomId)

        engine.markDisconnected(host.playerId)
        now += 30_001L
        val finished = engine.cleanupExpiredSessions().map(Delivery::message)
            .filterIsInstance<ServerMessage.GameFinished>().single().game
        val persisted = savedMatches.single()
        val resumed = engine.connectOnlineTestPlayer("Host", host.playerId, host.resumeToken)

        assertEquals(guest.playerId, finished.winnerPlayerId)
        assertEquals(MatchForfeitSnapshot(host.playerId, MatchForfeitReason.DISCONNECT_TIMEOUT), finished.forfeit)
        val persistedHost = persisted.players.single { it.playerId == host.playerId }
        val persistedGuest = persisted.players.single { it.playerId == guest.playerId }
        assertEquals(MatchOutcome.LOSS, persistedHost.outcome)
        assertFalse(persistedHost.intentionalLeave)
        assertEquals(MatchOutcome.WIN, persistedGuest.outcome)
        assertFalse(persistedGuest.intentionalLeave)
        val resumedGame = assertNotNull(resumed.currentGame)
        assertEquals(com.hienthai.fastowin.protocol.RoomPhase.FINISHED, resumedGame.phase)
        assertEquals(guest.playerId, resumedGame.winnerPlayerId)
        assertEquals(finished.forfeit, resumedGame.forfeit)
        assertEquals(null, engine.connectOnlineTestPlayer("Host", host.playerId, host.resumeToken).currentGame)
    }

    @Test
    fun `leaving after a disconnect forfeit closed the room is silent for both players`() = runTest {
        var now = 1_000L
        val engine = GameEngine(rankedPlayLimit = true, nowMillis = { now })
        val host = engine.connectOnlineTestPlayer("Host")
        val guest = engine.connectOnlineTestPlayer("Guest")
        val room = engine.handle(host.playerId, ClientMessage.CreateRoom("Forfeit back", PASSWORD, ProtocolGameMode.ORDER))
            .map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
        startRoom(engine, host.playerId, guest.playerId, room.roomId)
        engine.markDisconnected(host.playerId)
        now += 30_001L
        engine.cleanupExpiredSessions()

        // The winner taps Back on the result screen: no "room unavailable" error.
        val winnerLeave = engine.handle(guest.playerId, ClientMessage.LeaveRoom(room.roomId)).map(Delivery::message)
        assertTrue(winnerLeave.filterIsInstance<ServerMessage.Error>().isEmpty(), winnerLeave.toString())
        // The forfeiting player reconnects to the result and also leaves cleanly.
        engine.connectOnlineTestPlayer("Host", host.playerId, host.resumeToken)
        val loserLeave = engine.handle(host.playerId, ClientMessage.LeaveRoom(room.roomId)).map(Delivery::message)
        assertTrue(loserLeave.filterIsInstance<ServerMessage.Error>().isEmpty(), loserLeave.toString())
        // Unknown rooms are equally harmless to leave.
        assertTrue(engine.handle(guest.playerId, ClientMessage.LeaveRoom("missing-room")).map(Delivery::message)
            .filterIsInstance<ServerMessage.Error>().isEmpty())
    }

    @Test
    fun `expired result pending snapshot is bounded by ttl`() = runTest {
        var now = 1_000L
        val engine = GameEngine(rankedPlayLimit = true, nowMillis = { now })
        val host = engine.connectOnlineTestPlayer("Host")
        val guest = engine.connectOnlineTestPlayer("Guest")
        val room = engine.handle(host.playerId, ClientMessage.CreateRoom("TTL", PASSWORD, ProtocolGameMode.ORDER))
            .map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
        startRoom(engine, host.playerId, guest.playerId, room.roomId)
        engine.markDisconnected(host.playerId)
        now += 30_001L
        engine.cleanupExpiredSessions()
        now += 30_000L
        engine.cleanupExpiredSessions()
        assertEquals(null, engine.connectOnlineTestPlayer("Host", host.playerId).currentGame)
    }

    @Test
    fun `expired playing room with both disconnected players closes safely`() = runTest {
        var now = 1_000L
        val saved = mutableListOf<CompletedMatch>()
        val engine = GameEngine(rankedPlayLimit = true, nowMillis = { now }, matchResultRepository = MatchResultRepository { saved += it })
        val host = engine.connectOnlineTestPlayer("Host")
        val guest = engine.connectOnlineTestPlayer("Guest")
        val room = engine.handle(host.playerId, ClientMessage.CreateRoom("Both offline", PASSWORD, ProtocolGameMode.ORDER))
            .map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
        startRoom(engine, host.playerId, guest.playerId, room.roomId)
        engine.markDisconnected(host.playerId)
        engine.markDisconnected(guest.playerId)
        now += 30_001L
        val messages = engine.cleanupExpiredSessions().map(Delivery::message)
        assertTrue(messages.any { it is ServerMessage.RoomClosed })
        assertTrue(saved.isEmpty())
    }

    @Test
    fun `expired account loser resumes pending finished result with token`() = runTest {
        var now = 1_000L
        val accountId = UUID.randomUUID()
        val engine = GameEngine(rankedPlayLimit = true, nowMillis = { now })
        val account = engine.connectAccount(AuthenticatedAccount(accountId, "Account"))
        val guest = engine.connectOnlineTestPlayer("Opponent")
        val room = engine.handle(account.playerId, ClientMessage.CreateRoom("Account expiry", PASSWORD, ProtocolGameMode.ORDER))
            .map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
        startRoom(engine, account.playerId, guest.playerId, room.roomId)
        engine.markDisconnected(account.playerId)
        now += 30_001L
        engine.cleanupExpiredSessions()
        val resumed = engine.connectAccount(AuthenticatedAccount(accountId, "Account"), account.resumeToken)
        assertEquals(com.hienthai.fastowin.protocol.RoomPhase.FINISHED, assertNotNull(resumed.currentGame).phase)
        assertEquals(null, engine.connectAccount(AuthenticatedAccount(accountId, "Account"), account.resumeToken).currentGame)
    }

    private suspend fun startRoom(
        engine: GameEngine,
        hostId: String,
        guestId: String,
        roomId: String,
        password: String = PASSWORD
    ): com.hienthai.fastowin.protocol.GameSnapshot {
        val joined = engine.handle(guestId, ClientMessage.JoinRoom(roomId, password))
            .map(Delivery::message).filterIsInstance<ServerMessage.RoomUpdated>().single().game
        assertEquals(setOf(hostId, guestId), joined.players.map { it.id }.toSet())
        engine.handle(hostId, ClientMessage.SetReady(roomId, true))
        val started = engine.handle(guestId, ClientMessage.SetReady(roomId, true))
            .map(Delivery::message).filterIsInstance<ServerMessage.GameStarted>().single().game
        assertEquals(com.hienthai.fastowin.protocol.RoomPhase.PLAYING, started.phase)
        return started
    }

    private suspend fun GameEngine.connectOnlineTestPlayer(
        displayName: String,
        playerId: String = UUID.randomUUID().toString(),
        resumeToken: String? = null
    ): ConnectedPlayer = connectAccount(
        account = AuthenticatedAccount(UUID.fromString(playerId), displayName),
        resumeToken = resumeToken
    )

    private suspend fun createUnlockedRoomFixture(
        mode: ProtocolGameMode,
        nowMillis: () -> Long = System::currentTimeMillis
    ): Fixture {
        val hostId = UUID.randomUUID().toString()
        val guestId = UUID.randomUUID().toString()
        val profiles = mapOf(
            hostId to PlayerProfileSnapshot(userId = "user1",
                "Hiền", "HIEN001", progression = PlayerProgressionSnapshot(level = 12)
            ),
            guestId to PlayerProfileSnapshot(userId = "user1",
                "Hiếu", "HIEU001", progression = PlayerProgressionSnapshot(level = 12)
            )
        )
        val repository = object : PlayerProfileRepository {
            override suspend fun findByPlayerId(playerId: String) = profiles[playerId]
            override suspend fun updateProfile(playerId: String, displayName: String, avatarId: String?) = false
        }
        val engine = GameEngine(rankedPlayLimit = true, playerProfileRepository = repository, nowMillis = nowMillis)
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(hostId), "Hiền"))
        engine.connectAccount(AuthenticatedAccount(UUID.fromString(guestId), "Hiếu"))
        val room = engine.handle(
            hostId,
            ClientMessage.CreateRoom("Phòng ${mode.name}", PASSWORD, mode)
        ).map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
        return Fixture(engine, hostId, guestId, room.roomId)
    }

    private fun friendRepositoryForPair(firstId: String, secondId: String) = object : FriendRepository {
        override suspend fun load(userId: String) = StoredFriends(
            friends = listOf(
                if (userId == firstId) FriendSnapshot(secondId, "Guest", "GUEST123")
                else FriendSnapshot(firstId, "Host", "HOST123")
            )
        )
        override suspend fun sendRequest(userId: String, playerCode: String, nowMillis: Long) =
            FriendRequestResult.PlayerNotFound
        override suspend fun respond(userId: String, requestId: String, accept: Boolean, nowMillis: Long) =
            FriendResponseResult.NotFound
        override suspend fun cancelRequest(userId: String, requestId: String) = FriendCancellationResult.NotFound
        override suspend fun removeFriend(userId: String, friendUserId: String) = SocialMutationResult.NotFound
        override suspend fun blockPlayer(userId: String, playerUserId: String, nowMillis: Long) =
            SocialMutationResult.NotFound
        override suspend fun unblockPlayer(userId: String, playerUserId: String) = SocialMutationResult.NotFound
        override suspend fun areFriends(firstUserId: String, secondUserId: String) =
            setOf(firstUserId, secondUserId) == setOf(firstId, secondId)
        override suspend fun isBlockedEitherWay(firstUserId: String, secondUserId: String) = false
    }

    private data class Fixture(
        val engine: GameEngine,
        val hostId: String,
        val guestId: String,
        val roomId: String
    )

    private companion object {
        const val PASSWORD = "123456"
    }
}
