package com.hienthai.fastowin.server

import com.hienthai.fastowin.protocol.ClanPerks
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
        lastDailyReward: Boolean = false, botMatch: Boolean = false, tournamentMatch: Boolean = false,
        clanExperienceToday: Int = 0): MatchRewardBreakdown {
        // Past today's rewarded matches of its type (casual or ranked) the match still counts (missions, Elo), but
        // pays no Gold/XP. Callers only cap ranked matches while ranked is unlimited (since 11/12/2026).
        if (capped && !intentionalLeave) return MatchRewardBreakdown(dailyCapReached = true)
        val perks = ClanPerks.forLevel(clanLevel)
        val nominalClanExperience = clanMatchExperience(outcome, intentionalLeave, botMatch, tournamentMatch).takeIf { clanLevel > 0 } ?: 0
        // The member's clan experience given earlier today (read at start) limits what this match shows.
        val clanExperience = nominalClanExperience.coerceAtMost((ClanPerks.MATCH_EXPERIENCE_DAILY_CAP - clanExperienceToday).coerceAtLeast(0))
        val clanCapReached = nominalClanExperience > 0 && clanExperience == 0
        if (botMatch) {
            require(matchType == MatchType.CASUAL) { "Bot matches are casual" }
            val full = matchReward(MatchType.CASUAL, outcome, intentionalLeave)
            val gold = full.gold * BOT_MATCH_REWARD_PERCENT / 100
            val xp = full.xp * BOT_MATCH_REWARD_PERCENT / 100
            // ADR 0004: a bot match keeps the clan XP perk, never the clan Gold bonus.
            val clanXp = xp * perks.xpBonusPercent / 100
            return MatchRewardBreakdown(gold, 0, gold, xp, 0, xp + clanXp, emptyList(), 0,
                lastDailyReward = lastDailyReward && !intentionalLeave, clanBonusXp = clanXp,
                clanExperience = clanExperience, clanExperienceCapReached = clanCapReached, clanLevel = clanLevel)
        }
        val base = matchReward(matchType, outcome, intentionalLeave)
        require(eventRewards.goldMultiplier in 1..2 && eventRewards.xpMultiplier in 1..2)
        val clanBonus = if (outcome == MatchOutcome.WIN) base.gold * perks.winGoldBonusPercent / 100 else 0
        val clanXp = base.xp * perks.xpBonusPercent / 100
        return MatchRewardBreakdown(base.gold, base.gold * (eventRewards.goldMultiplier - 1),
            base.gold * eventRewards.goldMultiplier + clanBonus, base.xp, base.xp * (eventRewards.xpMultiplier - 1),
            base.xp * eventRewards.xpMultiplier + clanXp, if (intentionalLeave) emptyList() else eventRewards.sources, clanBonus,
            lastDailyReward = lastDailyReward && !intentionalLeave,
            clanBonusXp = clanXp, clanExperience = clanExperience, clanExperienceCapReached = clanCapReached, clanLevel = clanLevel)
    }

    /**
     * ADR 0004: clan experience one rewarded match adds (before the member's daily cap): win 10, draw/loss 5,
     * half against the bot; nothing for a leave or a tournament match. Callers handle the daily reward cap.
     */
    fun clanMatchExperience(outcome: MatchOutcome, intentionalLeave: Boolean, botMatch: Boolean, tournamentMatch: Boolean): Int {
        if (intentionalLeave || tournamentMatch) return 0
        val base = if (outcome == MatchOutcome.WIN) 10 else 5
        return if (botMatch) base / 2 else base
    }

    fun matchReward(matchType: MatchType, outcome: MatchOutcome, intentionalLeave: Boolean,
        eventRewards: MatchRewardEventSnapshot, clanLevel: Int = 0, capped: Boolean = false, botMatch: Boolean = false,
        tournamentMatch: Boolean = false): RewardGrant =
        matchRewardBreakdown(matchType, outcome, intentionalLeave, eventRewards, clanLevel, capped, botMatch = botMatch,
            tournamentMatch = tournamentMatch).let { RewardGrant(gold = it.totalGold, xp = it.totalXp) }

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
