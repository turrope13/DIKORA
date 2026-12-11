package ru.dikora.app.data.knowledge

/** Exclude ambiguous identities before any UI projection, including direct article links. */
internal fun unambiguousKnowledgeEntries(entries: List<KnowledgeEntry>): List<KnowledgeEntry> =
    entries.distinct().groupBy { it.article.id }.values
        .mapNotNull { it.singleOrNull() }
        .filter { it.article.id.isNotBlank() && it.article.id == it.personal.articleId }

/** Bundled availability is independent of the user's manually saved reading list. */
internal fun knowledgeBrowseScope(
    entries: List<KnowledgeEntry>,
    categories: Set<KnowledgeCategory>? = null,
    archiveOnly: Boolean = false,
    includePersonalHistory: Boolean = false,
    availableOfflineOnly: Boolean = false
): List<KnowledgeEntry> = unambiguousKnowledgeEntries(entries).filter { entry ->
    val article = entry.article
    val archived = article.isArchived || article.sourceStatus == KnowledgeSourceStatus.WITHDRAWN
    (categories == null || article.category in categories) &&
        (if (archiveOnly) archived else includePersonalHistory || !archived) &&
        (!availableOfflineOnly || article.isOfflineAvailable)
}
