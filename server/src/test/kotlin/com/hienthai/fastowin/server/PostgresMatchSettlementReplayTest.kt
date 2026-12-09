package com.hienthai.fastowin.server

import com.hienthai.fastowin.protocol.MatchType
import com.hienthai.fastowin.protocol.ProtocolGameMode
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.test.runTest
import org.flywaydb.core.Flyway
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Proxy
import java.sql.Connection
import java.util.UUID
import javax.sql.DataSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * #219: a match is settled exactly once, even when the server dies part-way and settles it again
 * after restoring the room. Every table that holds either player's data, or the match's rows, must
 * look the same after a replay as after the first settlement.
 */
class PostgresMatchSettlementReplayTest {
    @Test
    fun `settling a ranked and a casual match again changes no player or match data`() = runTest {
        withDatabase { dataSource ->
            val (host, guest) = players(dataSource)
            val repository = PostgresMatchResultRepository(dataSource)
            val matches = listOf(match(host, guest, MatchType.RANKED), match(guest, host, MatchType.CASUAL))
            val users = listOf(host, guest)

            matches.forEach { repository.save(it) }
            val settled = fingerprint(dataSource, users, matches)
            assertTrue(settled.getValue("wallet_transactions") != EMPTY, "the matches must pay rewards for the replay to mean anything")

            matches.forEach { repository.save(it) }
            matches.forEach { repository.save(it) }

            assertEquals(settled, fingerprint(dataSource, users, matches))
        }
    }

    @Test
    fun `a settlement that dies before commit leaves nothing, and the retry settles exactly once`() = runTest {
        withDatabase { dataSource ->
            val (host, guest) = players(dataSource)
            val ranked = match(host, guest, MatchType.RANKED)
            val users = listOf(host, guest)
            val before = fingerprint(dataSource, users, listOf(ranked))

            // The process "dies" at commit: the whole settlement must roll back.
            assertFailsWith<IllegalStateException> {
                PostgresMatchResultRepository(failingCommit(dataSource)).save(ranked)
            }
            assertEquals(before, fingerprint(dataSource, users, listOf(ranked)))

            val retried = PostgresMatchResultRepository(dataSource)
            retried.save(ranked)
            val settledOnce = fingerprint(dataSource, users, listOf(ranked))
            retried.save(ranked)
            assertEquals(settledOnce, fingerprint(dataSource, users, listOf(ranked)))
            assertEquals(1, countRows(dataSource, "SELECT count(*) FROM matches WHERE id = ?", UUID.fromString(ranked.matchId)))
            assertEquals(2, countRows(dataSource, "SELECT count(*) FROM wallet_transactions WHERE source_type = 'MATCH' AND source_id = ?", ranked.matchId))
        }
    }

    private suspend fun withDatabase(block: suspend (DataSource) -> Unit) {
        val url = System.getenv("TEST_DATABASE_URL") ?: return
        HikariDataSource(HikariConfig().apply {
            jdbcUrl = url
            username = System.getenv("TEST_DATABASE_USER") ?: "fasttowin"
            password = System.getenv("TEST_DATABASE_PASSWORD") ?: "fasttowin"
            maximumPoolSize = 3
        }).use { dataSource ->
            Flyway.configure().dataSource(dataSource).locations("classpath:db/migration").load().migrate()
            block(dataSource)
        }
    }

    private suspend fun players(dataSource: DataSource): Pair<String, String> {
        val identities = PostgresGuestIdentityRepository(dataSource)
        val host = identities.resolveGuest("Replay host", null, 1_000L)
        val guest = identities.resolveGuest("Replay guest", null, 1_000L)
        return host.playerId to guest.playerId
    }

    private fun match(winner: String, loser: String, type: MatchType): CompletedMatch {
        val startedAt = System.currentTimeMillis()
        return CompletedMatch(
            matchId = UUID.randomUUID().toString(),
            roomName = "Replay $type",
            gameMode = ProtocolGameMode.ORDER,
            startedAtMillis = startedAt,
            endedAtMillis = startedAt + 1_000L,
            winnerPlayerId = winner,
            players = listOf(
                CompletedMatchPlayer(winner, "Winner", 500, MatchOutcome.WIN),
                CompletedMatchPlayer(loser, "Loser", 0, MatchOutcome.LOSS)
            ),
            events = (1..50).map { number ->
                MatchSelectionEvent(winner, "$type-$number", number, number, SelectionResult.ACCEPTED, startedAt + 90L + number * 10L, number)
            },
            matchType = type
        )
    }

    /** One digest per table: every row that belongs to [users] or to [matches], in a stable order. */
    private fun fingerprint(dataSource: DataSource, users: List<String>, matches: List<CompletedMatch>): Map<String, String> =
        dataSource.connection.use { connection ->
            fun tablesWith(column: String): List<String> = connection.prepareStatement(
                """
                SELECT c.table_name FROM information_schema.columns c
                JOIN information_schema.tables t ON t.table_schema = c.table_schema AND t.table_name = c.table_name
                WHERE c.table_schema = current_schema() AND c.column_name = ? AND t.table_type = 'BASE TABLE'
                ORDER BY c.table_name
                """.trimIndent()
            ).use { statement ->
                statement.setString(1, column)
                statement.executeQuery().use { rows -> buildList { while (rows.next()) add(rows.getString(1)) } }
            }
            fun digest(table: String, column: String, ids: List<UUID>): String = connection.prepareStatement(
                """SELECT coalesce(md5(string_agg(t::text, '|' ORDER BY t::text)), '$EMPTY') FROM "$table" t WHERE "$column" = ANY (?)"""
            ).use { statement ->
                statement.setArray(1, connection.createArrayOf("uuid", ids.toTypedArray()))
                statement.executeQuery().use { rows -> rows.next(); rows.getString(1) }
            }
            val userIds = users.map(UUID::fromString)
            val matchIds = matches.map { UUID.fromString(it.matchId) }
            tablesWith("user_id").associateWith { digest(it, "user_id", userIds) } +
                tablesWith("match_id").associate { "$it (match)" to digest(it, "match_id", matchIds) } +
                ("matches" to digest("matches", "id", matchIds))
        }

    private fun countRows(dataSource: DataSource, sql: String, value: Any): Int = dataSource.connection.use { connection ->
        connection.prepareStatement(sql).use { statement ->
            statement.setObject(1, value)
            statement.executeQuery().use { rows -> rows.next(); rows.getInt(1) }
        }
    }

    /** A data source whose connections throw at commit, like a process killed while settling. */
    private fun failingCommit(delegate: DataSource): DataSource = Proxy.newProxyInstance(
        DataSource::class.java.classLoader, arrayOf(DataSource::class.java)
    ) { _, method, args ->
        val result = invoke(method, delegate, args)
        if (method.name != "getConnection") return@newProxyInstance result
        val connection = result as Connection
        Proxy.newProxyInstance(Connection::class.java.classLoader, arrayOf(Connection::class.java)) { _, inner, innerArgs ->
            if (inner.name == "commit") throw IllegalStateException("simulated crash before commit")
            invoke(inner, connection, innerArgs)
        }
    } as DataSource

    private fun invoke(method: java.lang.reflect.Method, target: Any, args: Array<out Any?>?): Any? = try {
        method.invoke(target, *(args ?: emptyArray()))
    } catch (error: InvocationTargetException) {
        throw error.targetException
    }

    private companion object {
        const val EMPTY = "empty"
    }
}
