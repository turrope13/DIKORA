package ru.dikora.app.data

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/** Bounded copy: caller owns streams and removes the unreferenced target on failure. */
internal fun copyPlacePhotoBytes(source: InputStream, output: OutputStream, budget: Long,
    checkCancellation: () -> Unit = {}): Long {
    require(budget > 0L)
    val buffer = ByteArray(8 * 1024)
    var copied = 0L
    while (true) {
        checkCancellation()
        val count = source.read(buffer)
        if (count == -1) break
        if (count <= 0 || count > buffer.size) throw IOException("Чтение фотографии MAP остановилось или вернуло неверный размер.")
        if (count.toLong() > budget - copied) throw IOException("Фотография превышает доступный лимит MAP.")
        checkCancellation()
        output.write(buffer, 0, count)
        copied += count
    }
    if (copied == 0L) throw IOException("Выбранный файл пуст.")
    return copied
}
