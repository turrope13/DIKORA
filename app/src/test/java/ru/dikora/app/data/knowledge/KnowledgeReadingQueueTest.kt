package ru.dikora.app.data.knowledge

import org.junit.Assert.*
import org.junit.Test

class KnowledgeReadingQueueTest {
    private fun entry(id: String, viewed: Long? = null, status: KnowledgeSourceStatus = KnowledgeSourceStatus.REFERENCE,
                      verifiedAt: Long? = null) =
        KnowledgeEntry(KnowledgeArticle(id, id, KnowledgeCategory.FISH, "", "", null, "", "", "", null,
            status, verifiedAt, true, 1, regions = setOf(KnowledgeRegion.URALS)),
            KnowledgePersonalRecord(id, isFavorite = true, lastViewedAt = viewed))

    @Test fun onlySavedActiveOfflineMaterialsAreEligible() {
        val a = entry("a")
        val archived = entry("b").let { it.copy(article = it.article.copy(isArchived = true)) }
        val withdrawn = entry("c", status = KnowledgeSourceStatus.WITHDRAWN)
        val unsaved = entry("d").let { it.copy(personal = it.personal.copy(isFavorite = false)) }
        val queue = knowledgeReadingQueue(listOf(a, archived, withdrawn, unsaved))
        assertEquals(listOf(a), queue.unopened)
        assertEquals(2, queue.excludedCount)
    }

    @Test fun verifiedUnopenedFirstAndOldestViewsFirst() {
        val a = entry("a")
        val b = entry("b", status = KnowledgeSourceStatus.VERIFIED, verifiedAt = 1L)
        val c = entry("c", 30L)
        val d = entry("d", 10L)
        val queue = knowledgeReadingQueue(listOf(a, b, c, d))
        assertEquals(listOf(b, a), queue.unopened)
        assertEquals(listOf(d, c), queue.revisit)
    }

    @Test fun undatedVerificationDoesNotReceivePriority() {
        val undated = entry("a", status = KnowledgeSourceStatus.VERIFIED)
        val invalidDate = entry("b", status = KnowledgeSourceStatus.VERIFIED, verifiedAt = 0L)
        val reference = entry("c")
        val verified = entry("z", status = KnowledgeSourceStatus.VERIFIED, verifiedAt = 1L)
        assertEquals(listOf(verified, undated, invalidDate, reference),
            knowledgeReadingQueue(listOf(reference, invalidDate, undated, verified)).unopened)
    }

    @Test fun ambiguousIdentityExcludedAndRegionIsExplicit() {
        val a = entry("a")
        val conflict = a.copy(article = a.article.copy(title = "Other"))
        assertTrue(knowledgeReadingQueue(listOf(a, conflict)).unopened.isEmpty())
        assertTrue(knowledgeReadingQueue(listOf(a), KnowledgeRegion.ALTAI).unopened.isEmpty())
        assertEquals(listOf(a), knowledgeReadingQueue(listOf(a, a), KnowledgeRegion.URALS).unopened)
    }

    @Test fun totalsRemainAccurateWithLimitsAndRegionalFilters() {
        val unopened = (1..35).map { entry("u$it") }
        val revisit = (1..32).map { entry("r$it", viewed = it.toLong()) }
        val excluded = entry("old", status = KnowledgeSourceStatus.OUTDATED)
        val rows = unopened + revisit + excluded
        val queue = knowledgeReadingQueue(rows, KnowledgeRegion.URALS, 5)
        assertEquals(5, queue.unopened.size)
        assertEquals(5, queue.revisit.size)
        assertEquals(35, queue.unopenedTotal)
        assertEquals(32, queue.revisitTotal)
        assertEquals(1, queue.excludedCount)
        val empty = knowledgeReadingQueue(rows, KnowledgeRegion.ALTAI)
        assertEquals(0, empty.unopenedTotal)
        assertEquals(0, empty.revisitTotal)
        val zero = knowledgeReadingQueue(rows, limit = 0)
        assertTrue(zero.unopened.isEmpty())
        assertEquals(35, zero.unopenedTotal)
    }

    @Test fun limitsAreDeterministic() {
        val rows = (1..35).map { entry(it.toString()) }
        assertEquals(30, knowledgeReadingQueue(rows).unopened.size)
        assertEquals(knowledgeReadingQueue(rows), knowledgeReadingQueue(rows.reversed()))
    }
}
