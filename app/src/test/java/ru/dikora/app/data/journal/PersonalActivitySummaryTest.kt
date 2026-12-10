package ru.dikora.app.data.journal

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class PersonalActivitySummaryTest {
    private val today = LocalDate.of(2026, 12, 10)
    private val zone = ZoneId.of("UTC")
    private fun outing(id: String, daysAgo: Long) = OutingEntity(id = id, kind = OutingKind.FISHING,
        title = id, startedAt = today.minusDays(daysAgo).atStartOfDay(zone).toInstant().toEpochMilli(),
        status = OutingStatus.COMPLETED)

    @Test fun adjacentWindowsHaveNoOverlapAndExcludeFuture() {
        val rows = listOf(outing("a", 0), outing("b", 27), outing("c", 28), outing("d", 55),
            outing("e", 56), outing("future", -1))
        val result = personalActivitySummary(rows, today, zone)
        assertEquals(2, result.currentOutings)
        assertEquals(2, result.previousOutings)
        assertEquals(2, result.currentCompleted)
        assertEquals(28, result.dailyCounts.size)
        assertEquals(2, result.activeDays)
    }
    @Test fun repeatedCopiesCollapseAndConflictsAreExcluded() {
        val a = outing("a", 0)
        val b = outing("b", 1)
        val result = personalActivitySummary(listOf(a, a, b, b.copy(title = "Other")), today, zone)
        assertEquals(1, result.currentOutings)
        assertEquals(1, result.excludedIdentities)
    }
    @Test fun multipleOutingsOnOneDayCountAsOneActiveDay() {
        val result = personalActivitySummary(listOf(outing("a", 0), outing("b", 0)), today, zone)
        assertEquals(2, result.currentOutings)
        assertEquals(1, result.activeDays)
        assertEquals(2, result.dailyCounts.getValue(today))
    }
    @Test fun emptyHistoryHasExplicitZeroDays() {
        val result = personalActivitySummary(emptyList(), today, zone)
        assertEquals(0, result.currentOutings)
        assertEquals(0, result.previousOutings)
        assertTrue(result.dailyCounts.values.all { it == 0 })
    }
}
