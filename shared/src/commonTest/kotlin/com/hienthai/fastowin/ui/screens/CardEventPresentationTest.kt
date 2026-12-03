package com.hienthai.fastowin.ui.screens

import com.hienthai.fastowin.protocol.*
import kotlin.test.Test
import kotlin.test.assertEquals

class CardEventPresentationTest {
    @Test fun dropRatesRoundToOneDecimalWithTheLanguageSeparator() {
        assertEquals("33,3%", ratePercent(1, 3, vietnamese = true))
        assertEquals("66.7%", ratePercent(2, 3, vietnamese = false))
        assertEquals("0%", ratePercent(5, 0, vietnamese = true))
    }

    @Test fun gridUsesTwoColumnsForSmallSetsAndFourOnWideScreens() {
        assertEquals(2, cardGridColumns(4, 360f))
        assertEquals(3, cardGridColumns(12, 360f))
        assertEquals(4, cardGridColumns(4, 768f))
    }

    @Test fun defaultPickTakesFromTheLargestPilesAndSpreadsOnTies() {
        val definition = CardEventDefinition(
            nameVi = "", nameEn = "", descriptionVi = "", descriptionEn = "",
            startsAtEpochMillis = 0, endsAtEpochMillis = 1, claimEndsAtEpochMillis = 2,
            cards = listOf(
                CardEventCard("a", "", "", CardRarity.COMMON, 50),
                CardEventCard("b", "", "", CardRarity.COMMON, 40),
                CardEventCard("c", "", "", CardRarity.RARE, 10)
            ),
            milestones = emptyList()
        )
        // Spares a=2, b=2, c=1: a (heavier), then b (more left), then a three-way tie → c (not picked yet).
        val pick = defaultExchangePick(definition, listOf(PlayerCardView("a", 3), PlayerCardView("b", 3), PlayerCardView("c", 2)))
        assertEquals(mapOf("a" to 1, "b" to 1, "c" to 1), pick)
        // Design example: bell has 3 spares, snowman 1 → 2 bells + 1 snowman.
        assertEquals(mapOf("a" to 2, "b" to 1), defaultExchangePick(definition, listOf(PlayerCardView("a", 4), PlayerCardView("b", 2))))
        assertEquals(mapOf("c" to 1), defaultExchangePick(definition, listOf(PlayerCardView("c", 2))))
    }

    @Test fun cosmeticIdsBecomeReadableNamesUntilTheTitleCatalogArrives() {
        assertEquals("Noel 2026", cosmeticLabel("title_noel_2026", "title_"))
        assertEquals("Noel 2026", cosmeticLabel("frame_noel_2026", "frame_"))
    }
}
