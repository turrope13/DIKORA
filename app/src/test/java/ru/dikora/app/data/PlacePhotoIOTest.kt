package ru.dikora.app.data

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import org.junit.Assert.*
import org.junit.Test

class PlacePhotoIOTest {
    @Test fun exactBudgetAndOversize() {
        val bytes = byteArrayOf(1, 2, 3)
        val output = ByteArrayOutputStream()
        assertEquals(3L, copyPlacePhotoBytes(bytes.inputStream(), output, 3L))
        assertArrayEquals(bytes, output.toByteArray())
        val rejected = ByteArrayOutputStream()
        assertThrows(IOException::class.java) { copyPlacePhotoBytes(bytes.inputStream(), rejected, 2L) }
        assertEquals(0, rejected.size())
    }

    @Test fun stalledOrImpossibleReadAndEmptyInputAreRejected() {
        for (result in listOf(0, 8193, -2)) {
            val invalid = object : InputStream() {
                override fun read(): Int = result
                override fun read(buffer: ByteArray, offset: Int, length: Int): Int = result
            }
            val output = ByteArrayOutputStream()
            assertThrows(IOException::class.java) { copyPlacePhotoBytes(invalid, output, 20L) }
            assertEquals(0, output.size())
        }
        assertThrows(IOException::class.java) { copyPlacePhotoBytes(byteArrayOf().inputStream(), ByteArrayOutputStream(), 20L) }
    }
}
