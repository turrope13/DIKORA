package ru.dikora.app.data.export

import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Test

class BoundedExportImageInputTest {
    @Test fun exactBudgetAndEofAreAccepted() {
        val bytes = byteArrayOf(1, 2, 3)
        BoundedExportImageInput(ByteArrayInputStream(bytes), 3).use {
            assertArrayEquals(bytes, it.readBytes())
            assertEquals(-1, it.read())
        }
    }

    @Test fun excessBytesAreRejectedEvenWithUnknownSize() {
        val input = BoundedExportImageInput(ByteArrayInputStream(byteArrayOf(1, 2, 3)), 2)
        assertThrows(IOException::class.java) { input.readBytes() }
    }

    @Test fun zeroProgressFailsInsteadOfLooping() {
        val stalled = object : InputStream() {
            override fun read() = 0
            override fun read(b: ByteArray, off: Int, len: Int) = 0
        }
        assertThrows(IOException::class.java) { BoundedExportImageInput(stalled, 4).readBytes() }
    }

    @Test fun changedSourceCannotWriteBeyondVerifiedLength() {
        val bytes = byteArrayOf(1, 2)
        val source = object : DikoraExportSource {
            override fun isAvailable() = true
            override fun open() = ByteArrayInputStream(byteArrayOf(1, 2, 3))
        }
        val verified = ValidatedExportImage(ExportImageFormat.JPEG, MessageDigest.getInstance("SHA-256").digest(bytes), 2)
        val output = ByteArrayOutputStream()
        assertThrows(IOException::class.java) { ExportImageVerifier.copyIfUnchanged(source, verified, output) }
        assertTrue(output.size() <= 2)
    }

    @Test fun cancellationBeforeCopyDoesNotOpenSource() {
        val source = object : DikoraExportSource {
            override fun isAvailable() = true
            override fun open(): InputStream = error("Must not open")
        }
        val verified = ValidatedExportImage(ExportImageFormat.JPEG, ByteArray(32), 1)
        assertThrows(CancellationException::class.java) {
            ExportImageVerifier.copyIfUnchanged(source, verified, ByteArrayOutputStream()) { throw CancellationException() }
        }
    }
}
