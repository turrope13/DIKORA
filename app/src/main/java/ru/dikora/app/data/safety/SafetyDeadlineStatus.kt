package ru.dikora.app.data.safety

enum class SafetyDeadlineStatus {
    INACTIVE, NOT_SET, UPCOMING, APPROACHING, DUE_OR_OVERDUE
}

/** A local time comparison only; never infers an emergency or confirms someone's safety. */
fun classifySafetyDeadline(plan: SafetyPlan, now: Long): SafetyDeadlineStatus {
    if (plan.status != SafetyPlanStatus.ACTIVE) return SafetyDeadlineStatus.INACTIVE
    val deadline = plan.returnAt?.takeIf { it > 0L } ?: return SafetyDeadlineStatus.NOT_SET
    return when {
        deadline <= now -> SafetyDeadlineStatus.DUE_OR_OVERDUE
        now >= deadline - 30 * 60 * 1000L -> SafetyDeadlineStatus.APPROACHING
        else -> SafetyDeadlineStatus.UPCOMING
    }
}

fun overdueSafetyPlans(snapshot: SafetySnapshot, now: Long): List<SafetyPlan> =
    snapshot.plans.filter { classifySafetyDeadline(it, now) == SafetyDeadlineStatus.DUE_OR_OVERDUE }
        .sortedBy { it.returnAt }
