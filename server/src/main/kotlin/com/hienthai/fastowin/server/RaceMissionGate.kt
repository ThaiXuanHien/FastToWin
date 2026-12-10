package com.hienthai.fastowin.server

import java.sql.Connection
import java.sql.SQLException
import java.util.concurrent.atomic.LongAdder

/**
 * ADR 0002: the race/mission gate (Postgres transaction advisory lock [KEY]).
 *
 * - **Shared** (default) for player work: match results, profile reads, missions, check-in, donations, gifts,
 *   race reward delivery. Many players run at once; row locks and unique keys keep each write correct.
 * - **Exclusive** only for work that must freeze everything: admin catalog changes, settling a race week,
 *   clan membership changes (tenure history), account deletion, startup/legacy imports, dev seeding.
 *
 * Rules:
 * 1. Take the gate before any row lock (wallet, player, clan, mission instance), and before any statement that
 *    touches `clans`, `clan_members` or deletes `users`: the V67 trigger `clan_race_gate()` takes the shared gate
 *    for every such statement (V102). An exclusive caller that let the trigger take the shared gate first would
 *    have to upgrade, and two sessions upgrading at once deadlock.
 * 2. A session may take the shared gate again while it holds the exclusive one; that never blocks.
 * 3. Settlement holds the exclusive gate, so it waits for every in-flight shared holder. Anything that starts
 *    afterwards reads its clock after taking the gate, which is after the race cutoff.
 */
object RaceMissionGate {
    const val KEY = 7421092187355L

    fun take(connection: Connection, exclusive: Boolean) {
        val function = if (exclusive) "pg_advisory_xact_lock" else "pg_advisory_xact_lock_shared"
        connection.createStatement().use { it.execute("SELECT $function($KEY)") }
    }

    private val retries = LongAdder()

    /** Transient lock conflicts between concurrent shared holders, retried by [retryOnConflict]. */
    val retryCount: Long get() = retries.sum()

    fun renderMetrics(): String = buildString {
        append("# HELP fasttowin_db_conflict_retries_total Transactions retried after a deadlock or serialization conflict.\n")
        append("# TYPE fasttowin_db_conflict_retries_total counter\n")
        append("fasttowin_db_conflict_retries_total ").append(retryCount).append('\n')
    }

    /**
     * Runs [attempt] again (up to [attempts] times in total) when Postgres aborted it for a deadlock (40P01) or a
     * serialization failure (40001). [attempt] must open, commit or roll back its own transaction, and must be
     * idempotent on retry (the aborted attempt was rolled back in full).
     */
    inline fun <T> retryOnConflict(attempts: Int = 3, attempt: () -> T): T {
        require(attempts >= 1)
        var tries = 0
        while (true) {
            try {
                return attempt()
            } catch (error: Throwable) {
                tries++
                if (tries >= attempts || !isTransientConflict(error)) throw error
                noteRetry()
            }
        }
    }

    @PublishedApi internal fun noteRetry() = retries.increment()

    fun isTransientConflict(error: Throwable): Boolean {
        var current: Throwable? = error
        val seen = HashSet<Throwable>()
        while (current != null && seen.add(current)) {
            if (current is SQLException && (current.sqlState == "40P01" || current.sqlState == "40001")) return true
            current = current.cause
        }
        return false
    }
}
