package ru.dikora.app.data.journal

import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class JournalStatisticsTest {
    private val outing = OutingEntity(id = "a", kind = OutingKind.FISHING, title = "Озёра   севера", startedAt = 0L)
    private fun result(id: String, count: Int?, species: String = "Окунь", outingId: String = "a") =
        JournalEventEntity(id = id, outingId = outingId, type = JournalEventType.FISHING_RESULT,
            title = "Улов", fishSpecies = species, fishCount = count)

    @Test
    fun countsOnlySelectedUniqueFishingResults() {
        val first = result("1", 3)
        val stats = calculateJournalStatistics(listOf(outing, outing), listOf(
            first, first, result("2", 2, " окунь "), result("3", 99, outingId = "other"),
            result("4", null), result("5", -1)
        ), ZoneId.of("UTC"))
        assertEquals(1, stats.totalOutings)
        assertEquals(5L, stats.recordedFishCount)
        assertEquals(2, stats.fishingResultsWithoutValidCount)
        assertEquals(1, stats.species.size)
        assertEquals(4, stats.species.single().resultEntries)
    }

    @Test
    fun wrongOutingKindDoesNotContributeToCatchTotals() {
        val rest = outing.copy(id = "b", kind = OutingKind.REST)
        val stats = calculateJournalStatistics(listOf(outing, rest), listOf(
            result("1", 3), result("2", 99, outingId = "b")
        ), ZoneId.of("UTC"))
        assertEquals(2, stats.totalOutings)
        assertEquals(3L, stats.recordedFishCount)
        assertEquals(1, stats.excludedFishingResults)
        assertEquals(3L, stats.species.single().recordedCount)
    }

    @Test
    fun conflictingIdAcrossOutingKindsCannotCountAsCatch() {
        val rest = outing.copy(id = "b", kind = OutingKind.REST)
        val stats = calculateJournalStatistics(listOf(outing, rest), listOf(
            result("1", 3), result("1", 99, outingId = "b")
        ), ZoneId.of("UTC"))
        assertEquals(0L, stats.recordedFishCount)
        assertTrue(stats.species.isEmpty())
    }

    @Test
    fun reportsRejectedIdentitiesWithoutCountingRepeatedCopies() {
        val conflict = outing.copy(id = "b")
        val first = result("1", 3)
        val stats = calculateJournalStatistics(
            listOf(outing, outing, conflict, conflict.copy(title = "Other"), outing.copy(id = "")),
            listOf(first, first, result("2", 7), result("2", 8), result("", 99)),
            ZoneId.of("UTC")
        )
        assertEquals(1, stats.totalOutings)
        assertEquals(2, stats.excludedOutingIdentities)
        assertEquals(2, stats.excludedEventIdentities)
        assertEquals(3L, stats.recordedFishCount)
    }

    @Test
    fun emptySelectionDoesNotInventResults() {
        val stats = calculateJournalStatistics(emptyList(), listOf(result("1", 3)), ZoneId.of("UTC"))
        assertEquals(0L, stats.recordedFishCount)
        assertTrue(stats.species.isEmpty())
    }

    @Test
    fun searchNormalizesYoAndRepeatedSpaces() {
        assertTrue(matchesJournalOutingSearch(outing, "  ОЗЕРА севера "))
        assertFalse(matchesJournalOutingSearch(outing, "море"))
    }
}
