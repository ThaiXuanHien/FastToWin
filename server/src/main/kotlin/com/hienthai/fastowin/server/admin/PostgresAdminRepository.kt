package com.hienthai.fastowin.server.admin

import com.hienthai.fastowin.server.PlayerProgression
import com.hienthai.fastowin.server.avatars.StoredAvatarFrame
import com.hienthai.fastowin.server.avatars.loadAvatarFrameDefinitions
import com.hienthai.fastowin.server.avatars.loadAvatarFrameImage
import com.hienthai.fastowin.server.titles.StoredTitle
import com.hienthai.fastowin.server.titles.loadManagedTitles
import com.hienthai.fastowin.server.titles.saveManagedTitle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.sql.Connection
import java.sql.PreparedStatement
import java.sql.ResultSet
import java.sql.SQLException
import java.sql.Timestamp
import java.util.UUID
import javax.sql.DataSource

class PostgresAdminRepository(private val dataSource: DataSource) : AdminRepository {
    override suspend fun avatarFrameDefinitions() = avatarFrameRead(Connection::loadAvatarFrameDefinitions)

    override suspend fun avatarFrameImage(id: String) = avatarFrameRead { it.loadAvatarFrameImage(id) }

    override suspend fun managedTitleDefinitions() = avatarFrameRead(Connection::loadManagedTitles)

    private suspend fun <T> avatarFrameRead(read: (Connection) -> T): T = withContext(Dispatchers.IO) {
        try { dataSource.connection.use(read) } catch (_: SQLException) { unavailable() }
    }

    override suspend fun <T> transaction(block: AdminTransaction.() -> T): T = locked(exclusive = true, block)

    override suspend fun <T> readTransaction(block: AdminTransaction.() -> T): T = locked(exclusive = false, block)

    private suspend fun <T> locked(exclusive: Boolean, block: AdminTransaction.() -> T): T = withContext(Dispatchers.IO) {
        try {
            dataSource.connection.use { connection ->
                connection.autoCommit = false
                try {
                    // A single lock serializes owner changes and authorization with revocation.
                    // Sensitive reads take it shared so their privilege check and audit still form
                    // one snapshot relative to revocation, without queueing behind each other.
                    if (exclusive) AdminAuthorizationLock.exclusive(connection) else AdminAuthorizationLock.shared(connection)
                    val result = JdbcAdminTransaction(connection).block()
                    connection.commit()
                    result
                } catch (error: Throwable) { connection.rollback(); throw error }
            }
        } catch (_: SQLException) { unavailable() }
    }
}

internal class JdbcAdminTransaction(private val connection: Connection) : AdminTransaction {
    override fun avatarFrames() = connection.loadAvatarFrameDefinitions()

    override fun framePng(id: String) = connection.loadAvatarFrameImage(id)

    override fun managedTitles() = connection.loadManagedTitles()

    override fun saveManagedTitle(title: StoredTitle) = connection.saveManagedTitle(title)

    override fun saveAvatarFrame(frame: StoredAvatarFrame, png: ByteArray?) {
        connection.prepareStatement("""
            INSERT INTO avatar_frames(id, name_vi, name_en, version, png) VALUES (?, ?, ?, ?, ?)
            ON CONFLICT (id) DO UPDATE SET name_vi = EXCLUDED.name_vi, name_en = EXCLUDED.name_en,
                version = EXCLUDED.version, png = COALESCE(EXCLUDED.png, avatar_frames.png)
        """.trimIndent()).use { statement ->
            statement.setString(1, frame.id)
            statement.setString(2, frame.nameVi)
            statement.setString(3, frame.nameEn)
            statement.setInt(4, frame.version)
            statement.setBytes(5, png)
            statement.executeUpdate()
        }
    }

    private fun <T> rows(sql: String, values: List<Any?> = emptyList(), mapper: (ResultSet) -> T): List<T> =
        connection.prepareStatement(sql).use { statement ->
            statement.bind(values)
            statement.executeQuery().use { rs -> buildList { while (rs.next()) add(mapper(rs)) } }
        }
    private fun update(sql: String, vararg values: Any?) = connection.prepareStatement(sql).use { it.bind(values.toList()); it.executeUpdate() }
    private fun count(sql: String, values: List<Any?> = emptyList()) = rows(sql, values) { it.getLong(1) }.single()
    // Authorization reads only admin_accounts, so it keeps working on any migrated schema;
    // the MFA flag is filled where it is shown (account list, sign-in response).
    private fun accountRow(rs: ResultSet) = AdminAccount(AdminIdentity(rs.getString("id"), rs.getString("email_normalized"), AdminRole.valueOf(rs.getString("role")), rs.getBoolean("active")), rs.getString("password_hash"))
    override fun accountByEmail(email: String) = rows("SELECT id,email_normalized,password_hash,role,active FROM admin_accounts WHERE email_normalized=?", listOf(email), ::accountRow).singleOrNull()
    override fun account(id: String) = rows("SELECT id,email_normalized,password_hash,role,active FROM admin_accounts WHERE id=?", listOf(UUID.fromString(id)), ::accountRow).singleOrNull()
    override fun putAccount(account: AdminAccount) {
        update("""INSERT INTO admin_accounts(id,email_normalized,password_hash,role,active) VALUES (?,?,?,?,?)
            ON CONFLICT(id) DO UPDATE SET role=EXCLUDED.role,active=EXCLUDED.active,updated_at=CURRENT_TIMESTAMP""",
            UUID.fromString(account.identity.id), account.identity.email, account.passwordHash, account.identity.role.name, account.identity.active)
    }
    override fun activeOwners() = count("SELECT count(*) FROM admin_accounts WHERE role='OWNER' AND active").toInt()
    override fun session(tokenHash: String) = rows("SELECT token_hash,admin_id,csrf_hash,expires_at,revoked FROM admin_sessions WHERE token_hash=?", listOf(tokenHash)) {
        AdminSession(it.getString("token_hash"), it.getString("admin_id"), it.getString("csrf_hash"), it.getTimestamp("expires_at").time, it.getBoolean("revoked"))
    }.singleOrNull()
    override fun putSession(session: AdminSession) {
        update("""INSERT INTO admin_sessions(token_hash,admin_id,csrf_hash,expires_at,revoked) VALUES (?,?,?,?,?)
            ON CONFLICT(token_hash) DO UPDATE SET revoked=EXCLUDED.revoked""", session.tokenHash, UUID.fromString(session.adminId), session.csrfHash, Timestamp(session.expiresAtEpochMillis), session.revoked)
    }
    override fun revokeSessions(adminId: String) { update("UPDATE admin_sessions SET revoked=TRUE WHERE admin_id=? AND NOT revoked", UUID.fromString(adminId)) }
    override fun putPassword(adminId: String, passwordHash: String) {
        update("UPDATE admin_accounts SET password_hash=?,updated_at=CURRENT_TIMESTAMP WHERE id=?", passwordHash, UUID.fromString(adminId))
    }
    // Sign-in must still work on a schema migrated only up to an earlier version (migration
    // replay tests, partially applied history); a missing table means nobody has enrolled.
    private fun mfaTablePresent() = rows("SELECT to_regclass('admin_mfa') IS NOT NULL") { it.getBoolean(1) }.single()
    override fun mfa(adminId: String) = if (!mfaTablePresent()) null else rows("SELECT secret_ciphertext,enabled,last_used_step FROM admin_mfa WHERE admin_id=?", listOf(UUID.fromString(adminId))) {
        AdminMfaRecord(adminId, it.getString("secret_ciphertext"), it.getBoolean("enabled"), it.getLong("last_used_step"))
    }.singleOrNull()
    override fun putMfa(record: AdminMfaRecord) {
        update("""INSERT INTO admin_mfa(admin_id,secret_ciphertext,enabled,last_used_step,updated_at) VALUES (?,?,?,?,CURRENT_TIMESTAMP)
            ON CONFLICT(admin_id) DO UPDATE SET secret_ciphertext=EXCLUDED.secret_ciphertext,enabled=EXCLUDED.enabled,
            last_used_step=EXCLUDED.last_used_step,updated_at=CURRENT_TIMESTAMP""",
            UUID.fromString(record.adminId), record.secretCiphertext, record.enabled, record.lastUsedStep)
    }
    override fun deleteMfa(adminId: String) {
        val id = UUID.fromString(adminId)
        update("DELETE FROM admin_mfa_challenges WHERE admin_id=?", id)
        update("DELETE FROM admin_mfa_recovery_codes WHERE admin_id=?", id)
        update("DELETE FROM admin_mfa WHERE admin_id=?", id)
    }
    override fun replaceRecoveryCodes(adminId: String, hashes: List<String>) {
        val id = UUID.fromString(adminId)
        update("DELETE FROM admin_mfa_recovery_codes WHERE admin_id=?", id)
        hashes.forEach { update("INSERT INTO admin_mfa_recovery_codes(admin_id,code_hash) VALUES (?,?)", id, it) }
    }
    override fun useRecoveryCode(adminId: String, hash: String, now: Long) =
        update("UPDATE admin_mfa_recovery_codes SET used_at=? WHERE admin_id=? AND code_hash=? AND used_at IS NULL",
            Timestamp(now), UUID.fromString(adminId), hash) == 1
    override fun remainingRecoveryCodes(adminId: String) =
        count("SELECT count(*) FROM admin_mfa_recovery_codes WHERE admin_id=? AND used_at IS NULL", listOf(UUID.fromString(adminId))).toInt()
    override fun mfaChallenge(tokenHash: String) = rows(
        "SELECT token_hash,admin_id,enrollment,attempts,expires_at FROM admin_mfa_challenges WHERE token_hash=? FOR UPDATE", listOf(tokenHash)
    ) {
        AdminMfaChallenge(it.getString("token_hash"), it.getString("admin_id"), it.getBoolean("enrollment"), it.getInt("attempts"), it.getTimestamp("expires_at").time)
    }.singleOrNull()
    override fun putMfaChallenge(challenge: AdminMfaChallenge) {
        update("""INSERT INTO admin_mfa_challenges(token_hash,admin_id,enrollment,attempts,expires_at) VALUES (?,?,?,?,?)
            ON CONFLICT(token_hash) DO UPDATE SET attempts=EXCLUDED.attempts""",
            challenge.tokenHash, UUID.fromString(challenge.adminId), challenge.enrollment, challenge.attempts, Timestamp(challenge.expiresAtEpochMillis))
        // Expired challenges hold no secret; prune them opportunistically.
        update("DELETE FROM admin_mfa_challenges WHERE expires_at < CURRENT_TIMESTAMP - INTERVAL '1 day'")
    }
    override fun deleteMfaChallenge(tokenHash: String) { update("DELETE FROM admin_mfa_challenges WHERE token_hash=?", tokenHash) }
    override fun publishApproval(kind: String, targetId: String, versionKey: String) = rows(
        "SELECT requested_by,requested_at FROM admin_publish_approvals WHERE kind=? AND target_id=? AND version_key=? FOR UPDATE",
        listOf(kind, targetId, versionKey)
    ) { PublishApproval(kind, targetId, versionKey, it.getString("requested_by"), it.getTimestamp("requested_at").time) }.singleOrNull()
    override fun putPublishApproval(approval: PublishApproval) {
        update("""INSERT INTO admin_publish_approvals(kind,target_id,version_key,requested_by,requested_at) VALUES (?,?,?,?,?)
            ON CONFLICT(kind,target_id,version_key) DO NOTHING""",
            approval.kind, approval.targetId, approval.versionKey, UUID.fromString(approval.requestedBy), Timestamp(approval.requestedAtEpochMillis))
    }
    override fun deletePublishApprovals(kind: String, targetId: String) {
        update("DELETE FROM admin_publish_approvals WHERE kind=? AND target_id=?", kind, targetId)
    }
    override fun deduplication(actorId: String, requestId: String) = rows("SELECT fingerprint,safe_result FROM admin_requests WHERE actor_id=? AND request_id=?", listOf(UUID.fromString(actorId),requestId)) {
        AdminDeduplication(it.getString("fingerprint"), Json.decodeFromString<AdminIdentity>(it.getString("safe_result")))
    }.singleOrNull()
    override fun putDeduplication(actorId: String, requestId: String, value: AdminDeduplication) {
        update("INSERT INTO admin_requests(actor_id,request_id,fingerprint,safe_result) VALUES (?,?,?,?)", UUID.fromString(actorId), requestId, value.fingerprint, Json.encodeToString(value.identity))
    }
    override fun appendAudit(entry: AuditEntry) {
        update("INSERT INTO admin_audit(id,actor_id,action,target_id,request_id,reason,before_summary,after_summary,created_at) VALUES (?,?,?,?,?,?,?,?,?)",
            UUID.fromString(entry.id), entry.actorId?.let(UUID::fromString), entry.action, entry.targetId?.let(UUID::fromString), entry.requestId, entry.reason, entry.beforeSummary, entry.afterSummary, Timestamp(entry.createdAtEpochMillis))
    }
    override fun accounts(page: PageRequest): AdminPage<AdminIdentity> {
        val items = rows("""SELECT a.id,a.email_normalized,a.role,a.active,COALESCE(m.enabled,FALSE) AS mfa_enabled
            FROM admin_accounts a LEFT JOIN admin_mfa m ON m.admin_id=a.id ORDER BY a.id LIMIT ? OFFSET ?""", listOf(page.pageSize,page.offset)) {
            AdminIdentity(it.getString("id"),it.getString("email_normalized"),AdminRole.valueOf(it.getString("role")),it.getBoolean("active"),it.getBoolean("mfa_enabled"))
        }
        return page.result(items, count("SELECT count(*) FROM admin_accounts"))
    }
    override fun audit(page: PageRequest): AdminPage<AuditEntry> {
        val items = rows("SELECT id,actor_id,action,target_id,request_id,reason,before_summary,after_summary,created_at FROM admin_audit ORDER BY created_at DESC,id DESC LIMIT ? OFFSET ?", listOf(page.pageSize,page.offset)) {
            AuditEntry(it.getString("id"),it.getString("actor_id"),it.getString("action"),it.getString("target_id"),it.getString("request_id"),it.getString("reason"),it.getString("before_summary"),it.getString("after_summary"),it.getTimestamp("created_at").time)
        }
        return page.result(items, count("SELECT count(*) FROM admin_audit"))
    }
    override fun users(query: String, includeEmail: Boolean, page: PageRequest): AdminPage<UserSummary> {
        val id = runCatching { UUID.fromString(query) }.getOrNull()
        val pattern = "%${query.replace("!", "!!").replace("%", "!%").replace("_", "!_")}%"
        val condition: String
        val values: List<Any?>
        when {
            query.isEmpty() -> { condition="TRUE"; values=emptyList() }
            id != null -> { condition="u.id=?"; values=listOf(id) }
            includeEmail -> { condition="(UPPER(p.player_code)=UPPER(?) OR p.display_name ILIKE ? ESCAPE '!' OR u.email_normalized ILIKE ? ESCAPE '!')"; values=listOf(query,pattern,pattern) }
            else -> { condition="(UPPER(p.player_code)=UPPER(?) OR p.display_name ILIKE ? ESCAPE '!')"; values=listOf(query,pattern) }
        }
        val from = "FROM users u JOIN profiles p ON p.user_id=u.id WHERE $condition"
        val items = rows("SELECT u.id,p.display_name,p.player_code,u.email_normalized,u.account_type,u.status,u.created_at,u.is_test_account,COALESCE((SELECT ps.experience_points FROM player_stats ps WHERE ps.user_id=u.id),0) AS xp $from ORDER BY u.created_at DESC,u.id LIMIT ? OFFSET ?", values + listOf(page.pageSize,page.offset)) {
            UserSummary(it.getString("id"),it.getString("display_name"),it.getString("email_normalized"),it.getString("account_type"),it.getString("status"),it.getTimestamp("created_at").time,it.getString("player_code"),PlayerProgression.levelForExperience(it.getInt("xp")),it.getBoolean("is_test_account"))
        }
        return page.result(items,count("SELECT count(*) $from",values))
    }
    override fun playerCommerce(from: Long, until: Long): PlayerCommerceOverview = rows("""
        SELECT (SELECT count(*)::text FROM store_purchases sp WHERE verified_at>=? AND verified_at<? AND ${notTestAccount("sp.user_id")}) AS purchases,
            (SELECT count(DISTINCT user_id)::text FROM store_purchases sp WHERE verified_at>=? AND verified_at<? AND ${notTestAccount("sp.user_id")}) AS buyers,
            (SELECT count(*)::text FROM rewarded_ad_grants ag WHERE verified_at>=? AND verified_at<? AND ${notTestAccount("ag.user_id")}) AS ads,
            (SELECT max(verified_at) FROM (SELECT verified_at FROM store_purchases sp WHERE verified_at<? AND ${notTestAccount("sp.user_id")}
                UNION ALL SELECT verified_at FROM rewarded_ad_grants ag WHERE verified_at<? AND ${notTestAccount("ag.user_id")}) recorded) AS freshness
        """, listOf(Timestamp(from),Timestamp(until),Timestamp(from),Timestamp(until),Timestamp(from),Timestamp(until),Timestamp(until),Timestamp(until))) {
        PlayerCommerceOverview(from,until,it.getString("purchases"),it.getString("buyers"),it.getString("ads"),freshness=it.getTimestamp("freshness")?.time)
    }.single()
    override fun playerCreation(actorId: String, requestId: String): PlayerCreationReceipt? = rows(
        "SELECT fingerprint,user_id FROM admin_player_creation_requests WHERE actor_id=? AND request_id=?", listOf(UUID.fromString(actorId),requestId)) {
        PlayerCreationReceipt(it.getString("fingerprint"),it.getString("user_id"))
    }.singleOrNull()
    override fun putPlayerCreation(actorId: String, requestId: String, receipt: PlayerCreationReceipt) {
        update("INSERT INTO admin_player_creation_requests(actor_id,request_id,fingerprint,user_id) VALUES (?,?,?,?)",
            UUID.fromString(actorId),requestId,receipt.fingerprint,UUID.fromString(receipt.userId))
    }
    override fun playerPasswordHash(id: String): String? = rows("SELECT password_hash FROM users WHERE id=?",listOf(UUID.fromString(id))) { it.getString(1) }.singleOrNull()
    override fun createSupportPlayer(id: String, email: String, displayName: String, passwordHash: String, now: Long): UserDetail {
        if (count("SELECT count(*) FROM users WHERE email_normalized=? AND status<>'DELETED'",listOf(email)) != 0L) conflict()
        val userId = UUID.fromString(id); val at = Timestamp(now)
        update("""INSERT INTO users(id,account_type,status,email_normalized,password_hash,support_email_verification_exempt,created_at,updated_at)
            VALUES (?,'REGISTERED','ACTIVE',?,?,TRUE,?,?)""",userId,email,passwordHash,at,at)
        update("INSERT INTO profiles(user_id,display_name,player_code,avatar_url,gender,created_at,updated_at) VALUES (?,?,?,?,'MALE',?,?)",
            userId,displayName,id.replace("-", "").take(10).uppercase(),com.hienthai.fastowin.protocol.DEFAULT_MALE_AVATAR_ID,at,at)
        com.hienthai.fastowin.server.analytics.AnalyticsFacts.recordRegistration(connection,id,now)
        return user(id) ?: unavailable()
    }
    override fun playerOverview(todayFrom: Long, todayUntil: Long): PlayerOverviewStats = rows("""
        WITH population AS (
            SELECT u.id,u.account_type,u.status,COALESCE(ps.total_matches,0) AS total_matches,
                COALESCE(ps.wins,0) AS wins,COALESCE(ps.losses,0) AS losses,COALESCE(ps.draws,0) AS draws,
                COALESCE(ps.elo_rating,1000) AS elo
            FROM users u JOIN profiles p ON p.user_id=u.id LEFT JOIN player_stats ps ON ps.user_id=u.id
            WHERE NOT u.is_test_account
        )
        SELECT count(*)::text AS total_players,
            (count(*) FILTER (WHERE account_type='REGISTERED'))::text AS registered_players,
            (count(*) FILTER (WHERE account_type='GUEST'))::text AS guest_players,
            (count(*) FILTER (WHERE status='ACTIVE'))::text AS playable_accounts,
            (SELECT count(*)::text FROM matches m WHERE ended_at>=? AND ended_at<? AND NOT EXISTS (
                SELECT 1 FROM match_players tmp JOIN users tu ON tu.id=tmp.user_id WHERE tmp.match_id=m.id AND tu.is_test_account)) AS matches_today,
            COALESCE(sum(total_matches::numeric),0)::text AS recorded_participations,
            COALESCE(sum(wins::numeric),0)::text AS recorded_wins,
            COALESCE(sum(losses::numeric),0)::text AS recorded_losses,
            COALESCE(sum(draws::numeric),0)::text AS recorded_draws,
            (count(*) FILTER (WHERE total_matches>0))::text AS played_profiles,
            (SELECT count(*)::text FROM clans) AS clan_count,
            (SELECT count(DISTINCT cm.user_id)::text FROM clan_members cm JOIN population p ON p.id=cm.user_id) AS clan_members,
            round(avg(elo::numeric),1)::text AS average_elo,max(elo) AS max_elo
        FROM population
        """, listOf(Timestamp(todayFrom), Timestamp(todayUntil))) {
        PlayerOverviewStats(it.getString("total_players"),it.getString("registered_players"),it.getString("guest_players"),
            it.getString("playable_accounts"),it.getString("matches_today"),it.getString("recorded_participations"),
            it.getString("recorded_wins"),it.getString("recorded_losses"),it.getString("recorded_draws"),
            it.getString("played_profiles"),it.getString("clan_count"),it.getString("clan_members"),
            it.getString("average_elo"),it.getObject("max_elo")?.let { value -> (value as Number).toInt() })
    }.single()
    override fun giftRecipient(reference: String): UserSummary? = rows("""SELECT u.id,p.display_name,p.player_code,u.email_normalized,u.account_type,u.status,u.created_at,u.is_test_account,COALESCE(ps.experience_points,0) AS xp
        FROM users u JOIN profiles p ON p.user_id=u.id LEFT JOIN player_stats ps ON ps.user_id=u.id WHERE u.account_type='REGISTERED' AND u.status<>'DELETED'
        AND (UPPER(p.player_code)=UPPER(?) OR u.email_normalized=?) LIMIT 2""",
        listOf(reference, reference.lowercase(java.util.Locale.ROOT))) {
        UserSummary(it.getString("id"),it.getString("display_name"),it.getString("email_normalized"),it.getString("account_type"),it.getString("status"),it.getTimestamp("created_at").time,it.getString("player_code"),PlayerProgression.levelForExperience(it.getInt("xp")),it.getBoolean("is_test_account"))
    }.singleOrNull()
    override fun user(id: String): UserDetail? = rows("""SELECT u.id,p.display_name,p.player_code,u.email_normalized,u.account_type,u.status,u.created_at,u.email_verified_at,u.support_email_verification_exempt,u.is_test_account,
        COALESCE(ps.experience_points,0) AS xp,COALESCE(ps.gold,0) AS gold,COALESCE(ps.gems,0) AS gems,COALESCE(ps.elo_rating,1000) AS elo,
        COALESCE(ps.total_matches,0) AS total_matches,COALESCE(ps.wins,0) AS wins,COALESCE(ps.losses,0) AS losses,COALESCE(ps.draws,0) AS draws,
        c.id AS clan_id,c.name AS clan_name,(SELECT max(s.last_seen_at) FROM sessions s WHERE s.user_id=u.id) AS last_activity
        FROM users u JOIN profiles p ON p.user_id=u.id LEFT JOIN player_stats ps ON ps.user_id=u.id
        LEFT JOIN clan_members cm ON cm.user_id=u.id LEFT JOIN clans c ON c.id=cm.clan_id WHERE u.id=?""", listOf(UUID.fromString(id))) {
        val xp=it.getInt("xp")
        UserDetail(it.getString("id"),it.getString("display_name"),it.getString("email_normalized"),it.getString("account_type"),it.getString("status"),it.getTimestamp("created_at").time,
            PlayerProgression.levelForExperience(xp),xp,it.getInt("gold"),it.getInt("gems"),it.getInt("elo"),it.getString("clan_id"),it.getString("clan_name"),it.getTimestamp("last_activity")?.time,it.getString("player_code"),it.getInt("total_matches"),it.getInt("wins"),it.getInt("losses"),it.getInt("draws"),it.getTimestamp("email_verified_at") != null,it.getBoolean("support_email_verification_exempt"),it.getBoolean("is_test_account"))
    }.singleOrNull()
    override fun setTestAccount(id: String, enabled: Boolean): Boolean? = connection.setTestAccountFlag(id, enabled)
    override fun grantTestPack(id: String, requestId: String, now: Long): TestPackGrant? = connection.grantTestAccountPack(id, requestId, now)
    override fun matches(id: String, page: PageRequest): AdminPage<MatchEntry> {
        val from="FROM match_players mp JOIN matches m ON m.id=mp.match_id WHERE mp.user_id=?"
        val values=listOf(UUID.fromString(id))
        val items=rows("SELECT m.id,m.match_type,mp.outcome,mp.score,m.ended_at $from ORDER BY m.ended_at DESC,m.id LIMIT ? OFFSET ?",values+listOf(page.pageSize,page.offset)) {
            MatchEntry(it.getString("id"),it.getString("match_type"),it.getString("outcome"),it.getInt("score"),it.getTimestamp("ended_at").time)
        }
        return page.result(items,count("SELECT count(*) $from",values))
    }
    override fun wallet(id: String, giftsOnly: Boolean, page: PageRequest): AdminPage<WalletEntry> {
        val from="FROM wallet_transactions WHERE user_id=?" + if (giftsOnly) " AND source_type IN ('ADMIN_GIFT','COMPENSATION','GIFT_CODE')" else ""
        val values=listOf(UUID.fromString(id))
        val items=rows("SELECT id,source_type,source_id,gold_delta,gems_delta,xp_delta,created_at,play_credit_delta $from ORDER BY created_at DESC,id LIMIT ? OFFSET ?",values+listOf(page.pageSize,page.offset)) {
            WalletEntry(it.getString("id"),it.getString("source_type"),it.getString("source_id"),it.getInt("gold_delta"),it.getInt("gems_delta"),it.getInt("xp_delta"),it.getTimestamp("created_at").time,it.getInt("play_credit_delta"))
        }
        return page.result(items,count("SELECT count(*) $from",values))
    }
}
private fun PreparedStatement.bind(values: List<Any?>) { values.forEachIndexed { index, value -> setObject(index+1,value) } }
