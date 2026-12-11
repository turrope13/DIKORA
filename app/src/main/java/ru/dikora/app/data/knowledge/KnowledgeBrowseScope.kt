package ru.dikora.app.data.knowledge

/** Bundled availability is independent of the user's manually saved reading list. */
internal fun knowledgeBrowseScope(
    entries: List<KnowledgeEntry>,
    categories: Set<KnowledgeCategory>? = null,
    archiveOnly: Boolean = false,
    includePersonalHistory: Boolean = false,
    availableOfflineOnly: Boolean = false
): List<KnowledgeEntry> = entries.distinct().groupBy { it.article.id }.values
    .mapNotNull { it.singleOrNull() }
    .filter { it.article.id.isNotBlank() && it.article.id == it.personal.articleId }
    .filter { entry ->
    val article = entry.article
    val archived = article.isArchived || article.sourceStatus == KnowledgeSourceStatus.WITHDRAWN
    (categories == null || article.category in categories) &&
        (if (archiveOnly) archived else includePersonalHistory || !archived) &&
        (!availableOfflineOnly || article.isOfflineAvailable)
}
