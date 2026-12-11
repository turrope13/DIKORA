package ru.dikora.app.data.core
import org.junit.Assert.*
import org.junit.Test
class WorkspaceDensityTest {
    @Test fun unknownDensityDefaultsToStandard() {
        assertEquals(WorkspaceDensity.STANDARD, decodeWorkspaceDensity(null))
        assertEquals(WorkspaceDensity.STANDARD, decodeWorkspaceDensity("unknown"))
    }
    @Test fun allDensitiesRoundTrip() {
        WorkspaceDensity.entries.forEach { assertEquals(it, decodeWorkspaceDensity(it.name)) }
    }
    @Test fun dialogUsesActualContentWidthAndTextScale() {
        assertTrue(workspaceShortcutEditorStacked(280f, 1f))
        assertTrue(workspaceShortcutEditorStacked(400f, 1.3f))
        assertFalse(workspaceShortcutEditorStacked(400f, 1f))
        assertTrue(workspaceShortcutEditorStacked(Float.POSITIVE_INFINITY, 1f))
        assertTrue(workspaceShortcutEditorStacked(400f, 0f))
    }
    @Test fun textAccessibilityOverridesCompactDensity() {
        assertEquals(48, workspaceShortcutMinimumHeight(WorkspaceDensity.COMPACT, 1f))
        assertEquals(64, workspaceShortcutMinimumHeight(WorkspaceDensity.COMPACT, 1.3f))
        assertEquals(80, workspaceShortcutMinimumHeight(WorkspaceDensity.STANDARD, 2f))
        assertEquals(76, workspaceShortcutMinimumHeight(WorkspaceDensity.COMFORT, 1.5f))
        assertEquals(80, workspaceShortcutMinimumHeight(WorkspaceDensity.COMPACT, Float.NaN))
    }
    @Test fun minimumTargetsRemainAccessible() {
        assertTrue(WorkspaceDensity.entries.all { it.minimumHeight >= 48 })
        assertTrue(WorkspaceDensity.COMFORT.minimumHeight > WorkspaceDensity.STANDARD.minimumHeight)
    }
}
