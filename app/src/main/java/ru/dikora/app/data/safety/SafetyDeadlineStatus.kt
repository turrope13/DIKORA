package ru.dikora.app.data.safety

internal const val SAFETY_WARNING_WINDOW_MILLIS = 30 * 60 * 1000L

/** A partial scheduling failure must remain visible regardless of plan ordering. */
internal fun summarizeSafetyReminderStates(states: List<SafetyReminderState>): SafetyReminderState = when {
    SafetyReminderState.SYSTEM_UNAVAILABLE in states -> SafetyReminderState.SYSTEM_UNAVAILABLE
    SafetyReminderState.PERMISSION_REQUIRED in states -> SafetyReminderState.PERMISSION_REQUIRED
    SafetyReminderState.SCHEDULED_INEXACTLY in states -> SafetyReminderState.SCHEDULED_INEXACTLY
    else -> SafetyReminderState.NO_ACTIVE_DEADLINE
}

/** Only uniquely identified plans can own an Android pending intent. */
internal fun validSafetyReminderIdentities(plans: List<SafetyPlan>): Boolean =
    plans.all { it.id.isNotBlank() } && plans.map { it.id }.toSet().size == plans.size

/** Invalidate old alarms and visible notices when a saved deadline or status changes. */
internal fun obsoleteSafetyReminderIds(previous: List<SafetyPlan>, current: List<SafetyPlan>): Set<String> {
    val byId = current.groupBy { it.id }
    return previous.filter { old ->
        val fresh = byId[old.id]?.singleOrNull()
        fresh == null || fresh.returnAt != old.returnAt || fresh.status != old.status
    }.mapTo(linkedSetOf()) { it.id }
}

internal enum class SafetyAlarmDecision { IGNORE, RESCHEDULE, DELIVER }

/** Never deliver an obsolete alarm or a warning before its actual time window. */
internal fun safetyAlarmDecision(plan: SafetyPlan, scheduledDeadline: Long, warning: Boolean, now: Long): SafetyAlarmDecision {
    if (plan.id.isBlank() || scheduledDeadline <= 0L || plan.returnAt != scheduledDeadline) return SafetyAlarmDecision.IGNORE
    return when (classifySafetyDeadline(plan, now)) {
        SafetyDeadlineStatus.INACTIVE, SafetyDeadlineStatus.NOT_SET -> SafetyAlarmDecision.IGNORE
        SafetyDeadlineStatus.UPCOMING -> SafetyAlarmDecision.RESCHEDULE
        SafetyDeadlineStatus.APPROACHING -> if (warning) SafetyAlarmDecision.DELIVER else SafetyAlarmDecision.RESCHEDULE
        SafetyDeadlineStatus.DUE_OR_OVERDUE -> if (warning) SafetyAlarmDecision.IGNORE else SafetyAlarmDecision.DELIVER
    }
}

/** Rounded-up remaining minutes, without overflowing on unusual clock values. */
internal fun safetyRemainingMinutes(plan: SafetyPlan, now: Long): Long? {
    if (plan.status != SafetyPlanStatus.ACTIVE) return null
    val deadline = plan.returnAt?.takeIf { it > 0L } ?: return null
    if (deadline <= now) return 0L
    val remaining = if (now < 0L && deadline > Long.MAX_VALUE + now) Long.MAX_VALUE else deadline - now
    return (remaining - 1L) / 60_000L + 1L
}

enum class SafetyDeadlineStatus {
    INACTIVE, NOT_SET, UPCOMING, APPROACHING, DUE_OR_OVERDUE
}

/** A local time comparison only; never infers an emergency or confirms someone's safety. */
fun classifySafetyDeadline(plan: SafetyPlan, now: Long): SafetyDeadlineStatus {
    if (plan.status != SafetyPlanStatus.ACTIVE) return SafetyDeadlineStatus.INACTIVE
    val deadline = plan.returnAt?.takeIf { it > 0L } ?: return SafetyDeadlineStatus.NOT_SET
    return when {
        deadline <= now -> SafetyDeadlineStatus.DUE_OR_OVERDUE
        now >= deadline - SAFETY_WARNING_WINDOW_MILLIS -> SafetyDeadlineStatus.APPROACHING
        else -> SafetyDeadlineStatus.UPCOMING
    }
}

fun overdueSafetyPlans(snapshot: SafetySnapshot, now: Long): List<SafetyPlan> =
    snapshot.plans.filter { classifySafetyDeadline(it, now) == SafetyDeadlineStatus.DUE_OR_OVERDUE }
        .sortedBy { it.returnAt }
