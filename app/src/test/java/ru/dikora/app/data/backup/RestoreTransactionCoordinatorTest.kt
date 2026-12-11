package ru.dikora.app.data.backup

import java.util.UUID
import java.util.concurrent.CancellationException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RestoreTransactionCoordinatorTest {
    @get:Rule val folder = TemporaryFolder()

    private class FakeSession(
        override val operationId: UUID,
        val journal: RestoreOperationJournal
    ) : RestoreExecutionSession {
        var isolated = true
        var baselineValid = true
        var candidateValid = true
        var failCandidate = false
        var failRollback = false
        var cancelCandidate = false
        var loseIsolationOnCandidate = false
        var rejectCandidateLive = false
        var invalidateBaselineOnCandidate = false
        var live = RestoreCheckpointRole.BASELINE
        val writes = mutableListOf<RestoreCheckpointRole>()
        override fun isolationStillHeld() = isolated
        override fun verifyCheckpoint(role: RestoreCheckpointRole) = RestoreCheckpointVerification(
            if (role == RestoreCheckpointRole.BASELINE) baselineValid else candidateValid
        )
        override fun applyCheckpoint(role: RestoreCheckpointRole) {
            check(journal.read()?.state == if (role == RestoreCheckpointRole.CANDIDATE)
                RestoreJournalPhase.APPLYING else RestoreJournalPhase.ROLLING_BACK)
            writes += role
            live = role
            if (role == RestoreCheckpointRole.CANDIDATE) {
                if (loseIsolationOnCandidate) isolated = false
                if (invalidateBaselineOnCandidate) baselineValid = false
            }
            if (role == RestoreCheckpointRole.CANDIDATE && cancelCandidate) throw CancellationException()
            if (role == RestoreCheckpointRole.CANDIDATE && failCandidate) error("partial application")
            if (role == RestoreCheckpointRole.BASELINE && failRollback) error("partial rollback")
        }
        override fun verifyLiveAgainst(role: RestoreCheckpointRole) =
            live == role && !(role == RestoreCheckpointRole.CANDIDATE && rejectCandidateLive)
    }

    @Test fun confirmedApplicationCommits() {
        val journal = RestoreOperationJournal(folder.root)
        val session = FakeSession(journal.begin().id, journal)
        val outcome = RestoreTransactionCoordinator(journal).execute(session, recoverInterrupted = false)
        assertTrue(outcome is RestoreExecutionOutcome.Terminal)
        assertEquals(RestoreJournalPhase.COMMITTED, journal.read()?.state)
        assertEquals(listOf(RestoreCheckpointRole.CANDIDATE), session.writes)
    }

    @Test fun partialApplicationRollsBackBeforeReturning() {
        val journal = RestoreOperationJournal(folder.root)
        val session = FakeSession(journal.begin().id, journal).apply { failCandidate = true }
        RestoreTransactionCoordinator(journal).execute(session, recoverInterrupted = false)
        assertEquals(RestoreJournalPhase.ROLLED_BACK, journal.read()?.state)
        assertEquals(RestoreCheckpointRole.BASELINE, session.live)
        assertEquals(listOf(RestoreCheckpointRole.CANDIDATE, RestoreCheckpointRole.BASELINE), session.writes)
    }

    @Test fun failedRollbackDoesNotRetryInSameInvocation() {
        val journal = RestoreOperationJournal(folder.root)
        val session = FakeSession(journal.begin().id, journal).apply { failCandidate = true; failRollback = true }
        assertTrue(RestoreTransactionCoordinator(journal).execute(session, recoverInterrupted = false) is RestoreExecutionOutcome.Blocked)
        assertEquals(RestoreJournalPhase.RECOVERY_REQUIRED, journal.read()?.state)
        assertEquals(2, session.writes.size)
    }

    @Test fun existingApplyingRecordNeverReplaysCandidate() {
        val journal = RestoreOperationJournal(folder.root)
        val applying = journal.transition(journal.transition(journal.begin(), RestoreJournalPhase.PREPARED), RestoreJournalPhase.APPLYING)
        val reopened = RestoreOperationJournal(folder.root)
        val session = FakeSession(applying.id, reopened)
        RestoreTransactionCoordinator(reopened).execute(session, recoverInterrupted = false)
        assertEquals(listOf(RestoreCheckpointRole.BASELINE), session.writes)
        assertEquals(RestoreJournalPhase.ROLLED_BACK, reopened.read()?.state)
    }

    @Test fun cancellationLeavesApplyingForExplicitRecovery() {
        val journal = RestoreOperationJournal(folder.root)
        val session = FakeSession(journal.begin().id, journal).apply { cancelCandidate = true }
        assertThrows(CancellationException::class.java) {
            RestoreTransactionCoordinator(journal).execute(session, recoverInterrupted = false)
        }
        assertEquals(RestoreJournalPhase.APPLYING, journal.read()?.state)
        val reopened = RestoreOperationJournal(folder.root)
        val resumed = FakeSession(session.operationId, reopened)
        RestoreTransactionCoordinator(reopened).execute(resumed)
        assertEquals(listOf(RestoreCheckpointRole.BASELINE), resumed.writes)
        assertEquals(RestoreJournalPhase.ROLLED_BACK, reopened.read()?.state)
    }

    @Test fun invalidCheckpointBeforePreparationNeverWrites() {
        val journal = RestoreOperationJournal(folder.root)
        val record = journal.begin()
        val session = FakeSession(record.id, journal).apply { candidateValid = false }
        assertTrue(RestoreTransactionCoordinator(journal).execute(session, recoverInterrupted = false) is RestoreExecutionOutcome.Blocked)
        assertEquals(record, journal.read())
        assertTrue(session.writes.isEmpty())
        session.candidateValid = true
        session.baselineValid = false
        assertTrue(RestoreTransactionCoordinator(journal).execute(session, recoverInterrupted = false) is RestoreExecutionOutcome.Blocked)
        assertEquals(record, journal.read())
        assertTrue(session.writes.isEmpty())
    }

    @Test fun lostIsolationAfterCandidateNeverCommitsOrRollsBackWithoutIsolation() {
        val journal = RestoreOperationJournal(folder.root)
        val session = FakeSession(journal.begin().id, journal).apply { loseIsolationOnCandidate = true }
        assertTrue(RestoreTransactionCoordinator(journal).execute(session, recoverInterrupted = false) is RestoreExecutionOutcome.Blocked)
        assertEquals(RestoreJournalPhase.APPLYING, journal.read()?.state)
        assertEquals(listOf(RestoreCheckpointRole.CANDIDATE), session.writes)
    }

    @Test fun failedLiveVerificationRollsBackEvenWithoutApplyException() {
        val journal = RestoreOperationJournal(folder.root)
        val session = FakeSession(journal.begin().id, journal).apply { rejectCandidateLive = true }
        val outcome = RestoreTransactionCoordinator(journal).execute(session, recoverInterrupted = false)
        assertTrue(outcome is RestoreExecutionOutcome.Terminal)
        assertEquals(RestoreJournalPhase.ROLLED_BACK, journal.read()?.state)
        assertEquals(listOf(RestoreCheckpointRole.CANDIDATE, RestoreCheckpointRole.BASELINE), session.writes)
    }

    @Test fun baselineInvalidatedDuringApplicationRequiresRecovery() {
        val journal = RestoreOperationJournal(folder.root)
        val session = FakeSession(journal.begin().id, journal).apply { invalidateBaselineOnCandidate = true }
        assertTrue(RestoreTransactionCoordinator(journal).execute(session, recoverInterrupted = false) is RestoreExecutionOutcome.Blocked)
        assertEquals(RestoreJournalPhase.RECOVERY_REQUIRED, journal.read()?.state)
        assertEquals(listOf(RestoreCheckpointRole.CANDIDATE), session.writes)
    }

    @Test fun restartDuringPreparationAbortsWithoutApplying() {
        val journal = RestoreOperationJournal(folder.root)
        val record = journal.transition(journal.begin(), RestoreJournalPhase.PREPARED)
        val reopened = RestoreOperationJournal(folder.root)
        val session = FakeSession(record.id, reopened)
        assertTrue(RestoreTransactionCoordinator(reopened).execute(session) is RestoreExecutionOutcome.Terminal)
        assertEquals(RestoreJournalPhase.ABORTED, reopened.read()?.state)
        assertTrue(session.writes.isEmpty())
    }

    @Test fun concurrentCoordinatorCannotRollbackAnActiveApplication() {
        val journal = RestoreOperationJournal(folder.root)
        val record = journal.begin()
        val primary = FakeSession(record.id, journal)
        val competing = FakeSession(record.id, journal)
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val session = object : RestoreExecutionSession by primary {
            override fun applyCheckpoint(role: RestoreCheckpointRole) {
                entered.countDown()
                check(release.await(5, TimeUnit.SECONDS))
                primary.applyCheckpoint(role)
            }
        }
        val executor = Executors.newSingleThreadExecutor()
        try {
            val task = executor.submit<RestoreExecutionOutcome> {
                RestoreTransactionCoordinator(journal).execute(session, recoverInterrupted = false)
            }
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            assertEquals(RestoreJournalPhase.APPLYING, journal.read()?.state)
            assertTrue(RestoreTransactionCoordinator(journal).execute(competing) is RestoreExecutionOutcome.Blocked)
            assertTrue(competing.writes.isEmpty())
            release.countDown()
            assertTrue(task.get(5, TimeUnit.SECONDS) is RestoreExecutionOutcome.Terminal)
            assertEquals(RestoreJournalPhase.COMMITTED, journal.read()?.state)
        } finally {
            release.countDown()
            executor.shutdownNow()
        }
    }

    @Test fun reentrantExecutionCannotMutateDuringVerification() {
        val journal = RestoreOperationJournal(folder.root)
        val record = journal.begin()
        val primary = FakeSession(record.id, journal)
        val competing = FakeSession(record.id, journal)
        val session = object : RestoreExecutionSession by primary {
            override fun verifyCheckpoint(role: RestoreCheckpointRole): RestoreCheckpointVerification {
                assertTrue(RestoreTransactionCoordinator(journal).execute(competing) is RestoreExecutionOutcome.Blocked)
                return primary.verifyCheckpoint(role)
            }
        }
        assertTrue(RestoreTransactionCoordinator(journal).execute(session, recoverInterrupted = false) is RestoreExecutionOutcome.Terminal)
        assertTrue(competing.writes.isEmpty())
        assertEquals(listOf(RestoreCheckpointRole.CANDIDATE), primary.writes)
    }

    @Test fun cancellationReleasesAdmissionForAnotherOperation() {
        val journal = RestoreOperationJournal(folder.root)
        val cancelled = FakeSession(journal.begin().id, journal).apply { cancelCandidate = true }
        assertThrows(CancellationException::class.java) {
            RestoreTransactionCoordinator(journal).execute(cancelled, recoverInterrupted = false)
        }
        val resumed = FakeSession(cancelled.operationId, journal)
        assertTrue(RestoreTransactionCoordinator(journal).execute(resumed) is RestoreExecutionOutcome.Terminal)
        assertEquals(RestoreJournalPhase.ROLLED_BACK, journal.read()?.state)
    }

    @Test fun missingIsolationOrMismatchedOperationNeverWrites() {
        val journal = RestoreOperationJournal(folder.root)
        val record = journal.begin()
        val session = FakeSession(record.id, journal).apply { isolated = false }
        assertTrue(RestoreTransactionCoordinator(journal).execute(session, recoverInterrupted = false) is RestoreExecutionOutcome.Blocked)
        val wrong = FakeSession(UUID.randomUUID(), journal)
        assertTrue(RestoreTransactionCoordinator(journal).execute(wrong, recoverInterrupted = false) is RestoreExecutionOutcome.Blocked)
        assertEquals(record, journal.read())
        assertTrue(session.writes.isEmpty() && wrong.writes.isEmpty())
    }
}
