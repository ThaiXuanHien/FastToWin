package com.hienthai.fastowin.server.admin

import com.hienthai.fastowin.server.*
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.test.runTest
import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Assumptions.assumeTrue
import java.util.UUID
import kotlin.test.*

/** Owner-only deletion of a player account from the admin console, through the in-app erasure path. */
class PostgresAdminPlayerDeletionTest {
    @Test fun `only an owner with csrf and the typed player code deletes an active registered account`() = runTest {
        database { source ->
            val auth = AuthenticationService(PostgresAuthRepository(source), PasswordHasher(1_000))
            val service = service(source).apply { accountEraser = auth::deleteAccountById }
            service.bootstrapOwner("owner@example.com", PASSWORD); val owner = login(service)
            service.createAccount(owner.token, owner.response.csrfToken, ORIGIN, CreateAdminRequest("operator@example.com", PASSWORD, AdminRole.OPERATOR, "Ops", "operator"))
            val operator = login(service, "operator@example.com")
            val id = assertIs<AuthResult.Success>(auth.register("doomed@example.com", PASSWORD, "Doomed", "test")).session.userId
            val keep = assertIs<AuthResult.Success>(auth.register("keep@example.com", PASSWORD, "Keep", "test")).session.userId
            val code = service.user(owner.token, id).playerCode
            val request = DeletePlayerRequest(code.lowercase(), "Owner asked to remove this account", "delete-1")

            assertEquals(403, assertFailsWith<AdminException> { service.deletePlayer(operator.token, operator.response.csrfToken, ORIGIN, id, request) }.status)
            assertEquals(403, assertFailsWith<AdminException> { service.deletePlayer(owner.token, "0".repeat(64), ORIGIN, id, request) }.status)
            assertEquals(403, assertFailsWith<AdminException> { service.deletePlayer(owner.token, owner.response.csrfToken, "https://evil.example", id, request) }.status)
            assertEquals(404, assertFailsWith<AdminException> { service.deletePlayer(owner.token, owner.response.csrfToken, ORIGIN, UUID.randomUUID().toString(), request) }.status)
            // The typed code must belong to this row: another player's code is refused.
            val wrong = request.copy(playerCode = service.user(owner.token, keep).playerCode)
            assertEquals(400, assertFailsWith<AdminException> { service.deletePlayer(owner.token, owner.response.csrfToken, ORIGIN, id, wrong) }.status)
            assertEquals(1L, count(source, "SELECT count(*) FROM users WHERE id='$id'"))

            val result = service.deletePlayer(owner.token, owner.response.csrfToken, ORIGIN, id, request)
            assertTrue(result.deleted); assertEquals(code, result.playerCode)
            assertEquals(0L, count(source, "SELECT count(*) FROM users WHERE id='$id'"))
            assertEquals(0L, count(source, "SELECT count(*) FROM profiles WHERE user_id='$id'"))
            assertEquals(0L, count(source, "SELECT count(*) FROM analytics_subject_links WHERE user_id='$id'"))
            assertEquals(1L, count(source, "SELECT count(*) FROM users WHERE id='$keep'"))
            assertEquals(404, assertFailsWith<AdminException> { service.user(owner.token, id) }.status)
            assertEquals(1, service.audit(owner.token, PageRequest(pageSize = 100)).items.count { it.action == "PLAYER_DELETE" })
            // Deleted accounts cannot be deleted twice.
            assertEquals(404, assertFailsWith<AdminException> { service.deletePlayer(owner.token, owner.response.csrfToken, ORIGIN, id, request.copy(requestId = "delete-2")) }.status)
        }
    }

    @Test fun `owner deletes an active guest account but runtimes without an account store refuse`() = runTest {
        database { source ->
            val service = service(source); service.bootstrapOwner("owner@example.com", PASSWORD); val owner = login(service)
            val guest = UUID.randomUUID()
            sql(source, "INSERT INTO users(id,account_type,status,created_at,updated_at) VALUES ('$guest','GUEST','ACTIVE',now(),now())")
            sql(source, "INSERT INTO profiles(user_id,display_name,player_code,created_at,updated_at) VALUES ('$guest','Guest','GUESTCODE1',now(),now())")
            val request = DeletePlayerRequest("GUESTCODE1", "cleanup", "delete-guest")
            assertEquals(503, assertFailsWith<AdminException> { service.deletePlayer(owner.token, owner.response.csrfToken, ORIGIN, guest.toString(), request) }.status)
            val auth = AuthenticationService(PostgresAuthRepository(source), PasswordHasher(1_000))
            service.accountEraser = auth::deleteAccountById
            // The typed code still has to match the guest row.
            assertEquals(400, assertFailsWith<AdminException> { service.deletePlayer(owner.token, owner.response.csrfToken, ORIGIN, guest.toString(), request.copy(playerCode = "OTHERCODE")) }.status)
            assertEquals(1L, count(source, "SELECT count(*) FROM users WHERE id='$guest'"))
            val result = service.deletePlayer(owner.token, owner.response.csrfToken, ORIGIN, guest.toString(), request)
            assertTrue(result.deleted); assertEquals("GUESTCODE1", result.playerCode)
            assertEquals(0L, count(source, "SELECT count(*) FROM users WHERE id='$guest'"))
            assertEquals(0L, count(source, "SELECT count(*) FROM profiles WHERE user_id='$guest'"))
            assertEquals(1, service.audit(owner.token, PageRequest(pageSize = 100)).items.count { it.action == "PLAYER_DELETE" })
            // A real guest (session, stats) is erased the same way; the in-app path still refuses guests.
            val played = PostgresGuestIdentityRepository(source).resolveGuest("Played guest", null, 1_000).playerId
            assertFalse(PostgresAuthRepository(source).deleteAccount(UUID.fromString(played)))
            val playedCode = service.user(owner.token, played).playerCode
            assertTrue(service.deletePlayer(owner.token, owner.response.csrfToken, ORIGIN, played, DeletePlayerRequest(playedCode, "cleanup", "delete-played")).deleted)
            assertEquals(0L, count(source, "SELECT count(*) FROM users WHERE id='$played'"))
            assertEquals(0L, count(source, "SELECT count(*) FROM sessions WHERE user_id='$played'"))
        }
    }

    private fun sql(source: HikariDataSource, query: String) { source.connection.use { it.createStatement().use { s -> s.execute(query) } } }
    private fun count(source: HikariDataSource, query: String) = source.connection.use { it.createStatement().use { s -> s.executeQuery(query).use { r -> r.next(); r.getLong(1) } } }
    private suspend fun database(block: suspend (HikariDataSource) -> Unit) {
        val url = System.getenv("TEST_DATABASE_URL")
        assumeTrue(!url.isNullOrBlank(), "TEST_DATABASE_URL absent: PostgreSQL coverage skipped")
        val schema = "admin_delete_${UUID.randomUUID().toString().replace("-", "")}"
        fun config() = HikariConfig().apply {
            jdbcUrl = url; username = System.getenv("TEST_DATABASE_USER") ?: "fasttowin"
            password = System.getenv("TEST_DATABASE_PASSWORD") ?: "fasttowin"; maximumPoolSize = 4
        }
        HikariDataSource(config()).use { setup ->
            setup.connection.use { it.createStatement().use { statement -> statement.execute("CREATE SCHEMA $schema") } }
            try {
                HikariDataSource(config().apply { this.schema = schema }).use { source ->
                    Flyway.configure().dataSource(source).schemas(schema).defaultSchema(schema).locations("classpath:db/migration").load().migrate()
                    block(source)
                }
            } finally { setup.connection.use { it.createStatement().use { statement -> statement.execute("DROP SCHEMA $schema CASCADE") } } }
        }
    }
    private fun service(source: HikariDataSource) = AdminService(PostgresAdminRepository(source), AdminConfiguration(ORIGIN, false), PasswordHasher(1_000))
    private suspend fun login(service: AdminService, email: String = "owner@example.com") = service.login(email, PASSWORD, ORIGIN, "127.0.0.1")
    private companion object {
        const val ORIGIN = "http://localhost:8080"
        const val PASSWORD = "GoodPassword123!"
    }
}
