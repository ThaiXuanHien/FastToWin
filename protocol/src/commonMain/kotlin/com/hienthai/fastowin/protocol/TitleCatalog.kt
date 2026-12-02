package com.hienthai.fastowin.protocol

import com.hienthai.fastowin.localization.AppLanguage
import kotlinx.serialization.Serializable

/** Public title catalog from `GET /api/titles`: built-in titles plus titles created by admins. */
@Serializable
data class TitleCatalog(val titles: List<TitleDefinition>)

@Serializable
data class TitleDefinition(
    val id: String,
    val nameVi: String,
    val nameEn: String,
    val builtIn: Boolean = false
) {
    /** Vietnamese for Vietnamese; every other language falls back to English. */
    fun name(language: AppLanguage): String = when (language) {
        AppLanguage.VIETNAMESE -> nameVi
        else -> nameEn
    }.ifBlank { nameEn.ifBlank { nameVi } }
}
