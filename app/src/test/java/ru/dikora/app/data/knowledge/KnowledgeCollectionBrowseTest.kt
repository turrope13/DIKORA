package ru.dikora.app.data.knowledge

import org.junit.Assert.*
import org.junit.Test

class KnowledgeCollectionBrowseTest {
    private fun entry(id: String, title: String = id, status: KnowledgeSourceStatus = KnowledgeSourceStatus.REFERENCE,
        viewed: Long? = null, verified: Long? = null) =
        KnowledgeEntry(KnowledgeArticle(id, title, KnowledgeCategory.FISH, "", "", null, "", "", "", null,
            status, verified, true, 1), KnowledgePersonalRecord(id, lastViewedAt = viewed))
    private fun collection(vararg ids: String) = KnowledgeCollection("c", "Подборка", createdAt = 1L, updatedAt = 1L, articleIds = ids.toList())

    @Test fun filteredRowsKeepOriginalIndicesAndOrder() {
        val rows = listOf(entry("a", "Щука"), entry("b", "Окунь"), entry("c", "Щука речная"))
        val report = browseCollection(collection("c", "b", "a"), rows, "щука")
        assertEquals(listOf("c", "a"), report.rows.map { it.articleId })
        assertEquals(listOf(0, 2), report.rows.map { it.index })
    }
    @Test fun ambiguousAndMissingArticlesNeedAttention() {
        val a = entry("a")
        val report = browseCollection(collection("a", "b"), listOf(a, a.copy(article = a.article.copy(title = "Other"))),
            filter = CollectionBrowseFilter.ATTENTION)
        assertEquals(2, report.attention)
        assertEquals(0, report.available)
        assertTrue(report.rows.all { it.entry == null })
    }
    @Test fun verifiedRequiresDateAndActiveArticle() {
        val rows = listOf(entry("a", status = KnowledgeSourceStatus.VERIFIED, verified = 1L),
            entry("b", status = KnowledgeSourceStatus.VERIFIED),
            entry("c", status = KnowledgeSourceStatus.WITHDRAWN))
        val report = browseCollection(collection("a", "b", "c"), rows, filter = CollectionBrowseFilter.VERIFIED)
        assertEquals(listOf("a"), report.rows.map { it.articleId })
        assertEquals(2, report.attention)
    }
    @Test fun unopenedAndUnicodeSearchAreConsistent() {
        val rows = listOf(entry("a", "Ёрш речной"), entry("b", "Ёрш речной", viewed = 1L))
        val report = browseCollection(collection("a", "b"), rows, "ерш\u00a0речной", CollectionBrowseFilter.UNOPENED)
        assertEquals(listOf("a"), report.rows.map { it.articleId })
        assertEquals(1, report.unopened)
    }
}
