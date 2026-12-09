package ru.dikora.app.data.backup

import java.io.IOException

/** Read-only startup assessment; never clears a journal or applies a payload. */
internal enum class RestoreStartupDecision {
    NO_PENDING_OPERATION, PREPARATION_INTERRUPTED, RECOVERY_REQUIRED, JOURNAL_UNREADABLE
}

internal object RestoreStartupPolicy {
    fun assess(journal: RestoreOperationJournal): RestoreStartupDecision = try {
        classify(journal.read()?.state)
    } catch (e: IOException) {
        RestoreStartupDecision.JOURNAL_UNREADABLE
    } catch (e: SecurityException) {
        RestoreStartupDecision.JOURNAL_UNREADABLE
    }

    fun classify(state: RestoreOperationState?): RestoreStartupDecision = when (state) {
        null, RestoreOperationState.COMMITTED, RestoreOperationState.ROLLED_BACK,
        RestoreOperationState.ABORTED -> RestoreStartupDecision.NO_PENDING_OPERATION
        RestoreOperationState.PREPARING, RestoreOperationState.PREPARED ->
            RestoreStartupDecision.PREPARATION_INTERRUPTED
        RestoreOperationState.APPLYING, RestoreOperationState.ROLLING_BACK,
        RestoreOperationState.RECOVERY_REQUIRED -> RestoreStartupDecision.RECOVERY_REQUIRED
    }
}
