package com.hienthai.fastowin.server

import com.hienthai.fastowin.server.admin.TestAccountPack
import com.hienthai.fastowin.server.analytics.AnalyticsFacts
import com.hienthai.fastowin.server.avatars.builtInAvatarFrames
import com.hienthai.fastowin.server.avatars.loadAvatarFrameDefinitions
import com.hienthai.fastowin.server.titles.builtInTitles
import com.hienthai.fastowin.server.titles.loadManagedTitles
import com.hienthai.fastowin.server.cardevents.JdbcCardEventStore
import com.hienthai.fastowin.server.missions.*

import com.hienthai.fastowin.protocol.MatchHistoryOutcome
import com.hienthai.fastowin.protocol.MatchHistorySnapshot
import com.hienthai.fastowin.protocol.MatchRewardBreakdown
import com.hienthai.fastowin.protocol.ProtocolJson
import kotlinx.serialization.decodeFromString
import com.hienthai.fastowin.protocol.AchievementSnapshot
import com.hienthai.fastowin.protocol.PlayerProfileSnapshot
import com.hienthai.fastowin.protocol.PlayerStatisticsSnapshot
import com.hienthai.fastowin.protocol.GameModeStatisticsSnapshot
import com.hienthai.fastowin.protocol.ProtocolGameMode
import com.hienthai.fastowin.protocol.MatchType
import com.hienthai.fastowin.protocol.rankedTierFor
import com.hienthai.fastowin.protocol.MatchDetailSnapshot
import com.hienthai.fastowin.protocol.MatchEventSnapshot
import com.hienthai.fastowin.protocol.CosmeticSnapshot
import com.hienthai.fastowin.protocol.CosmeticType
import com.hienthai.fastowin.protocol.DailyCheckInRewardSnapshot
import com.hienthai.fastowin.protocol.DailyCheckInSnapshot
import com.hienthai.fastowin.protocol.DAILY_CHECK_IN_AVATAR_ID
import com.hienthai.fastowin.protocol.DAILY_CHECK_IN_AVATAR_TARGET
import com.hienthai.fastowin.protocol.DAILY_CHECK_IN_FRAME_TARGET
import com.hienthai.fastowin.protocol.DAILY_CHECK_IN_TITLE_TARGET
import com.hienthai.fastowin.protocol.MissionSnapshot
import com.hienthai.fastowin.protocol.MissionDifficulty
import com.hienthai.fastowin.protocol.PlayerProgressionSnapshot
import com.hienthai.fastowin.protocol.PushNotificationCategory
import com.hienthai.fastowin.protocol.PushPreferencesSnapshot
import com.hienthai.fastowin.protocol.WalletTransactionSnapshot
import com.hienthai.fastowin.protocol.SeasonSnapshot
import com.hienthai.fastowin.protocol.SeasonRewardReceiptSnapshot
import com.hienthai.fastowin.protocol.SeasonHistoryEntrySnapshot
import com.hienthai.fastowin.protocol.SeasonCosmeticRewardSnapshot
import com.hienthai.fastowin.protocol.SeasonTierRewardSnapshot
import com.hienthai.fastowin.protocol.RankedTier
import com.hienthai.fastowin.protocol.STANDARD_SEASON_TIER_REWARDS
import com.hienthai.fastowin.protocol.SHOP_ITEMS
import com.hienthai.fastowin.protocol.GoldExchangeOffer
import com.hienthai.fastowin.protocol.GoldExchangeStatus
import com.hienthai.fastowin.protocol.FRAME_CATALOG
import com.hienthai.fastowin.protocol.TITLE_CATALOG
import com.hienthai.fastowin.protocol.seasonCosmeticReward
import com.hienthai.fastowin.protocol.seasonTierRewards
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.sql.Date
import java.sql.Connection
import java.time.Clock
import java.time.LocalDate
import java.util.UUID
import javax.sql.DataSource

class PostgresPlayerProfileRepository(
    private val dataSource: DataSource,
    private val clock: Clock = Clock.system(DAILY_CHECK_IN_ZONE)
) : PlayerProfileRepository {
    override suspend fun findAppearance(playerId: String): PlayerAppearance? = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                """
                SELECT p.avatar_url, COALESCE(s.equipped_frame_id, 'frame_default') AS frame_id
                FROM profiles p
                LEFT JOIN player_stats s ON s.user_id = p.user_id
                WHERE p.user_id = ?
                """.trimIndent()
            ).use { statement ->
                statement.setObject(1, UUID.fromString(playerId))
                statement.executeQuery().use { result ->
                    if (!result.next()) null else PlayerAppearance(
                        avatarId = result.getString("avatar_url"),
                        frameId = result.getString("frame_id")
                    )
                }
            }
        }
    }

    override suspend fun findByPlayerCode(playerCode: String): PlayerProfileSnapshot? = withContext(Dispatchers.IO) {
        val userId = dataSource.connection.use { connection ->
            connection.prepareStatement("SELECT user_id FROM profiles WHERE player_code = ?").use { statement ->
                statement.setString(1, playerCode)
                statement.executeQuery().use { result ->
                    if (result.next()) result.getString("user_id") else null
                }
            }
        }
        if (userId != null) findByPlayerId(userId) else null
    }

    override suspend fun findByPlayerId(playerId: String): PlayerProfileSnapshot? = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            val userId = UUID.fromString(playerId)
            val base = connection.prepareStatement(
                """
                SELECT p.display_name, p.player_code, p.avatar_url,
                       COALESCE(s.total_matches, 0) AS total_matches,
                       COALESCE(s.wins, 0) AS wins,
                       COALESCE(s.losses, 0) AS losses,
                       COALESCE(s.draws, 0) AS draws,
                       COALESCE(s.highest_score, 0) AS highest_score,
                       COALESCE(s.current_win_streak, 0) AS current_win_streak,
                       COALESCE(s.best_win_streak, 0) AS best_win_streak,
                       COALESCE(s.correct_selections, 0) AS correct_selections,
                       COALESCE(s.wrong_selections, 0) AS wrong_selections,
                       COALESCE(s.elo_rating, 1000) AS elo_rating,
                       CASE WHEN COALESCE(s.reaction_samples, 0) = 0 THEN 0
                            ELSE s.reaction_time_total_ms / s.reaction_samples END AS average_reaction_ms,
                       u.push_room_invitations_enabled,
                       u.push_tournament_invitations_enabled,
                       u.push_mission_rewards_enabled,
                       u.push_daily_check_in_enabled,
                       u.push_friend_activity_enabled,
                       u.push_tournament_reminders_enabled,
                       u.push_gifts_enabled,
                       u.push_season_updates_enabled,
                       u.push_clan_activity_enabled,
                       u.push_card_events_enabled,
                       cm.clan_id, c.name AS clan_name
                FROM profiles p
                JOIN users u ON u.id = p.user_id
                LEFT JOIN player_stats s ON s.user_id = p.user_id
                LEFT JOIN clan_members cm ON cm.user_id = p.user_id
                LEFT JOIN clans c ON c.id = cm.clan_id
                WHERE p.user_id = ?
                """.trimIndent()
            ).use { statement ->
                statement.setObject(1, userId)
                statement.executeQuery().use { result ->
                    if (!result.next()) return@withContext null
                    PlayerProfileSnapshot(
                        userId = playerId,
                        displayName = result.getString("display_name"),
                        playerCode = result.getString("player_code"),
                        avatarId = result.getString("avatar_url"),
                        statistics = PlayerStatisticsSnapshot(
                            totalMatches = result.getInt("total_matches"),
                            wins = result.getInt("wins"),
                            losses = result.getInt("losses"),
                            draws = result.getInt("draws"),
                            highestScore = result.getInt("highest_score"),
                            currentWinStreak = result.getInt("current_win_streak"),
                            bestWinStreak = result.getInt("best_win_streak"),
                            correctSelections = result.getInt("correct_selections"),
                            wrongSelections = result.getInt("wrong_selections"),
                            averageReactionMillis = result.getLong("average_reaction_ms"),
                            eloRating = result.getInt("elo_rating")
                        ),
                        clanId = result.getString("clan_id"),
                        clanName = result.getString("clan_name"),
                        pushPreferences = PushPreferencesSnapshot(
                            roomInvitationsEnabled = result.getBoolean("push_room_invitations_enabled"),
                            tournamentInvitationsEnabled = result.getBoolean("push_tournament_invitations_enabled"),
                            missionRewardsEnabled = result.getBoolean("push_mission_rewards_enabled"),
                            dailyCheckInEnabled = result.getBoolean("push_daily_check_in_enabled"),
                            friendActivityEnabled = result.getBoolean("push_friend_activity_enabled"),
                            tournamentRemindersEnabled = result.getBoolean("push_tournament_reminders_enabled"),
                            giftsEnabled = result.getBoolean("push_gifts_enabled"),
                            seasonUpdatesEnabled = result.getBoolean("push_season_updates_enabled"),
                            clanActivityEnabled = result.getBoolean("push_clan_activity_enabled"),
                            cardEventsEnabled = result.getBoolean("push_card_events_enabled")
                        )
                    )
                }
            }

            val recentMatches = connection.prepareStatement(
                legacyFallback("""
                SELECT m.id, m.room_id, opponent.user_id AS opponent_user_id, m.room_name, m.game_mode, m.match_type, m.ended_at,
                       mine.score AS player_score, mine.outcome, mine.reward_breakdown::text AS reward_breakdown,
                       COALESCE(rh.rating_change, 0) AS elo_change,
                       COALESCE(opponent.display_name, 'Đối thủ') AS opponent_name,
                       COALESCE(opponent.score, 0) AS opponent_score
                FROM match_players mine
                JOIN matches m ON m.id = mine.match_id
                LEFT JOIN rating_history rh ON rh.match_id = mine.match_id AND rh.user_id = mine.user_id
                LEFT JOIN match_players opponent ON opponent.match_id = mine.match_id AND opponent.user_id <> mine.user_id
                WHERE mine.user_id = ?
                ORDER BY m.ended_at DESC
                LIMIT 20
                """).trimIndent()
            ).use { statement ->
                statement.setObject(1, userId)
                statement.executeQuery().use { result ->
                    buildList {
                        while (result.next()) add(
                            MatchHistorySnapshot(
                                matchId = result.getObject("id", UUID::class.java).toString(),
                                roomName = result.getString("room_name"),
                                gameMode = ProtocolGameMode.valueOf(result.getString("game_mode")),
                                opponentName = result.getString("opponent_name"),
                                roomId = result.getObject("room_id", UUID::class.java)?.toString(),
                                opponentUserId = result.getObject("opponent_user_id", UUID::class.java)?.toString(),
                                playerScore = result.getInt("player_score"),
                                opponentScore = result.getInt("opponent_score"),
                                outcome = MatchHistoryOutcome.valueOf(result.getString("outcome")),
                                endedAtEpochMillis = result.getTimestamp("ended_at").time,
                                eloChange = result.getInt("elo_change"),
                                matchType = MatchType.valueOf(result.getString("match_type")),
                                rewardBreakdown = result.getString("reward_breakdown")?.let { ProtocolJson.decodeFromString<MatchRewardBreakdown>(it) }
                            )
                        )
                    }
                }
            }
            val modeStatistics = connection.prepareStatement(
                """
                SELECT m.game_mode,
                       COUNT(*) AS total_matches,
                       COUNT(*) FILTER (WHERE mine.outcome = 'WIN') AS wins,
                       COUNT(*) FILTER (WHERE mine.outcome = 'LOSS') AS losses,
                       COUNT(*) FILTER (WHERE mine.outcome = 'DRAW') AS draws,
                       COALESCE(MAX(mine.score), 0) AS highest_score,
                       COALESCE(ROUND(AVG(mine.score)), 0) AS average_score
                FROM match_players mine
                JOIN matches m ON m.id = mine.match_id
                WHERE mine.user_id = ?
                GROUP BY m.game_mode
                """.trimIndent()
            ).use { statement ->
                statement.setObject(1, userId)
                statement.executeQuery().use { result ->
                    buildList {
                        while (result.next()) add(
                            GameModeStatisticsSnapshot(
                                gameMode = ProtocolGameMode.valueOf(result.getString("game_mode")),
                                totalMatches = result.getInt("total_matches"),
                                wins = result.getInt("wins"),
                                losses = result.getInt("losses"),
                                draws = result.getInt("draws"),
                                highestScore = result.getInt("highest_score"),
                                averageScore = result.getInt("average_score")
                            )
                        )
                    }
                }
            }
            val achievementProgress = achievementProgress(connection, userId)
            val achievements = connection.prepareStatement(
                """
                SELECT a.code, a.title, a.description, a.difficulty, a.target,
                       a.reward_xp, a.reward_gold, a.reward_gems, a.frame_id, a.title_id,
                       ua.unlocked_at
                FROM achievements a
                LEFT JOIN user_achievements ua
                  ON ua.achievement_code = a.code AND ua.user_id = ?
                WHERE a.is_active = TRUE
                ORDER BY a.sort_order
                """.trimIndent()
            ).use { statement ->
                statement.setObject(1, userId)
                statement.executeQuery().use { result ->
                    buildList {
                        while (result.next()) {
                            val code = result.getString("code")
                            val definition = achievementDefinition(code)
                            val unlockedAt = result.getTimestamp("unlocked_at")
                            val target = result.getInt("target")
                            add(
                                AchievementSnapshot(
                                    code = code,
                                    title = result.getString("title"),
                                    description = result.getString("description"),
                                    unlockedAtEpochMillis = unlockedAt?.time ?: 0L,
                                    unlocked = unlockedAt != null,
                                    progress = if (unlockedAt != null) target else achievementProgress.getOrDefault(code, 0),
                                    target = target,
                                    difficulty = MissionDifficulty.valueOf(result.getString("difficulty")),
                                    rewardXp = result.getInt("reward_xp"),
                                    rewardGold = result.getInt("reward_gold"),
                                    rewardGems = result.getInt("reward_gems"),
                                    frameId = result.getString("frame_id"),
                                    titleId = result.getString("title_id"),
                                    titleKey = definition?.titleKey,
                                    descriptionKey = definition?.descriptionKey
                                )
                            )
                        }
                    }
                }
            }
            val historicalAchievementCodes = connection.prepareStatement(
                "SELECT achievement_code FROM user_achievements WHERE user_id = ?"
            ).use { statement ->
                statement.setObject(1, userId)
                statement.executeQuery().use { result ->
                    buildSet {
                        while (result.next()) add(result.getString("achievement_code"))
                    }
                }
            }
            val progressionRow = connection.prepareStatement(
                """
                SELECT COALESCE(experience_points, 0) AS experience_points,
                       COALESCE(gold, 0) AS gold,
                       COALESCE(gems, 0) AS gems,
                       COALESCE(equipped_frame_id, 'frame_default') AS equipped_frame_id,
                       COALESCE(equipped_title_id, 'title_rookie') AS equipped_title_id,
                       COALESCE(equipped_card_back_id, 'card_back_default') AS equipped_card_back_id,
                       COALESCE(equipped_board_skin_id, 'board_skin_default') AS equipped_board_skin_id,
                       COALESCE(current_daily_check_in_streak, 0) AS current_daily_check_in_streak,
                       COALESCE(best_daily_check_in_streak, 0) AS best_daily_check_in_streak,
                       COALESCE(total_daily_check_ins, 0) AS total_daily_check_ins,
                       last_daily_check_in_date
                FROM player_stats
                WHERE user_id = ?
                """.trimIndent()
            ).use { statement ->
                statement.setObject(1, userId)
                statement.executeQuery().use { result ->
                    if (result.next()) {
                        ProgressionRow(
                            experiencePoints = result.getInt("experience_points"),
                            gold = result.getInt("gold"),
                            gems = result.getInt("gems"),
                            equippedFrameId = result.getString("equipped_frame_id"),
                            equippedTitleId = result.getString("equipped_title_id"),
                            equippedCardBackId = result.getString("equipped_card_back_id"),
                            equippedBoardSkinId = result.getString("equipped_board_skin_id"),
                            currentDailyCheckInStreak = result.getInt("current_daily_check_in_streak"),
                            bestDailyCheckInStreak = result.getInt("best_daily_check_in_streak"),
                            totalDailyCheckIns = result.getInt("total_daily_check_ins"),
                            lastDailyCheckInDate = result.getDate("last_daily_check_in_date")?.toLocalDate()
                        )
                    } else {
                        ProgressionRow()
                    }
                }
            }
            val checkInTime = clock.instant()
            val today = dailyCheckInDate(checkInTime)
            // Use this connection: nesting a repository connection can starve a busy pool during profile reads.
            connection.autoCommit = false
            val activeMissions = try {
                val missions = JdbcMissionStore(connection)
                missions.lock()
                missions.legacyDefinitions(playerId, today).also { connection.commit() }
            } catch (error: Throwable) {
                connection.rollback(); throw error
            } finally { connection.autoCommit = true }
            val activeDailyMissions = activeMissions.filter { it.period == MissionPeriod.DAILY }
            val activeWeeklyMissions = activeMissions.filter { it.period == MissionPeriod.WEEKLY }
            val recentCheckInRewards = connection.prepareStatement(
                """
                SELECT check_in_date, reward_gold, reward_xp, reward_gems
                FROM daily_check_ins
                WHERE user_id = ?
                  AND check_in_date >= ?
                  AND check_in_date <= ?
                ORDER BY check_in_date
                """.trimIndent()
            ).use { statement ->
                statement.setObject(1, userId)
                statement.setDate(2, Date.valueOf(today.minusMonths(11).withDayOfMonth(1)))
                statement.setDate(3, Date.valueOf(today))
                statement.executeQuery().use { result ->
                    buildMap {
                        while (result.next()) {
                            val date = result.getDate("check_in_date").toLocalDate().toString()
                            put(
                                date,
                                DailyCheckInRewardSnapshot(
                                    gold = result.getInt("reward_gold"),
                                    xp = result.getInt("reward_xp"),
                                    gems = result.getInt("reward_gems")
                                )
                            )
                        }
                    }
                }
            }
            val storedMissions = connection.prepareStatement(
                """
                SELECT mission_code, progress, target, reward_xp, reward_gold, reward_gems, claimed_at
                FROM user_missions
                WHERE user_id = ? AND period_start IN (?, ?)
                """.trimIndent()
            ).use { statement ->
                statement.setObject(1, userId)
                statement.setDate(2, Date.valueOf(today))
                statement.setDate(3, Date.valueOf(today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))))
                statement.executeQuery().use { result ->
                    buildMap {
                        while (result.next()) {
                            put(
                                result.getString("mission_code"),
                                StoredMission(
                                    progress = result.getInt("progress"),
                                    target = result.getInt("target"),
                                    rewardXp = result.getInt("reward_xp"),
                                    rewardGold = result.getInt("reward_gold"),
                                    rewardGems = result.getInt("reward_gems"),
                                    rewardClaimed = result.getTimestamp("claimed_at") != null
                                )
                            )
                        }
                    }
                }
            }

            val ownedCosmetics = connection.prepareStatement(
                """
                SELECT cosmetic_id, cosmetic_type FROM player_cosmetics WHERE user_id = ?
                """.trimIndent()
            ).use { statement ->
                statement.setObject(1, userId)
                statement.executeQuery().use { result ->
                    buildMap {
                        while (result.next()) {
                            put(
                                result.getString("cosmetic_id"),
                                CosmeticType.valueOf(result.getString("cosmetic_type"))
                            )
                        }
                    }
                }
            }
            fun mission(definition: MissionDefinition): MissionSnapshot {
                val stored = storedMissions[definition.code]
                val progress = (stored?.progress ?: 0).coerceAtMost(definition.target)
                return MissionSnapshot(
                    code = definition.code,
                    title = definition.title,
                    progress = progress,
                    target = definition.target,
                    completed = progress >= definition.target,
                    rewardXp = stored?.rewardXp ?: definition.rewardXp,
                    rewardGold = stored?.rewardGold ?: definition.rewardGold,
                    rewardGems = stored?.rewardGems ?: definition.rewardGems,
                    rewardClaimed = stored?.rewardClaimed == true,
                    difficulty = definition.difficulty,
                    titleKey = definition.titleKey.name
                )
            }
            val season = connection.prepareStatement(
                """
                SELECT s.season_number, s.name, s.ends_at, s.reward_description,
                       COALESCE(sr.rating, ?) AS rating,
                       COALESCE(sr.placement_matches, 0) AS placement_matches,
                       COALESCE(sr.peak_rating, ?) AS peak_rating
                FROM seasons s
                LEFT JOIN season_ratings sr ON sr.season_id = s.id AND sr.user_id = ?
                WHERE CURRENT_TIMESTAMP >= s.starts_at AND CURRENT_TIMESTAMP < s.ends_at
                ORDER BY s.starts_at DESC
                LIMIT 1
                """.trimIndent()
            ).use { statement ->
                statement.setInt(1, SEASON_INITIAL_RATING)
                statement.setInt(2, SEASON_INITIAL_RATING)
                statement.setObject(3, userId)
                statement.executeQuery().use { result ->
                    if (!result.next()) null else {
                        val rating = result.getInt("rating")
                        val placementMatches = result.getInt("placement_matches")
                        val seasonName = result.getString("name")
                        val seasonNumber = result.getInt("season_number")
                        val defaultName = defaultSeasonName(seasonNumber)
                        val rewardDescription = result.getString("reward_description")
                        val defaultReward = defaultSeasonRewardDescription()
                        SeasonSnapshot(
                            name = seasonName,
                            tier = if (placementMatches < PLACEMENT_MATCHES_REQUIRED) {
                                legacyFallback("Đang phân hạng")
                            } else {
                                ratingTier(rating)
                            },
                            rating = rating,
                            endsAtEpochMillis = result.getTimestamp("ends_at").time,
                            rewardDescription = rewardDescription,
                            placementMatchesPlayed = placementMatches,
                            peakRating = result.getInt("peak_rating"),
                            tierRewards = seasonTierRewards(seasonNumber, seasonName),
                            seasonNumber = seasonNumber,
                            nameKey = defaultName.key.name.takeIf { seasonName == defaultName.fallback },
                            nameArgs = defaultName.arguments.takeIf { seasonName == defaultName.fallback }.orEmpty(),
                            rewardDescriptionKey = defaultReward.key.name.takeIf {
                                rewardDescription == defaultReward.fallback
                            },
                            rewardDescriptionArgs = defaultReward.arguments.takeIf {
                                rewardDescription == defaultReward.fallback
                            }.orEmpty()
                        )
                    }
                }
            }
            val latestSeasonReward = connection.prepareStatement(
                """
                SELECT s.season_number, s.name, src.tier, src.peak_rating, src.reward_gold,
                       src.reward_gems, src.reward_cosmetic_id, src.reward_cosmetic_type,
                       src.awarded_at, src.viewed_at
                FROM season_reward_claims src
                JOIN seasons s ON s.id = src.season_id
                WHERE src.user_id = ?
                ORDER BY src.awarded_at DESC
                LIMIT 1
                """.trimIndent()
            ).use { statement ->
                statement.setObject(1, userId)
                statement.executeQuery().use { result ->
                    if (!result.next()) null else {
                        val seasonNumber = result.getInt("season_number")
                        val seasonName = result.getString("name")
                        val seasonNameMetadata = defaultSeasonNameMetadata(seasonNumber, seasonName)
                        val tier = com.hienthai.fastowin.protocol.RankedTier.valueOf(result.getString("tier"))
                        val cosmetic = storedSeasonCosmetic(
                            seasonNumber = seasonNumber,
                            seasonName = seasonName,
                            tier = tier,
                            cosmeticId = result.getString("reward_cosmetic_id"),
                            cosmeticType = CosmeticType.valueOf(result.getString("reward_cosmetic_type"))
                        )
                        SeasonRewardReceiptSnapshot(
                            seasonNumber = seasonNumber,
                            seasonName = seasonName,
                            tier = tier,
                            peakRating = result.getInt("peak_rating"),
                            gold = result.getInt("reward_gold"),
                            gems = result.getInt("reward_gems"),
                            awardedAtEpochMillis = result.getTimestamp("awarded_at").time,
                            cosmetic = cosmetic,
                            acknowledged = result.getTimestamp("viewed_at") != null,
                            seasonNameKey = seasonNameMetadata?.key?.name,
                            seasonNameArgs = seasonNameMetadata?.arguments.orEmpty()
                        )
                    }
                }
            }
            val seasonHistory = connection.prepareStatement(
                """
                SELECT s.season_number, s.name, s.ends_at,
                       sr.rating, sr.peak_rating, sr.matches_played, sr.placement_matches,
                       sla.final_rank,
                       src.tier, src.reward_gold, src.reward_gems,
                       src.reward_cosmetic_id, src.reward_cosmetic_type,
                       src.awarded_at, src.viewed_at
                FROM season_ratings sr
                JOIN seasons s ON s.id = sr.season_id
                LEFT JOIN season_leaderboard_archive sla
                  ON sla.season_id = sr.season_id AND sla.user_id = sr.user_id
                LEFT JOIN season_reward_claims src
                  ON src.season_id = sr.season_id AND src.user_id = sr.user_id
                WHERE sr.user_id = ?
                  AND s.ends_at <= CURRENT_TIMESTAMP
                ORDER BY s.season_number DESC
                LIMIT 50
                """.trimIndent()
            ).use { statement ->
                statement.setObject(1, userId)
                statement.executeQuery().use { result ->
                    buildList {
                        while (result.next()) {
                            val seasonNumber = result.getInt("season_number")
                            val seasonName = result.getString("name")
                            val seasonNameMetadata = defaultSeasonNameMetadata(seasonNumber, seasonName)
                            val finalRank = result.getInt("final_rank").takeUnless { result.wasNull() }
                            val tierName = result.getString("tier")
                            val reward = tierName?.let {
                                val tier = com.hienthai.fastowin.protocol.RankedTier.valueOf(it)
                                val cosmetic = storedSeasonCosmetic(
                                    seasonNumber = seasonNumber,
                                    seasonName = seasonName,
                                    tier = tier,
                                    cosmeticId = result.getString("reward_cosmetic_id"),
                                    cosmeticType = CosmeticType.valueOf(result.getString("reward_cosmetic_type"))
                                )
                                SeasonRewardReceiptSnapshot(
                                    seasonNumber = seasonNumber,
                                    seasonName = seasonName,
                                    tier = tier,
                                    peakRating = result.getInt("peak_rating"),
                                    gold = result.getInt("reward_gold"),
                                    gems = result.getInt("reward_gems"),
                                    awardedAtEpochMillis = result.getTimestamp("awarded_at").time,
                                    cosmetic = cosmetic,
                                    acknowledged = result.getTimestamp("viewed_at") != null,
                                    seasonNameKey = seasonNameMetadata?.key?.name,
                                    seasonNameArgs = seasonNameMetadata?.arguments.orEmpty()
                                )
                            }
                            add(
                                SeasonHistoryEntrySnapshot(
                                    seasonNumber = seasonNumber,
                                    seasonName = seasonName,
                                    endedAtEpochMillis = result.getTimestamp("ends_at").time,
                                    finalRating = result.getInt("rating"),
                                    peakRating = result.getInt("peak_rating"),
                                    finalRank = finalRank,
                                    matchesPlayed = result.getInt("matches_played"),
                                    placementMatchesPlayed = result.getInt("placement_matches"),
                                    placementMatchesRequired = PLACEMENT_MATCHES_REQUIRED,
                                    reward = reward,
                                    seasonNameKey = seasonNameMetadata?.key?.name,
                                    seasonNameArgs = seasonNameMetadata?.arguments.orEmpty()
                                )
                            )
                        }
                    }
                }
            }
            val seasonCosmetics = connection.prepareStatement(
                """
                SELECT s.season_number, s.name, src.tier, src.reward_cosmetic_id,
                       src.reward_cosmetic_type
                FROM season_reward_claims src
                JOIN seasons s ON s.id = src.season_id
                WHERE src.user_id = ?
                ORDER BY src.awarded_at DESC
                """.trimIndent()
            ).use { statement ->
                statement.setObject(1, userId)
                statement.executeQuery().use { result ->
                    buildList {
                        while (result.next()) {
                            val cosmeticId = result.getString("reward_cosmetic_id")
                            if (cosmeticId !in ownedCosmetics) continue
                            val type = CosmeticType.valueOf(result.getString("reward_cosmetic_type"))
                            val tier = com.hienthai.fastowin.protocol.RankedTier.valueOf(result.getString("tier"))
                            val reward = storedSeasonCosmetic(
                                seasonNumber = result.getInt("season_number"),
                                seasonName = result.getString("name"),
                                tier = tier,
                                cosmeticId = cosmeticId,
                                cosmeticType = type
                            )
                            add(OwnedSeasonCosmetic(cosmeticId, reward.name, type))
                        }
                    }
                }
            }
            val experiencePoints = progressionRow.experiencePoints
            val levelProgress = PlayerProgression.progress(experiencePoints)
            val level = levelProgress.level
            // Admin-created frames are unlocked only by an owned FRAME receipt (event reward, grant, backfill).
            val customFrames = connection.loadAvatarFrameDefinitions()
                .filter { it.id !in builtInAvatarFrames && ownedCosmetics[it.id] == CosmeticType.FRAME }
            // Admin titles count only once granted (player_cosmetics), e.g. by a card-event milestone.
            val ownedManagedTitles = connection.loadManagedTitles()
                .filter { it.id !in builtInTitles && ownedCosmetics[it.id] == CosmeticType.TITLE }
            val unlockedFrames = unlockedFrameIds(
                level,
                historicalAchievementCodes,
                progressionRow.totalDailyCheckIns
            ).toMutableSet().apply {
                addAll(FRAME_CATALOG.filter { ownedCosmetics[it.id] == CosmeticType.FRAME }.map { it.id })
                // Normally earned by progress; an owned receipt (internal test pack) also unlocks them.
                addAll(TestAccountPack.LEGACY_FRAMES.filter { ownedCosmetics[it] == CosmeticType.FRAME })
                addAll(seasonCosmetics.filter { it.type == CosmeticType.FRAME }.map { it.id })
                addAll(customFrames.map { it.id })
            }
            val unlockedTitles = unlockedTitleIds(
                base.statistics.wins,
                historicalAchievementCodes,
                progressionRow.bestDailyCheckInStreak
            ).toMutableSet().apply {
                addAll(TITLE_CATALOG.filter { ownedCosmetics[it.id] == CosmeticType.TITLE }.map { it.id })
                addAll(TestAccountPack.LEGACY_TITLES.filter { ownedCosmetics[it] == CosmeticType.TITLE })
                addAll(seasonCosmetics.filter { it.type == CosmeticType.TITLE }.map { it.id })
                addAll(ownedManagedTitles.map { it.id })
            }
            val unlockedAvatars = unlockedAvatarIds(progressionRow.totalDailyCheckIns)
            val equippedFrameId = progressionRow.equippedFrameId.takeIf(unlockedFrames::contains) ?: "frame_default"
            val equippedTitleId = progressionRow.equippedTitleId.takeIf(unlockedTitles::contains) ?: "title_rookie"
            val checkInDecision = dailyCheckInDecision(
                progressionRow.currentDailyCheckInStreak,
                progressionRow.lastDailyCheckInDate,
                today
            )
            val activeCheckInStreak = when (progressionRow.lastDailyCheckInDate) {
                today, today.minusDays(1) -> progressionRow.currentDailyCheckInStreak
                else -> 0
            }
            fun cosmetic(
                id: String,
                name: String,
                type: CosmeticType,
                unlocked: Boolean,
                equippedId: String?,
                nameKey: String? = null,
                unlockDescriptionKey: String? = null
            ) = CosmeticSnapshot(
                id = id,
                name = name,
                type = type,
                unlocked = unlocked,
                equipped = unlocked && id == equippedId,
                nameKey = nameKey,
                unlockDescriptionKey = unlockDescriptionKey
            )
            val legacyCosmetics = listOf(
                cosmetic("frame_default", legacyFallback("Khung cơ bản"), CosmeticType.FRAME, true, equippedFrameId),
                cosmetic("frame_bronze", legacyFallback("Khung Đồng"), CosmeticType.FRAME, "frame_bronze" in unlockedFrames, equippedFrameId),
                cosmetic("frame_silver", legacyFallback("Khung Bạc"), CosmeticType.FRAME, "frame_silver" in unlockedFrames, equippedFrameId),
                cosmetic("frame_gold", legacyFallback("Khung Vàng"), CosmeticType.FRAME, "frame_gold" in unlockedFrames, equippedFrameId),
                cosmetic("frame_perfect", legacyFallback("Khung Hoàn hảo"), CosmeticType.FRAME, "frame_perfect" in unlockedFrames, equippedFrameId),
                cosmetic("frame_persistent", legacyFallback("Khung Bền bỉ"), CosmeticType.FRAME, "frame_persistent" in unlockedFrames, equippedFrameId),
                cosmetic("title_rookie", legacyFallback("Tân binh"), CosmeticType.TITLE, true, equippedTitleId),
                cosmetic("title_champion", legacyFallback("Nhà vô địch"), CosmeticType.TITLE, "title_champion" in unlockedTitles, equippedTitleId),
                cosmetic("title_speed", legacyFallback("Tia chớp"), CosmeticType.TITLE, "title_speed" in unlockedTitles, equippedTitleId),
                cosmetic("title_diligent", legacyFallback("Chuyên cần"), CosmeticType.TITLE, "title_diligent" in unlockedTitles, equippedTitleId),
                cosmetic(
                    DAILY_CHECK_IN_AVATAR_ID,
                    legacyFallback("Ảnh đại diện Điểm danh"),
                    CosmeticType.AVATAR,
                    DAILY_CHECK_IN_AVATAR_ID in unlockedAvatars,
                    base.avatarId
                )
            )
            val catalogCosmetics = FRAME_CATALOG.map { definition ->
                cosmetic(
                    definition.id,
                    legacyFallback(definition.fallbackName),
                    definition.type,
                    definition.id in unlockedFrames,
                    equippedFrameId,
                    definition.nameKey,
                    definition.unlockDescriptionKey
                )
            } + TITLE_CATALOG.map { definition ->
                cosmetic(
                    definition.id,
                    legacyFallback(definition.fallbackName),
                    definition.type,
                    definition.id in unlockedTitles,
                    equippedTitleId,
                    definition.nameKey,
                    definition.unlockDescriptionKey
                )
            }
            val receiptCosmetics = seasonCosmetics.map { owned ->
                cosmetic(
                    owned.id,
                    owned.name,
                    owned.type,
                    unlocked = true,
                    equippedId = if (owned.type == CosmeticType.FRAME) equippedFrameId else equippedTitleId
                )
            } + SHOP_ITEMS.filter { it.id in ownedCosmetics }.map { owned ->
                cosmetic(
                    id = owned.id,
                    name = owned.name,
                    type = owned.type,
                    unlocked = true,
                    equippedId = when (owned.type) {
                        CosmeticType.CARD_BACK -> progressionRow.equippedCardBackId
                        CosmeticType.BOARD_SKIN -> progressionRow.equippedBoardSkinId
                        else -> null
                    }
                )
            }
            val managedCosmetics = customFrames.map {
                cosmetic(it.id, it.nameVi, CosmeticType.FRAME, unlocked = true, equippedId = equippedFrameId)
            } + ownedManagedTitles.map {
                // Apps from 1.0.28 replace this Vietnamese fallback with the catalog name for their language.
                cosmetic(it.id, it.nameVi, CosmeticType.TITLE, unlocked = true, equippedId = equippedTitleId)
            }
            val cosmetics = (legacyCosmetics + catalogCosmetics + receiptCosmetics + managedCosmetics)
                .distinctBy { it.type to it.id }
            base.copy(
                recentMatches = recentMatches,
                achievements = achievements,
                modeStatistics = modeStatistics,
                progression = PlayerProgressionSnapshot(
                    level = level,
                    experiencePoints = experiencePoints,
                    gold = progressionRow.gold,
                    gems = progressionRow.gems,
                    currentLevelExperience = levelProgress.currentExperience,
                    nextLevelExperience = levelProgress.nextLevelExperience,
                    dailyMissions = activeDailyMissions.map(::mission),
                    weeklyMissions = activeWeeklyMissions.map(::mission),
                    dailyCheckIn = DailyCheckInSnapshot(
                        claimedToday = checkInDecision.claimedToday,
                        cycleDay = checkInDecision.cycleDay,
                        todayRewardXp = checkInDecision.rewardXp,
                        todayRewardGold = checkInDecision.rewardGold,
                        todayRewardGems = checkInDecision.rewardGems,
                        nextRewardXp = nextDailyCheckInXpReward(checkInDecision.cycleDay),
                        nextRewardGold = nextDailyCheckInGoldReward(checkInDecision.cycleDay),
                        nextRewardGems = nextDailyCheckInGemReward(checkInDecision.cycleDay),
                        currentStreak = activeCheckInStreak,
                        bestStreak = progressionRow.bestDailyCheckInStreak,
                        totalCheckIns = progressionRow.totalDailyCheckIns,
                        lastCheckInDate = progressionRow.lastDailyCheckInDate?.toString(),
                        todayDate = today.toString(),
                        historyDates = recentCheckInRewards.keys.toList(),
                        nextResetAtEpochMillis = nextDailyCheckInReset(today),
                        serverTimeEpochMillis = checkInTime.toEpochMilli(),
                        historyRewards = recentCheckInRewards
                    ),
                    cosmetics = cosmetics,
                    season = season,
                    latestSeasonReward = latestSeasonReward,
                    seasonHistory = seasonHistory
                )
            )
        }
    }

    override suspend fun settleCompletedSeasonRewards(playerId: String): Boolean = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.autoCommit = false
            try {
                val userId = UUID.fromString(playerId)
                val userExists = connection.prepareStatement("SELECT 1 FROM users WHERE id = ? FOR UPDATE").use { statement ->
                    statement.setObject(1, userId)
                    statement.executeQuery().use { it.next() }
                }
                if (!userExists) {
                    connection.rollback()
                    return@withContext false
                }
                connection.prepareStatement(
                    """
                    INSERT INTO player_stats (user_id, updated_at)
                    VALUES (?, CURRENT_TIMESTAMP)
                    ON CONFLICT (user_id) DO NOTHING
                    """.trimIndent()
                ).use { statement ->
                    statement.setObject(1, userId)
                    statement.executeUpdate()
                }

                val completedSeasons = connection.prepareStatement(
                    """
                    SELECT s.id, s.season_number, s.name, sr.peak_rating, sla.final_rank
                    FROM season_ratings sr
                    JOIN seasons s ON s.id = sr.season_id
                    LEFT JOIN season_leaderboard_archive sla
                      ON sla.season_id = s.id AND sla.user_id = sr.user_id
                    WHERE sr.user_id = ?
                      AND s.ends_at <= CURRENT_TIMESTAMP
                      AND sr.placement_matches >= ?
                      AND NOT EXISTS (
                          SELECT 1 FROM season_reward_claims src
                          WHERE src.season_id = s.id AND src.user_id = sr.user_id
                      )
                    ORDER BY s.ends_at ASC
                    """.trimIndent()
                ).use { statement ->
                    statement.setObject(1, userId)
                    statement.setInt(2, PLACEMENT_MATCHES_REQUIRED)
                    statement.executeQuery().use { result ->
                        buildList {
                            while (result.next()) add(
                                CompletedSeasonReward(
                                    seasonId = result.getObject("id", UUID::class.java),
                                    seasonNumber = result.getInt("season_number"),
                                    seasonName = result.getString("name"),
                                    peakRating = result.getInt("peak_rating"),
                                    finalRank = result.getInt("final_rank").takeUnless { result.wasNull() }
                                )
                            )
                        }
                    }
                }

                var totalGold = 0
                var totalGems = 0
                completedSeasons.forEach { completed ->
                    val reward = seasonRewardForPeakRating(completed.peakRating)
                    val cosmetic = seasonSettlementCosmetic(completed, reward.tier)
                    val inserted = connection.prepareStatement(
                        """
                        INSERT INTO season_reward_claims (
                            season_id, user_id, tier, peak_rating, reward_gold, reward_gems,
                            reward_cosmetic_id, reward_cosmetic_type
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                        ON CONFLICT (season_id, user_id) DO NOTHING
                        """.trimIndent()
                    ).use { statement ->
                        statement.setObject(1, completed.seasonId)
                        statement.setObject(2, userId)
                        statement.setString(3, reward.tier.name)
                        statement.setInt(4, completed.peakRating)
                        statement.setInt(5, reward.gold)
                        statement.setInt(6, reward.gems)
                        statement.setString(7, cosmetic.id)
                        statement.setString(8, cosmetic.type.name)
                        statement.executeUpdate() == 1
                    }
                    if (inserted) {
                        insertOwnedCosmetic(connection, userId, cosmetic.id, cosmetic.type)
                        if (completed.finalRank == 1) {
                            insertOwnedCosmetic(connection, userId, "title_speed_king", CosmeticType.TITLE)
                        }
                        insertWalletTransaction(
                            connection = connection,
                            userId = userId,
                            sourceType = "SEASON_REWARD",
                            sourceId = completed.seasonId.toString(),
                            gold = reward.gold,
                            gems = reward.gems,
                            xp = 0
                        )
                        totalGold += reward.gold
                        totalGems += reward.gems
                    }
                }

                if (totalGold > 0 || totalGems > 0) {
                    connection.prepareStatement(
                        """
                        UPDATE player_stats
                        SET gold = gold + ?, gems = gems + ?, updated_at = CURRENT_TIMESTAMP
                        WHERE user_id = ?
                        """.trimIndent()
                    ).use { statement ->
                        statement.setInt(1, totalGold)
                        statement.setInt(2, totalGems)
                        statement.setObject(3, userId)
                        check(statement.executeUpdate() == 1)
                    }
                }
                connection.commit()
                totalGold > 0 || totalGems > 0
            } catch (error: Throwable) {
                connection.rollback()
                throw error
            } finally {
                connection.autoCommit = true
            }
        }
    }

    override suspend fun acknowledgeSeasonReward(
        playerId: String,
        seasonNumber: Int
    ): Boolean = withContext(Dispatchers.IO) {
        if (seasonNumber <= 0) return@withContext false
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                """
                UPDATE season_reward_claims src
                SET viewed_at = COALESCE(src.viewed_at, CURRENT_TIMESTAMP)
                FROM seasons s
                WHERE src.season_id = s.id
                  AND src.user_id = ?
                  AND s.season_number = ?
                """.trimIndent()
            ).use { statement ->
                statement.setObject(1, UUID.fromString(playerId))
                statement.setInt(2, seasonNumber)
                statement.executeUpdate() == 1
            }
        }
    }

    override suspend fun findMatchDetail(playerId: String, matchId: String): MatchDetailSnapshot? {
        val summary = findByPlayerId(playerId)?.recentMatches?.firstOrNull { it.matchId == matchId }
            ?: return null
        return withContext(Dispatchers.IO) {
            dataSource.connection.use { connection ->
                val playerUuid = UUID.fromString(playerId)
                val matchUuid = UUID.fromString(matchId)
                val durationMillis = connection.prepareStatement(
                    "SELECT started_at, ended_at FROM matches WHERE id = ?"
                ).use { statement ->
                    statement.setObject(1, matchUuid)
                    statement.executeQuery().use { result ->
                        if (!result.next()) return@withContext null
                        (result.getTimestamp("ended_at").time - result.getTimestamp("started_at").time)
                            .coerceAtLeast(0L)
                    }
                }
                val events = connection.prepareStatement(
                    """
                    SELECT e.sequence, e.user_id, mp.display_name, e.number, e.expected_number,
                           e.result, e.occurred_at
                    FROM match_events e
                    JOIN match_players mp ON mp.match_id = e.match_id AND mp.user_id = e.user_id
                    WHERE e.match_id = ?
                    ORDER BY e.sequence
                    """.trimIndent()
                ).use { statement ->
                    statement.setObject(1, matchUuid)
                    statement.executeQuery().use { result ->
                        buildList {
                            while (result.next()) {
                                val eventPlayerId = result.getObject("user_id", UUID::class.java)
                                add(MatchEventSnapshot(
                                    sequence = result.getInt("sequence"),
                                    playerName = result.getString("display_name"),
                                    playerId = eventPlayerId.toString(),
                                    isCurrentPlayer = eventPlayerId == playerUuid,
                                    number = result.getInt("number"),
                                    expectedNumber = result.getInt("expected_number"),
                                    accepted = result.getString("result") == "ACCEPTED",
                                    occurredAtEpochMillis = result.getTimestamp("occurred_at").time
                                ))
                            }
                        }
                    }
                }
                MatchDetailSnapshot(summary = summary, durationMillis = durationMillis, events = events)
            }
        }
    }

    override suspend fun equipCosmetics(playerId: String, frameId: String, titleId: String): Boolean {
        val profile = findByPlayerId(playerId) ?: return false
        val unlocked = profile.progression.cosmetics.filter(CosmeticSnapshot::unlocked)
        if (unlocked.none { it.type == CosmeticType.FRAME && it.id == frameId }) return false
        if (unlocked.none { it.type == CosmeticType.TITLE && it.id == titleId }) return false
        return withContext(Dispatchers.IO) {
            dataSource.connection.use { connection ->
                connection.prepareStatement(
                    """
                    INSERT INTO player_stats (user_id, equipped_frame_id, equipped_title_id, updated_at)
                    VALUES (?, ?, ?, CURRENT_TIMESTAMP)
                    ON CONFLICT (user_id) DO UPDATE SET
                        equipped_frame_id = EXCLUDED.equipped_frame_id,
                        equipped_title_id = EXCLUDED.equipped_title_id,
                        updated_at = EXCLUDED.updated_at
                    """.trimIndent()
                ).use { statement ->
                    statement.setObject(1, UUID.fromString(playerId))
                    statement.setString(2, frameId)
                    statement.setString(3, titleId)
                    statement.executeUpdate() == 1
                }
            }
        }
    }

    override suspend fun claimDailyCheckIn(playerId: String): DailyCheckInClaimResult? =
        withContext(Dispatchers.IO) {
            dataSource.connection.use { connection ->
                connection.autoCommit = false
                JdbcMissionStore(connection).lock()
                try {
                    val userId = UUID.fromString(playerId)
                    connection.prepareStatement(
                        "INSERT INTO player_stats (user_id, updated_at) VALUES (?, CURRENT_TIMESTAMP) " +
                            "ON CONFLICT (user_id) DO NOTHING"
                    ).use { statement ->
                        statement.setObject(1, userId)
                        statement.executeUpdate()
                    }
                    val stored = connection.prepareStatement(
                        """
                        SELECT current_daily_check_in_streak, last_daily_check_in_date
                        FROM player_stats
                        WHERE user_id = ?
                        FOR UPDATE
                        """.trimIndent()
                    ).use { statement ->
                        statement.setObject(1, userId)
                        statement.executeQuery().use { result ->
                            if (!result.next()) error("Missing player stats for $playerId")
                            result.getInt("current_daily_check_in_streak") to
                                result.getDate("last_daily_check_in_date")?.toLocalDate()
                        }
                    }
                    val today = currentCheckInDate()
                    val decision = dailyCheckInDecision(stored.first, stored.second, today)
                    if (decision.claimedToday) {
                        connection.commit()
                        DailyCheckInClaimResult(claimed = false, rewardXp = 0)
                    } else {
                        connection.prepareStatement(
                            """
                            UPDATE player_stats
                            SET experience_points = experience_points + ?,
                                gold = gold + ?,
                                gems = gems + ?,
                                current_daily_check_in_streak = ?,
                                best_daily_check_in_streak = GREATEST(best_daily_check_in_streak, ?),
                                total_daily_check_ins = total_daily_check_ins + 1,
                                last_daily_check_in_date = ?,
                                updated_at = CURRENT_TIMESTAMP
                            WHERE user_id = ?
                            """.trimIndent()
                        ).use { statement ->
                            statement.setInt(1, decision.rewardXp)
                            statement.setInt(2, decision.rewardGold)
                            statement.setInt(3, decision.rewardGems)
                            statement.setInt(4, decision.resultingStreak)
                            statement.setInt(5, decision.resultingStreak)
                            statement.setDate(6, Date.valueOf(today))
                            statement.setObject(7, userId)
                            check(statement.executeUpdate() == 1)
                        }
                        connection.prepareStatement(
                            """
                            INSERT INTO daily_check_ins (
                                user_id, check_in_date, cycle_day, reward_xp, reward_gold,
                                reward_gems, streak_after
                            ) VALUES (?, ?, ?, ?, ?, ?, ?)
                            """.trimIndent()
                        ).use { statement ->
                            statement.setObject(1, userId)
                            statement.setDate(2, Date.valueOf(today))
                            statement.setInt(3, decision.cycleDay)
                            statement.setInt(4, decision.rewardXp)
                            statement.setInt(5, decision.rewardGold)
                            statement.setInt(6, decision.rewardGems)
                            statement.setInt(7, decision.resultingStreak)
                            statement.executeUpdate()
                        }
                        insertWalletTransaction(
                            connection = connection,
                            userId = userId,
                            sourceType = "DAILY_CHECK_IN",
                            sourceId = today.toString(),
                            gold = decision.rewardGold,
                            gems = decision.rewardGems,
                            xp = decision.rewardXp
                        )
                        JdbcMissionStore(connection).record(MissionProgressEvent("check-in:$today",playerId,clock.millis(),checkIn=true))
                        JdbcCardEventStore(connection).isolated("check-in $playerId $today") {
                            recordCheckIn(playerId, today.toString(), clock.millis())
                        }
                        val occurredAt = clock.instant()
                        grantNewAchievements(
                            connection = connection,
                            userId = userId,
                            candidates = completedAchievementCodes(
                                achievementProgress(connection, userId),
                                CHECK_IN_ACHIEVEMENT_CODES
                            ),
                            occurredAt = occurredAt,
                            matchId = null
                        )
                        grantNewAchievements(
                            connection = connection,
                            userId = userId,
                            candidates = completedAchievementCodes(
                                achievementProgress(connection, userId),
                                PROGRESSION_ACHIEVEMENT_CODES
                            ),
                            occurredAt = occurredAt,
                            matchId = null
                        )
                        connection.commit()
                        DailyCheckInClaimResult(
                            claimed = true,
                            rewardXp = decision.rewardXp,
                            rewardGold = decision.rewardGold,
                            rewardGems = decision.rewardGems
                        )
                    }
                } catch (error: Throwable) {
                    connection.rollback()
                    throw error
                }
            }
        }

    override suspend fun claimMissionReward(playerId: String, missionCode: String): MissionRewardClaimResult? =
        PostgresMissionRepository(dataSource).transaction { claimLegacyPersonal(playerId, missionCode, currentCheckInDate()) }
    override suspend fun updateFcmToken(
        playerId: String,
        token: String,
        languageTag: String
    ): Boolean = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.autoCommit = false
            try {
                val userId = UUID.fromString(playerId)
                val normalizedToken = token.trim().takeIf(String::isNotEmpty)
                if (normalizedToken != null) {
                    connection.prepareStatement(
                        "UPDATE users SET fcm_token = NULL WHERE fcm_token = ? AND id <> ?"
                    ).use { statement ->
                        statement.setString(1, normalizedToken)
                        statement.setObject(2, userId)
                        statement.executeUpdate()
                    }
                }
                val updated = connection.prepareStatement(
                    "UPDATE users SET fcm_token = ?, notification_language = ? WHERE id = ?"
                ).use { statement ->
                    statement.setString(1, normalizedToken)
                    statement.setString(2, resolveNotificationLanguage(languageTag).languageTag)
                    statement.setObject(3, userId)
                    statement.executeUpdate() > 0
                }
                connection.commit()
                updated
            } catch (error: Throwable) {
                connection.rollback()
                throw error
            }
        }
    }

    override suspend fun clearFcmToken(
        playerId: String,
        expectedToken: String
    ): Boolean = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                "UPDATE users SET fcm_token = NULL WHERE id = ? AND fcm_token = ?"
            ).use { statement ->
                statement.setObject(1, UUID.fromString(playerId))
                statement.setString(2, expectedToken)
                statement.executeUpdate() > 0
            }
        }
    }

    override suspend fun findFcmToken(playerId: String): String? = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.prepareStatement("SELECT fcm_token FROM users WHERE id = ?").use { statement ->
                statement.setObject(1, UUID.fromString(playerId))
                statement.executeQuery().use { result ->
                    if (result.next()) result.getString("fcm_token") else null
                }
            }
        }
    }

    override suspend fun updateProfile(
        playerId: String,
        displayName: String,
        avatarId: String?
    ): Boolean = withContext(Dispatchers.IO) {
        if (avatarId == DAILY_CHECK_IN_AVATAR_ID) {
            val unlocked = dataSource.connection.use { connection ->
                connection.prepareStatement(
                    "SELECT total_daily_check_ins FROM player_stats WHERE user_id = ?"
                ).use { statement ->
                    statement.setObject(1, UUID.fromString(playerId))
                    statement.executeQuery().use { result ->
                        result.next() && result.getInt("total_daily_check_ins") >= DAILY_CHECK_IN_AVATAR_TARGET
                    }
                }
            }
            if (!unlocked) return@withContext false
        }
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                """
                UPDATE profiles
                SET display_name = ?, avatar_url = ?, updated_at = NOW()
                WHERE user_id = ?
                """.trimIndent()
            ).use { statement ->
                statement.setString(1, displayName)
                statement.setString(2, avatarId)
                statement.setObject(3, UUID.fromString(playerId))
                statement.executeUpdate() == 1
            }
        }
    }
    override suspend fun updateAvatarData(playerId: String, base64: String): Boolean = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.prepareStatement("UPDATE profiles SET avatar_data = ? WHERE user_id = ?").use { statement ->
                statement.setString(1, base64)
                statement.setObject(2, UUID.fromString(playerId))
                statement.executeUpdate() > 0
            }
        }
    }

    override suspend fun getAvatarData(playerId: String): String? = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.prepareStatement("SELECT avatar_data FROM profiles WHERE user_id = ?").use { statement ->
                statement.setObject(1, UUID.fromString(playerId))
                statement.executeQuery().use { result ->
                    if (result.next()) result.getString("avatar_data") else null
                }
            }
        }
    }


    private fun ratingTier(rating: Int): String = rankedTierFor(rating).displayName

    private fun currentCheckInDate(): LocalDate = dailyCheckInDate(clock.instant())

    internal companion object {
        const val PLACEMENT_MATCHES_REQUIRED = 5
        const val SEASON_INITIAL_RATING = 1_000
    }
    override suspend fun loadWalletHistory(
        playerId: String,
        limit: Int
    ): List<WalletTransactionSnapshot> = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                """
                SELECT id, source_type, source_id, gold_delta, gems_delta, xp_delta, created_at, play_credit_delta
                FROM wallet_transactions
                WHERE user_id = ?
                ORDER BY created_at DESC, id DESC
                LIMIT ?
                """.trimIndent()
            ).use { statement ->
                statement.setObject(1, UUID.fromString(playerId))
                statement.setInt(2, limit.coerceIn(1, 100))
                statement.executeQuery().use { result ->
                    buildList {
                        while (result.next()) {
                            add(
                                WalletTransactionSnapshot(
                                    id = result.getObject("id", UUID::class.java).toString(),
                                    sourceType = result.getString("source_type"),
                                    sourceId = result.getString("source_id"),
                                    goldDelta = result.getInt("gold_delta"),
                                    gemsDelta = result.getInt("gems_delta"),
                                    xpDelta = result.getInt("xp_delta"),
                                    createdAtEpochMillis = result.getTimestamp("created_at").toInstant().toEpochMilli(),
                                    playCreditDelta = result.getInt("play_credit_delta")
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    override suspend fun findPushTarget(
        playerId: String,
        category: PushNotificationCategory
    ): PushTarget? = withContext(Dispatchers.IO) {
        val enabledColumn = when (category) {
            PushNotificationCategory.ROOM_INVITATIONS -> "push_room_invitations_enabled"
            PushNotificationCategory.TOURNAMENT_INVITATIONS -> "push_tournament_invitations_enabled"
            PushNotificationCategory.MISSION_REWARDS -> "push_mission_rewards_enabled"
            PushNotificationCategory.DAILY_CHECK_IN -> "push_daily_check_in_enabled"
            PushNotificationCategory.FRIEND_ACTIVITY -> "push_friend_activity_enabled"
            PushNotificationCategory.TOURNAMENT_REMINDERS -> "push_tournament_reminders_enabled"
            PushNotificationCategory.GIFTS -> "push_gifts_enabled"
            PushNotificationCategory.SEASON_UPDATES -> "push_season_updates_enabled"
            PushNotificationCategory.CLAN_ACTIVITY -> "push_clan_activity_enabled"
            PushNotificationCategory.CARD_EVENTS -> "push_card_events_enabled"
        }
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                "SELECT fcm_token, notification_language FROM users WHERE id = ? AND $enabledColumn = TRUE"
            ).use { statement ->
                statement.setObject(1, UUID.fromString(playerId))
                statement.executeQuery().use { result ->
                    if (result.next()) {
                        result.getString("fcm_token")?.let { token ->
                            PushTarget(
                                token,
                                resolveNotificationLanguage(result.getString("notification_language"))
                            )
                        }
                    } else null
                }
            }
        }
    }

    override suspend fun updatePushPreferences(
        playerId: String,
        preferences: PushPreferencesSnapshot
    ): Boolean = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                """
                UPDATE users
                SET push_room_invitations_enabled = ?,
                    push_tournament_invitations_enabled = ?,
                    push_mission_rewards_enabled = ?,
                    push_daily_check_in_enabled = ?,
                    push_friend_activity_enabled = ?,
                    push_tournament_reminders_enabled = ?,
                    push_gifts_enabled = ?,
                    push_season_updates_enabled = ?,
                    push_clan_activity_enabled = ?,
                    push_card_events_enabled = ?
                WHERE id = ? AND status = 'ACTIVE'
                """.trimIndent()
            ).use { statement ->
                statement.setBoolean(1, preferences.roomInvitationsEnabled)
                statement.setBoolean(2, preferences.tournamentInvitationsEnabled)
                statement.setBoolean(3, preferences.missionRewardsEnabled)
                statement.setBoolean(4, preferences.dailyCheckInEnabled)
                statement.setBoolean(5, preferences.friendActivityEnabled)
                statement.setBoolean(6, preferences.tournamentRemindersEnabled)
                statement.setBoolean(7, preferences.giftsEnabled)
                statement.setBoolean(8, preferences.seasonUpdatesEnabled)
                statement.setBoolean(9, preferences.clanActivityEnabled)
                statement.setBoolean(10, preferences.cardEventsEnabled)
                statement.setObject(11, UUID.fromString(playerId))
                statement.executeUpdate() == 1
            }
        }
    }

    override suspend fun loadDailyPushReminderTargets(
        reminderDate: String,
        limit: Int
    ): List<PushReminderTarget> = withContext(Dispatchers.IO) {
        val date = runCatching { LocalDate.parse(reminderDate) }.getOrNull() ?: return@withContext emptyList()
        val reminderKey = "daily-check-in:$date"
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                """
                SELECT u.id, u.fcm_token, u.notification_language
                FROM users u
                LEFT JOIN player_stats ps ON ps.user_id = u.id
                WHERE u.status = 'ACTIVE'
                  AND u.fcm_token IS NOT NULL
                  AND BTRIM(u.fcm_token) <> ''
                  AND u.push_daily_check_in_enabled = TRUE
                  AND (ps.last_daily_check_in_date IS NULL OR ps.last_daily_check_in_date < ?)
                  AND NOT EXISTS (
                      SELECT 1
                      FROM push_reminder_deliveries d
                      WHERE d.user_id = u.id AND d.reminder_key = ?
                  )
                ORDER BY u.id
                LIMIT ?
                """.trimIndent()
            ).use { statement ->
                statement.setDate(1, Date.valueOf(date))
                statement.setString(2, reminderKey)
                statement.setInt(3, limit.coerceIn(1, 2_000))
                statement.executeQuery().use { result ->
                    buildList {
                        while (result.next()) {
                            add(PushReminderTarget(
                                playerId = result.getObject("id", UUID::class.java).toString(),
                                fcmToken = result.getString("fcm_token"),
                                language = resolveNotificationLanguage(
                                    result.getString("notification_language")
                                )
                            ))
                        }
                    }
                }
            }
        }
    }

    override suspend fun loadScheduledPushTargets(
        kind: ScheduledPushKind,
        nowMillis: Long,
        localDate: String,
        limit: Int
    ): List<ScheduledPushTarget> = withContext(Dispatchers.IO) {
        val date = runCatching { LocalDate.parse(localDate) }.getOrNull() ?: return@withContext emptyList()
        val query = scheduledPushQuery(kind, nowMillis, date)
        dataSource.connection.use { connection ->
            connection.prepareStatement(query.sql + "\nORDER BY u.id\nLIMIT ?").use { statement ->
                query.parameters.forEachIndexed { index, value -> statement.setObject(index + 1, value) }
                statement.setInt(query.parameters.size + 1, limit.coerceIn(1, 2_000))
                statement.executeQuery().use { result ->
                    buildList {
                        while (result.next()) {
                            val argument = result.getString("arg")
                            add(ScheduledPushTarget(
                                target = PushReminderTarget(
                                    playerId = result.getObject("id", UUID::class.java).toString(),
                                    fcmToken = result.getString("fcm_token"),
                                    language = resolveNotificationLanguage(result.getString("notification_language"))
                                ),
                                reminderKey = result.getString("reminder_key"),
                                arguments = if (query.argumentName != null && argument != null) {
                                    mapOf(query.argumentName to argument)
                                } else emptyMap()
                            ))
                        }
                    }
                }
            }
        }
    }

    override suspend fun markPushReminderDelivered(
        playerId: String,
        reminderKey: String
    ): Boolean = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                """
                INSERT INTO push_reminder_deliveries (user_id, reminder_key, delivered_at)
                VALUES (?, ?, CURRENT_TIMESTAMP)
                ON CONFLICT (user_id, reminder_key) DO NOTHING
                """.trimIndent()
            ).use { statement ->
                statement.setObject(1, UUID.fromString(playerId))
                statement.setString(2, reminderKey.take(96))
                statement.executeUpdate() == 1
            }
        }
    }

    override suspend fun applyWalletTransaction(
        playerId: String,
        sourceType: String,
        sourceId: String,
        goldDelta: Int,
        gemsDelta: Int,
        xpDelta: Int
    ): WalletMutationStatus = withContext(Dispatchers.IO) {
        require(goldDelta != 0 || gemsDelta != 0 || xpDelta != 0) { "Wallet transaction must change a balance" }
        require(sourceType.length in 1..32 && sourceId.length in 1..128) { "Invalid wallet transaction source" }
        dataSource.connection.use { connection ->
            connection.autoCommit = false
            try {
                val userId = UUID.fromString(playerId)
                val balances = connection.prepareStatement(
                    "SELECT gold, gems, experience_points FROM player_stats WHERE user_id = ? FOR UPDATE"
                ).use { statement ->
                    statement.setObject(1, userId)
                    statement.executeQuery().use { result ->
                        if (!result.next()) null else Triple(
                            result.getInt("gold"),
                            result.getInt("gems"),
                            result.getInt("experience_points")
                        )
                    }
                } ?: run {
                    connection.rollback()
                    return@withContext WalletMutationStatus.PLAYER_NOT_FOUND
                }
                if (
                    balances.first + goldDelta < 0 ||
                    balances.second + gemsDelta < 0 ||
                    balances.third + xpDelta < 0
                ) {
                    connection.rollback()
                    return@withContext WalletMutationStatus.INSUFFICIENT_FUNDS
                }
                val inserted = connection.prepareStatement(
                    """
                    INSERT INTO wallet_transactions (
                        id, user_id, source_type, source_id, gold_delta, gems_delta, xp_delta
                    ) VALUES (?, ?, ?, ?, ?, ?, ?)
                    ON CONFLICT (user_id, source_type, source_id) DO NOTHING
                    """.trimIndent()
                ).use { statement ->
                    statement.setObject(1, UUID.randomUUID())
                    statement.setObject(2, userId)
                    statement.setString(3, sourceType)
                    statement.setString(4, sourceId)
                    statement.setInt(5, goldDelta)
                    statement.setInt(6, gemsDelta)
                    statement.setInt(7, xpDelta)
                    statement.executeUpdate()
                }
                if (inserted == 0) {
                    connection.rollback()
                    return@withContext WalletMutationStatus.DUPLICATE
                }
                connection.prepareStatement(
                    """
                    UPDATE player_stats
                    SET gold = gold + ?, gems = gems + ?, experience_points = experience_points + ?,
                        updated_at = CURRENT_TIMESTAMP
                    WHERE user_id = ?
                    """.trimIndent()
                ).use { statement ->
                    statement.setInt(1, goldDelta)
                    statement.setInt(2, gemsDelta)
                    statement.setInt(3, xpDelta)
                    statement.setObject(4, userId)
                    check(statement.executeUpdate() == 1)
                }
                connection.commit()
                WalletMutationStatus.APPLIED
            } catch (error: Throwable) {
                connection.rollback()
                throw error
            } finally {
                connection.autoCommit = true
            }
        }
    }

    override suspend fun reverseTournamentEntry(
        playerId: String,
        tournamentId: String,
        entryFee: Int
    ): WalletReversalStatus = withContext(Dispatchers.IO) {
        require(entryFee > 0)
        val userId = UUID.fromString(playerId)
        val tournamentUuid = UUID.fromString(tournamentId)
        dataSource.connection.use { connection ->
            connection.autoCommit = false
            try {
                // Match the wallet debit lock order: player_stats first, then the ledger row.
                val playerExists = connection.prepareStatement(
                    "SELECT 1 FROM player_stats WHERE user_id = ? FOR UPDATE"
                ).use { statement ->
                    statement.setObject(1, userId)
                    statement.executeQuery().use { it.next() }
                }
                if (!playerExists) {
                    connection.rollback()
                    return@withContext WalletReversalStatus.PLAYER_NOT_FOUND
                }
                val original = connection.prepareStatement(
                    """
                    SELECT id, gold_delta, gems_delta, xp_delta FROM wallet_transactions
                    WHERE user_id = ? AND source_type = 'TOURNAMENT_ENTRY' AND source_id = ? FOR UPDATE
                    """.trimIndent()
                ).use { statement ->
                    statement.setObject(1, userId)
                    statement.setString(2, tournamentUuid.toString())
                    statement.executeQuery().use { result ->
                        if (result.next()) {
                            Pair(result.getObject("id", UUID::class.java),
                                Triple(result.getInt("gold_delta"), result.getInt("gems_delta"), result.getInt("xp_delta")))
                        } else null
                    }
                }
                if (original == null) {
                    val alreadyReversed = connection.prepareStatement(
                        """
                        SELECT 1 FROM wallet_transactions
                        WHERE user_id = ? AND source_type = 'TOURNAMENT_ENTRY_REFUND' AND source_id LIKE ?
                        LIMIT 1
                        """.trimIndent()
                    ).use { statement ->
                        statement.setObject(1, userId)
                        statement.setString(2, "$tournamentUuid:%")
                        statement.executeQuery().use { it.next() }
                    }
                    connection.rollback()
                    return@withContext if (alreadyReversed) WalletReversalStatus.ALREADY_REVERSED
                    else WalletReversalStatus.NOT_FOUND
                }
                if (original.second != Triple(-entryFee, 0, 0)) {
                    connection.rollback()
                    return@withContext WalletReversalStatus.AMOUNT_MISMATCH
                }
                // Retain both accounting legs while freeing only the canonical entry key.
                val auditSourceId = "$tournamentUuid:${original.first}"
                connection.prepareStatement(
                    "UPDATE wallet_transactions SET source_type = 'TOURNAMENT_ENTRY_REVERSED', source_id = ? WHERE id = ?"
                ).use { statement ->
                    statement.setString(1, auditSourceId)
                    statement.setObject(2, original.first)
                    check(statement.executeUpdate() == 1)
                }
                connection.prepareStatement(
                    """
                    INSERT INTO wallet_transactions (id, user_id, source_type, source_id, gold_delta)
                    VALUES (?, ?, 'TOURNAMENT_ENTRY_REFUND', ?, ?)
                    """.trimIndent()
                ).use { statement ->
                    statement.setObject(1, UUID.randomUUID())
                    statement.setObject(2, userId)
                    statement.setString(3, auditSourceId)
                    statement.setInt(4, entryFee)
                    check(statement.executeUpdate() == 1)
                }
                connection.prepareStatement(
                    "UPDATE player_stats SET gold = gold + ?, updated_at = CURRENT_TIMESTAMP WHERE user_id = ?"
                ).use { statement ->
                    statement.setInt(1, entryFee)
                    statement.setObject(2, userId)
                    check(statement.executeUpdate() == 1)
                }
                connection.commit()
                WalletReversalStatus.REVERSED
            } catch (error: Throwable) {
                connection.rollback()
                throw error
            } finally {
                connection.autoCommit = true
            }
        }
    }

    override suspend fun grantStorePurchase(
        playerId: String,
        store: String,
        productId: String,
        transactionId: String,
        gems: Int
    ): StorePurchaseGrantStatus = grantVerifiedStorePurchase(playerId, store, productId, transactionId, gems, null)

    override suspend fun grantVerifiedStorePurchase(playerId: String, store: String, productId: String,
        transactionId: String, gems: Int, order: VerifiedStoreOrder?, payment: StorePayment?): StorePurchaseGrantStatus = withContext(Dispatchers.IO) {
        require(store.length in 1..16 && productId.length in 1..128 && transactionId.length in 1..256)
        require(gems > 0)
        dataSource.connection.use { connection ->
            connection.autoCommit = false
            try {
                val userId = UUID.fromString(playerId)
                val userExists = connection.prepareStatement("SELECT 1 FROM users WHERE id = ? FOR UPDATE").use { statement ->
                    statement.setObject(1, userId)
                    statement.executeQuery().use { it.next() }
                }
                if (!userExists) {
                    connection.rollback()
                    return@withContext StorePurchaseGrantStatus.PLAYER_NOT_FOUND
                }
                val insertedPurchase = connection.prepareStatement(
                    """
                    INSERT INTO store_purchases (
                        id, user_id, store, product_id, transaction_id, gems_granted
                    ) VALUES (?, ?, ?, ?, ?, ?)
                    ON CONFLICT (store, transaction_id) DO NOTHING
                    """.trimIndent()
                ).use { statement ->
                    statement.setObject(1, UUID.randomUUID())
                    statement.setObject(2, userId)
                    statement.setString(3, store)
                    statement.setString(4, productId)
                    statement.setString(5, transactionId)
                    statement.setInt(6, gems)
                    statement.executeUpdate()
                }
                if (insertedPurchase == 0) {
                    val belongsToPlayer = connection.prepareStatement(
                        """
                        SELECT user_id, product_id, gems_granted
                        FROM store_purchases
                        WHERE store = ? AND transaction_id = ?
                        """.trimIndent()
                    ).use { statement ->
                        statement.setString(1, store)
                        statement.setString(2, transactionId)
                        statement.executeQuery().use { result ->
                            result.next() &&
                                result.getObject("user_id", UUID::class.java) == userId &&
                                result.getString("product_id") == productId &&
                                result.getInt("gems_granted") == gems
                        }
                    }
                    if (belongsToPlayer && (order != null || payment != null)) {
                        if (order != null) com.hienthai.fastowin.server.analytics.PostgresFinancialSyncRepository.capture(
                            connection, playerId, store, productId, transactionId, order)
                        if (payment != null) StoreRevenueFacts.recordPayment(connection, playerId, productId, payment)
                        connection.commit()
                    } else connection.rollback()
                    return@withContext if (belongsToPlayer) {
                        StorePurchaseGrantStatus.ALREADY_GRANTED
                    } else {
                        StorePurchaseGrantStatus.TOKEN_ALREADY_USED
                    }
                }
                connection.prepareStatement(
                    """
                    INSERT INTO player_stats (user_id, updated_at)
                    VALUES (?, CURRENT_TIMESTAMP)
                    ON CONFLICT (user_id) DO NOTHING
                    """.trimIndent()
                ).use { statement ->
                    statement.setObject(1, userId)
                    statement.executeUpdate()
                }
                connection.prepareStatement(
                    """
                    INSERT INTO wallet_transactions (
                        id, user_id, source_type, source_id, gems_delta
                    ) VALUES (?, ?, 'STORE_PURCHASE', ?, ?)
                    ON CONFLICT (user_id, source_type, source_id) DO NOTHING
                    """.trimIndent()
                ).use { statement ->
                    statement.setObject(1, UUID.randomUUID())
                    statement.setObject(2, userId)
                    statement.setString(3, "$store:$transactionId")
                    statement.setInt(4, gems)
                    check(statement.executeUpdate() == 1)
                }
                connection.prepareStatement(
                    """
                    UPDATE player_stats
                    SET gems = gems + ?, updated_at = CURRENT_TIMESTAMP
                    WHERE user_id = ?
                    """.trimIndent()
                ).use { statement ->
                    statement.setInt(1, gems)
                    statement.setObject(2, userId)
                    check(statement.executeUpdate() == 1)
                }
                if (order != null) com.hienthai.fastowin.server.analytics.PostgresFinancialSyncRepository.capture(
                    connection, playerId, store, productId, transactionId, order)
                if (payment != null) StoreRevenueFacts.recordPayment(connection, playerId, productId, payment)
                connection.commit()
                StorePurchaseGrantStatus.GRANTED
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                connection.rollback()
                throw cancelled
            } catch (unavailable: java.sql.SQLException) {
                connection.rollback()
                throw unavailable
            } catch (_: Exception) {
                connection.rollback()
                System.err.println("Could not grant store purchase")
                StorePurchaseGrantStatus.FAILED
            } finally {
                connection.autoCommit = true
            }
        }
    }

    override suspend fun exchangeGemsForGold(
        playerId: String,
        requestId: String,
        offer: GoldExchangeOffer
    ): GoldExchangeStatus = withContext(Dispatchers.IO) {
        val userId = runCatching { UUID.fromString(playerId) }.getOrNull()
            ?: return@withContext GoldExchangeStatus.FAILED
        val requestUuid = runCatching { UUID.fromString(requestId) }.getOrNull()
            ?: return@withContext GoldExchangeStatus.FAILED
        if (offer.gemsCost <= 0 || offer.goldAmount <= 0) {
            return@withContext GoldExchangeStatus.FAILED
        }

        dataSource.connection.use { connection ->
            connection.autoCommit = false
            try {
                val currentGems = connection.prepareStatement(
                    "SELECT gems FROM player_stats WHERE user_id = ? FOR UPDATE"
                ).use { statement ->
                    statement.setObject(1, userId)
                    statement.executeQuery().use { result ->
                        if (result.next()) result.getInt("gems") else null
                    }
                } ?: run {
                    connection.rollback()
                    return@withContext GoldExchangeStatus.FAILED
                }

                val existingUserId = connection.prepareStatement(
                    "SELECT user_id FROM gold_exchange_requests WHERE request_id = ?"
                ).use { statement ->
                    statement.setObject(1, requestUuid)
                    statement.executeQuery().use { result ->
                        if (result.next()) result.getObject("user_id", UUID::class.java) else null
                    }
                }
                if (existingUserId != null) {
                    connection.rollback()
                    return@withContext if (existingUserId == userId) {
                        GoldExchangeStatus.ALREADY_GRANTED
                    } else {
                        GoldExchangeStatus.FAILED
                    }
                }
                if (currentGems < offer.gemsCost) {
                    connection.rollback()
                    return@withContext GoldExchangeStatus.INSUFFICIENT_GEMS
                }

                connection.prepareStatement(
                    """
                    UPDATE player_stats
                    SET gems = gems - ?, gold = gold + ?, updated_at = CURRENT_TIMESTAMP
                    WHERE user_id = ?
                    """.trimIndent()
                ).use { statement ->
                    statement.setInt(1, offer.gemsCost)
                    statement.setInt(2, offer.goldAmount)
                    statement.setObject(3, userId)
                    check(statement.executeUpdate() == 1)
                }
                connection.prepareStatement(
                    """
                    INSERT INTO gold_exchange_requests (
                        request_id, user_id, offer_id, gems_spent, gold_granted
                    ) VALUES (?, ?, ?, ?, ?)
                    """.trimIndent()
                ).use { statement ->
                    statement.setObject(1, requestUuid)
                    statement.setObject(2, userId)
                    statement.setString(3, offer.id)
                    statement.setInt(4, offer.gemsCost)
                    statement.setInt(5, offer.goldAmount)
                    statement.executeUpdate()
                }
                insertWalletTransaction(
                    connection = connection,
                    userId = userId,
                    sourceType = "GOLD_EXCHANGE",
                    sourceId = requestId,
                    gold = offer.goldAmount,
                    gems = -offer.gemsCost,
                    xp = 0
                )
                connection.commit()
                GoldExchangeStatus.GRANTED
            } catch (error: Throwable) {
                connection.rollback()
                System.err.println("Could not exchange Gems for Gold: ${error.message}")
                GoldExchangeStatus.FAILED
            } finally {
                connection.autoCommit = true
            }
        }
    }

    override suspend fun buyCosmetic(playerId: String, cosmeticId: String, cosmeticType: String, price: Int): Boolean = withContext(Dispatchers.IO) {
        if (price <= 0) return@withContext false
        dataSource.connection.use { connection ->
            connection.autoCommit = false
            try {
                // Keep user -> stats lock order aligned with account deletion and subject creation.
                connection.prepareStatement("SELECT id FROM users WHERE id = ? FOR UPDATE").use { statement ->
                    statement.setObject(1, UUID.fromString(playerId))
                    statement.executeQuery().use { result ->
                        if (!result.next()) { connection.rollback(); return@withContext false }
                    }
                }
                val eventId = UUID.randomUUID()
                val purchasedAt = System.currentTimeMillis()
                val updateGold = connection.prepareStatement("UPDATE player_stats SET gold = gold - ? WHERE user_id = ? AND gold >= ?")
                updateGold.setInt(1, price)
                updateGold.setObject(2, java.util.UUID.fromString(playerId))
                updateGold.setInt(3, price)
                if (updateGold.executeUpdate() == 0) {
                    connection.rollback()
                    return@withContext false
                }

                val insertCosmetic = connection.prepareStatement(
                    """
                    INSERT INTO player_cosmetics (user_id, cosmetic_type, cosmetic_id, acquired_at)
                    VALUES (?, ?, ?, ?)
                    ON CONFLICT (user_id, cosmetic_id) DO NOTHING
                    """.trimIndent()
                )
                insertCosmetic.setObject(1, java.util.UUID.fromString(playerId))
                insertCosmetic.setString(2, cosmeticType)
                insertCosmetic.setString(3, cosmeticId)
                insertCosmetic.setTimestamp(4, java.sql.Timestamp(purchasedAt))
                if (insertCosmetic.executeUpdate() == 0) {
                    connection.rollback()
                    return@withContext false
                }

                insertWalletTransaction(
                    connection = connection,
                    userId = UUID.fromString(playerId),
                    sourceType = "COSMETIC_PURCHASE",
                    sourceId = cosmeticId,
                    gold = -price,
                    gems = 0,
                    xp = 0,
                    eventId = eventId,
                    createdAt = purchasedAt
                )

                AnalyticsFacts.recordItemPurchase(connection, eventId, playerId, cosmeticId, "GOLD", price.toLong(), purchasedAt)

                connection.commit()
                true
            } catch (e: Exception) {
                connection.rollback()
                false
            } finally {
                connection.autoCommit = true
            }
        }
    }

    override suspend fun equipCosmetic(playerId: String, cosmeticId: String, cosmeticType: String): Boolean = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            val column = when (cosmeticType) {
                "FRAME" -> "equipped_frame_id"
                "TITLE" -> "equipped_title_id"
                "AVATAR" -> "equipped_avatar_id"
                "CARD_BACK" -> "equipped_card_back_id"
                "BOARD_SKIN" -> "equipped_board_skin_id"
                else -> return@withContext false
            }
            connection.prepareStatement("UPDATE player_stats SET $column = ? WHERE user_id = ?").use { statement ->
                statement.setString(1, cosmeticId)
                statement.setObject(2, java.util.UUID.fromString(playerId))
                statement.executeUpdate() > 0
            }
        }
    }

    private fun insertWalletTransaction(
        connection: Connection,
        userId: UUID,
        sourceType: String,
        sourceId: String,
        gold: Int,
        gems: Int,
        xp: Int,
        eventId: UUID = UUID.randomUUID(),
        createdAt: Long? = null
    ) {
        if (gold == 0 && gems == 0 && xp == 0) return
        connection.prepareStatement(
            """
            INSERT INTO wallet_transactions (
                id, user_id, source_type, source_id, gold_delta, gems_delta, xp_delta, created_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, COALESCE(?, CURRENT_TIMESTAMP))
            """.trimIndent()
        ).use { statement ->
            statement.setObject(1, eventId)
            statement.setObject(2, userId)
            statement.setString(3, sourceType)
            statement.setString(4, sourceId)
            statement.setInt(5, gold)
            statement.setInt(6, gems)
            statement.setInt(7, xp)
            if (createdAt == null) statement.setNull(8, java.sql.Types.TIMESTAMP)
            else statement.setTimestamp(8, java.sql.Timestamp(createdAt))
            statement.executeUpdate()
        }
    }

}

private data class ProgressionRow(
    val experiencePoints: Int = 0,
    val gold: Int = 0,
    val gems: Int = 0,
    val equippedFrameId: String = "frame_default",
    val equippedTitleId: String = "title_rookie",
    val equippedCardBackId: String = "card_back_default",
    val equippedBoardSkinId: String = "board_skin_default",
    val currentDailyCheckInStreak: Int = 0,
    val bestDailyCheckInStreak: Int = 0,
    val totalDailyCheckIns: Int = 0,
    val lastDailyCheckInDate: LocalDate? = null
)

private data class CompletedSeasonReward(
    val seasonId: UUID,
    val seasonNumber: Int,
    val seasonName: String,
    val peakRating: Int,
    val finalRank: Int?
)

private fun seasonSettlementCosmetic(
    completed: CompletedSeasonReward,
    tier: RankedTier
): SeasonCosmeticRewardSnapshot = if (tier == RankedTier.CHALLENGER) {
    val frame = FRAME_CATALOG.single { it.id == "frame_challenger" }
    SeasonCosmeticRewardSnapshot(frame.id, frame.fallbackName, frame.type)
} else {
    seasonCosmeticReward(completed.seasonNumber, completed.seasonName, tier)
}

private fun storedSeasonCosmetic(
    seasonNumber: Int,
    seasonName: String,
    tier: RankedTier,
    cosmeticId: String,
    cosmeticType: CosmeticType
): SeasonCosmeticRewardSnapshot {
    val catalogItem = (FRAME_CATALOG + TITLE_CATALOG).firstOrNull { it.id == cosmeticId }
    return if (catalogItem != null) {
        SeasonCosmeticRewardSnapshot(catalogItem.id, catalogItem.fallbackName, catalogItem.type)
    } else {
        seasonCosmeticReward(seasonNumber, seasonName, tier).copy(id = cosmeticId, type = cosmeticType)
    }
}

private fun insertOwnedCosmetic(
    connection: Connection,
    userId: UUID,
    cosmeticId: String,
    cosmeticType: CosmeticType
) {
    connection.prepareStatement(
        """
        INSERT INTO player_cosmetics (user_id, cosmetic_id, cosmetic_type, acquired_at)
        VALUES (?, ?, ?, CURRENT_TIMESTAMP)
        ON CONFLICT (user_id, cosmetic_id) DO NOTHING
        """.trimIndent()
    ).use { statement ->
        statement.setObject(1, userId)
        statement.setString(2, cosmeticId)
        statement.setString(3, cosmeticType.name)
        statement.executeUpdate()
    }
}

private data class OwnedSeasonCosmetic(
    val id: String,
    val name: String,
    val type: CosmeticType
)

internal fun seasonRewardForPeakRating(peakRating: Int): SeasonTierRewardSnapshot =
    STANDARD_SEASON_TIER_REWARDS.lastOrNull { peakRating >= it.tier.minimumRating }
        ?: STANDARD_SEASON_TIER_REWARDS.first()

private data class StoredMission(
    val progress: Int,
    val target: Int,
    val rewardXp: Int,
    val rewardGold: Int,
    val rewardGems: Int,
    val rewardClaimed: Boolean
)

internal fun unlockedFrameIds(
    level: Int,
    achievementCodes: Set<String>,
    totalDailyCheckIns: Int = 0
): Set<String> = buildSet {
    add("frame_default")
    if (level >= 3) add("frame_bronze")
    if (level >= 6) add("frame_silver")
    if (level >= 10) add("frame_gold")
    if (level >= 15 && "PERFECT_GAME" in achievementCodes) add("frame_perfect")
    if (totalDailyCheckIns >= DAILY_CHECK_IN_FRAME_TARGET) add("frame_persistent")
}

internal fun unlockedTitleIds(
    wins: Int,
    achievementCodes: Set<String>,
    bestDailyCheckInStreak: Int = 0
): Set<String> = buildSet {
    add("title_rookie")
    if (wins >= 10) add("title_champion")
    if ("SPEED_50" in achievementCodes) add("title_speed")
    if (bestDailyCheckInStreak >= DAILY_CHECK_IN_TITLE_TARGET) add("title_diligent")
}


internal fun unlockedAvatarIds(totalDailyCheckIns: Int): Set<String> = buildSet {
    if (totalDailyCheckIns >= DAILY_CHECK_IN_AVATAR_TARGET) add(DAILY_CHECK_IN_AVATAR_ID)
}
