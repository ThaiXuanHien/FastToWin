package com.hienthai.fastowin.data.cosmetics

import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.protocol.TitleDefinition
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Last title catalog received from `GET /api/titles`. Titles that admins create after a release
 * (event titles) are named from here; built-in titles keep their bundled translations.
 * Shared by composables and by notification text, which is built outside composition.
 */
object ServerTitleCatalog {
    private val state = MutableStateFlow<Map<String, TitleDefinition>>(emptyMap())
    val titles: StateFlow<Map<String, TitleDefinition>> = state.asStateFlow()

    fun update(titles: List<TitleDefinition>) {
        state.value = titles.associateBy(TitleDefinition::id)
    }

    fun name(id: String, language: AppLanguage): String? = state.value[id]?.name(language)

    /** Name of an admin-created title only; built-in titles keep their bundled translation. */
    fun managedName(id: String, language: AppLanguage): String? =
        state.value[id]?.takeUnless(TitleDefinition::builtIn)?.name(language)
}
