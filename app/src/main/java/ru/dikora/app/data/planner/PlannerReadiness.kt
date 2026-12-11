package ru.dikora.app.data.planner

import ru.dikora.app.data.gear.GearKit

data class PlannerReadiness(
    val completedTasks: Int,
    val totalTasks: Int,
    val completedRequiredItems: Int,
    val totalRequiredItems: Int,
    val packedGear: Int,
    val totalGear: Int,
    val pendingRequiredItems: List<String>,
    val missingGearIds: Set<String>,
    val invalidChecklistCount: Int = 0
) {
    val total: Int get() = totalTasks + totalRequiredItems + totalGear
    val completed: Int get() = completedTasks + completedRequiredItems + packedGear
    val percent: Int? get() = if (total == 0 || invalidChecklistCount > 0) null else (completed.toLong() * 100 / total).toInt()
    val isPreparationComplete: Boolean get() = total > 0 && completed == total && missingGearIds.isEmpty() && invalidChecklistCount == 0
}

/** Resolve references without silently accepting ambiguous or missing inventory rows. */
internal data class PlannerGearReferences(
    val expectedIds: Set<String>,
    val availableIds: Set<String>,
    val unresolvedKitIds: Set<String>
)

internal fun resolvePlannerGearReferences(plan: PlannerPlan, kits: List<GearKit>,
    itemIds: List<String>): PlannerGearReferences {
    val uniqueKits = kits.groupBy { it.id }.mapNotNull { (id, rows) ->
        rows.singleOrNull()?.takeIf { id.isNotBlank() }?.let { id to it }
    }.toMap()
    val requested = plan.gearKitIds.toSet()
    val expected = requested.flatMap { uniqueKits[it]?.itemIds.orEmpty() }.toSet()
    val available = itemIds.groupingBy { it }.eachCount().filter { (id, count) ->
        id.isNotBlank() && count == 1
    }.keys
    return PlannerGearReferences(expected, available, requested - uniqueKits.keys)
}

/** Checklist progress only, not a safety assessment. No storage or network side effects. */
fun assessPlannerReadiness(
    plan: PlannerPlan,
    expectedGearIds: Set<String>,
    availableGearIds: Set<String>,
    states: Map<PlannerGearPreparationKey, PlannerGearPreparationState>
): PlannerReadiness {
    val validChecklist = plan.checklist.groupBy { it.id }.values.mapNotNull { rows ->
        rows.singleOrNull()?.takeIf { it.id.isNotBlank() && it.title.isNotBlank() }
    }
    val invalidChecklistCount = plan.checklist.size - validChecklist.size
    val tasks = validChecklist.filter { it.kind == PlannerChecklistKind.TASK }
    val required = validChecklist.filter { it.kind == PlannerChecklistKind.REQUIRED_ITEM }
    val selected = states.filter { (key, state) -> key.planId == plan.id && state.isSelected }
        .keys.map { it.gearItemId }.toSet()
    val gear = expectedGearIds + selected
    val resolvedAvailable = availableGearIds.filterTo(hashSetOf()) { it.isNotBlank() }
    val missing = gear - resolvedAvailable
    val packed = gear.count { id ->
        id in resolvedAvailable && states[PlannerGearPreparationKey(plan.id, id)]?.isPacked == true
    }
    return PlannerReadiness(
        tasks.count { it.isCompleted }, tasks.size,
        required.count { it.isCompleted }, required.size,
        packed, gear.size, required.filterNot { it.isCompleted }.map { it.title }, missing, invalidChecklistCount
    )
}
