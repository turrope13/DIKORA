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
    @Test fun missingKitCannotBeReady() {
        assertEquals(false, reviewEquipmentReferences(listOf("a","b"), listOf("a"), listOf("x"), listOf("x"), true))
    }
    @Test fun missingOrDuplicateItemsCannotBeReady() {
        assertEquals(false, reviewEquipmentReferences(emptyList(), emptyList(), listOf("x"), emptyList(), true))
        assertEquals(false, reviewEquipmentReferences(emptyList(), emptyList(), listOf("x"), listOf("x","x"), true))
    }
    @Test fun blankReferenceNeverResolvesEvenIfPresentInAvailableRecords() {
        assertEquals(setOf("", " "), unresolvedReferenceIds(listOf("", " ", "valid"), listOf("", " ", "valid")))
        assertEquals(false, reviewEquipmentReferences(listOf(""), listOf(""), emptyList(), emptyList(), true))
        assertEquals(false, reviewEquipmentReferences(emptyList(), emptyList(), listOf(" "), listOf(" "), true))
    }

    @Test fun invalidChecklistCountsAreUnknownRatherThanReadyOrUnconfigured() {
        for ((total, done) in listOf(-1 to 0, 0 to 1, 3 to -1, 3 to 4)) {
            val result = reviewExpedition(complete.copy(checklistTotal = total, checklistDone = done))
            assertEquals(ReviewState.UNKNOWN, result.areas[ExpeditionArea.CHECKLIST])
            assertEquals(5, result.readyCount)
        }
    }

    @Test fun emptyChecklistIsNotConfiguredAndValidIncompleteChecklistNeedsAction() {
        assertEquals(ReviewState.NOT_CONFIGURED,
            reviewExpedition(complete.copy(checklistTotal = 0, checklistDone = 0)).areas[ExpeditionArea.CHECKLIST])
        assertEquals(ReviewState.ACTION_NEEDED,
            reviewExpedition(complete.copy(checklistTotal = 3, checklistDone = 0)).areas[ExpeditionArea.CHECKLIST])
    }

    @Test fun validReferencesPreservePreparationState() {
        for (state in listOf(true, false, null)) {
            assertEquals(state, reviewEquipmentReferences(listOf("a"), listOf("a"), listOf("x"), listOf("x"), state))
        }
    }
}
