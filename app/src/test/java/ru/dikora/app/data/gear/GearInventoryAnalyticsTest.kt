package ru.dikora.app.data.gear

import org.junit.Assert.*
import org.junit.Test

class GearInventoryAnalyticsTest {
    private fun item(id: String, condition: GearCondition, quantity: Int = 1) =
        GearItem(id, id, GearCategory.CAMPING, GearDirection.UNIVERSAL,
            null, null, null, null, condition, null, quantity, "", "Зелёный   чехол", 1L, 1L)

    @Test
    fun kitIssuesAndInventoryUnitsAreCountedSeparately() {
        val a = item("a", GearCondition.REPAIR, 3)
        val b = item("b", GearCondition.WORN, 2)
        val report = analyzeGearInventory(GearSnapshot(listOf(a, a, b), listOf(
            GearKit("k", "Комплект", listOf("a", "a", "b", "missing"), false)
        )))
        assertEquals(2, report.distinctItems)
        assertEquals(5L, report.totalUnits)
        assertEquals(3L, report.unitsByCondition[GearCondition.REPAIR])
        val kit = report.kits.single()
        assertEquals(3, kit.totalReferences)
        assertEquals(setOf("missing"), kit.missingItemIds)
        assertEquals(setOf("a"), kit.repairItemIds)
        assertEquals(setOf("b"), kit.wornItemIds)
        assertFalse(kit.hasNoKnownConditionIssues)
    }

    @Test
    fun conflictingRowsCannotMakeKitAppearHealthy() {
        val a = item("a", GearCondition.GOOD, 3)
        val report = analyzeGearInventory(GearSnapshot(listOf(a, a.copy(condition = GearCondition.REPAIR)),
            listOf(GearKit("k", "Комплект", listOf("a"), false))))
        assertEquals(0, report.distinctItems)
        assertEquals(0L, report.totalUnits)
        assertEquals(setOf("a"), report.excludedItemIds)
        assertEquals(setOf("a"), report.kits.single().missingItemIds)
        assertFalse(report.kits.single().hasNoKnownConditionIssues)
    }

    @Test
    fun conflictingKitsAndInvalidItemsAreDisclosed() {
        val kit = GearKit("k", "Комплект", listOf("a"), false)
        val report = analyzeGearInventory(GearSnapshot(listOf(
            item("a", GearCondition.GOOD, -1), item("", GearCondition.GOOD, 2)),
            listOf(kit, kit.copy(name = "Другой комплект"))))
        assertEquals(setOf("a", ""), report.excludedItemIds)
        assertEquals(setOf("k"), report.excludedKitIds)
        assertTrue(report.kits.isEmpty())
    }

    @Test
    fun identicalRowsRemainConfirmed() {
        val a = item("a", GearCondition.GOOD, 2)
        val kit = GearKit("k", "Комплект", listOf("a"), false)
        val report = analyzeGearInventory(GearSnapshot(listOf(a, a), listOf(kit, kit)))
        assertEquals(2L, report.totalUnits)
        assertTrue(report.excludedItemIds.isEmpty())
        assertTrue(report.excludedKitIds.isEmpty())
        assertTrue(report.kits.single().hasNoKnownConditionIssues)
    }

    @Test
    fun zeroStockItemRemainsRecordedButKitIsNotIssueFree() {
        val zero = item("zero", GearCondition.GOOD, 0)
        val available = item("available", GearCondition.GOOD, 2)
        val report = analyzeGearInventory(GearSnapshot(listOf(zero, available),
            listOf(GearKit("k", "Комплект", listOf("zero", "available"), false))))
        assertEquals(2, report.distinctItems)
        assertEquals(2L, report.totalUnits)
        val kit = report.kits.single()
        assertTrue(kit.missingItemIds.isEmpty())
        assertEquals(setOf("zero"), kit.outOfStockItemIds)
        assertFalse(kit.hasNoKnownConditionIssues)
    }

    @Test
    fun emptyKitIsNotMarkedIssueFree() {
        val report = analyzeGearInventory(GearSnapshot(emptyList(), listOf(GearKit("k", "Пустой", emptyList(), false))))
        assertFalse(report.kits.single().hasNoKnownConditionIssues)
    }

    @Test
    fun searchIncludesNormalizedNotes() {
        val a = item("a", GearCondition.GOOD)
        assertEquals(listOf(a), filterGear(listOf(a), query = "ЗЕЛЕНЫЙ чехол"))
    }
}
