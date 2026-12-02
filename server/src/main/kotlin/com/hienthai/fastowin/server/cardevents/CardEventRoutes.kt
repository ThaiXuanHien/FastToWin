package com.hienthai.fastowin.server.cardevents

import com.hienthai.fastowin.protocol.CardEventApiError
import com.hienthai.fastowin.protocol.CardEventClaimRequest
import com.hienthai.fastowin.protocol.CardEventExchangeRequest
import com.hienthai.fastowin.server.AuthenticationService
import com.hienthai.fastowin.server.admin.AdminException
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode

import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.contentType
import io.ktor.server.request.header
import io.ktor.server.request.receiveChannel
import io.ktor.utils.io.readAvailable
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.nio.charset.CharacterCodingException
import java.sql.SQLException

private val cardEventJson = Json { ignoreUnknownKeys = false }
private val IMAGE_KEY = Regex("^[a-z0-9]+(_[a-z0-9]+)*$")

fun Route.cardEventRoutes(service: CardEventService, auth: AuthenticationService) {
    route("/api/card-events") {
        get("/current") { call.respondCardEvent { call.respond(service.current(call.player(auth))) } }
        post("/{id}/exchange") {
            call.respondCardEvent {
                call.respond(service.exchange(call.player(auth), call.parameters["id"].orEmpty(), call.body<CardEventExchangeRequest>()))
            }
        }
        post("/{id}/milestones/{count}/claim") {
            call.respondCardEvent {
                val count = call.parameters["count"]?.toIntOrNull()?.takeIf { it in 1..100 } ?: invalid()
                call.respond(service.claim(call.player(auth), call.parameters["id"].orEmpty(), count, call.body<CardEventClaimRequest>()))
            }
        }
        // Public artwork: card faces and the banner. Versioned URLs (?v=) can be cached for a long time.
        get("/{id}/images/{key}") {
            call.response.header("X-Content-Type-Options", "nosniff")
            val key = call.parameters["key"]?.takeIf { it.length <= 40 && IMAGE_KEY.matches(it) }
                ?: return@get call.respond(HttpStatusCode.NotFound)
            val image = try { service.image(call.parameters["id"].orEmpty(), key) } catch (_: AdminException) { null }
                ?: return@get call.respond(HttpStatusCode.NotFound)
            val versioned = call.request.queryParameters["v"] == image.first.toString()
            call.response.header(HttpHeaders.CacheControl, if (versioned) "public, max-age=31536000, immutable" else "no-cache")
            call.respondBytes(image.second, ContentType.Image.PNG)
        }
    }
}

private fun invalid(): Nothing = throw AdminException(400, "INVALID_REQUEST", "Invalid request.")

private suspend fun ApplicationCall.player(auth: AuthenticationService): String {
    val token = request.header(HttpHeaders.Authorization)?.takeIf { it.startsWith("Bearer ") }?.removePrefix("Bearer ")
        ?: throw AdminException(401, "UNAUTHORIZED", "Sign in required.")
    return try {
        auth.authenticateAccessToken(token)?.userId?.toString() ?: throw AdminException(401, "UNAUTHORIZED", "Sign in required.")
    } catch (_: SQLException) { throw AdminException(503, "STORAGE_UNAVAILABLE", "Storage is unavailable.") }
}

private suspend inline fun <reified T> ApplicationCall.body(): T {
    if (!request.contentType().match(ContentType.Application.Json)) invalid()
    // Read at most 4 KiB so an oversized body is rejected without buffering it whole.
    val bytes = ByteArray(4_097); val channel = receiveChannel(); var size = 0
    while (!channel.isClosedForRead) {
        if (size == bytes.size) invalid()
        val count = channel.readAvailable(bytes, size, bytes.size - size)
        if (count < 0) break
        size += count
    }
    if (size > 4_096) invalid()
    return try { cardEventJson.decodeFromString<T>(bytes.decodeToString(0, size, throwOnInvalidSequence = true)) }
    catch (_: SerializationException) { invalid() } catch (_: IllegalArgumentException) { invalid() } catch (_: CharacterCodingException) { invalid() }
}

private suspend fun ApplicationCall.respondCardEvent(block: suspend () -> Unit) {
    response.header(HttpHeaders.CacheControl, "no-store")
    response.header("X-Content-Type-Options", "nosniff")
    try { block() } catch (error: AdminException) {
        respond(HttpStatusCode.fromValue(error.status), CardEventApiError(error.code, error.message ?: error.code))
    }
}
