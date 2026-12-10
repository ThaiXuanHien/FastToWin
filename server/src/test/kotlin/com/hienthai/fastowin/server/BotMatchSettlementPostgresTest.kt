package com.hienthai.fastowin.server

import com.hienthai.fastowin.protocol.MatchType
import com.hienthai.fastowin.protocol.ProtocolGameMode
import com.hienthai.fastowin.server.clanrace.raceDatabase
import kotlinx.coroutines.runBlocking
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

/** ADR 0003: what a settled bot match writes, and what it must never write. Real PostgreSQL. */
class BotMatchSettlementPostgresTest {
    private fun botMatch(player: String, outcome: MatchOutcome, now: Long, capped: Boolean = false): CompletedMatch {
        val bot = "bot-${UUID.randomUUID()}"
        return CompletedMatch(
            matchId = UUID.randomUUID().toString(), roomName = "Bot", gameMode = ProtocolGameMode.ORDER,
            startedAtMillis = now - 60_000, endedAtMillis = now,
            winnerPlayerId = if (outcome == MatchOutcome.WIN) player else bot,
            players = listOf(CompletedMatchPlayer(player, "Player", 30, outcome, rewardCapped = capped)),
            events = listOf(MatchSelectionEvent(player, "tap-1", 1, 1, SelectionResult.ACCEPTED, now - 50_000, 1)),
            matchType = MatchType.CASUAL, roomId = "bot-room-${UUID.randomUUID()}", botMatch = true
        )
    }

    @Test fun `a bot match pays half once, counts toward the casual cap and missions, never toward wins or history`() = runBlocking {
        raceDatabase {
            val player = player().userId
            val repository = PostgresMatchResultRepository(source)
            val win = botMatch(player, MatchOutcome.WIN, now)
            repository.save(win); repository.save(win)
            assertEquals("40", scalar("SELECT gold FROM player_stats WHERE user_id='$player'"))
            assertEquals("12", scalar("SELECT experience_points FROM player_stats WHERE user_id='$player'"))
            assertEquals("0|0", scalar("SELECT wins || '|' || total_matches FROM player_stats WHERE user_id='$player'"))
            assertEquals("1", scalar("SELECT count(*) FROM wallet_transactions WHERE user_id='$player' AND source_type='MATCH' AND source_id='${win.matchId}'"))
            assertEquals("true|$player", scalar("SELECT bot_match || '|' || winner_user_id FROM matches WHERE id='${win.matchId}'"))
            assertEquals("0", scalar("SELECT count(*) FROM match_players WHERE match_id='${win.matchId}'"))
            assertEquals("0", scalar("SELECT count(*) FROM match_events WHERE match_id='${win.matchId}'"))
            kotlin.test.assertTrue(scalar("SELECT count(*) FROM mission_progress_events WHERE user_id='$player' AND source_id='match:${win.matchId}'").toInt() > 0,
                "the bot match advances the player's casual missions")
            // The paid bot match counts toward today's casual reward cap like a casual match.
            assertEquals(1, PostgresPlayQuotaRepository(source).casualRewardedToday(setOf(player), now)[player])

            // A bot win stores no bot id as the winner; a capped bot match pays nothing but still advances missions.
            val loss = botMatch(player, MatchOutcome.LOSS, now + 1_000, capped = true)
            repository.save(loss)
            assertEquals("true|", scalar("SELECT bot_match || '|' || coalesce(winner_user_id::text, '') FROM matches WHERE id='${loss.matchId}'"))
            assertEquals("40", scalar("SELECT gold FROM player_stats WHERE user_id='$player'"))
            assertEquals("0", scalar("SELECT count(*) FROM wallet_transactions WHERE source_id='${loss.matchId}'"))
        }
    }

    @Test fun `a capped first bot match still settles missions for a player without stats`() = runBlocking {
        raceDatabase {
            val player = player().userId
            execute("DELETE FROM player_stats WHERE user_id='$player'")
            val match = botMatch(player, MatchOutcome.WIN, now, capped = true)
            PostgresMatchResultRepository(source).save(match)
            assertEquals("0|0", scalar("SELECT gold || '|' || wins FROM player_stats WHERE user_id='$player'"))
            assertEquals("1", scalar("SELECT count(*) FROM matches WHERE id='${match.matchId}'"))
        }
    }
}
