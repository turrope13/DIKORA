package ru.dikora.app.data.gear

import org.junit.Assert.*
import org.junit.Test

class GearPackCalculatorTest {
    private fun item(id: String, quantity: Int) = GearItem(id, id, GearCategory.CAMPING, GearDirection.UNIVERSAL,
        null, null, null, null, GearCondition.GOOD, null, quantity, "", "", 1L, 1L)
    private fun kit(vararg ids: String) = GearKit("k", "Комплект", ids.toList(), false)

    @Test fun weightAndShortageUseRequestedQuantitiesNotInventoryTotals() {
        val estimate = estimateGearPack(kit("a", "b"), listOf(item("a", 2), item("b", 10)),
            mapOf("a" to GearPackInput(3, 500L), "b" to GearPackInput(2, 100L)))!!
        assertEquals(1700L, estimate.completeGrams!!)
        assertEquals(5L, estimate.units)
        assertEquals(1L, estimate.shortageUnits)
    }

    @Test fun missingWeightIsNotZeroAndExcludedItemNeedsNoWeight() {
        val partial = estimateGearPack(kit("a", "b"), listOf(item("a", 1), item("b", 1)),
            mapOf("a" to GearPackInput(1, 200L)))!!
        assertEquals(200L, partial.knownGrams)
        assertNull(partial.completeGrams)
        assertEquals(1, partial.unresolvedPositions)
        val complete = estimateGearPack(kit("a", "b"), listOf(item("a", 1), item("b", 1)),
            mapOf("a" to GearPackInput(1, 200L), "b" to GearPackInput(0, null)))!!
        assertEquals(200L, complete.completeGrams!!)
    }

    @Test fun duplicateReferencesDoNotDoubleCountAndConflictsRemainUnknown() {
        val a = item("a", 1)
        val estimate = estimateGearPack(kit("a", "a"), listOf(a, a.copy(quantity = 2)),
            mapOf("a" to GearPackInput(1, 100L)))!!
        assertEquals(1, estimate.lines.size)
        assertTrue(estimate.lines.single().ambiguous)
        assertNull(estimate.completeGrams)
        assertNull(estimate.lines.single().shortage)
    }

    @Test fun missingInventoryIsNotAssumedToBeZero() {
        val estimate = estimateGearPack(kit("a"), emptyList(), mapOf("a" to GearPackInput(1, 100L)))!!
        assertNull(estimate.completeGrams)
        assertNull(estimate.lines.single().available)
    }

    @Test fun invalidInventoryRowsCannotSupplyConditionOrQuantity() {
        val estimate = estimateGearPack(kit("a", ""), listOf(item("a", -1), item("", 5)),
            mapOf("a" to GearPackInput(1, 100L), "" to GearPackInput(1, 100L)))!!
        assertEquals(2, estimate.unresolvedPositions)
        assertNull(estimate.completeGrams)
        assertTrue(estimate.lines.all { it.available == null && it.condition == null })
    }

    @Test fun invalidInputsAreRejected() {
        assertNull(estimateGearPack(kit("a"), emptyList(), mapOf("a" to GearPackInput(-1, 100L))))
        assertNull(estimateGearPack(kit("a"), emptyList(), mapOf("a" to GearPackInput(1, -1L))))
        assertNull(estimateGearPack(kit("a"), emptyList(), mapOf("other" to GearPackInput(1, 100L))))
    }
}
