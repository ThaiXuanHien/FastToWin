package com.hienthai.fastowin.data.network

import com.hienthai.fastowin.protocol.*
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.*
import io.ktor.client.statement.HttpResponse
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException

/** ADR 0004: clan perks and the daily chest. Every number and every reward is decided by the server. */
interface ClanPerksGateway {
    suspend fun perks(): ClanPerksResponse
    suspend fun claimChest(): ClanChestClaimResponse
    fun close() = Unit
}

class ClanPerksApiException(val code: String) : Exception(code)

class ClanPerksApiClient(
    serverUrl: String,
    private val accessTokenProvider: suspend (forceRefresh: Boolean) -> String?,
    private val requestConfigurator: AuthRequestConfigurator = NoOpAuthRequestConfigurator,
    client: HttpClient? = null
) : ClanPerksGateway {
    private val baseUrl = "${serverUrl.toHttpBaseUrl()}/api/clans/me"
    private val client = client ?: HttpClient {
        install(ContentNegotiation) { json(ProtocolJson) }
        install(HttpTimeout) { connectTimeoutMillis = 10_000; requestTimeoutMillis = 10_000; socketTimeoutMillis = 10_000 }
    }

    override suspend fun perks(): ClanPerksResponse = call { force ->
        client.get("$baseUrl/perks") { authorize(force) }
    }

    override suspend fun claimChest(): ClanChestClaimResponse = call { force ->
        client.post("$baseUrl/chest/claim") { authorize(force) }
    }

    override fun close() = client.close()

    private suspend fun HttpRequestBuilder.authorize(force: Boolean) {
        requestConfigurator.configure(this)
        val token = accessTokenProvider(force) ?: throw ClanPerksApiException("UNAUTHORIZED")
        headers.append(HttpHeaders.Authorization, "Bearer $token")
        headers.append(HttpHeaders.CacheControl, "no-store")
    }

    private suspend inline fun <reified T> call(send: (force: Boolean) -> HttpResponse): T {
        val first = send(false)
        val response = if (first.status.value == 401) send(true) else first
        if (!response.status.isSuccess()) {
            val error = try { response.body<ClanPerksApiError>() }
            catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { null }
            val code = when (response.status.value) {
                401 -> "UNAUTHORIZED"
                503 -> error?.code?.takeIf { it == "MAINTENANCE" } ?: "STORAGE_UNAVAILABLE"
                else -> error?.code ?: "NETWORK_ERROR"
            }
            throw ClanPerksApiException(code)
        }
        return response.body()
    }
}
