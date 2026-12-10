package ru.dikora.app.data.core

import org.junit.Assert.*
import org.junit.Test

class ReferenceResolutionTest {
    @Test fun missingAndAmbiguousReferencesAreReportedOnce() {
        assertEquals(setOf("missing", "duplicate"), unresolvedReferenceIds(
            listOf("valid", "missing", "missing", "duplicate"), listOf("valid", "duplicate", "duplicate")
        ))
    }

    @Test fun unrelatedDuplicatesDoNotInvalidateSelectedReferences() {
        assertTrue(unresolvedReferenceIds(listOf("valid"), listOf("valid", "other", "other")).isEmpty())
    }

    @Test fun ambiguousReferencesOverridePreparedStatus() {
        assertEquals(false, reviewEquipmentReferences(listOf("kit"), listOf("kit", "kit"), emptyList(), emptyList(), true))
    }
}
