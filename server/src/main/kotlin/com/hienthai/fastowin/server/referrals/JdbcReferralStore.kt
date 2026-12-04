package com.hienthai.fastowin.server.referrals

import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.LocalizationService
import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.protocol.MatchType
import com.hienthai.fastowin.protocol.NotificationDestination
import com.hienthai.fastowin.protocol.NotificationKind
import com.hienthai.fastowin.protocol.NotificationSnapshot
import com.hienthai.fastowin.protocol.REFERRAL_CLAIM_WINDOW_DAYS
import com.hienthai.fastowin.protocol.REFERRAL_REQUIRED_MATCHES
import com.hienthai.fastowin.protocol.ReferralErrorCodes
import com.hienthai.fastowin.protocol.ReferralInviteStatus
import com.hienthai.fastowin.protocol.ReferralInvitee
import com.hienthai.fastowin.protocol.ReferralOwnProgress
import com.hienthai.fastowin.protocol.ReferralReward
import com.hienthai.fastowin.server.CompletedMatch
import com.hienthai.fastowin.server.SelectionResult
import com.hienthai.fastowin.server.announcements.JdbcNotificationPersistence
import java.sql.Connection
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

data class ReferralSettings(
    val enabled: Boolean,
    val inviterReward: ReferralReward,
    val newPlayerReward: ReferralReward,
    val monthlyLimit: Int,
    val version: Int,
    val updatedAtEpochMillis: Long
)

sealed interface ReferralClaimOutcome {
    data class Success(
        val inviterId: UUID,
        val inviterName: String,
        val inviterAvatarId: String? = null,
        val inviterFrameId: String = "frame_default"
    ) : ReferralClaimOutcome
    data class Rejected(val code: String) : ReferralClaimOutcome
}

internal data class StoredOwnReferral(
    val inviterName: String?,
    val matches: Int,
    val completedAtMillis: Long?,
    val inviteeRewarded: Boolean
)

/** SQL for issue #187. Every method expects to run inside the caller's transaction. */
internal class JdbcReferralStore(private val c: Connection) {

    fun settings(forUpdate: Boolean = false): ReferralSettings =
        c.prepareStatement("SELECT * FROM referral_settings WHERE id = 1" + if (forUpdate) " FOR UPDATE" else "").use { s ->
            s.executeQuery().use { r ->
                check(r.next()) { "referral_settings row is missing" }
                ReferralSettings(
                    enabled = r.getBoolean("enabled"),
                    inviterReward = ReferralReward(r.getInt("inviter_gold"), r.getInt("inviter_gems")),
                    newPlayerReward = ReferralReward(r.getInt("invitee_gold"), r.getInt("invitee_gems")),
                    monthlyLimit = r.getInt("monthly_limit"),
                    version = r.getInt("version"),
                    updatedAtEpochMillis = r.getTimestamp("updated_at").time
                )
            }
        }

    fun saveSettings(settings: ReferralSettings) {
        c.prepareStatement(
            """
            UPDATE referral_settings SET enabled = ?, inviter_gold = ?, inviter_gems = ?, invitee_gold = ?, invitee_gems = ?,
                monthly_limit = ?, version = ?, updated_at = ?
            WHERE id = 1
            """.trimIndent()
        ).use { s ->
            s.setBoolean(1, settings.enabled)
            s.setInt(2, settings.inviterReward.gold); s.setInt(3, settings.inviterReward.gems)
            s.setInt(4, settings.newPlayerReward.gold); s.setInt(5, settings.newPlayerReward.gems)
            s.setInt(6, settings.monthlyLimit); s.setInt(7, settings.version)
            s.setTimestamp(8, Timestamp(settings.updatedAtEpochMillis))
            check(s.executeUpdate() == 1)
        }
    }

    /** Player code and account creation time of an active player, or `null`. */
    fun account(userId: UUID, lock: Boolean = false): Pair<String, Long>? =
        c.prepareStatement(
            """
            SELECT p.player_code, u.created_at FROM users u JOIN profiles p ON p.user_id = u.id
            WHERE u.id = ? AND u.status = 'ACTIVE'
            """.trimIndent() + if (lock) " FOR UPDATE OF u" else ""
        ).use { s ->
            s.setObject(1, userId)
            s.executeQuery().use { r -> if (r.next()) r.getString(1) to r.getTimestamp(2).time else null }
        }

    fun claim(inviteeId: UUID, code: String, nowMillis: Long): ReferralClaimOutcome {
        if (!settings().enabled) return ReferralClaimOutcome.Rejected(ReferralErrorCodes.DISABLED)
        val (_, inviteeCreatedAt) = account(inviteeId, lock = true) ?: return ReferralClaimOutcome.Rejected(ReferralErrorCodes.INVALID_CODE)
        if (ownReferralExists(inviteeId)) return ReferralClaimOutcome.Rejected(ReferralErrorCodes.ALREADY_SET)
        if (nowMillis > claimDeadline(inviteeCreatedAt)) return ReferralClaimOutcome.Rejected(ReferralErrorCodes.WINDOW_EXPIRED)
        val inviter = c.prepareStatement(
            """
            SELECT u.id, p.display_name, u.created_at, p.avatar_url, COALESCE(st.equipped_frame_id, 'frame_default')
            FROM profiles p JOIN users u ON u.id = p.user_id
            LEFT JOIN player_stats st ON st.user_id = u.id
            WHERE p.player_code = ? AND u.status = 'ACTIVE'
            """.trimIndent()
        ).use { s ->
            s.setString(1, code)
            s.executeQuery().use { r ->
                if (r.next()) InviterRow(r.getObject(1, UUID::class.java), r.getString(2), r.getTimestamp(3).time,
                    r.getString(4), r.getString(5)) else null
            }
        } ?: return ReferralClaimOutcome.Rejected(ReferralErrorCodes.INVALID_CODE)
        val (inviterId, inviterName, inviterCreatedAt) = inviter
        if (inviterId == inviteeId) return ReferralClaimOutcome.Rejected(ReferralErrorCodes.SELF)
        // Only someone who joined earlier can invite you; this also stops two new players inviting each other.
        if (inviterCreatedAt >= inviteeCreatedAt) return ReferralClaimOutcome.Rejected(ReferralErrorCodes.INVALID_CODE)
        if (blockedEitherWay(inviteeId, inviterId)) return ReferralClaimOutcome.Rejected(ReferralErrorCodes.BLOCKED)
        c.prepareStatement(
            "INSERT INTO player_referrals (invitee_id, inviter_id, created_at) VALUES (?, ?, ?) ON CONFLICT (invitee_id) DO NOTHING"
        ).use { s ->
            s.setObject(1, inviteeId); s.setObject(2, inviterId); s.setTimestamp(3, Timestamp(nowMillis))
            if (s.executeUpdate() != 1) return ReferralClaimOutcome.Rejected(ReferralErrorCodes.ALREADY_SET)
        }
        befriend(inviteeId, inviterId, nowMillis)
        return ReferralClaimOutcome.Success(inviterId, inviterName, inviter.avatarId, inviter.frameId)
    }

    private data class InviterRow(val id: UUID, val name: String, val createdAt: Long, val avatarId: String?, val frameId: String)

    /** Display name for the public invite page; `null` for an unknown or inactive code. */
    fun invitePreview(code: String): String? =
        c.prepareStatement(
            """
            SELECT p.display_name FROM profiles p JOIN users u ON u.id = p.user_id
            WHERE p.player_code = ? AND u.status = 'ACTIVE'
            """.trimIndent()
        ).use { s ->
            s.setString(1, code)
            s.executeQuery().use { r -> if (r.next()) r.getString(1) else null }
        }

    private fun ownReferralExists(inviteeId: UUID): Boolean =
        c.prepareStatement("SELECT 1 FROM player_referrals WHERE invitee_id = ?").use { s ->
            s.setObject(1, inviteeId); s.executeQuery().use(ResultSet::next)
        }

    private fun blockedEitherWay(first: UUID, second: UUID): Boolean =
        c.prepareStatement(
            "SELECT 1 FROM player_blocks WHERE (blocker_id = ? AND blocked_id = ?) OR (blocker_id = ? AND blocked_id = ?)"
        ).use { s ->
            s.setObject(1, first); s.setObject(2, second); s.setObject(3, second); s.setObject(4, first)
            s.executeQuery().use(ResultSet::next)
        }

    /** Makes the pair friends: accepts a pending or declined row, or inserts an accepted one. */
    private fun befriend(inviteeId: UUID, inviterId: UUID, nowMillis: Long) {
        val updated = c.prepareStatement(
            """
            UPDATE friendships SET status = 'ACCEPTED', updated_at = ?
            WHERE LEAST(requester_id, addressee_id) = LEAST(?::uuid, ?::uuid)
              AND GREATEST(requester_id, addressee_id) = GREATEST(?::uuid, ?::uuid)
            """.trimIndent()
        ).use { s ->
            s.setTimestamp(1, Timestamp(nowMillis))
            s.setObject(2, inviteeId); s.setObject(3, inviterId); s.setObject(4, inviteeId); s.setObject(5, inviterId)
            s.executeUpdate()
        }
        if (updated > 0) return
        c.prepareStatement(
            """
            INSERT INTO friendships (id, requester_id, addressee_id, status, created_at, updated_at)
            VALUES (?, ?, ?, 'ACCEPTED', ?, ?)
            ON CONFLICT DO NOTHING
            """.trimIndent()
        ).use { s ->
            s.setObject(1, UUID.randomUUID()); s.setObject(2, inviteeId); s.setObject(3, inviterId)
            s.setTimestamp(4, Timestamp(nowMillis)); s.setTimestamp(5, Timestamp(nowMillis))
            s.executeUpdate()
        }
    }

    /**
     * Counts a finished match towards every invited player in it, then completes the referrals
     * that reached [REFERRAL_REQUIRED_MATCHES]. Runs once per match: the caller only invokes it
     * after the match row was inserted for the first time.
     */
    fun recordMatch(match: CompletedMatch) {
        if (match.tournamentMatch || match.matchType !in setOf(MatchType.CASUAL, MatchType.RANKED)) return
        val played = match.events.filter { it.result == SelectionResult.ACCEPTED }.mapTo(mutableSetOf()) { it.playerId }
        val humans = match.players.mapNotNull { player -> player.playerId.toUuidOrNull()?.let { it to player } }
        humans.sortedBy { it.first }.forEach { (inviteeId, player) ->
            if (player.intentionalLeave || player.playerId !in played) return@forEach
            val inviterId = openReferralInviter(inviteeId) ?: return@forEach
            val opponents = match.players.map { it.playerId }.filter { it != player.playerId }
            if (!hasIndependentOpponent(inviterId, opponents)) return@forEach
            c.prepareStatement(
                """
                UPDATE player_referrals SET qualifying_matches = LEAST(qualifying_matches + 1, ?)
                WHERE invitee_id = ? AND completed_at IS NULL
                """.trimIndent()
            ).use { s -> s.setInt(1, REFERRAL_REQUIRED_MATCHES); s.setObject(2, inviteeId); s.executeUpdate() }
            completeIfQualified(inviteeId, match.endedAtMillis)
        }
    }

    /** Inviter of an open referral (locked), or `null`. A deleted inviter's referral still counts for the new player. */
    private fun openReferralInviter(inviteeId: UUID): UUID? =
        c.prepareStatement(
            "SELECT inviter_id FROM player_referrals WHERE invitee_id = ? AND completed_at IS NULL FOR UPDATE"
        ).use { s ->
            s.setObject(1, inviteeId)
            s.executeQuery().use { r ->
                if (!r.next()) null else r.getObject(1, UUID::class.java) ?: NO_INVITER
            }
        }

    /**
     * Whether someone other than the inviter and the inviter's other invitees took part. Bot
     * matches are not saved today; should they be, a bot counts as an independent opponent.
     */
    private fun hasIndependentOpponent(inviterId: UUID, opponents: List<String>): Boolean {
        if (opponents.isEmpty()) return false
        if (inviterId == NO_INVITER) return true
        val humans = opponents.mapNotNull { it.toUuidOrNull() }
        if (humans.size < opponents.size) return true
        val related = c.prepareStatement(
            "SELECT invitee_id FROM player_referrals WHERE inviter_id = ? AND invitee_id = ANY(?)"
        ).use { s ->
            s.setObject(1, inviterId)
            s.setArray(2, c.createArrayOf("uuid", humans.toTypedArray()))
            s.executeQuery().use { r -> buildSet { while (r.next()) add(r.getObject(1, UUID::class.java)) } }
        } + inviterId
        return humans.any { it !in related }
    }

    /** Completes and rewards the referral when the new player played enough and verified their email. */
    fun completeIfQualified(inviteeId: UUID, nowMillis: Long) {
        val completed = c.prepareStatement(
            """
            UPDATE player_referrals r SET completed_at = ?
            FROM users u
            WHERE r.invitee_id = ? AND r.completed_at IS NULL AND r.qualifying_matches >= ?
              AND u.id = r.invitee_id AND u.status = 'ACTIVE' AND u.account_type = 'REGISTERED'
              AND u.email_verified_at IS NOT NULL
            RETURNING r.id, r.inviter_id
            """.trimIndent()
        ).use { s ->
            s.setTimestamp(1, Timestamp(nowMillis)); s.setObject(2, inviteeId); s.setInt(3, REFERRAL_REQUIRED_MATCHES)
            s.executeQuery().use { r ->
                if (r.next()) r.getObject(1, UUID::class.java) to r.getObject(2, UUID::class.java) else null
            }
        } ?: return
        val (referralId, inviterId) = completed
        val settings = settings()
        if (grant(inviteeId, referralId, "invitee", settings.newPlayerReward, nowMillis)) {
            markRewarded(referralId, "invitee_rewarded")
        }
        if (inviterId == null || account(inviterId) == null) return
        if (!reserveMonthlyReward(inviterId, rewardMonth(nowMillis), settings.monthlyLimit)) return
        if (grant(inviterId, referralId, "inviter", settings.inviterReward, nowMillis)) {
            markRewarded(referralId, "inviter_rewarded")
        }
    }

    private fun markRewarded(referralId: UUID, column: String) {
        require(column == "invitee_rewarded" || column == "inviter_rewarded")
        c.prepareStatement("UPDATE player_referrals SET $column = TRUE WHERE id = ?").use { s ->
            s.setObject(1, referralId); s.executeUpdate()
        }
    }

    private fun reserveMonthlyReward(inviterId: UUID, month: LocalDate, limit: Int): Boolean {
        if (limit <= 0) return false
        return c.prepareStatement(
            """
            INSERT INTO player_referral_monthly_rewards (inviter_id, reward_month, reward_count)
            VALUES (?, ?, 1)
            ON CONFLICT (inviter_id, reward_month) DO UPDATE
            SET reward_count = player_referral_monthly_rewards.reward_count + 1
            WHERE player_referral_monthly_rewards.reward_count < ?
            """.trimIndent()
        ).use { s ->
            s.setObject(1, inviterId); s.setObject(2, month); s.setInt(3, limit)
            s.executeUpdate() == 1
        }
    }

    /** Credits the reward once per referral and side, and leaves a notification. */
    private fun grant(userId: UUID, referralId: UUID, side: String, reward: ReferralReward, nowMillis: Long): Boolean {
        if (reward.gold <= 0 && reward.gems <= 0) return false
        val credited = c.prepareStatement(
            """
            WITH reward AS (
                INSERT INTO wallet_transactions (id, user_id, source_type, source_id, gold_delta, gems_delta, created_at)
                VALUES (?, ?, 'REFERRAL', ?, ?, ?, ?)
                ON CONFLICT (user_id, source_type, source_id) DO NOTHING
                RETURNING user_id, gold_delta, gems_delta, created_at
            )
            INSERT INTO player_stats (user_id, gold, gems, updated_at)
            SELECT user_id, gold_delta, gems_delta, created_at FROM reward
            ON CONFLICT (user_id) DO UPDATE
            SET gold = player_stats.gold + EXCLUDED.gold,
                gems = player_stats.gems + EXCLUDED.gems,
                updated_at = GREATEST(player_stats.updated_at, EXCLUDED.updated_at)
            """.trimIndent()
        ).use { s ->
            s.setObject(1, UUID.randomUUID()); s.setObject(2, userId)
            s.setString(3, "$referralId:$side")
            s.setInt(4, reward.gold); s.setInt(5, reward.gems)
            s.setTimestamp(6, Timestamp(nowMillis))
            s.executeUpdate() == 1
        }
        if (credited) {
            val key = when {
                reward.gems <= 0 -> TextKey.ReferralRewardGoldMessage
                reward.gold <= 0 -> TextKey.ReferralRewardGemsMessage
                else -> TextKey.ReferralRewardGoldGemsMessage
            }
            val args = mapOf("gold" to reward.gold.toString(), "gems" to reward.gems.toString())
            JdbcNotificationPersistence(c).create(userId.toString(), listOf(NotificationSnapshot(
                id = "referral:$referralId:$side",
                kind = NotificationKind.ACHIEVEMENT,
                title = vietnamese.text(TextKey.ReferralRewardTitle),
                message = vietnamese.text(key, args),
                createdAtEpochMillis = nowMillis,
                destination = NotificationDestination.FRIENDS,
                titleKey = TextKey.ReferralRewardTitle.name,
                messageKey = key.name,
                messageArgs = args
            )))
        }
        return credited
    }

    fun rewardedThisMonth(inviterId: UUID, nowMillis: Long): Int =
        c.prepareStatement(
            "SELECT reward_count FROM player_referral_monthly_rewards WHERE inviter_id = ? AND reward_month = ?"
        ).use { s ->
            s.setObject(1, inviterId); s.setObject(2, rewardMonth(nowMillis))
            s.executeQuery().use { r -> if (r.next()) r.getInt(1) else 0 }
        }

    fun invitees(inviterId: UUID, limit: Int = 100): List<ReferralInvitee> =
        c.prepareStatement(
            """
            SELECT u.id, p.display_name, p.avatar_url, COALESCE(s.equipped_frame_id, 'frame_default') AS frame_id,
                   r.qualifying_matches, r.completed_at, r.inviter_rewarded, r.created_at
            FROM player_referrals r
            JOIN users u ON u.id = r.invitee_id AND u.status = 'ACTIVE'
            JOIN profiles p ON p.user_id = u.id
            LEFT JOIN player_stats s ON s.user_id = u.id
            WHERE r.inviter_id = ?
            ORDER BY r.created_at DESC
            LIMIT ?
            """.trimIndent()
        ).use { s ->
            s.setObject(1, inviterId); s.setInt(2, limit)
            s.executeQuery().use { r ->
                buildList {
                    while (r.next()) {
                        val matches = r.getInt("qualifying_matches")
                        val status = when {
                            r.getTimestamp("completed_at") != null ->
                                if (r.getBoolean("inviter_rewarded")) ReferralInviteStatus.REWARDED
                                else ReferralInviteStatus.COMPLETED_WITHOUT_REWARD
                            matches >= REFERRAL_REQUIRED_MATCHES -> ReferralInviteStatus.NEEDS_VERIFICATION
                            else -> ReferralInviteStatus.PLAYING
                        }
                        add(ReferralInvitee(
                            userId = r.getObject("id", UUID::class.java).toString(),
                            displayName = r.getString("display_name"),
                            avatarId = r.getString("avatar_url"),
                            frameId = r.getString("frame_id"),
                            matches = matches,
                            status = status,
                            joinedAtEpochMillis = r.getTimestamp("created_at").time,
                            completedAtEpochMillis = r.getTimestamp("completed_at")?.time
                        ))
                    }
                }
            }
        }

    fun ownReferral(inviteeId: UUID): StoredOwnReferral? =
        c.prepareStatement(
            """
            SELECT p.display_name, r.qualifying_matches, r.completed_at, r.invitee_rewarded
            FROM player_referrals r
            LEFT JOIN users u ON u.id = r.inviter_id AND u.status = 'ACTIVE'
            LEFT JOIN profiles p ON p.user_id = u.id
            WHERE r.invitee_id = ?
            """.trimIndent()
        ).use { s ->
            s.setObject(1, inviteeId)
            s.executeQuery().use { r ->
                if (!r.next()) null else StoredOwnReferral(
                    inviterName = r.getString(1),
                    matches = r.getInt(2),
                    completedAtMillis = r.getTimestamp(3)?.time,
                    inviteeRewarded = r.getBoolean(4)
                )
            }
        }

    fun emailVerified(userId: UUID): Boolean =
        c.prepareStatement(
            "SELECT 1 FROM users WHERE id = ? AND account_type = 'REGISTERED' AND email_verified_at IS NOT NULL"
        ).use { s -> s.setObject(1, userId); s.executeQuery().use(ResultSet::next) }

    fun ownProgress(inviteeId: UUID): ReferralOwnProgress? = ownReferral(inviteeId)?.let {
        ReferralOwnProgress(
            inviterName = it.inviterName.orEmpty(),
            matches = it.matches,
            emailVerified = emailVerified(inviteeId),
            rewarded = it.inviteeRewarded,
            completedAtEpochMillis = it.completedAtMillis
        )
    }

    companion object {
        private val zone: ZoneId = ZoneId.of("Asia/Ho_Chi_Minh")
        private val vietnamese = LocalizationService(AppLanguage.VIETNAMESE)
        /** Marks a referral whose inviter account was deleted (`inviter_id` set to NULL). */
        private val NO_INVITER: UUID = UUID(0, 0)

        fun claimDeadline(accountCreatedAtMillis: Long): Long =
            accountCreatedAtMillis + REFERRAL_CLAIM_WINDOW_DAYS * 24L * 60 * 60 * 1_000

        fun rewardMonth(millis: Long): LocalDate =
            Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().withDayOfMonth(1)

        private fun String.toUuidOrNull(): UUID? = runCatching { UUID.fromString(this) }.getOrNull()
    }
}
