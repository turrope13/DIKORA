package ru.dikora.app.data.core

import org.junit.Assert.*
import org.junit.Test

class GearPlanIntegrityTest {
    @Test fun countsMissingReferencesPerOwner() {
        val report = inspectGearPlanIntegrity(setOf("a"), mapOf("k" to setOf("a","b"), "j" to setOf("b")), mapOf("p" to setOf("k","x"), "q" to setOf("x")))
        assertEquals(2L, report.missingItemReferences)
        assertEquals(2L, report.missingKitReferences!!)
        assertEquals(2, report.affectedPlans!!)
    }
    @Test fun unavailablePlannerIsNotEmptyPlanner() {
        val report = inspectGearPlanIntegrity(emptySet(), mapOf("k" to emptySet()), null)
        assertNull(report.missingKitReferences)
        assertNull(report.affectedPlans)
        assertEquals(1, report.emptyKits)
    }
    @Test fun blankReferencesRemainUnresolvedEvenIfCatalogContainsBlankIds() {
        val report = inspectGearPlanIntegrity(
            setOf("", " ", "a"),
            mapOf("" to setOf("a"), "k" to setOf("", " ", "a")),
            mapOf("p" to setOf("", "k"))
        )
        assertEquals(2L, report.missingItemReferences)
        assertEquals(1L, report.missingKitReferences!!)
        assertEquals(1, report.affectedPlans!!)
    }

    @Test fun validReferencesHaveNoIssues() {
        val report = inspectGearPlanIntegrity(setOf("a"), mapOf("k" to setOf("a")), mapOf("p" to setOf("k")))
        assertEquals(0L, report.missingItemReferences)
        assertEquals(0L, report.missingKitReferences!!)
        assertEquals(0, report.affectedPlans!!)
    }
}
