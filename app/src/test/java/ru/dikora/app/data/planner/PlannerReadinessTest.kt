package ru.dikora.app.data.planner

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.gear.GearKit

class PlannerReadinessTest {
    private fun plan(checklist: List<PlannerChecklistEntry> = emptyList()) =
        PlannerPlan("p", "Выезд", PlannerTripType.FISHING, 1000L, 60, null,
            "", "", PlannerStatus.PREPARING, emptyList(), checklist, emptyList(), 1L, 1L)

    @Test
    fun referencesPreserveMissingItemsAndRejectAmbiguousKits() {
        val p = plan().copy(gearKitIds = listOf("valid", "missing", "ambiguous"))
        val refs = resolvePlannerGearReferences(p, listOf(
            GearKit("valid", "V", listOf("a", "missing-item", "duplicate"), false),
            GearKit("ambiguous", "A", listOf("b"), false),
            GearKit("ambiguous", "B", listOf("c"), false)
        ), listOf("a", "duplicate", "duplicate", ""))
        assertEquals(setOf("a", "missing-item", "duplicate"), refs.expectedIds)
        assertEquals(setOf("a"), refs.availableIds)
        assertEquals(setOf("missing", "ambiguous"), refs.unresolvedKitIds)
    }

    @Test
    fun invalidChecklistCannotAppearComplete() {
        val valid = PlannerChecklistEntry("valid", "Аптечка", PlannerChecklistKind.REQUIRED_ITEM, true)
        val duplicate = PlannerChecklistEntry("duplicate", "Задача", PlannerChecklistKind.TASK, true)
        val blank = PlannerChecklistEntry("", "Проверка", PlannerChecklistKind.TASK, true)
        val result = assessPlannerReadiness(plan(listOf(valid, duplicate, duplicate, blank)),
            emptySet(), emptySet(), emptyMap())
        assertEquals(3, result.invalidChecklistCount)
        assertEquals(1, result.completed)
        assertNull(result.percent)
        assertFalse(result.isPreparationComplete)
    }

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
    fun blankGearReferenceIsMissingEvenWhenCallerProvidesMatchingInventoryId() {
        val result = assessPlannerReadiness(plan(), setOf(" ", "valid"), setOf(" ", "valid"), mapOf(
            PlannerGearPreparationKey("p", " ") to PlannerGearPreparationState(isPacked = true),
            PlannerGearPreparationKey("p", "valid") to PlannerGearPreparationState(isPacked = true)
        ))
        assertEquals(setOf(" "), result.missingGearIds)
        assertEquals(1, result.packedGear)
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
