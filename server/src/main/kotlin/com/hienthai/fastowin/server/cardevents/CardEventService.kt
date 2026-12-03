package com.hienthai.fastowin.server.cardevents

import com.hienthai.fastowin.protocol.CardEventClaimRequest
import com.hienthai.fastowin.protocol.CardEventClaimResponse
import com.hienthai.fastowin.protocol.CardEventCurrentResponse
import com.hienthai.fastowin.protocol.CardEventExchangeRequest
import com.hienthai.fastowin.protocol.CardEventExchangeResponse
import com.hienthai.fastowin.protocol.PlayerCardView
import com.hienthai.fastowin.server.admin.AdminAuthorizationLock
import com.hienthai.fastowin.server.admin.AdminException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.sql.SQLException
import java.util.UUID
import javax.sql.DataSource

class PostgresCardEventRepository(private val source: DataSource) {
    internal suspend fun <T> transaction(block: JdbcCardEventStore.() -> T): T = withContext(Dispatchers.IO) {
        source.connection.use { c ->
            c.autoCommit = false
            try { JdbcCardEventStore(c).block().also { c.commit() } } catch (error: Throwable) { c.rollback(); throw error }
        }
    }

    /**
     * Admin work (drafts, artwork, publishing): holds the admin authorization lock shared, so a
     * revoked session cannot slip a change through, and serialises card event admin writes.
     */
    internal suspend fun <T> admin(block: JdbcCardEventAdminStore.() -> T): T = withContext(Dispatchers.IO) {
        source.connection.use { c ->
            c.autoCommit = false
            try {
                AdminAuthorizationLock.shared(c)
                val store = JdbcCardEventAdminStore(c)
                store.lock()
                store.block().also { c.commit() }
            } catch (error: Throwable) { c.rollback(); throw error }
        }
    }
}

private val REQUEST_ID = Regex("^[A-Za-z0-9_-]{1,128}$")

class CardEventService(
    private val repository: PostgresCardEventRepository?,
    private val nowMillis: () -> Long = System::currentTimeMillis
) {
    private suspend fun <T> storage(block: JdbcCardEventStore.() -> T): T = try {
        (repository ?: throw AdminException(503, "STORAGE_UNAVAILABLE", "Card event storage is unavailable.")).transaction(block)
    } catch (error: CancellationException) { throw error } catch (error: SQLException) {
        System.err.println("Card event storage failed: SQLState=${error.sqlState} ${error.message?.take(300)}")
        throw AdminException(503, "STORAGE_UNAVAILABLE", "Card event storage is unavailable.")
    }

    suspend fun current(playerId: String): CardEventCurrentResponse {
        val now = nowMillis()
        return storage { CardEventCurrentResponse(visible(now)?.let { view(it, playerId, now) }, now) }
    }

    suspend fun exchange(playerId: String, eventId: String, request: CardEventExchangeRequest): CardEventExchangeResponse {
        requestId(request.requestId)
        val now = nowMillis()
        return storage {
            val event = byId(uuid(eventId)) ?: missing()
            val (granted, consumed) = exchange(event, playerId, request.requestId, now, request.consume)
            CardEventExchangeResponse(granted, consumed.map { PlayerCardView(it.key, it.value) }, view(event, playerId, now))
        }
    }

    suspend fun claim(playerId: String, eventId: String, distinctCards: Int, request: CardEventClaimRequest): CardEventClaimResponse {
        requestId(request.requestId)
        val now = nowMillis()
        return storage {
            val event = byId(uuid(eventId)) ?: missing()
            val milestone = claim(event, playerId, distinctCards, request.requestId, now)
            CardEventClaimResponse(distinctCards, milestone, view(event, playerId, now))
        }
    }

    suspend fun image(eventId: String, key: String): Pair<Int, ByteArray>? = storage { image(uuid(eventId), key) }

    private fun requestId(value: String) {
        if (!REQUEST_ID.matches(value)) throw AdminException(400, "INVALID_REQUEST", "Invalid request id.")
    }

    private fun uuid(value: String): String = runCatching { UUID.fromString(value).toString() }.getOrNull()?.takeIf { it == value.lowercase() } ?: missing()

    private fun missing(): Nothing = throw AdminException(404, "NOT_FOUND", "Card event not found.")
}
