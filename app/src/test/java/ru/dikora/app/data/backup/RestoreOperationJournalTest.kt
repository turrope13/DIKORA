package ru.dikora.app.data.backup

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RestoreOperationJournalTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun interruptedOperationSurvivesReopening() {
        val journal = RestoreOperationJournal(folder.root)
        val prepared = journal.transition(journal.begin(), RestoreJournalPhase.PREPARED)
        val applying = journal.transition(prepared, RestoreJournalPhase.APPLYING)
        val reopened = RestoreOperationJournal(folder.root)
        assertEquals(applying, reopened.read())
        assertTrue(reopened.read()!!.state.requiresRecovery)
        assertThrows(IllegalStateException::class.java) { reopened.begin() }
    }

    @Test fun staleTransitionCannotOverwriteCurrentState() {
        val journal = RestoreOperationJournal(folder.root)
        val initial = journal.begin()
        val prepared = journal.transition(initial, RestoreJournalPhase.PREPARED)
        assertThrows(IllegalStateException::class.java) {
            journal.transition(initial, RestoreJournalPhase.ABORTED)
        }
        assertEquals(prepared, journal.read())
    }

    @Test fun corruptedJournalCannotBeSilentlyReplaced() {
        val file = File(folder.root, "restore-operation.state")
        file.writeText("corrupted")
        val journal = RestoreOperationJournal(folder.root)
        assertThrows(IOException::class.java) { journal.begin() }
        assertEquals("corrupted", file.readText())
    }

    @Test fun orphanedPendingJournalBlocksStartupAndNewRestore() {
        val pending = File(folder.root, "restore-operation.state.new")
        pending.writeText("interrupted")
        val journal = RestoreOperationJournal(folder.root)
        assertEquals(RestoreStartupDecision.JOURNAL_UNREADABLE, RestoreStartupPolicy.assess(journal))
        assertThrows(IOException::class.java) { journal.begin() }
        assertEquals("interrupted", pending.readText())
    }

    @Test fun symbolicJournalPathsBlockStartupWithoutTouchingTarget() {
        val target = File(folder.root, "unrelated.txt").apply { writeText("keep") }
        val dir = folder.newFolder("journal")
        val journal = RestoreOperationJournal(dir)
        for (suffix in listOf("", ".new", ".bak")) {
            val path = File(dir, "restore-operation.state" + suffix)
            java.nio.file.Files.createSymbolicLink(path.toPath(), target.toPath())
            assertEquals(RestoreStartupDecision.JOURNAL_UNREADABLE, RestoreStartupPolicy.assess(journal))
            assertThrows(IOException::class.java) { journal.begin() }
            assertTrue(java.nio.file.Files.isSymbolicLink(path.toPath()))
            assertEquals("keep", target.readText())
            java.nio.file.Files.delete(path.toPath())
        }
        val alias = File(folder.root, "alias")
        java.nio.file.Files.createSymbolicLink(alias.toPath(), dir.toPath())
        assertEquals(RestoreStartupDecision.JOURNAL_UNREADABLE, RestoreStartupPolicy.assess(RestoreOperationJournal(alias)))
    }

    @Test fun abbreviatedUuidIsRejected() {
        val file = File(folder.root, "restore-operation.state")
        file.writeText("1|1-1-1-1-1|COMMITTED")
        val journal = RestoreOperationJournal(folder.root)
        assertEquals(RestoreStartupDecision.JOURNAL_UNREADABLE, RestoreStartupPolicy.assess(journal))
        assertThrows(IOException::class.java) { journal.begin() }
    }

    @Test fun interruptedPreparationCanBeExplicitlyAbortedWithoutDeletingOtherFiles() {
        for (prepared in listOf(false, true)) {
            val directory = folder.newFolder()
            val unrelated = File(directory, "user-data.txt").apply { writeText("keep") }
            val journal = RestoreOperationJournal(directory)
            val original = journal.begin()
            val expected = if (prepared) journal.transition(original, RestoreJournalPhase.PREPARED) else original
            val assessment = RestoreStartupPolicy.inspect(journal)
            assertEquals(RestoreStartupDecision.PREPARATION_INTERRUPTED, assessment.decision)
            assertEquals(expected, assessment.record)
            val aborted = RestoreStartupPolicy.abortInterruptedPreparation(journal, assessment)
            assertEquals(RestoreJournalPhase.ABORTED, aborted.state)
            assertEquals(expected.id, aborted.id)
            assertEquals(aborted, journal.read())
            assertEquals("keep", unrelated.readText())
            assertEquals(RestoreStartupDecision.NO_PENDING_OPERATION, RestoreStartupPolicy.assess(journal))
        }
    }

    @Test fun staleStartupAssessmentCannotAbortApplyingOperation() {
        val journal = RestoreOperationJournal(folder.root)
        val prepared = journal.transition(journal.begin(), RestoreJournalPhase.PREPARED)
        val assessment = RestoreStartupPolicy.inspect(journal)
        val applying = journal.transition(prepared, RestoreJournalPhase.APPLYING)
        assertThrows(IllegalStateException::class.java) {
            RestoreStartupPolicy.abortInterruptedPreparation(journal, assessment)
        }
        assertEquals(applying, journal.read())
        assertEquals(RestoreStartupDecision.RECOVERY_REQUIRED, RestoreStartupPolicy.assess(journal))
    }

    @Test fun recoveryAndUnreadableJournalNeverAuthorizePreparationAbort() {
        val journal = RestoreOperationJournal(folder.root)
        val prepared = journal.transition(journal.begin(), RestoreJournalPhase.PREPARED)
        val applying = journal.transition(prepared, RestoreJournalPhase.APPLYING)
        assertThrows(IllegalArgumentException::class.java) {
            RestoreStartupPolicy.abortInterruptedPreparation(journal, RestoreStartupPolicy.inspect(journal))
        }
        assertEquals(applying, journal.read())
        val file = File(folder.root, "restore-operation.state")
        file.writeText("broken")
        assertThrows(IllegalArgumentException::class.java) {
            RestoreStartupPolicy.abortInterruptedPreparation(journal, RestoreStartupPolicy.inspect(journal))
        }
        assertEquals("broken", file.readText())
    }

    @Test fun terminalOperationAllowsNewIdentifier() {
        val journal = RestoreOperationJournal(folder.root)
        val initial = journal.begin()
        journal.transition(initial, RestoreJournalPhase.ABORTED)
        assertNotEquals(initial.id, journal.begin().id)
    }
}
