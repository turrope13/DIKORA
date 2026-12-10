package ru.dikora.app.data.planner

import org.junit.Assert.*
import org.junit.Test

class PlannerReadinessTest {
    private fun plan(checklist: List<PlannerChecklistEntry> = emptyList()) =
        PlannerPlan("p", "Выезд", PlannerTripType.FISHING, 1000L, 60, null,
            "", "", PlannerStatus.PREPARING, emptyList(), checklist, emptyList(), 1L, 1L)

    @Test
    fun emptyPlanHasNoReadinessPercentage() {
        val result = assessPlannerReadiness(plan(), emptySet(), emptySet(), emptyMap())
        assertNull(result.percent)
        assertFalse(result.isPreparationComplete)
    }

    @Test
    fun missingGearCannotBeCountedAsPacked() {
        val result = assessPlannerReadiness(plan(), setOf("a", "b"), setOf("a"), mapOf(
            PlannerGearPreparationKey("p", "a") to PlannerGearPreparationState(isPacked = true),
            PlannerGearPreparationKey("p", "b") to PlannerGearPreparationState(isPacked = true)
        ))
        assertEquals(1, result.packedGear)
        assertEquals(setOf("b"), result.missingGearIds)
        assertEquals(50, result.percent)
        assertFalse(result.isPreparationComplete)
    }

    @Test
    fun selectedGearIsDeduplicatedAndOtherPlansAreIgnored() {
        val result = assessPlannerReadiness(plan(listOf(
            PlannerChecklistEntry(title = "Аптечка", kind = PlannerChecklistKind.REQUIRED_ITEM, isCompleted = true)
        )), setOf("a"), setOf("a", "b"), mapOf(
            PlannerGearPreparationKey("p", "a") to PlannerGearPreparationState(isPacked = true, isSelected = true),
            PlannerGearPreparationKey("other", "b") to PlannerGearPreparationState(isSelected = true)
        ))
        assertEquals(1, result.totalGear)
        assertEquals(100, result.percent)
        assertTrue(result.isPreparationComplete)
    }
}
