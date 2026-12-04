package com.hienthai.fastowin.server.referrals

import com.hienthai.fastowin.protocol.REFERRAL_CLAIM_PATH
import com.hienthai.fastowin.protocol.REFERRAL_PATH
import com.hienthai.fastowin.server.admin.AdminConfiguration
import com.hienthai.fastowin.server.admin.AdminRole
import com.hienthai.fastowin.server.admin.AdminService
import com.hienthai.fastowin.server.admin.CreateAdminRequest
import com.hienthai.fastowin.server.admin.PageRequest
import com.hienthai.fastowin.server.admin.PostgresAdminRepository
import com.hienthai.fastowin.server.admin.AdminFixture
import com.hienthai.fastowin.server.gameModule
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.runBlocking
import org.flywaydb.core.Flyway
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ReferralAdminPostgresTest {
    private val origin = "https://admin.example"

    @Test
    fun `owner edits rewards with version guard and audit, other roles only read`() = runBlocking {
        val url = System.getenv("TEST_DATABASE_URL") ?: return@runBlocking
        val schema = "referral_admin_" + UUID.randomUUID().toString().replace("-", "")
        fun source(url: String) = HikariDataSource(HikariConfig().apply {
            jdbcUrl = url
            username = System.getenv("TEST_DATABASE_USER") ?: "fasttowin"
            password = System.getenv("TEST_DATABASE_PASSWORD") ?: "fasttowin"
            maximumPoolSize = 4
        })
        source(url).use { root ->
            root.connection.use { it.createStatement().use { s -> s.execute("CREATE SCHEMA $schema") } }
            try {
                source(url.substringBefore('?') + "?currentSchema=$schema").use { dataSource ->
                    Flyway.configure().dataSource(dataSource).schemas(schema).locations("classpath:db/migration").load().migrate()
                    val admins = AdminService(PostgresAdminRepository(dataSource), AdminConfiguration(origin, false))
                    admins.bootstrapOwner("owner@example.com", "GoodPassword123!")
                    val ownerLogin = admins.login("owner@example.com", "GoodPassword123!", origin, "127.0.0.1")
                    listOf(AdminRole.OPERATOR, AdminRole.SUPPORT).forEach { role ->
                        admins.createAccount(ownerLogin.token, ownerLogin.response.csrfToken, origin,
                            CreateAdminRequest("${role.name.lowercase()}@example.com", "GoodPassword123!", role, "Thử nghiệm", "grant-$role"))
                    }
                    suspend fun context(email: String) = admins.login(email, "GoodPassword123!", origin, "127.0.0.1")
                        .let { ReferralAdminContext(it.token, it.response.csrfToken, origin) }
                    val owner = context("owner@example.com")
                    val operator = context("operator@example.com")
                    val support = context("support@example.com")
                    val service = ReferralService(PostgresReferralRepository(dataSource), admins)

                    val initial = service.adminSettings(owner)
                    assertEquals(listOf(500, 0, 300, 0, 5), with(initial) { listOf(inviterGold, inviterGems, newPlayerGold, newPlayerGems, monthlyLimit) })
                    assertEquals(initial, service.adminSettings(support))
                    val request = SaveReferralSettingsRequest(true, 800, 2, 400, 1, 3, initial.version, "Tăng quà Tết")
                    assertEquals(403, assertFailsWith<ReferralException> { service.saveAdminSettings(operator, request) }.status)
                    assertEquals(403, assertFailsWith<ReferralException> { service.saveAdminSettings(owner.copy(csrfToken = null), request) }.status)
                    assertEquals(403, assertFailsWith<ReferralException> { service.saveAdminSettings(owner.copy(origin = "https://evil.example"), request) }.status)
                    assertEquals(400, assertFailsWith<ReferralException> { service.saveAdminSettings(owner, request.copy(monthlyLimit = 101)) }.status)
                    assertEquals(400, assertFailsWith<ReferralException> { service.saveAdminSettings(owner, request.copy(inviterGold = -1)) }.status)
                    assertEquals(400, assertFailsWith<ReferralException> { service.saveAdminSettings(owner, request.copy(reason = " ")) }.status)
                    assertEquals(401, assertFailsWith<ReferralException> { service.adminSettings(ReferralAdminContext(null, null, origin)) }.status)

                    val saved = service.saveAdminSettings(owner, request)
                    assertEquals(initial.version + 1, saved.version)
                    assertEquals(listOf(800, 2, 400, 1, 3), with(saved) { listOf(inviterGold, inviterGems, newPlayerGold, newPlayerGems, monthlyLimit) })
                    assertEquals(409, assertFailsWith<ReferralException> { service.saveAdminSettings(owner, request) }.status)
                    val audit = admins.audit(ownerLogin.token, PageRequest()).items.single { it.action == "REFERRAL_SETTINGS_UPDATE" }
                    assertEquals("Tăng quà Tết", audit.reason)
                    assertTrue(audit.afterSummary!!.contains("inviter=800g/2gem"))
                }
            } finally {
                root.connection.use { it.createStatement().use { s -> s.execute("DROP SCHEMA $schema CASCADE") } }
            }
        }
    }

    @Test
    fun `player routes need a session and the admin page asset is served`() = testApplication {
        val fixture = AdminFixture()
        application { gameModule(adminService = fixture.service) }
        assertEquals(HttpStatusCode.Unauthorized, client.get(REFERRAL_PATH).status)
        assertEquals(HttpStatusCode.Unauthorized, client.post(REFERRAL_CLAIM_PATH) {
            contentType(ContentType.Application.Json); setBody("""{"code":"ABCDEF1234"}""")
        }.status)
        // Public preview needs no session; without a database it reports the storage as unavailable.
        assertEquals(HttpStatusCode.ServiceUnavailable, client.get("/api/referrals/invite/KHOA2026AB").status)
        val asset = client.get("/admin/admin-referrals.js")
        assertEquals(HttpStatusCode.OK, asset.status)
        assertTrue(asset.bodyAsText().contains("openReferrals"))
    }
}
