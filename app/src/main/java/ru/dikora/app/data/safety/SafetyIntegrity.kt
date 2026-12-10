package ru.dikora.app.data.safety

data class SafetyIntegrityReport(
    val activePlans: Int,
    val missingDeadlines: Int,
    val approachingDeadlines: Int,
    val dueDeadlines: Int,
    val uncheckedItems: Int
)

fun inspectSafetyIntegrity(snapshot: SafetySnapshot, now: Long): SafetyIntegrityReport {
    val statuses = snapshot.plans.map { classifySafetyDeadline(it, now) }
    return SafetyIntegrityReport(
        statuses.count { it != SafetyDeadlineStatus.INACTIVE },
        statuses.count { it == SafetyDeadlineStatus.NOT_SET },
        statuses.count { it == SafetyDeadlineStatus.APPROACHING },
        statuses.count { it == SafetyDeadlineStatus.DUE_OR_OVERDUE },
        snapshot.checklists.sumOf { group -> group.items.count { !it.checked } }
    )
}
