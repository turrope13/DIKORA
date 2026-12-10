package ru.dikora.app.data.map

import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

class RouteDocumentIOTest {
    @Test fun boundedReadAcceptsExactLimitAndRejectsLargerFile() {
        val bytes = ByteArray(MAX_ROUTE_DOCUMENT_BYTES) { 7 }
        assertArrayEquals(bytes, readRouteDocument(ByteArrayInputStream(bytes)))
        assertTrue(runCatching { readRouteDocument(ByteArrayInputStream(ByteArray(MAX_ROUTE_DOCUMENT_BYTES + 1))) }.exceptionOrNull() is IOException)
    }

    @Test fun zeroProgressFailsAndCancellationPropagates() {
        val stalled = object : InputStream() {
            override fun read(): Int = 0
            override fun read(b: ByteArray, off: Int, len: Int): Int = 0
        }
        assertTrue(runCatching { readRouteDocument(stalled) }.exceptionOrNull() is IOException)
        val cancelled = kotlinx.coroutines.CancellationException("test")
        assertSame(cancelled, runCatching {
            readRouteDocument(ByteArrayInputStream(byteArrayOf(1))) { throw cancelled }
        }.exceptionOrNull())
    }
}
