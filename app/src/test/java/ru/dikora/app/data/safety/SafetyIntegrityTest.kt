package ru.dikora.app.data.safety

import org.junit.Assert.*
import org.junit.Test

class SafetyIntegrityTest {
    @Test fun separatesActiveDeadlineStates() {
        val now = 10_000_000L
        fun plan(deadline: Long?, status: SafetyPlanStatus = SafetyPlanStatus.ACTIVE) =
            SafetyPlan(title = "Test", type = SafetyTripType.HIKE, returnAt = deadline, status = status)
        val report = inspectSafetyIntegrity(SafetySnapshot(plans = listOf(
            plan(null), plan(now), plan(now + 60_000), plan(now + 3_600_000),
            plan(now - 1, SafetyPlanStatus.RETURNED), plan(null, SafetyPlanStatus.CANCELLED)
        )), now)
        assertEquals(4, report.activePlans)
        assertEquals(1, report.missingDeadlines)
        assertEquals(1, report.approachingDeadlines)
        assertEquals(1, report.dueDeadlines)
    }

    @Test fun countsOnlyUncheckedChecklistItems() {
        val group = SafetyChecklistGroup(SafetyChecklistKind.EQUIPMENT, listOf(
            SafetyChecklistItem(title = "A", checked = true), SafetyChecklistItem(title = "B")
        ))
        val report = inspectSafetyIntegrity(SafetySnapshot(checklists = listOf(group)), 0)
        assertEquals(1, report.uncheckedItems)
        assertEquals(0, report.activePlans)
    }
}
