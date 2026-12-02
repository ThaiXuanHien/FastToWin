package com.hienthai.fastowin.localization

import kotlin.test.*

class CardEventLocalizationTest {
    @Test fun cardEventCopyIsCompleteAndFillsEveryPlaceholder() {
        val keys = TextKey.entries.filter { it.name.startsWith("CardEvent") || it.name.startsWith("CardRarity") }
        assertTrue(keys.size > 50)
        val arguments = mapOf(
            "theme" to "Noel", "count" to 3, "total" to 12, "owned" to 5, "name" to "Noel 2026", "date" to "24/12",
            "time" to "23:59", "days" to 2, "hours" to 5, "minutes" to 7, "seconds" to 9, "rate" to "60%",
            "cost" to 3, "need" to 1, "percent" to 50, "win" to 100, "draw" to 50, "loss" to 50, "modes" to "Casual",
            "start" to "01/12", "end" to "31/12", "claim" to "07/01", "rarity" to "Common", "distinct" to 6, "state" to "-",
            "claimEnd" to "07/01", "dropEnd" to "31/12", "title" to "Noel 2026", "gold" to 100, "gems" to 5, "xp" to 40, "cards" to 1, "n" to 1
        )
        for (language in AppLanguage.entries) for (key in keys) {
            val value = LocalizationService(language).text(key, arguments)
            assertTrue(value.isNotBlank(), "$language $key")
            assertNotEquals(key.name, value)
            assertFalse(Regex("""\{[a-zA-Z]+}""").containsMatchIn(value), "$language $key left a placeholder: $value")
        }
        val vi = LocalizationService(AppLanguage.VIETNAMESE)
        val en = LocalizationService(AppLanguage.ENGLISH)
        assertEquals("Sự kiện Noel", vi.text(TextKey.CardEventHeader, mapOf("theme" to "Noel")))
        assertEquals("Card event", en.text(TextKey.CardEventWalletSource))
        assertEquals("Sự kiện thẻ", vi.text(TextKey.CardEventWalletSource))
    }
}
