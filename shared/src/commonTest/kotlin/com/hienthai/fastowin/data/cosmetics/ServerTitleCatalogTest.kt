package com.hienthai.fastowin.data.cosmetics

import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.LocalizationService
import com.hienthai.fastowin.protocol.CosmeticSnapshot
import com.hienthai.fastowin.protocol.CosmeticType
import com.hienthai.fastowin.protocol.PlayerProfileSnapshot
import com.hienthai.fastowin.protocol.PlayerProgressionSnapshot
import com.hienthai.fastowin.protocol.ProtocolJson
import com.hienthai.fastowin.protocol.TitleCatalog
import com.hienthai.fastowin.protocol.TitleDefinition
import com.hienthai.fastowin.state.progressionNotifications
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ServerTitleCatalogTest {
    @AfterTest
    fun reset() = ServerTitleCatalog.update(emptyList())

    @Test
    fun `admin titles are named per language and built-in titles keep bundled text`() {
        val catalog = ProtocolJson.decodeFromString<TitleCatalog>(
            """{"titles":[{"id":"title_rookie","nameVi":"Tân binh","nameEn":"Rookie","builtIn":true},
               {"id":"title_noel_2026","nameVi":"Ông Già Noel","nameEn":"Santa","futureField":1}]}"""
        )
        ServerTitleCatalog.update(catalog.titles)

        assertEquals("Ông Già Noel", ServerTitleCatalog.managedName("title_noel_2026", AppLanguage.VIETNAMESE))
        assertEquals("Santa", ServerTitleCatalog.managedName("title_noel_2026", AppLanguage.ENGLISH))
        assertNull(ServerTitleCatalog.managedName("title_rookie", AppLanguage.ENGLISH))
        assertEquals("Rookie", ServerTitleCatalog.name("title_rookie", AppLanguage.ENGLISH))
        assertNull(ServerTitleCatalog.managedName("title_unknown", AppLanguage.ENGLISH))
    }

    @Test
    fun `a missing translation falls back to the other name`() {
        assertEquals("Santa", TitleDefinition("title_x", "", "Santa").name(AppLanguage.VIETNAMESE))
        assertEquals("Ông Già Noel", TitleDefinition("title_x", "Ông Già Noel", "").name(AppLanguage.ENGLISH))
    }

    @Test
    fun `unlock notification names an admin title in the player's language`() {
        ServerTitleCatalog.update(listOf(TitleDefinition("title_noel_2026", "Ông Già Noel", "Santa")))
        fun profile(unlocked: Boolean) = PlayerProfileSnapshot(
            userId = "player-1", displayName = "Player", playerCode = "PLAYER001",
            progression = PlayerProgressionSnapshot(cosmetics = listOf(
                CosmeticSnapshot("title_noel_2026", "Ông Già Noel", CosmeticType.TITLE, unlocked, false)
            ))
        )
        val english = progressionNotifications(profile(false), profile(true), 1L, LocalizationService(AppLanguage.ENGLISH))
        assertEquals(1, english.size)
        assertEquals(true, english.single().message.contains("Santa"), english.single().message)

        // Before the catalog loads, the snapshot's own name is used.
        ServerTitleCatalog.update(emptyList())
        val fallback = progressionNotifications(profile(false), profile(true), 1L, LocalizationService(AppLanguage.ENGLISH))
        assertEquals(true, fallback.single().message.contains("Ông Già Noel"), fallback.single().message)
    }
}
