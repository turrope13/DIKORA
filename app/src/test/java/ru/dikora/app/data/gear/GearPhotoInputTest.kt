package ru.dikora.app.data.gear

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

class GearPhotoInputTest {
    @Test fun exactLimitAcceptedAndLargerOrEmptyInputRejected() {
        val out = ByteArrayOutputStream()
        assertEquals(3L, copyBoundedGearPhoto(ByteArrayInputStream(byteArrayOf(1,2,3)), out, 3))
        assertArrayEquals(byteArrayOf(1,2,3), out.toByteArray())
        for (bytes in listOf(byteArrayOf(), byteArrayOf(1,2,3,4))) {
            assertTrue(runCatching { copyBoundedGearPhoto(ByteArrayInputStream(bytes), ByteArrayOutputStream(), 3) }.exceptionOrNull() is IOException)
        }
    }

    @Test fun invalidReadCountAndCancellationAfterReadNeverWrite() {
        for (invalidCount in listOf(-2, 8193)) {
            val invalid = object : InputStream() {
                override fun read(): Int = invalidCount
                override fun read(b: ByteArray, off: Int, len: Int): Int = invalidCount
            }
            val output = ByteArrayOutputStream()
            assertThrows(IOException::class.java) { copyBoundedGearPhoto(invalid, output, 10000) }
            assertEquals(0, output.size())
        }
        val output = ByteArrayOutputStream()
        var checks = 0
        val cancelled = kotlinx.coroutines.CancellationException("test")
        assertSame(cancelled, runCatching {
            copyBoundedGearPhoto(byteArrayOf(1).inputStream(), output, 3) {
                if (++checks == 2) throw cancelled
            }
        }.exceptionOrNull())
        assertEquals(0, output.size())
    }

    @Test fun zeroProgressAndCancellationTerminateTheCopy() {
        val stalled = object : InputStream() {
            override fun read(): Int = 0
            override fun read(b: ByteArray, off: Int, len: Int): Int = 0
        }
        assertTrue(runCatching { copyBoundedGearPhoto(stalled, ByteArrayOutputStream(), 3) }.exceptionOrNull() is IOException)
        val cancelled = kotlinx.coroutines.CancellationException("test")
        assertSame(cancelled, runCatching {
            copyBoundedGearPhoto(ByteArrayInputStream(byteArrayOf(1)), ByteArrayOutputStream(), 3) { throw cancelled }
        }.exceptionOrNull())
    }
}
