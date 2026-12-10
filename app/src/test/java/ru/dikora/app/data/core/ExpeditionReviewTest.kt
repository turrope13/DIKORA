package ru.dikora.app.data.core

import org.junit.Assert.*
import org.junit.Test

class ExpeditionReviewTest {
    private val complete = ExpeditionReviewInput(true,true,true,3,3,true,true,true,true)
    @Test fun completeReviewHasSixReadyAreas() {
        assertEquals(6, reviewExpedition(complete).readyCount)
    }
    @Test fun missingSourcesAreNotReady() {
        val result = reviewExpedition(complete.copy(destinationResolved=false, equipmentReady=null, safetyLinked=null, weatherRecorded=null))
        assertEquals(ReviewState.UNKNOWN, result.areas[ExpeditionArea.COORDINATES])
        assertEquals(1, result.readyCount)
    }
    @Test fun incompleteAndUnconfiguredAreDifferent() {
        val result = reviewExpedition(complete.copy(checklistDone=1, equipmentConfigured=false, safetyLinked=false))
        assertEquals(ReviewState.ACTION_NEEDED, result.areas[ExpeditionArea.CHECKLIST])
        assertEquals(ReviewState.NOT_CONFIGURED, result.areas[ExpeditionArea.EQUIPMENT])
        assertEquals(ReviewState.NOT_CONFIGURED, result.areas[ExpeditionArea.SAFETY])
    }
}
