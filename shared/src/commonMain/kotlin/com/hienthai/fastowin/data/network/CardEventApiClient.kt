package com.hienthai.fastowin.data.network

import com.hienthai.fastowin.protocol.*
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException

/** Player API of the themed card collection event (issue #173). */
interface CardEventGateway {
    suspend fun current(): CardEventCurrentResponse
    suspend fun exchange(eventId: String, requestId: String, consume: List<PlayerCardView>): CardEventExchangeResponse
    suspend fun claim(eventId: String, distinctCards: Int, requestId: String): CardEventClaimResponse
    /** Public, versioned artwork URL (`key` is a card code or `banner`). */
    fun imageUrl(eventId: String, key: String, version: Int): String
    fun close() = Unit
}

class CardEventApiException(val code: String, override val message: String = "") : Exception(message)

class CardEventApiClient(
    serverUrl: String,
    private val accessTokenProvider: suspend (forceRefresh: Boolean) -> String?,
    private val requestConfigurator: AuthRequestConfigurator = NoOpAuthRequestConfigurator,
    client: HttpClient? = null
) : CardEventGateway {
    private val baseUrl = "${serverUrl.toHttpBaseUrl()}/api/card-events"
    private val client = client ?: HttpClient {
        install(ContentNegotiation) { json(ProtocolJson) }
        install(HttpTimeout) { connectTimeoutMillis = 10_000; requestTimeoutMillis = 10_000; socketTimeoutMillis = 10_000 }
    }

    override suspend fun current(): CardEventCurrentResponse = send("/current", HttpMethod.Get)

    override suspend fun exchange(eventId: String, requestId: String, consume: List<PlayerCardView>): CardEventExchangeResponse =
        send("/${eventId.encodeURLPathPart()}/exchange", HttpMethod.Post) {
            contentType(ContentType.Application.Json)
            setBody(CardEventExchangeRequest(requestId, consume))
        }

    override suspend fun claim(eventId: String, distinctCards: Int, requestId: String): CardEventClaimResponse =
        send("/${eventId.encodeURLPathPart()}/milestones/$distinctCards/claim", HttpMethod.Post) {
            contentType(ContentType.Application.Json)
            setBody(CardEventClaimRequest(requestId))
        }

    override fun imageUrl(eventId: String, key: String, version: Int): String =
        "$baseUrl/${eventId.encodeURLPathPart()}/images/${key.encodeURLPathPart()}?v=$version"

    override fun close() = client.close()

    private suspend fun request(path: String, method: HttpMethod, force: Boolean, configure: HttpRequestBuilder.() -> Unit) =
        client.request(baseUrl + path) {
            this.method = method
            requestConfigurator.configure(this)
            val token = accessTokenProvider(force) ?: throw CardEventApiException("UNAUTHORIZED")
            headers.append(HttpHeaders.Authorization, "Bearer $token")
            headers.append(HttpHeaders.CacheControl, "no-store")
            configure()
        }

    private suspend inline fun <reified T> send(path: String, method: HttpMethod, noinline configure: HttpRequestBuilder.() -> Unit = {}): T {
        val first = request(path, method, false, configure)
        val response = if (first.status.value == 401) request(path, method, true, configure) else first
        if (!response.status.isSuccess()) {
            val error = try { response.body<CardEventApiError>() } catch (cancelled: CancellationException) { throw cancelled } catch (_: Throwable) { null }
            throw CardEventApiException(error?.code ?: "NETWORK_ERROR", error?.message.orEmpty())
        }
        return response.body()
    }
}
