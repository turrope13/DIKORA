package ru.dikora.app.data.map

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

internal const val MAX_ROUTE_DOCUMENT_BYTES = 4 * 1024 * 1024

/** Bounded document read. A zero-byte read is a provider failure, not progress. */
internal fun readRouteDocument(input: InputStream, checkCancellation: () -> Unit = {}): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        checkCancellation()
        val count = input.read(buffer)
        if (count < 0) break
        if (count == 0) throw IOException("Источник не возвращает данные")
        if (count > MAX_ROUTE_DOCUMENT_BYTES - out.size()) throw IOException("Файл слишком большой")
        out.write(buffer, 0, count)
    }
    checkCancellation()
    return out.toByteArray()
}
