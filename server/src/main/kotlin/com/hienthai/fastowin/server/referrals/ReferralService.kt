package com.hienthai.fastowin.server.referrals

import com.hienthai.fastowin.protocol.ReferralClaimResponse
import com.hienthai.fastowin.protocol.ReferralErrorCodes
import com.hienthai.fastowin.protocol.ReferralReward
import com.hienthai.fastowin.protocol.ReferralSummary
import com.hienthai.fastowin.protocol.normalizeReferralCode
import com.hienthai.fastowin.protocol.referralShareLink
import com.hienthai.fastowin.server.admin.AdminAuthorizationLock
import com.hienthai.fastowin.server.admin.AdminException
import com.hienthai.fastowin.server.admin.AdminRole
import com.hienthai.fastowin.server.admin.AdminService
import com.hienthai.fastowin.server.admin.AuditEntry
import com.hienthai.fastowin.server.admin.JdbcAdminTransaction
import com.hienthai.fastowin.server.legacyFallback
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.sql.Connection
import java.sql.SQLException
import java.util.UUID
import javax.sql.DataSource

class PostgresReferralRepository(private val source: DataSource) {
    internal suspend fun <T> transaction(admin: Boolean = false, block: JdbcReferralStore.(Connection) -> T): T =
        withContext(Dispatchers.IO) {
            source.connection.use { c ->
                c.autoCommit = false
                try {
                    if (admin) AdminAuthorizationLock.shared(c)
                    JdbcReferralStore(c).block(c).also { c.commit() }
                } catch (error: Throwable) { c.rollback(); throw error }
            }
        }
}

class ReferralException(val status: Int, val code: String, message: String) : RuntimeException(message)

@Serializable
data class ReferralAdminSettings(
    val enabled: Boolean,
    val inviterGold: Int,
    val inviterGems: Int,
    val newPlayerGold: Int,
    val newPlayerGems: Int,
    val monthlyLimit: Int,
    val version: Int,
    val updatedAtEpochMillis: Long
)

@Serializable
data class SaveReferralSettingsRequest(
    val enabled: Boolean,
    val inviterGold: Int,
    val inviterGems: Int,
    val newPlayerGold: Int,
    val newPlayerGems: Int,
    val monthlyLimit: Int,
    val version: Int,
    val reason: String
)

data class ReferralAdminContext(val token: String?, val csrfToken: String?, val origin: String?)

/** Friend invites with rewards (issue #187). */
class ReferralService(
    private val repository: PostgresReferralRepository?,
    private val admins: AdminService? = null,
    private val nowMillis: () -> Long = System::currentTimeMillis
) {
    private suspend fun <T> storage(admin: Boolean = false, block: JdbcReferralStore.(Connection) -> T): T = try {
        (repository ?: unavailable()).transaction(admin, block)
    } catch (error: CancellationException) { throw error } catch (error: SQLException) {
        System.err.println("Referral storage failed: SQLState=${error.sqlState} ${error.message?.take(300)}")
        unavailable()
    }

    suspend fun summary(playerId: String): ReferralSummary {
        val userId = playerId.toUuid()
        val now = nowMillis()
        return storage { summary(userId, now) }
    }

    suspend fun claim(playerId: String, rawCode: String): ReferralClaimResponse {
        val userId = playerId.toUuid()
        val code = normalizeReferralCode(rawCode) ?: rejected(ReferralErrorCodes.INVALID_CODE)
        val now = nowMillis()
        return storage {
            when (val outcome = claim(userId, code, now)) {
                is ReferralClaimOutcome.Rejected -> rejected(outcome.code)
                is ReferralClaimOutcome.Success -> ReferralClaimResponse(summary(userId, now), outcome.inviterName,
                    outcome.inviterAvatarId, outcome.inviterFrameId)
            }
        }
    }

    /** Inviter's display name for the public invite page; 404 when the code is unknown or invites are off. */
    suspend fun invitePreview(rawCode: String): com.hienthai.fastowin.protocol.ReferralInvitePreview {
        val code = normalizeReferralCode(rawCode) ?: throw ReferralException(404, "NOT_FOUND", "Not found.")
        return storage {
            if (!settings().enabled) throw ReferralException(404, "NOT_FOUND", "Not found.")
            val name = invitePreview(code) ?: throw ReferralException(404, "NOT_FOUND", "Not found.")
            com.hienthai.fastowin.protocol.ReferralInvitePreview(code, name)
        }
    }

    /** Pays out a referral that only waited for the email check. Failures never undo the verification. */
    suspend fun onEmailVerified(userId: UUID) {
        if (repository == null) return
        try {
            val now = nowMillis()
            repository.transaction { completeIfQualified(userId, now) }
        } catch (error: CancellationException) { throw error } catch (error: Exception) {
            System.err.println("Referral completion after email verification failed: ${error.javaClass.simpleName}: ${error.message?.take(300)}")
        }
    }

    private fun JdbcReferralStore.summary(userId: UUID, now: Long): ReferralSummary {
        val settings = settings()
        val (code, createdAt) = account(userId) ?: throw ReferralException(401, "UNAUTHORIZED", "Sign in required.")
        val own = ownProgress(userId)
        val deadline = JdbcReferralStore.claimDeadline(createdAt)
        return ReferralSummary(
            enabled = settings.enabled,
            code = code,
            link = referralShareLink(code),
            inviterReward = settings.inviterReward,
            newPlayerReward = settings.newPlayerReward,
            monthlyLimit = settings.monthlyLimit,
            rewardedThisMonth = rewardedThisMonth(userId, now),
            invitees = invitees(userId),
            invitedBy = own,
            claimOpenUntilEpochMillis = deadline.takeIf { own == null && settings.enabled && now <= it }
        )
    }

    suspend fun adminSettings(context: ReferralAdminContext): ReferralAdminSettings = storage(admin = true) { c ->
        authorize(c, context)
        settings().toAdmin()
    }

    suspend fun saveAdminSettings(context: ReferralAdminContext, request: SaveReferralSettingsRequest): ReferralAdminSettings {
        val reason = request.reason.trim()
        if (reason.length !in 1..500 || reason.any(Char::isISOControl) ||
            request.inviterGold !in 0..100_000 || request.newPlayerGold !in 0..100_000 ||
            request.inviterGems !in 0..10_000 || request.newPlayerGems !in 0..10_000 ||
            request.monthlyLimit !in 0..100 || request.version < 1) invalid()
        return storage(admin = true) { c ->
            val actor = authorize(c, context, mutation = true)
            val previous = settings(forUpdate = true)
            if (previous.version != request.version) {
                throw ReferralException(409, "CONFLICT", legacyFallback("Cấu hình vừa được người khác thay đổi. Tải lại rồi thử lại."))
            }
            val next = ReferralSettings(
                enabled = request.enabled,
                inviterReward = ReferralReward(request.inviterGold, request.inviterGems),
                newPlayerReward = ReferralReward(request.newPlayerGold, request.newPlayerGems),
                monthlyLimit = request.monthlyLimit,
                version = previous.version + 1,
                updatedAtEpochMillis = nowMillis()
            )
            saveSettings(next)
            JdbcAdminTransaction(c).appendAudit(AuditEntry(
                UUID.randomUUID().toString(), actor, "REFERRAL_SETTINGS_UPDATE", null, null, reason,
                previous.auditSummary(), next.auditSummary(), next.updatedAtEpochMillis
            ))
            next.toAdmin()
        }
    }

    private fun authorize(c: Connection, context: ReferralAdminContext, mutation: Boolean = false): String {
        val service = admins ?: unavailable()
        val identity = try {
            if (mutation) service.requireOrigin(context.origin) else context.origin?.let(service::requireOrigin)
            service.authorize(JdbcAdminTransaction(c), context.token, context.csrfToken, mutation, ownerOnly = mutation)
        } catch (error: AdminException) { throw ReferralException(error.status, error.code, error.message) }
        if (identity.role == AdminRole.SUPPORT && mutation) {
            throw ReferralException(403, "FORBIDDEN", legacyFallback("Bạn không có quyền thực hiện thao tác này."))
        }
        return identity.id
    }

    private fun ReferralSettings.toAdmin() = ReferralAdminSettings(
        enabled, inviterReward.gold, inviterReward.gems, newPlayerReward.gold, newPlayerReward.gems,
        monthlyLimit, version, updatedAtEpochMillis
    )

    private fun ReferralSettings.auditSummary() =
        "version=$version;enabled=$enabled;inviter=${inviterReward.gold}g/${inviterReward.gems}gem;" +
            "newPlayer=${newPlayerReward.gold}g/${newPlayerReward.gems}gem;monthlyLimit=$monthlyLimit"

    private fun String.toUuid(): UUID = runCatching { UUID.fromString(this) }.getOrNull()
        ?: throw ReferralException(401, "UNAUTHORIZED", "Sign in required.")

    private fun rejected(code: String): Nothing = throw ReferralException(
        if (code == ReferralErrorCodes.DISABLED) 403 else 400, code, code
    )

    private fun invalid(): Nothing = throw ReferralException(400, "INVALID_REQUEST", legacyFallback("Yêu cầu không hợp lệ."))

    private fun unavailable(): Nothing = throw ReferralException(503, "STORAGE_UNAVAILABLE", "Referral storage is unavailable.")
}
