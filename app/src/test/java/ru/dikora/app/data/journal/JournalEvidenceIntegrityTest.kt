package ru.dikora.app.data.journal

import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class JournalEvidenceIntegrityTest {
    private val zone = ZoneId.of("UTC")
    private val outing = OutingEntity(id = "a", kind = OutingKind.FISHING, title = "Выезд", startedAt = 0L, status = OutingStatus.COMPLETED)
    private fun result(id: String, count: Int?) = JournalEventEntity(id = id, outingId = "a",
        type = JournalEventType.FISHING_RESULT, title = "Улов", fishCount = count, fishSpecies = "Окунь")

    @Test fun exactCopiesCountOnceButConflictingCopiesDoNotCount() {
        val first = result("e", 3)
        assertEquals(3L, calculateJournalStatistics(listOf(outing), listOf(first, first), zone).recordedFishCount)
        assertEquals(0L, calculateJournalStatistics(listOf(outing), listOf(first, first.copy(fishCount = 8)), zone).recordedFishCount)
    }

    @Test fun conflictingCatchCannotTurnUnknownIntoZero() {
        val events = listOf(result("zero", 0), result("conflict", 2), result("conflict", 5))
        val stats = calculateFishingAnalytics(listOf(outing), events)
        assertEquals(0, stats.outingsWithExplicitZeroCatch)
        assertEquals(1, stats.outingsWithUnknownResult)
    }

    @Test fun conflictingOutingsAreNotIncludedInYearReview() {
        val rows = listOf(outing, outing.copy(title = "Other"))
        assertTrue(availableReviewYears(rows, zone).isEmpty())
        assertEquals(0, calculateYearReview(1970, rows, listOf(result("e", 3)), zone).statistics.totalOutings)
    }

    @Test fun eventSelectionPreservesScopeAndReportsAmbiguity() {
        val first = result("e", 3)
        assertEquals(listOf(first), selectJournalEvents(listOf(first, first.copy(outingId = "other")), setOf("a")).events)
        val conflict = selectJournalEvents(listOf(first, first.copy(fishCount = 4)), setOf("a"))
        assertEquals(setOf("e"), conflict.ambiguousIds)
        assertEquals(setOf("a"), conflict.affectedOutingIds)
        assertTrue(conflict.events.isEmpty())
    }

    @Test fun searchNormalizesUnicodeWhitespace() {
        assertEquals("озера севера", normalizeJournalSearchQuery("  ОЗЁРА\u00a0СЕВЕРА  "))
    }
}
