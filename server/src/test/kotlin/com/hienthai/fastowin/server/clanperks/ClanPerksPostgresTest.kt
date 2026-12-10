package com.hienthai.fastowin.server.clanperks

import com.hienthai.fastowin.protocol.ClanChestState
import com.hienthai.fastowin.protocol.MatchType
import com.hienthai.fastowin.protocol.ProtocolGameMode
import com.hienthai.fastowin.server.CompletedMatch
import com.hienthai.fastowin.server.CompletedMatchPlayer
import com.hienthai.fastowin.server.MatchOutcome
import com.hienthai.fastowin.server.PostgresMatchResultRepository
import com.hienthai.fastowin.server.admin.AdminException
import com.hienthai.fastowin.server.clanrace.RaceFixture
import com.hienthai.fastowin.server.clanrace.raceDatabase
import com.hienthai.fastowin.server.luckywheel.JdbcLuckyWheelStore
import com.hienthai.fastowin.server.luckywheel.PostgresLuckyWheelRepository
import com.hienthai.fastowin.server.luckywheel.approvedWheel
import kotlinx.coroutines.runBlocking
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** ADR 0004 on real PostgreSQL: clan experience from matches, the daily chest and the wheel perk. */
class ClanPerksPostgresTest {
    /** Fixture time is 13:00 Vietnam time on 2026-10-24; members join the day before unless a test says otherwise. */
    private fun RaceFixture.member(clan: String, user: String, joinedAt: String = "2026-10-23 08:00:00+07") {
        execute("INSERT INTO clan_members(clan_id,user_id,role,joined_at) VALUES ('$clan','$user','MEMBER','$joinedAt') ON CONFLICT DO NOTHING")
        execute("UPDATE clan_members SET joined_at='$joinedAt' WHERE user_id='$user'")
    }

    /** Sets the clan's experience to the start of [level], so match credit keeps that level. */
    private fun RaceFixture.level(clan: String, level: Int) {
        val experience = (1 until level).sumOf { com.hienthai.fastowin.server.ClanProgression.experienceForNextLevel(it).toLong() }
        execute("UPDATE clans SET level=$level, experience_points=$experience WHERE id='$clan'")
    }

    private fun RaceFixture.match(a: String, b: String, aOutcome: MatchOutcome, levels: Map<String, Int>, startedAt: Long = now - 60_000,
        type: MatchType = MatchType.RANKED, bot: Boolean = false) = CompletedMatch(
        matchId = UUID.randomUUID().toString(), roomName = "Room", gameMode = ProtocolGameMode.ORDER,
        startedAtMillis = startedAt, endedAtMillis = now,
        winnerPlayerId = if (aOutcome == MatchOutcome.WIN) a else if (aOutcome == MatchOutcome.LOSS) b else null,
        players = listOfNotNull(
            CompletedMatchPlayer(a, "A", 30, aOutcome),
            if (bot) null else CompletedMatchPlayer(b, "B", 20, when (aOutcome) { MatchOutcome.WIN -> MatchOutcome.LOSS; MatchOutcome.LOSS -> MatchOutcome.WIN; else -> MatchOutcome.DRAW })
        ),
        matchType = type, clanLevels = levels, botMatch = bot
    )

    @Test fun `matches add capped clan experience once, only for members from before the start`() = runBlocking {
        raceDatabase {
            val a = player("A").userId; val b = player("B").userId; val late = player("Late").userId
            val clan = clan(a); member(clan, a)
            member(clan, b)
            val repository = PostgresMatchResultRepository(source)
            val first = match(a, b, MatchOutcome.WIN, mapOf(a to 1, b to 1))
            repository.save(first); repository.save(first)
            assertEquals("15", scalar("SELECT experience_points FROM clans WHERE id='$clan'"), "win 10 + loss 5, saved once")
            assertEquals("10|5", scalar("SELECT string_agg(amount::text,'|' ORDER BY amount DESC) FROM clan_match_experience WHERE clan_id='$clan'"))

            // Ten more wins: a's share stops at the daily cap of 100.
            repeat(10) { repository.save(match(a, b, MatchOutcome.WIN, mapOf(a to 1, b to 1))) }
            assertEquals("100", scalar("SELECT amount FROM clan_match_experience WHERE user_id='$a'"))
            assertEquals("55", scalar("SELECT amount FROM clan_match_experience WHERE user_id='$b'"))
            assertEquals("155", scalar("SELECT experience_points FROM clans WHERE id='$clan'"))

            // Joined after the match started: the clan gets nothing from that match.
            member(clan, late, joinedAt = "2026-10-24 12:59:30+07")
            repository.save(match(late, b, MatchOutcome.WIN, mapOf(late to 1, b to 1)))
            assertEquals("0", scalar("SELECT count(*) FROM clan_match_experience WHERE user_id='$late'"))

            // A bot match adds half; a test account adds nothing.
            execute("UPDATE clans SET experience_points=995 WHERE id='$clan'")
            execute("DELETE FROM clan_match_experience WHERE user_id='$b'")
            val levelUp = repository.saveReportingClanEvents(match(b, b, MatchOutcome.WIN, mapOf(b to 1), type = MatchType.CASUAL, bot = true))
            assertEquals("1000|2", scalar("SELECT experience_points || '|' || level FROM clans WHERE id='$clan'"), "bot win adds 5 and levels the clan up")
            assertEquals(mapOf(clan to 2), levelUp.levelUps, "a level reached from a match is reported for the clan chat notice")
            execute("UPDATE users SET is_test_account=TRUE WHERE id='$b'")
            repository.save(match(b, b, MatchOutcome.WIN, mapOf(b to 1), type = MatchType.CASUAL, bot = true))
            assertEquals("1000", scalar("SELECT experience_points FROM clans WHERE id='$clan'"))
        }
    }

    @Test fun `chest opens with enough players and pays each eligible member once`() = runBlocking {
        raceDatabase {
            val a = player("A").userId; val b = player("B").userId; val c = player("C").userId; val fresh = player("Fresh").userId
            val clan = clan(a); member(clan, a); member(clan, b); member(clan, c)
            level(clan, 7)
            val repository = PostgresMatchResultRepository(source)
            val perks = PostgresClanPerksRepository(source)
            suspend fun state(player: String) = perks.transaction { JdbcClanPerksStore(it).perks(player, now) }!!.chest

            assertEquals(ClanChestState.PROGRESS, state(a).state)
            val opened = repository.saveReportingClanEvents(match(a, b, MatchOutcome.WIN, mapOf(a to 7, b to 7)))
            assertEquals(setOf(a, b), opened.chestsReady[clan].orEmpty().toSet(), "the match that reaches the requirement reports who can open it")
            val open = state(a)
            assertEquals(listOf(2, 2, 3), listOf(open.playedToday, open.required, open.memberCount))
            assertEquals(ClanChestState.READY, open.state)
            assertEquals(ClanChestState.NOT_PLAYED, state(c).state)

            // Joined today and played: still not eligible.
            member(clan, fresh, joinedAt = "2026-10-24 09:00:00+07")
            val later = repository.saveReportingClanEvents(match(fresh, c, MatchOutcome.WIN, mapOf(fresh to 7, c to 7)))
            assertEquals(emptyMap(), later.chestsReady, "already open: no second push")
            assertEquals(ClanChestState.NEW_MEMBER, state(fresh).state)
            assertEquals(ClanChestState.READY, state(c).state)

            val before = scalar("SELECT gold FROM player_stats WHERE user_id='$a'").toInt()
            val (reward, gold, _) = perks.transaction { JdbcClanPerksStore(it).claim(a, now) }
            assertEquals(150, reward.gold)
            assertEquals(before + 150, gold)
            assertEquals("1|150", scalar("SELECT count(*) || '|' || sum(gold_delta) FROM wallet_transactions WHERE user_id='$a' AND source_type='CLAN_CHEST'"))
            assertEquals(ClanChestState.CLAIMED, state(a).state)
            assertEquals(reward, state(a).reward)
            val error = assertFailsWith<AdminException> { perks.transaction { JdbcClanPerksStore(it).claim(a, now) } }
            assertEquals("CLAN_CHEST_CLAIMED", error.code)
            assertEquals("CLAN_CHEST_NEW_MEMBER", assertFailsWith<AdminException> { perks.transaction { JdbcClanPerksStore(it).claim(fresh, now) } }.code)

            // Next day: a new chest, nobody has played yet.
            advance("2026-10-25T06:00:00Z")
            assertEquals(ClanChestState.PROGRESS, state(a).state)
            // Below level 7 the chest stays locked whatever the players do.
            level(clan, 6)
            repository.save(match(a, b, MatchOutcome.WIN, mapOf(a to 6, b to 6)))
            assertEquals(ClanChestState.LOCKED, state(a).state)
        }
    }

    @Test fun `wheel gives the clan's free spins at the level when spinning`() = runBlocking {
        raceDatabase {
            val a = player("A").userId
            val wheel = PostgresLuckyWheelRepository(source)
            wheel.transaction { JdbcLuckyWheelStore(it).insertConfig(1, approvedWheel(), now - 1, "test@example.com", "test", now) }
            suspend fun state() = wheel.transaction { JdbcLuckyWheelStore(it).state(a, now) }
            assertEquals(listOf(1, 1, 0), state().let { listOf(it.freeSpinsPerDay, it.freeSpinsLeft, it.clanLevel) })
            val clan = clan(a); member(clan, a); level(clan, 3)
            assertEquals(listOf(2, 2, 3), state().let { listOf(it.freeSpinsPerDay, it.freeSpinsLeft, it.clanLevel) })
            wheel.transaction { JdbcLuckyWheelStore(it).spin(a, "s1", com.hienthai.fastowin.protocol.LuckyWheelSpinSource.FREE, now) }
            wheel.transaction { JdbcLuckyWheelStore(it).spin(a, "s2", com.hienthai.fastowin.protocol.LuckyWheelSpinSource.FREE, now) }
            assertEquals(0, state().freeSpinsLeft)
            assertEquals("LUCKY_WHEEL_NO_FREE_SPIN", assertFailsWith<AdminException> {
                wheel.transaction { JdbcLuckyWheelStore(it).spin(a, "s3", com.hienthai.fastowin.protocol.LuckyWheelSpinSource.FREE, now) }
            }.code)
        }
    }
}
