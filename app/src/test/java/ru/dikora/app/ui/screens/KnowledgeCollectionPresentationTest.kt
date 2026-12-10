package ru.dikora.app.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.dikora.app.data.knowledge.CollectionOperationResult
import ru.dikora.app.data.knowledge.KnowledgeArticle
import ru.dikora.app.data.knowledge.KnowledgeCategory
import ru.dikora.app.data.knowledge.KnowledgeCollection
import ru.dikora.app.data.knowledge.KnowledgeEntry
import ru.dikora.app.data.knowledge.KnowledgePersonalRecord
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus

class KnowledgeCollectionPresentationTest {
    @Test
    fun overviewDistinguishesLoadingErrorEmptyAndCollections() {
        assertTrue(knowledgeCollectionOverviewState(null, null) is KnowledgeCollectionOverviewState.Loading)
        assertEquals(
            KnowledgeCollectionOverviewState.Error("Хранилище повреждено"),
            knowledgeCollectionOverviewState(emptyList(), "Хранилище повреждено")
        )
        assertTrue(knowledgeCollectionOverviewState(emptyList(), null) is KnowledgeCollectionOverviewState.Empty)
        val item = collection("Поездка")
        assertEquals(listOf(item), (knowledgeCollectionOverviewState(listOf(item), null) as KnowledgeCollectionOverviewState.Items).collections)
    }

    @Test
    fun collectionLinksResolveArchivedAndMissingArticlesWithoutDroppingThem() {
        val archived = entry("retired", archived = true)
        val collection = collection("Архив", listOf("retired", "temporarily-missing"))
        val byId = mapOf(archived.article.id to archived)

        val archivedResolution = resolveCollectionArticle("retired", byId) as KnowledgeCollectionArticleResolution.Archived
        assertEquals(archived, archivedResolution.entry)
        assertTrue(archivedResolution.entry.article.isArchived)
        assertEquals(KnowledgeCollectionArticleResolution.Missing("temporarily-missing"), resolveCollectionArticle("temporarily-missing", byId))
        assertEquals(1, unresolvedCollectionArticleCount(collection, byId))
        assertEquals(listOf("retired", "temporarily-missing"), collection.articleIds)
    }

    @Test
    fun operationNoticeSeparatesFailureFromUncertainAndSuccess() {
        val failure = collectionOperationNotice(CollectionOperationResult.Failure("Не сохранено"))
        val uncertain = collectionOperationNotice(CollectionOperationResult.Uncertain("Read-back недоступен", operationId = "op"))

        assertEquals("Не сохранено", failure?.message)
        assertFalse(failure?.uncertain ?: true)
        assertTrue(uncertain?.uncertain == true)
        assertTrue(uncertain?.message?.contains("Не удалось подтвердить") == true)
        assertNull(collectionOperationNotice(CollectionOperationResult.Success(Unit)))
    }

    @Test
    fun movingCollectionItemsPreservesIdentityAndRejectsBoundaryMoves() {
        val ids = listOf("a", "b", "c")
        assertEquals(listOf("b", "a", "c"), moveCollectionArticle(ids, 1, -1))
        assertEquals(listOf("a", "c", "b"), moveCollectionArticle(ids, 1, 1))
        assertNull(moveCollectionArticle(ids, 0, -1))
        assertNull(moveCollectionArticle(ids, 2, 1))
    }

    private fun collection(name: String, articleIds: List<String> = emptyList()) = KnowledgeCollection(
        id = "00000000-0000-4000-8000-000000000001",
        name = name,
        createdAt = 1L,
        updatedAt = 1L,
        articleIds = articleIds
    )

    private fun entry(id: String, archived: Boolean) = KnowledgeEntry(
        article = KnowledgeArticle(
            id = id,
            title = "Статья $id",
            category = KnowledgeCategory.PLANTS,
            summary = "Краткое описание",
            body = "Содержание",
            imageAssetPath = null,
            regionalNotes = "",
            seasonalNotes = "",
            sourceTitle = "Тестовый источник",
            sourceUrl = null,
            sourceStatus = KnowledgeSourceStatus.REFERENCE,
            verifiedAt = null,
            isOfflineAvailable = true,
            catalogRevision = 1,
            isArchived = archived
        ),
        personal = KnowledgePersonalRecord(articleId = id)
    )
}
