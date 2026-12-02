package com.hienthai.fastowin.server.cardevents

import com.hienthai.fastowin.protocol.CardEventDefinition
import com.hienthai.fastowin.protocol.CardEventState
import java.util.UUID

/** Test shortcut for an already-published event; production goes through [CardEventAdminService]. */
internal suspend fun PostgresCardEventRepository.schedule(definition: CardEventDefinition, images: Map<String, ByteArray> = emptyMap()): String {
    val problems = CardEventRules.validate(definition)
    require(problems.isEmpty()) { problems.joinToString(" ") }
    return admin {
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        insert(id, definition, now)
        images.forEach { (key, png) -> putImage(id, key, 1, png) }
        save(id, 2, CardEventState.SCHEDULED, definition, now, published = true)
        id
    }
}
