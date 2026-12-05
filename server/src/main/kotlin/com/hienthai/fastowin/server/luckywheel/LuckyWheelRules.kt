package com.hienthai.fastowin.server.luckywheel

import com.hienthai.fastowin.protocol.LUCKY_WHEEL_MAX_AD_SPINS_PER_DAY
import com.hienthai.fastowin.protocol.LUCKY_WHEEL_SLOT_COUNT
import com.hienthai.fastowin.protocol.LUCKY_WHEEL_WEIGHT_TOTAL
import com.hienthai.fastowin.protocol.LuckyWheelDefinition
import com.hienthai.fastowin.protocol.LuckyWheelRewardKind
import com.hienthai.fastowin.protocol.LuckyWheelSlot
import com.hienthai.fastowin.server.legacyFallback
import java.security.SecureRandom
import java.util.Random

/** Pure rules of the lucky wheel (issue #189): validation and the weighted draw. */
object LuckyWheelRules {
    private const val MAX_CURRENCY = 1_000_000
    private const val MAX_PLAYS = 100
    private const val MAX_DUPLICATE_GEMS = 1_000

    /** Problems in Vietnamese (shown to admins); empty when [definition] can be published. */
    fun validate(
        definition: LuckyWheelDefinition,
        frameExists: (String) -> Boolean = { true },
        titleExists: (String) -> Boolean = { true }
    ): List<String> = buildList {
        if (definition.slots.size != LUCKY_WHEEL_SLOT_COUNT) add(legacyFallback("Vòng quay cần đúng $LUCKY_WHEEL_SLOT_COUNT ô."))
        if (definition.adSpinsPerDay !in 0..LUCKY_WHEEL_MAX_AD_SPINS_PER_DAY)
            add(legacyFallback("Số lượt xem quảng cáo mỗi ngày phải từ 0 đến $LUCKY_WHEEL_MAX_AD_SPINS_PER_DAY."))
        definition.slots.forEachIndexed { index, slot ->
            val label = legacyFallback("Ô ${index + 1}")
            if (slot.weight !in 1..LUCKY_WHEEL_WEIGHT_TOTAL) add(legacyFallback("$label: tỉ lệ phải lớn hơn 0%."))
            when (slot.kind) {
                LuckyWheelRewardKind.COSMETIC -> {
                    if (slot.frameId == null && slot.titleId == null) add(legacyFallback("$label: chọn khung hoặc danh hiệu."))
                    if (slot.amount != 0) add(legacyFallback("$label: ô khung/danh hiệu không có số lượng."))
                    if (slot.duplicateGems !in 0..MAX_DUPLICATE_GEMS) add(legacyFallback("$label: Gem đổi đồ trùng phải từ 0 đến $MAX_DUPLICATE_GEMS."))
                    slot.frameId?.let { if (!frameExists(it)) add(legacyFallback("$label: không tìm thấy khung $it.")) }
                    slot.titleId?.let { if (!titleExists(it)) add(legacyFallback("$label: không tìm thấy danh hiệu $it.")) }
                }
                else -> {
                    val max = if (slot.kind == LuckyWheelRewardKind.PLAYS) MAX_PLAYS else MAX_CURRENCY
                    if (slot.amount !in 1..max) add(legacyFallback("$label: số lượng phải từ 1 đến $max."))
                    if (slot.frameId != null || slot.titleId != null || slot.duplicateGems != 0)
                        add(legacyFallback("$label: chỉ ô khung/danh hiệu mới có khung, danh hiệu hoặc Gem đổi đồ trùng."))
                }
            }
        }
        val total = definition.slots.sumOf { it.weight.toLong() }
        if (definition.slots.isNotEmpty() && total != LUCKY_WHEEL_WEIGHT_TOTAL.toLong())
            add(legacyFallback("Tổng tỉ lệ phải đúng 100% (hiện ${percent(total)})."))
    }

    /** Index of the winning slot; each slot wins with probability weight / total weight. */
    fun pick(slots: List<LuckyWheelSlot>, random: Random = secureRandom): Int {
        val total = slots.sumOf { it.weight }
        require(total > 0) { "Wheel has no weight." }
        var roll = random.nextInt(total)
        slots.forEachIndexed { index, slot ->
            if (roll < slot.weight) return index
            roll -= slot.weight
        }
        error("Unreachable: roll outside total weight.")
    }

    fun percent(basisPoints: Long): String =
        if (basisPoints % 100 == 0L) "${basisPoints / 100}%" else "${basisPoints / 100},${(basisPoints % 100).toString().padStart(2, '0').trimEnd('0')}%"

    private val secureRandom = SecureRandom()
}
