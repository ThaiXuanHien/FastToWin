package com.hienthai.fastowin.data.network

import com.hienthai.fastowin.protocol.AvatarFrameCatalog
import com.hienthai.fastowin.protocol.ProtocolJson
import com.hienthai.fastowin.protocol.TitleCatalog
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json

/** Server-managed cosmetic catalogs: avatar frames and titles. */
internal class CosmeticCatalogApiClient(serverUrl: String) {
    private val baseUrl = serverUrl.toHttpBaseUrl()
    private val client = HttpClient {
        install(ContentNegotiation) { json(ProtocolJson) }
        install(HttpTimeout) { requestTimeoutMillis = 10_000 }
    }

    suspend fun loadFrames(): AvatarFrameCatalog? {
        val response = client.get("$baseUrl/api/avatar-frames")
        return if (response.status.isSuccess()) response.body<AvatarFrameCatalog>() else null
    }

    /** Null when the server is older than the title catalog (404) or unavailable. */
    suspend fun loadTitles(): TitleCatalog? {
        val response = client.get("$baseUrl/api/titles")
        return if (response.status.isSuccess()) response.body<TitleCatalog>() else null
    }

    fun close() = client.close()
}
