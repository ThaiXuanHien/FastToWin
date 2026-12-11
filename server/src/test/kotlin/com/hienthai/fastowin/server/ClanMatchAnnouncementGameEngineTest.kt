package com.hienthai.fastowin.server

import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.protocol.ClanChatMessageKind
import com.hienthai.fastowin.protocol.ClanChatSystemEvent
import com.hienthai.fastowin.protocol.ClanMemberSnapshot
import com.hienthai.fastowin.protocol.ClanRole
import com.hienthai.fastowin.protocol.ClanSnapshot
import com.hienthai.fastowin.protocol.ClientMessage
import com.hienthai.fastowin.protocol.PushNotificationCategory
import com.hienthai.fastowin.protocol.ServerMessage
import kotlinx.coroutines.test.runTest
import java.time.OffsetDateTime
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import com.hienthai.fastowin.protocol.ProtocolGameMode

/**
 * ADR 0004: what the engine does with the clan events a saved match reports. The repository side (which match
 * levels a clan up or opens its chest) is covered by ClanPerksPostgresTest; here the events are fixed.
 */
class ClanMatchAnnouncementGameEngineTest {
    @Test
    fun `a clan level-up from a match posts the level-up line to clan chat`() = runTest {
        val f = Fixture(ClanMatchEvents(levelUps = mapOf(CLAN_ID to 8)), clock = vietnamTime("2026-12-11T15:00"))
        val deliveries = f.playMatch()

        val chat = deliveries.map(Delivery::message).filterIsInstance<ServerMessage.ClanChatMessageReceived>().single()
        assertEquals(CLAN_ID, chat.clanId)
        assertEquals(ClanChatMessageKind.SYSTEM, chat.message.kind)
        assertEquals(ClanChatSystemEvent.LEVEL_UP, chat.message.systemEvent)
        assertEquals(mapOf("level" to "8"), chat.message.systemArgs)
        assertEquals(setOf(f.host, f.guest), deliveries.single { it.message === chat }.recipients)
        assertTrue(f.push.sent.isEmpty(), "a level-up alone sends no push")
    }

    @Test
    fun `members who can open the chest get one push each in the daytime`() = runTest {
        val events = ClanMatchEvents(chestsReady = mapOf(CLAN_ID to listOf(f0, f1)))
        val f = Fixture(events, clock = vietnamTime("2026-12-11T08:00"))
        val deliveries = f.playMatch()

        assertTrue(deliveries.none { it.message is ServerMessage.ClanChatMessageReceived })
        assertEquals(listOf(f0, f1).map { "$it-token" }.toSet(), f.push.sent.map { it.token }.toSet())
        assertEquals(2, f.push.sent.size)
        f.push.sent.forEach {
            assertEquals(TextKey.PushClanChestReadyTitle, it.content.titleKey)
            assertEquals(TextKey.PushClanChestReadyMessage, it.content.bodyKey)
            assertEquals("/clan", it.destination)
        }
        assertEquals(setOf(PushNotificationCategory.CLAN_ACTIVITY), f.pushCategories)
    }

    @Test
    fun `no chest push in the quiet hours from 22h to 8h Vietnam time`() = runTest {
        listOf("2026-12-11T22:00", "2026-12-11T23:59", "2026-12-12T03:00", "2026-12-12T07:59").forEach { time ->
            val f = Fixture(ClanMatchEvents(chestsReady = mapOf(CLAN_ID to listOf(f0))), clock = vietnamTime(time))
            f.playMatch()
            assertTrue(f.push.sent.isEmpty(), "no push at $time")
        }
        val lastMinute = Fixture(ClanMatchEvents(chestsReady = mapOf(CLAN_ID to listOf(f0))), clock = vietnamTime("2026-12-11T21:59"))
        lastMinute.playMatch()
        assertEquals(1, lastMinute.push.sent.size)
    }

    @Test
    fun `a member listed by two clans in one match is pushed once`() = runTest {
        val events = ClanMatchEvents(chestsReady = mapOf(CLAN_ID to listOf(f0), "other-clan" to listOf(f0)))
        val f = Fixture(events, clock = vietnamTime("2026-12-11T12:00"))
        f.playMatch()
        assertEquals(listOf("$f0-token"), f.push.sent.map { it.token })
    }

    @Test
    fun `a match that could not be saved announces nothing`() = runTest {
        val f = Fixture(ClanMatchEvents(levelUps = mapOf(CLAN_ID to 8), chestsReady = mapOf(CLAN_ID to listOf(f0))),
            clock = vietnamTime("2026-12-11T12:00"), saveFails = true)
        val deliveries = f.playMatch()
        assertTrue(deliveries.none { it.message is ServerMessage.ClanChatMessageReceived })
        assertTrue(f.push.sent.isEmpty())
    }

    private class Fixture(events: ClanMatchEvents, clock: Long, saveFails: Boolean = false) {
        val host = f0
        val guest = f1
        val push = RecordingPush()
        val pushCategories = mutableSetOf<PushNotificationCategory>()
        private val clan = ClanSnapshot(CLAN_ID, "Bang Test", "", host, listOf(
            ClanMemberSnapshot(host, "Host", ClanRole.LEADER, 0),
            ClanMemberSnapshot(guest, "Guest", ClanRole.MEMBER, 0)
        ), 0, logoId = "shield")
        private val clans = object : ClanRepository by NoOpClanRepository {
            override suspend fun getClanById(clanId: String) = clan.takeIf { it.id == clanId }
            override suspend fun getClanByUserId(userId: String) = clan.takeIf { c -> c.members.any { it.userId == userId } }
        }
        private val profiles = object : PlayerProfileRepository by NoOpPlayerProfileRepository {
            override suspend fun findPushTarget(playerId: String, category: PushNotificationCategory): PushTarget {
                pushCategories += category
                return PushTarget(fcmToken = "$playerId-token", language = AppLanguage.VIETNAMESE)
            }
        }
        private val results = object : MatchResultRepository {
            override suspend fun save(match: CompletedMatch) = Unit
            override suspend fun saveReportingClanEvents(match: CompletedMatch): ClanMatchEvents {
                if (saveFails) error("database down")
                return events
            }
        }
        val engine = GameEngine(
            matchResultRepository = results,
            clanRepository = clans,
            playerProfileRepository = profiles,
            pushNotificationService = push,
            nowMillis = { clock },
            backgroundRunner = { block -> kotlinx.coroutines.runBlocking { block() } }
        )

        /** Plays a private ORDER match to the end; returns the deliveries of the winning selection. */
        suspend fun playMatch(): List<Delivery> {
            listOf(host to "Host", guest to "Guest").forEach { (id, name) ->
                engine.connectAccount(AuthenticatedAccount(UUID.fromString(id), name))
            }
            val room = engine.handle(host, ClientMessage.CreateRoom("Clan room", PASSWORD, ProtocolGameMode.ORDER))
                .map(Delivery::message).filterIsInstance<ServerMessage.RoomCreated>().single().game
            engine.handle(guest, ClientMessage.JoinRoom(room.roomId, PASSWORD))
            engine.handle(host, ClientMessage.SetReady(room.roomId, true))
            engine.handle(guest, ClientMessage.SetReady(room.roomId, true))
            repeat(49) { engine.handle(host, ClientMessage.SelectNumber(room.roomId, it + 1, "pick-$it")) }
            return engine.handle(host, ClientMessage.SelectNumber(room.roomId, 50, "pick-49"))
        }
    }

    private data class SentPush(val token: String, val content: LocalizedPushContent, val destination: String)

    private class RecordingPush : PushNotificationService {
        val sent = mutableListOf<SentPush>()
        override suspend fun sendNotification(fcmToken: String, language: AppLanguage,
            content: LocalizedPushContent, destinationPath: String): PushDeliveryStatus {
            sent += SentPush(fcmToken, content, destinationPath)
            return PushDeliveryStatus.SENT
        }
    }

    private companion object {
        const val PASSWORD = "123456"
        const val CLAN_ID = "clan-1"
        val f0: String = UUID.randomUUID().toString()
        val f1: String = UUID.randomUUID().toString()

        /** Local Vietnam time (UTC+7, no DST) as epoch millis. */
        fun vietnamTime(local: String): Long = OffsetDateTime.parse("$local:00+07:00").toInstant().toEpochMilli()
    }
}
