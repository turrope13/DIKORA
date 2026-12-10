package ru.dikora.app.data.journal

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class YearReviewTest {
    private val utc = ZoneId.of("UTC")
    private fun outing(id: String, date: String) = OutingEntity(id = id, kind = OutingKind.FISHING, title = id, startedAt = Instant.parse(date).toEpochMilli())

    @Test fun respectsLocalYearBoundary() {
        val row = outing("a", "2025-12-31T23:30:00Z")
        val zone = ZoneId.of("Europe/Tallinn")
        assertEquals(listOf(2026), availableReviewYears(listOf(row, row), zone))
        assertEquals(1, calculateYearReview(2026, listOf(row, row), emptyList(), zone).monthlyCounts.first())
        assertEquals(0, calculateYearReview(2025, listOf(row), emptyList(), zone).statistics.totalOutings)
    }

    @Test fun retainsTiedBusiestMonthsAndFiltersCatch() {
        val a = outing("a", "2026-01-01T00:00:00Z")
        val b = outing("b", "2026-03-01T00:00:00Z")
        val c = outing("c", "2025-03-01T00:00:00Z")
        val events = listOf(a, c).map { JournalEventEntity(id = it.id, outingId = it.id, type = JournalEventType.FISHING_RESULT, title = "Catch", fishCount = 3) }
        val review = calculateYearReview(2026, listOf(a,b,c), events, utc)
        assertEquals(listOf(1,3), review.busiestMonths)
        assertEquals(12, review.monthlyCounts.size)
        assertEquals(3L, review.statistics.recordedFishCount)
    }

    @Test fun emptyYearHasNoBusiestMonth() {
        val review = calculateYearReview(2026, emptyList(), emptyList(), utc)
        assertEquals(List(12) { 0 }, review.monthlyCounts)
        assertTrue(review.busiestMonths.isEmpty())
    }
}
