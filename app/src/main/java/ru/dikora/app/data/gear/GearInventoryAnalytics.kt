package ru.dikora.app.data.gear

data class GearKitHealth(
    val kitId: String,
    val totalReferences: Int,
    val missingItemIds: Set<String>,
    val repairItemIds: Set<String>,
    val wornItemIds: Set<String>
) {
    val hasNoKnownConditionIssues: Boolean get() =
        totalReferences > 0 && missingItemIds.isEmpty() && repairItemIds.isEmpty() && wornItemIds.isEmpty()
}

data class GearInventoryAnalytics(
    val distinctItems: Int,
    val totalUnits: Long,
    val unitsByCondition: Map<GearCondition, Long>,
    val repairItems: List<GearItem>,
    val wornItems: List<GearItem>,
    val kits: List<GearKitHealth>
)

/** Local inventory summary; condition labels are user records, not a safety certification. */
fun analyzeGearInventory(snapshot: GearSnapshot): GearInventoryAnalytics {
    val items = snapshot.items.distinctBy { it.id }
    val byId = items.associateBy { it.id }
    val kits = snapshot.kits.distinctBy { it.id }.map { kit ->
        val ids = kit.itemIds.toSet()
        GearKitHealth(
            kit.id, ids.size, ids - byId.keys,
            ids.filter { byId[it]?.condition == GearCondition.REPAIR }.toSet(),
            ids.filter { byId[it]?.condition == GearCondition.WORN }.toSet()
        )
    }
    return GearInventoryAnalytics(
        items.size,
        items.sumOf { it.quantity.coerceAtLeast(0).toLong() },
        items.groupBy { it.condition }.mapValues { (_, group) ->
            group.sumOf { it.quantity.coerceAtLeast(0).toLong() }
        },
        items.filter { it.condition == GearCondition.REPAIR },
        items.filter { it.condition == GearCondition.WORN },
        kits
    )
}
