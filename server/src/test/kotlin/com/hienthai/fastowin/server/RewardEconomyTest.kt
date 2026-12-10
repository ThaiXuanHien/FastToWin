package com.hienthai.fastowin.server

import com.hienthai.fastowin.protocol.MatchType
import kotlin.test.Test
import kotlin.test.assertEquals

class RewardEconomyTest {
    @Test
    fun `casual match rewards use the approved balance`() {
        assertEquals(RewardGrant(gold = 80, xp = 24), rewardFor(MatchType.CASUAL, MatchOutcome.WIN))
        assertEquals(RewardGrant(gold = 40, xp = 16), rewardFor(MatchType.CASUAL, MatchOutcome.DRAW))
        assertEquals(RewardGrant(gold = 20, xp = 8), rewardFor(MatchType.CASUAL, MatchOutcome.LOSS))
    }

    @Test
    fun `ranked match rewards use the approved balance`() {
        assertEquals(RewardGrant(gold = 100, xp = 30), rewardFor(MatchType.RANKED, MatchOutcome.WIN))
        assertEquals(RewardGrant(gold = 50, xp = 20), rewardFor(MatchType.RANKED, MatchOutcome.DRAW))
        assertEquals(RewardGrant(gold = 25, xp = 10), rewardFor(MatchType.RANKED, MatchOutcome.LOSS))
    }

    @Test
    fun `intentional leave grants no currency or experience`() {
        MatchType.entries.forEach { matchType ->
            MatchOutcome.entries.forEach { outcome ->
                assertEquals(
                    RewardGrant(),
                    rewardFor(matchType, outcome, intentionalLeave = true),
                    "$matchType $outcome must not reward an intentional leave"
                )
            }
        }
    }

    private fun rewardFor(
        matchType: MatchType,
        outcome: MatchOutcome,
        intentionalLeave: Boolean = false
    ): RewardGrant = RewardEconomy.matchReward(matchType, outcome, intentionalLeave)
    @Test
    fun `bot matches pay half the casual reward without event or clan Gold bonus (ADR 0003, clan XP perk ADR 0004)`() {
        val events = com.hienthai.fastowin.protocol.MatchRewardEventSnapshot(goldMultiplier = 2, xpMultiplier = 2)
        fun bot(outcome: MatchOutcome, leave: Boolean = false, capped: Boolean = false) = RewardEconomy.matchRewardBreakdown(
            MatchType.CASUAL, outcome, leave, events, clanLevel = 10, capped = capped, botMatch = true)
        // Clan level 10: +15% XP on the bot XP (rounded down), never the clan Gold bonus.
        assertEquals(40 to 13, bot(MatchOutcome.WIN).let { it.totalGold to it.totalXp })
        assertEquals(20 to 9, bot(MatchOutcome.DRAW).let { it.totalGold to it.totalXp })
        assertEquals(10 to 4, bot(MatchOutcome.LOSS).let { it.totalGold to it.totalXp })
        assertEquals(0, bot(MatchOutcome.WIN).clanBonusGold)
        assertEquals(0 to 0, bot(MatchOutcome.WIN, leave = true).let { it.totalGold to it.totalXp })
        kotlin.test.assertTrue(bot(MatchOutcome.WIN, capped = true).dailyCapReached)
        kotlin.test.assertFailsWith<IllegalArgumentException> {
            RewardEconomy.matchRewardBreakdown(MatchType.RANKED, MatchOutcome.WIN, false, events, botMatch = true)
        }
    }

    @Test
    fun `bot wait is configurable within five seconds and five minutes (ADR 0003)`() {
        assertEquals(DEFAULT_BOT_MATCH_WAIT_MILLIS, botMatchWaitMillis(null))
        assertEquals(DEFAULT_BOT_MATCH_WAIT_MILLIS, botMatchWaitMillis(" "))
        assertEquals(30_000L, botMatchWaitMillis("30"))
        listOf("4", "301", "abc", "1.5").forEach { kotlin.test.assertFailsWith<IllegalArgumentException> { botMatchWaitMillis(it) } }
    }
}
