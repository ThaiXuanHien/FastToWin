package com.hienthai.fastowin.server.referrals

import com.hienthai.fastowin.protocol.REFERRAL_CLAIM_PATH
import com.hienthai.fastowin.protocol.REFERRAL_INVITE_PREVIEW_PATH
import com.hienthai.fastowin.protocol.REFERRAL_PATH
import com.hienthai.fastowin.protocol.ReferralApiError
import com.hienthai.fastowin.protocol.ReferralClaimRequest
import com.hienthai.fastowin.protocol.ReferralErrorCodes
import com.hienthai.fastowin.server.AuthenticationService
import com.hienthai.fastowin.server.RateLimitPolicy
import com.hienthai.fastowin.server.RateLimiter
import com.hienthai.fastowin.server.admin.ADMIN_COOKIE
import com.hienthai.fastowin.server.admin.ADMIN_CSRF_HEADER
import com.hienthai.fastowin.server.admin.AdminError
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.contentType
import io.ktor.server.plugins.origin
import io.ktor.server.request.header
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.utils.io.readAvailable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.nio.charset.CharacterCodingException
import java.sql.SQLException

private val referralJson = Json { ignoreUnknownKeys = false }

/** Wrong codes are cheap to try, so each player gets a small number of claims per hour. */
internal val REFERRAL_CLAIM_POLICY = RateLimitPolicy(capacity = 10, refillWindowMillis = 60 * 60_000L)

/** The public invite page asks once per visit; this keeps code guessing slow. */
internal val REFERRAL_PREVIEW_POLICY = RateLimitPolicy(capacity = 30, refillWindowMillis = 10 * 60_000L)

fun Route.referralRoutes(service: ReferralService, auth: AuthenticationService, rateLimiter: RateLimiter) {
    get("$REFERRAL_INVITE_PREVIEW_PATH/{code}") {
        call.respondReferral {
            if (!rateLimiter.consume("referral-preview-ip", call.request.origin.remoteHost, REFERRAL_PREVIEW_POLICY).allowed) {
                throw ReferralException(429, ReferralErrorCodes.RATE_LIMITED, ReferralErrorCodes.RATE_LIMITED)
            }
            call.respond(service.invitePreview(call.parameters["code"].orEmpty()))
        }
    }
    get(REFERRAL_PATH) { call.respondReferral { call.respond(service.summary(call.player(auth))) } }
    post(REFERRAL_CLAIM_PATH) {
        call.respondReferral {
            val player = call.player(auth)
            if (!rateLimiter.consume("referral-claim-player", player, REFERRAL_CLAIM_POLICY).allowed) {
                throw ReferralException(429, ReferralErrorCodes.RATE_LIMITED, ReferralErrorCodes.RATE_LIMITED)
            }
            call.respond(service.claim(player, call.body<ReferralClaimRequest>().code))
        }
    }
}

/** `/admin/api/referrals/settings`: cookie session, exact Origin and `X-Admin-CSRF` on writes. */
fun Route.referralAdminRoutes(service: ReferralService) {
    get("/admin/api/referrals/settings") { call.respondReferral(admin = true) { call.respond(service.adminSettings(call.adminContext())) } }
    put("/admin/api/referrals/settings") {
        call.respondReferral(admin = true) { call.respond(service.saveAdminSettings(call.adminContext(), call.body())) }
    }
}

private fun ApplicationCall.adminContext() =
    ReferralAdminContext(request.cookies[ADMIN_COOKIE], request.header(ADMIN_CSRF_HEADER), request.header(HttpHeaders.Origin))

private suspend fun ApplicationCall.player(auth: AuthenticationService): String {
    val token = request.header(HttpHeaders.Authorization)?.takeIf { it.startsWith("Bearer ") }?.removePrefix("Bearer ")
        ?: throw ReferralException(401, "UNAUTHORIZED", "Sign in required.")
    return try {
        auth.authenticateAccessToken(token)?.userId?.toString() ?: throw ReferralException(401, "UNAUTHORIZED", "Sign in required.")
    } catch (_: SQLException) { throw ReferralException(503, "STORAGE_UNAVAILABLE", "Storage is unavailable.") }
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
    return try { referralJson.decodeFromString<T>(bytes.decodeToString(0, size, throwOnInvalidSequence = true)) }
    catch (_: SerializationException) { invalid() } catch (_: IllegalArgumentException) { invalid() } catch (_: CharacterCodingException) { invalid() }
}

private fun invalid(): Nothing = throw ReferralException(400, "INVALID_REQUEST", "Invalid request.")

private suspend fun ApplicationCall.respondReferral(admin: Boolean = false, block: suspend () -> Unit) {
    response.header(HttpHeaders.CacheControl, "no-store")
    response.header("X-Content-Type-Options", "nosniff")
    try { block() } catch (error: ReferralException) {
        val status = HttpStatusCode.fromValue(error.status)
        val message = error.message ?: error.code
        if (admin) respond(status, AdminError(error.code, message)) else respond(status, ReferralApiError(error.code, message))
    }
}
