package ru.dikora.app.data.core

import org.junit.Assert.*
import org.junit.Test

class HomePrioritiesTest {
    private val ready = WorkspaceHealth(WorkspaceModule.entries.associateWith { WorkspaceState.READY })
    @Test fun overdueReturnPrecedesActiveOutingAndPreparation() {
        val actions = prioritizeHome(HomeContext(ready, 2, listOf("outing"), listOf("plan"), listOf("plan"), null))
        assertEquals(listOf(HomeAction.CHECK_RETURN, HomeAction.RESUME_OUTING, HomeAction.PREPARE_TRIP), actions.map { it.action })
    }
    @Test fun ambiguousOutingsAreNotAutomaticallySelected() {
        val actions = prioritizeHome(HomeContext(ready, 0, listOf("a", "b"), emptyList(), emptyList(), null))
        assertEquals(HomeAction.RESOLVE_ACTIVE_OUTINGS, actions.first().action)
        assertNull(actions.first().targetId)
    }
    @Test fun unavailableSourcesDoNotProduceStaleRecommendations() {
        val health = WorkspaceHealth(mapOf(WorkspaceModule.SAFETY to WorkspaceState.UNAVAILABLE, WorkspaceModule.JOURNAL to WorkspaceState.UNAVAILABLE))
        val actions = prioritizeHome(HomeContext(health, 5, listOf("a"), listOf("p"), listOf("p"), "p"))
        assertEquals(listOf(HomeAction.CHECK_SAFETY_SOURCE, HomeAction.CHECK_JOURNAL_SOURCE), actions.map { it.action })
    }
    @Test fun outingCreationRequiresConfirmedEmptyJournal() {
        assertEquals(HomeOutingMode.LOADING, homeOutingMode(WorkspaceState.LOADING, emptyList()))
        assertEquals(HomeOutingMode.REVIEW, homeOutingMode(WorkspaceState.UNAVAILABLE, emptyList()))
        assertEquals(HomeOutingMode.REVIEW, homeOutingMode(WorkspaceState.DEGRADED, listOf("a")))
        assertEquals(HomeOutingMode.REVIEW, homeOutingMode(WorkspaceState.READY, listOf("a", "b")))
        assertEquals(HomeOutingMode.RESUME, homeOutingMode(WorkspaceState.READY, listOf("a")))
        assertEquals(HomeOutingMode.CREATE, homeOutingMode(WorkspaceState.READY, emptyList()))
    }

    @Test fun emptyReadyPlannerOffersCreation() {
        assertEquals(HomeAction.CREATE_PLAN, prioritizeHome(HomeContext(ready, 0, emptyList(), emptyList(), emptyList(), null)).single().action)
    }
}
