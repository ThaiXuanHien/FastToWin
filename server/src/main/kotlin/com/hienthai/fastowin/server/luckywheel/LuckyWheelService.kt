package com.hienthai.fastowin.server.luckywheel

import com.hienthai.fastowin.protocol.LuckyWheelAdminView
import com.hienthai.fastowin.protocol.LuckyWheelDefinition
import com.hienthai.fastowin.protocol.LuckyWheelPublishRequest
import com.hienthai.fastowin.protocol.LuckyWheelPurchaseRequest
import com.hienthai.fastowin.protocol.LuckyWheelPurchaseResponse
import com.hienthai.fastowin.protocol.LuckyWheelRewardCatalog
import com.hienthai.fastowin.protocol.LuckyWheelSpinRequest
import com.hienthai.fastowin.protocol.LuckyWheelSpinResponse
import com.hienthai.fastowin.protocol.LuckyWheelStateResponse
import com.hienthai.fastowin.protocol.LuckyWheelStats
import com.hienthai.fastowin.protocol.LuckyWheelValidateRequest
import com.hienthai.fastowin.protocol.LuckyWheelValidation
import com.hienthai.fastowin.server.admin.AdminAuthorizationLock
import com.hienthai.fastowin.server.admin.AdminException
import com.hienthai.fastowin.server.admin.AdminIdentity
import com.hienthai.fastowin.server.admin.AdminRole
import com.hienthai.fastowin.server.admin.AdminService
import com.hienthai.fastowin.server.admin.AuditEntry
import com.hienthai.fastowin.server.admin.JdbcAdminTransaction
import com.hienthai.fastowin.server.avatars.loadAvatarFrameDefinitions
import com.hienthai.fastowin.server.avatars.managedAvatarFrames
import com.hienthai.fastowin.server.legacyFallback
import com.hienthai.fastowin.server.titles.loadManagedTitles
import com.hienthai.fastowin.server.titles.managedTitles
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.sql.Connection
import java.sql.SQLException
import java.util.UUID
import javax.sql.DataSource

class PostgresLuckyWheelRepository(private val source: DataSource) {
    internal suspend fun <T> transaction(block: (Connection) -> T): T = withContext(Dispatchers.IO) {
        source.connection.use { c ->
            c.autoCommit = false
            try { block(c).also { c.commit() } } catch (error: Throwable) { c.rollback(); throw error }
        }
    }

    /** Admin work holds the admin authorization lock shared, so a revoked session cannot slip a change through. */
    internal suspend fun <T> admin(block: (Connection) -> T): T = transaction { c ->
        AdminAuthorizationLock.shared(c)
        block(c)
    }
}

private val REQUEST_ID = Regex("^[A-Za-z0-9_-]{1,128}$")

/** Player side of the lucky wheel (issue #189). */
class LuckyWheelService(
    private val repository: PostgresLuckyWheelRepository?,
    private val newIntentAllowed: () -> Boolean = { true },
    private val nowMillis: () -> Long = System::currentTimeMillis
) {
    private suspend fun <T> storage(block: (Connection) -> T): T = try {
        (repository ?: unavailable()).transaction(block)
    } catch (error: CancellationException) { throw error } catch (error: SQLException) {
        System.err.println("Lucky wheel storage failed: SQLState=${error.sqlState} ${error.message?.take(300)}")
        unavailable()
    }

    suspend fun state(playerId: String): LuckyWheelStateResponse {
        val now = nowMillis()
        return storage { JdbcLuckyWheelStore(it).state(playerId, now) }
    }

    suspend fun spin(playerId: String, request: LuckyWheelSpinRequest): LuckyWheelSpinResponse {
        if (!REQUEST_ID.matches(request.requestId)) throw AdminException(400, "INVALID_REQUEST", "Invalid request id.")
        val now = nowMillis()
        return storage { c ->
            val store = JdbcLuckyWheelStore(c)
            val spin = store.spin(playerId, request.requestId, request.source, now, purchased = request.purchased, bonus = request.bonus)
            LuckyWheelSpinResponse(spin, store.state(playerId, now))
        }
    }

    suspend fun purchase(playerId: String, request: LuckyWheelPurchaseRequest): LuckyWheelPurchaseResponse {
        if (!REQUEST_ID.matches(request.requestId)) throw AdminException(400, "INVALID_REQUEST", "Invalid request id.")
        if (!newIntentAllowed()) throw AdminException(503, "MAINTENANCE", "Purchases are paused for maintenance.")
        val now = nowMillis()
        return storage { c ->
            val store = JdbcLuckyWheelStore(c)
            val gems = store.purchase(playerId, request.requestId, request.spins, now)
            LuckyWheelPurchaseResponse(store.state(playerId, now), gems)
        }
    }

    private fun unavailable(): Nothing = throw AdminException(503, "STORAGE_UNAVAILABLE", "Lucky wheel storage is unavailable.")
}

data class LuckyWheelAdminContext(val token: String?, val csrfToken: String?, val origin: String?)

/**
 * Admin side: Owner and Operator read the configuration and statistics; only the Owner publishes.
 * Published versions are immutable and audited; a future effective time schedules the change.
 */
class LuckyWheelAdminService(
    private val repository: PostgresLuckyWheelRepository?,
    private val admins: AdminService?,
    private val nowMillis: () -> Long = System::currentTimeMillis
) {
    private suspend fun <T> storage(block: (Connection) -> T): T = try {
        (repository ?: unavailable()).admin(block)
    } catch (error: CancellationException) { throw error } catch (error: SQLException) {
        System.err.println("Lucky wheel admin storage failed: SQLState=${error.sqlState} ${error.message?.take(300)}")
        unavailable()
    }

    private fun Connection.authorize(context: LuckyWheelAdminContext, mutation: Boolean = false, owner: Boolean = false): AdminIdentity {
        val service = admins ?: unavailable()
        if (mutation) service.requireOrigin(context.origin) else context.origin?.let(service::requireOrigin)
        return service.authorize(JdbcAdminTransaction(this), context.token, context.csrfToken, mutation, owner).also {
            if (it.role == AdminRole.SUPPORT) throw AdminException(403, "FORBIDDEN", legacyFallback("Bạn không có quyền thực hiện thao tác này."))
        }
    }

    suspend fun view(context: LuckyWheelAdminContext): LuckyWheelAdminView = storage { c ->
        c.authorize(context)
        view(c, nowMillis())
    }

    suspend fun validate(context: LuckyWheelAdminContext, request: LuckyWheelValidateRequest): LuckyWheelValidation = storage { c ->
        c.authorize(context)
        LuckyWheelValidation(problems(c, request.definition))
    }

    suspend fun publish(context: LuckyWheelAdminContext, request: LuckyWheelPublishRequest): LuckyWheelAdminView = storage { c ->
        val actor = c.authorize(context, mutation = true, owner = true)
        val reason = request.reason.trim()
        if (reason.isEmpty() || reason.length > 500 || reason.any(Char::isISOControl))
            throw AdminException(400, "INVALID_REQUEST", legacyFallback("Cần nhập lý do (tối đa 500 ký tự)."))
        val now = nowMillis()
        val effectiveFrom = request.effectiveFromEpochMillis ?: now
        if (effectiveFrom < now - 60_000 || effectiveFrom > now + 90L * 86_400_000)
            throw AdminException(400, "INVALID_REQUEST", legacyFallback("Thời điểm áp dụng phải từ bây giờ đến tối đa 90 ngày tới."))
        val store = JdbcLuckyWheelStore(c)
        store.lockAdmin()
        val latest = store.latestVersion()
        if (latest != request.expectedLatestVersion)
            throw AdminException(409, "STALE_VERSION", legacyFallback("Cấu hình vòng quay vừa được thay đổi. Tải lại trước khi xuất bản."))
        val problems = problems(c, request.definition)
        if (problems.isNotEmpty()) throw AdminException(400, "LUCKY_WHEEL_INVALID", problems.joinToString("\n"))
        val before = store.live(now)
        store.insertConfig(latest + 1, request.definition, maxOf(effectiveFrom, now), actor.email, reason, now)
        JdbcAdminTransaction(c).appendAudit(luckyWheelPublishAudit(
            actor.id, latest + 1, reason,
            before?.let { summary(it.version, it.definition) }, summary(latest + 1, request.definition) + ";from=${maxOf(effectiveFrom, now)}", now
        ))
        view(c, now)
    }

    suspend fun stats(context: LuckyWheelAdminContext, days: Int): LuckyWheelStats = storage { c ->
        c.authorize(context)
        val now = nowMillis()
        val today = luckyWheelDay(now)
        LuckyWheelStats(JdbcLuckyWheelStore(c).stats(today.minusDays((days.coerceIn(1, 90) - 1).toLong()), today), now)
    }

    private fun view(c: Connection, now: Long): LuckyWheelAdminView {
        val store = JdbcLuckyWheelStore(c)
        return LuckyWheelAdminView(store.live(now), store.scheduled(now), store.history(20), catalog(c), now)
    }

    private fun catalog(c: Connection) = LuckyWheelRewardCatalog(
        managedAvatarFrames(c.loadAvatarFrameDefinitions()).map { it.definition },
        managedTitles(c.loadManagedTitles()).map { it.definition }
    )

    private fun problems(c: Connection, definition: LuckyWheelDefinition): List<String> {
        val catalog = catalog(c)
        return LuckyWheelRules.validate(definition, { id -> catalog.frames.any { it.id == id } }, { id -> catalog.titles.any { it.id == id } })
    }

    // admin_audit keeps at most 500 characters per summary.
    private fun summary(version: Int, definition: LuckyWheelDefinition) = listOf(
        "version=$version", "enabled=${definition.enabled}", "ads=${definition.adSpinsPerDay}",
        "slots=" + definition.slots.joinToString(",") { s ->
            "${s.kind.name.take(3)}${s.amount}" + (s.frameId?.let { "+$it" } ?: "") + (s.titleId?.let { "+$it" } ?: "") +
                (if (s.duplicateGems > 0) "/dup${s.duplicateGems}" else "") + "@${s.weight}"
        }
    ).joinToString(";").take(500)

    private fun unavailable(): Nothing = throw AdminException(503, "STORAGE_UNAVAILABLE", legacyFallback("Kho dữ liệu vòng quay chưa sẵn sàng."))
}

/**
 * Audit row for a published wheel version. `admin_audit_log.target_id` is a UUID column, so the target is a
 * name-based UUID of "lucky-wheel:<version>" (same approach as the clan race), not the plain string.
 */
internal fun luckyWheelPublishAudit(actorId: String?, version: Int, reason: String, before: String?, after: String, now: Long) = AuditEntry(
    UUID.randomUUID().toString(), actorId, "LUCKY_WHEEL_PUBLISH",
    UUID.nameUUIDFromBytes("lucky-wheel:$version".toByteArray()).toString(), null, reason, before, after, now
)
