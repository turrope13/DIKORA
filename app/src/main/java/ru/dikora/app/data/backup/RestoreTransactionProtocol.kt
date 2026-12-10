package ru.dikora.app.data.backup

import java.util.UUID

/** Evidence is scoped to one operation and one checkpoint role. */
internal enum class RestoreCheckpointRole { BASELINE, CANDIDATE }

internal data class RestoreCheckpointEvidence(
    val operationId: UUID,
    val role: RestoreCheckpointRole,
    val verification: RestoreCheckpointVerification
)

internal enum class RestoreProtocolAction {
    HOLD, ABORT_PREPARATION, RECORD_PREPARED, RECORD_APPLYING,
    APPLY_CANDIDATE, RECORD_COMMITTED, RECORD_ROLLING_BACK,
    RESTORE_BASELINE, RECORD_ROLLED_BACK, RECORD_RECOVERY_REQUIRED, FINISHED
}

internal enum class RestoreLiveResult { NOT_ATTEMPTED, VERIFIED, FAILED_OR_UNCERTAIN }

/**
 * Pure decision protocol, not an executor. The caller must independently prove isolation,
 * persist and reread journal transitions, and supply actual verification evidence.
 * After restart, APPLYING never authorizes replaying the candidate.
 */
internal data class RestoreProtocolInput(
    val record: RestoreOperationJournal.Record?,
    val baseline: RestoreCheckpointEvidence? = null,
    val candidate: RestoreCheckpointEvidence? = null,
    val exclusiveIsolationProven: Boolean = false,
    val recoveringAfterRestart: Boolean = false,
    val abortRequested: Boolean = false,
    val liveResult: RestoreLiveResult = RestoreLiveResult.NOT_ATTEMPTED
)

internal fun nextRestoreAction(input: RestoreProtocolInput): RestoreProtocolAction {
    val record = input.record ?: return RestoreProtocolAction.HOLD
    if (record.state.isTerminal) return RestoreProtocolAction.FINISHED
    if (!input.exclusiveIsolationProven) return RestoreProtocolAction.HOLD
    fun verified(evidence: RestoreCheckpointEvidence?, role: RestoreCheckpointRole): Boolean =
        evidence != null && evidence.operationId == record.id &&
            evidence.role == role && evidence.verification.verified
    val baselineOk = verified(input.baseline, RestoreCheckpointRole.BASELINE)
    val candidateOk = verified(input.candidate, RestoreCheckpointRole.CANDIDATE)
    return when (record.state) {
        RestoreJournalPhase.PREPARING, RestoreJournalPhase.PREPARED -> when {
            input.abortRequested || input.recoveringAfterRestart -> RestoreProtocolAction.ABORT_PREPARATION
            !baselineOk || !candidateOk -> RestoreProtocolAction.HOLD
            input.liveResult != RestoreLiveResult.NOT_ATTEMPTED -> RestoreProtocolAction.HOLD
            record.state == RestoreJournalPhase.PREPARING -> RestoreProtocolAction.RECORD_PREPARED
            else -> RestoreProtocolAction.RECORD_APPLYING
        }
        RestoreJournalPhase.APPLYING -> when {
            !baselineOk -> RestoreProtocolAction.RECORD_RECOVERY_REQUIRED
            input.recoveringAfterRestart || input.abortRequested ||
                input.liveResult == RestoreLiveResult.FAILED_OR_UNCERTAIN || !candidateOk ->
                RestoreProtocolAction.RECORD_ROLLING_BACK
            input.liveResult == RestoreLiveResult.VERIFIED -> RestoreProtocolAction.RECORD_COMMITTED
            else -> RestoreProtocolAction.APPLY_CANDIDATE
        }
        RestoreJournalPhase.ROLLING_BACK -> when {
            !baselineOk || input.liveResult == RestoreLiveResult.FAILED_OR_UNCERTAIN ->
                RestoreProtocolAction.RECORD_RECOVERY_REQUIRED
            input.liveResult == RestoreLiveResult.VERIFIED && !input.recoveringAfterRestart ->
                RestoreProtocolAction.RECORD_ROLLED_BACK
            else -> RestoreProtocolAction.RESTORE_BASELINE
        }
        RestoreJournalPhase.RECOVERY_REQUIRED -> if (baselineOk)
            RestoreProtocolAction.RECORD_ROLLING_BACK else RestoreProtocolAction.HOLD
        RestoreJournalPhase.COMMITTED, RestoreJournalPhase.ROLLED_BACK, RestoreJournalPhase.ABORTED ->
            RestoreProtocolAction.FINISHED
    }
}

/** Only journal-recording actions map to phase transitions. */
internal fun RestoreProtocolAction.targetPhase(): RestoreJournalPhase? = when (this) {
    RestoreProtocolAction.ABORT_PREPARATION -> RestoreJournalPhase.ABORTED
    RestoreProtocolAction.RECORD_PREPARED -> RestoreJournalPhase.PREPARED
    RestoreProtocolAction.RECORD_APPLYING -> RestoreJournalPhase.APPLYING
    RestoreProtocolAction.RECORD_COMMITTED -> RestoreJournalPhase.COMMITTED
    RestoreProtocolAction.RECORD_ROLLING_BACK -> RestoreJournalPhase.ROLLING_BACK
    RestoreProtocolAction.RECORD_ROLLED_BACK -> RestoreJournalPhase.ROLLED_BACK
    RestoreProtocolAction.RECORD_RECOVERY_REQUIRED -> RestoreJournalPhase.RECOVERY_REQUIRED
    else -> null
}
