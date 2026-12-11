package ru.dikora.app.data.gear

data class GearKitHealth(
    val kitId: String,
    val totalReferences: Int,
    val missingItemIds: Set<String>,
    val repairItemIds: Set<String>,
    val wornItemIds: Set<String>,
    val outOfStockItemIds: Set<String> = emptySet()
) {
    val attentionItemIds: Set<String> get() = missingItemIds + repairItemIds + wornItemIds + outOfStockItemIds
    val knownIssueFreeReferences: Int get() = totalReferences - attentionItemIds.size
    val status: GearKitStatus get() = when {
        totalReferences == 0 -> GearKitStatus.EMPTY
        attentionItemIds.isNotEmpty() -> GearKitStatus.NEEDS_ATTENTION
        else -> GearKitStatus.NO_RECORDED_ISSUES
    }
    val hasNoKnownConditionIssues: Boolean get() = status == GearKitStatus.NO_RECORDED_ISSUES
}

enum class GearKitStatus { EMPTY, NEEDS_ATTENTION, NO_RECORDED_ISSUES }

data class GearInventoryAnalytics(
    val distinctItems: Int,
    val totalUnits: Long,
    val unitsByCondition: Map<GearCondition, Long>,
    val repairItems: List<GearItem>,
    val wornItems: List<GearItem>,
    val kits: List<GearKitHealth>,
    val excludedItemIds: Set<String> = emptySet(),
    val excludedKitIds: Set<String> = emptySet()
)

/** Local inventory summary; condition labels are user records, not a safety certification. */
fun analyzeGearInventory(snapshot: GearSnapshot): GearInventoryAnalytics {
    val itemGroups = snapshot.items.distinct().groupBy { it.id }
    val items = itemGroups.values.mapNotNull { rows ->
        rows.singleOrNull()?.takeIf { it.id.isNotBlank() && it.quantity >= 0 }
    }
    val byId = items.associateBy { it.id }
    val kitGroups = snapshot.kits.distinct().groupBy { it.id }
    val confirmedKits = kitGroups.values.mapNotNull { rows ->
        rows.singleOrNull()?.takeIf { it.id.isNotBlank() }
    }
    val kits = confirmedKits.map { kit ->
        val ids = kit.itemIds.toSet()
        GearKitHealth(
            kit.id, ids.size, ids - byId.keys,
            ids.filter { byId[it]?.condition == GearCondition.REPAIR }.toSet(),
            ids.filter { byId[it]?.condition == GearCondition.WORN }.toSet(),
            ids.filter { byId[it]?.quantity == 0 }.toSet()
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
        kits,
        itemGroups.keys - byId.keys,
        kitGroups.keys - confirmedKits.mapTo(hashSetOf()) { it.id }
    )
}
