package com.hienthai.fastowin.protocol

import kotlinx.serialization.Serializable

const val LUCKY_WHEEL_PATH = "/api/lucky-wheel"
const val LUCKY_WHEEL_SPINS_PATH = "/api/lucky-wheel/spins"
const val LUCKY_WHEEL_PURCHASES_PATH = "/api/lucky-wheel/purchases"

/** Spins bought with Gems: no daily limit, never expire, used after the free spin and ad spins. */
const val LUCKY_WHEEL_SPIN_PRICE_GEMS = 5
val LUCKY_WHEEL_SPIN_PACKS = listOf(1, 5, 10)

/** Weights are basis points: every published wheel adds up to exactly 10 000 (100%). */
const val LUCKY_WHEEL_WEIGHT_TOTAL = 10_000
const val LUCKY_WHEEL_SLOT_COUNT = 8
const val LUCKY_WHEEL_FREE_SPINS_PER_DAY = 1
const val LUCKY_WHEEL_MAX_AD_SPINS_PER_DAY = 10

/** What one wheel slot pays (issue #189). COSMETIC slots grant [LuckyWheelSlot.frameId] and/or [LuckyWheelSlot.titleId]. */
@Serializable enum class LuckyWheelRewardKind { GOLD, GEMS, XP, PLAYS, COSMETIC }

@Serializable enum class LuckyWheelSpinSource { FREE, AD }

/**
 * One of the eight slots, clockwise from the top. [amount] is the currency amount for GOLD/GEMS/XP/PLAYS.
 * For COSMETIC, each item the player already owns is replaced by [duplicateGems] Gems.
 */
@Serializable data class LuckyWheelSlot(
    val kind: LuckyWheelRewardKind,
    val weight: Int,
    val amount: Int = 0,
    val frameId: String? = null,
    val titleId: String? = null,
    val duplicateGems: Int = 0
)

@Serializable data class LuckyWheelDefinition(
    val enabled: Boolean = true,
    val slots: List<LuckyWheelSlot>,
    val adSpinsPerDay: Int = 3
)

/** What a spin actually paid, after duplicate cosmetics were converted to Gems. */
@Serializable data class LuckyWheelGrant(
    val gold: Int = 0,
    val gems: Int = 0,
    val xp: Int = 0,
    val plays: Int = 0,
    val frameId: String? = null,
    val titleId: String? = null,
    val duplicateFrame: Boolean = false,
    val duplicateTitle: Boolean = false
)

@Serializable data class LuckyWheelSpinView(
    val id: String,
    val source: LuckyWheelSpinSource,
    val slotIndex: Int,
    val configVersion: Int,
    val grant: LuckyWheelGrant,
    val spunAtEpochMillis: Long,
    /** A spin bought with Gems. Sent with source AD so apps up to 1.0.31 can still read the history. */
    val purchased: Boolean = false,
    /** ADR 0006: a bonus spin from a mission, also sent with source AD for older apps. */
    val bonus: Boolean = false
)

/**
 * Player state. [available] is false while no enabled configuration is live; the app then hides the wheel.
 * [adSpinsLeft] counts ads that may still be watched today; [adCredits] are watched ads not yet spun.
 */
@Serializable data class LuckyWheelStateResponse(
    val available: Boolean,
    val configVersion: Int = 0,
    val slots: List<LuckyWheelSlot> = emptyList(),
    val freeSpinsLeft: Int = 0,
    val adSpinsLeft: Int = 0,
    val adSpinsPerDay: Int = 0,
    val adCredits: Int = 0,
    val nextResetEpochMillis: Long = 0,
    val recentSpins: List<LuckyWheelSpinView> = emptyList(),
    val serverNowEpochMillis: Long,
    /** Bought spins not yet used; [spinPriceGems] 0 means this server does not sell spins. */
    val boughtSpins: Int = 0,
    val spinPriceGems: Int = 0,
    /** ADR 0004: free spins a day for this player (1 + clan perk) and the clan level that gives the extra. */
    val freeSpinsPerDay: Int = LUCKY_WHEEL_FREE_SPINS_PER_DAY,
    val clanLevel: Int = 0,
    /** ADR 0006: spins won from missions, never expire; used after free and ad spins, before bought ones. */
    val bonusSpins: Int = 0
)

/** [purchased] spends one bought spin, [bonus] one mission bonus spin (ADR 0006); [source] is then ignored. */
@Serializable data class LuckyWheelSpinRequest(val requestId: String, val source: LuckyWheelSpinSource, val purchased: Boolean = false, val bonus: Boolean = false)

/** Buys [spins] (one of [LUCKY_WHEEL_SPIN_PACKS]) for [LUCKY_WHEEL_SPIN_PRICE_GEMS] Gems each. A repeated [requestId] buys once. */
@Serializable data class LuckyWheelPurchaseRequest(val requestId: String, val spins: Int)

@Serializable data class LuckyWheelPurchaseResponse(val state: LuckyWheelStateResponse, val gems: Int)

@Serializable data class LuckyWheelSpinResponse(val spin: LuckyWheelSpinView, val state: LuckyWheelStateResponse)

@Serializable data class LuckyWheelApiError(val code: String, val message: String)

// ---------- Admin (/admin/api/lucky-wheel) ----------

@Serializable data class LuckyWheelConfigView(
    val version: Int,
    val definition: LuckyWheelDefinition,
    val effectiveFromEpochMillis: Long,
    val publishedBy: String,
    val reason: String,
    val createdAtEpochMillis: Long
)

@Serializable data class LuckyWheelRewardCatalog(val frames: List<AvatarFrameDefinition>, val titles: List<TitleDefinition>)

@Serializable data class LuckyWheelAdminView(
    val live: LuckyWheelConfigView? = null,
    val scheduled: List<LuckyWheelConfigView> = emptyList(),
    val history: List<LuckyWheelConfigView> = emptyList(),
    val rewards: LuckyWheelRewardCatalog,
    val serverNowEpochMillis: Long
)

/** Publishes [definition] as the next version. [expectedLatestVersion] guards against two admins racing. */
@Serializable data class LuckyWheelPublishRequest(
    val definition: LuckyWheelDefinition,
    val effectiveFromEpochMillis: Long? = null,
    val expectedLatestVersion: Int,
    val reason: String
)

@Serializable data class LuckyWheelValidateRequest(val definition: LuckyWheelDefinition)
@Serializable data class LuckyWheelValidation(val problems: List<String>)

@Serializable data class LuckyWheelDayStats(
    val day: String,
    val players: Int,
    val freeSpins: Int,
    val adSpins: Int,
    val adCredits: Int,
    val gold: Long,
    val gems: Long,
    val xp: Long,
    val plays: Long,
    val cosmeticWins: Int,
    val slotCounts: List<Int>,
    /** ADR 0006: spins paid with mission bonus spins. */
    val bonusSpins: Int = 0
)

@Serializable data class LuckyWheelStats(val days: List<LuckyWheelDayStats>, val serverNowEpochMillis: Long)
