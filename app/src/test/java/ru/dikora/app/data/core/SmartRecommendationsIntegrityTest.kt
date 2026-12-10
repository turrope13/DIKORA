package ru.dikora.app.data.core

import org.junit.Assert.*
import org.junit.Test

class SmartRecommendationsIntegrityTest {
    private val ready = WorkspaceHealth(WorkspaceModule.entries.associateWith { WorkspaceState.READY })

    @Test fun approachingAndMissingReturnTimesPrecedeOrdinaryTasks() {
        val tasks = smartTasks(1, 1, 1, 1, 1, approaching = 2, missingDeadline = 3)
        assertEquals(listOf(SmartTaskKind.RETURN_CHECK, SmartTaskKind.RETURN_APPROACHING,
            SmartTaskKind.RETURN_TIME_MISSING), tasks.take(3).map { it.kind })
        assertEquals(2, tasks[1].count!!)
        assertEquals(3, tasks[2].count!!)
    }

    @Test fun unknownSafetyCannotProduceStaleDeadlineAdvice() {
        val tasks = smartTasks(null, 0, 0, 0, 0, approaching = 5, missingDeadline = 3)
        assertEquals(listOf(SmartTaskKind.SAFETY_UNAVAILABLE), tasks.map { it.kind })
    }

    @Test fun negativeCountsMeanUnknownNotConfirmedEmpty() {
        assertEquals(4, smartTasks(-1, -1, -1, -1, -1).size)
        assertEquals(WorkspaceMode.SAFETY_REVIEW, deriveWorkspaceContext(true, null, true, 0, true, false, false).mode)
        assertEquals(WorkspaceMode.UNKNOWN, deriveWorkspaceContext(true, 0, true, -1, true, false, false).mode)
    }

    @Test fun blankOutingIdentityCannotBeResumedOrCreated() {
        assertEquals(HomeOutingMode.REVIEW, homeOutingMode(WorkspaceState.READY, listOf(" ")))
        val priorities = prioritizeHome(HomeContext(ready, 0, listOf(" "), emptyList(), emptyList(), null))
        assertEquals(HomeAction.CHECK_JOURNAL_SOURCE, priorities.first().action)
        assertFalse(priorities.any { it.action == HomeAction.RESUME_OUTING })
    }

    @Test fun degradedSafetyAndJournalRequireReview() {
        val health = WorkspaceHealth(mapOf(WorkspaceModule.SAFETY to WorkspaceState.DEGRADED,
            WorkspaceModule.JOURNAL to WorkspaceState.DEGRADED))
        assertEquals(listOf(HomeAction.CHECK_SAFETY_SOURCE, HomeAction.CHECK_JOURNAL_SOURCE),
            prioritizeHome(HomeContext(health, 0, listOf("a"), emptyList(), emptyList(), null)).map { it.action })
    }
}
