package com.hienthai.fastowin.server

import com.hienthai.fastowin.protocol.ClientMessage
import com.hienthai.fastowin.protocol.GameSnapshot
import com.hienthai.fastowin.protocol.MatchType
import com.hienthai.fastowin.protocol.PlayQuotaSnapshot
import com.hienthai.fastowin.protocol.ProtocolGameMode
import com.hienthai.fastowin.protocol.RoomPhase
import com.hienthai.fastowin.protocol.ServerMessage
import kotlinx.coroutines.test.runTest
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 11/12/2026 (owner decision): ranked matches are unlimited and spend no quota; like casual matches, only the first
 * [PlayQuotaRules.RANKED_REWARDED_MATCHES] ranked matches of the day pay Gold/XP. The old limit is kept behind
 * `rankedPlayLimit` and covered by GameEngineTest and RewardEventGameEngineTest.
 */
class RankedUnlimitedGameEngineTest {
    @Test
    fun `a player whose old quota is used up still creates, starts and finishes ranked matches without spending quota`() = runTest {
        val quota = ExhaustedQuota()
        val f = Fixture(quota)
        val finished = f.playRankedMatch()
        assertEquals(RoomPhase.FINISHED, finished.phase)
        assertEquals(MatchType.RANKED, finished.matchType)
        assertEquals(0, quota.prepareCalls, "ranked matches never reserve quota")
        assertEquals(0, quota.canPlayCalls, "ranked admission never checks quota")
        assertEquals(setOf(f.host, f.guest), quota.rankedRecorded.toSet(), "paid ranked match counts toward the reward cap")
        assertTrue(quota.casualRecorded.isEmpty())
    }

    @Test
    fun `ranked matching also ignores the old quota`() = runTest {
        val quota = ExhaustedQuota()
        val f = Fixture(quota)
        f.connect()
        val deliveries = f.engine.handle(f.host, ClientMessage.JoinMatchmaking(ProtocolGameMode.ORDER, MatchType.RANKED))
        assertTrue(deliveries.none { (it.message as? ServerMessage.Error)?.code == "PLAY_QUOTA_EXHAUSTED" })
        assertTrue(deliveries.any { (it.message as? ServerMessage.MatchmakingStatus)?.isSearching == true })
    }

    @Test
    fun `the 21st ranked match of the day pays no Gold or XP and the 20th is marked as the last paid one`() = runTest {
        val cappedFixture = Fixture(ExhaustedQuota(rankedToday = PlayQuotaRules.RANKED_REWARDED_MATCHES))
        val capped = cappedFixture.playRankedMatch()
        capped.rewardBreakdowns.values.forEach {
            assertTrue(it.dailyCapReached)
            assertEquals(0, it.totalGold)
            assertEquals(0, it.totalXp)
        }
        // Elo is applied when the ranked result is saved, so a capped match must still be saved as ranked.
        val saved = cappedFixture.saved.single()
        assertEquals(MatchType.RANKED, saved.matchType)
        assertTrue(saved.players.all { it.rewardCapped })
        assertTrue(cappedFixture.quota.rankedRecorded.isEmpty(), "a capped match is not counted again")

        val last = Fixture(ExhaustedQuota(rankedToday = PlayQuotaRules.RANKED_REWARDED_MATCHES - 1)).playRankedMatch()
        last.rewardBreakdowns.values.forEach {
            assertTrue(it.lastDailyReward)
            assertFalse(it.dailyCapReached)
            assertTrue(it.totalGold > 0)
        }
    }

    @Test
    fun `the casual reward count does not cap ranked rewards`() = runTest {
        val paid = Fixture(ExhaustedQuota(casualToday = 99)).playRankedMatch()
        paid.rewardBreakdowns.values.forEach {
            assertFalse(it.dailyCapReached)
            assertTrue(it.totalGold > 0)
        }
    }

    private class Fixture(val quota: ExhaustedQuota) {
        val host: String = UUID.randomUUID().toString()
        val guest: String = UUID.randomUUID().toString()
        val saved = mutableListOf<CompletedMatch>()
        val engine = GameEngine(playQuotaRepository = quota, matchResultRepository = MatchResultRepository { saved += it })

        suspend fun connect() {
            engine.connectAccount(AuthenticatedAccount(UUID.fromString(host), "Host"))
            engine.connectAccount(AuthenticatedAccount(UUID.fromString(guest), "Guest"))
        }

        /** Plays a private ranked ORDER match that the host wins; returns the finished game. */
        suspend fun playRankedMatch(): GameSnapshot {
            connect()
            val room = engine.handle(host, ClientMessage.CreateRoom("Ranked", PASSWORD, ProtocolGameMode.ORDER, MatchType.RANKED))
                .map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
            engine.handle(guest, ClientMessage.JoinRoom(room.roomId, PASSWORD))
            engine.handle(host, ClientMessage.SetReady(room.roomId, true))
            engine.handle(guest, ClientMessage.SetReady(room.roomId, true))
            repeat(49) { engine.handle(host, ClientMessage.SelectNumber(room.roomId, it + 1, "pick-$it")) }
            return engine.handle(host, ClientMessage.SelectNumber(room.roomId, 50, "pick-49")).map(Delivery::message)
                .mapNotNull { (it as? ServerMessage.GameStateUpdated)?.game ?: (it as? ServerMessage.GameFinished)?.game }
                .last { it.phase == RoomPhase.FINISHED }
        }
    }

    /** A quota store whose old daily allowance is used up; counts every call the engine makes. */
    private class ExhaustedQuota(
        private val rankedToday: Int = 0,
        private val casualToday: Int = 0
    ) : PlayQuotaRepository by InMemoryPlayQuotaRepository() {
        var prepareCalls = 0
        var canPlayCalls = 0
        val rankedRecorded = mutableListOf<String>()
        val casualRecorded = mutableListOf<String>()
        private fun exhausted(id: String) = PlayQuotaSnapshot(quotaDate = "2026-12-11", baseMatches = 20, matchesConsumed = 20,
            remainingMatches = 0, nextResetAtEpochMillis = 0)

        override suspend fun canPlay(userIds: Set<String>, nowMillis: Long): PlayQuotaCheck {
            canPlayCalls++
            return PlayQuotaCheck(false, userIds.associateWith(::exhausted))
        }
        override suspend fun prepareMatch(userIds: Set<String>, matchId: String, nowMillis: Long): PlayQuotaConsumption {
            prepareCalls++
            return PlayQuotaConsumption(PlayQuotaConsumptionStatus.EXHAUSTED, userIds.associateWith(::exhausted))
        }
        override suspend fun rankedRewardedToday(userIds: Set<String>, nowMillis: Long) = userIds.associateWith { rankedToday }
        override suspend fun casualRewardedToday(userIds: Set<String>, nowMillis: Long) = userIds.associateWith { casualToday }
        override suspend fun recordRankedRewards(userIds: Set<String>, matchId: String, nowMillis: Long) { rankedRecorded += userIds }
        override suspend fun recordCasualRewards(userIds: Set<String>, matchId: String, nowMillis: Long) { casualRecorded += userIds }
    }

    private companion object { const val PASSWORD = "123456" }
}
