package com.hienthai.fastowin.server.cardevents

import com.hienthai.fastowin.protocol.CardEventCard
import com.hienthai.fastowin.protocol.CardEventDefinition
import com.hienthai.fastowin.protocol.CardEventMilestone
import com.hienthai.fastowin.protocol.CardEventPhase
import com.hienthai.fastowin.protocol.CardRarity
import com.hienthai.fastowin.protocol.MatchType
import com.hienthai.fastowin.protocol.PlayerCardView
import com.hienthai.fastowin.server.MatchOutcome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Noel 2026 numbers approved on issue #173: 5 common, 2 rare, 1 legendary at 1.5%. */
internal fun noelDefinition(start: Long = 1_000_000L, end: Long = start + 15 * 86_400_000L, claimEnd: Long = end + 3 * 86_400_000L) =
    CardEventDefinition(
        nameVi = "Giáng sinh 2026", nameEn = "Christmas 2026",
        descriptionVi = "Thu thập thẻ Noel", descriptionEn = "Collect Christmas cards",
        startsAtEpochMillis = start, endsAtEpochMillis = end, claimEndsAtEpochMillis = claimEnd,
        cards = (1..5).map { CardEventCard("common_$it", "Thường $it", "Common $it", CardRarity.COMMON, 1630) } +
            (1..2).map { CardEventCard("rare_$it", "Hiếm $it", "Rare $it", CardRarity.RARE, 850) } +
            CardEventCard("legend", "Cực hiếm", "Legendary", CardRarity.LEGENDARY, 150),
        milestones = listOf(
            CardEventMilestone(3, gold = 500, gems = 2, xp = 50),
            CardEventMilestone(6, gold = 500, gems = 10, xp = 100),
            CardEventMilestone(8, gold = 1000, gems = 20, frameId = "frame_noel_2026", titleId = "title_noel_2026")
        )
    )

class CardEventRulesTest {
    private val def = noelDefinition()
    private val during = def.startsAtEpochMillis + 1

    private fun drop(match: String, outcome: MatchOutcome = MatchOutcome.WIN, type: MatchType = MatchType.CASUAL,
                     leave: Boolean = false, tournament: Boolean = false, at: Long = during) =
        CardEventRules.matchDrop(def, "event", match, "player", type, outcome, leave, tournament, at)

    @Test fun `approved Noel definition is valid`() = assertEquals(emptyList(), CardEventRules.validate(def))

    @Test fun `invalid definitions are rejected`() {
        val problems = CardEventRules.validate(def.copy(
            cards = def.cards.take(3), accentColor = "red", endsAtEpochMillis = def.startsAtEpochMillis,
            milestones = listOf(CardEventMilestone(9))
        ))
        assertTrue(problems.any { "4-12 cards" in it }, problems.toString())
        assertTrue(problems.any { "accentColor" in it })
        assertTrue(problems.any { "Times" in it })
        assertTrue(problems.any { "no reward" in it })
        assertEquals(emptyList(), CardEventRules.validate(def.copy(themeVi = "Noel", themeEn = "Christmas")))
        val themeProblems = CardEventRules.validate(def.copy(themeVi = " Noel", themeEn = "A very long theme word"))
        assertTrue(themeProblems.any { "themeVi" in it } && themeProblems.any { "themeEn" in it }, themeProblems.toString())
    }

    @Test fun `phase follows the drop and claim windows`() {
        assertEquals(CardEventPhase.UPCOMING, CardEventRules.phase(def, def.startsAtEpochMillis - 1))
        assertEquals(CardEventPhase.ACTIVE, CardEventRules.phase(def, def.startsAtEpochMillis))
        assertEquals(CardEventPhase.CLAIM_ONLY, CardEventRules.phase(def, def.endsAtEpochMillis))
        assertEquals(CardEventPhase.ENDED, CardEventRules.phase(def, def.claimEndsAtEpochMillis))
    }

    @Test fun `wins always drop one card and retries are deterministic`() {
        repeat(200) { assertEquals(1, drop("m$it").size) }
        assertEquals(drop("same"), drop("same"))
    }

    @Test fun `ineligible matches drop nothing`() {
        assertEquals(emptyList(), drop("a", leave = true))
        assertEquals(emptyList(), drop("a", tournament = true))
        assertEquals(emptyList(), drop("a", at = def.endsAtEpochMillis))
        assertEquals(emptyList(), CardEventRules.matchDrop(def.copy(drops = def.drops.copy(matchTypes = setOf(MatchType.RANKED))),
            "event", "a", "player", MatchType.CASUAL, MatchOutcome.WIN, false, false, during))
    }

    @Test fun `draws and losses drop about half the time`() {
        val losses = (1..4000).count { drop("loss$it", MatchOutcome.LOSS).isNotEmpty() }
        val draws = (1..4000).count { drop("draw$it", MatchOutcome.DRAW).isNotEmpty() }
        assertTrue(losses in 1800..2200, "losses=$losses"); assertTrue(draws in 1800..2200, "draws=$draws")
    }

    @Test fun `rarity weights hold over many drops`() {
        val drops = (1..40_000).flatMap { drop("w$it") }
        val legendary = drops.count { it == "legend" } * 100.0 / drops.size
        val rare = drops.count { it.startsWith("rare") } * 100.0 / drops.size
        assertTrue(legendary in 1.2..1.8, "legendary=$legendary"); assertTrue(rare in 15.5..18.5, "rare=$rare")
    }

    @Test fun `check-in grants one card only while active`() {
        assertEquals(1, CardEventRules.checkInDrop(def, "event", "player", "2026-12-20", during).size)
        assertEquals(emptyList(), CardEventRules.checkInDrop(def, "event", "player", "2027-01-04", def.endsAtEpochMillis))
    }

    @Test fun `exchange spends the most plentiful spares and never yields the legendary`() {
        val owned = mapOf("common_1" to 3, "common_2" to 2, "rare_1" to 2)
        assertEquals(mapOf("common_1" to 2, "common_2" to 1), CardEventRules.exchangeConsumption(def, owned))
        val candidates = CardEventRules.exchangeCandidates(def, owned).map { it.code }
        assertEquals(listOf("common_3", "common_4", "common_5", "rare_2"), candidates)
        assertEquals(emptyMap(), CardEventRules.exchangeConsumption(def, mapOf("common_1" to 3)))
        val onlyLegendMissing = def.cards.filter { it.rarity != CardRarity.LEGENDARY }.associate { it.code to 2 }
        assertEquals(emptyList(), CardEventRules.exchangeCandidates(def, onlyLegendMissing))
        assertEquals(4, CardEventRules.spareCopies(owned))
    }

    @Test fun `a player's own choice of spares must total the cost and keep one copy of each card`() {
        val owned = mapOf("common_1" to 3, "common_2" to 2, "rare_1" to 2)
        fun choose(vararg picks: Pair<String, Int>) = CardEventRules.chosenConsumption(def, owned, picks.map { PlayerCardView(it.first, it.second) })
        assertEquals(mapOf("common_2" to 1, "rare_1" to 1, "common_1" to 1), choose("common_2" to 1, "rare_1" to 1, "common_1" to 1))
        assertEquals(mapOf("common_1" to 2, "rare_1" to 1), choose("common_1" to 2, "rare_1" to 1))
        assertEquals(null, choose("common_1" to 3))
        assertEquals(null, choose("common_2" to 2, "rare_1" to 1))
        assertEquals(null, choose("common_1" to 2))
        assertEquals(null, choose("common_1" to 1, "common_1" to 1, "rare_1" to 1))
        assertEquals(null, choose("unknown" to 1, "common_1" to 2))
        assertEquals(null, choose("common_1" to 0, "common_1" to 2, "rare_1" to 1))
        assertEquals(null, CardEventRules.chosenConsumption(def, owned, emptyList()))
    }
}
