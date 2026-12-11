package ru.dikora.app.data.knowledge

import java.util.Locale
import java.text.Normalizer

enum class CollectionBrowseFilter(val label: String) {
    ALL("Все"), UNOPENED("Не открывали"), VERIFIED("Проверенные"), ATTENTION("Требуют внимания")
}

data class CollectionBrowseRow(val index: Int, val articleId: String, val entry: KnowledgeEntry?)
data class CollectionBrowseOverview(val rows: List<CollectionBrowseRow>, val available: Int, val unopened: Int, val attention: Int)

private val separators = Regex("[^\\p{L}\\p{N}\\p{M}]+")
private fun normalize(value: String) = Normalizer.normalize(value, Normalizer.Form.NFC)
    .lowercase(Locale.ROOT).replace('ё', 'е').replace(separators, " ").trim()

/** Read-only view preserves original positions. Missing or conflicting identities are never silently resolved. */
fun browseCollection(collection: KnowledgeCollection, entries: List<KnowledgeEntry>, query: String = "",
    filter: CollectionBrowseFilter = CollectionBrowseFilter.ALL): CollectionBrowseOverview {
    val requested = collection.articleIds.toHashSet()
    val index = HashMap<String, KnowledgeEntry>()
    val conflicts = HashSet<String>()
    // Retain only identities referenced by this collection, not every catalogue row.
    for (entry in entries) {
        val id = entry.article.id
        if (id !in requested || id.isBlank() || id in conflicts) continue
        val previous = index[id]
        if (entry.personal.articleId != id || (previous != null && previous != entry)) {
            index.remove(id)
            conflicts.add(id)
        } else if (previous == null) {
            index[id] = entry
        }
    }
    val terms = normalize(query).split(' ').filter { it.isNotBlank() }.distinct()
    val punctuationOnly = terms.isEmpty() && query.isNotBlank()
    var available = 0
    var unopenedCount = 0
    var attentionCount = 0
    val shown = buildList {
        collection.articleIds.forEachIndexed { position, id ->
            val entry = index[id]
            val article = entry?.article
            val active = article != null && !article.isArchived && article.isOfflineAvailable &&
                article.sourceStatus != KnowledgeSourceStatus.WITHDRAWN
            val verified = active && article?.sourceStatus == KnowledgeSourceStatus.VERIFIED &&
                (article?.verifiedAt ?: 0L) > 0L
            val unopened = active && entry?.personal?.lastViewedAt == null
            if (active) available++
            if (unopened) unopenedCount++
            if (!verified) attentionCount++
            val matchesFilter = when (filter) {
                CollectionBrowseFilter.ALL -> true
                CollectionBrowseFilter.UNOPENED -> unopened
                CollectionBrowseFilter.VERIFIED -> verified
                CollectionBrowseFilter.ATTENTION -> !verified
            }
            if (!matchesFilter || punctuationOnly) return@forEachIndexed
            val matchesQuery = if (terms.isEmpty()) true else {
                val fields = listOf(id, article?.title.orEmpty(),
                    article?.scientificName.orEmpty(), article?.category?.label.orEmpty()).map(::normalize)
                terms.all { term -> fields.any { term in it } }
            }
            if (matchesQuery) add(CollectionBrowseRow(position, id, entry))
        }
    }
    return CollectionBrowseOverview(shown, available, unopenedCount, attentionCount)
}
