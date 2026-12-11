package ru.dikora.app.data.gear

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

internal fun copyBoundedGearPhoto(input: InputStream, output: OutputStream, limit: Long, checkCancellation: () -> Unit = {}): Long {
    require(limit > 0)
    val buffer = ByteArray(8192)
    var copied = 0L
    while (true) {
        checkCancellation()
        val count = input.read(buffer)
        if (count == -1) break
        if (count <= 0 || count > buffer.size) throw IOException("Источник фотографии вернул недопустимый размер.")
        if (count > limit - copied) throw IOException("Фото превышает допустимый объём.")
        checkCancellation()
        output.write(buffer, 0, count)
        copied += count
    }
    checkCancellation()
    if (copied == 0L) throw IOException("Выбранный файл пуст.")
    return copied
}
