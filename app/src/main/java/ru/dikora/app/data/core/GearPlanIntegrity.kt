package ru.dikora.app.data.core

data class GearPlanIntegrity(
    val missingItemReferences: Long,
    val missingKitReferences: Long?,
    val affectedPlans: Int?,
    val emptyKits: Int
)

/** Null plans means unavailable, not an empty planner. Counts references per owner. */
fun inspectGearPlanIntegrity(
    itemIds: Set<String>,
    kitItems: Map<String, Set<String>>,
    planKits: Map<String, Set<String>>?
): GearPlanIntegrity = GearPlanIntegrity(
    kitItems.values.sumOf { (it - itemIds).size.toLong() },
    planKits?.values?.sumOf { (it - kitItems.keys).size.toLong() },
    planKits?.values?.count { (it - kitItems.keys).isNotEmpty() },
    kitItems.values.count { it.isEmpty() }
)
