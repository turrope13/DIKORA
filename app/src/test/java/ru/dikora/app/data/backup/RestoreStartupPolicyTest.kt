package ru.dikora.app.data.backup

import org.junit.Assert.assertEquals
import org.junit.Test

class RestoreStartupPolicyTest {
    @Test fun everyStateHasSafeStartupDecision() {
        assertEquals(RestoreStartupDecision.NO_PENDING_OPERATION, RestoreStartupPolicy.classify(null))
        for (state in RestoreOperationState.values()) {
            val expected = when {
                state.isTerminal -> RestoreStartupDecision.NO_PENDING_OPERATION
                state.requiresRecovery -> RestoreStartupDecision.RECOVERY_REQUIRED
                else -> RestoreStartupDecision.PREPARATION_INTERRUPTED
            }
            assertEquals(state.name, expected, RestoreStartupPolicy.classify(state))
        }
    }
}
