package com.hienthai.fastowin.server

import com.hienthai.fastowin.protocol.ClientMessage
import com.hienthai.fastowin.protocol.ProtocolGameMode
import com.hienthai.fastowin.protocol.ServerMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** ADR 0001 / #225: rooms played at the same time on real threads stay correct and never block each other. */
class LockSplitTest {
    private class SlowRoomStore : ActiveRoomRepository {
        val rooms = ConcurrentHashMap<String, StoredActiveRoom>()
        override suspend fun loadAll() = rooms.values.toList()
        override suspend fun save(room: StoredActiveRoom) { delay(1); rooms[room.roomId] = room }
        override suspend fun delete(roomId: String) { delay(1); rooms.remove(roomId) }
    }

    @Test
    fun `many rooms start, play and settle concurrently without the exclusive write lock`() = runBlocking(Dispatchers.Default) {
        val store = SlowRoomStore()
        val settled = ConcurrentHashMap<String, AtomicInteger>()
        val engine = GameEngine(
            activeRoomRepository = store,
            matchResultRepository = MatchResultRepository { settled.getOrPut(it.matchId, ::AtomicInteger).incrementAndGet() }
        )
        val roomCount = 12
        val finished = withTimeout(60_000) {
            (1..roomCount).map { index ->
                async {
                    val host = engine.connectAccount(AuthenticatedAccount(UUID.randomUUID(), "Host $index")).playerId
                    val guest = engine.connectAccount(AuthenticatedAccount(UUID.randomUUID(), "Guest $index")).playerId
                    val roomId = engine.handle(host, ClientMessage.CreateRoom("Room $index", "123456", ProtocolGameMode.ORDER))
                        .map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game.roomId
                    engine.handle(guest, ClientMessage.JoinRoom(roomId, "123456"))
                    engine.handle(host, ClientMessage.SetReady(roomId, true))
                    var game = engine.handle(guest, ClientMessage.SetReady(roomId, true))
                        .map(Delivery::message).filterIsInstance<ServerMessage.GameStarted>().single().game
                    repeat(50) { pick ->
                        val player = if (pick < 26) host else guest
                        game = engine.handle(player, ClientMessage.SelectNumber(roomId, game.currentTarget, "r$index-$pick"))
                            .map(Delivery::message).filterIsInstance<ServerMessage.GameStateUpdated>().single().game
                    }
                    Triple(roomId, game.matchId, host)
                }
            }.awaitAll()
        }

        assertEquals(roomCount, finished.map { it.second }.toSet().size)
        finished.forEach { (roomId, matchId, host) ->
            assertEquals(1, settled[matchId]?.get(), "match $matchId must be settled exactly once")
            val stored = checkNotNull(store.rooms[roomId]) { "room $roomId must stay stored for rematch" }
            assertEquals(matchId, stored.matchId)
            assertEquals(com.hienthai.fastowin.protocol.RoomPhase.FINISHED, stored.phase)
            assertNull(stored.pendingCompletedMatch, "settled result must be cleared from the stored room")
            assertTrue(host.isNotEmpty())
        }
        val exclusive = engine.lockTimers.single { it.name == "persistence_exclusive" }
        assertEquals(0, exclusive.acquisitionCount(), "ordinary matches must not take the exclusive write lock")
        assertTrue(engine.lockTimers.single { it.name == "persistence_room" }.acquisitionCount() > 0)
    }

    @Test
    fun `timed mutex reports acquisitions, waits and holds`() = runBlocking {
        val mutex = TimedMutex(LockTimer("test"))
        mutex.withLock { delay(20) }
        assertTrue(mutex.tryLock()); mutex.unlock()
        assertEquals(2, mutex.timer.acquisitionCount())
        assertTrue(mutex.timer.holdSeconds() >= 0.015)
        val text = renderLockMetrics(listOf(mutex.timer))
        assertTrue("fasttowin_lock_acquisitions_total{lock=\"test\"} 2" in text)
        assertTrue("fasttowin_lock_wait_seconds_total{lock=\"test\"}" in text)
    }
}
