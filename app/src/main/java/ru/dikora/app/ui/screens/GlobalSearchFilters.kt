package ru.dikora.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import ru.dikora.app.data.search.GlobalSearchModule

internal enum class SearchPeriod(val label: String) {
    ANY("Любой период"), LAST_30_DAYS("30 дней"), CURRENT_YEAR("Этот год")
}

/** Only small user-selected filters are saved, never result rows or repository errors. */
internal class GlobalSearchFilters(
    val module: MutableState<GlobalSearchModule>,
    val favorites: MutableState<Boolean>,
    val recent: MutableState<Boolean>,
    val period: MutableState<SearchPeriod>,
    val category: MutableState<String?>,
    val status: MutableState<String?>,
    val photos: MutableState<Boolean>,
    val linked: MutableState<Boolean>
)

@Composable
internal fun rememberGlobalSearchFilters() = GlobalSearchFilters(
    module = rememberSaveable { mutableStateOf(GlobalSearchModule.ALL) },
    favorites = rememberSaveable { mutableStateOf(false) },
    recent = rememberSaveable { mutableStateOf(false) },
    period = rememberSaveable { mutableStateOf(SearchPeriod.ANY) },
    category = rememberSaveable { mutableStateOf<String?>(null) },
    status = rememberSaveable { mutableStateOf<String?>(null) },
    photos = rememberSaveable { mutableStateOf(false) },
    linked = rememberSaveable { mutableStateOf(false) }
)
