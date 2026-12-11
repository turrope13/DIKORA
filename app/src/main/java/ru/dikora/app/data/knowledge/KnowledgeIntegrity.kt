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
    val (catalog, fromBundle) = resolveIntegrityCatalog(stored, AssetKnowledgeCatalogProvider(context))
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
        fromBundle
    )
}

/** An absent catalog may use bundled data; an unreadable catalog must stay visibly unavailable. */
internal fun resolveIntegrityCatalog(stored: KnowledgeCatalogLoadResult,
    bundle: KnowledgeCatalogProvider): Pair<KnowledgeCatalog, Boolean> = when (stored) {
    is KnowledgeCatalogLoadResult.Success -> stored.catalog?.let { it to false }
        ?: (bundle.load().getOrThrow() to true)
    is KnowledgeCatalogLoadResult.Failure -> throw IllegalStateException(stored.message)
}
