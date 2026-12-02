package com.hienthai.fastowin.server.cardevents

import com.hienthai.fastowin.server.gameModule
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CardEventRoutesTest {
    @Test
    fun `player endpoints require sign in and never cache`() = testApplication {
        application { gameModule() }
        val current = client.get("/api/card-events/current")
        assertEquals(HttpStatusCode.Unauthorized, current.status)
        assertEquals("no-store", current.headers[HttpHeaders.CacheControl])
        assertTrue("UNAUTHORIZED" in current.bodyAsText())
        val exchange = client.post("/api/card-events/00000000-0000-0000-0000-000000000000/exchange") {
            contentType(ContentType.Application.Json); setBody("""{"requestId":"r1"}""")
        }
        assertEquals(HttpStatusCode.Unauthorized, exchange.status)
        val badToken = client.get("/api/card-events/current") { header(HttpHeaders.Authorization, "Bearer nope") }
        assertEquals(HttpStatusCode.Unauthorized, badToken.status)
    }

    @Test
    fun `artwork route rejects unknown events and odd keys`() = testApplication {
        application { gameModule() }
        assertEquals(HttpStatusCode.NotFound, client.get("/api/card-events/not-a-uuid/images/banner").status)
        assertEquals(HttpStatusCode.NotFound, client.get("/api/card-events/00000000-0000-0000-0000-000000000000/images/..%2Fx").status)
        assertEquals(HttpStatusCode.NotFound, client.get("/api/card-events/00000000-0000-0000-0000-000000000000/images/banner").status)
    }
}
