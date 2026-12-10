package ru.dikora.app.data.core

import org.junit.Assert.*
import org.junit.Test

class WorkspaceContextTest {
    @Test fun safetyOverridesActiveOuting() {
        assertEquals(WorkspaceMode.SAFETY_REVIEW, deriveWorkspaceContext(true, 1, true, 1, true, true, true).mode)
        assertEquals(WorkspaceMode.SAFETY_REVIEW, deriveWorkspaceContext(false, null, true, 1, true, true, false).mode)
    }
    @Test fun ambiguousJournalDoesNotSuggestOuting() {
        assertEquals(WorkspaceMode.UNKNOWN, deriveWorkspaceContext(true, 0, true, 2, true, true, false).mode)
        assertEquals(WorkspaceMode.UNKNOWN, deriveWorkspaceContext(true, 0, false, 0, true, false, false).mode)
    }
    @Test fun activeOutingGetsFieldTools() {
        val context = deriveWorkspaceContext(true, 0, true, 1, true, true, true)
        assertEquals(WorkspaceMode.ACTIVE_OUTING, context.mode)
        assertTrue(WorkspaceShortcut.FIELD in context.shortcuts)
    }
    @Test fun distinguishesPreparationPlanningAndExplore() {
        assertEquals(WorkspaceMode.PREPARATION, deriveWorkspaceContext(true, 0, true, 0, true, true, true).mode)
        assertEquals(WorkspaceMode.PLANNING, deriveWorkspaceContext(true, 0, true, 0, true, true, false).mode)
        assertEquals(WorkspaceMode.EXPLORE, deriveWorkspaceContext(true, 0, true, 0, true, false, false).mode)
        assertEquals(WorkspaceMode.UNKNOWN, deriveWorkspaceContext(true, 0, true, 0, false, false, false).mode)
    }
}
