package ru.dikora.app.data.search

/** Keep an active filter visible even if a changed query no longer contains that value. */
internal fun searchFacetChoices(values: List<String>, selected: String?, limit: Int): List<String> {
    require(limit > 0)
    val visible = values.distinct().take(limit)
    return if (selected == null || selected in visible) visible
        else listOf(selected) + visible.take(limit - 1)
}

/** A search-wide failure remains visible regardless of the selected module. */
internal fun searchVisibleDiagnostics(
    messages: Map<GlobalSearchModule, String>,
    module: GlobalSearchModule
): Map<GlobalSearchModule, String> =
    messages.filterKeys { module == GlobalSearchModule.ALL || it == GlobalSearchModule.ALL || it == module }

internal fun searchResultsLimited(limited: Set<GlobalSearchModule>, module: GlobalSearchModule): Boolean =
    if (module == GlobalSearchModule.ALL) limited.isNotEmpty() else module in limited
