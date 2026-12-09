package com.hienthai.fastowin.server.clanrace

import com.hienthai.fastowin.protocol.*
import com.hienthai.fastowin.server.*
import com.hienthai.fastowin.server.missions.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.sql.Connection
import java.sql.SQLException
import java.time.Instant
import java.util.UUID
import kotlin.test.*

/**
 * ADR 0002: the race/mission gate is shared for player work and exclusive only for freezing work. These tests run
 * real concurrent transactions (Dispatchers.IO, several pool connections), so `runBlocking`, never virtual time.
 */
class RaceMissionGatePostgresTest {
    /** Session-level (autocommit) so a later rollback does not undo it. */
    private fun Connection.lockTimeout() = createStatement().use { it.execute("SET SESSION lock_timeout = '300ms'") }
    private fun assertLockTimeout(block: () -> Unit) {
        val error = assertFailsWith<SQLException> { block() }
        assertEquals("55P03", error.sqlState, error.message)
    }

    @Test fun `player transactions share the gate while exclusive work and clan triggers wait`() = runBlocking {
        raceDatabase {
            val clan = clan(player().userId)
            source.connection.use { holder ->
                holder.autoCommit = false
                RaceMissionGate.take(holder, exclusive = false)
                source.connection.use { other ->
                    other.lockTimeout(); other.autoCommit = false
                    RaceMissionGate.take(other, exclusive = false)
                    // A shared holder does not block clan writes: the V102 trigger also takes the shared gate.
                    other.createStatement().use { it.executeUpdate("UPDATE clans SET trophies = trophies WHERE id = '$clan'") }
                    other.rollback()
                    assertLockTimeout { RaceMissionGate.take(other, exclusive = true) }
                    other.rollback()
                }
                holder.rollback()
            }
            source.connection.use { holder ->
                holder.autoCommit = false
                RaceMissionGate.take(holder, exclusive = true)
                // The exclusive holder itself may still write clans (the trigger's shared request never blocks it).
                holder.createStatement().use { it.executeUpdate("UPDATE clans SET trophies = trophies WHERE id = '$clan'") }
                source.connection.use { other ->
                    other.lockTimeout(); other.autoCommit = false
                    assertLockTimeout { other.createStatement().use { it.executeUpdate("UPDATE clans SET trophies = trophies WHERE id = '$clan'") } }
                    other.rollback()
                    assertLockTimeout { RaceMissionGate.take(other, exclusive = false) }
                    other.rollback()
                }
                holder.rollback()
            }
        }
    }

    @Test fun `race settlement style exclusive transaction waits for in-flight player work`() = runBlocking {
        raceDatabase {
            val repository = PostgresClanRaceRepository(source)
            source.connection.use { holder ->
                holder.autoCommit = false
                RaceMissionGate.take(holder, exclusive = false)
                val exclusive = async(Dispatchers.IO) { repository.transaction(exclusive = true) { "frozen" } }
                delay(400)
                assertFalse(exclusive.isCompleted, "exclusive work must wait for the shared holder")
                holder.commit()
                assertEquals("frozen", withTimeout(10_000) { exclusive.await() })
            }
            // Ordinary (shared) race transactions do not wait for each other.
            source.connection.use { holder ->
                holder.autoCommit = false
                RaceMissionGate.take(holder, exclusive = false)
                assertEquals(1, withTimeout(5_000) { repository.transaction { 1 } })
                holder.rollback()
            }
        }
    }

    @Test fun `players opening a new mission period at once store exactly one plan`() = runBlocking {
        raceDatabase {
            val players = List(6) { player().userId }
            val day = Instant.parse("2026-11-20T06:00:00Z").toEpochMilli()
            val missions = PostgresMissionRepository(source)
            val views = players.map { id -> async(Dispatchers.IO) { missions.transaction { list(id, MissionScope.PERSONAL, day) } } }.awaitAll()
            assertEquals("1", scalar("SELECT count(*) FROM mission_periods WHERE scope='PERSONAL' AND cadence='DAILY' AND period_start='2026-11-20'"))
            // Everyone got the same daily selection.
            assertEquals(1, views.map { list -> list.filter { it.period == MissionCadence.DAILY }.map { it.code }.sorted() }.toSet().size)
        }
    }

    @Test fun `one player's concurrent progress never moves the mission mirror backwards`() = runBlocking {
        raceDatabase {
            val owner = player().userId
            val day = Instant.parse("2026-11-20T06:00:00Z").toEpochMilli()
            val missions = PostgresMissionRepository(source)
            missions.transaction { list(owner, MissionScope.PERSONAL, day) }
            fun event(index: Int) = MissionProgressEvent("match:$index", owner, day, matchType = MatchType.CASUAL, played = true,
                won = index % 2 == 0, correct = 3)
            // Deterministic interleaving under the shared gate: B starts while A's progress is uncommitted, so B waits
            // on A's mission rows. Afterwards the mirror must equal the stored total (A + B).
            source.connection.use { first ->
                first.autoCommit = false
                JdbcMissionStore(first).apply { lock(); record(event(-1)) }
                val second = async(Dispatchers.IO) { missions.transaction { record(event(-2)) } }
                delay(500)
                assertFalse(second.isCompleted, "second writer must wait on the first writer's mission rows")
                first.commit()
                withTimeout(10_000) { second.await() }
            }
            fun mirrorMismatches() = scalar("""
                SELECT count(*) FROM mission_instances i JOIN mission_definitions d ON d.id = i.definition_id
                JOIN user_missions u ON u.user_id = i.owner_id AND u.mission_code = d.code AND u.period_start = i.period_start
                WHERE i.owner_id = '$owner' AND u.progress <> i.progress""")
            assertEquals("0", mirrorMismatches(), "interleaved writers")
            (0 until 24).map { index ->
                async(Dispatchers.IO) {
                    missions.transaction {
                        record(event(index))
                    }
                }
            }.awaitAll()
            val progressed = scalar("""SELECT count(*) FROM mission_instances WHERE owner_id='$owner' AND period_start='2026-11-20' AND progress > 1""").toInt()
            assertTrue(progressed > 0, "fixture must move at least one daily mission past one step")
            assertEquals("0", mirrorMismatches(), "concurrent writers")
        }
    }

    @Test fun `ranked matches across overlapping clans save in parallel without lost trophies`() = runBlocking {
        raceDatabase {
            val xOwner = player().userId; val yOwner = player().userId
            val x = clan(xOwner); val y = clan(yOwner)
            val xs = listOf(xOwner) + List(5) { player().userId }
            val ys = listOf(yOwner) + List(5) { player().userId }
            (xs.drop(1).map { x to it } + ys.drop(1).map { y to it }).forEach { (clan, user) ->
                execute("INSERT INTO clan_members(clan_id,user_id,role,joined_at) VALUES ('$clan','$user','MEMBER',CURRENT_TIMESTAMP)")
            }
            execute("UPDATE clans SET trophies = 1000 WHERE id IN ('$x','$y')")
            val matches = xs.indices.map { index ->
                val xWins = index % 2 == 0
                val xPlayer = CompletedMatchPlayer(xs[index], "X$index", if (xWins) 50 else 0, if (xWins) MatchOutcome.WIN else MatchOutcome.LOSS)
                val yPlayer = CompletedMatchPlayer(ys[index], "Y$index", if (xWins) 0 else 50, if (xWins) MatchOutcome.LOSS else MatchOutcome.WIN)
                // Alternate the player order so an unordered implementation would lock X,Y in one match and Y,X in the next.
                val players = if (index % 2 == 0) listOf(xPlayer, yPlayer) else listOf(yPlayer, xPlayer)
                CompletedMatch(UUID.randomUUID().toString(), "Gate $index", ProtocolGameMode.ORDER, now, now + 1000,
                    players.single { it.outcome == MatchOutcome.WIN }.playerId, players, matchType = MatchType.RANKED)
            }
            val repository = PostgresMatchResultRepository(source)
            repeat(3) { matches.map { match -> async(Dispatchers.IO) { repository.save(match) } }.awaitAll() }
            assertEquals(matches.size.toString(), scalar("SELECT count(*) FROM matches WHERE room_name LIKE 'Gate %'"))
            // Each clan won 3 and lost 3 (+5 / -2 each), once per match even though every save ran three times.
            assertEquals("1009", scalar("SELECT trophies FROM clans WHERE id='$x'"))
            assertEquals("1009", scalar("SELECT trophies FROM clans WHERE id='$y'"))
        }
    }
}
