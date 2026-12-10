package ru.dikora.app.data.ai

import org.junit.Assert.*
import org.junit.Test

class OutdoorEvidenceTest {
    private fun outing(id: String) = AiLocalRecord(module = AiModule.JOURNAL, id = id, title = id, body = "", kind = "outing")
    private fun event(id: String, outing: String, count: String) = AiLocalRecord(
        module = AiModule.JOURNAL, id = outing, title = id, body = "", kind = "event",
        fields = mapOf("eventId" to id, "outingId" to outing, "eventType" to "FISHING_RESULT", "fishCount" to count)
    )
    @Test fun unnamedCatchCountsButOrphanDoesNot() {
        val records = listOf(outing("a"), event("e", "a", "4"), event("orphan", "b", "9"))
        val engine = CrossDomainAnalyticsEngine()
        assertEquals(4, engine.extractOutingSummaries(records).single().catchCount)
        assertEquals(4, engine.generateReport(records).totalCatches)
    }
    @Test fun zeroAndUnknownRemainDistinct() {
        val records = listOf(outing("a"), outing("b"), event("e", "a", "0"))
        val engine = CrossDomainAnalyticsEngine()
        val comparison = engine.compareOutings("a", "b", records)!!
        assertTrue(comparison.outing1.hasRecordedCatch)
        assertFalse(comparison.outing2.hasRecordedCatch)
        assertTrue(comparison.comparisonPoints.any { it.contains("количество не указано") })
    }
    @Test fun invalidCountsAreUnknown() {
        assertNull(explicitFishCount(mapOf("eventType" to "FISHING_RESULT", "fishCount" to "-1")))
        assertEquals(0, explicitFishCount(mapOf("eventType" to "FISHING_RESULT", "fishCount" to "0")) ?: -1)
    }
}
