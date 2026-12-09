package com.hienthai.fastowin.server

import kotlinx.coroutines.sync.Mutex
import java.util.concurrent.atomic.LongAdder

/**
 * #225 step 0: how long callers wait for, and hold, the engine's shared locks. The per-second rate of
 * `fasttowin_lock_wait_seconds_total` is the average number of coroutines queued on that lock, so it shows
 * directly which lock keeps extra CPU cores idle.
 */
class LockTimer(val name: String) {
    private val waitNanos = LongAdder()
    private val holdNanos = LongAdder()
    private val acquisitions = LongAdder()

    fun acquired(waitedNanos: Long) {
        waitNanos.add(waitedNanos.coerceAtLeast(0))
        acquisitions.increment()
    }

    fun released(heldNanos: Long) = holdNanos.add(heldNanos.coerceAtLeast(0))

    fun waitSeconds(): Double = waitNanos.sum() / 1e9
    fun holdSeconds(): Double = holdNanos.sum() / 1e9
    fun acquisitionCount(): Long = acquisitions.sum()
}

/** A [Mutex] that reports wait and hold time to [timer]; `withLock` and every other extension keep working. */
class TimedMutex(val timer: LockTimer, private val delegate: Mutex = Mutex()) : Mutex by delegate {
    // Written only by the current holder; the mutex hand-off orders it between holders.
    private var acquiredAtNanos = 0L

    override suspend fun lock(owner: Any?) {
        val start = System.nanoTime()
        delegate.lock(owner)
        acquiredAtNanos = System.nanoTime()
        timer.acquired(acquiredAtNanos - start)
    }

    override fun tryLock(owner: Any?): Boolean = delegate.tryLock(owner).also { locked ->
        if (locked) {
            acquiredAtNanos = System.nanoTime()
            timer.acquired(0)
        }
    }

    override fun unlock(owner: Any?) {
        timer.released(System.nanoTime() - acquiredAtNanos)
        delegate.unlock(owner)
    }
}

fun renderLockMetrics(timers: List<LockTimer>): String = buildString {
    append("# HELP fasttowin_lock_wait_seconds_total Time spent waiting to acquire an engine lock.\n")
    append("# TYPE fasttowin_lock_wait_seconds_total counter\n")
    timers.forEach { append("fasttowin_lock_wait_seconds_total{lock=\"").append(it.name).append("\"} ").append(it.waitSeconds()).append('\n') }
    append("# HELP fasttowin_lock_hold_seconds_total Time an engine lock was held.\n")
    append("# TYPE fasttowin_lock_hold_seconds_total counter\n")
    timers.forEach { append("fasttowin_lock_hold_seconds_total{lock=\"").append(it.name).append("\"} ").append(it.holdSeconds()).append('\n') }
    append("# HELP fasttowin_lock_acquisitions_total Times an engine lock was acquired.\n")
    append("# TYPE fasttowin_lock_acquisitions_total counter\n")
    timers.forEach { append("fasttowin_lock_acquisitions_total{lock=\"").append(it.name).append("\"} ").append(it.acquisitionCount()).append('\n') }
}
