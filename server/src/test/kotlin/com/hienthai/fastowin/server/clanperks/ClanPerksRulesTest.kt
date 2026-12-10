package com.hienthai.fastowin.server.clanperks

import com.hienthai.fastowin.protocol.ClanPerks
import com.hienthai.fastowin.protocol.MatchRewardEventSnapshot
import com.hienthai.fastowin.protocol.MatchType
import com.hienthai.fastowin.server.MatchOutcome
import com.hienthai.fastowin.server.RewardEconomy
import com.hienthai.fastowin.server.cardevents.CardEventRules
import com.hienthai.fastowin.server.cardevents.noelDefinition
import java.time.LocalDate
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** ADR 0004: the perk table and the rules built on it. */
class ClanPerksRulesTest {
    @Test fun `perk table follows the approved levels`() {
        fun row(level: Int) = ClanPerks.forLevel(level).let {
            listOf(it.xpBonusPercent, it.winGoldBonusPercent, it.freeWheelSpins, it.eventCardChancePercent, it.chestGold)
        }
        assertEquals(listOf(0, 0, 1, 0, 0), row(0))
        assertEquals(listOf(0, 0, 1, 0, 0), row(1))
        assertEquals(listOf(5, 0, 1, 0, 0), row(2))
        assertEquals(listOf(5, 0, 2, 0, 0), row(4))
        assertEquals(listOf(10, 5, 2, 0, 0), row(6))
        assertEquals(listOf(10, 5, 2, 0, 150), row(7))
        assertEquals(listOf(15, 10, 2, 60, 150), row(14))
        assertEquals(listOf(15, 10, 3, 60, 250), row(15))
        assertEquals(listOf(20, 15, 3, 70, 250), row(50))
        assertEquals(5, ClanPerks.nextTier(3)?.level)
        assertEquals(2, ClanPerks.nextTier(0)?.level)
        assertNull(ClanPerks.nextTier(20))
    }

    @Test fun `chest needs at least two players or thirty percent of members`() {
        assertEquals(listOf(2, 2, 2, 3, 6, 15), listOf(1, 3, 5, 7, 20, 50).map(ClanPerks::chestRequiredPlayers))
    }

    @Test fun `match reward adds the clan XP perk and clan experience`() {
        val none = MatchRewardEventSnapshot()
        val win = RewardEconomy.matchRewardBreakdown(MatchType.RANKED, MatchOutcome.WIN, false, MatchRewardEventSnapshot(xpMultiplier = 2), 20)
        assertEquals(listOf(6, 66, 15, 115, 10, 20), listOf(win.clanBonusXp, win.totalXp, win.clanBonusGold, win.totalGold, win.clanExperience, win.clanLevel))
        val loss = RewardEconomy.matchRewardBreakdown(MatchType.CASUAL, MatchOutcome.LOSS, false, none, 2)
        assertEquals(listOf(0, 8, 0, 5), listOf(loss.clanBonusXp, loss.totalXp, loss.clanBonusGold, loss.clanExperience))
        val bot = RewardEconomy.matchRewardBreakdown(MatchType.CASUAL, MatchOutcome.WIN, false, none, 10, botMatch = true)
        assertEquals(listOf(40, 0, 12, 1, 13, 5), listOf(bot.totalGold, bot.clanBonusGold, bot.baseXp, bot.clanBonusXp, bot.totalXp, bot.clanExperience))
        assertEquals(2, RewardEconomy.matchRewardBreakdown(MatchType.CASUAL, MatchOutcome.LOSS, false, none, 3, botMatch = true).clanExperience)
        assertEquals(0, RewardEconomy.matchRewardBreakdown(MatchType.CASUAL, MatchOutcome.WIN, false, none, 0).clanExperience)
        assertEquals(0, RewardEconomy.matchRewardBreakdown(MatchType.CASUAL, MatchOutcome.WIN, true, none, 9).clanExperience)
        assertEquals(0, RewardEconomy.matchRewardBreakdown(MatchType.RANKED, MatchOutcome.WIN, false, none, 9, tournamentMatch = true).clanExperience)
        val capped = RewardEconomy.matchRewardBreakdown(MatchType.CASUAL, MatchOutcome.WIN, false, none, 20, capped = true)
        assertEquals(listOf(0, 0, 0), listOf(capped.totalXp, capped.clanBonusXp, capped.clanExperience))
        // The member's clan experience given earlier today limits what the result shows.
        val nearCap = RewardEconomy.matchRewardBreakdown(MatchType.RANKED, MatchOutcome.WIN, false, none, 8, clanExperienceToday = 95)
        assertEquals(5 to false, nearCap.clanExperience to nearCap.clanExperienceCapReached)
        val atCap = RewardEconomy.matchRewardBreakdown(MatchType.RANKED, MatchOutcome.WIN, false, none, 8, clanExperienceToday = 100)
        assertEquals(0 to true, atCap.clanExperience to atCap.clanExperienceCapReached)
        val abandoned = RewardEconomy.matchRewardBreakdown(MatchType.RANKED, MatchOutcome.LOSS, true, none, 8, clanExperienceToday = 100)
        assertEquals(false, abandoned.clanExperienceCapReached, "no clan experience to cap: no '+0 KN' note")
    }

    @Test fun `clan card floor lifts draw and loss chance only`() {
        val def = noelDefinition()
        val during = def.startsAtEpochMillis + 1
        fun drops(outcome: MatchOutcome, floor: Int) = (1..2000).count {
            CardEventRules.matchDrop(def, "event", "match-$it", "player", MatchType.CASUAL, outcome, false, false, during, floor).isNotEmpty()
        }
        val base = drops(MatchOutcome.LOSS, 0)
        val lifted = drops(MatchOutcome.LOSS, 70)
        assertTrue(base in 900..1100, "base loss chance is 50%: $base")
        assertTrue(lifted in 1300..1500, "clan level 20 lifts it to 70%: $lifted")
        assertEquals(drops(MatchOutcome.LOSS, 0), drops(MatchOutcome.LOSS, 30), "a floor under the event chance changes nothing")
        assertEquals(2000, drops(MatchOutcome.WIN, 70))
    }

    @Test fun `chest reward is deterministic and follows the odds`() {
        val tier = ClanPerks.forLevel(7)
        val day = LocalDate.parse("2026-12-10")
        val clan = UUID.randomUUID().toString()
        val rewards = (1..4000).map { ClanChestRules.reward(tier, "player-$it", clan, day) }
        assertEquals(rewards, (1..4000).map { ClanChestRules.reward(tier, "player-$it", clan, day) })
        assertTrue(rewards.all { it.gold == 150 })
        val five = rewards.count { it.gems == 5 }; val one = rewards.count { it.gems == 1 }
        assertTrue(five in 130..280, "5% five gems: $five"); assertTrue(one in 850..1150, "25% one gem: $one")
        assertEquals(250, ClanChestRules.reward(ClanPerks.forLevel(15), "p", clan, day).gold)
    }
}
