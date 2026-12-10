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

    @Test fun abbreviatedUuidIsRejected() {
        val file = File(folder.root, "restore-operation.state")
        file.writeText("1|1-1-1-1-1|COMMITTED")
        val journal = RestoreOperationJournal(folder.root)
        assertEquals(RestoreStartupDecision.JOURNAL_UNREADABLE, RestoreStartupPolicy.assess(journal))
        assertThrows(IOException::class.java) { journal.begin() }
    }

    @Test fun terminalOperationAllowsNewIdentifier() {
        val journal = RestoreOperationJournal(folder.root)
        val initial = journal.begin()
        journal.transition(initial, RestoreJournalPhase.ABORTED)
        assertNotEquals(initial.id, journal.begin().id)
    }
}
