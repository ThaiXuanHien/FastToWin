package com.hienthai.fastowin.server.cardevents

import com.hienthai.fastowin.protocol.CardEventClaimRequest
import com.hienthai.fastowin.protocol.CardEventClaimResponse
import com.hienthai.fastowin.protocol.CardEventCurrentResponse
import com.hienthai.fastowin.protocol.CardEventDefinition
import com.hienthai.fastowin.protocol.CardEventExchangeRequest
import com.hienthai.fastowin.protocol.CardEventExchangeResponse
import com.hienthai.fastowin.protocol.PlayerCardView
import com.hienthai.fastowin.protocol.ProtocolJson
import com.hienthai.fastowin.server.admin.AdminException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import java.sql.SQLException
import java.sql.Timestamp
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
     * Stores a validated definition as SCHEDULED. The admin pages (issue #173, PR 3) build their
     * draft/preview/publish workflow on top; tests and the Noel seed use this directly.
     */
    internal suspend fun schedule(definition: CardEventDefinition, images: Map<String, ByteArray> = emptyMap()): String {
        val problems = CardEventRules.validate(definition)
        require(problems.isEmpty()) { problems.joinToString(" ") }
        val id = UUID.randomUUID()
        return withContext(Dispatchers.IO) {
            source.connection.use { c ->
                c.autoCommit = false
                try {
                    c.prepareStatement(
                        """INSERT INTO card_events(id,version,state,definition,starts_at,ends_at,claim_ends_at,published_at)
                           VALUES (?,1,'SCHEDULED',CAST(? AS jsonb),?,?,?,CURRENT_TIMESTAMP)"""
                    ).use { s ->
                        s.setObject(1, id); s.setString(2, ProtocolJson.encodeToString(definition))
                        s.setTimestamp(3, Timestamp(definition.startsAtEpochMillis))
                        s.setTimestamp(4, Timestamp(definition.endsAtEpochMillis))
                        s.setTimestamp(5, Timestamp(definition.claimEndsAtEpochMillis))
                        s.executeUpdate()
                    }
                    images.forEach { (key, png) ->
                        c.prepareStatement("INSERT INTO card_event_images(event_id,image_key,version,png) VALUES (?,?,1,?)").use { s ->
                            s.setObject(1, id); s.setString(2, key); s.setBytes(3, png); s.executeUpdate()
                        }
                    }
                    c.commit()
                } catch (error: Throwable) { c.rollback(); throw error }
            }
            id.toString()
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
