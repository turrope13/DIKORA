package ru.dikora.app.data.journal

import org.junit.Assert.*
import org.junit.Test

class FishingAnalyticsTest {
    private fun outing(id: String, kind: OutingKind = OutingKind.FISHING, status: OutingStatus = OutingStatus.COMPLETED) =
        OutingEntity(id = id, kind = kind, title = id, startedAt = 1L, status = status)
    private fun result(id: String, outing: String, count: Int?, lure: String = "Воблер") =
        JournalEventEntity(id = id, outingId = outing, type = JournalEventType.FISHING_RESULT,
            title = id, fishCount = count, lure = lure)

    @Test
    fun unknownResultsAreNotZeroCatch() {
        val report = calculateFishingAnalytics(
            listOf(outing("a"), outing("b"), outing("c"), outing("d"), outing("e")),
            listOf(result("1", "a", 3), result("2", "b", 0), result("3", "c", null),
                result("4", "e", 0), result("5", "e", null))
        )
        assertEquals(5, report.completedOutings)
        assertEquals(1, report.outingsWithRecordedCatch)
        assertEquals(1, report.outingsWithExplicitZeroCatch)
        assertEquals(3, report.outingsWithUnknownResult)
    }

    @Test
    fun conflictingIdInOtherOutingPreventsFalseZeroCatch() {
        val report = calculateFishingAnalytics(listOf(outing("a"), outing("b", OutingKind.REST)),
            listOf(result("same", "a", 0), result("same", "b", 9)))
        assertEquals(0, report.outingsWithExplicitZeroCatch)
        assertEquals(1, report.outingsWithUnknownResult)
        assertTrue(report.lures.isEmpty())
    }

    @Test
    fun lureStatisticsExcludeUnfinishedAndNonFishingOutings() {
        val first = result("1", "a", 3, "Воблер  красный")
        val report = calculateFishingAnalytics(
            listOf(outing("a"), outing("b"), outing("c", OutingKind.HUNTING),
                outing("d", status = OutingStatus.ACTIVE)),
            listOf(first, first, result("2", "b", 2, " воблер красный "),
                result("3", "c", 99), result("4", "d", 99), result("5", "a", -1))
        )
        val lure = report.lures.single()
        assertEquals(5L, lure.recordedFish)
        assertEquals(2, lure.outingCount)
        assertEquals(2, lure.resultEntries)
    }
}
