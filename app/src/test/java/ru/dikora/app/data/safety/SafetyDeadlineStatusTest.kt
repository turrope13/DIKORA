package ru.dikora.app.data.safety

import org.junit.Assert.*
import org.junit.Test

class SafetyDeadlineStatusTest {
    private val plan = SafetyPlan(id = "a", title = "Выезд", type = SafetyTripType.FISHING, returnAt = 3_600_000L)

    @Test
    fun deadlineBoundariesAreInclusive() {
        assertEquals(SafetyDeadlineStatus.UPCOMING, classifySafetyDeadline(plan, 1_799_999L))
        assertEquals(SafetyDeadlineStatus.APPROACHING, classifySafetyDeadline(plan, 1_800_000L))
        assertEquals(SafetyDeadlineStatus.DUE_OR_OVERDUE, classifySafetyDeadline(plan, 3_600_000L))
    }

    @Test
    fun inactiveAndMissingDeadlinesAreNotOverdue() {
        assertEquals(SafetyDeadlineStatus.INACTIVE, classifySafetyDeadline(plan.copy(status = SafetyPlanStatus.RETURNED), Long.MAX_VALUE))
        assertEquals(SafetyDeadlineStatus.NOT_SET, classifySafetyDeadline(plan.copy(returnAt = null), Long.MAX_VALUE))
    }

    @Test
    fun overduePlansAreSortedAndExcludeCancelledPlans() {
        val earlier = plan.copy(id = "b", returnAt = 100L)
        val cancelled = plan.copy(id = "c", status = SafetyPlanStatus.CANCELLED)
        assertEquals(listOf("b", "a"), overdueSafetyPlans(SafetySnapshot(plans = listOf(plan, cancelled, earlier)), 4_000_000L).map { it.id })
    }
}
