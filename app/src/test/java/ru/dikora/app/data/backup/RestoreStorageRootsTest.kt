package ru.dikora.app.data.backup

import java.io.File
import java.nio.file.Files
import java.util.UUID
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RestoreStorageRootsTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun independentSiblingRootsAreAllowed() {
        val a = checkedRestoreRoot(folder.newFolder("a"))
        val b = checkedRestoreRoot(folder.newFolder("b"))
        val c = checkedRestoreRoot(folder.newFolder("c"))
        requireDisjointRestoreRoots(a, b, c)
    }

    @Test fun equalAndNestedRootsAreRejectedInBothOrders() {
        val parent = folder.newFolder("parent")
        val nested = File(parent, "nested").apply { mkdir() }
        val a = checkedRestoreRoot(parent)
        val b = checkedRestoreRoot(nested)
        assertThrows(IllegalArgumentException::class.java) { requireDisjointRestoreRoots(a, a) }
        assertThrows(IllegalArgumentException::class.java) { requireDisjointRestoreRoots(a, b) }
        assertThrows(IllegalArgumentException::class.java) { requireDisjointRestoreRoots(b, a) }
    }

    @Test fun ancestorAliasCannotHideOverlap() {
        val real = folder.newFolder("real")
        val child = File(real, "child").apply { mkdir() }
        val alias = File(folder.root, "alias")
        Files.createSymbolicLink(alias.toPath(), real.toPath())
        val throughAlias = checkedRestoreRoot(File(alias, "child"))
        assertEquals(checkedRestoreRoot(child), throughAlias)
        assertThrows(IllegalArgumentException::class.java) {
            requireDisjointRestoreRoots(checkedRestoreRoot(real), throughAlias)
        }
        assertThrows(IllegalArgumentException::class.java) { checkedRestoreRoot(alias) }
    }

    @Test fun missingOrNonDirectoryRootsFailClosed() {
        val missing = File(folder.root, "missing")
        val file = folder.newFile("file")
        assertThrows(IllegalArgumentException::class.java) { checkedRestoreRoot(missing) }
        assertThrows(IllegalArgumentException::class.java) { checkedRestoreRoot(file) }
    }

    @Test fun referencePersistenceRejectsSnapshotRootWithoutWriting() {
        val root = folder.newFolder("snapshots")
        val snapshots = RestoreSnapshotStore(root, 100)
        val id = UUID.randomUUID()
        val sources = listOf(RestoreSnapshotSource("journal.bin") { "old".byteInputStream() })
        val baseline = snapshots.create(id, RestoreSnapshotKind.BASELINE, sources)
        val candidate = snapshots.create(id, RestoreSnapshotKind.CANDIDATE, sources)
        assertThrows(IllegalArgumentException::class.java) {
            RestoreSnapshotReferenceStore(root).persist(RestoreSnapshotReferences(baseline, candidate), snapshots)
        }
        assertFalse(File(root, "$id.refs").exists())
    }
}
