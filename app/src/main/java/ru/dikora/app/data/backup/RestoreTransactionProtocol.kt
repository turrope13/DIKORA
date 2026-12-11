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

/** A live readback is valid only for the operation and checkpoint role just applied. */
internal data class RestoreLiveEvidence(val operationId: UUID, val role: RestoreCheckpointRole)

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
    val liveResult: RestoreLiveResult = RestoreLiveResult.NOT_ATTEMPTED,
    val liveEvidence: RestoreLiveEvidence? = null
)

internal fun nextRestoreAction(input: RestoreProtocolInput): RestoreProtocolAction {
    val record = input.record ?: return RestoreProtocolAction.HOLD
    if (record.state.isTerminal) return RestoreProtocolAction.FINISHED
    if (!input.exclusiveIsolationProven) return RestoreProtocolAction.HOLD
    fun verified(evidence: RestoreCheckpointEvidence?, role: RestoreCheckpointRole): Boolean =
        evidence != null && evidence.operationId == record.id &&
            evidence.role == role && evidence.verification.verified
    fun liveVerified(role: RestoreCheckpointRole): Boolean =
        input.liveResult == RestoreLiveResult.VERIFIED &&
            input.liveEvidence == RestoreLiveEvidence(record.id, role)
    val unexpectedLiveEvidence = input.liveResult == RestoreLiveResult.NOT_ATTEMPTED && input.liveEvidence != null
    val baselineOk = verified(input.baseline, RestoreCheckpointRole.BASELINE)
    val candidateOk = verified(input.candidate, RestoreCheckpointRole.CANDIDATE)
    return when (record.state) {
        RestoreJournalPhase.PREPARING, RestoreJournalPhase.PREPARED -> when {
            input.abortRequested || input.recoveringAfterRestart -> RestoreProtocolAction.ABORT_PREPARATION
            !baselineOk || !candidateOk -> RestoreProtocolAction.HOLD
            input.liveResult != RestoreLiveResult.NOT_ATTEMPTED || unexpectedLiveEvidence -> RestoreProtocolAction.HOLD
            record.state == RestoreJournalPhase.PREPARING -> RestoreProtocolAction.RECORD_PREPARED
            else -> RestoreProtocolAction.RECORD_APPLYING
        }
        RestoreJournalPhase.APPLYING -> when {
            !baselineOk -> RestoreProtocolAction.RECORD_RECOVERY_REQUIRED
            input.recoveringAfterRestart || input.abortRequested ||
                input.liveResult == RestoreLiveResult.FAILED_OR_UNCERTAIN || !candidateOk ->
                RestoreProtocolAction.RECORD_ROLLING_BACK
            liveVerified(RestoreCheckpointRole.CANDIDATE) -> RestoreProtocolAction.RECORD_COMMITTED
            input.liveResult == RestoreLiveResult.VERIFIED || unexpectedLiveEvidence ->
                RestoreProtocolAction.RECORD_ROLLING_BACK
            else -> RestoreProtocolAction.APPLY_CANDIDATE
        }
        RestoreJournalPhase.ROLLING_BACK -> when {
            !baselineOk || input.liveResult == RestoreLiveResult.FAILED_OR_UNCERTAIN ->
                RestoreProtocolAction.RECORD_RECOVERY_REQUIRED
            input.recoveringAfterRestart -> RestoreProtocolAction.RESTORE_BASELINE
            liveVerified(RestoreCheckpointRole.BASELINE) -> RestoreProtocolAction.RECORD_ROLLED_BACK
            input.liveResult == RestoreLiveResult.VERIFIED || unexpectedLiveEvidence ->
                RestoreProtocolAction.RECORD_RECOVERY_REQUIRED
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
