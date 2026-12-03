package com.hienthai.fastowin.server.cardevents

import com.hienthai.fastowin.protocol.CardEventDefinition
import com.hienthai.fastowin.protocol.CardEventState
import com.hienthai.fastowin.protocol.ProtocolJson
import com.hienthai.fastowin.protocol.AvatarFrameDefinition
import com.hienthai.fastowin.protocol.TitleDefinition
import com.hienthai.fastowin.server.admin.AdminTransaction
import com.hienthai.fastowin.server.admin.JdbcAdminTransaction
import com.hienthai.fastowin.server.avatars.loadAvatarFrameDefinitions
import com.hienthai.fastowin.server.avatars.managedAvatarFrames
import com.hienthai.fastowin.server.titles.loadManagedTitles
import com.hienthai.fastowin.server.titles.managedTitles
import kotlinx.serialization.encodeToString
import java.sql.Connection
import java.sql.ResultSet
import java.sql.Timestamp
import java.util.UUID

internal data class AdminCardEventRow(
    val id: String,
    val version: Long,
    val state: CardEventState,
    val definition: CardEventDefinition,
    val createdAt: Long,
    val updatedAt: Long,
    val publishedAt: Long?
)

/** Admin-side card event persistence; every method runs on the caller's transaction. */
internal class JdbcCardEventAdminStore(private val c: Connection) {
    val admin: AdminTransaction = JdbcAdminTransaction(c)

    /** Serialises admin card event changes so overlap checks and writes see one another. */
    fun lock() { rows("SELECT pg_advisory_xact_lock(hashtext('card-events-admin'))") { } }

    fun list(): List<AdminCardEventRow> = events("ORDER BY starts_at DESC, id")

    fun find(id: String, forUpdate: Boolean = false): AdminCardEventRow? =
        events("WHERE id=?" + if (forUpdate) " FOR UPDATE" else "", UUID.fromString(id)).singleOrNull()

    /** Scheduled events whose visible window `[startsAt, claimEndsAt)` intersects the given one. */
    fun overlaps(startsAt: Long, claimEndsAt: Long, excludeId: String?): List<AdminCardEventRow> =
        events(
            "WHERE state='SCHEDULED' AND starts_at<? AND claim_ends_at>? AND id<>? ORDER BY starts_at",
            Timestamp(claimEndsAt), Timestamp(startsAt), UUID.fromString(excludeId ?: "00000000-0000-0000-0000-000000000000")
        )

    fun insert(id: String, definition: CardEventDefinition, now: Long) {
        update(
            """INSERT INTO card_events(id,version,state,definition,starts_at,ends_at,claim_ends_at,created_at,updated_at)
               VALUES (?,1,'DRAFT',CAST(? AS jsonb),?,?,?,?,?)""",
            UUID.fromString(id), ProtocolJson.encodeToString(definition), Timestamp(definition.startsAtEpochMillis),
            Timestamp(definition.endsAtEpochMillis), Timestamp(definition.claimEndsAtEpochMillis), Timestamp(now), Timestamp(now)
        )
    }

    fun save(id: String, version: Long, state: CardEventState, definition: CardEventDefinition, now: Long, published: Boolean = false) {
        update(
            """UPDATE card_events SET version=?,state=?,definition=CAST(? AS jsonb),starts_at=?,ends_at=?,claim_ends_at=?,updated_at=?,
               published_at=CASE WHEN ? THEN ? ELSE published_at END WHERE id=?""",
            version, state.name, ProtocolJson.encodeToString(definition), Timestamp(definition.startsAtEpochMillis),
            Timestamp(definition.endsAtEpochMillis), Timestamp(definition.claimEndsAtEpochMillis), Timestamp(now),
            published, Timestamp(now), UUID.fromString(id)
        )
    }

    fun images(id: String): Map<String, Int> =
        rows("SELECT image_key,version FROM card_event_images WHERE event_id=? ORDER BY image_key", UUID.fromString(id)) {
            it.getString(1) to it.getInt(2)
        }.toMap()

    fun image(id: String, key: String): Pair<Int, ByteArray>? =
        rows("SELECT version,png FROM card_event_images WHERE event_id=? AND image_key=?", UUID.fromString(id), key) {
            it.getInt(1) to it.getBytes(2)
        }.singleOrNull()

    fun putImage(id: String, key: String, version: Int, png: ByteArray) {
        update(
            """INSERT INTO card_event_images(event_id,image_key,version,png) VALUES (?,?,?,?)
               ON CONFLICT (event_id,image_key) DO UPDATE SET version=EXCLUDED.version,png=EXCLUDED.png""",
            UUID.fromString(id), key, version, png
        )
    }

    /** Drops artwork of cards that are no longer part of the definition. */
    fun keepImages(id: String, keys: Set<String>) {
        images(id).keys.filter { it !in keys }.forEach { key ->
            update("DELETE FROM card_event_images WHERE event_id=? AND image_key=?", UUID.fromString(id), key)
        }
    }

    fun copyImages(from: String, to: String) {
        update(
            "INSERT INTO card_event_images(event_id,image_key,version,png) SELECT ?,image_key,version,png FROM card_event_images WHERE event_id=?",
            UUID.fromString(to), UUID.fromString(from)
        )
    }

    /** Built-in and admin-created avatar frames that a milestone may award. */
    fun frames(): List<AvatarFrameDefinition> = managedAvatarFrames(c.loadAvatarFrameDefinitions()).map { it.definition }

    /** Built-in and admin-created titles (issue #173 PR 2) that a milestone may award. */
    fun titles(): List<TitleDefinition> = managedTitles(c.loadManagedTitles()).map { it.definition }

    fun frameExists(id: String): Boolean = frames().any { it.id == id }

    fun titleExists(id: String): Boolean = titles().any { it.id == id }

    fun stats(id: String): StatsRows {
        val event = UUID.fromString(id)
        val participants = rows("SELECT count(DISTINCT user_id) FROM card_event_grants WHERE event_id=?", event) { it.getInt(1) }.single()
        val distinct = rows(
            """SELECT d,count(*) FROM (SELECT user_id,count(*) FILTER (WHERE quantity>0) AS d FROM card_event_player_cards
               WHERE event_id=? GROUP BY user_id) owned WHERE d>0 GROUP BY d ORDER BY d""",
            event
        ) { it.getInt(1) to it.getInt(2) }
        val claims = rows(
            "SELECT distinct_cards,count(*) FROM card_event_milestone_claims WHERE event_id=? GROUP BY distinct_cards ORDER BY distinct_cards",
            event
        ) { it.getInt(1) to it.getInt(2) }
        val sources = rows("SELECT source_type,count(*) FROM card_event_grants WHERE event_id=? GROUP BY source_type", event) {
            it.getString(1) to it.getInt(2)
        }.toMap()
        val cards = rows(
            "SELECT card_code,count(*) FILTER (WHERE quantity>0),coalesce(sum(quantity),0) FROM card_event_player_cards WHERE event_id=? GROUP BY card_code",
            event
        ) { Triple(it.getString(1), it.getInt(2), it.getLong(3)) }
        return StatsRows(participants, distinct, claims, sources, cards)
    }

    data class StatsRows(
        val participants: Int,
        val distinct: List<Pair<Int, Int>>,
        val claims: List<Pair<Int, Int>>,
        val sources: Map<String, Int>,
        val cards: List<Triple<String, Int, Long>>
    )

    private fun events(where: String, vararg args: Any): List<AdminCardEventRow> = rows(
        "SELECT id,version,state,definition,created_at,updated_at,published_at FROM card_events $where", *args
    ) {
        AdminCardEventRow(
            it.getObject(1, UUID::class.java).toString(), it.getLong(2), CardEventState.valueOf(it.getString(3)),
            ProtocolJson.decodeFromString(it.getString(4)), it.getTimestamp(5).time, it.getTimestamp(6).time, it.getTimestamp(7)?.time
        )
    }

    private fun <T> rows(sql: String, vararg args: Any, map: (ResultSet) -> T): List<T> = c.prepareStatement(sql).use { s ->
        args.forEachIndexed { i, value -> s.setObject(i + 1, value) }
        s.executeQuery().use { r -> buildList { while (r.next()) add(map(r)) } }
    }

    private fun update(sql: String, vararg args: Any): Int = c.prepareStatement(sql).use { s ->
        args.forEachIndexed { i, value -> s.setObject(i + 1, value) }
        s.executeUpdate()
    }
}
