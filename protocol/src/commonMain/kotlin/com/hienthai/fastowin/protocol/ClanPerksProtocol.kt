package com.hienthai.fastowin.protocol

import kotlinx.serialization.Serializable

/**
 * ADR 0004: what a clan level gives its members. [eventCardChancePercent] is a floor for the draw/loss card chance
 * of matches against people (0 = the event's own chance); [chestGold] 0 means the clan chest is still locked.
 */
@Serializable data class ClanPerkTier(
    val level: Int,
    val xpBonusPercent: Int = 0,
    val winGoldBonusPercent: Int = 0,
    val freeWheelSpins: Int = 1,
    val eventCardChancePercent: Int = 0,
    val chestGold: Int = 0,
    /** Chance in percent that the chest adds 1 Gem / 5 Gems (the two never come together). */
    val chestOneGemPercent: Int = 0,
    val chestFiveGemsPercent: Int = 0
) {
    val chestUnlocked: Boolean get() = chestGold > 0
}

object ClanPerks {
    const val MATCH_EXPERIENCE_DAILY_CAP = 100
    const val CHEST_MIN_LEVEL = 7
    const val CHEST_MIN_PLAYERS = 2
    const val CHEST_PLAYER_PERCENT = 30

    /** The levels where something changes; [forLevel] returns the last one at or below a level. */
    val tiers: List<ClanPerkTier> = listOf(
        ClanPerkTier(level = 1),
        ClanPerkTier(level = 2, xpBonusPercent = 5),
        ClanPerkTier(level = 3, xpBonusPercent = 5, freeWheelSpins = 2),
        ClanPerkTier(level = 5, xpBonusPercent = 10, winGoldBonusPercent = 5, freeWheelSpins = 2),
        ClanPerkTier(level = 7, xpBonusPercent = 10, winGoldBonusPercent = 5, freeWheelSpins = 2,
            chestGold = 150, chestOneGemPercent = 25, chestFiveGemsPercent = 5),
        ClanPerkTier(level = 10, xpBonusPercent = 15, winGoldBonusPercent = 10, freeWheelSpins = 2, eventCardChancePercent = 60,
            chestGold = 150, chestOneGemPercent = 25, chestFiveGemsPercent = 5),
        ClanPerkTier(level = 15, xpBonusPercent = 15, winGoldBonusPercent = 10, freeWheelSpins = 3, eventCardChancePercent = 60,
            chestGold = 250, chestOneGemPercent = 30, chestFiveGemsPercent = 8),
        ClanPerkTier(level = 20, xpBonusPercent = 20, winGoldBonusPercent = 15, freeWheelSpins = 3, eventCardChancePercent = 70,
            chestGold = 250, chestOneGemPercent = 30, chestFiveGemsPercent = 8)
    )

    /** Players without a clan (level 0) get no perk: one free wheel spin, nothing else. */
    fun forLevel(level: Int): ClanPerkTier =
        if (level <= 0) ClanPerkTier(level = 0) else tiers.last { it.level <= level }

    /** The next level that changes something, or null past the last tier. */
    fun nextTier(level: Int): ClanPerkTier? = tiers.firstOrNull { it.level > level.coerceAtLeast(1) }

    /** Members who must play a rewarded match today before the chest opens: max(2, 30% of members, rounded up). */
    fun chestRequiredPlayers(memberCount: Int): Int =
        maxOf(CHEST_MIN_PLAYERS, (memberCount * CHEST_PLAYER_PERCENT + 99) / 100)
}

@Serializable enum class ClanChestState {
    /** The clan is below [ClanPerks.CHEST_MIN_LEVEL]. */
    LOCKED,
    /** Not enough members have played today. */
    PROGRESS,
    /** Open and this player may claim it. */
    READY,
    /** Open, but this player has not played a rewarded match today. */
    NOT_PLAYED,
    /** Open, but this player joined the clan today. */
    NEW_MEMBER,
    CLAIMED
}

@Serializable data class ClanChestReward(val gold: Int, val gems: Int = 0)

@Serializable data class ClanChestView(
    val state: ClanChestState,
    val playedToday: Int = 0,
    val required: Int = ClanPerks.CHEST_MIN_PLAYERS,
    val memberCount: Int = 0,
    /** This player has played a rewarded match for the clan today. */
    val playedByYou: Boolean = false,
    /** The claimed reward when [state] is CLAIMED. */
    val reward: ClanChestReward? = null
)

@Serializable data class ClanPerksResponse(
    val clanId: String,
    val level: Int,
    val currentExperience: Int,
    val nextLevelExperience: Int,
    val current: ClanPerkTier,
    val next: ClanPerkTier? = null,
    /** Clan experience this player has added from matches today, out of [matchExperienceCap]. */
    val todayMatchExperience: Int = 0,
    val matchExperienceCap: Int = ClanPerks.MATCH_EXPERIENCE_DAILY_CAP,
    val chest: ClanChestView,
    val nextResetEpochMillis: Long,
    val serverNowEpochMillis: Long
)

@Serializable data class ClanChestClaimResponse(
    val reward: ClanChestReward,
    /** Balances after the claim. */
    val gold: Int,
    val gems: Int,
    val perks: ClanPerksResponse
)

@Serializable data class ClanPerksApiError(val code: String, val message: String)
