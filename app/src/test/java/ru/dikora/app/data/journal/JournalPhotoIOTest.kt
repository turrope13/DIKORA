package ru.dikora.app.data.journal

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class JournalPhotoIOTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun rejectsOversizedDecodedImagesAndInvalidDimensions() {
        assertTrue(isJournalPhotoSizeAllowed(8000, 4000))
        assertFalse(isJournalPhotoSizeAllowed(8001, 4000))
        assertFalse(isJournalPhotoSizeAllowed(0, 4000))
        assertFalse(isJournalPhotoSizeAllowed(Int.MAX_VALUE, Int.MAX_VALUE))
        assertFalse(isSafeJournalPhotoPath(folder.root, "bad\u0000.jpg"))
    }

    @Test fun exactBudgetPassesAndOversizedInputDoesNotWriteBeyondBudget() {
        val bytes = byteArrayOf(1, 2, 3)
        val output = ByteArrayOutputStream()
        assertEquals(3L, copyJournalPhotoBytes(bytes.inputStream(), output, 3))
        assertArrayEquals(bytes, output.toByteArray())
        val rejected = ByteArrayOutputStream()
        assertThrows(IOException::class.java) {
            copyJournalPhotoBytes(bytes.inputStream(), rejected, 2)
        }
        assertEquals(0, rejected.size())
    }

    @Test fun stalledStreamFailsInsteadOfLooping() {
        val stalled = object : InputStream() {
            override fun read(): Int = 0
            override fun read(bytes: ByteArray, offset: Int, length: Int): Int = 0
        }
        val output = ByteArrayOutputStream()
        assertThrows(IOException::class.java) { copyJournalPhotoBytes(stalled, output, 100) }
        assertEquals(0, output.size())
    }

    @Test fun cancellationAfterReadPreventsWritingChunk() {
        var calls = 0
        val output = ByteArrayOutputStream()
        assertThrows(CancellationException::class.java) {
            copyJournalPhotoBytes(byteArrayOf(1).inputStream(), output, 100,
                checkCancellation = { if (++calls == 2) throw CancellationException() })
        }
        assertEquals(0, output.size())
    }

    @Test fun diagnosticAndAccessPolicyRejectLinksEvenWithinPhotoDirectory() {
        val root = folder.newFolder("photos")
        val photo = File(root, "photo.jpg").apply { writeText("data") }
        val alias = File(root, "alias.jpg")
        Files.createSymbolicLink(alias.toPath(), photo.toPath())
        val linkedRoot = File(folder.root, "linked")
        Files.createSymbolicLink(linkedRoot.toPath(), root.toPath())
        assertTrue(isSafeJournalPhotoPath(root, photo.name))
        assertFalse(isSafeJournalPhotoPath(root, alias.name))
        assertFalse(isSafeJournalPhotoPath(linkedRoot, photo.name))
        assertFalse(isSafeJournalPhotoPath(root, "../photo.jpg"))
        assertFalse(isSafeJournalPhotoPath(root, "photo.tmp"))
        assertEquals("data", photo.readText())
    }
}
