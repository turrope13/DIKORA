package ru.dikora.app.data.backup

import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RestoreSnapshotReferenceStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private fun fixture(): Triple<RestoreSnapshotStore, File, RestoreSnapshotReferences> {
        val snapshots = RestoreSnapshotStore(folder.newFolder("snapshots"), 100)
        val references = folder.newFolder("references")
        val id = UUID.randomUUID()
        val baseline = snapshots.create(id, RestoreSnapshotKind.BASELINE,
            listOf(RestoreSnapshotSource("journal.bin") { "old".byteInputStream() }))
        val candidate = snapshots.create(id, RestoreSnapshotKind.CANDIDATE,
            listOf(RestoreSnapshotSource("journal.bin") { "new".byteInputStream() }))
        return Triple(snapshots, references, RestoreSnapshotReferences(baseline, candidate))
    }

    @Test fun independentlyStoredReferencesReopenWithoutManifestReconstruction() {
        val (snapshots, root, pair) = fixture()
        assertEquals(pair, RestoreSnapshotReferenceStore(root).persist(pair, snapshots))
        val observed = RestoreSnapshotReferenceStore(root).read(pair.operationId)
        assertEquals(pair, observed)
        assertTrue(snapshots.verify(observed.baseline).verified)
        assertTrue(snapshots.verify(observed.candidate).verified)
        assertThrows(IOException::class.java) {
            RestoreSnapshotReferenceStore(root).persist(pair, snapshots)
        }
        assertEquals(pair, RestoreSnapshotReferenceStore(root).read(pair.operationId))
    }

    @Test fun invalidOperationOrRoleNeverCreatesReference() {
        val (snapshots, root, pair) = fixture()
        val store = RestoreSnapshotReferenceStore(root)
        assertThrows(IllegalArgumentException::class.java) {
            store.persist(pair.copy(candidate = pair.candidate.copy(operationId = UUID.randomUUID())), snapshots)
        }
        assertThrows(IllegalArgumentException::class.java) {
            store.persist(RestoreSnapshotReferences(pair.candidate, pair.baseline), snapshots)
        }
        assertEquals(0, root.listFiles()!!.size)
    }

    @Test fun partialAndOversizedRecordsAreNeverReplaced() {
        val (snapshots, root, pair) = fixture()
        val store = RestoreSnapshotReferenceStore(root)
        val file = File(root, "${pair.operationId}.refs")
        for (text in listOf("1|${pair.operationId}|", "x".repeat(513))) {
            file.writeText(text)
            assertThrows(IOException::class.java) { store.read(pair.operationId) }
            assertThrows(IOException::class.java) { store.persist(pair, snapshots) }
            assertEquals(text, file.readText())
        }
    }

    @Test fun corruptionAndWrongOperationAreRejected() {
        val (snapshots, root, pair) = fixture()
        val store = RestoreSnapshotReferenceStore(root)
        store.persist(pair, snapshots)
        val file = File(root, "${pair.operationId}.refs")
        val bytes = file.readText()
        val other = UUID.randomUUID()
        File(root, "$other.refs").writeText(bytes)
        assertThrows(IOException::class.java) { store.read(other) }
        val changed = if (bytes.last() == '0') '1' else '0'
        file.writeText(bytes.dropLast(1) + changed)
        assertThrows(IOException::class.java) { store.read(pair.operationId) }
    }

    @Test fun unverifiedSnapshotAndCancellationDoNotCreateReference() {
        val (snapshots, root, pair) = fixture()
        val store = RestoreSnapshotReferenceStore(root)
        assertThrows(CancellationException::class.java) {
            store.persist(pair, snapshots) { throw CancellationException() }
        }
        val invalid = pair.copy(candidate = pair.candidate.copy(manifestSha256 = "0".repeat(64)))
        assertThrows(IllegalStateException::class.java) { store.persist(invalid, snapshots) }
        assertEquals(0, root.listFiles()!!.size)
        assertThrows(IOException::class.java) { store.read(pair.operationId) }
    }
}
