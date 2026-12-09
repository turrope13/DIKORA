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

    fun classify(state: RestoreJournalPhase?): RestoreStartupDecision = when (state) {
        null, RestoreJournalPhase.COMMITTED, RestoreJournalPhase.ROLLED_BACK,
        RestoreJournalPhase.ABORTED -> RestoreStartupDecision.NO_PENDING_OPERATION
        RestoreJournalPhase.PREPARING, RestoreJournalPhase.PREPARED ->
            RestoreStartupDecision.PREPARATION_INTERRUPTED
        RestoreJournalPhase.APPLYING, RestoreJournalPhase.ROLLING_BACK,
        RestoreJournalPhase.RECOVERY_REQUIRED -> RestoreStartupDecision.RECOVERY_REQUIRED
    }
}
