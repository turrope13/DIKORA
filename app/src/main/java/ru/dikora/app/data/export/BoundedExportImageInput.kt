package ru.dikora.app.data.export

import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream

/** Enforces the actual byte budget before buffering or allocating decoded data.
 * A one-byte EOF probe distinguishes an exact-size file from a growing source.
 */
internal class BoundedExportImageInput(input: InputStream, private val maxBytes: Long) : FilterInputStream(input) {
    init { require(maxBytes >= 0L) }
    private var consumed = 0L

    override fun read(): Int {
        val value = super.read()
        if (value >= 0) {
            if (consumed == maxBytes) throw IOException("Фотография превышает лимит чтения.")
            consumed++
        }
        return value
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (offset < 0 || length < 0 || offset > buffer.size - length) throw IndexOutOfBoundsException()
        if (length == 0) return 0
        if (consumed == maxBytes) return if (read() == -1) -1 else error("Unreachable")
        val allowed = minOf(length.toLong(), maxBytes - consumed).toInt()
        val count = super.read(buffer, offset, allowed)
        if (count == 0 || count > allowed) throw IOException("Чтение фотографии остановилось или вернуло неверный размер.")
        if (count > 0) consumed += count
        return count
    }

    override fun skip(n: Long): Long {
        if (n <= 0L) return 0L
        val buffer = ByteArray(minOf(8192L, n).toInt())
        var skipped = 0L
        while (skipped < n) {
            val count = read(buffer, 0, minOf(buffer.size.toLong(), n - skipped).toInt())
            if (count < 0) break
            skipped += count
        }
        return skipped
    }

    override fun markSupported() = false
    override fun mark(readlimit: Int) = Unit
    override fun reset() { throw IOException("Сброс ограниченного потока не поддерживается.") }
}
