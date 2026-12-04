package com.hienthai.fastowin.data.network

import com.hienthai.fastowin.protocol.ProtocolJson
import com.hienthai.fastowin.protocol.REFERRAL_CLAIM_PATH
import com.hienthai.fastowin.protocol.REFERRAL_PATH
import com.hienthai.fastowin.protocol.ReferralApiError
import com.hienthai.fastowin.protocol.ReferralClaimRequest
import com.hienthai.fastowin.protocol.ReferralClaimResponse
import com.hienthai.fastowin.protocol.ReferralSummary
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

/** Friend invites with rewards (issue #187). */
interface ReferralGateway {
    suspend fun summary(): ReferralSummary
    suspend fun claim(code: String): ReferralClaimResponse
    fun close() = Unit
}

class ReferralApiException(val code: String, override val message: String = "") : Exception(message)

class ReferralApiClient(
    serverUrl: String,
    private val accessTokenProvider: suspend (forceRefresh: Boolean) -> String?,
    private val requestConfigurator: AuthRequestConfigurator = NoOpAuthRequestConfigurator,
    client: HttpClient? = null
) : ReferralGateway {
    private val baseUrl = serverUrl.toHttpBaseUrl()
    private val client = client ?: HttpClient {
        install(ContentNegotiation) { json(ProtocolJson) }
        install(HttpTimeout) { connectTimeoutMillis = 10_000; requestTimeoutMillis = 10_000; socketTimeoutMillis = 10_000 }
    }

    override suspend fun summary(): ReferralSummary = send(REFERRAL_PATH, HttpMethod.Get)

    override suspend fun claim(code: String): ReferralClaimResponse = send(REFERRAL_CLAIM_PATH, HttpMethod.Post) {
        contentType(ContentType.Application.Json)
        setBody(ReferralClaimRequest(code))
    }

    override fun close() = client.close()

    private suspend fun request(path: String, method: HttpMethod, force: Boolean, configure: HttpRequestBuilder.() -> Unit) =
        client.request(baseUrl + path) {
            this.method = method
            requestConfigurator.configure(this)
            val token = accessTokenProvider(force) ?: throw ReferralApiException("UNAUTHORIZED")
            headers.append(HttpHeaders.Authorization, "Bearer $token")
            headers.append(HttpHeaders.CacheControl, "no-store")
            configure()
        }

    private suspend inline fun <reified T> send(path: String, method: HttpMethod, noinline configure: HttpRequestBuilder.() -> Unit = {}): T {
        val first = request(path, method, false, configure)
        val response = if (first.status.value == 401) request(path, method, true, configure) else first
        if (!response.status.isSuccess()) {
            val error = try { response.body<ReferralApiError>() } catch (cancelled: CancellationException) { throw cancelled } catch (_: Throwable) { null }
            throw ReferralApiException(error?.code ?: "NETWORK_ERROR", error?.message.orEmpty())
        }
        return response.body()
    }
}
