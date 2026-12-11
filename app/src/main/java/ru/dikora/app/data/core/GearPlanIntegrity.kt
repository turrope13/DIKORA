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
    kitItems.values.sumOf { it.count { id -> id.isBlank() || id !in itemIds }.toLong() },
    planKits?.values?.sumOf { it.count { id -> id.isBlank() || id !in kitItems }.toLong() },
    planKits?.values?.count { it.any { id -> id.isBlank() || id !in kitItems } },
    kitItems.values.count { it.isEmpty() }
)
