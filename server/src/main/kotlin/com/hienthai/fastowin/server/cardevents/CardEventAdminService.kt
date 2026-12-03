package com.hienthai.fastowin.server.cardevents

import com.hienthai.fastowin.protocol.CardEventDefinition
import com.hienthai.fastowin.protocol.CardEventPhase
import com.hienthai.fastowin.protocol.CardEventState
import com.hienthai.fastowin.server.admin.AdminException
import com.hienthai.fastowin.server.legacyFallback
import com.hienthai.fastowin.server.admin.AdminIdentity
import com.hienthai.fastowin.server.admin.AdminRole
import com.hienthai.fastowin.server.admin.AdminService
import com.hienthai.fastowin.server.admin.AuditEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.IOException
import java.sql.SQLException
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Base64
import java.util.UUID
import javax.imageio.ImageIO
import javax.imageio.stream.MemoryCacheImageInputStream

data class CardEventAdminContext(val token: String?, val csrfToken: String?, val origin: String?)

internal const val CARD_EVENT_MAX_PNG_BYTES = 256 * 1024
internal const val CARD_EVENT_MAX_IMAGE_REQUEST_BYTES = 360 * 1024
internal const val CARD_EVENT_BANNER = "banner"
private val VIETNAM = ZoneOffset.ofHours(7)
private val DISPLAY_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(VIETNAM)

/**
 * Admin workflow for card collection events (issue #173, PR 3): drafts, artwork, preview,
 * publishing, cancellation, cloning and statistics. Owner and Operator prepare drafts; only
 * the Owner publishes or cancels. Every change bumps the event version and is audited.
 */
class CardEventAdminService(
    private val repository: PostgresCardEventRepository?,
    private val admins: AdminService?,
    private val nowMillis: () -> Long = System::currentTimeMillis
) {
    private suspend fun <T> storage(block: JdbcCardEventAdminStore.() -> T): T = try {
        (repository ?: unavailable()).admin(block)
    } catch (error: CancellationException) { throw error } catch (error: SQLException) {
        // The EXCLUDE constraint is the last line of defence when two publishes race.
        if (error.sqlState == "23P01") throw AdminException(409, "CARD_EVENT_OVERLAP", legacyFallback("Trùng thời gian với một sự kiện thẻ khác đã lên lịch."))
        System.err.println("Card event admin storage failed: SQLState=${error.sqlState} ${error.message?.take(300)}")
        unavailable()
    }

    private fun JdbcCardEventAdminStore.authorize(context: CardEventAdminContext, mutation: Boolean = false, owner: Boolean = false): AdminIdentity {
        val service = admins ?: unavailable()
        if (mutation) service.requireOrigin(context.origin) else context.origin?.let(service::requireOrigin)
        return service.authorize(admin, context.token, context.csrfToken, mutation, owner).also {
            if (it.role == AdminRole.SUPPORT) throw AdminException(403, "FORBIDDEN", legacyFallback("Bạn không có quyền thực hiện thao tác này."))
        }
    }

    suspend fun list(context: CardEventAdminContext): CardEventAdminList = storage {
        authorize(context)
        val now = nowMillis()
        CardEventAdminList(list().map { summary(it, now) }, now)
    }

    suspend fun rewards(context: CardEventAdminContext): CardEventRewardCatalog = storage {
        authorize(context)
        CardEventRewardCatalog(frames(), titles())
    }

    suspend fun detail(context: CardEventAdminContext, id: String): CardEventAdminView = storage {
        authorize(context)
        view(find(validId(id)) ?: notFound(), nowMillis())
    }

    suspend fun image(context: CardEventAdminContext, id: String, key: String): Pair<Int, ByteArray>? = storage {
        authorize(context)
        image(validId(id), key)
    }

    suspend fun create(context: CardEventAdminContext, request: CardEventDraftRequest): CardEventAdminView = storage {
        val actor = authorize(context, mutation = true)
        val reason = reason(request.reason)
        if (request.expectedVersion != 0L) stale()
        val now = nowMillis()
        val definition = withImages(request.definition, emptyMap())
        requireValid(definition)
        val id = UUID.randomUUID().toString()
        insert(id, definition, now)
        val created = find(id)!!
        audit(actor, "CARD_EVENT_CREATE", id, reason, null, created)
        view(created, now)
    }

    suspend fun update(context: CardEventAdminContext, id: String, request: CardEventDraftRequest): CardEventAdminView = storage {
        val actor = authorize(context, mutation = true)
        val reason = reason(request.reason)
        val now = nowMillis()
        val before = find(validId(id), forUpdate = true) ?: notFound()
        if (before.version != request.expectedVersion) stale()
        val scope = editScope(before, now)
        var definition = withImages(request.definition, images(id))
        when (scope) {
            CardEventEditScope.NONE -> locked(legacyFallback("Sự kiện đã kết thúc hoặc đã hủy nên không thể sửa."))
            CardEventEditScope.SAFE -> requireSafeChange(before.definition, definition)
            CardEventEditScope.FULL -> {
                if (before.state == CardEventState.DRAFT) {
                    keepImages(id, definition.cards.map { it.code }.toSet() + CARD_EVENT_BANNER)
                    definition = withImages(definition, images(id))
                }
            }
        }
        requireValid(definition)
        // A scheduled event must stay publishable after every edit.
        if (before.state == CardEventState.SCHEDULED) readiness(id, definition, now, requireFutureEnd = false).takeIf { it.isNotEmpty() }?.let(::notReady)
        save(id, Math.addExact(before.version, 1), before.state, definition, now)
        val after = find(id)!!
        audit(actor, "CARD_EVENT_UPDATE", id, reason, before, after)
        view(after, now)
    }

    suspend fun uploadImage(context: CardEventAdminContext, id: String, key: String, request: CardEventImageRequest): CardEventAdminView {
        val png = withContext(Dispatchers.Default) { cardEventPng(request.pngBase64, banner = key == CARD_EVENT_BANNER) }
        return storage {
            val actor = authorize(context, mutation = true)
            val reason = reason(request.reason)
            val now = nowMillis()
            val before = find(validId(id), forUpdate = true) ?: notFound()
            if (before.version != request.expectedVersion) stale()
            if (editScope(before, now) == CardEventEditScope.NONE) locked(legacyFallback("Sự kiện đã kết thúc hoặc đã hủy nên không thể đổi ảnh."))
            if (key != CARD_EVENT_BANNER && before.definition.cards.none { it.code == key }) notFound()
            // The new event version doubles as the image cache version, so it only ever grows.
            val version = Math.addExact(before.version, 1)
            putImage(id, key, Math.toIntExact(version), png)
            save(id, version, before.state, withImages(before.definition, images(id)), now)
            val after = find(id)!!
            audit(actor, "CARD_EVENT_IMAGE", id, reason, before, after, detail = "image=$key;bytes=${png.size}")
            view(after, now)
        }
    }

    suspend fun preview(context: CardEventAdminContext, id: String): CardEventPreview = storage {
        authorize(context)
        val now = nowMillis()
        val row = find(validId(id)) ?: notFound()
        val definition = row.definition
        val problems = if (row.state == CardEventState.CANCELLED) listOf(legacyFallback("Sự kiện đã hủy.")) else
            CardEventRules.validate(definition) + readiness(row.id, definition, now, requireFutureEnd = row.state == CardEventState.DRAFT)
        val total = definition.cards.sumOf { it.weight.toLong() }.coerceAtLeast(1)
        CardEventPreview(
            event = view(row, now),
            problems = problems.distinct(),
            overlaps = overlaps(definition.startsAtEpochMillis, definition.claimEndsAtEpochMillis, row.id).map { summary(it, now) },
            dropPercent = definition.cards.associate { it.code to Math.round(it.weight * 10_000.0 / total) / 100.0 },
            serverNowEpochMillis = now
        )
    }

    suspend fun publish(context: CardEventAdminContext, id: String, request: CardEventMutationRequest): CardEventAdminView = storage {
        val actor = authorize(context, mutation = true, owner = true)
        val reason = reason(request.reason)
        val now = nowMillis()
        val before = find(validId(id), forUpdate = true) ?: notFound()
        if (before.version != request.expectedVersion) stale()
        if (before.state != CardEventState.DRAFT) locked(legacyFallback("Chỉ phát hành được bản nháp."))
        requireValid(before.definition)
        readiness(id, before.definition, now, requireFutureEnd = true).takeIf { it.isNotEmpty() }?.let(::notReady)
        save(id, Math.addExact(before.version, 1), CardEventState.SCHEDULED, before.definition, now, published = true)
        val after = find(id)!!
        audit(actor, "CARD_EVENT_PUBLISH", id, reason, before, after)
        view(after, now)
    }

    suspend fun cancel(context: CardEventAdminContext, id: String, request: CardEventMutationRequest): CardEventAdminView = storage {
        val actor = authorize(context, mutation = true, owner = true)
        val reason = reason(request.reason)
        val now = nowMillis()
        val before = find(validId(id), forUpdate = true) ?: notFound()
        if (before.version != request.expectedVersion) stale()
        if (editScope(before, now) == CardEventEditScope.NONE) locked(legacyFallback("Sự kiện đã kết thúc hoặc đã hủy."))
        save(id, Math.addExact(before.version, 1), CardEventState.CANCELLED, before.definition, now)
        val after = find(id)!!
        audit(actor, "CARD_EVENT_CANCEL", id, reason, before, after)
        view(after, now)
    }

    /** Copies any event, artwork included, into a new draft (e.g. last year's Noel for this year). */
    suspend fun clone(context: CardEventAdminContext, id: String, request: CardEventMutationRequest): CardEventAdminView = storage {
        val actor = authorize(context, mutation = true)
        val reason = reason(request.reason)
        val now = nowMillis()
        val source = find(validId(id)) ?: notFound()
        if (source.version != request.expectedVersion) stale()
        val copy = UUID.randomUUID().toString()
        insert(copy, source.definition, now)
        copyImages(source.id, copy)
        val created = find(copy)!!
        audit(actor, "CARD_EVENT_CLONE", copy, reason, null, created, detail = "source=${source.id}")
        view(created, now)
    }

    suspend fun stats(context: CardEventAdminContext, id: String): CardEventStats = storage {
        authorize(context)
        val row = find(validId(id)) ?: notFound()
        val rows = stats(row.id)
        val owned = rows.cards.associateBy { it.first }
        CardEventStats(
            eventId = row.id,
            participants = rows.participants,
            distinctCards = rows.distinct.map { CardEventCount(it.first, it.second) },
            milestoneClaims = row.definition.milestones.sortedBy { it.distinctCards }.map { milestone ->
                CardEventCount(milestone.distinctCards, rows.claims.firstOrNull { it.first == milestone.distinctCards }?.second ?: 0)
            },
            exchanges = rows.sources["EXCHANGE"] ?: 0,
            grantsBySource = rows.sources,
            cards = row.definition.cards.map { card ->
                CardEventCardStats(card.code, owned[card.code]?.second ?: 0, owned[card.code]?.third ?: 0)
            },
            serverNowEpochMillis = nowMillis()
        )
    }

    private fun editScope(row: AdminCardEventRow, now: Long): CardEventEditScope = when (row.state) {
        CardEventState.CANCELLED -> CardEventEditScope.NONE
        CardEventState.DRAFT -> CardEventEditScope.FULL
        CardEventState.SCHEDULED -> when (CardEventRules.phase(row.definition, now)) {
            CardEventPhase.UPCOMING -> CardEventEditScope.FULL
            CardEventPhase.ACTIVE, CardEventPhase.CLAIM_ONLY -> CardEventEditScope.SAFE
            CardEventPhase.ENDED -> CardEventEditScope.NONE
        }
    }

    /**
     * Once players can hold cards, the set, odds, milestones and rules are frozen: only texts (names,
     * descriptions, theme words), the push switch, card names, accent colour, artwork and later end times may change.
     */
    private fun requireSafeChange(old: CardEventDefinition, new: CardEventDefinition) {
        val sameCards = old.cards.map { it.code } == new.cards.map { it.code }
        val allowed = old.copy(
            nameVi = new.nameVi, nameEn = new.nameEn, descriptionVi = new.descriptionVi, descriptionEn = new.descriptionEn,
            themeVi = new.themeVi, themeEn = new.themeEn, pushEnabled = new.pushEnabled,
            accentColor = new.accentColor, endsAtEpochMillis = new.endsAtEpochMillis, claimEndsAtEpochMillis = new.claimEndsAtEpochMillis,
            cards = if (sameCards) old.cards.zip(new.cards) { o, n -> o.copy(nameVi = n.nameVi, nameEn = n.nameEn) } else old.cards
        )
        if (new != allowed || new.endsAtEpochMillis < old.endsAtEpochMillis || new.claimEndsAtEpochMillis < old.claimEndsAtEpochMillis)
            locked(legacyFallback("Sự kiện đã bắt đầu: chỉ được sửa tên, mô tả, chủ đề, màu nhấn, ảnh và kéo dài thời gian; không đổi bộ thẻ, tỉ lệ, mốc hay thời điểm bắt đầu."))
    }

    /** Problems beyond [CardEventRules.validate] that block publishing, in Vietnamese for the admin page. */
    private fun JdbcCardEventAdminStore.readiness(id: String, definition: CardEventDefinition, now: Long, requireFutureEnd: Boolean): List<String> = buildList {
        val images = images(id)
        definition.cards.filter { it.code !in images }.forEach { add(legacyFallback("Thiếu ảnh thẻ ${it.code}.")) }
        if (CARD_EVENT_BANNER !in images) add(legacyFallback("Thiếu ảnh banner."))
        definition.milestones.forEach { milestone ->
            milestone.frameId?.let { if (!frameExists(it)) add(legacyFallback("Khung $it chưa có trong danh mục khung avatar.")) }
            milestone.titleId?.let { if (!titleExists(it)) add(legacyFallback("Danh hiệu $it chưa tồn tại.")) }
        }
        if (requireFutureEnd && definition.endsAtEpochMillis <= now) add(legacyFallback("Thời gian kết thúc đã qua."))
        overlaps(definition.startsAtEpochMillis, definition.claimEndsAtEpochMillis, id).forEach {
            add(legacyFallback("Trùng thời gian với sự kiện đã lên lịch \"${it.definition.nameVi}\" (${DISPLAY_TIME.format(Instant.ofEpochMilli(it.definition.startsAtEpochMillis))} – ${DISPLAY_TIME.format(Instant.ofEpochMilli(it.definition.claimEndsAtEpochMillis))})."))
        }
    }

    private fun withImages(definition: CardEventDefinition, images: Map<String, Int>) = definition.copy(
        cards = definition.cards.map { it.copy(imageVersion = images[it.code] ?: 0) },
        bannerVersion = images[CARD_EVENT_BANNER] ?: 0
    )

    private fun JdbcCardEventAdminStore.view(row: AdminCardEventRow, now: Long) = CardEventAdminView(
        id = row.id, version = row.version, state = row.state, phase = phase(row, now), editScope = editScope(row, now),
        definition = row.definition, images = images(row.id), createdAtEpochMillis = row.createdAt,
        updatedAtEpochMillis = row.updatedAt, publishedAtEpochMillis = row.publishedAt
    )

    private fun summary(row: AdminCardEventRow, now: Long) = with(row.definition) {
        CardEventAdminSummary(
            id = row.id, version = row.version, state = row.state, phase = phase(row, now), nameVi = nameVi, nameEn = nameEn,
            startsAtEpochMillis = startsAtEpochMillis, endsAtEpochMillis = endsAtEpochMillis, claimEndsAtEpochMillis = claimEndsAtEpochMillis,
            cardCount = cards.size, accentColor = accentColor, bannerVersion = bannerVersion,
            updatedAtEpochMillis = row.updatedAt, publishedAtEpochMillis = row.publishedAt
        )
    }

    private fun phase(row: AdminCardEventRow, now: Long) =
        if (row.state == CardEventState.SCHEDULED) CardEventRules.phase(row.definition, now) else null

    private fun JdbcCardEventAdminStore.audit(
        actor: AdminIdentity, action: String, id: String, reason: String,
        before: AdminCardEventRow?, after: AdminCardEventRow?, detail: String? = null
    ) {
        // admin_audit keeps at most 500 characters per summary: record the fields that matter.
        fun summary(row: AdminCardEventRow) = with(row.definition) {
            listOfNotNull(
                "state=${row.state}", "version=${row.version}", detail,
                "window=$startsAtEpochMillis/$endsAtEpochMillis/$claimEndsAtEpochMillis",
                "cards=" + cards.joinToString(",") { "${it.code}:${it.rarity.name.first()}${it.weight}" },
                "milestones=" + milestones.joinToString(",") { m ->
                    "${m.distinctCards}:${m.gold}g${m.gems}d${m.xp}x" + (m.frameId?.let { "+$it" } ?: "") + (m.titleId?.let { "+$it" } ?: "")
                },
                "drops=${drops.winChancePercent}/${drops.drawChancePercent}/${drops.lossChancePercent}x${drops.cardsPerMatchDrop}+${drops.checkInCards}",
                "exchange=${exchange.cost}", "name=$nameVi"
            ).joinToString(";").take(500)
        }
        admin.appendAudit(AuditEntry(
            UUID.randomUUID().toString(), actor.id, action, id, null, reason,
            before?.let(::summary), after?.let(::summary), nowMillis()
        ))
    }

    private fun requireValid(definition: CardEventDefinition) {
        val problems = CardEventRules.validate(definition)
        if (problems.isNotEmpty()) throw AdminException(400, "CARD_EVENT_INVALID", problems.joinToString("\n"))
    }

    private fun reason(value: String): String = value.trim().also {
        if (it.isEmpty() || it.length > 500 || it.any(Char::isISOControl)) throw AdminException(400, "INVALID_REQUEST", legacyFallback("Cần nhập lý do (tối đa 500 ký tự)."))
    }

    private fun validId(value: String): String =
        runCatching { UUID.fromString(value).toString() }.getOrNull()?.takeIf { it == value.lowercase() } ?: notFound()

    private fun notFound(): Nothing = throw AdminException(404, "NOT_FOUND", legacyFallback("Không tìm thấy sự kiện thẻ."))
    private fun stale(): Nothing = throw AdminException(409, "STALE_VERSION", legacyFallback("Sự kiện vừa được thay đổi. Tải lại trước khi sửa tiếp."))
    private fun locked(message: String): Nothing = throw AdminException(409, "CARD_EVENT_LOCKED", message)
    private fun notReady(problems: List<String>): Nothing = throw AdminException(409, "CARD_EVENT_NOT_READY", problems.joinToString("\n"))
    private fun unavailable(): Nothing = throw AdminException(503, "STORAGE_UNAVAILABLE", legacyFallback("Kho dữ liệu sự kiện thẻ chưa sẵn sàng."))
}

/**
 * Card faces are square (256-1024 px); the banner is about 2:1 (720-2160 px wide). The upload
 * is stored as sent, so artists control compression, but it must decode as a PNG.
 */
internal fun cardEventPng(encoded: String, banner: Boolean): ByteArray {
    fun bad(message: String): Nothing = throw AdminException(400, "CARD_EVENT_IMAGE_INVALID", message)
    if (encoded.length > (CARD_EVENT_MAX_PNG_BYTES + 2) / 3 * 4) bad(legacyFallback("Ảnh PNG phải nhỏ hơn hoặc bằng 256 KB."))
    val bytes = try { Base64.getDecoder().decode(encoded) } catch (_: IllegalArgumentException) { bad(legacyFallback("Dữ liệu ảnh không hợp lệ.")) }
    if (bytes.isEmpty() || bytes.size > CARD_EVENT_MAX_PNG_BYTES) bad(legacyFallback("Ảnh PNG phải nhỏ hơn hoặc bằng 256 KB."))
    val signature = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
    if (!bytes.copyOf(8).contentEquals(signature)) bad(legacyFallback("Tệp không phải PNG."))
    try {
        MemoryCacheImageInputStream(ByteArrayInputStream(bytes)).use { input ->
            val reader = ImageIO.getImageReadersByFormatName("png").next()
            try {
                reader.setInput(input, true, true)
                val width = reader.getWidth(0); val height = reader.getHeight(0)
                if (banner) {
                    if (width !in 720..2160 || height * 2 < width * 0.9 || height * 2 > width * 1.1)
                        bad(legacyFallback("Banner phải có tỉ lệ khoảng 2:1, rộng 720–2160 px (ví dụ 1080×540)."))
                } else if (width != height || width !in 256..1024) bad(legacyFallback("Ảnh thẻ phải vuông, cạnh 256–1024 px (ví dụ 512×512)."))
                reader.read(0)
            } finally { reader.dispose() }
        }
    } catch (_: IOException) { bad(legacyFallback("Không đọc được ảnh PNG.")) }
    return bytes
}
