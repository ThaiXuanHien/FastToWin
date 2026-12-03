package com.hienthai.fastowin.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.hienthai.fastowin.data.cosmetics.ServerTitleCatalog
import com.hienthai.fastowin.localization.LocalLocalization

/** Title name from the server catalog in the current language, or null before the catalog loads. */
@Composable
internal fun catalogTitleName(titleId: String): String? {
    val titles by ServerTitleCatalog.titles.collectAsState()
    return titles[titleId]?.takeUnless { it.builtIn }?.name(LocalLocalization.current.language)
}
