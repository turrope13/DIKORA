package ru.dikora.app.data.backup

import java.util.UUID
import java.util.concurrent.CancellationException
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Experimental adapter contract. No production implementation exists.
 * The caller owns exclusive access for the entire call and must keep live
 * stores closed if the result is blocked or recovery is required.
 */
internal interface RestoreExecutionSession {
    val operationId: UUID
    fun isolationStillHeld(): Boolean
    fun verifyCheckpoint(role: RestoreCheckpointRole): RestoreCheckpointVerification
    fun applyCheckpoint(role: RestoreCheckpointRole)
    fun verifyLiveAgainst(role: RestoreCheckpointRole): Boolean
}

internal sealed interface RestoreExecutionOutcome {
    data class Terminal(val record: RestoreOperationJournal.Record) : RestoreExecutionOutcome
    data class Blocked(val reason: String) : RestoreExecutionOutcome
}

/** Experimental synchronous coordinator. Run on a worker thread with an isolated session. */
internal class RestoreTransactionCoordinator(private val journal: RestoreOperationJournal) {
    fun execute(session: RestoreExecutionSession, recoverInterrupted: Boolean = true): RestoreExecutionOutcome {
        // Reject concurrent and reentrant calls even across coordinator instances.
        // This is supplementary to the caller's exclusive store isolation.
        if (!executing.compareAndSet(false, true))
            return RestoreExecutionOutcome.Blocked("Another restore execution is active")
        try {
            return executeAdmitted(session, recoverInterrupted)
        } finally {
            executing.set(false)
        }
    }

    private fun executeAdmitted(session: RestoreExecutionSession, recoverInterrupted: Boolean): RestoreExecutionOutcome {
        var enteredApplying = false
        try {
            repeat(8) {
                val record = journal.read() ?: return RestoreExecutionOutcome.Blocked("Missing journal")
                if (record.id != session.operationId) return RestoreExecutionOutcome.Blocked("Operation mismatch")
                if (record.state.isTerminal) return RestoreExecutionOutcome.Terminal(record)
                if (!session.isolationStillHeld()) return RestoreExecutionOutcome.Blocked("Isolation not confirmed")
                // An existing APPLYING record is never replayed, even if a caller requests a fresh execution.
                val recovery = recoverInterrupted || (record.state == RestoreJournalPhase.APPLYING && !enteredApplying)
                val input = evidence(record, session, recovery)
                val action = nextRestoreAction(input)
                if (action == RestoreProtocolAction.HOLD) return RestoreExecutionOutcome.Blocked("Required evidence unavailable")

                val next = when (action) {
                    RestoreProtocolAction.APPLY_CANDIDATE, RestoreProtocolAction.RESTORE_BASELINE -> {
                        val role = if (action == RestoreProtocolAction.APPLY_CANDIDATE)
                            RestoreCheckpointRole.CANDIDATE else RestoreCheckpointRole.BASELINE
                        if (!session.isolationStillHeld() || journal.read() != record)
                            return RestoreExecutionOutcome.Blocked("Operation changed before mutation")
                        val verified = try {
                            session.applyCheckpoint(role)
                            session.isolationStillHeld() && session.verifyLiveAgainst(role)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            false
                        }
                        if (!session.isolationStillHeld() || journal.read() != record)
                            return RestoreExecutionOutcome.Blocked("Isolation or journal changed during mutation")
                        // Only accept live verification from this invocation and this role.
                        nextRestoreAction(evidence(record, session, false).copy(
                            liveResult = if (verified) RestoreLiveResult.VERIFIED else RestoreLiveResult.FAILED_OR_UNCERTAIN,
                            liveEvidence = if (verified) RestoreLiveEvidence(session.operationId, role) else null
                        )).targetPhase()
                    }
                    else -> action.targetPhase()
                } ?: return RestoreExecutionOutcome.Blocked("No safe journal transition")

                if (!session.isolationStillHeld() || journal.read() != record)
                    return RestoreExecutionOutcome.Blocked("Operation changed before transition")
                val persisted = journal.transition(record, next)
                if (!session.isolationStillHeld() || journal.read() != persisted)
                    return RestoreExecutionOutcome.Blocked("Transition or isolation not confirmed")
                if (next == RestoreJournalPhase.APPLYING) enteredApplying = true
                if (next.isTerminal) return RestoreExecutionOutcome.Terminal(persisted)
                // Never loop on a failed rollback in the same attempt.
                if (next == RestoreJournalPhase.RECOVERY_REQUIRED)
                    return RestoreExecutionOutcome.Blocked("Manual recovery required")
            }
            return RestoreExecutionOutcome.Blocked("Transition limit reached")
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // An uncertain journal or adapter failure is not permission to continue.
            return RestoreExecutionOutcome.Blocked("Restore operation could not be confirmed")
        }
    }

    private companion object {
        val executing = AtomicBoolean(false)
    }

    private fun evidence(
        record: RestoreOperationJournal.Record,
        session: RestoreExecutionSession,
        recovery: Boolean
    ): RestoreProtocolInput {
        fun verify(role: RestoreCheckpointRole): RestoreCheckpointEvidence {
            val result = try {
                session.verifyCheckpoint(role)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                RestoreCheckpointVerification(false)
            }
            return RestoreCheckpointEvidence(record.id, role, result)
        }
        return RestoreProtocolInput(record, verify(RestoreCheckpointRole.BASELINE),
            verify(RestoreCheckpointRole.CANDIDATE), session.isolationStillHeld(), recovery)
    }
}
