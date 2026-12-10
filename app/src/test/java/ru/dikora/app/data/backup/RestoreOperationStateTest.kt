package ru.dikora.app.data.backup

import org.junit.Assert.*
import org.junit.Test

class RestoreOperationStateTest {
    @Test fun preparationCannotCommitDirectly() {
        assertFalse(RestoreJournalPhase.PREPARING.canTransitionTo(RestoreJournalPhase.COMMITTED))
        assertTrue(RestoreJournalPhase.PREPARED.canTransitionTo(RestoreJournalPhase.APPLYING))
    }

    @Test fun interruptedWritesRequireRecovery() {
        assertTrue(RestoreJournalPhase.APPLYING.requiresRecovery)
        assertTrue(RestoreJournalPhase.ROLLING_BACK.requiresRecovery)
        assertTrue(RestoreJournalPhase.RECOVERY_REQUIRED.requiresRecovery)
        assertFalse(RestoreJournalPhase.PREPARED.requiresRecovery)
        assertTrue(RestoreJournalPhase.RECOVERY_REQUIRED.canTransitionTo(RestoreJournalPhase.ROLLING_BACK))
        assertFalse(RestoreJournalPhase.RECOVERY_REQUIRED.canTransitionTo(RestoreJournalPhase.COMMITTED))
    }

    @Test fun terminalStatesCannotBeReopened() {
        for (state in RestoreJournalPhase.values().filter { it.isTerminal }) {
            assertFalse(state.requiresRecovery)
            for (next in RestoreJournalPhase.values()) assertFalse(state.canTransitionTo(next))
        }
    }
}
