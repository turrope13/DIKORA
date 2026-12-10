package ru.dikora.app.data.core

import org.junit.Assert.*
import org.junit.Test

class WorkspaceHealthTest {
    @Test fun missingSourcesAreLoadingNotReady() {
        val health = WorkspaceHealth(emptyMap())
        assertEquals(WorkspaceModule.entries.size, health.loadingCount)
        assertEquals(0, health.readyCount)
        assertFalse(health.canUse(WorkspaceModule.JOURNAL))
        assertFalse(health.canUse())
    }

    @Test fun dependencyReadinessRequiresEverySource() {
        val health = WorkspaceHealth(mapOf(
            WorkspaceModule.JOURNAL to WorkspaceState.READY,
            WorkspaceModule.GEAR to WorkspaceState.DEGRADED,
            WorkspaceModule.SAFETY to WorkspaceState.UNAVAILABLE
        ))
        assertTrue(health.canUse(WorkspaceModule.JOURNAL))
        assertFalse(health.canUse(WorkspaceModule.JOURNAL, WorkspaceModule.GEAR))
        assertEquals(setOf(WorkspaceModule.GEAR, WorkspaceModule.SAFETY), health.attentionModules.toSet())
    }

    @Test fun failuresTakePriorityAndWarningsDoNotImplyReadiness() {
        assertEquals(WorkspaceState.UNAVAILABLE, workspaceState(false, true, true))
        assertEquals(WorkspaceState.LOADING, workspaceState(false, false, true))
        assertEquals(WorkspaceState.DEGRADED, workspaceState(true, false, true))
        assertEquals(WorkspaceState.READY, workspaceState(true, false))
    }
}
