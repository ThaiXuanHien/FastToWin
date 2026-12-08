package com.hienthai.fastowin.server.luckywheel

import com.hienthai.fastowin.protocol.LuckyWheelApiError
import com.hienthai.fastowin.protocol.LuckyWheelPublishRequest
import com.hienthai.fastowin.protocol.LuckyWheelPurchaseRequest
import com.hienthai.fastowin.protocol.LuckyWheelSpinRequest
import com.hienthai.fastowin.protocol.LuckyWheelValidateRequest
import com.hienthai.fastowin.server.AuthenticationService
import com.hienthai.fastowin.server.admin.ADMIN_COOKIE
import com.hienthai.fastowin.server.admin.ADMIN_CSRF_HEADER
import com.hienthai.fastowin.server.admin.AdminError
import com.hienthai.fastowin.server.admin.AdminException
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.contentType
import io.ktor.server.request.header
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import io.ktor.utils.io.readAvailable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.sql.SQLException

private val luckyWheelJson = Json { ignoreUnknownKeys = false }

/** `/api/lucky-wheel`: signed-in players and guests (Bearer access token). */
fun Route.luckyWheelRoutes(service: LuckyWheelService, auth: AuthenticationService) {
    route("/api/lucky-wheel") {
        get { call.respondLuckyWheel(admin = false) { call.respond(service.state(call.player(auth))) } }
        post("/spins") {
            call.respondLuckyWheel(admin = false) { call.respond(service.spin(call.player(auth), call.body<LuckyWheelSpinRequest>(1024))) }
        }
        post("/purchases") {
            call.respondLuckyWheel(admin = false) { call.respond(service.purchase(call.player(auth), call.body<LuckyWheelPurchaseRequest>(1024))) }
        }
    }
}

/** `/admin/api/lucky-wheel`: cookie session, exact Origin and `X-Admin-CSRF` on every write. */
fun Route.luckyWheelAdminRoutes(service: LuckyWheelAdminService) {
    route("/admin/api/lucky-wheel") {
        get { call.respondLuckyWheel(admin = true) { call.respond(service.view(call.adminContext())) } }
        post("/validate") {
            call.respondLuckyWheel(admin = true) { call.respond(service.validate(call.adminContext(), call.body<LuckyWheelValidateRequest>(16 * 1024))) }
        }
        post("/publish") {
            call.respondLuckyWheel(admin = true) { call.respond(service.publish(call.adminContext(), call.body<LuckyWheelPublishRequest>(16 * 1024))) }
        }
        get("/stats") {
            call.respondLuckyWheel(admin = true) {
                val days = call.request.queryParameters["days"]?.toIntOrNull()?.takeIf { it in 1..90 } ?: 14
                call.respond(service.stats(call.adminContext(), days))
            }
        }
    }
}

private fun ApplicationCall.adminContext() =
    LuckyWheelAdminContext(request.cookies[ADMIN_COOKIE], request.header(ADMIN_CSRF_HEADER), request.header(HttpHeaders.Origin))

private fun invalid(): Nothing = throw AdminException(400, "INVALID_REQUEST", "Invalid request.")

private suspend fun ApplicationCall.player(auth: AuthenticationService): String {
    val token = request.header(HttpHeaders.Authorization)?.takeIf { it.startsWith("Bearer ") }?.removePrefix("Bearer ")
        ?: throw AdminException(401, "UNAUTHORIZED", "Sign in required.")
    return try {
        auth.authenticateAccessToken(token)?.userId?.toString() ?: throw AdminException(401, "UNAUTHORIZED", "Sign in required.")
    } catch (_: SQLException) { throw AdminException(503, "STORAGE_UNAVAILABLE", "Storage is unavailable.") }
}

/** Reads at most [maximumBytes] of strict UTF-8 JSON; anything larger or malformed is a 400. */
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
        luckyWheelJson.decodeFromString<T>(text)
    } catch (_: SerializationException) { invalid() } catch (_: IllegalArgumentException) { invalid() } catch (_: CharacterCodingException) { invalid() }
}

private suspend fun ApplicationCall.respondLuckyWheel(admin: Boolean, block: suspend () -> Unit) {
    response.header(HttpHeaders.CacheControl, "no-store")
    response.header("X-Content-Type-Options", "nosniff")
    try { block() } catch (error: AdminException) {
        val status = HttpStatusCode.fromValue(error.status)
        if (admin) respond(status, AdminError(error.code, error.message)) else respond(status, LuckyWheelApiError(error.code, error.message ?: error.code))
    }
}
