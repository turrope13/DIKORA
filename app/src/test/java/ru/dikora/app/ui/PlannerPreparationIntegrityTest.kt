package ru.dikora.app.ui

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.gear.GearKit
import ru.dikora.app.data.planner.*
import ru.dikora.app.ui.screens.plannerPreparationProgress
import ru.dikora.app.ui.screens.averagePlannerPreparationProgress
import ru.dikora.app.ui.screens.PlannerPreparationProgress

class PlannerPreparationIntegrityTest {
    private val plan = PlannerPlan("p", "Выезд", PlannerTripType.REST, 1000L, 60, null,
        "", "", PlannerStatus.PREPARING, listOf("kit"), emptyList(), emptyList(), 1L, 1L)

    @Test fun missingKitCannotMarkPreparationComplete() {
        val result = plannerPreparationProgress(plan, emptyList(), emptyList(), emptyMap())
        assertEquals(1, result.unresolvedKitCount)
        assertNull(result.percent)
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

    @Test fun invalidChecklistIsExcludedFromWorkspaceAverage() {
        val task = PlannerChecklistEntry("same", "Проверка", PlannerChecklistKind.TASK, true)
        val valid = PlannerChecklistEntry("valid", "Аптечка", PlannerChecklistKind.REQUIRED_ITEM, true)
        val result = plannerPreparationProgress(plan.copy(gearKitIds = emptyList(),
            checklist = listOf(task, task, valid)), emptyList(), emptyList(), emptyMap())
        assertEquals(2, result.invalidChecklistCount)
        assertNull(result.percent)
        assertEquals(0f, result.fraction, 0f)
        assertTrue(result.hasIncomplete)
        assertNull(averagePlannerPreparationProgress(listOf(result)))
    }

    @Test fun zeroStockGearCannotCountAsPrepared() {
        val item = ru.dikora.app.data.gear.GearItem("a", "Предмет",
            ru.dikora.app.data.gear.GearCategory.CAMPING, ru.dikora.app.data.gear.GearDirection.UNIVERSAL,
            null, null, null, null, ru.dikora.app.data.gear.GearCondition.GOOD,
            null, 0, "", "", 1L, 1L)
        val states = mapOf(PlannerGearPreparationKey("p", "a") to
            PlannerGearPreparationState(isChecked = true, isPacked = true))
        val kits = listOf(GearKit("kit", "K", listOf("a"), false))
        val result = plannerPreparationProgress(plan, kits, listOf(item), states)
        assertEquals(1, result.missingGearCount)
        assertEquals(0, result.packedGear)
        assertEquals(0, result.checkedGear)
        assertEquals(0, result.percent)
        assertTrue(result.hasIncomplete)
        val stocked = plannerPreparationProgress(plan, kits, listOf(item.copy(quantity = 1)), states)
        assertEquals(100, stocked.percent)
    }

    @Test fun emptyPreparationHasNoPercentage() {
        val result = plannerPreparationProgress(plan.copy(gearKitIds = emptyList()), emptyList(), emptyList(), emptyMap())
        assertNull(result.percent)
        assertFalse(result.hasIncomplete)
    }

    @Test fun averageExcludesUnknownAndEmptyPlans() {
        val complete = PlannerPreparationProgress(1, 1, 0, 0, 0, 0, 0)
        val half = PlannerPreparationProgress(0, 0, 0, 0, 0, 1, 1)
        val unknown = complete.copy(unresolvedKitCount = 1)
        val empty = PlannerPreparationProgress(0, 0, 0, 0, 0, 0, 0)
        assertEquals(50, half.percent)
        assertEquals(75, averagePlannerPreparationProgress(listOf(complete, half, unknown, empty)))
        assertNull(averagePlannerPreparationProgress(listOf(unknown, empty)))
    }

    @Test fun explicitlySelectedMissingItemIsNotSilentlyDropped() {
        val result = plannerPreparationProgress(plan.copy(gearKitIds = emptyList()), emptyList(), emptyList(),
            mapOf(PlannerGearPreparationKey("p", "a") to PlannerGearPreparationState(isSelected = true)))
        assertEquals(1, result.selectedGear)
        assertEquals(1, result.missingGearCount)
        assertEquals(0, result.percent)
    }
}
