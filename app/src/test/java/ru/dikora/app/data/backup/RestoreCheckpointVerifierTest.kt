package ru.dikora.app.data.backup

import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RestoreCheckpointVerifierTest {
    @get:Rule val folder = TemporaryFolder()
    private fun manifest(name: String, data: ByteArray) = RestoreCheckpointFile(name, data.size.toLong(),
        MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it.toInt() and 0xff) })

    @Test fun exactVerifiedFilesPassWithoutMutation() {
        val root = folder.newFolder("checkpoint")
        val bytes = byteArrayOf(1, 2, 3)
        val file = File(root, "journal.bin").apply { writeBytes(bytes) }
        File(root, "empty.bin").writeBytes(byteArrayOf())
        assertTrue(verifyRestoreCheckpoint(root, listOf(manifest(file.name, bytes), manifest("empty.bin", byteArrayOf())), 100).verified)
        assertArrayEquals(bytes, file.readBytes())
    }

    @Test fun sameSizeCorruptionIsRejected() {
        val root = folder.newFolder("corrupt")
        File(root, "data.bin").writeBytes(byteArrayOf(1, 3))
        assertFalse(verifyRestoreCheckpoint(root, listOf(manifest("data.bin", byteArrayOf(1, 2))), 100).verified)
    }

    @Test fun missingAndUnexpectedFilesFail() {
        val root = folder.newFolder("entries")
        val expected = listOf(manifest("data.bin", byteArrayOf(1)))
        assertFalse(verifyRestoreCheckpoint(root, expected, 100).verified)
        File(root, "data.bin").writeBytes(byteArrayOf(1))
        File(root, "extra.bin").writeBytes(byteArrayOf(2))
        assertFalse(verifyRestoreCheckpoint(root, expected, 100).verified)
    }

    @Test fun traversalDuplicateAndByteBudgetFail() {
        val root = folder.newFolder("limits")
        val valid = manifest("data.bin", byteArrayOf(1, 2))
        assertFalse(verifyRestoreCheckpoint(root, listOf(valid.copy(name = "../outside")), 100).verified)
        assertFalse(verifyRestoreCheckpoint(root, listOf(valid, valid), 100).verified)
        assertFalse(verifyRestoreCheckpoint(root, listOf(valid), 1).verified)
    }

    @Test fun symbolicLinkIsNeverAcceptedAsCheckpointFile() {
        val root = folder.newFolder("links")
        val data = byteArrayOf(1)
        val outside = folder.newFile("outside").apply { writeBytes(data) }
        Files.createSymbolicLink(File(root, "data.bin").toPath(), outside.toPath())
        assertFalse(verifyRestoreCheckpoint(root, listOf(manifest("data.bin", data)), 100).verified)
        assertArrayEquals(data, outside.readBytes())
    }

    @Test fun cancellationPropagates() {
        val root = folder.newFolder("cancel")
        val data = byteArrayOf(1)
        File(root, "data.bin").writeBytes(data)
        try {
            verifyRestoreCheckpoint(root, listOf(manifest("data.bin", data)), 100) { throw CancellationException() }
            fail("Cancellation must propagate")
        } catch (_: CancellationException) { }
    }
}
