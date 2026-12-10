package ru.dikora.app.data.backup

import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RestoreSnapshotStoreTest {
    @get:Rule val folder = TemporaryFolder()
    private val id = UUID.randomUUID()
    private fun source(name: String = "journal.bin", text: String = "original") =
        RestoreSnapshotSource(name) { text.byteInputStream() }
    private fun generation(kind: RestoreSnapshotKind) = File(folder.root, "$id/${kind.name}")

    @Test fun distinctGenerationsCanBeReopenedAndVerified() {
        val store = RestoreSnapshotStore(folder.root, 100)
        val baseline = store.create(id, RestoreSnapshotKind.BASELINE, listOf(source()))
        val candidate = store.create(id, RestoreSnapshotKind.CANDIDATE, listOf(source(text = "new")))
        val reopened = RestoreSnapshotStore(folder.root, 100)
        assertTrue(reopened.verify(baseline).verified)
        assertTrue(reopened.verify(candidate).verified)
        assertNotEquals(baseline.manifestSha256, candidate.manifestSha256)
        assertEquals("original", File(generation(RestoreSnapshotKind.BASELINE), "data/journal.bin").readText())
    }

    @Test fun existingBaselineCannotBeOverwritten() {
        val store = RestoreSnapshotStore(folder.root, 100)
        val baseline = store.create(id, RestoreSnapshotKind.BASELINE, listOf(source()))
        assertThrows(IOException::class.java) {
            store.create(id, RestoreSnapshotKind.BASELINE, listOf(source(text = "different")))
        }
        assertTrue(store.verify(baseline).verified)
    }

    @Test fun modifiedDataOrManifestIsRejected() {
        val store = RestoreSnapshotStore(folder.root, 100)
        val ref = store.create(id, RestoreSnapshotKind.BASELINE, listOf(source()))
        val data = File(generation(ref.kind), "data/journal.bin")
        data.writeText("modified")
        assertFalse(store.verify(ref).verified)
        data.writeText("original")
        File(generation(ref.kind), "manifest.txt").appendText("unexpected")
        assertFalse(store.verify(ref).verified)
    }

    @Test fun referenceCannotBeReusedForDifferentOperationOrRole() {
        val store = RestoreSnapshotStore(folder.root, 100)
        val ref = store.create(id, RestoreSnapshotKind.BASELINE, listOf(source()))
        assertFalse(store.verify(ref.copy(operationId = UUID.randomUUID())).verified)
        assertFalse(store.verify(ref.copy(kind = RestoreSnapshotKind.CANDIDATE)).verified)
    }

    @Test fun oversizedOrInterruptedGenerationCannotBeReused() {
        val store = RestoreSnapshotStore(folder.root, 3)
        assertThrows(IOException::class.java) {
            store.create(id, RestoreSnapshotKind.BASELINE, listOf(source()))
        }
        assertFalse(File(generation(RestoreSnapshotKind.BASELINE), "manifest.txt").exists())
        assertThrows(IOException::class.java) {
            store.create(id, RestoreSnapshotKind.BASELINE, listOf(source(text = "ok")))
        }
        val cancel = RestoreSnapshotSource("cancel.bin") { throw CancellationException() }
        assertThrows(CancellationException::class.java) {
            store.create(id, RestoreSnapshotKind.CANDIDATE, listOf(cancel))
        }
        assertFalse(File(generation(RestoreSnapshotKind.CANDIDATE), "manifest.txt").exists())
    }

    @Test fun invalidNamesAndDuplicatesFailBeforeCreatingGeneration() {
        val store = RestoreSnapshotStore(folder.root, 100)
        assertThrows(IllegalArgumentException::class.java) {
            store.create(id, RestoreSnapshotKind.BASELINE, listOf(source("../outside")))
        }
        assertThrows(IllegalArgumentException::class.java) {
            store.create(id, RestoreSnapshotKind.BASELINE, listOf(source(), source()))
        }
        assertFalse(File(folder.root, id.toString()).exists())
    }
}
