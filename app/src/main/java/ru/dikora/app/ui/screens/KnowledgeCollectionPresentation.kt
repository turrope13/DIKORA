package ru.dikora.app.ui.screens

import ru.dikora.app.data.knowledge.CollectionOperationResult
import ru.dikora.app.data.knowledge.KnowledgeCollection
import ru.dikora.app.data.knowledge.KnowledgeEntry

internal data class KnowledgeCollectionCreateRetry(
    val collectionId: String,
    val name: String,
    val description: String?
)

internal sealed interface KnowledgeCollectionOverviewState {
    data object Loading : KnowledgeCollectionOverviewState
    data class Error(val message: String) : KnowledgeCollectionOverviewState
    data object Empty : KnowledgeCollectionOverviewState
    data class Items(val collections: List<KnowledgeCollection>) : KnowledgeCollectionOverviewState
}

internal fun knowledgeCollectionOverviewState(
    collections: List<KnowledgeCollection>?,
    error: String?
): KnowledgeCollectionOverviewState = when {
    error != null -> KnowledgeCollectionOverviewState.Error(error)
    collections == null -> KnowledgeCollectionOverviewState.Loading
    collections.isEmpty() -> KnowledgeCollectionOverviewState.Empty
    else -> KnowledgeCollectionOverviewState.Items(collections)
}

internal sealed interface KnowledgeCollectionArticleResolution {
    data class Available(val entry: KnowledgeEntry) : KnowledgeCollectionArticleResolution
    data class Archived(val entry: KnowledgeEntry) : KnowledgeCollectionArticleResolution
    data class Missing(val articleId: String) : KnowledgeCollectionArticleResolution
}

internal fun resolveCollectionArticle(articleId: String, entriesById: Map<String, KnowledgeEntry>): KnowledgeCollectionArticleResolution =
    entriesById[articleId]?.let { entry ->
        if (entry.article.isArchived) KnowledgeCollectionArticleResolution.Archived(entry)
        else KnowledgeCollectionArticleResolution.Available(entry)
    } ?: KnowledgeCollectionArticleResolution.Missing(articleId)

internal fun unresolvedCollectionArticleCount(collection: KnowledgeCollection, entriesById: Map<String, KnowledgeEntry>): Int =
    collection.articleIds.count { it !in entriesById }

internal data class KnowledgeCollectionOperationNotice(val message: String, val uncertain: Boolean)

internal fun collectionOperationNotice(result: CollectionOperationResult<*>): KnowledgeCollectionOperationNotice? = when (result) {
    is CollectionOperationResult.Success -> null
    is CollectionOperationResult.Failure -> KnowledgeCollectionOperationNotice(result.message, uncertain = false)
    is CollectionOperationResult.Uncertain -> KnowledgeCollectionOperationNotice(
        "Не удалось подтвердить сохранение. ${result.message}",
        uncertain = true
    )
}

/** Returns a copy with the item moved by one slot, or null when the requested move is out of bounds. */
internal fun moveCollectionArticle(articleIds: List<String>, index: Int, offset: Int): List<String>? {
    val destination = index + offset
    if (index !in articleIds.indices || destination !in articleIds.indices || offset !in setOf(-1, 1)) return null
    return articleIds.toMutableList().apply {
        add(destination, removeAt(index))
    }
}
