package com.hienthai.fastowin.server

import java.util.concurrent.atomic.AtomicLong

/**
 * Soft cap on signed-in players on this replica (#221). During a traffic spike, newcomers are
 * asked to wait (`SERVER_BUSY`) instead of the replica running out of heap for everyone.
 *
 * Players returning to a room they already hold are always admitted, so a full server never
 * costs anyone a match in progress. The hard cap on open sockets stays with
 * [WebSocketConnectionLimiter]; keep `FASTTOWIN_WS_MAX_TOTAL` above this limit so returning
 * players still find a free socket.
 *
 * `maxPlayers = 0` turns the cap off (the default, so local and test servers are unaffected).
 */
class PlayerAdmissionLimiter(val maxPlayers: Int = 0) {
    init {
        require(maxPlayers >= 0) { "FASTTOWIN_ADMISSION_MAX_PLAYERS must not be negative." }
    }

    private val rejected = AtomicLong()

    /** True when a new session may start; counts a refusal otherwise. */
    fun admits(connectedPlayers: Int, returningPlayer: Boolean): Boolean {
        if (maxPlayers == 0 || returningPlayer || connectedPlayers < maxPlayers) return true
        rejected.incrementAndGet()
        return false
    }

    fun renderMetrics(connectedPlayers: Int): String = buildString {
        append("# HELP fasttowin_connected_players Players with a signed-in WebSocket session on this replica.\n")
        append("# TYPE fasttowin_connected_players gauge\n")
        append("fasttowin_connected_players ").append(connectedPlayers).append('\n')
        append("# HELP fasttowin_admission_max_players Soft cap on signed-in players (0 = off).\n")
        append("# TYPE fasttowin_admission_max_players gauge\n")
        append("fasttowin_admission_max_players ").append(maxPlayers).append('\n')
        append("# HELP fasttowin_admission_busy_rejected_total New sessions asked to wait because the server was full.\n")
        append("# TYPE fasttowin_admission_busy_rejected_total counter\n")
        append("fasttowin_admission_busy_rejected_total ").append(rejected.get()).append('\n')
    }

    companion object {
        fun fromEnvironment(values: Map<String, String> = System.getenv()): PlayerAdmissionLimiter {
            val raw = values["FASTTOWIN_ADMISSION_MAX_PLAYERS"]?.trim()?.takeIf(String::isNotEmpty)
                ?: return PlayerAdmissionLimiter()
            val limit = requireNotNull(raw.toIntOrNull()) { "FASTTOWIN_ADMISSION_MAX_PLAYERS must be a whole number." }
            return PlayerAdmissionLimiter(limit)
        }
    }
}

internal const val SERVER_BUSY_CLOSE_REASON = "Server busy"
