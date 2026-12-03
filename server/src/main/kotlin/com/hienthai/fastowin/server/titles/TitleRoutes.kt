package com.hienthai.fastowin.server.titles

import com.hienthai.fastowin.protocol.TitleCatalog
import com.hienthai.fastowin.server.admin.AdminException
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

/** Public catalog so apps can name titles created after they shipped. */
internal fun Route.titleRoutes(source: TitleSource?) {
    get("/api/titles") {
        call.response.header(HttpHeaders.CacheControl, "no-store")
        try {
            val titles = managedTitles(source?.managedTitleDefinitions().orEmpty()).map { it.definition }
            call.respond(TitleCatalog(titles))
        } catch (_: AdminException) {
            call.respond(HttpStatusCode.ServiceUnavailable)
        }
    }
}
