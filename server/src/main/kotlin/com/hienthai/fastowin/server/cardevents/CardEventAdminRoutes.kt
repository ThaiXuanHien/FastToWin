package com.hienthai.fastowin.server.cardevents

import com.hienthai.fastowin.server.admin.ADMIN_COOKIE
import com.hienthai.fastowin.server.admin.ADMIN_CSRF_HEADER
import com.hienthai.fastowin.server.admin.AdminError
import com.hienthai.fastowin.server.admin.AdminException
import com.hienthai.fastowin.server.legacyFallback
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.contentType
import io.ktor.server.request.header
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import io.ktor.utils.io.readAvailable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

private val adminCardEventJson = Json { ignoreUnknownKeys = false }
private val IMAGE_KEY = Regex("^[a-z0-9]+(_[a-z0-9]+)*$")
private const val MAX_DEFINITION_BYTES = 64 * 1024

/** `/admin/api/card-events`: cookie session, exact Origin and `X-Admin-CSRF` on every write. */
fun Route.cardEventAdminRoutes(service: CardEventAdminService) {
    route("/admin/api/card-events") {
        get { call.respondAdminCardEvent { call.respond(service.list(call.context())) } }
        post { call.respondAdminCardEvent { call.respond(service.create(call.context(), call.body(MAX_DEFINITION_BYTES))) } }
        get("/rewards") { call.respondAdminCardEvent { call.respond(service.rewards(call.context())) } }
        get("/{id}") { call.respondAdminCardEvent { call.respond(service.detail(call.context(), call.id())) } }
        put("/{id}") { call.respondAdminCardEvent { call.respond(service.update(call.context(), call.id(), call.body(MAX_DEFINITION_BYTES))) } }
        get("/{id}/preview") { call.respondAdminCardEvent { call.respond(service.preview(call.context(), call.id())) } }
        get("/{id}/stats") { call.respondAdminCardEvent { call.respond(service.stats(call.context(), call.id())) } }
        post("/{id}/publish") { call.respondAdminCardEvent { call.respond(service.publish(call.context(), call.id(), call.body(4096))) } }
        post("/{id}/cancel") { call.respondAdminCardEvent { call.respond(service.cancel(call.context(), call.id(), call.body(4096))) } }
        post("/{id}/clone") { call.respondAdminCardEvent { call.respond(service.clone(call.context(), call.id(), call.body(4096))) } }
        put("/{id}/images/{key}") {
            call.respondAdminCardEvent {
                call.respond(service.uploadImage(call.context(), call.id(), call.key(), call.body(CARD_EVENT_MAX_IMAGE_REQUEST_BYTES)))
            }
        }
        // Artwork of drafts is private; the admin page loads it with the session cookie.
        get("/{id}/images/{key}") {
            call.respondAdminCardEvent {
                val image = service.image(call.context(), call.id(), call.key()) ?: throw AdminException(404, "NOT_FOUND", legacyFallback("Chưa có ảnh."))
                call.respondBytes(image.second, ContentType.Image.PNG)
            }
        }
    }
}

private fun ApplicationCall.context() =
    CardEventAdminContext(request.cookies[ADMIN_COOKIE], request.header(ADMIN_CSRF_HEADER), request.header(HttpHeaders.Origin))

private fun ApplicationCall.id() = parameters["id"].orEmpty()

private fun ApplicationCall.key() = parameters["key"]?.takeIf { it.length <= 40 && IMAGE_KEY.matches(it) } ?: invalid()

private fun invalid(): Nothing = throw AdminException(400, "INVALID_REQUEST", legacyFallback("Yêu cầu không hợp lệ."))

private suspend inline fun <reified T> ApplicationCall.body(maximumBytes: Int): T {
    if (!request.contentType().match(ContentType.Application.Json)) invalid()
    val bytes = ByteArray(maximumBytes + 1); val channel = receiveChannel(); var size = 0
    while (!channel.isClosedForRead) {
        if (size == bytes.size) invalid()
        val count = channel.readAvailable(bytes, size, bytes.size - size)
        if (count < 0) break
        size += count
    }
    if (size > maximumBytes) invalid()
    return try {
        val text = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes, 0, size)).toString()
        adminCardEventJson.decodeFromString<T>(text)
    } catch (_: SerializationException) { invalid() } catch (_: IllegalArgumentException) { invalid() } catch (_: CharacterCodingException) { invalid() }
}

private suspend fun ApplicationCall.respondAdminCardEvent(block: suspend () -> Unit) {
    response.header(HttpHeaders.CacheControl, "no-store")
    response.header("X-Content-Type-Options", "nosniff")
    try { block() } catch (error: AdminException) {
        respond(HttpStatusCode.fromValue(error.status), AdminError(error.code, error.message))
    }
}
