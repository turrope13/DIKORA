package ru.dikora.app.data.core

import java.io.File
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LocalStorageUsageTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun nestedRegularFilesAreCountedByLogicalSize() {
        val root = folder.newFolder("root")
        File(root, "a").writeBytes(ByteArray(5))
        File(root, "sub").mkdir()
        File(root, "sub/b").writeBytes(ByteArray(9))
        val usage = inspectLocalStorage(root)
        assertTrue(usage.complete)
        assertEquals(14L, usage.observedBytes)
        assertEquals(2, usage.regularFiles)
        assertEquals(4, usage.inspectedEntries)
    }

    @Test fun entryBudgetProducesPartialSnapshot() {
        val root = folder.newFolder("limited")
        repeat(5) { File(root, "$it").writeBytes(ByteArray(1)) }
        val usage = inspectLocalStorage(root, maxEntries = 3)
        assertFalse(usage.complete)
        assertEquals(3, usage.inspectedEntries)
        assertEquals(2L, usage.observedBytes)
        assertTrue(usage.entryLimitReached)
        assertFalse(usage.rootUnavailable)
    }

    @Test fun symlinkOutsideRootIsNeverRead() {
        val root = folder.newFolder("links")
        val outside = folder.newFile("outside").apply { writeBytes(ByteArray(123)) }
        Files.createSymbolicLink(File(root, "link").toPath(), outside.toPath())
        val usage = inspectLocalStorage(root)
        assertFalse(usage.complete)
        assertEquals(0L, usage.observedBytes)
        assertEquals(1, usage.skippedEntries)
    }

    @Test fun missingRootIsNotAnEmptySuccessfulScan() {
        val usage = inspectLocalStorage(File(folder.root, "absent"))
        assertTrue(usage.rootUnavailable)
        assertFalse(usage.complete)
        assertEquals(1, usage.skippedEntries)
    }

    @Test fun exactBudgetDoesNotMarkCompleteScanPartial() {
        val root = folder.newFolder("exact")
        File(root, "a").writeBytes(ByteArray(1))
        val usage = inspectLocalStorage(root, maxEntries = 2)
        assertTrue(usage.complete)
        assertFalse(usage.entryLimitReached)
    }

    @Test fun depthLimitIsReportedSeparatelyFromEntryLimit() {
        val root = folder.newFolder("deep")
        var parent = root
        repeat(65) { parent = File(parent, "d").apply { mkdir() } }
        File(parent, "hidden").writeBytes(ByteArray(7))
        val usage = inspectLocalStorage(root)
        assertFalse(usage.complete)
        assertTrue(usage.depthLimitReached)
        assertFalse(usage.entryLimitReached)
        assertFalse(usage.rootUnavailable)
        assertEquals(0L, usage.observedBytes)
    }

    @Test fun symlinkRootIsUnavailableRatherThanEmpty() {
        val outside = folder.newFolder("outside-root")
        val link = File(folder.root, "root-link")
        Files.createSymbolicLink(link.toPath(), outside.toPath())
        val usage = inspectLocalStorage(link)
        assertFalse(usage.complete)
        assertTrue(usage.rootUnavailable)
        assertEquals(0L, usage.observedBytes)
    }

    @Test fun cancellationPropagates() {
        val root = folder.newFolder("cancel")
        try {
            inspectLocalStorage(root, checkCancellation = { throw java.util.concurrent.CancellationException() })
            fail("Cancellation must propagate")
        } catch (_: java.util.concurrent.CancellationException) { }
    }
}
