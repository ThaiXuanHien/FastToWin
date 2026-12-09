package com.hienthai.fastowin.server

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * SCL-06: the engine's durable-write lock. [withLock] is exclusive, exactly like the former single
 * Mutex. [withRoom] lets writes of different rooms run together while writes of one room stay
 * ordered: the SCL-01 load test measured the one global lock capping the whole server at about
 * 200 selections/s with PostgreSQL half idle. Neither section may be entered from inside another.
 *
 * Lock order (ADR 0001): this lock (either mode) before `GameEngine.mutex`, never the reverse.
 */
class PersistenceLock(@PublishedApi internal val sharedPermits: Int = 64, stripes: Int = 64) {
    @PublishedApi internal val permits = Semaphore(sharedPermits)
    @PublishedApi internal val writer = Mutex()
    private val roomLocks = Array(stripes) { Mutex() }
    @PublishedApi internal val exclusiveTimer = LockTimer("persistence_exclusive")
    private val roomTimer = LockTimer("persistence_room")
    val timers: List<LockTimer> get() = listOf(exclusiveTimer, roomTimer)

    /** Exclusive: waits for every room write to finish and admits none until [block] returns. */
    suspend inline fun <T> withLock(block: () -> T): T {
        val waitStart = System.nanoTime()
        return writer.withLock {
            var acquired = 0
            var heldFrom = 0L
            try {
                while (acquired < sharedPermits) { permits.acquire(); acquired++ }
                heldFrom = System.nanoTime()
                exclusiveTimer.acquired(heldFrom - waitStart)
                block()
            } finally {
                if (heldFrom != 0L) exclusiveTimer.released(System.nanoTime() - heldFrom)
                withContext(NonCancellable) { repeat(acquired) { permits.release() } }
            }
        }
    }

    /** Shared with other rooms, exclusive per room (striped by id). */
    suspend fun <T> withRoom(roomId: String, block: suspend () -> T): T {
        val waitStart = System.nanoTime()
        permits.acquire()
        try {
            return roomLocks[Math.floorMod(roomId.hashCode(), roomLocks.size)].withLock {
                val heldFrom = System.nanoTime()
                roomTimer.acquired(heldFrom - waitStart)
                try { block() } finally { roomTimer.released(System.nanoTime() - heldFrom) }
            }
        } finally {
            permits.release()
        }
    }
}
