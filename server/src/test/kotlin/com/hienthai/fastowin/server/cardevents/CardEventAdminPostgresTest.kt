package com.hienthai.fastowin.server.cardevents

import com.hienthai.fastowin.protocol.CardEventClaimRequest
import com.hienthai.fastowin.protocol.CardEventDefinition
import com.hienthai.fastowin.protocol.CardEventExchangeRequest
import com.hienthai.fastowin.protocol.CardEventMilestone
import com.hienthai.fastowin.protocol.CardEventPhase
import com.hienthai.fastowin.protocol.CardEventState
import com.hienthai.fastowin.server.PostgresGuestIdentityRepository
import com.hienthai.fastowin.server.admin.AdminConfiguration
import com.hienthai.fastowin.server.admin.AdminException
import com.hienthai.fastowin.server.admin.AdminRole
import com.hienthai.fastowin.server.admin.AdminService
import com.hienthai.fastowin.server.admin.CreateAdminRequest
import com.hienthai.fastowin.server.admin.PostgresAdminRepository
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import com.hienthai.fastowin.protocol.ProtocolJson
import com.hienthai.fastowin.server.gameModule
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.flywaydb.core.Flyway
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.util.Base64
import java.util.UUID
import javax.imageio.ImageIO
import javax.sql.DataSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CardEventAdminPostgresTest {
    private val origin = "https://admin.example"
    private var now = Instant.parse("2026-12-10T05:00:00Z").toEpochMilli()
    private val day = 86_400_000L
    private val noelStart = Instant.parse("2026-12-19T17:00:00Z").toEpochMilli()

    /** Approved Noel set with milestone rewards that exist in a fresh database. */
    private fun definition(start: Long = noelStart, end: Long = start + 15 * day, claimEnd: Long = end + 3 * day): CardEventDefinition =
        noelDefinition(start, end, claimEnd).copy(milestones = listOf(
            CardEventMilestone(3, gems = 2),
            CardEventMilestone(6, gold = 500, xp = 100),
            CardEventMilestone(8, frameId = "frame_gold", titleId = "title_master")
        ))

    private fun png(width: Int, height: Int = width): String {
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
        val out = ByteArrayOutputStream(); ImageIO.write(image, "png", out)
        return Base64.getEncoder().encodeToString(out.toByteArray())
    }

    private lateinit var adminService: AdminService

    private class Admins(val owner: CardEventAdminContext, val operator: CardEventAdminContext, val support: CardEventAdminContext)

    private fun withDatabase(block: suspend (DataSource, suspend () -> Admins, CardEventAdminService) -> Unit) = runBlocking {
        val url = System.getenv("TEST_DATABASE_URL") ?: return@runBlocking
        val schema = "card_admin_" + UUID.randomUUID().toString().replace("-", "")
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
                    val admins = AdminService(PostgresAdminRepository(dataSource), AdminConfiguration(origin, false), nowMillis = { now })
                    adminService = admins
                    admins.bootstrapOwner("owner@example.com", "GoodPassword123!")
                    val owner = admins.login("owner@example.com", "GoodPassword123!", origin, "127.0.0.1")
                    fun context(login: com.hienthai.fastowin.server.admin.AdminLogin) = CardEventAdminContext(login.token, login.response.csrfToken, origin)
                    listOf(AdminRole.OPERATOR, AdminRole.SUPPORT).forEach { role ->
                        admins.createAccount(owner.token, owner.response.csrfToken, origin,
                            CreateAdminRequest("${role.name.lowercase()}@example.com", "GoodPassword123!", role, "Thử nghiệm", "grant-$role"))
                    }
                    // Sessions last eight hours, so tests that move the clock sign in again.
                    suspend fun signIn(email: String) = context(admins.login(email, "GoodPassword123!", origin, "127.0.0.1"))
                    val contexts: suspend () -> Admins = {
                        Admins(signIn("owner@example.com"), signIn("operator@example.com"), signIn("support@example.com"))
                    }
                    block(dataSource, contexts, CardEventAdminService(PostgresCardEventRepository(dataSource), admins) { now })
                }
            } finally {
                root.connection.use { it.createStatement().use { s -> s.execute("DROP SCHEMA $schema CASCADE") } }
            }
        }
    }

    private suspend fun CardEventAdminService.uploadAll(context: CardEventAdminContext, view: CardEventAdminView): CardEventAdminView {
        var current = view
        current.definition.cards.forEach { card ->
            current = uploadImage(context, current.id, card.code, CardEventImageRequest(current.version, "Ảnh thẻ", png(512)))
        }
        return uploadImage(context, current.id, CARD_EVENT_BANNER, CardEventImageRequest(current.version, "Banner", png(1080, 540)))
    }

    private fun DataSource.count(sql: String, vararg args: Any): Int = connection.use { c ->
        c.prepareStatement(sql).use { s -> args.forEachIndexed { i, v -> s.setObject(i + 1, v) }; s.executeQuery().use { it.next(); it.getInt(1) } }
    }

    @Test
    fun `draft artwork preview publish and player visibility`() = withDatabase { dataSource, login, service ->
        var admins = login()
        val forbidden = assertFailsWith<AdminException> { service.list(admins.support) }
        assertEquals(403, forbidden.status)
        val rewards = service.rewards(admins.operator)
        assertTrue(rewards.frames.any { it.id == "frame_gold" })
        assertTrue(rewards.titles.any { it.id == "title_master" })
        assertEquals(403, assertFailsWith<AdminException> { service.rewards(admins.support) }.status)
        assertFailsWith<AdminException> { service.create(admins.owner.copy(csrfToken = null), CardEventDraftRequest(0, "Noel", definition())) }

        val draft = service.create(admins.operator, CardEventDraftRequest(0, "Noel 2026", definition()))
        assertEquals(CardEventState.DRAFT, draft.state)
        assertEquals(CardEventEditScope.FULL, draft.editScope)
        assertEquals(1, draft.version)

        val invalid = assertFailsWith<AdminException> {
            service.create(admins.owner, CardEventDraftRequest(0, "Sai", definition().copy(cards = definition().cards.take(3))))
        }
        assertEquals("CARD_EVENT_INVALID", invalid.code)

        val notReady = service.preview(admins.operator, draft.id)
        assertTrue(notReady.problems.any { it.startsWith("Thiếu ảnh thẻ") })
        assertTrue("Thiếu ảnh banner." in notReady.problems)
        assertEquals(100.0, notReady.dropPercent.values.sum(), 0.1)

        val wrongSize = assertFailsWith<AdminException> {
            service.uploadImage(admins.operator, draft.id, "common_1", CardEventImageRequest(1, "Ảnh", png(300, 200)))
        }
        assertEquals("CARD_EVENT_IMAGE_INVALID", wrongSize.code)
        assertEquals(404, assertFailsWith<AdminException> {
            service.uploadImage(admins.operator, draft.id, "unknown", CardEventImageRequest(1, "Ảnh", png(512)))
        }.status)
        assertEquals("STALE_VERSION", assertFailsWith<AdminException> {
            service.uploadImage(admins.operator, draft.id, "common_1", CardEventImageRequest(7, "Ảnh", png(512)))
        }.code)

        val illustrated = service.uploadAll(admins.operator, draft)
        assertEquals(10, illustrated.version)
        assertEquals(9, illustrated.images.size)
        assertEquals(illustrated.images["common_1"], illustrated.definition.cards.first().imageVersion)
        assertEquals(illustrated.images[CARD_EVENT_BANNER], illustrated.definition.bannerVersion)
        assertEquals(emptyList(), service.preview(admins.owner, draft.id).problems)
        assertNotNull(service.image(admins.operator, draft.id, CARD_EVENT_BANNER))

        // Replacing an image bumps its cache version.
        val replaced = service.uploadImage(admins.owner, draft.id, "common_1", CardEventImageRequest(illustrated.version, "Vẽ lại", png(512)))
        assertTrue(replaced.images.getValue("common_1") > illustrated.images.getValue("common_1"))

        assertEquals(403, assertFailsWith<AdminException> {
            service.publish(admins.operator, draft.id, CardEventMutationRequest(replaced.version, "Phát hành"))
        }.status)
        val published = service.publish(admins.owner, draft.id, CardEventMutationRequest(replaced.version, "Phát hành Noel"))
        assertEquals(CardEventState.SCHEDULED, published.state)
        assertEquals(CardEventPhase.UPCOMING, published.phase)
        assertNotNull(published.publishedAtEpochMillis)

        val player = PostgresGuestIdentityRepository(dataSource).resolveGuest("Card admin ${UUID.randomUUID().toString().take(6)}", null, now).playerId
        val visible = CardEventService(PostgresCardEventRepository(dataSource)) { now }.current(player).event!!
        assertEquals(published.id, visible.eventId)
        assertEquals(published.definition, visible.definition)

        // Another event in the same window is refused with a clear reason; afterwards it fits.
        val rival = service.create(admins.owner, CardEventDraftRequest(0, "Tết", definition(noelStart + 10 * day).copy(nameVi = "Tết 2027")))
        val rivalReady = service.uploadAll(admins.owner, rival)
        assertTrue(service.preview(admins.owner, rival.id).overlaps.any { it.id == published.id })
        val overlap = assertFailsWith<AdminException> {
            service.publish(admins.owner, rival.id, CardEventMutationRequest(rivalReady.version, "Tết"))
        }
        assertEquals("CARD_EVENT_NOT_READY", overlap.code)
        assertTrue("Trùng thời gian" in overlap.message)
        val moved = service.update(admins.owner, rival.id, CardEventDraftRequest(rivalReady.version, "Dời lịch", definition(noelStart + 20 * day)))
        assertEquals(9, moved.images.size)
        assertEquals(CardEventState.SCHEDULED, service.publish(admins.owner, rival.id, CardEventMutationRequest(moved.version, "Tết")).state)

        assertEquals(9, dataSource.count("SELECT count(*) FROM admin_audit WHERE action='CARD_EVENT_IMAGE' AND target_id=?", UUID.fromString(rival.id)))
        assertEquals(1, dataSource.count("SELECT count(*) FROM admin_audit WHERE action='CARD_EVENT_PUBLISH' AND target_id=?", UUID.fromString(draft.id)))
    }

    @Test
    fun `running events only accept safe edits and can be cloned cancelled and measured`() = withDatabase { dataSource, login, service ->
        var admins = login()
        val draft = service.create(admins.owner, CardEventDraftRequest(0, "Noel", definition()))
        val published = service.publish(admins.owner, draft.id, CardEventMutationRequest(service.uploadAll(admins.owner, draft).version, "Noel"))

        // Before the start everything is editable, but it must stay publishable.
        val milestones = published.definition.milestones.map { if (it.distinctCards == 3) it.copy(gems = 3) else it }
        val upcoming = service.update(admins.owner, draft.id, CardEventDraftRequest(published.version, "Tăng gem", published.definition.copy(milestones = milestones)))
        assertEquals(3, upcoming.definition.milestones.first { it.distinctCards == 3 }.gems)
        val missingFrame = assertFailsWith<AdminException> {
            service.update(admins.owner, draft.id, CardEventDraftRequest(upcoming.version, "Khung mới",
                upcoming.definition.copy(milestones = milestones.map { if (it.distinctCards == 8) it.copy(frameId = "frame_noel_2099") else it })))
        }
        assertEquals("CARD_EVENT_NOT_READY", missingFrame.code)

        now = noelStart + day
        admins = login()
        val running = service.detail(admins.operator, draft.id)
        assertEquals(CardEventPhase.ACTIVE, running.phase)
        assertEquals(CardEventEditScope.SAFE, running.editScope)
        val renamed = running.definition.copy(
            nameVi = "Noel rực rỡ", descriptionEn = "Collect them all", themeVi = "Giáng sinh", themeEn = "Xmas",
            cards = running.definition.cards.map { if (it.code == "legend") it.copy(nameVi = "Tia Chớp Noel") else it },
            claimEndsAtEpochMillis = running.definition.claimEndsAtEpochMillis + day
        )
        val safe = service.update(admins.operator, draft.id, CardEventDraftRequest(running.version, "Đổi tên, thêm 1 ngày nhận quà", renamed))
        assertEquals("Noel rực rỡ", safe.definition.nameVi)
        assertEquals("Giáng sinh" to "Xmas", safe.definition.themeVi to safe.definition.themeEn)
        assertEquals(running.definition.claimEndsAtEpochMillis + day, safe.definition.claimEndsAtEpochMillis)
        for (change in listOf(
            safe.definition.copy(cards = safe.definition.cards.map { it.copy(weight = it.weight + 1) }),
            safe.definition.copy(milestones = safe.definition.milestones.drop(1)),
            safe.definition.copy(startsAtEpochMillis = safe.definition.startsAtEpochMillis + 1),
            safe.definition.copy(endsAtEpochMillis = safe.definition.endsAtEpochMillis - day)
        )) {
            assertEquals("CARD_EVENT_LOCKED", assertFailsWith<AdminException> {
                service.update(admins.owner, draft.id, CardEventDraftRequest(safe.version, "Đổi luật", change))
            }.code)
        }
        assertEquals("STALE_VERSION", assertFailsWith<AdminException> {
            service.update(admins.owner, draft.id, CardEventDraftRequest(running.version, "Cũ", renamed))
        }.code)
        // Artwork stays replaceable while the event runs.
        val reillustrated = service.uploadImage(admins.operator, draft.id, CARD_EVENT_BANNER, CardEventImageRequest(safe.version, "Banner mới", png(1080, 540)))

        // Player activity feeds the statistics.
        val events = CardEventService(PostgresCardEventRepository(dataSource)) { now }
        val players = (1..3).map { PostgresGuestIdentityRepository(dataSource).resolveGuest("Stats $it ${UUID.randomUUID().toString().take(6)}", null, now).playerId }
        dataSource.connection.use { c ->
            val owned = listOf(
                mapOf("common_1" to 4, "common_2" to 1, "common_3" to 1),
                mapOf("common_1" to 1),
                emptyMap()
            )
            players.zip(owned).forEach { (player, cards) ->
                cards.forEach { (code, quantity) ->
                    c.prepareStatement("INSERT INTO card_event_player_cards(event_id,user_id,card_code,quantity) VALUES (?,?,?,?)").use { s ->
                        s.setObject(1, UUID.fromString(draft.id)); s.setObject(2, UUID.fromString(player)); s.setString(3, code); s.setInt(4, quantity); s.executeUpdate()
                    }
                    c.prepareStatement("INSERT INTO card_event_grants(id,event_id,user_id,source_type,source_id,card_code,quantity,created_at) VALUES (?,?,?,'MATCH',?,?,1,now())").use { s ->
                        s.setObject(1, UUID.randomUUID()); s.setObject(2, UUID.fromString(draft.id)); s.setObject(3, UUID.fromString(player))
                        s.setString(4, UUID.randomUUID().toString()); s.setString(5, code); s.executeUpdate()
                    }
                }
            }
        }
        events.claim(players[0], draft.id, 3, CardEventClaimRequest("claim-3"))
        events.exchange(players[0], draft.id, CardEventExchangeRequest("swap-1"))
        val stats = service.stats(admins.operator, draft.id)
        assertEquals(2, stats.participants)
        assertEquals(listOf(CardEventCount(1, 1), CardEventCount(4, 1)), stats.distinctCards)
        assertEquals(1, stats.milestoneClaims.first { it.key == 3 }.players)
        assertEquals(0, stats.milestoneClaims.first { it.key == 8 }.players)
        assertEquals(1, stats.exchanges)
        assertEquals(2, stats.cards.first { it.code == "common_1" }.owners)

        // Cloning copies definition and artwork into a private draft.
        val clone = service.clone(admins.operator, draft.id, CardEventMutationRequest(reillustrated.version, "Mẫu cho năm sau"))
        assertEquals(CardEventState.DRAFT, clone.state)
        assertEquals(reillustrated.images, clone.images)
        assertEquals(reillustrated.definition, clone.definition)

        assertEquals(403, assertFailsWith<AdminException> {
            service.cancel(admins.operator, draft.id, CardEventMutationRequest(reillustrated.version, "Hủy"))
        }.status)
        val cancelled = service.cancel(admins.owner, draft.id, CardEventMutationRequest(reillustrated.version, "Sự cố"))
        assertEquals(CardEventState.CANCELLED, cancelled.state)
        assertEquals(CardEventEditScope.NONE, cancelled.editScope)
        assertNull(events.current(players[0]).event)
        assertEquals("CARD_EVENT_LOCKED", assertFailsWith<AdminException> {
            service.update(admins.owner, draft.id, CardEventDraftRequest(cancelled.version, "Sửa", cancelled.definition))
        }.code)

        // Removing a card from a draft drops its artwork.
        val trimmed = service.update(admins.owner, clone.id, CardEventDraftRequest(clone.version, "Bớt thẻ",
            clone.definition.copy(cards = clone.definition.cards.filter { it.code != "common_5" },
                milestones = clone.definition.milestones.map { if (it.distinctCards == 8) it.copy(distinctCards = 7) else it })))
        assertNull(trimmed.images["common_5"])
        assertEquals(8, trimmed.images.size)
        assertEquals(listOf(CardEventState.DRAFT, CardEventState.CANCELLED), service.list(admins.operator).items.map { it.state }.sorted())
        assertTrue(dataSource.count("SELECT count(*) FROM admin_audit WHERE action LIKE 'CARD_EVENT_%'") >= 15)
    }

    @Test
    fun `HTTP routes require origin and CSRF and serve private artwork`() = withDatabase { _, login, service ->
        val admins = login()
        testApplication {
            application { gameModule(adminService = adminService, cardEventAdminService = service, giftDeliveryEnabled = false) }
            val cookie = "fasttowin_admin=${admins.operator.token}"
            val body = ProtocolJson.encodeToString(CardEventDraftRequest(0, "Noel", definition()))
            val noCsrf = client.post("/admin/api/card-events") {
                contentType(ContentType.Application.Json); header(HttpHeaders.Origin, origin); header(HttpHeaders.Cookie, cookie); setBody(body)
            }
            assertEquals(HttpStatusCode.Forbidden, noCsrf.status)
            val wrongOrigin = client.post("/admin/api/card-events") {
                contentType(ContentType.Application.Json); header(HttpHeaders.Origin, "https://evil.example"); header(HttpHeaders.Cookie, cookie)
                header("X-Admin-CSRF", admins.operator.csrfToken); setBody(body)
            }
            assertTrue(wrongOrigin.status == HttpStatusCode.Forbidden)
            val created = client.post("/admin/api/card-events") {
                contentType(ContentType.Application.Json); header(HttpHeaders.Origin, origin); header(HttpHeaders.Cookie, cookie)
                header("X-Admin-CSRF", admins.operator.csrfToken); setBody(body)
            }
            assertEquals(HttpStatusCode.OK, created.status, created.bodyAsText())
            assertEquals("no-store", created.headers[HttpHeaders.CacheControl])
            val view = ProtocolJson.decodeFromString<CardEventAdminView>(created.bodyAsText())
            val upload = client.put("/admin/api/card-events/${view.id}/images/banner") {
                contentType(ContentType.Application.Json); header(HttpHeaders.Origin, origin); header(HttpHeaders.Cookie, cookie)
                header("X-Admin-CSRF", admins.operator.csrfToken)
                setBody(ProtocolJson.encodeToString(CardEventImageRequest(view.version, "Banner", png(1080, 540))))
            }
            assertEquals(HttpStatusCode.OK, upload.status, upload.bodyAsText())
            val image = client.get("/admin/api/card-events/${view.id}/images/banner") { header(HttpHeaders.Cookie, cookie) }
            assertEquals(HttpStatusCode.OK, image.status)
            assertEquals(ContentType.Image.PNG, image.headers[HttpHeaders.ContentType]?.let(ContentType::parse))
            // Drafts stay private: the public artwork route only serves scheduled events.
            assertEquals(HttpStatusCode.NotFound, client.get("/api/card-events/${view.id}/images/banner").status)
            assertEquals(HttpStatusCode.Unauthorized, client.get("/admin/api/card-events/${view.id}/images/banner").status)
            val missing = client.get("/admin/api/card-events/${view.id}/images/common_1") { header(HttpHeaders.Cookie, cookie) }
            assertEquals(HttpStatusCode.NotFound, missing.status)
            assertEquals(HttpStatusCode.OK, client.get("/admin/api/card-events/${view.id}/preview") { header(HttpHeaders.Cookie, cookie) }.status)
        }
    }
}
