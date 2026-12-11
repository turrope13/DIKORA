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
    @Test fun mismatchedPersonalIdentityAndBlankArticleAreUnavailable() {
        val a = entry("a").let { it.copy(personal = it.personal.copy(articleId = "other")) }
        val report = browseCollection(collection("a", ""), listOf(a, entry("")))
        assertEquals(0, report.available)
        assertEquals(0, report.unopened)
        assertEquals(2, report.attention)
        assertTrue(report.rows.all { it.entry == null })
    }

    @Test fun identicalEntriesResolveButConflictingPersonalCopiesDoNot() {
        val a = entry("a")
        val b = entry("b")
        val report = browseCollection(collection("a", "b"), listOf(a, a, b,
            b.copy(personal = b.personal.copy(lastViewedAt = 2L))))
        assertEquals(1, report.available)
        assertEquals(a, report.rows.first().entry)
        assertNull(report.rows.last().entry)
    }

    @Test fun conflictsRemainUnavailableAfterLaterIdenticalRows() {
        val a = entry("a")
        val b = entry("b")
        val conflict = a.copy(personal = a.personal.copy(articleId = "wrong"))
        val unrelated = (0..999).map { entry("unused-$it") }
        val report = browseCollection(collection("a", "missing", "b"),
            unrelated + listOf(a, conflict, a, b, b))
        assertEquals(listOf(null, null, b), report.rows.map { it.entry })
        assertEquals(1, report.available)
        assertEquals(1, report.unopened)
        assertEquals(3, report.attention)
    }

    @Test fun punctuationAndCanonicalUnicodeMatchWithoutChangingCounts() {
        val a = entry("bird-jay", "Сойка").let {
            it.copy(article = it.article.copy(scientificName = "Garrulus glandarius"))
        }
        val b = entry("b", "Окунь")
        val rows = listOf(a, b)
        val c = collection("b", "bird-jay")
        assertEquals(listOf(1), browseCollection(c, rows, "сои\u0306ка").rows.map { it.index })
        assertEquals(listOf(a), browseCollection(c, rows, "Garrulus—glandarius,").rows.map { it.entry })
        assertEquals(listOf(a), browseCollection(c, rows, "bird jay").rows.map { it.entry })
        val none = browseCollection(c, rows, "—...")
        assertTrue(none.rows.isEmpty())
        assertEquals(2, none.available)
        assertEquals(2, none.unopened)
        assertEquals(2, none.attention)
    }

    @Test fun unopenedAndUnicodeSearchAreConsistent() {
        val rows = listOf(entry("a", "Ёрш речной"), entry("b", "Ёрш речной", viewed = 1L))
        val report = browseCollection(collection("a", "b"), rows, "ерш\u00a0речной", CollectionBrowseFilter.UNOPENED)
        assertEquals(listOf("a"), report.rows.map { it.articleId })
        assertEquals(1, report.unopened)
    }
}
