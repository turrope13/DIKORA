package ru.dikora.app.data.backup

import org.junit.Assert.*
import org.junit.Test

class RestoreOperationStateTest {
    @Test fun preparationCannotCommitDirectly() {
        assertFalse(RestoreOperationState.PREPARING.canTransitionTo(RestoreOperationState.COMMITTED))
        assertTrue(RestoreOperationState.PREPARED.canTransitionTo(RestoreOperationState.APPLYING))
    }

    @Test fun interruptedWritesRequireRecovery() {
        assertTrue(RestoreOperationState.APPLYING.requiresRecovery)
        assertTrue(RestoreOperationState.ROLLING_BACK.requiresRecovery)
        assertTrue(RestoreOperationState.RECOVERY_REQUIRED.requiresRecovery)
        assertFalse(RestoreOperationState.PREPARED.requiresRecovery)
        assertTrue(RestoreOperationState.RECOVERY_REQUIRED.canTransitionTo(RestoreOperationState.ROLLING_BACK))
        assertFalse(RestoreOperationState.RECOVERY_REQUIRED.canTransitionTo(RestoreOperationState.COMMITTED))
    }

    @Test fun terminalStatesCannotBeReopened() {
        for (state in RestoreOperationState.values().filter { it.isTerminal }) {
            assertFalse(state.requiresRecovery)
            for (next in RestoreOperationState.values()) assertFalse(state.canTransitionTo(next))
        }
    }
}
