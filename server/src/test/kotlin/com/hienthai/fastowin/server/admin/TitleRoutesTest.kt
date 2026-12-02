package com.hienthai.fastowin.server.admin

import com.hienthai.fastowin.protocol.ProtocolJson
import com.hienthai.fastowin.protocol.TITLE_CATALOG
import com.hienthai.fastowin.protocol.TitleCatalog
import com.hienthai.fastowin.server.gameModule
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TitleRoutesTest {
    @Test
    fun `owner creates and renames a public title with audit, other roles cannot`() = testApplication {
        val fixture = AdminFixture()
        val owner = runBlocking {
            fixture.owner()
            fixture.login().also { login ->
                fixture.service.createAccount(login.token, login.response.csrfToken, fixture.configuration.origin,
                    CreateAdminRequest("operator@example.com", "GoodPassword123!", AdminRole.OPERATOR, "Access", "op"))
            }
        }
        val operator = runBlocking { fixture.login("operator@example.com") }
        application { gameModule(adminService = fixture.service) }
        val admin = "/admin/api/titles"
        val title = "$admin/title_noel_2026"
        val body = """{"nameVi":"Ông Già Noel","nameEn":"Santa","version":null,"reason":"Private reason"}"""
        suspend fun save(request: String, login: AdminLogin = owner, csrf: Boolean = true, path: String = title,
                         origin: String = fixture.configuration.origin) = client.put(path) {
            contentType(ContentType.Application.Json)
            header(HttpHeaders.Origin, origin)
            header(HttpHeaders.Cookie, "$ADMIN_COOKIE=${login.token}")
            if (csrf) header(ADMIN_CSRF_HEADER, login.response.csrfToken)
            setBody(request)
        }
        fun catalog() = runBlocking { ProtocolJson.decodeFromString<TitleCatalog>(client.get("/api/titles").bodyAsText()) }

        val initial = catalog()
        assertTrue(initial.titles.all { it.builtIn })
        assertTrue(initial.titles.map { it.id }.containsAll(TITLE_CATALOG.map { it.id } + "title_rookie"))
        assertEquals("Godspeed", initial.titles.single { it.id == "title_godspeed" }.nameEn)

        assertEquals(HttpStatusCode.Unauthorized, client.get(admin).status)
        assertEquals(HttpStatusCode.Forbidden, client.get(admin) {
            header(HttpHeaders.Cookie, "$ADMIN_COOKIE=${operator.token}")
        }.status)
        assertEquals(HttpStatusCode.Forbidden, save(body, operator).status)
        assertEquals(HttpStatusCode.Forbidden, save(body, csrf = false).status)
        assertEquals(HttpStatusCode.Forbidden, save(body, origin = "https://evil.example").status)
        // Built-in titles stay read-only; ids and names are validated.
        assertEquals(HttpStatusCode.BadRequest, save(body, path = "$admin/title_rookie").status)
        assertEquals(HttpStatusCode.BadRequest, save(body, path = "$admin/frame_noel").status)
        assertEquals(HttpStatusCode.BadRequest, save(body, path = "$admin/title_Noel").status)
        assertEquals(HttpStatusCode.BadRequest, save(body.replace("Santa", "S".repeat(25))).status)
        assertEquals(HttpStatusCode.BadRequest, save(body.replace("Private reason", " ")).status)

        assertEquals(HttpStatusCode.OK, save(body).status)
        assertEquals(HttpStatusCode.Conflict, save(body).status)
        val created = client.get("/api/titles")
        assertEquals("no-store", created.headers[HttpHeaders.CacheControl])
        assertFalse(created.bodyAsText().contains("Private reason"))
        val noel = catalog().titles.single { it.id == "title_noel_2026" }
        assertEquals("Ông Già Noel", noel.nameVi)
        assertFalse(noel.builtIn)

        assertEquals(HttpStatusCode.OK, save("""{"nameVi":"Tuần Lộc","nameEn":"Reindeer","version":1,"reason":"Rename"}""").status)
        assertEquals(HttpStatusCode.Conflict, save("""{"nameVi":"Cũ","nameEn":"Stale","version":1,"reason":"Stale"}""").status)
        assertEquals("Reindeer", catalog().titles.single { it.id == "title_noel_2026" }.nameEn)
        val listed = client.get(admin) { header(HttpHeaders.Cookie, "$ADMIN_COOKIE=${owner.token}") }.bodyAsText()
        assertTrue(listed.contains("\"version\":2"))
        val audit = runBlocking { fixture.service.audit(owner.token, PageRequest()) }.items.filter { it.action.startsWith("TITLE_") }
        // Entries written in the same millisecond have no defined order, so compare by action.
        assertEquals(setOf("TITLE_UPDATE", "TITLE_CREATE"), audit.map { it.action }.toSet())
        assertEquals(2, audit.size)
        assertEquals("Rename", audit.single { it.action == "TITLE_UPDATE" }.reason)
        assertEquals("Private reason", audit.single { it.action == "TITLE_CREATE" }.reason)
    }

    @Test
    fun `admin title page asset is served`() = testApplication {
        val fixture = AdminFixture()
        application { gameModule(adminService = fixture.service) }
        val asset = client.get("/admin/admin-titles.js")
        assertEquals(HttpStatusCode.OK, asset.status)
        assertTrue(asset.bodyAsText().contains("export function openTitles"))
    }
}
