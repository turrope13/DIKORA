package ru.dikora.app.data.knowledge

data class KnowledgeReadingQueue(val unopened: List<KnowledgeEntry>, val revisit: List<KnowledgeEntry>, val excludedCount: Int,
    val unopenedTotal: Int = unopened.size, val revisitTotal: Int = revisit.size)

/** Personal saved materials only. A recorded view is not proof of learning or completion. */
fun knowledgeReadingQueue(entries: List<KnowledgeEntry>, region: KnowledgeRegion? = null,
    limit: Int = 30): KnowledgeReadingQueue {
    val saved = entries.filter { it.personal.isFavorite || it.personal.isSavedOffline }
    val eligible = entries.distinct().groupBy { it.article.id }.values.mapNotNull { it.singleOrNull() }
        .filter { it.article.id.isNotBlank() && it.article.id == it.personal.articleId &&
            (it.personal.isFavorite || it.personal.isSavedOffline) &&
            it.article.isOfflineAvailable && !it.article.isArchived &&
            it.article.sourceStatus !in setOf(KnowledgeSourceStatus.WITHDRAWN, KnowledgeSourceStatus.OUTDATED) }
    val selected = eligible.filter { region == null || region in it.article.regions }
    val count = limit.coerceIn(0, 100)
    val priority = compareByDescending<KnowledgeEntry> {
        it.article.sourceStatus == KnowledgeSourceStatus.VERIFIED &&
            (it.article.verifiedAt ?: 0L) > 0L
    }
        .thenByDescending { it.personal.isSavedOffline }.thenBy { it.article.title }.thenBy { it.article.id }
    val unopened = selected.filter { it.personal.lastViewedAt == null }
    val revisit = selected.filter { it.personal.lastViewedAt != null }
    return KnowledgeReadingQueue(
        unopened.sortedWith(priority).take(count),
        revisit.sortedWith(
            compareBy<KnowledgeEntry> { it.personal.lastViewedAt }.then(priority)).take(count),
        (saved.map { it.article.id }.distinct().size - eligible.size).coerceAtLeast(0), unopened.size, revisit.size)
}
