package ru.dikora.app.data.core

import org.junit.Assert.*
import org.junit.Test

class WorkspaceCustomizationTest {
    @Test fun reorderMovesExactlyOneItemWithoutChangingMembership() {
        val items = defaultWorkspaceShortcuts
        val moved = moveWorkspaceShortcut(items, 1, -1)
        assertEquals(listOf(items[1], items[0], items[2], items[3]), moved)
        assertEquals(items, moveWorkspaceShortcut(moved, 0, 1))
        assertEquals(items.toSet(), moved.toSet())
    }

    @Test fun invalidReorderKeepsOriginalOrder() {
        val items = defaultWorkspaceShortcuts
        assertEquals(items, moveWorkspaceShortcut(items, 0, -1))
        assertEquals(items, moveWorkspaceShortcut(items, items.lastIndex, 1))
        assertEquals(items, moveWorkspaceShortcut(items, -1, 1))
        assertEquals(items, moveWorkspaceShortcut(items, 1, 2))
    }

    @Test fun columnsAdaptToActualAvailableWidth() {
        assertEquals(1, workspaceShortcutColumns(280f, 1f, WorkspaceDensity.STANDARD))
        assertEquals(2, workspaceShortcutColumns(360f, 1f, WorkspaceDensity.STANDARD))
        assertEquals(3, workspaceShortcutColumns(700f, 1f, WorkspaceDensity.STANDARD))
    }

    @Test fun accessibilityAndComfortOverrideWideLayouts() {
        assertEquals(1, workspaceShortcutColumns(700f, 1.3f, WorkspaceDensity.STANDARD))
        assertEquals(1, workspaceShortcutColumns(700f, 1f, WorkspaceDensity.COMFORT))
        assertEquals(1, workspaceShortcutColumns(Float.NaN, 1f, WorkspaceDensity.STANDARD))
    }
}
