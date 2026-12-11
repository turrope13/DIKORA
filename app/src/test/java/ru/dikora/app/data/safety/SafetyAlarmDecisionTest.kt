package ru.dikora.app.data.safety

import org.junit.Assert.*
import org.junit.Test

class SafetyAlarmDecisionTest {
    private val plan = SafetyPlan(id = "a", title = "Выезд", type = SafetyTripType.HIKE, returnAt = 3_600_000L)
    @Test fun aggregateFailureIsNotHiddenByLaterSuccess() {
        val states = listOf(SafetyReminderState.SYSTEM_UNAVAILABLE, SafetyReminderState.SCHEDULED_INEXACTLY)
        assertEquals(SafetyReminderState.SYSTEM_UNAVAILABLE, summarizeSafetyReminderStates(states))
        assertEquals(SafetyReminderState.SYSTEM_UNAVAILABLE, summarizeSafetyReminderStates(states.reversed()))
    }

    @Test fun permissionFailureIsNotHiddenByInactivePlan() {
        assertEquals(SafetyReminderState.PERMISSION_REQUIRED, summarizeSafetyReminderStates(listOf(
            SafetyReminderState.PERMISSION_REQUIRED, SafetyReminderState.NO_ACTIVE_DEADLINE)))
    }

    @Test fun inactivePlansDoNotHideSuccessfulActiveSchedule() {
        assertEquals(SafetyReminderState.SCHEDULED_INEXACTLY, summarizeSafetyReminderStates(listOf(
            SafetyReminderState.SCHEDULED_INEXACTLY, SafetyReminderState.NO_ACTIVE_DEADLINE)))
        assertEquals(SafetyReminderState.NO_ACTIVE_DEADLINE, summarizeSafetyReminderStates(emptyList()))
    }

    @Test fun warningIsOnlyDeliveredWithinWindow() {
        assertEquals(SafetyAlarmDecision.RESCHEDULE, safetyAlarmDecision(plan, 3_600_000L, true, 1_799_999L))
        assertEquals(SafetyAlarmDecision.DELIVER, safetyAlarmDecision(plan, 3_600_000L, true, 1_800_000L))
        assertEquals(SafetyAlarmDecision.IGNORE, safetyAlarmDecision(plan, 3_600_000L, true, 3_600_000L))
    }
    @Test fun dueAlarmReschedulesAfterClockRollback() {
        assertEquals(SafetyAlarmDecision.RESCHEDULE, safetyAlarmDecision(plan, 3_600_000L, false, 3_599_999L))
        assertEquals(SafetyAlarmDecision.DELIVER, safetyAlarmDecision(plan, 3_600_000L, false, 3_600_000L))
    }
    @Test fun staleOrInactiveAlarmIsIgnored() {
        assertEquals(SafetyAlarmDecision.IGNORE, safetyAlarmDecision(plan, 3_500_000L, false, 4_000_000L))
        assertEquals(SafetyAlarmDecision.IGNORE, safetyAlarmDecision(plan.copy(status = SafetyPlanStatus.RETURNED), 3_600_000L, false, 4_000_000L))
    }
    @Test fun invalidAlarmIdentityOrDeadlineCannotDeliver() {
        assertEquals(SafetyAlarmDecision.IGNORE,
            safetyAlarmDecision(plan.copy(id = " "), 3_600_000L, false, 4_000_000L))
        assertEquals(SafetyAlarmDecision.IGNORE,
            safetyAlarmDecision(plan.copy(returnAt = 0L), 0L, false, 4_000_000L))
    }

    @Test fun remainingMinutesRoundUpAndNeverGoNegative() {
        assertEquals(2L, safetyRemainingMinutes(plan, 3_539_999L)!!)
        assertEquals(1L, safetyRemainingMinutes(plan, 3_599_999L)!!)
        assertEquals(0L, safetyRemainingMinutes(plan, 4_000_000L)!!)
        assertNull(safetyRemainingMinutes(plan.copy(returnAt = null), 0L))
        assertTrue(safetyRemainingMinutes(plan, Long.MIN_VALUE)!! > 0L)
    }
}
