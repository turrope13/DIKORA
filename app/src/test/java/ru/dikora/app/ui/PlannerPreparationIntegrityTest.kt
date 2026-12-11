package ru.dikora.app.ui

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.gear.GearKit
import ru.dikora.app.data.planner.*
import ru.dikora.app.ui.screens.plannerPreparationProgress

class PlannerPreparationIntegrityTest {
    private val plan = PlannerPlan("p", "Выезд", PlannerTripType.REST, 1000L, 60, null,
        "", "", PlannerStatus.PREPARING, listOf("kit"), emptyList(), emptyList(), 1L, 1L)

    @Test fun missingKitCannotMarkPreparationComplete() {
        val result = plannerPreparationProgress(plan, emptyList(), emptyList(), emptyMap())
        assertEquals(1, result.unresolvedKitCount)
        assertTrue(result.hasIncomplete)
    }

    @Test fun missingItemsRemainInDenominatorEvenWithOldPackedFlags() {
        val key = PlannerGearPreparationKey("p", "a")
        val result = plannerPreparationProgress(plan, listOf(GearKit("kit", "K", listOf("a"), false)),
            emptyList(), mapOf(key to PlannerGearPreparationState(isChecked = true, isPacked = true)))
        assertEquals(1, result.selectedGear)
        assertEquals(1, result.missingGearCount)
        assertEquals(0, result.packedGear)
        assertEquals(0, result.checkedGear)
        assertTrue(result.hasIncomplete)
    }

    @Test fun explicitlySelectedMissingItemIsNotSilentlyDropped() {
        val result = plannerPreparationProgress(plan.copy(gearKitIds = emptyList()), emptyList(), emptyList(),
            mapOf(PlannerGearPreparationKey("p", "a") to PlannerGearPreparationState(isSelected = true)))
        assertEquals(1, result.selectedGear)
        assertEquals(1, result.missingGearCount)
        assertEquals(0, result.percent)
    }
}
