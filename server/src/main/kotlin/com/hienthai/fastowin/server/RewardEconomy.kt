package com.hienthai.fastowin.server

import com.hienthai.fastowin.protocol.GOLD_EXCHANGE_OFFERS
import com.hienthai.fastowin.protocol.GoldExchangeOffer
import com.hienthai.fastowin.protocol.MatchType
import com.hienthai.fastowin.protocol.MatchRewardEventSnapshot
import com.hienthai.fastowin.protocol.MatchRewardBreakdown

internal data class RewardGrant(
    val gold: Int = 0,
    val gems: Int = 0,
    val xp: Int = 0
)

internal object RewardEconomy {
    /** ADR 0003: a bot match pays this share of the casual reward, without event multipliers or clan bonus. */
    const val BOT_MATCH_REWARD_PERCENT = 50

    fun matchRewardBreakdown(matchType: MatchType, outcome: MatchOutcome, intentionalLeave: Boolean,
        eventRewards: MatchRewardEventSnapshot, clanLevel: Int = 0, capped: Boolean = false,
        lastDailyReward: Boolean = false, botMatch: Boolean = false): MatchRewardBreakdown {
        // Past today's rewarded casual matches the match still counts, but pays no Gold/XP.
        if (capped && matchType == MatchType.CASUAL && !intentionalLeave) return MatchRewardBreakdown(dailyCapReached = true)
        if (botMatch) {
            require(matchType == MatchType.CASUAL) { "Bot matches are casual" }
            val full = matchReward(MatchType.CASUAL, outcome, intentionalLeave)
            val gold = full.gold * BOT_MATCH_REWARD_PERCENT / 100
            val xp = full.xp * BOT_MATCH_REWARD_PERCENT / 100
            return MatchRewardBreakdown(gold, 0, gold, xp, 0, xp, emptyList(), 0,
                lastDailyReward = lastDailyReward && !intentionalLeave)
        }
        val base = matchReward(matchType, outcome, intentionalLeave)
        require(eventRewards.goldMultiplier in 1..2 && eventRewards.xpMultiplier in 1..2)
        val clanBonus = if (outcome == MatchOutcome.WIN) {
            val percent = when {
                clanLevel >= 10 -> 10
                clanLevel >= 5 -> 5
                else -> 0
            }
            base.gold * percent / 100
        } else 0
        return MatchRewardBreakdown(base.gold, base.gold * (eventRewards.goldMultiplier - 1),
            base.gold * eventRewards.goldMultiplier + clanBonus, base.xp, base.xp * (eventRewards.xpMultiplier - 1),
            base.xp * eventRewards.xpMultiplier, if (intentionalLeave) emptyList() else eventRewards.sources, clanBonus,
            lastDailyReward = lastDailyReward && matchType == MatchType.CASUAL && !intentionalLeave)
    }

    fun matchReward(matchType: MatchType, outcome: MatchOutcome, intentionalLeave: Boolean,
        eventRewards: MatchRewardEventSnapshot, clanLevel: Int = 0, capped: Boolean = false, botMatch: Boolean = false): RewardGrant =
        matchRewardBreakdown(matchType, outcome, intentionalLeave, eventRewards, clanLevel, capped, botMatch = botMatch).let { RewardGrant(gold = it.totalGold, xp = it.totalXp) }

    fun matchReward(
        matchType: MatchType,
        outcome: MatchOutcome,
        intentionalLeave: Boolean
    ): RewardGrant {
        if (intentionalLeave) return RewardGrant()
        return when (matchType to outcome) {
            MatchType.CASUAL to MatchOutcome.WIN -> RewardGrant(gold = 80, xp = 24)
            MatchType.CASUAL to MatchOutcome.DRAW -> RewardGrant(gold = 40, xp = 16)
            MatchType.CASUAL to MatchOutcome.LOSS -> RewardGrant(gold = 20, xp = 8)
            MatchType.RANKED to MatchOutcome.WIN -> RewardGrant(gold = 100, xp = 30)
            MatchType.RANKED to MatchOutcome.DRAW -> RewardGrant(gold = 50, xp = 20)
            MatchType.RANKED to MatchOutcome.LOSS -> RewardGrant(gold = 25, xp = 10)
            else -> error("Unsupported match reward combination: $matchType/$outcome")
        }
    }

    fun goldExchange(offerId: String): GoldExchangeOffer? =
        GOLD_EXCHANGE_OFFERS.firstOrNull { it.id == offerId }
}
