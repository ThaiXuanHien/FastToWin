package com.hienthai.fastowin.server.cardevents

import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.server.LocalizedPushContent
import com.hienthai.fastowin.server.PostgresGuestIdentityRepository
import com.hienthai.fastowin.server.PostgresPlayerProfileRepository
import com.hienthai.fastowin.server.PushDeliveryStatus
import com.hienthai.fastowin.server.PushNotificationService
import com.hienthai.fastowin.server.renderPushNotification
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.runBlocking
import org.flywaydb.core.Flyway
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import javax.sql.DataSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CardEventPushReminderTest {
    private val day = 86_400_000L
    /** 20/12/2026 00:00 Vietnam time, like the Noel event. */
    private val start = Instant.parse("2026-12-19T17:00:00Z").toEpochMilli()
    private val definition = noelDefinition(start, start + 15 * day, start + 18 * day).copy(themeVi = "Noel", themeEn = "Christmas")

    @Test
    fun `pushes are due once per window and never when switched off`() {
        val end = definition.endsAtEpochMillis
        val claimEnd = definition.claimEndsAtEpochMillis
        assertEquals(emptyList(), dueCardEventPushes(definition, start - 1))
        assertEquals(listOf(CardEventPushKind.STARTED), dueCardEventPushes(definition, start))
        assertEquals(listOf(CardEventPushKind.STARTED), dueCardEventPushes(definition, start + day - 1))
        assertEquals(emptyList(), dueCardEventPushes(definition, start + 2 * day))
        assertEquals(listOf(CardEventPushKind.ENDING), dueCardEventPushes(definition, end - day))
        assertEquals(emptyList(), dueCardEventPushes(definition, end))
        assertEquals(emptyList(), dueCardEventPushes(definition, claimEnd - day - 1))
        assertEquals(listOf(CardEventPushKind.CLAIM_ENDING), dueCardEventPushes(definition, claimEnd - day))
        assertEquals(emptyList(), dueCardEventPushes(definition, claimEnd))
        assertEquals(emptyList(), dueCardEventPushes(definition.copy(pushEnabled = false), start))
        // A claim window shorter than a day starts its reminder when drops end, not before.
        val short = definition.copy(claimEndsAtEpochMillis = end + day / 2)
        assertEquals(listOf(CardEventPushKind.ENDING), dueCardEventPushes(short, end - 1))
        assertEquals(listOf(CardEventPushKind.CLAIM_ENDING), dueCardEventPushes(short, end))
        // Same-day events may need both the start and the ending reminder.
        val oneDay = definition.copy(endsAtEpochMillis = start + day / 2, claimEndsAtEpochMillis = start + day / 2)
        assertEquals(listOf(CardEventPushKind.STARTED, CardEventPushKind.ENDING), dueCardEventPushes(oneDay, start))
    }

    @Test
    fun `copy uses the event name and theme in the player language`() {
        fun render(kind: CardEventPushKind, language: AppLanguage, value: com.hienthai.fastowin.protocol.CardEventDefinition = definition) =
            renderPushNotification(language, cardEventPushContent(value, kind, language, owned = 5))
        assertEquals("Giáng sinh 2026 đã bắt đầu!", render(CardEventPushKind.STARTED, AppLanguage.VIETNAMESE).title)
        assertTrue("thu thập thẻ Noel" in render(CardEventPushKind.STARTED, AppLanguage.VIETNAMESE).body)
        assertEquals("Christmas 2026 has started!", render(CardEventPushKind.STARTED, AppLanguage.ENGLISH).title)
        assertTrue("collect Christmas cards" in render(CardEventPushKind.STARTED, AppLanguage.ENGLISH).body)
        assertTrue(render(CardEventPushKind.ENDING, AppLanguage.VIETNAMESE).body.startsWith("Bạn đã có 5/8 thẻ Noel."))
        val generic = definition.copy(themeVi = "", themeEn = " ")
        assertTrue("5/8 thẻ sự kiện" in render(CardEventPushKind.ENDING, AppLanguage.VIETNAMESE, generic).body)
        assertTrue("5/8 event cards" in render(CardEventPushKind.ENDING, AppLanguage.ENGLISH, generic).body)
        assertEquals("Quà Giáng sinh 2026 sắp hết hạn", render(CardEventPushKind.CLAIM_ENDING, AppLanguage.VIETNAMESE).title)
        listOf(AppLanguage.VIETNAMESE, AppLanguage.ENGLISH).forEach { language ->
            CardEventPushKind.entries.forEach { kind ->
                val text = render(kind, language)
                assertTrue('{' !in text.title + text.body, "$kind $language: ${text.title} ${text.body}")
            }
        }
    }

    private data class Sent(val token: String, val language: AppLanguage, val content: LocalizedPushContent, val destination: String)

    private class RecordingPush(val invalid: Set<String> = emptySet()) : PushNotificationService {
        val sent = mutableListOf<Sent>()
        override suspend fun sendNotification(fcmToken: String, language: AppLanguage, content: LocalizedPushContent, destinationPath: String): PushDeliveryStatus {
            if (fcmToken in invalid) return PushDeliveryStatus.INVALID_TOKEN
            sent += Sent(fcmToken, language, content, destinationPath)
            return PushDeliveryStatus.SENT
        }
    }

    private fun withDatabase(block: suspend (DataSource) -> Unit) = runBlocking {
        val url = System.getenv("TEST_DATABASE_URL") ?: return@runBlocking
        val schema = "card_push_" + UUID.randomUUID().toString().replace("-", "")
        fun source(url: String) = HikariDataSource(HikariConfig().apply {
            jdbcUrl = url
            username = System.getenv("TEST_DATABASE_USER") ?: "fasttowin"
            password = System.getenv("TEST_DATABASE_PASSWORD") ?: "fasttowin"
            maximumPoolSize = 3
        })
        source(url).use { root ->
            root.connection.use { it.createStatement().use { s -> s.execute("CREATE SCHEMA $schema") } }
            try {
                source(url.substringBefore('?') + "?currentSchema=$schema").use { dataSource ->
                    Flyway.configure().dataSource(dataSource).schemas(schema).locations("classpath:db/migration").load().migrate()
                    block(dataSource)
                }
            } finally {
                root.connection.use { it.createStatement().use { s -> s.execute("DROP SCHEMA $schema CASCADE") } }
            }
        }
    }

    private fun DataSource.update(sql: String, vararg args: Any?) = connection.use { c ->
        c.prepareStatement(sql).use { s -> args.forEachIndexed { i, v -> s.setObject(i + 1, v) }; s.executeUpdate() }
    }

    /** A player with a device token; registered unless [guest], English unless [language] says otherwise. */
    private suspend fun player(dataSource: DataSource, name: String, token: String?, guest: Boolean = false, optedIn: Boolean = true, language: String = "en"): String {
        val id = PostgresGuestIdentityRepository(dataSource).resolveGuest("$name ${UUID.randomUUID().toString().take(6)}", null, start).playerId
        if (!guest) dataSource.update(
            "UPDATE users SET account_type='REGISTERED', email_normalized=?, password_hash='x' WHERE id=?",
            "$name-${UUID.randomUUID()}@example.com".lowercase(), UUID.fromString(id))
        dataSource.update("UPDATE users SET fcm_token=?, notification_language=?, push_card_events_enabled=? WHERE id=?",
            token, language, optedIn, UUID.fromString(id))
        return id
    }

    private fun DataSource.cards(event: String, player: String, count: Int) = (1..count).forEach { i ->
        val code = definition.cards[i - 1].code
        update("INSERT INTO card_event_player_cards(event_id,user_id,card_code,quantity) VALUES (?,?,?,2)",
            UUID.fromString(event), UUID.fromString(player), code)
    }

    @Test
    fun `start, drops ending and claims ending reach the right players once`() = withDatabase { dataSource ->
        val repository = PostgresCardEventRepository(dataSource)
        val eventId = repository.schedule(definition)
        val alice = player(dataSource, "alice", "token-alice", language = "vi")
        player(dataSource, "optout", "token-optout", optedIn = false)
        player(dataSource, "guest", "token-guest", guest = true)
        player(dataSource, "silent", null)
        val full = player(dataSource, "full", "token-full")
        val claimed = player(dataSource, "claimed", "token-claimed")
        val stale = player(dataSource, "stale", "token-stale")
        dataSource.cards(eventId, alice, 3)
        dataSource.cards(eventId, full, 8)
        dataSource.cards(eventId, claimed, 4)
        dataSource.update("INSERT INTO card_event_milestone_claims(event_id,user_id,distinct_cards,request_id,claimed_at) VALUES (?,?,3,'r1',now())",
            UUID.fromString(eventId), UUID.fromString(claimed))
        val profiles = PostgresPlayerProfileRepository(dataSource)
        val push = RecordingPush(invalid = setOf("token-stale"))
        fun service(at: String) = CardEventPushReminderService(repository, profiles, push,
            clock = Clock.fixed(Instant.parse(at), ZoneOffset.UTC), pagePauseMillis = 0)

        // 00:30 Vietnam time on the first day: quiet hours hold the start push until 08:00.
        assertEquals(0, service("2026-12-19T17:30:00Z").sendDueReminders())
        assertEquals(3, service("2026-12-20T01:00:00Z").sendDueReminders())
        assertEquals(listOf("token-alice", "token-claimed", "token-full"), push.sent.map { it.token }.sorted())
        assertTrue(push.sent.all { it.destination == CARD_EVENT_PUSH_DESTINATION })
        assertEquals(AppLanguage.VIETNAMESE, push.sent.first { it.token == "token-alice" }.language)
        assertEquals(null, dataSource.connection.use { c ->
            c.prepareStatement("SELECT fcm_token FROM users WHERE id=?").use { s -> s.setObject(1, UUID.fromString(stale)); s.executeQuery().use { it.next(); it.getString(1) } }
        }, "an invalid token is cleared")
        assertEquals(0, service("2026-12-20T05:00:00Z").sendDueReminders(), "already delivered")
        push.sent.clear()

        // Under 24 hours of drops left: only players part way through the set.
        assertEquals(2, service("2027-01-03T01:00:00Z").sendDueReminders())
        assertEquals(setOf("token-alice", "token-claimed"), push.sent.map { it.token }.toSet())
        val ending = push.sent.first { it.token == "token-alice" }
        assertEquals("Bạn đã có 3/8 thẻ Noel. Thẻ ngừng rơi trong chưa đầy 24 giờ, chơi thêm vài trận nhé!",
            renderPushNotification(ending.language, ending.content).body)
        push.sent.clear()

        // Under 24 hours to claim: only players with a reached milestone still unclaimed.
        assertEquals(2, service("2027-01-06T01:00:00Z").sendDueReminders())
        assertEquals(setOf("token-alice", "token-full"), push.sent.map { it.token }.toSet())
        push.sent.clear()
        assertEquals(0, service("2027-01-06T09:00:00Z").sendDueReminders())
    }

    @Test
    fun `an event with pushes switched off sends nothing`() = withDatabase { dataSource ->
        val repository = PostgresCardEventRepository(dataSource)
        repository.schedule(definition.copy(pushEnabled = false))
        player(dataSource, "alice", "token-alice")
        val push = RecordingPush()
        val service = CardEventPushReminderService(repository, PostgresPlayerProfileRepository(dataSource), push,
            clock = Clock.fixed(Instant.parse("2026-12-20T01:00:00Z"), ZoneOffset.UTC), pagePauseMillis = 0)
        assertEquals(0, service.sendDueReminders())
        assertTrue(push.sent.isEmpty())
    }
}
