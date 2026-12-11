package ru.dikora.app.data.backup

import java.io.File
import java.util.UUID
import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RestoreReferenceEvidenceReaderTest {
    @get:Rule val folder = TemporaryFolder()

    private class Fixture(
        val id: UUID,
        val snapshotRoot: File,
        val referenceRoot: File,
        val reader: RestoreReferenceEvidenceReader
    ) {
        fun data(kind: RestoreSnapshotKind) = File(snapshotRoot, "$id/${kind.name}/data/journal.bin")
        fun reference() = File(referenceRoot, "$id.refs")
    }

    private fun fixture(persist: Boolean = true): Fixture {
        val root = folder.newFolder("snapshots")
        val refs = folder.newFolder("refs")
        val id = UUID.randomUUID()
        val snapshots = RestoreSnapshotStore(root, 100)
        val store = RestoreSnapshotReferenceStore(refs)
        val baseline = snapshots.create(id, RestoreSnapshotKind.BASELINE,
            listOf(RestoreSnapshotSource("journal.bin") { "old".byteInputStream() }))
        val candidate = snapshots.create(id, RestoreSnapshotKind.CANDIDATE,
            listOf(RestoreSnapshotSource("journal.bin") { "new".byteInputStream() }))
        if (persist) store.persist(RestoreSnapshotReferences(baseline, candidate), snapshots)
        return Fixture(id, root, refs, RestoreReferenceEvidenceReader(store, snapshots))
    }

    @Test fun evidenceIsBoundToOperationAndRole() {
        val f = fixture()
        val (baseline, candidate) = f.reader.inspect(f.id)
        assertEquals(f.id, baseline.operationId)
        assertEquals(f.id, candidate.operationId)
        assertEquals(RestoreCheckpointRole.BASELINE, baseline.role)
        assertEquals(RestoreCheckpointRole.CANDIDATE, candidate.role)
        assertTrue(baseline.verification.verified)
        assertTrue(candidate.verification.verified)
    }

    @Test fun corruptCandidateDoesNotHideVerifiedBaseline() {
        val f = fixture()
        f.data(RestoreSnapshotKind.CANDIDATE).writeText("bad")
        val (baseline, candidate) = f.reader.inspect(f.id)
        assertTrue(baseline.verification.verified)
        assertFalse(candidate.verification.verified)
        val record = RestoreOperationJournal.Record(f.id, RestoreJournalPhase.APPLYING)
        assertEquals(RestoreProtocolAction.RECORD_ROLLING_BACK, nextRestoreAction(
            RestoreProtocolInput(record, baseline, candidate, true, true)))
    }

    @Test fun corruptBaselineNeverAuthorizesRollback() {
        val f = fixture()
        f.data(RestoreSnapshotKind.BASELINE).writeText("bad")
        val (baseline, candidate) = f.reader.inspect(f.id)
        assertFalse(baseline.verification.verified)
        assertTrue(candidate.verification.verified)
        val record = RestoreOperationJournal.Record(f.id, RestoreJournalPhase.ROLLING_BACK)
        assertEquals(RestoreProtocolAction.RECORD_RECOVERY_REQUIRED, nextRestoreAction(
            RestoreProtocolInput(record, baseline, candidate, true, true)))
    }

    @Test fun missingIndependentReferenceNeverUsesSnapshotManifestsAlone() {
        val f = fixture(false)
        val (baseline, candidate) = f.reader.inspect(f.id)
        assertFalse(baseline.verification.verified)
        assertFalse(candidate.verification.verified)
        assertFalse(f.reference().exists())
    }

    @Test fun corruptedReferenceAndWrongOperationFailBothRoles() {
        val f = fixture()
        val wrong = f.reader.inspect(UUID.randomUUID())
        assertFalse(wrong.first.verification.verified)
        assertFalse(wrong.second.verification.verified)
        f.reference().writeText("partial")
        val corrupt = f.reader.inspect(f.id)
        assertFalse(corrupt.first.verification.verified)
        assertFalse(corrupt.second.verification.verified)
        assertEquals("partial", f.reference().readText())
    }

    @Test fun cancellationPropagatesWithoutChangingEvidenceFiles() {
        val f = fixture()
        val before = f.reference().readBytes()
        assertThrows(CancellationException::class.java) {
            f.reader.inspect(f.id) { throw CancellationException() }
        }
        assertArrayEquals(before, f.reference().readBytes())
    }
}
