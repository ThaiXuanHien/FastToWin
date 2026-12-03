package com.hienthai.fastowin.data.network

import com.hienthai.fastowin.protocol.*
import io.ktor.client.*
import io.ktor.client.engine.mock.*
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.*
import io.ktor.http.content.OutgoingContent
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class CardEventApiClientTest {
    private val json = headersOf(HttpHeaders.ContentType, "application/json")

    @Test fun currentRefreshesAnExpiredBearerOnce() = runTest {
        val seen = mutableListOf<String?>()
        val client = HttpClient(MockEngine { request ->
            assertEquals("/api/card-events/current", request.url.encodedPath)
            seen += request.headers[HttpHeaders.Authorization]
            if (seen.size == 1) respond("""{"code":"UNAUTHORIZED","message":"expired"}""", HttpStatusCode.Unauthorized, json)
            else respond("""{"event":null,"serverNowEpochMillis":42}""", headers = json)
        }) { install(ContentNegotiation) { json(ProtocolJson) } }
        val api = CardEventApiClient("wss://example.invalid/game", { force -> if (force) "fresh" else "old" }, client = client)
        val response = api.current()
        assertNull(response.event)
        assertEquals(42L, response.serverNowEpochMillis)
        assertEquals(listOf<String?>("Bearer old", "Bearer fresh"), seen)
        api.close()
    }

    @Test fun exchangeSendsTheChosenCopiesAndExposesServerCodes() = runTest {
        var payload = ""
        val client = HttpClient(MockEngine { request ->
            assertEquals("/api/card-events/noel%202026/exchange", request.url.encodedPath)
            assertEquals(HttpMethod.Post, request.method)
            payload = (request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()
            respond("""{"code":"CARD_EXCHANGE_NOT_ENOUGH","message":"no"}""", HttpStatusCode.Conflict, json)
        }) { install(ContentNegotiation) { json(ProtocolJson) } }
        val api = CardEventApiClient("https://example.invalid", { "player" }, client = client)
        val error = assertFailsWith<CardEventApiException> { api.exchange("noel 2026", "req-1", listOf(PlayerCardView("a", 2), PlayerCardView("b", 1))) }
        assertEquals("CARD_EXCHANGE_NOT_ENOUGH", error.code)
        assertEquals("""{"requestId":"req-1","consume":[{"code":"a","quantity":2},{"code":"b","quantity":1}]}""", payload)
        api.close()
    }

    @Test fun claimUsesTheMilestoneRouteAndImagesAreVersioned() = runTest {
        var path = ""
        val client = HttpClient(MockEngine { request ->
            path = request.url.encodedPath
            respond("unavailable", HttpStatusCode.ServiceUnavailable)
        }) { install(ContentNegotiation) { json(ProtocolJson) } }
        val api = CardEventApiClient("https://example.invalid", { "player" }, client = client)
        assertEquals("NETWORK_ERROR", assertFailsWith<CardEventApiException> { api.claim("ev", 6, "r") }.code)
        assertEquals("/api/card-events/ev/milestones/6/claim", path)
        assertEquals("https://example.invalid/api/card-events/ev/images/banner?v=3", api.imageUrl("ev", "banner", 3))
        api.close()
    }

    @Test fun missingTokenNeverSendsARequest() = runTest {
        var requests = 0
        val client = HttpClient(MockEngine { requests++; respond("{}", headers = json) }) { install(ContentNegotiation) { json(ProtocolJson) } }
        val api = CardEventApiClient("http://localhost", { null }, client = client)
        assertEquals("UNAUTHORIZED", assertFailsWith<CardEventApiException> { api.current() }.code)
        assertEquals(0, requests)
        api.close()
    }
}
