package com.hienthai.fastowin.server.clanperks

import com.hienthai.fastowin.protocol.ClanPerksApiError
import com.hienthai.fastowin.server.AuthenticationService
import com.hienthai.fastowin.server.admin.AdminException
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.header
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import java.sql.SQLException

/** `/api/clans/me`: clan perks and the daily clan chest (ADR 0004); Bearer access token. */
fun Route.clanPerksRoutes(service: ClanPerksService, auth: AuthenticationService) {
    route("/api/clans/me") {
        get("/perks") { call.respondClanPerks { call.respond(service.perks(call.player(auth))) } }
        // No body: one chest a player and day, so a repeated tap simply gets CLAN_CHEST_CLAIMED.
        post("/chest/claim") { call.respondClanPerks { call.respond(service.claimChest(call.player(auth))) } }
    }
}

private suspend fun ApplicationCall.player(auth: AuthenticationService): String {
    val token = request.header(HttpHeaders.Authorization)?.takeIf { it.startsWith("Bearer ") }?.removePrefix("Bearer ")
        ?: throw AdminException(401, "UNAUTHORIZED", "Sign in required.")
    return try {
        auth.authenticateAccessToken(token)?.userId?.toString() ?: throw AdminException(401, "UNAUTHORIZED", "Sign in required.")
    } catch (_: SQLException) { throw AdminException(503, "STORAGE_UNAVAILABLE", "Storage is unavailable.") }
}

private suspend fun ApplicationCall.respondClanPerks(block: suspend () -> Unit) {
    response.header(HttpHeaders.CacheControl, "no-store")
    response.header("X-Content-Type-Options", "nosniff")
    try { block() } catch (error: AdminException) {
        respond(HttpStatusCode.fromValue(error.status), ClanPerksApiError(error.code, error.message ?: error.code))
    }
}
