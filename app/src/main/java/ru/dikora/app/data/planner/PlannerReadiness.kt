package ru.dikora.app.data.planner

data class PlannerReadiness(
    val completedTasks: Int,
    val totalTasks: Int,
    val completedRequiredItems: Int,
    val totalRequiredItems: Int,
    val packedGear: Int,
    val totalGear: Int,
    val pendingRequiredItems: List<String>,
    val missingGearIds: Set<String>
) {
    val total: Int get() = totalTasks + totalRequiredItems + totalGear
    val completed: Int get() = completedTasks + completedRequiredItems + packedGear
    val percent: Int? get() = if (total == 0) null else (completed.toLong() * 100 / total).toInt()
    val isPreparationComplete: Boolean get() = total > 0 && completed == total && missingGearIds.isEmpty()
}

/** Checklist progress only, not a safety assessment. No storage or network side effects. */
fun assessPlannerReadiness(
    plan: PlannerPlan,
    expectedGearIds: Set<String>,
    availableGearIds: Set<String>,
    states: Map<PlannerGearPreparationKey, PlannerGearPreparationState>
): PlannerReadiness {
    val tasks = plan.checklist.filter { it.kind == PlannerChecklistKind.TASK }
    val required = plan.checklist.filter { it.kind == PlannerChecklistKind.REQUIRED_ITEM }
    val selected = states.filter { (key, state) -> key.planId == plan.id && state.isSelected }
        .keys.map { it.gearItemId }.toSet()
    val gear = expectedGearIds + selected
    val missing = gear - availableGearIds
    val packed = gear.count { id ->
        id in availableGearIds && states[PlannerGearPreparationKey(plan.id, id)]?.isPacked == true
    }
    return PlannerReadiness(
        tasks.count { it.isCompleted }, tasks.size,
        required.count { it.isCompleted }, required.size,
        packed, gear.size, required.filterNot { it.isCompleted }.map { it.title }, missing
    )
}
