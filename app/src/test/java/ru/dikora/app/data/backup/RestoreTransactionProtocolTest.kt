package ru.dikora.app.data.backup

import java.util.UUID
import org.junit.Assert.*
import org.junit.Test

class RestoreTransactionProtocolTest {
    private val id = UUID.randomUUID()
    private fun input(phase: RestoreJournalPhase) = RestoreProtocolInput(
        RestoreOperationJournal.Record(id, phase),
        RestoreCheckpointEvidence(id, RestoreCheckpointRole.BASELINE, RestoreCheckpointVerification(true)),
        RestoreCheckpointEvidence(id, RestoreCheckpointRole.CANDIDATE, RestoreCheckpointVerification(true)),
        exclusiveIsolationProven = true
    )

    @Test fun missingIsolationAndWrongOperationCannotAuthorizeApply() {
        val prepared = input(RestoreJournalPhase.PREPARED)
        assertEquals(RestoreProtocolAction.HOLD, nextRestoreAction(prepared.copy(exclusiveIsolationProven = false)))
        assertEquals(RestoreProtocolAction.HOLD, nextRestoreAction(prepared.copy(baseline = prepared.baseline?.copy(operationId = UUID.randomUUID()))))
        assertEquals(RestoreProtocolAction.HOLD, nextRestoreAction(prepared.copy(candidate = prepared.baseline)))
        assertEquals(RestoreProtocolAction.HOLD, nextRestoreAction(prepared.copy(candidate = null)))
    }

    @Test fun normalProgressPersistsApplyingBeforeAnyMutation() {
        assertEquals(RestoreProtocolAction.RECORD_PREPARED, nextRestoreAction(input(RestoreJournalPhase.PREPARING)))
        assertEquals(RestoreProtocolAction.RECORD_APPLYING, nextRestoreAction(input(RestoreJournalPhase.PREPARED)))
        assertEquals(RestoreProtocolAction.APPLY_CANDIDATE, nextRestoreAction(input(RestoreJournalPhase.APPLYING)))
        assertEquals(RestoreProtocolAction.RECORD_COMMITTED, nextRestoreAction(input(RestoreJournalPhase.APPLYING).copy(liveResult = RestoreLiveResult.VERIFIED,
            liveEvidence = RestoreLiveEvidence(id, RestoreCheckpointRole.CANDIDATE))))
    }

    @Test fun restartNeverReplaysCandidateOrTrustsOldLiveVerification() {
        val applying = input(RestoreJournalPhase.APPLYING).copy(recoveringAfterRestart = true, liveResult = RestoreLiveResult.VERIFIED)
        assertEquals(RestoreProtocolAction.RECORD_ROLLING_BACK, nextRestoreAction(applying))
        assertEquals(RestoreProtocolAction.ABORT_PREPARATION, nextRestoreAction(input(RestoreJournalPhase.PREPARED).copy(recoveringAfterRestart = true)))
    }

    @Test fun failedApplyAndMissingBaselineHaveDifferentRecoveryPaths() {
        val applying = input(RestoreJournalPhase.APPLYING).copy(liveResult = RestoreLiveResult.FAILED_OR_UNCERTAIN)
        assertEquals(RestoreProtocolAction.RECORD_ROLLING_BACK, nextRestoreAction(applying))
        assertEquals(RestoreProtocolAction.RECORD_RECOVERY_REQUIRED, nextRestoreAction(applying.copy(baseline = null)))
        assertEquals(RestoreProtocolAction.HOLD, nextRestoreAction(input(RestoreJournalPhase.RECOVERY_REQUIRED).copy(baseline = null)))
    }

    @Test fun rollbackMustBeVerifiedBeforeTerminalState() {
        val rollback = input(RestoreJournalPhase.ROLLING_BACK)
        assertEquals(RestoreProtocolAction.RESTORE_BASELINE, nextRestoreAction(rollback))
        assertEquals(RestoreProtocolAction.RECORD_ROLLED_BACK, nextRestoreAction(rollback.copy(liveResult = RestoreLiveResult.VERIFIED,
            liveEvidence = RestoreLiveEvidence(id, RestoreCheckpointRole.BASELINE))))
        assertEquals(RestoreProtocolAction.RECORD_RECOVERY_REQUIRED, nextRestoreAction(rollback.copy(liveResult = RestoreLiveResult.FAILED_OR_UNCERTAIN)))
        assertEquals(RestoreProtocolAction.RESTORE_BASELINE, nextRestoreAction(rollback.copy(liveResult = RestoreLiveResult.VERIFIED, recoveringAfterRestart = true)))
    }

    @Test fun candidateCommitRejectsMissingWrongOperationAndWrongRoleEvidence() {
        val applying = input(RestoreJournalPhase.APPLYING).copy(liveResult = RestoreLiveResult.VERIFIED)
        for (invalid in listOf(null, RestoreLiveEvidence(UUID.randomUUID(), RestoreCheckpointRole.CANDIDATE),
            RestoreLiveEvidence(id, RestoreCheckpointRole.BASELINE))) {
            assertEquals(RestoreProtocolAction.RECORD_ROLLING_BACK,
                nextRestoreAction(applying.copy(liveEvidence = invalid)))
        }
    }

    @Test fun rollbackCannotFinishWithCandidateEvidence() {
        val rollback = input(RestoreJournalPhase.ROLLING_BACK).copy(liveResult = RestoreLiveResult.VERIFIED)
        for (invalid in listOf(null, RestoreLiveEvidence(UUID.randomUUID(), RestoreCheckpointRole.BASELINE),
            RestoreLiveEvidence(id, RestoreCheckpointRole.CANDIDATE))) {
            assertEquals(RestoreProtocolAction.RECORD_RECOVERY_REQUIRED,
                nextRestoreAction(rollback.copy(liveEvidence = invalid)))
        }
    }

    @Test fun contradictoryUnattemptedEvidenceCannotAuthorizeMutation() {
        val evidence = RestoreLiveEvidence(id, RestoreCheckpointRole.CANDIDATE)
        assertEquals(RestoreProtocolAction.HOLD,
            nextRestoreAction(input(RestoreJournalPhase.PREPARED).copy(liveEvidence = evidence)))
        assertEquals(RestoreProtocolAction.RECORD_ROLLING_BACK,
            nextRestoreAction(input(RestoreJournalPhase.APPLYING).copy(liveEvidence = evidence)))
        assertEquals(RestoreProtocolAction.RECORD_RECOVERY_REQUIRED,
            nextRestoreAction(input(RestoreJournalPhase.ROLLING_BACK).copy(liveEvidence = evidence)))
    }

    @Test fun everySuggestedJournalTransitionIsLegal() {
        for (phase in RestoreJournalPhase.entries) {
            for (live in RestoreLiveResult.entries) {
                for (restart in listOf(false, true)) {
                    for (baseline in listOf(false, true)) {
                        for (candidate in listOf(false, true)) {
                            val original = input(phase)
                            val next = nextRestoreAction(original.copy(
                                baseline = original.baseline.takeIf { baseline },
                                candidate = original.candidate.takeIf { candidate },
                                liveResult = live, recoveringAfterRestart = restart
                            )).targetPhase()
                            if (next != null) assertTrue("$phase -> $next", phase.canTransitionTo(next))
                        }
                    }
                }
            }
        }
    }
}
