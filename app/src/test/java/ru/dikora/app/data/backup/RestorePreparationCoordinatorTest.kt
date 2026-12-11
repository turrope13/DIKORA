package ru.dikora.app.data.backup

import java.io.IOException
import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RestorePreparationCoordinatorTest {
    @get:Rule val folder = TemporaryFolder()

    private class Fixture(folder: TemporaryFolder) {
        val journal = RestoreOperationJournal(folder.newFolder("journal"))
        val snapshots = RestoreSnapshotStore(folder.newFolder("snapshots"), 100)
        val references = RestoreSnapshotReferenceStore(folder.newFolder("references"))
        val coordinator = RestorePreparationCoordinator(journal, snapshots, references)
    }

    private fun source(text: String = "old", name: String = "journal.bin") =
        RestoreSnapshotSource(name) { text.byteInputStream() }

    @Test fun preparationRequiresBothVerifiedReferencesBeforePrepared() {
        val f = Fixture(folder)
        val record = f.coordinator.prepare(listOf(source()), listOf(source("new")), { true })
        assertEquals(RestoreJournalPhase.PREPARED, record.state)
        assertEquals(record, f.journal.read())
        val pair = f.references.read(record.id)
        assertTrue(f.snapshots.verify(pair.baseline).verified)
        assertTrue(f.snapshots.verify(pair.candidate).verified)
    }

    @Test fun mismatchedLogicalFilesOrMissingIsolationDoNotBegin() {
        val f = Fixture(folder)
        assertThrows(IllegalArgumentException::class.java) {
            f.coordinator.prepare(listOf(source()), listOf(source(name = "other.bin")), { true })
        }
        assertThrows(IllegalStateException::class.java) {
            f.coordinator.prepare(listOf(source()), listOf(source("new")), { false })
        }
        assertNull(f.journal.read())
    }

    @Test fun overlappingRootsFailBeforeJournalBegins() {
        val root = folder.newFolder("shared")
        val journal = RestoreOperationJournal(root)
        val snapshots = RestoreSnapshotStore(root, 100)
        val references = RestoreSnapshotReferenceStore(folder.newFolder("refs"))
        val coordinator = RestorePreparationCoordinator(journal, snapshots, references)
        assertThrows(IllegalArgumentException::class.java) {
            coordinator.prepare(listOf(source()), listOf(source("new")), { true })
        }
        assertNull(journal.read())
    }

    @Test fun failedCandidateLeavesPreparingWithoutReferencePair() {
        val f = Fixture(folder)
        val failing = RestoreSnapshotSource("journal.bin") { throw IOException("Test read failure") }
        assertThrows(IOException::class.java) {
            f.coordinator.prepare(listOf(source()), listOf(failing), { true })
        }
        val record = f.journal.read()!!
        assertEquals(RestoreJournalPhase.PREPARING, record.state)
        assertThrows(IOException::class.java) { f.references.read(record.id) }
    }

    @Test fun isolationLossDuringCandidatePreventsPrepared() {
        val f = Fixture(folder)
        var isolated = true
        val candidate = RestoreSnapshotSource("journal.bin") {
            isolated = false
            "new".byteInputStream()
        }
        assertThrows(IllegalStateException::class.java) {
            f.coordinator.prepare(listOf(source()), listOf(candidate), { isolated })
        }
        assertEquals(RestoreJournalPhase.PREPARING, f.journal.read()?.state)
    }

    @Test fun cancellationDuringPreparationRetainsJournalForReview() {
        val f = Fixture(folder)
        val candidate = RestoreSnapshotSource("journal.bin") { throw CancellationException() }
        assertThrows(CancellationException::class.java) {
            f.coordinator.prepare(listOf(source()), listOf(candidate), { true })
        }
        assertEquals(RestoreJournalPhase.PREPARING, f.journal.read()?.state)
    }
}
