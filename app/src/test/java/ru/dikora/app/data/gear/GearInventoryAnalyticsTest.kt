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
