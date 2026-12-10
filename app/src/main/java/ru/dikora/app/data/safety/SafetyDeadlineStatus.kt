package ru.dikora.app.data.safety

internal const val SAFETY_WARNING_WINDOW_MILLIS = 30 * 60 * 1000L

internal enum class SafetyAlarmDecision { IGNORE, RESCHEDULE, DELIVER }

/** Never deliver an obsolete alarm or a warning before its actual time window. */
internal fun safetyAlarmDecision(plan: SafetyPlan, scheduledDeadline: Long, warning: Boolean, now: Long): SafetyAlarmDecision {
    if (plan.returnAt != scheduledDeadline) return SafetyAlarmDecision.IGNORE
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
