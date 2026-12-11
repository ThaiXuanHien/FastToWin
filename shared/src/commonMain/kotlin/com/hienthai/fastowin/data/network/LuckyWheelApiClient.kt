package com.hienthai.fastowin.data.network

import com.hienthai.fastowin.protocol.LUCKY_WHEEL_PATH
import com.hienthai.fastowin.protocol.LUCKY_WHEEL_SPINS_PATH
import com.hienthai.fastowin.protocol.LUCKY_WHEEL_PURCHASES_PATH
import com.hienthai.fastowin.protocol.LuckyWheelPurchaseRequest
import com.hienthai.fastowin.protocol.LuckyWheelPurchaseResponse
import com.hienthai.fastowin.protocol.LuckyWheelApiError
import com.hienthai.fastowin.protocol.LuckyWheelSpinRequest
import com.hienthai.fastowin.protocol.LuckyWheelSpinResponse
import com.hienthai.fastowin.protocol.LuckyWheelSpinSource
import com.hienthai.fastowin.protocol.LuckyWheelStateResponse
import com.hienthai.fastowin.protocol.ProtocolJson
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException

/** Lucky wheel (issue #189): today's spins and the server-decided spin. */
interface LuckyWheelGateway {
    suspend fun state(): LuckyWheelStateResponse
    suspend fun spin(requestId: String, source: LuckyWheelSpinSource): LuckyWheelSpinResponse
    /** Spends one spin bought with Gems. */
    suspend fun spinBought(requestId: String): LuckyWheelSpinResponse = throw LuckyWheelApiException("UNAVAILABLE")
    /** ADR 0006: spends one mission bonus spin. */
    suspend fun spinBonus(requestId: String): LuckyWheelSpinResponse = throw LuckyWheelApiException("UNAVAILABLE")
    /** Buys [spins] wheel spins with Gems. */
    suspend fun purchase(requestId: String, spins: Int): LuckyWheelPurchaseResponse = throw LuckyWheelApiException("UNAVAILABLE")
    fun close() = Unit
}

class LuckyWheelApiException(val code: String, override val message: String = "") : Exception(message)

class LuckyWheelApiClient(
    serverUrl: String,
    private val accessTokenProvider: suspend (forceRefresh: Boolean) -> String?,
    private val requestConfigurator: AuthRequestConfigurator = NoOpAuthRequestConfigurator,
    client: HttpClient? = null
) : LuckyWheelGateway {
    private val baseUrl = serverUrl.toHttpBaseUrl()
    private val client = client ?: HttpClient {
        install(ContentNegotiation) { json(ProtocolJson) }
        install(HttpTimeout) { connectTimeoutMillis = 10_000; requestTimeoutMillis = 10_000; socketTimeoutMillis = 10_000 }
    }

    override suspend fun state(): LuckyWheelStateResponse = send(LUCKY_WHEEL_PATH, HttpMethod.Get)

    override suspend fun spin(requestId: String, source: LuckyWheelSpinSource): LuckyWheelSpinResponse =
        send(LUCKY_WHEEL_SPINS_PATH, HttpMethod.Post) {
            contentType(ContentType.Application.Json)
            setBody(LuckyWheelSpinRequest(requestId, source))
        }

    override suspend fun spinBought(requestId: String): LuckyWheelSpinResponse =
        send(LUCKY_WHEEL_SPINS_PATH, HttpMethod.Post) {
            contentType(ContentType.Application.Json)
            setBody(LuckyWheelSpinRequest(requestId, LuckyWheelSpinSource.AD, purchased = true))
        }

    override suspend fun spinBonus(requestId: String): LuckyWheelSpinResponse =
        send(LUCKY_WHEEL_SPINS_PATH, HttpMethod.Post) {
            contentType(ContentType.Application.Json)
            setBody(LuckyWheelSpinRequest(requestId, LuckyWheelSpinSource.AD, bonus = true))
        }

    override suspend fun purchase(requestId: String, spins: Int): LuckyWheelPurchaseResponse =
        send(LUCKY_WHEEL_PURCHASES_PATH, HttpMethod.Post) {
            contentType(ContentType.Application.Json)
            setBody(LuckyWheelPurchaseRequest(requestId, spins))
        }

    override fun close() = client.close()

    private suspend fun request(path: String, method: HttpMethod, force: Boolean, configure: HttpRequestBuilder.() -> Unit) =
        client.request(baseUrl + path) {
            this.method = method
            requestConfigurator.configure(this)
            val token = accessTokenProvider(force) ?: throw LuckyWheelApiException("UNAUTHORIZED")
            headers.append(HttpHeaders.Authorization, "Bearer $token")
            headers.append(HttpHeaders.CacheControl, "no-store")
            configure()
        }

    private suspend inline fun <reified T> send(path: String, method: HttpMethod, noinline configure: HttpRequestBuilder.() -> Unit = {}): T {
        val response = try {
            val first = request(path, method, false, configure)
            if (first.status.value == 401) request(path, method, true, configure) else first
        } catch (cancelled: CancellationException) { throw cancelled
        } catch (error: LuckyWheelApiException) { throw error
        } catch (_: Throwable) { throw LuckyWheelApiException("NETWORK_ERROR") }
        if (!response.status.isSuccess()) {
            val error = try { response.body<LuckyWheelApiError>() } catch (cancelled: CancellationException) { throw cancelled } catch (_: Throwable) { null }
            throw LuckyWheelApiException(error?.code ?: "NETWORK_ERROR", error?.message.orEmpty())
        }
        return try { response.body() } catch (cancelled: CancellationException) { throw cancelled } catch (_: Throwable) { throw LuckyWheelApiException("NETWORK_ERROR") }
    }
}
