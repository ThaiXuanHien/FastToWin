package com.hienthai.fastowin.ui.screens

import kotlin.test.Test
import kotlin.test.assertEquals

class CardEventTitleNameTest {
    @Test fun fallbackNameIsMadeFromTheIdWhenTheCatalogHasNoEntry() {
        assertEquals("Noel 2026", cosmeticLabel("title_noel_2026", "title_"))
        assertEquals("Winter Cup", cosmeticLabel("title_winter__cup", "title_"))
    }
}
