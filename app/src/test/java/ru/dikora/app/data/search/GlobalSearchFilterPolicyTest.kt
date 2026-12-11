package ru.dikora.app.data.search

import org.junit.Assert.*
import org.junit.Test

class GlobalSearchFilterPolicyTest {
    @Test fun activeFacetRemainsVisibleAfterQueryChanges() {
        assertEquals(listOf("old", "new"), searchFacetChoices(listOf("new"), "old", 8))
        assertEquals(listOf("old"), searchFacetChoices(emptyList(), "old", 8))
    }

    @Test fun activeFacetOutsideCapDisplacesLastChoice() {
        assertEquals(listOf("d", "a", "b"), searchFacetChoices(listOf("a", "b", "c", "d"), "d", 3))
    }

    @Test fun normalFacetsAreDistinctAndBounded() {
        assertEquals(listOf("a", "b"), searchFacetChoices(listOf("a", "a", "b", "c"), null, 2))
        assertEquals(listOf("a", "b"), searchFacetChoices(listOf("a", "b", "c"), "b", 2))
    }

    @Test fun globalFailuresRemainVisibleForSpecificModule() {
        val messages = linkedMapOf(GlobalSearchModule.ALL to "global", GlobalSearchModule.MAP to "map",
            GlobalSearchModule.GEAR to "gear")
        assertEquals(messages, searchVisibleDiagnostics(messages, GlobalSearchModule.ALL))
        assertEquals(setOf(GlobalSearchModule.ALL, GlobalSearchModule.MAP),
            searchVisibleDiagnostics(messages, GlobalSearchModule.MAP).keys)
        assertEquals(setOf(GlobalSearchModule.ALL),
            searchVisibleDiagnostics(messages, GlobalSearchModule.JOURNAL).keys)
    }

    @Test fun truncationIsScopedToCurrentModule() {
        val limited = setOf(GlobalSearchModule.MAP)
        assertTrue(searchResultsLimited(limited, GlobalSearchModule.ALL))
        assertTrue(searchResultsLimited(limited, GlobalSearchModule.MAP))
        assertFalse(searchResultsLimited(limited, GlobalSearchModule.GEAR))
        assertFalse(searchResultsLimited(emptySet(), GlobalSearchModule.ALL))
    }
}
