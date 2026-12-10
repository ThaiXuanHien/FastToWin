package com.hienthai.fastowin.server

import com.hienthai.fastowin.protocol.CLAN_MAX_CO_LEADERS

import com.hienthai.fastowin.protocol.ClanMemberSnapshot
import com.hienthai.fastowin.protocol.ClanDonationCurrency
import com.hienthai.fastowin.protocol.ClanDonationStatus
import com.hienthai.fastowin.protocol.CLAN_CREATION_GEM_COST
import com.hienthai.fastowin.protocol.CLAN_CREATION_GOLD_COST
import com.hienthai.fastowin.protocol.CLAN_CREATION_MIN_LEVEL
import com.hienthai.fastowin.protocol.clanLogoRequiredLevel
import com.hienthai.fastowin.protocol.ClanJoinRequestSnapshot
import com.hienthai.fastowin.protocol.ClanRole
import com.hienthai.fastowin.protocol.ClanQuestSnapshot
import com.hienthai.fastowin.protocol.ClanSnapshot
import com.hienthai.fastowin.protocol.ClanSummarySnapshot
import com.hienthai.fastowin.server.missions.*
import com.hienthai.fastowin.server.clanrace.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.sql.DataSource

private const val CLAN_MAX_MEMBERS = 50

class PostgresClanRepository(
    private val dataSource: DataSource,
    private val nowMillis: () -> Long = System::currentTimeMillis
) : ClanRepository {
    override suspend fun createClan(ownerId: String, name: String, description: String): ClanCreationResult = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            val ownerUuid = UUID.fromString(ownerId)
            val clanId = UUID.randomUUID()

            try {
                connection.autoCommit = false
                JdbcClanRaceStore(connection).apply { lock(exclusive = true); setTime(nowMillis()) } // membership change (ADR 0002)
                connection.prepareStatement("SELECT 1 FROM users WHERE id = ? FOR UPDATE").use {
                    it.setObject(1, ownerUuid)
                    it.executeQuery().use { result ->
                        if (!result.next()) {
                            connection.rollback()
                            return@withContext ClanCreationResult(ClanCreationStatus.PLAYER_NOT_FOUND)
                        }
                    }
                }
                val check = connection.prepareStatement("SELECT 1 FROM clan_members WHERE user_id = ?").use {
                    it.setObject(1, ownerUuid)
                    it.executeQuery().use { rs -> rs.next() }
                }
                if (check) {
                    connection.rollback()
                    return@withContext ClanCreationResult(ClanCreationStatus.ALREADY_MEMBER)
                }

                connection.prepareStatement(
                    """
                    INSERT INTO player_stats (user_id, updated_at)
                    VALUES (?, CURRENT_TIMESTAMP)
                    ON CONFLICT (user_id) DO NOTHING
                    """.trimIndent()
                ).use {
                    it.setObject(1, ownerUuid)
                    it.executeUpdate()
                }
                val wallet = connection.prepareStatement(
                    "SELECT gold, gems, experience_points FROM player_stats WHERE user_id = ? FOR UPDATE"
                ).use {
                    it.setObject(1, ownerUuid)
                    it.executeQuery().use { result ->
                        check(result.next())
                        Triple(result.getInt("gold"), result.getInt("gems"), result.getInt("experience_points"))
                    }
                }
                if (PlayerProgression.levelForExperience(wallet.third) < CLAN_CREATION_MIN_LEVEL) {
                    connection.rollback()
                    return@withContext ClanCreationResult(ClanCreationStatus.LEVEL_TOO_LOW)
                }
                if (wallet.first < CLAN_CREATION_GOLD_COST || wallet.second < CLAN_CREATION_GEM_COST) {
                    connection.rollback()
                    return@withContext ClanCreationResult(ClanCreationStatus.INSUFFICIENT_FUNDS)
                }

                connection.prepareStatement("DELETE FROM clan_join_requests WHERE user_id = ?").use {
                    it.setObject(1, ownerUuid)
                    it.executeUpdate()
                }

                connection.prepareStatement("INSERT INTO clans (id, name, description, owner_id, trophies, created_at) VALUES (?, ?, ?, ?, 0, NOW())").use {
                    it.setObject(1, clanId)
                    it.setString(2, name)
                    it.setString(3, description)
                    it.setObject(4, ownerUuid)
                    it.executeUpdate()
                }

                connection.prepareStatement("INSERT INTO clan_members (clan_id, user_id, role, joined_at) VALUES (?, ?, 'LEADER', NOW())").use {
                    it.setObject(1, clanId)
                    it.setObject(2, ownerUuid)
                    it.executeUpdate()
                }

                connection.prepareStatement(
                    """
                    UPDATE player_stats
                    SET gold = gold - ?, gems = gems - ?, updated_at = CURRENT_TIMESTAMP
                    WHERE user_id = ?
                    """.trimIndent()
                ).use {
                    it.setInt(1, CLAN_CREATION_GOLD_COST)
                    it.setInt(2, CLAN_CREATION_GEM_COST)
                    it.setObject(3, ownerUuid)
                    check(it.executeUpdate() == 1)
                }
                connection.prepareStatement(
                    """
                    INSERT INTO wallet_transactions (
                        id, user_id, source_type, source_id, gold_delta, gems_delta, xp_delta
                    ) VALUES (?, ?, 'CLAN_CREATION', ?, ?, ?, 0)
                    """.trimIndent()
                ).use {
                    it.setObject(1, UUID.randomUUID())
                    it.setObject(2, ownerUuid)
                    it.setString(3, clanId.toString())
                    it.setInt(4, -CLAN_CREATION_GOLD_COST)
                    it.setInt(5, -CLAN_CREATION_GEM_COST)
                    check(it.executeUpdate() == 1)
                }

                connection.commit()
                ClanCreationResult(ClanCreationStatus.CREATED, clanId.toString())
            } catch (e: Exception) {
                connection.rollback()
                ClanCreationResult(ClanCreationStatus.FAILED)
            } finally {
                connection.autoCommit = true
            }
        }
    }

    override suspend fun requestJoinClan(userId: String, clanId: String): ClanJoinRequestResult = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            try {
                connection.autoCommit = false
                JdbcClanRaceStore(connection).apply { lock(); setTime(nowMillis()) }
                val userUuid = UUID.fromString(userId)
                val clanUuid = UUID.fromString(clanId)

                connection.prepareStatement("SELECT 1 FROM users WHERE id = ? FOR UPDATE").use {
                    it.setObject(1, userUuid)
                    it.executeQuery().use { result ->
                        if (!result.next()) {
                            connection.rollback()
                            return@withContext ClanJoinRequestResult.FAILED
                        }
                    }
                }

                val clanInfo = connection.prepareStatement(
                    "SELECT c.owner_id, COUNT(cm.user_id) AS member_count FROM clans c " +
                        "LEFT JOIN clan_members cm ON cm.clan_id = c.id " +
                        "WHERE c.id = ? GROUP BY c.id, c.owner_id"
                ).use {
                    it.setObject(1, clanUuid)
                    it.executeQuery().use { result ->
                        if (result.next()) {
                            result.getObject("owner_id", UUID::class.java) to result.getInt("member_count")
                        } else {
                            null
                        }
                    }
                } ?: run {
                    connection.rollback()
                    return@withContext ClanJoinRequestResult.CLAN_NOT_FOUND
                }

                if (clanInfo.first == userUuid) {
                    connection.rollback()
                    return@withContext ClanJoinRequestResult.OWN_CLAN
                }

                val alreadyMember = connection.prepareStatement("SELECT 1 FROM clan_members WHERE user_id = ?").use {
                    it.setObject(1, userUuid)
                    it.executeQuery().use { result -> result.next() }
                }
                if (alreadyMember) {
                    connection.rollback()
                    return@withContext ClanJoinRequestResult.ALREADY_MEMBER
                }
                if (clanInfo.second >= CLAN_MAX_MEMBERS) {
                    connection.rollback()
                    return@withContext ClanJoinRequestResult.CLAN_FULL
                }

                connection.prepareStatement(
                    "INSERT INTO clan_join_requests (clan_id, user_id, requested_at) VALUES (?, ?, NOW()) " +
                        "ON CONFLICT (clan_id, user_id) DO UPDATE SET requested_at = EXCLUDED.requested_at"
                ).use {
                    it.setObject(1, clanUuid)
                    it.setObject(2, userUuid)
                    it.executeUpdate()
                }
                connection.commit()
                ClanJoinRequestResult.REQUESTED
            } catch (e: Exception) {
                connection.rollback()
                ClanJoinRequestResult.FAILED
            } finally {
                connection.autoCommit = true
            }
        }
    }

    override suspend fun respondJoinRequest(
        clanId: String,
        ownerId: String,
        userId: String,
        accept: Boolean
    ): ClanJoinResponseResult = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            try {
                connection.autoCommit = false
                JdbcClanRaceStore(connection).apply { lock(exclusive = true); setTime(nowMillis()) } // membership change (ADR 0002)
                val clanUuid = UUID.fromString(clanId)
                val ownerUuid = UUID.fromString(ownerId)
                val userUuid = UUID.fromString(userId)

                connection.prepareStatement("SELECT 1 FROM users WHERE id = ? FOR UPDATE").use {
                    it.setObject(1, userUuid)
                    it.executeQuery().use { result ->
                        if (!result.next()) {
                            connection.rollback()
                            return@withContext ClanJoinResponseResult.FAILED
                        }
                    }
                }

                val ownerMatches = connection.prepareStatement(
                    "SELECT 1 FROM clans WHERE id = ? AND owner_id = ? FOR UPDATE"
                ).use {
                    it.setObject(1, clanUuid)
                    it.setObject(2, ownerUuid)
                    it.executeQuery().use { result -> result.next() }
                }
                if (!ownerMatches) {
                    connection.rollback()
                    return@withContext ClanJoinResponseResult.FAILED
                }

                val requestExists = connection.prepareStatement(
                    "SELECT 1 FROM clan_join_requests WHERE clan_id = ? AND user_id = ? FOR UPDATE"
                ).use {
                    it.setObject(1, clanUuid)
                    it.setObject(2, userUuid)
                    it.executeQuery().use { result -> result.next() }
                }
                if (!requestExists) {
                    connection.rollback()
                    return@withContext ClanJoinResponseResult.REQUEST_NOT_FOUND
                }

                if (!accept) {
                    connection.prepareStatement(
                        "DELETE FROM clan_join_requests WHERE clan_id = ? AND user_id = ?"
                    ).use {
                        it.setObject(1, clanUuid)
                        it.setObject(2, userUuid)
                        it.executeUpdate()
                    }
                    connection.commit()
                    return@withContext ClanJoinResponseResult.REJECTED
                }

                val alreadyMember = connection.prepareStatement("SELECT 1 FROM clan_members WHERE user_id = ?").use {
                    it.setObject(1, userUuid)
                    it.executeQuery().use { result -> result.next() }
                }
                if (alreadyMember) {
                    connection.prepareStatement("DELETE FROM clan_join_requests WHERE user_id = ?").use {
                        it.setObject(1, userUuid)
                        it.executeUpdate()
                    }
                    connection.commit()
                    return@withContext ClanJoinResponseResult.ALREADY_MEMBER
                }

                val memberCount = connection.prepareStatement(
                    "SELECT COUNT(*) FROM clan_members WHERE clan_id = ?"
                ).use {
                    it.setObject(1, clanUuid)
                    it.executeQuery().use { result -> result.next(); result.getInt(1) }
                }
                if (memberCount >= CLAN_MAX_MEMBERS) {
                    connection.rollback()
                    return@withContext ClanJoinResponseResult.CLAN_FULL
                }

                connection.prepareStatement(
                    "INSERT INTO clan_members (clan_id, user_id, role, joined_at) VALUES (?, ?, 'MEMBER', NOW())"
                ).use {
                    it.setObject(1, clanUuid)
                    it.setObject(2, userUuid)
                    it.executeUpdate()
                }
                connection.prepareStatement("DELETE FROM clan_join_requests WHERE user_id = ?").use {
                    it.setObject(1, userUuid)
                    it.executeUpdate()
                }
                connection.commit()
                ClanJoinResponseResult.APPROVED
            } catch (e: Exception) {
                connection.rollback()
                ClanJoinResponseResult.FAILED
            } finally {
                connection.autoCommit = true
            }
        }
    }

    override suspend fun getPendingJoinClanIds(userId: String): List<String> = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                "SELECT clan_id FROM clan_join_requests WHERE user_id = ? ORDER BY requested_at DESC"
            ).use {
                it.setObject(1, UUID.fromString(userId))
                it.executeQuery().use { result ->
                    buildList {
                        while (result.next()) add(result.getString("clan_id"))
                    }
                }
            }
        }
    }

    override suspend fun leaveClan(userId: String): Boolean = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            try {
                connection.autoCommit = false
                JdbcClanRaceStore(connection).apply { lock(exclusive = true); setTime(nowMillis()) } // membership change (ADR 0002)
                val userUuid = UUID.fromString(userId)

                // Discover the clan first, then lock every departure in the same
                // order: clan row -> all membership rows. Locking the caller's
                // membership before the clan can deadlock with a concurrent
                // leader/successor departure.
                val clanId = connection.prepareStatement(
                    "SELECT clan_id FROM clan_members WHERE user_id = ?"
                ).use {
                    it.setObject(1, userUuid)
                    it.executeQuery().use { result ->
                        if (result.next()) result.getObject("clan_id", UUID::class.java) else null
                    }
                } ?: run {
                    connection.rollback()
                    return@withContext false
                }
                connection.prepareStatement("SELECT owner_id FROM clans WHERE id = ? FOR UPDATE").use {
                    it.setObject(1, clanId)
                    it.executeQuery().use { result ->
                        if (!result.next()) {
                            connection.rollback()
                            return@withContext false
                        }
                    }
                }
                val lockedMembers = connection.prepareStatement(
                    """
                    SELECT user_id, role
                    FROM clan_members
                    WHERE clan_id = ?
                    ORDER BY joined_at ASC, user_id ASC
                    FOR UPDATE
                    """.trimIndent()
                ).use {
                    it.setObject(1, clanId)
                    it.executeQuery().use { result ->
                        buildList {
                            while (result.next()) {
                                add(result.getObject("user_id", UUID::class.java) to result.getString("role"))
                            }
                        }
                    }
                }
                val membership = lockedMembers.firstOrNull { it.first == userUuid } ?: run {
                    connection.rollback()
                    return@withContext false
                }

                if (membership.second == "LEADER") {
                    val successor = lockedMembers.firstOrNull { it.first != userUuid }?.first
                    if (successor == null) {
                        connection.prepareStatement("DELETE FROM clans WHERE id = ?").use {
                            it.setObject(1, clanId)
                            check(it.executeUpdate() == 1)
                        }
                    } else {
                        connection.prepareStatement("UPDATE clans SET owner_id = ? WHERE id = ?").use {
                            it.setObject(1, successor)
                            it.setObject(2, clanId)
                            check(it.executeUpdate() == 1)
                        }
                        connection.prepareStatement(
                            "UPDATE clan_members SET role = 'LEADER' WHERE clan_id = ? AND user_id = ?"
                        ).use {
                            it.setObject(1, clanId)
                            it.setObject(2, successor)
                            check(it.executeUpdate() == 1)
                        }
                        connection.prepareStatement("DELETE FROM clan_members WHERE clan_id = ? AND user_id = ?").use {
                            it.setObject(1, clanId)
                            it.setObject(2, userUuid)
                            check(it.executeUpdate() == 1)
                        }
                    }
                } else {
                    connection.prepareStatement("DELETE FROM clan_members WHERE clan_id = ? AND user_id = ?").use {
                        it.setObject(1, clanId)
                        it.setObject(2, userUuid)
                        check(it.executeUpdate() == 1)
                    }
                }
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

    override suspend fun clanMatchExperienceToday(userIds: Set<String>, nowMillis: Long): Map<String, Int> =
        if (userIds.isEmpty()) emptyMap() else withContext(Dispatchers.IO) {
            val day = java.sql.Date.valueOf(dailyCheckInDate(java.time.Instant.ofEpochMilli(nowMillis)))
            dataSource.connection.use { connection ->
                connection.prepareStatement(
                    "SELECT user_id, SUM(amount) FROM clan_match_experience WHERE user_id = ANY(?) AND day = ? GROUP BY user_id"
                ).use { statement ->
                    statement.setArray(1, connection.createArrayOf("uuid", userIds.mapNotNull { runCatching { UUID.fromString(it) }.getOrNull() }.toTypedArray()))
                    statement.setDate(2, day)
                    statement.executeQuery().use { result ->
                        buildMap { while (result.next()) put(result.getString(1), result.getInt(2)) }
                    }
                }
            }
        }

    override suspend fun getClanByUserId(userId: String): ClanSnapshot? = withContext(Dispatchers.IO) {
        val clanId = dataSource.connection.use { connection ->
            connection.prepareStatement("SELECT clan_id FROM clan_members WHERE user_id = ?").use { statement ->
                statement.setObject(1, UUID.fromString(userId))
                statement.executeQuery().use { result -> if (result.next()) result.getString("clan_id") else null }
            }
        }
        clanId?.let { getClanById(it) }
    }

    override suspend fun presenceMemberIds(userId: String, clanId: String): List<String>? = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                """
                SELECT member.user_id
                FROM clan_members viewer JOIN clan_members member ON member.clan_id = viewer.clan_id
                WHERE viewer.user_id = ? AND viewer.clan_id = ?
                """.trimIndent()
            ).use { statement ->
                statement.setObject(1, UUID.fromString(userId))
                statement.setObject(2, UUID.fromString(clanId))
                statement.executeQuery().use { result ->
                    buildList { while (result.next()) add(result.getString("user_id")) }.takeIf { it.isNotEmpty() }
                }
            }
        }
    }

    override suspend fun getClanById(clanId: String): ClanSnapshot? = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            val clanUuid = UUID.fromString(clanId)
            var clan: ClanSnapshot? = null
            connection.prepareStatement("SELECT c.*, EXISTS(SELECT 1 FROM mission_legacy_clans m WHERE m.clan_id=c.id) AS legacy_quest, (SELECT l.revision::text FROM clan_logos l WHERE l.clan_id = c.id AND (l.object_key IS NOT NULL OR l.legacy_data IS NOT NULL)) AS logo_revision FROM clans c WHERE c.id = ?").use {
                it.setObject(1, clanUuid)
                it.executeQuery().use { rs ->
                    if (rs.next()) {
                        val experiencePoints = rs.getLong("experience_points")
                        val levelProgress = ClanProgression.progress(experiencePoints)
                        clan = ClanSnapshot(
                            id = rs.getString("id"),
                            name = rs.getString("name"),
                            description = rs.getString("description") ?: "",
                            ownerId = rs.getString("owner_id"),
                            members = emptyList(),
                            trophies = rs.getInt("trophies"),
                            logoId = rs.getString("logo_id"),
                            logoRevision = rs.getString("logo_revision"),
                            maxMembers = 50,
                            quest = if (rs.getBoolean("legacy_quest")) ClanQuestSnapshot(
                                progress = rs.getInt("quest_progress"),
                                target = rs.getInt("quest_target"),
                                rewardGold = rs.getInt("quest_reward_gold"),
                                rewardXp = rs.getInt("quest_reward_xp"),
                                rewardGems = rs.getInt("quest_reward_gems")
                            ) else null,
                            level = levelProgress.level,
                            experiencePoints = experiencePoints,
                            currentLevelExperience = levelProgress.currentExperience,
                            nextLevelExperience = levelProgress.nextLevelExperience,
                            donatedGold = rs.getLong("donated_gold"),
                            donatedGems = rs.getLong("donated_gems")
                        )
                    }
                }
            }

            if (clan != null) {
                val members = mutableListOf<ClanMemberSnapshot>()
                connection.prepareStatement(
                    "SELECT cm.user_id, cm.role, cm.quest_contribution, cm.quest_reward_claimed, " +
                    "cm.donated_gold, cm.donated_gems, " +
                    "p.display_name, p.player_code, p.avatar_url, " +
                    "COALESCE(s.equipped_frame_id, 'frame_default') AS frame_id, " +
                    // Cùng quy tắc với Home/Hồ sơ: Elo mùa hiện tại khi đã xong trận định vị, không thì Elo tổng.
                    "CASE WHEN sr.placement_matches >= ? THEN sr.rating ELSE COALESCE(s.elo_rating, 1000) END AS trophies " +
                    "FROM clan_members cm JOIN profiles p ON cm.user_id = p.user_id " +
                    "LEFT JOIN player_stats s ON cm.user_id = s.user_id " +
                    "LEFT JOIN season_ratings sr ON sr.user_id = cm.user_id AND sr.season_id = (" +
                    "SELECT id FROM seasons WHERE CURRENT_TIMESTAMP >= starts_at AND CURRENT_TIMESTAMP < ends_at " +
                    "ORDER BY starts_at DESC LIMIT 1) " +
                    "WHERE cm.clan_id = ?"
                ).use {
                    it.setInt(1, PostgresPlayerProfileRepository.PLACEMENT_MATCHES_REQUIRED)
                    it.setObject(2, clanUuid)
                    it.executeQuery().use { rs ->
                        while (rs.next()) {
                            members.add(
                                ClanMemberSnapshot(
                                    userId = rs.getString("user_id"),
                                    displayName = rs.getString("display_name"),
                                    role = ClanRole.valueOf(rs.getString("role")),
                                    trophies = rs.getInt("trophies"),
                                    questContribution = rs.getInt("quest_contribution"),
                                    questRewardClaimed = rs.getBoolean("quest_reward_claimed"),
                                    donatedGold = rs.getLong("donated_gold"),
                                    donatedGems = rs.getLong("donated_gems"),
                                    playerCode = rs.getString("player_code"),
                                    avatarId = rs.getString("avatar_url"),
                                    frameId = rs.getString("frame_id")
                                )
                            )
                        }
                    }
                }
                val joinRequests = mutableListOf<ClanJoinRequestSnapshot>()
                connection.prepareStatement(
                    "SELECT r.user_id, p.display_name, p.player_code, r.requested_at, p.avatar_url, " +
                        "COALESCE(s.equipped_frame_id, 'frame_default') AS frame_id, COALESCE(s.experience_points, 0) AS xp, " +
                        "CASE WHEN sr.placement_matches >= ? THEN sr.rating ELSE COALESCE(s.elo_rating, 1000) END AS rating " +
                        "FROM clan_join_requests r JOIN profiles p ON p.user_id = r.user_id " +
                        "LEFT JOIN player_stats s ON s.user_id = r.user_id " +
                        "LEFT JOIN season_ratings sr ON sr.user_id = r.user_id AND sr.season_id = (" +
                        "SELECT id FROM seasons WHERE CURRENT_TIMESTAMP >= starts_at AND CURRENT_TIMESTAMP < ends_at " +
                        "ORDER BY starts_at DESC LIMIT 1) " +
                        "WHERE r.clan_id = ? ORDER BY r.requested_at ASC"
                ).use {
                    it.setInt(1, PostgresPlayerProfileRepository.PLACEMENT_MATCHES_REQUIRED)
                    it.setObject(2, clanUuid)
                    it.executeQuery().use { rs ->
                        while (rs.next()) {
                            joinRequests.add(
                                ClanJoinRequestSnapshot(
                                    userId = rs.getString("user_id"),
                                    displayName = rs.getString("display_name"),
                                    playerCode = rs.getString("player_code"),
                                    requestedAtEpochMillis = rs.getTimestamp("requested_at").time,
                                    avatarId = rs.getString("avatar_url"),
                                    frameId = rs.getString("frame_id"),
                                    rating = rs.getInt("rating"),
                                    level = PlayerProgression.progress(rs.getInt("xp")).level
                                )
                            )
                        }
                    }
                }
                clan = clan!!.copy(members = members, joinRequests = joinRequests)
            }
            clan
        }
    }

    /** Clans whose members are all internal test accounts stay out of the public list and search. */
    private val NOT_TEST_ONLY_CLAN = "(NOT EXISTS (SELECT 1 FROM clan_members tm JOIN users tu ON tu.id = tm.user_id " +
        "WHERE tm.clan_id = c.id AND tu.is_test_account) OR EXISTS (SELECT 1 FROM clan_members rm JOIN users ru ON ru.id = rm.user_id " +
        "WHERE rm.clan_id = c.id AND NOT ru.is_test_account))"

    override suspend fun getClanList(limit: Int, offset: Int, query: String?): List<ClanSummarySnapshot> = withContext(Dispatchers.IO) {
        val list = mutableListOf<ClanSummarySnapshot>()
        dataSource.connection.use { connection ->
            val sql = if (query != null && query.isNotBlank()) {
                "SELECT c.id, c.name, c.trophies, c.logo_id, c.level, c.experience_points, " +
                    "(SELECT l.revision::text FROM clan_logos l WHERE l.clan_id = c.id AND (l.object_key IS NOT NULL OR l.legacy_data IS NOT NULL)) AS logo_revision, " +
                    "c.donated_gold, c.donated_gems, COUNT(cm.user_id) AS member_count " +
                "FROM clans c LEFT JOIN clan_members cm ON c.id = cm.clan_id " +
                "WHERE c.name ILIKE ? AND $NOT_TEST_ONLY_CLAN " +
                "GROUP BY c.id ORDER BY c.trophies DESC LIMIT ? OFFSET ?"
            } else {
                "SELECT c.id, c.name, c.trophies, c.logo_id, c.level, c.experience_points, " +
                    "(SELECT l.revision::text FROM clan_logos l WHERE l.clan_id = c.id AND (l.object_key IS NOT NULL OR l.legacy_data IS NOT NULL)) AS logo_revision, " +
                    "c.donated_gold, c.donated_gems, COUNT(cm.user_id) AS member_count " +
                "FROM clans c LEFT JOIN clan_members cm ON c.id = cm.clan_id " +
                "WHERE $NOT_TEST_ONLY_CLAN " +
                "GROUP BY c.id ORDER BY c.trophies DESC LIMIT ? OFFSET ?"
            }
            connection.prepareStatement(sql).use {
                var index = 1
                if (query != null && query.isNotBlank()) {
                    it.setString(index++, "%$query%")
                }
                it.setInt(index++, limit)
                it.setInt(index++, offset)
                it.executeQuery().use { rs ->
                    while (rs.next()) {
                        list.add(
                            ClanSummarySnapshot(
                                id = rs.getString("id"),
                                name = rs.getString("name"),
                                memberCount = rs.getInt("member_count"),
                                maxMembers = 50,
                                trophies = rs.getInt("trophies"),
                                logoId = rs.getString("logo_id"),
                                logoRevision = rs.getString("logo_revision"),
                                level = rs.getInt("level"),
                                experiencePoints = rs.getLong("experience_points"),
                                donatedGold = rs.getLong("donated_gold"),
                                donatedGems = rs.getLong("donated_gems")
                            )
                        )
                    }
                }
            }
        }
        list
    }

    override suspend fun kickMember(clanId: String, currentUserId: String, targetUserId: String): Boolean = try {
        PostgresClanRaceRepository(dataSource).transaction(exclusive = true) { // membership change (ADR 0002)
            setTime(nowMillis())
            update("DELETE FROM clan_members WHERE clan_id=? AND user_id=?",uuid(clanId),uuid(targetUserId))>0
        }
    } catch (_: Exception) { false }
    override suspend fun updateLogoId(clanId: String, ownerId: String, logoId: String): ClanLogoUpdateStatus = withContext(Dispatchers.IO) {
        val requiredLevel = clanLogoRequiredLevel(logoId)
            ?: return@withContext ClanLogoUpdateStatus.INVALID_LOGO
        dataSource.connection.use { connection ->
            connection.autoCommit = false
            try {
                // Clan UPDATE triggers take the race gate. Take it before the row
                // lock, matching donations and departures, to avoid lock inversion.
                JdbcClanRaceStore(connection).apply { lock(); setTime(nowMillis()) }
                val clanUuid = UUID.fromString(clanId)
                val ownerUuid = UUID.fromString(ownerId)
                val clan = connection.prepareStatement(
                    "SELECT owner_id, logo_id, experience_points FROM clans WHERE id = ? FOR UPDATE"
                ).use { statement ->
                    statement.setObject(1, clanUuid)
                    statement.executeQuery().use { result ->
                        if (result.next()) Triple(
                            result.getObject("owner_id", UUID::class.java),
                            result.getString("logo_id"),
                            result.getLong("experience_points")
                        ) else null
                    }
                }
                val coLeader = clan != null && clan.first != ownerUuid && connection.prepareStatement(
                    "SELECT 1 FROM clan_members WHERE clan_id = ? AND user_id = ? AND role = 'CO_LEADER'"
                ).use { statement ->
                    statement.setObject(1, clanUuid); statement.setObject(2, ownerUuid)
                    statement.executeQuery().use { it.next() }
                }
                val status = when {
                    clan == null -> ClanLogoUpdateStatus.CLAN_NOT_FOUND
                    clan.first != ownerUuid && !coLeader -> ClanLogoUpdateStatus.NOT_OWNER
                    clan.second == logoId -> ClanLogoUpdateStatus.UPDATED
                    ClanProgression.levelForExperience(clan.third) < requiredLevel -> ClanLogoUpdateStatus.LOCKED
                    else -> ClanLogoUpdateStatus.UPDATED
                }
                if (status == ClanLogoUpdateStatus.UPDATED && clan?.second != logoId) {
                    connection.prepareStatement("UPDATE clans SET logo_id = ? WHERE id = ?").use { statement ->
                        statement.setString(1, logoId)
                        statement.setObject(2, clanUuid)
                        check(statement.executeUpdate() == 1)
                    }
                }
                connection.commit()
                status
            } catch (_: Exception) {
                connection.rollback()
                ClanLogoUpdateStatus.FAILED
            }
        }
    }

    override suspend fun setMemberRole(clanId: String, leaderId: String, memberId: String, role: ClanRole): ClanRoleUpdateStatus = try {
        if (role == ClanRole.LEADER || leaderId == memberId) ClanRoleUpdateStatus.FAILED
        else PostgresClanRaceRepository(dataSource).transaction {
            setTime(nowMillis())
            // Lock the clan row first, matching departures and logo changes.
            val owner = rows("SELECT owner_id FROM clans WHERE id=? FOR UPDATE", listOf(uuid(clanId))) { it.getString(1) }.singleOrNull()
            val current = rows("SELECT role FROM clan_members WHERE clan_id=? AND user_id=? FOR UPDATE",
                listOf(uuid(clanId), uuid(memberId))) { it.getString(1) }.singleOrNull()
            val coLeaders = rows("SELECT COUNT(*) FROM clan_members WHERE clan_id=? AND role='CO_LEADER'",
                listOf(uuid(clanId))) { it.getInt(1) }.single()
            when {
                owner == null || owner != leaderId -> ClanRoleUpdateStatus.NOT_OWNER
                current == null || current == ClanRole.LEADER.name -> ClanRoleUpdateStatus.NOT_MEMBER
                current == role.name -> ClanRoleUpdateStatus.UNCHANGED
                role == ClanRole.CO_LEADER && coLeaders >= CLAN_MAX_CO_LEADERS -> ClanRoleUpdateStatus.LIMIT_REACHED
                else -> {
                    update("UPDATE clan_members SET role=? WHERE clan_id=? AND user_id=?", role.name, uuid(clanId), uuid(memberId))
                    ClanRoleUpdateStatus.UPDATED
                }
            }
        }
    } catch (_: Exception) { ClanRoleUpdateStatus.FAILED }

    override suspend fun addClanTrophies(clanId: String, amount: Int): Boolean = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.prepareStatement("UPDATE clans SET trophies = trophies + ? WHERE id = ?").use {
                it.setInt(1, amount)
                it.setObject(2, UUID.fromString(clanId))
                it.executeUpdate() > 0
            }
        }
    }

    override suspend fun addQuestProgress(clanId: String, userId: String, amount: Int): Boolean = try {
        PostgresMissionRepository(dataSource).transaction { addLegacyQuestProgress(clanId,userId,amount) }
    } catch (_: Exception) { false }
    override suspend fun claimQuestReward(clanId: String, userId: String): Boolean = try {
        PostgresMissionRepository(dataSource).transaction { claimLegacyClan(clanId,userId) }
    } catch (_: Exception) { false }
    override suspend fun donateToClan(
        userId: String,
        clanId: String,
        requestId: String,
        currency: ClanDonationCurrency,
        amount: Int
    ): ClanDonationResult = withContext(Dispatchers.IO) {
        val experienceGranted = ClanProgression.donationExperience(currency, amount)
            ?: return@withContext ClanDonationResult(ClanDonationStatus.INVALID_AMOUNT)
        dataSource.connection.use { connection ->
            connection.autoCommit = false
            JdbcMissionStore(connection).lock()
            val donationNow=nowMillis()
            JdbcClanRaceStore(connection).setTime(donationNow)
            try {
                val userUuid = UUID.fromString(userId)
                val clanUuid = UUID.fromString(clanId)
                val requestUuid = UUID.fromString(requestId)
                val userExists = connection.prepareStatement(
                    "SELECT 1 FROM users WHERE id = ? FOR UPDATE"
                ).use { statement ->
                    statement.setObject(1, userUuid)
                    statement.executeQuery().use { it.next() }
                }
                if (!userExists) {
                    connection.rollback()
                    return@withContext ClanDonationResult(ClanDonationStatus.PLAYER_NOT_FOUND)
                }
                connection.prepareStatement(
                    """
                    INSERT INTO player_stats (user_id, updated_at)
                    VALUES (?, CURRENT_TIMESTAMP)
                    ON CONFLICT (user_id) DO NOTHING
                    """.trimIndent()
                ).use { statement ->
                    statement.setObject(1, userUuid)
                    statement.executeUpdate()
                }
                val wallet = connection.prepareStatement(
                    "SELECT gold, gems FROM player_stats WHERE user_id = ? FOR UPDATE"
                ).use { statement ->
                    statement.setObject(1, userUuid)
                    statement.executeQuery().use { result ->
                        if (result.next()) {
                            result.getInt("gold") to result.getInt("gems")
                        } else {
                            null
                        }
                    }
                } ?: error("Player stats were not initialized for $userId")

                val alreadyApplied = connection.prepareStatement(
                    "SELECT 1 FROM clan_donations WHERE request_id = ?"
                ).use { statement ->
                    statement.setObject(1, requestUuid)
                    statement.executeQuery().use { it.next() }
                }
                if (alreadyApplied) {
                    connection.rollback()
                    return@withContext ClanDonationResult(ClanDonationStatus.DUPLICATE)
                }

                val clanExperience = connection.prepareStatement(
                    "SELECT experience_points FROM clans WHERE id = ? FOR UPDATE"
                ).use { statement ->
                    statement.setObject(1, clanUuid)
                    statement.executeQuery().use { result ->
                        if (result.next()) result.getLong("experience_points") else null
                    }
                } ?: run {
                    connection.rollback()
                    return@withContext ClanDonationResult(ClanDonationStatus.CLAN_NOT_FOUND)
                }

                val isMember = connection.prepareStatement(
                    "SELECT 1 FROM clan_members WHERE clan_id = ? AND user_id = ? FOR UPDATE"
                ).use { statement ->
                    statement.setObject(1, clanUuid)
                    statement.setObject(2, userUuid)
                    statement.executeQuery().use { it.next() }
                }
                if (!isMember) {
                    connection.rollback()
                    return@withContext ClanDonationResult(ClanDonationStatus.NOT_MEMBER)
                }

                val goldSpent = if (currency == ClanDonationCurrency.GOLD) amount else 0
                val gemsSpent = if (currency == ClanDonationCurrency.GEMS) amount else 0
                if (wallet.first < goldSpent || wallet.second < gemsSpent) {
                    connection.rollback()
                    return@withContext ClanDonationResult(ClanDonationStatus.INSUFFICIENT_FUNDS)
                }

                connection.prepareStatement(
                    """
                    UPDATE player_stats
                    SET gold = gold - ?, gems = gems - ?, updated_at = CURRENT_TIMESTAMP
                    WHERE user_id = ?
                    """.trimIndent()
                ).use { statement ->
                    statement.setInt(1, goldSpent)
                    statement.setInt(2, gemsSpent)
                    statement.setObject(3, userUuid)
                    check(statement.executeUpdate() == 1)
                }

                connection.prepareStatement(
                    """
                    INSERT INTO wallet_transactions (
                        id, user_id, source_type, source_id, gold_delta, gems_delta, xp_delta
                    ) VALUES (?, ?, 'CLAN_DONATION', ?, ?, ?, 0)
                    """.trimIndent()
                ).use { statement ->
                    statement.setObject(1, UUID.randomUUID())
                    statement.setObject(2, userUuid)
                    statement.setString(3, requestId)
                    statement.setInt(4, -goldSpent)
                    statement.setInt(5, -gemsSpent)
                    check(statement.executeUpdate() == 1)
                }

                connection.prepareStatement(
                    """
                    UPDATE clan_members
                    SET donated_gold = donated_gold + ?, donated_gems = donated_gems + ?
                    WHERE clan_id = ? AND user_id = ?
                    """.trimIndent()
                ).use { statement ->
                    statement.setInt(1, goldSpent)
                    statement.setInt(2, gemsSpent)
                    statement.setObject(3, clanUuid)
                    statement.setObject(4, userUuid)
                    check(statement.executeUpdate() == 1)
                }

                val newExperience = clanExperience + experienceGranted
                val newLevel = ClanProgression.levelForExperience(newExperience)
                connection.prepareStatement(
                    """
                    UPDATE clans
                    SET experience_points = ?, level = ?,
                        donated_gold = donated_gold + ?, donated_gems = donated_gems + ?,
                        level_reached_at = CASE WHEN level < ? THEN CURRENT_TIMESTAMP ELSE level_reached_at END
                    WHERE id = ?
                    """.trimIndent()
                ).use { statement ->
                    statement.setLong(1, newExperience)
                    statement.setInt(2, newLevel)
                    statement.setInt(3, goldSpent)
                    statement.setInt(4, gemsSpent)
                    statement.setInt(5, newLevel)
                    statement.setObject(6, clanUuid)
                    check(statement.executeUpdate() == 1)
                }

                connection.prepareStatement(
                    """
                    INSERT INTO clan_donations (
                        request_id, clan_id, user_id, currency, amount, experience_granted
                    ) VALUES (?, ?, ?, ?, ?, ?)
                    """.trimIndent()
                ).use { statement ->
                    statement.setObject(1, requestUuid)
                    statement.setObject(2, clanUuid)
                    statement.setObject(3, userUuid)
                    statement.setString(4, currency.name)
                    statement.setInt(5, amount)
                    statement.setInt(6, experienceGranted)
                    check(statement.executeUpdate() == 1)
                }

                JdbcClanRaceStore(connection).recordDonation(userId,clanId,requestId,currency,amount.toLong(),donationNow)
                JdbcMissionStore(connection).record(MissionProgressEvent("donation:$requestId",userId,donationNow,
                    donatedGold=goldSpent,donatedGems=gemsSpent))
                connection.commit()
                ClanDonationResult(
                    status = ClanDonationStatus.APPLIED,
                    experienceGranted = experienceGranted,
                    clanLevel = newLevel
                )
            } catch (_: Throwable) {
                connection.rollback()
                ClanDonationResult(ClanDonationStatus.FAILED)
            } finally {
                connection.autoCommit = true
            }
        }
    }
}
