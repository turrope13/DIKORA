package ru.dikora.app.data.gear

data class GearPackInput(val quantity: Int, val unitGrams: Long?)
data class GearPackLine(val id: String, val name: String, val available: Int?, val requested: Int,
    val unitGrams: Long?, val condition: GearCondition?, val ambiguous: Boolean) {
    val shortage: Int? get() = available?.let { (requested - it).coerceAtLeast(0) }
}
data class GearPackEstimate(val lines: List<GearPackLine>, val knownGrams: Long,
    val completeGrams: Long?, val units: Long, val shortageUnits: Long, val unresolvedPositions: Int)

/** Read-only estimate. A kit references inventory positions, not quantities to pack. */
fun estimateGearPack(kit: GearKit, inventory: List<GearItem>, inputs: Map<String, GearPackInput>): GearPackEstimate? {
    val ids = kit.itemIds.distinct()
    if (inputs.keys.any { it !in ids }) return null
    if (inputs.values.any { it.quantity !in 0..100_000 || (it.unitGrams != null && it.unitGrams !in 0L..100_000_000L) }) return null
    val byId = inventory.distinct().groupBy { it.id }
    val lines = ids.map { id ->
        val matches = byId[id].orEmpty()
        val item = matches.singleOrNull()?.takeIf { id.isNotBlank() && it.quantity >= 0 }
        val input = inputs[id] ?: GearPackInput(1, null)
        GearPackLine(id, item?.name ?: "Недоступная позиция", item?.quantity?.takeIf { it >= 0 },
            input.quantity, input.unitGrams, item?.condition, matches.size > 1 || id.isBlank())
    }
    var known = 0L
    for (line in lines) {
        val grams = line.unitGrams ?: continue
        val subtotal = grams * line.requested
        if (Long.MAX_VALUE - known < subtotal) return null
        known += subtotal
    }
    val unresolved = lines.count { it.requested > 0 && (it.available == null || it.unitGrams == null) }
    return GearPackEstimate(lines, known, known.takeIf { unresolved == 0 },
        lines.sumOf { it.requested.toLong() }, lines.sumOf { (it.shortage ?: 0).toLong() }, unresolved)
}
