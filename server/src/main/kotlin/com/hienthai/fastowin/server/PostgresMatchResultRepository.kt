package com.hienthai.fastowin.server

import com.hienthai.fastowin.server.cardevents.JdbcCardEventStore
import com.hienthai.fastowin.server.referrals.JdbcReferralStore
import com.hienthai.fastowin.server.missions.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.hienthai.fastowin.protocol.ClanPerks
import com.hienthai.fastowin.protocol.MatchType
import com.hienthai.fastowin.protocol.ProtocolJson
import kotlinx.serialization.encodeToString
import java.sql.Connection
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID
import javax.sql.DataSource
import kotlin.math.pow

class PostgresMatchResultRepository(
    private val dataSource: DataSource
) : MatchResultRepository {
    /**
     * One transaction per match. The race/mission gate is shared (ADR 0002), so results of different matches are
     * saved in parallel; a rare deadlock between them is retried in full (`insertMatch` keeps a retry idempotent).
     */
    override suspend fun save(match: CompletedMatch) {
        saveReportingClanEvents(match)
    }

    override suspend fun saveReportingClanEvents(match: CompletedMatch): ClanMatchEvents = withContext(Dispatchers.IO) {
        RaceMissionGate.retryOnConflict { saveOnce(match) }
    }

    private fun saveOnce(match: CompletedMatch): ClanMatchEvents {
        var events = ClanMatchEvents()
        dataSource.connection.use { connection ->
            connection.autoCommit = false
            try {
                JdbcMissionStore(connection).lock()
                if (insertMatch(connection, match)) {
                    if (match.botMatch) {
                        settleBotMatch(connection, match)
                    } else {
                        insertPlayers(connection, match)
                        insertEvents(connection, match)
                        if (match.matchType == MatchType.RANKED) updateEloRatings(connection, match)
                        updateStats(connection, match)
                        unlockAchievements(connection, match)
                        updateMissions(connection, match)
                        if (match.matchType == MatchType.RANKED) updateClanTrophies(connection, match)
                        JdbcCardEventStore(connection).isolated("match ${match.matchId}") { recordMatch(match, match.tournamentMatch) }
                        recordReferralMatch(connection, match)
                    }
                    events = creditClanExperience(connection, match)
                } else {
                    events = ClanMatchEvents(alreadySettled = true)
                }
                connection.commit()
            } catch (error: Throwable) {
                connection.rollback()
                throw error
            }
        }
        return events
    }

    /** Friend invite progress (issue #187); a failure here never loses the match result. */
    private fun recordReferralMatch(connection: Connection, match: CompletedMatch) {
        val savepoint = connection.setSavepoint()
        try {
            JdbcReferralStore(connection).recordMatch(match)
            connection.releaseSavepoint(savepoint)
        } catch (error: Exception) {
            connection.rollback(savepoint)
            System.err.println("Referral progress skipped for match ${match.matchId}: ${error.javaClass.simpleName}: ${error.message?.take(300)}")
        }
    }

    private fun insertMatch(connection: Connection, match: CompletedMatch): Boolean =
        connection.prepareStatement(
            """
            INSERT INTO matches (id, room_name, game_mode, started_at, ended_at, winner_user_id, match_type, event_rewards, room_id, bot_match)
            VALUES (?, ?, ?, ?, ?, ?, ?, CAST(? AS jsonb), ?, ?)
            ON CONFLICT (id) DO NOTHING
            """.trimIndent()
        ).use { statement ->
            statement.setObject(1, UUID.fromString(match.matchId))
            statement.setString(2, match.roomName)
            statement.setString(3, match.gameMode.name)
            statement.setTimestamp(4, match.startedAtMillis.toTimestamp())
            statement.setTimestamp(5, match.endedAtMillis.toTimestamp())
            // A bot winner is not a user; bot rooms have no room row either (they live only in memory).
            statement.setObject(6, match.winnerPlayerId?.takeIf { winner -> match.players.any { it.playerId == winner } }?.let(UUID::fromString))
            statement.setString(7, match.matchType.name)
            statement.setString(8, ProtocolJson.encodeToString(match.eventRewards))
            statement.setObject(9, match.roomId?.takeUnless { match.botMatch }?.let(UUID::fromString))
            statement.setBoolean(10, match.botMatch)
            statement.executeUpdate() == 1
        }

    private fun insertPlayers(connection: Connection, match: CompletedMatch) {
        connection.prepareStatement(
            """
            INSERT INTO match_players (match_id, user_id, display_name, score, outcome, reward_breakdown)
            VALUES (?, ?, ?, ?, ?, CAST(? AS jsonb))
            """.trimIndent()
        ).use { statement ->
            match.players.forEach { player ->
                statement.setObject(1, UUID.fromString(match.matchId))
                statement.setObject(2, UUID.fromString(player.playerId))
                statement.setString(3, player.displayName)
                statement.setInt(4, player.score)
                statement.setString(5, player.outcome.name)
                statement.setString(6, ProtocolJson.encodeToString(RewardEconomy.matchRewardBreakdown(
                    match.matchType, player.outcome, player.intentionalLeave, match.eventRewards, match.clanLevels[player.playerId] ?: 0,
                    player.rewardCapped, tournamentMatch = match.tournamentMatch)))
                statement.addBatch()
            }
            statement.executeBatch()
        }
    }

    private fun insertEvents(connection: Connection, match: CompletedMatch) {
        if (match.events.isEmpty()) return
        connection.prepareStatement(
            """
            INSERT INTO match_events (
                match_id, user_id, request_id, number, expected_number, result, occurred_at, sequence
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent()
        ).use { statement ->
            match.events.forEach { event ->
                statement.setObject(1, UUID.fromString(match.matchId))
                statement.setObject(2, UUID.fromString(event.playerId))
                statement.setString(3, event.requestId)
                statement.setInt(4, event.number)
                statement.setInt(5, event.expectedNumber)
                statement.setString(6, event.result.name)
                statement.setTimestamp(7, event.occurredAtMillis.toTimestamp())
                statement.setInt(8, event.sequence)
                statement.addBatch()
            }
            statement.executeBatch()
        }
    }

    private fun updateStats(connection: Connection, match: CompletedMatch) {
        val metricsByPlayer = calculateSelectionMetrics(match)
        val rewardsByPlayer = match.players.associate { player ->
            player.playerId to RewardEconomy.matchReward(
                matchType = match.matchType,
                outcome = player.outcome,
                intentionalLeave = player.intentionalLeave,
                eventRewards = match.eventRewards,
                clanLevel = match.clanLevels[player.playerId] ?: 0,
                capped = player.rewardCapped,
                tournamentMatch = match.tournamentMatch
            )
        }
        connection.prepareStatement(
            """
            INSERT INTO player_stats (
                user_id, total_matches, wins, losses, draws, highest_score,
                current_win_streak, best_win_streak, correct_selections, wrong_selections,
                reaction_time_total_ms, reaction_samples, experience_points, gold, updated_at
            )
            VALUES (?, 1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT (user_id) DO UPDATE SET
                total_matches = player_stats.total_matches + 1,
                wins = player_stats.wins + EXCLUDED.wins,
                losses = player_stats.losses + EXCLUDED.losses,
                draws = player_stats.draws + EXCLUDED.draws,
                highest_score = GREATEST(player_stats.highest_score, EXCLUDED.highest_score),
                current_win_streak = CASE
                    WHEN EXCLUDED.wins = 1 THEN player_stats.current_win_streak + 1
                    ELSE 0
                END,
                best_win_streak = CASE
                    WHEN EXCLUDED.wins = 1 THEN GREATEST(
                        player_stats.best_win_streak,
                        player_stats.current_win_streak + 1
                    )
                    ELSE player_stats.best_win_streak
                END,
                correct_selections = player_stats.correct_selections + EXCLUDED.correct_selections,
                wrong_selections = player_stats.wrong_selections + EXCLUDED.wrong_selections,
                reaction_time_total_ms = player_stats.reaction_time_total_ms + EXCLUDED.reaction_time_total_ms,
                reaction_samples = player_stats.reaction_samples + EXCLUDED.reaction_samples,
                experience_points = player_stats.experience_points + EXCLUDED.experience_points,
                gold = player_stats.gold + EXCLUDED.gold,
                updated_at = EXCLUDED.updated_at
            """.trimIndent()
        ).use { statement ->
            match.players.forEach { player ->
                val won = if (player.outcome == MatchOutcome.WIN) 1 else 0
                val metrics = metricsByPlayer[player.playerId] ?: SelectionMetrics()
                val reward = requireNotNull(rewardsByPlayer[player.playerId])
                statement.setObject(1, UUID.fromString(player.playerId))
                statement.setInt(2, won)
                statement.setInt(3, if (player.outcome == MatchOutcome.LOSS) 1 else 0)
                statement.setInt(4, if (player.outcome == MatchOutcome.DRAW) 1 else 0)
                statement.setInt(5, player.score)
                statement.setInt(6, won)
                statement.setInt(7, won)
                statement.setLong(8, metrics.correct.toLong())
                statement.setLong(9, metrics.wrong.toLong())
                statement.setLong(10, metrics.reactionTimeTotalMillis)
                statement.setLong(11, metrics.reactionSamples.toLong())
                statement.setInt(12, reward.xp)
                statement.setInt(13, reward.gold)
                statement.setTimestamp(14, match.endedAtMillis.toTimestamp())
                statement.addBatch()
            }
            statement.executeBatch()
        }
        val rewardedPlayers = match.players.mapNotNull { player ->
            val reward = requireNotNull(rewardsByPlayer[player.playerId])
            if (reward.gold == 0 && reward.xp == 0) null else player to reward
        }
        if (rewardedPlayers.isNotEmpty()) {
            connection.prepareStatement(
                """
                INSERT INTO wallet_transactions (
                    id, user_id, source_type, source_id, gold_delta, gems_delta, xp_delta, created_at
                ) VALUES (?, ?, 'MATCH', ?, ?, 0, ?, ?)
                ON CONFLICT (user_id, source_type, source_id) DO NOTHING
                """.trimIndent()
            ).use { statement ->
                rewardedPlayers.forEach { (player, reward) ->
                    statement.setObject(1, UUID.randomUUID())
                    statement.setObject(2, UUID.fromString(player.playerId))
                    statement.setString(3, match.matchId)
                    statement.setInt(4, reward.gold)
                    statement.setInt(5, reward.xp)
                    statement.setTimestamp(6, match.endedAtMillis.toTimestamp())
                    statement.addBatch()
                }
                statement.executeBatch()
            }
        }
    }

    private fun updateSeasonRatings(
        connection: Connection,
        match: CompletedMatch
    ) {
        val seasonId = connection.prepareStatement(
            "SELECT id FROM seasons WHERE ? >= starts_at AND ? < ends_at ORDER BY starts_at DESC LIMIT 1"
        ).use { statement ->
            val now = match.endedAtMillis.toTimestamp()
            statement.setTimestamp(1, now)
            statement.setTimestamp(2, now)
            statement.executeQuery().use { result -> if (result.next()) result.getObject(1, UUID::class.java) else null }
        } ?: return
        val now = match.endedAtMillis.toTimestamp()
        connection.prepareStatement(
            """
                INSERT INTO season_ratings (
                    season_id, user_id, rating, matches_played, placement_matches, peak_rating, updated_at
                )
            VALUES (?, ?, ?, 0, 0, ?, ?)
            ON CONFLICT (season_id, user_id) DO NOTHING
            """.trimIndent()
        ).use { statement ->
            match.players.forEach { player ->
                statement.setObject(1, seasonId)
                statement.setObject(2, UUID.fromString(player.playerId))
                statement.setInt(3, SEASON_INITIAL_RATING)
                statement.setInt(4, SEASON_INITIAL_RATING)
                statement.setTimestamp(5, now)
                statement.addBatch()
            }
            statement.executeBatch()
        }

        val seasonRatings = mutableMapOf<String, Int>()
        val sortedPlayerIds = match.players.map { it.playerId }.sorted()
        connection.prepareStatement(
            """
            SELECT user_id, rating
            FROM season_ratings
            WHERE season_id = ? AND user_id IN (?, ?)
            ORDER BY user_id
            FOR UPDATE
            """.trimIndent()
        ).use { statement ->
            statement.setObject(1, seasonId)
            statement.setObject(2, UUID.fromString(sortedPlayerIds[0]))
            statement.setObject(3, UUID.fromString(sortedPlayerIds[1]))
            statement.executeQuery().use { result ->
                while (result.next()) {
                    seasonRatings[result.getObject("user_id", UUID::class.java).toString()] = result.getInt("rating")
                }
            }
        }
        val first = match.players[0]
        val second = match.players[1]
        val (firstAfter, secondAfter) = updatedEloRatings(
            seasonRatings.getValue(first.playerId),
            seasonRatings.getValue(second.playerId),
            first.outcome.toEloScore()
        )
        connection.prepareStatement(
            """
            UPDATE season_ratings
            SET rating = ?,
                matches_played = matches_played + 1,
                placement_matches = LEAST(5, placement_matches + 1),
                peak_rating = GREATEST(peak_rating, ?),
                updated_at = ?
            WHERE season_id = ? AND user_id = ?
            """.trimIndent()
        ).use { statement ->
            listOf(first.playerId to firstAfter, second.playerId to secondAfter).forEach { (playerId, rating) ->
                statement.setInt(1, rating)
                statement.setInt(2, rating)
                statement.setTimestamp(3, now)
                statement.setObject(4, seasonId)
                statement.setObject(5, UUID.fromString(playerId))
                statement.addBatch()
            }
            statement.executeBatch()
        }
    }

    private fun updateEloRatings(connection: Connection, match: CompletedMatch) {
        if (match.players.size != 2) return
        val now = match.endedAtMillis.toTimestamp()
        connection.prepareStatement(
            "INSERT INTO player_stats (user_id, updated_at) VALUES (?, ?) ON CONFLICT (user_id) DO NOTHING"
        ).use { statement ->
            match.players.forEach { player ->
                statement.setObject(1, UUID.fromString(player.playerId))
                statement.setTimestamp(2, now)
                statement.addBatch()
            }
            statement.executeBatch()
        }

        val ratings = mutableMapOf<String, Int>()
        val sortedPlayerIds = match.players.map { it.playerId }.sorted()
        connection.prepareStatement(
            "SELECT user_id, elo_rating FROM player_stats WHERE user_id IN (?, ?) ORDER BY user_id FOR UPDATE"
        ).use { statement ->
            statement.setObject(1, UUID.fromString(sortedPlayerIds[0]))
            statement.setObject(2, UUID.fromString(sortedPlayerIds[1]))
            statement.executeQuery().use { result ->
                while (result.next()) {
                    ratings[result.getObject("user_id", UUID::class.java).toString()] = result.getInt("elo_rating")
                }
            }
        }

        val first = match.players[0]
        val second = match.players[1]
        val firstBefore = ratings.getValue(first.playerId)
        val secondBefore = ratings.getValue(second.playerId)
        val (firstAfter, secondAfter) = updatedEloRatings(
            firstBefore,
            secondBefore,
            first.outcome.toEloScore()
        )

        connection.prepareStatement("UPDATE player_stats SET elo_rating = ?, updated_at = ? WHERE user_id = ?").use { statement ->
            listOf(first.playerId to firstAfter, second.playerId to secondAfter).forEach { (playerId, rating) ->
                statement.setInt(1, rating)
                statement.setTimestamp(2, now)
                statement.setObject(3, UUID.fromString(playerId))
                statement.addBatch()
            }
            statement.executeBatch()
        }
        connection.prepareStatement(
            """
            INSERT INTO rating_history (match_id, user_id, rating_before, rating_after, rating_change, created_at)
            VALUES (?, ?, ?, ?, ?, ?)
            """.trimIndent()
        ).use { statement ->
            listOf(
                Triple(first, firstBefore, firstAfter),
                Triple(second, secondBefore, secondAfter)
            ).forEach { (player, before, after) ->
                statement.setObject(1, UUID.fromString(match.matchId))
                statement.setObject(2, UUID.fromString(player.playerId))
                statement.setInt(3, before)
                statement.setInt(4, after)
                statement.setInt(5, after - before)
                statement.setTimestamp(6, now)
                statement.addBatch()
            }
            statement.executeBatch()
        }
        updateSeasonRatings(connection, match)
    }

    private fun MatchOutcome.toEloScore(): Double = when (this) {
        MatchOutcome.WIN -> 1.0
        MatchOutcome.DRAW -> 0.5
        MatchOutcome.LOSS -> 0.0
    }

    private fun expectedScore(rating: Int, opponentRating: Int): Double =
        1.0 / (1.0 + 10.0.pow((opponentRating - rating) / 400.0))

    private fun updatedEloRatings(firstBefore: Int, secondBefore: Int, firstScore: Double): Pair<Int, Int> {
        val firstExpected = expectedScore(firstBefore, secondBefore)
        val firstChange = kotlin.math.round(ELO_K_FACTOR * (firstScore - firstExpected)).toInt()
        val firstAfter = (firstBefore + firstChange).coerceAtLeast(MIN_ELO)
        val secondAfter = (secondBefore - (firstAfter - firstBefore)).coerceAtLeast(MIN_ELO)
        return firstAfter to secondAfter
    }

    private fun calculateSelectionMetrics(match: CompletedMatch): Map<String, SelectionMetrics> {
        val metrics = match.players.associate { it.playerId to SelectionMetrics() }.toMutableMap()
        var targetAvailableAtMillis = match.startedAtMillis
        match.events.sortedBy(MatchSelectionEvent::sequence).forEach { event ->
            val current = metrics.getOrPut(event.playerId) { SelectionMetrics() }
            when (event.result) {
                SelectionResult.REJECTED -> current.wrong++
                SelectionResult.ACCEPTED -> {
                    current.correct++
                    current.reactionTimeTotalMillis +=
                        (event.occurredAtMillis - targetAvailableAtMillis).coerceAtLeast(0L)
                    current.reactionSamples++
                    targetAvailableAtMillis = event.occurredAtMillis
                }
            }
        }
        return metrics
    }

    private fun unlockAchievements(connection: Connection, match: CompletedMatch) {
        val occurredAt = Instant.ofEpochMilli(match.endedAtMillis)
        val matchId = UUID.fromString(match.matchId)
        match.players.forEach { player ->
            if (player.intentionalLeave) return@forEach
            val playerId = UUID.fromString(player.playerId)
            val candidates = completedAchievementCodes(
                progress = achievementProgress(connection, playerId),
                eligibleCodes = MATCH_ACHIEVEMENT_CODES
            )
            grantNewAchievements(connection, playerId, candidates, occurredAt, matchId)
            grantNewAchievements(
                connection = connection,
                userId = playerId,
                candidates = completedAchievementCodes(
                    achievementProgress(connection, playerId),
                    PROGRESSION_ACHIEVEMENT_CODES
                ),
                occurredAt = occurredAt,
                matchId = matchId
            )
        }
    }

    /**
     * ADR 0003: a bot match pays half the casual reward (counted against today's casual cap through its MATCH wallet
     * row), unlocks level/gold achievements, advances missions and may drop an event card at the loss chance. It never
     * writes match_players/match_events, win/loss stats, Elo, clan trophies or referral progress.
     */
    private fun settleBotMatch(connection: Connection, match: CompletedMatch) {
        check(match.matchType == MatchType.CASUAL) { "Bot matches are casual" }
        val occurredAt = Instant.ofEpochMilli(match.endedAtMillis)
        // Missions read player_stats (win streak); a capped first match must still find the row.
        match.players.forEach { player ->
            connection.prepareStatement("INSERT INTO player_stats (user_id, updated_at) VALUES (?, ?) ON CONFLICT (user_id) DO NOTHING").use {
                it.setObject(1, UUID.fromString(player.playerId)); it.setTimestamp(2, match.endedAtMillis.toTimestamp()); it.executeUpdate()
            }
        }
        val rewarded = match.players.mapNotNull { player ->
            val reward = RewardEconomy.matchReward(MatchType.CASUAL, player.outcome, player.intentionalLeave,
                com.hienthai.fastowin.protocol.MatchRewardEventSnapshot(), clanLevel = match.clanLevels[player.playerId] ?: 0,
                capped = player.rewardCapped, botMatch = true)
            if (reward.gold == 0 && reward.xp == 0) null else player to reward
        }
        rewarded.forEach { (player, reward) ->
            val userId = UUID.fromString(player.playerId)
            connection.prepareStatement(
                """
                INSERT INTO player_stats (user_id, experience_points, gold, updated_at) VALUES (?, ?, ?, ?)
                ON CONFLICT (user_id) DO UPDATE SET
                    experience_points = player_stats.experience_points + EXCLUDED.experience_points,
                    gold = player_stats.gold + EXCLUDED.gold,
                    updated_at = EXCLUDED.updated_at
                """.trimIndent()
            ).use { statement ->
                statement.setObject(1, userId)
                statement.setInt(2, reward.xp)
                statement.setInt(3, reward.gold)
                statement.setTimestamp(4, match.endedAtMillis.toTimestamp())
                statement.executeUpdate()
            }
            connection.prepareStatement(
                """
                INSERT INTO wallet_transactions (id, user_id, source_type, source_id, gold_delta, gems_delta, xp_delta, created_at)
                VALUES (?, ?, 'MATCH', ?, ?, 0, ?, ?)
                ON CONFLICT (user_id, source_type, source_id) DO NOTHING
                """.trimIndent()
            ).use { statement ->
                statement.setObject(1, UUID.randomUUID())
                statement.setObject(2, userId)
                statement.setString(3, match.matchId)
                statement.setInt(4, reward.gold)
                statement.setInt(5, reward.xp)
                statement.setTimestamp(6, match.endedAtMillis.toTimestamp())
                statement.executeUpdate()
            }
            grantNewAchievements(connection, userId,
                completedAchievementCodes(achievementProgress(connection, userId), PROGRESSION_ACHIEVEMENT_CODES), occurredAt, null)
        }
        updateMissions(connection, match)
        JdbcCardEventStore(connection).isolated("bot match ${match.matchId}") { recordMatch(match, tournamentMatch = false) }
    }

    private fun updateMissions(connection: Connection, match: CompletedMatch) {
        val metricsByPlayer = calculateSelectionMetrics(match)
        val store = JdbcMissionStore(connection)
        // Clan mission rows are locked in clan_id order in every match, so two matches cannot wait on each other.
        for (player in playersByClan(connection, match)) {
            val metrics = metricsByPlayer[player.playerId] ?: SelectionMetrics()
            store.record(MissionProgressEvent("match:${match.matchId}",player.playerId,match.endedAtMillis,
                matchType=match.matchType,played=true,won=player.outcome==MatchOutcome.WIN,
                correct=metrics.correct,wrong=metrics.wrong,perfectWin=player.isPerfectWinner(metrics),
                winStreak=currentWinStreak(connection,player.playerId),intentionalLeave=player.intentionalLeave,
                playedSeconds=matchPlayTimeSeconds(match.startedAtMillis,match.endedAtMillis,metrics.correct,player.intentionalLeave)))
        }
    }
    private fun currentWinStreak(connection: Connection, playerId: String): Int =
        connection.prepareStatement("SELECT current_win_streak FROM player_stats WHERE user_id = ?").use { statement ->
            statement.setObject(1, UUID.fromString(playerId))
            statement.executeQuery().use { result ->
                check(result.next()) { "Missing player stats for $playerId" }
                result.getInt("current_win_streak")
            }
        }

    private data class SelectionMetrics(
        var correct: Int = 0,
        var wrong: Int = 0,
        var reactionTimeTotalMillis: Long = 0,
        var reactionSamples: Int = 0
    )

    private fun CompletedMatchPlayer.isPerfectWinner(metrics: SelectionMetrics): Boolean =
        qualifiesForPerfectGame(outcome, metrics.correct, metrics.wrong)

    private fun Long.toTimestamp(): Timestamp = Timestamp.from(Instant.ofEpochMilli(this))

    private fun updateClanTrophies(connection: Connection, match: CompletedMatch) {
        if (match.matchType != MatchType.RANKED) return

        // Same clan_id order as updateMissions; within one clan the original player order is kept.
        for (player in playersByClan(connection, match)) {
            val isWinner = player.outcome == MatchOutcome.WIN
            val isDraw = player.outcome == MatchOutcome.DRAW
            
            if (isDraw) continue
            
            val trophiesChange = if (isWinner) 5 else -2

            val userUuid = UUID.fromString(player.playerId)
            
            var clanId: UUID? = null
            connection.prepareStatement("SELECT clan_id FROM clan_members WHERE user_id = ?").use {
                it.setObject(1, userUuid)
                it.executeQuery().use { rs ->
                    if (rs.next()) {
                        rs.getString("clan_id")?.let { id -> clanId = UUID.fromString(id) }
                    }
                }
            }
            
            if (clanId != null) {
                // Update Clan Trophies
                connection.prepareStatement("UPDATE clans SET trophies = GREATEST(0, trophies + ?) WHERE id = ?").use {
                    it.setInt(1, trophiesChange)
                    it.setObject(2, clanId)
                    it.executeUpdate()
                }
                

            }
        }
    }

    /**
     * ADR 0004: each rewarded match adds clan experience to the player's clan, up to
     * [ClanPerks.MATCH_EXPERIENCE_DAILY_CAP] a player and Vietnam day. Only a clan the player was already in when the
     * match started (its level was frozen then) gets it; test accounts never add any. Runs once per match because
     * `insertMatch` only lets a match through once. Clans are locked in clan_id order, like missions and trophies.
     */
    private fun creditClanExperience(connection: Connection, match: CompletedMatch): ClanMatchEvents {
        val localDay = dailyCheckInDate(Instant.ofEpochMilli(match.endedAtMillis))
        val day = java.sql.Date.valueOf(localDay)
        val dayStart = java.sql.Timestamp.from(localDay.atStartOfDay(DAILY_CHECK_IN_ZONE).toInstant())
        val now = match.endedAtMillis.toTimestamp()
        val levelUps = mutableMapOf<String, Int>()
        val chestsReady = mutableMapOf<String, List<String>>()
        playersByClan(connection, match).forEach { player ->
            if ((match.clanLevels[player.playerId] ?: 0) <= 0 || player.rewardCapped) return@forEach
            val amount = RewardEconomy.clanMatchExperience(player.outcome, player.intentionalLeave, match.botMatch, match.tournamentMatch)
            if (amount <= 0) return@forEach
            val userId = UUID.fromString(player.playerId)
            val clanId = connection.prepareStatement(
                """
                SELECT m.clan_id FROM clan_members m JOIN users u ON u.id = m.user_id
                WHERE m.user_id = ? AND m.joined_at <= ? AND NOT u.is_test_account
                """.trimIndent()
            ).use { statement ->
                statement.setObject(1, userId)
                statement.setTimestamp(2, match.startedAtMillis.toTimestamp())
                statement.executeQuery().use { if (it.next()) it.getObject(1, UUID::class.java) else null }
            } ?: return@forEach
            val (experience, levelBefore) = connection.prepareStatement("SELECT experience_points, level FROM clans WHERE id = ? FOR UPDATE").use { statement ->
                statement.setObject(1, clanId)
                statement.executeQuery().use { if (it.next()) it.getLong(1) to it.getInt(2) else null }
            } ?: return@forEach
            val firstMatchToday = connection.prepareStatement(
                "SELECT NOT EXISTS (SELECT 1 FROM clan_match_experience WHERE clan_id = ? AND user_id = ? AND day = ?)"
            ).use { statement ->
                statement.setObject(1, clanId); statement.setObject(2, userId); statement.setDate(3, day)
                statement.executeQuery().use { it.next(); it.getBoolean(1) }
            }
            val earnedToday = connection.prepareStatement(
                "SELECT COALESCE(SUM(amount), 0) FROM clan_match_experience WHERE user_id = ? AND day = ?"
            ).use { statement ->
                statement.setObject(1, userId); statement.setDate(2, day)
                statement.executeQuery().use { it.next(); it.getInt(1) }
            }
            val added = amount.coerceAtMost((ClanPerks.MATCH_EXPERIENCE_DAILY_CAP - earnedToday).coerceAtLeast(0))
            // The row is written even at the cap: it also records "played a rewarded match for this clan today".
            connection.prepareStatement(
                """
                INSERT INTO clan_match_experience (clan_id, user_id, day, amount, updated_at) VALUES (?, ?, ?, ?, ?)
                ON CONFLICT (clan_id, day, user_id) DO UPDATE SET
                    amount = clan_match_experience.amount + EXCLUDED.amount, updated_at = EXCLUDED.updated_at
                """.trimIndent()
            ).use { statement ->
                statement.setObject(1, clanId); statement.setObject(2, userId); statement.setDate(3, day)
                statement.setInt(4, added); statement.setTimestamp(5, now)
                statement.executeUpdate()
            }
            // The chest opens the moment the played count reaches the requirement; announce it once, on that match.
            if (firstMatchToday && ClanPerks.forLevel(maxOf(levelBefore, levelUps[clanId.toString()] ?: 0)).chestUnlocked) {
                chestReadyRecipients(connection, clanId, day, dayStart)?.let { chestsReady[clanId.toString()] = it }
            }
            if (added == 0) return@forEach
            val newExperience = experience + added
            val newLevel = ClanProgression.levelForExperience(newExperience)
            if (newLevel > levelBefore) levelUps[clanId.toString()] = newLevel
            connection.prepareStatement(
                """
                UPDATE clans SET experience_points = ?, level = ?,
                    level_reached_at = CASE WHEN level < ? THEN CURRENT_TIMESTAMP ELSE level_reached_at END
                WHERE id = ?
                """.trimIndent()
            ).use { statement ->
                statement.setLong(1, newExperience); statement.setInt(2, newLevel); statement.setInt(3, newLevel)
                statement.setObject(4, clanId)
                check(statement.executeUpdate() == 1)
            }
        }
        return ClanMatchEvents(levelUps, chestsReady)
    }

    /**
     * Members who can open today's chest when the played count has just reached the requirement, else null:
     * they played today and joined before the day began (the same rule as the chest card).
     */
    private fun chestReadyRecipients(connection: Connection, clanId: UUID, day: java.sql.Date, dayStart: java.sql.Timestamp): List<String>? {
        val memberCount = connection.prepareStatement("SELECT count(*) FROM clan_members WHERE clan_id = ?").use { statement ->
            statement.setObject(1, clanId)
            statement.executeQuery().use { it.next(); it.getInt(1) }
        }
        val played = connection.prepareStatement(
            """
            SELECT e.user_id, m.joined_at < ? FROM clan_match_experience e
            JOIN clan_members m ON m.clan_id = e.clan_id AND m.user_id = e.user_id
            WHERE e.clan_id = ? AND e.day = ?
            """.trimIndent()
        ).use { statement ->
            statement.setTimestamp(1, dayStart); statement.setObject(2, clanId); statement.setDate(3, day)
            statement.executeQuery().use { result -> buildList { while (result.next()) add(result.getString(1) to result.getBoolean(2)) } }
        }
        if (played.size != ClanPerks.chestRequiredPlayers(memberCount)) return null
        return played.filter { it.second }.map { it.first }
    }

    /** Players sorted by their clan id (no clan first); stable, so a clan's own players keep match order. */
    private fun playersByClan(connection: Connection, match: CompletedMatch): List<CompletedMatchPlayer> {
        val clans = connection.prepareStatement("SELECT user_id, clan_id FROM clan_members WHERE user_id = ANY(?)").use { statement ->
            statement.setArray(1, connection.createArrayOf("uuid", match.players.map { UUID.fromString(it.playerId) }.toTypedArray()))
            statement.executeQuery().use { rows -> buildMap { while (rows.next()) put(rows.getString(1), rows.getString(2)) } }
        }
        return match.players.sortedBy { clans[it.playerId] ?: "" }
    }

    private companion object {
        const val ELO_K_FACTOR = 32.0
        const val MIN_ELO = 100
        const val SEASON_INITIAL_RATING = 1_000
    }
}

internal fun qualifiesForPerfectGame(
    outcome: MatchOutcome,
    correctSelections: Int,
    wrongSelections: Int
): Boolean = outcome == MatchOutcome.WIN && correctSelections > 0 && wrongSelections == 0

internal fun qualifiesForSpeed50(
    outcome: MatchOutcome,
    correctSelections: Int,
    matchDurationMillis: Long
): Boolean =
    outcome == MatchOutcome.WIN &&
        correctSelections >= 50 &&
        matchDurationMillis <= 30_000L
