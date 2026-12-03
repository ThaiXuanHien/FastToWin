package com.hienthai.fastowin.server.admin

import kotlinx.serialization.Serializable
import com.hienthai.fastowin.server.legacyFallback

@Serializable enum class AdminRole { OWNER, OPERATOR, SUPPORT }
@Serializable data class AdminIdentity(val id: String, val email: String, val role: AdminRole, val active: Boolean = true, val mfaEnabled: Boolean = false)
@Serializable data class AdminSessionResponse(val admin: AdminIdentity, val csrfToken: String)
@Serializable data class AdminLoginRequest(val email: String, val password: String)
@Serializable data class CreateAdminRequest(val email: String, val password: String, val role: AdminRole, val reason: String, val requestId: String)
@Serializable data class CreatePlayerRequest(val email: String, val displayName: String, val password: String, val reason: String, val requestId: String)
/** Owner-only: turns the internal test-account flag on or off for one player. */
@Serializable data class SetTestAccountRequest(val enabled: Boolean, val reason: String, val requestId: String)
/** Owner-only, irreversible: [playerCode] must repeat the target's public code as a typed confirmation. */
@Serializable data class DeletePlayerRequest(val playerCode: String, val reason: String, val requestId: String)
@Serializable data class DeletePlayerResponse(val id: String, val playerCode: String, val deleted: Boolean)
/** Owner-only: tops a flagged test account up to the full test pack (see [TestAccountPack]). */
@Serializable data class GrantTestPackRequest(val reason: String, val requestId: String)
data class PlayerCreationReceipt(val fingerprint: String, val userId: String)
@Serializable data class ChangeAdminAccessRequest(val role: AdminRole, val active: Boolean, val reason: String, val requestId: String)
@Serializable data class AdminError(val code: String, val message: String)
@Serializable data class AdminOk(val ok: Boolean = true)
@Serializable data class AdminPage<T>(val items: List<T>, val page: Int, val pageSize: Int, val total: Long)
@Serializable data class UserSummary(val id: String, val displayName: String, val email: String?, val accountType: String, val status: String, val createdAtEpochMillis: Long, val playerCode: String = "", val level: Int? = null, val testAccount: Boolean = false)
@Serializable data class UserDetail(
    val id: String, val displayName: String, val email: String?, val accountType: String, val status: String,
    val createdAtEpochMillis: Long, val level: Int, val xp: Int, val gold: Int, val gems: Int, val elo: Int,
    val clanId: String?, val clanName: String?, val lastActivityAtEpochMillis: Long?, val playerCode: String = "",
    val totalMatches: Int? = null, val wins: Int? = null, val losses: Int? = null, val draws: Int? = null,
    val emailVerified: Boolean = false, val supportEmailVerificationExempt: Boolean = false,
    /** Internal test account: excluded from metrics and public rankings, matched only with other test accounts. */
    val testAccount: Boolean = false
) {
    fun summary() = UserSummary(id, displayName, email, accountType, status, createdAtEpochMillis, playerCode, level, testAccount)
}
/** Profile population matches the directory, including DELETED accounts. Counts are decimal strings;
 * null means the storage cannot supply that metric. Matches are unique completed persisted matches.
 * Recorded results are participant totals, not unique match totals. Elo includes unplayed profiles
 * with the same default rating (1000) as player details. Clan count includes empty clans. */
data class PlayerOverviewStats(
    val totalPlayers: String?, val registeredPlayers: String?, val guestPlayers: String?, val playableAccounts: String?,
    val matchesToday: String?, val recordedParticipations: String?, val recordedWins: String?, val recordedLosses: String?,
    val recordedDraws: String?, val playedProfiles: String?, val clanCount: String?, val clanMembers: String?,
    val averageElo: String?, val maxElo: Int?
)
@Serializable data class PlayerOverviewResponse(
    val snapshotAt: Long, val todayFrom: Long, val todayUntil: Long,
    val totalPlayers: String?, val registeredPlayers: String?, val guestPlayers: String?, val playableAccounts: String?,
    val matchesToday: String?, val recordedParticipations: String?, val recordedWins: String?, val recordedLosses: String?,
    val recordedDraws: String?, val playedProfiles: String?, val clanCount: String?, val clanMembers: String?,
    val averageElo: String?, val maxElo: Int?, val commerce: PlayerCommerceOverview? = null
)
/** Retained, server-verified receipts/grants in [from, until); not client impressions or revenue. */
@Serializable data class PlayerCommerceOverview(val from: Long, val until: Long, val iapPurchases: String?,
    val iapBuyers: String?, val rewardedAdViews: String?, val coverage: String = "RECORDED", val freshness: Long? = null)
@Serializable data class MatchEntry(val id: String, val matchType: String, val outcome: String, val score: Int, val finishedAtEpochMillis: Long)
@Serializable data class WalletEntry(val id: String, val sourceType: String, val sourceId: String, val goldDelta: Int, val gemsDelta: Int, val xpDelta: Int, val createdAtEpochMillis: Long, val playCreditDelta: Int = 0)
@Serializable data class AuditEntry(
    val id: String, val actorId: String?, val action: String, val targetId: String?, val requestId: String?, val reason: String?,
    val beforeSummary: String?, val afterSummary: String?, val createdAtEpochMillis: Long
)

class AdminException(val status: Int, val code: String, override val message: String) : RuntimeException(message)
internal fun invalid(): Nothing = throw AdminException(400, "INVALID_REQUEST", legacyFallback("Yêu cầu không hợp lệ."))
internal fun unauthorized(): Nothing = throw AdminException(401, "UNAUTHORIZED", legacyFallback("Phiên quản trị không hợp lệ hoặc đã hết hạn."))
internal fun forbidden(): Nothing = throw AdminException(403, "FORBIDDEN", legacyFallback("Bạn không có quyền thực hiện thao tác này."))
internal fun missing(): Nothing = throw AdminException(404, "NOT_FOUND", legacyFallback("Không tìm thấy dữ liệu."))
internal fun conflict(): Nothing = throw AdminException(409, "CONFLICT", legacyFallback("Yêu cầu xung đột với dữ liệu hiện tại."))
internal fun unavailable(): Nothing = throw AdminException(503, "STORAGE_UNAVAILABLE", legacyFallback("Kho dữ liệu người chơi chưa sẵn sàng."))

data class PageRequest(val page: Int = 0, val pageSize: Int = 25) {
    init { if (page < 0 || pageSize !in 1..100 || page.toLong() * pageSize > Int.MAX_VALUE) invalid() }
    val offset: Int get() = page * pageSize
    fun <T> result(items: List<T>, total: Long) = AdminPage(items, page, pageSize, total)
}
// Internal records deliberately have no serializer; only safe DTOs cross the HTTP boundary.
data class AdminAccount(val identity: AdminIdentity, val passwordHash: String)
data class AdminSession(val tokenHash: String, val adminId: String, val csrfHash: String, val expiresAtEpochMillis: Long, val revoked: Boolean = false)
data class AdminLogin(val token: String, val response: AdminSessionResponse)
/** ADM-04: second login step. [mode] is VERIFY for enrolled accounts and ENROLL for first setup. */
@Serializable data class AdminMfaChallengeResponse(val mfa: String, val challengeToken: String, val secret: String? = null, val otpauthUri: String? = null)
@Serializable data class AdminMfaVerifyRequest(val challengeToken: String, val code: String? = null, val recoveryCode: String? = null)
/** Recovery codes are returned once, right after enrollment, and never again. */
@Serializable data class AdminMfaSessionResponse(val admin: AdminIdentity, val csrfToken: String, val recoveryCodes: List<String> = emptyList())
@Serializable data class AdminMfaResetRequest(val reason: String, val requestId: String)
sealed interface AdminLoginOutcome {
    data class Session(val login: AdminLogin) : AdminLoginOutcome
    data class Challenge(val response: AdminMfaChallengeResponse) : AdminLoginOutcome
}
data class AdminMfaLogin(val token: String, val response: AdminMfaSessionResponse)
data class AdminMfaRecord(val adminId: String, val secretCiphertext: String, val enabled: Boolean, val lastUsedStep: Long)
data class AdminMfaChallenge(val tokenHash: String, val adminId: String, val enrollment: Boolean, val attempts: Int, val expiresAtEpochMillis: Long)
data class AdminDeduplication(val fingerprint: String, val identity: AdminIdentity)
