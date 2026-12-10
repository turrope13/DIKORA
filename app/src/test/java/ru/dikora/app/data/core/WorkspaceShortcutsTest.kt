package ru.dikora.app.data.core

import org.junit.Assert.*
import org.junit.Test

class WorkspaceShortcutsTest {
    @Test fun defaultsForMissingOrUnknownPreferences() {
        assertEquals(defaultWorkspaceShortcuts, decodeWorkspaceShortcuts(null))
        assertEquals(defaultWorkspaceShortcuts, decodeWorkspaceShortcuts("UNKNOWN"))
    }
    @Test fun preservesOrderAndRemovesDuplicates() {
        assertEquals(listOf(WorkspaceShortcut.MAP, WorkspaceShortcut.GEAR), decodeWorkspaceShortcuts("MAP,UNKNOWN,MAP,GEAR"))
    }
    @Test fun everyPresetFitsWorkspaceAndRoundTrips() {
        WorkspacePreset.entries.forEach { preset ->
            assertTrue(preset.shortcuts.size in 1..6)
            assertEquals(preset.shortcuts.size, preset.shortcuts.distinct().size)
            assertEquals(preset.shortcuts, decodeWorkspaceShortcuts(preset.shortcuts.joinToString(",") { it.name }))
        }
    }
    @Test fun capsOversizedPreferences() {
        assertEquals(6, decodeWorkspaceShortcuts(WorkspaceShortcut.entries.joinToString(",") { it.name }).size)
    }
}
