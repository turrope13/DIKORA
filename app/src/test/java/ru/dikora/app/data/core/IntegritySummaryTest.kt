package ru.dikora.app.data.core

import org.junit.Assert.*
import org.junit.Test

class IntegritySummaryTest {
    @Test fun failedAndLoadingAreNeverClear() {
        assertEquals(IntegrityLevel.UNAVAILABLE, integrityLevel(true, true, false, false))
        assertEquals(IntegrityLevel.CHECKING, integrityLevel(false, false, false, false))
        assertEquals(IntegrityLevel.PARTIAL, integrityLevel(true, false, true, false))
    }
    @Test fun urgentEvidenceTakesPriority() {
        assertEquals(IntegrityLevel.URGENT, integrityLevel(true, false, true, true, true))
        assertEquals(IntegrityLevel.ATTENTION, integrityLevel(true, false, true, true))
    }
    @Test fun summaryPartitionsLevels() {
        val summary = IntegritySummary(IntegrityLevel.values().toList())
        assertEquals(1, summary.clearCount)
        assertEquals(2, summary.attentionCount)
        assertEquals(3, summary.unknownCount)
    }
}
