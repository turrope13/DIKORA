package ru.dikora.app.data.knowledge

import android.content.Context

data class KnowledgeIntegrityReport(
    val articles: Int,
    val personalRecordsWithoutArticle: Int?,
    val collectionReferencesWithoutArticle: Long?,
    val catalogFromBundle: Boolean
)

fun inspectKnowledgeIntegrity(context: Context): Result<KnowledgeIntegrityReport> = runCatching {
    val stored = SharedPreferencesKnowledgeCatalogStorage(context).load()
    val existing = (stored as? KnowledgeCatalogLoadResult.Success)?.catalog
    val catalog = existing ?: AssetKnowledgeCatalogProvider(context).load().getOrThrow()
    val ids = catalog.articles.mapTo(hashSetOf()) { it.id }
    val personal = SharedPreferencesKnowledgePersonalStorage(context).load()
    val collections = KnowledgeCollectionRepository(SharedPreferencesKnowledgeCollectionStorage(context)).getAllCollections()
    KnowledgeIntegrityReport(
        ids.size,
        (personal as? KnowledgePersonalLoadResult.Success)?.records?.count { it.articleId !in ids },
        when (collections) {
            is CollectionOperationResult.Success -> collections.value.sumOf { collection -> collection.articleIds.count { it !in ids }.toLong() }
            else -> null
        },
        existing == null
    )
}
