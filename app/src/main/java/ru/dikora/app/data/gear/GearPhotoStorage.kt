package ru.dikora.app.data.gear

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import java.io.File
import java.io.IOException
import java.util.UUID

interface GearPhotoStorage {
    suspend fun copyFrom(uri: Uri): String
    fun delete(fileName: String): Boolean
    fun file(fileName: String): File
    fun totalBytes(): Long
}

/** Private app storage with per-image and aggregate limits; all copy calls run on IO in the repository. */
class InternalGearPhotoStorage(context: Context) : GearPhotoStorage {
    private val appContext = context.applicationContext
    private val resolver: ContentResolver = appContext.contentResolver
    private val directory = File(appContext.filesDir, "gear_photos").apply { mkdirs() }

    override suspend fun copyFrom(uri: Uri): String = synchronized(PHOTO_LOCK) {
        val usedBytes = totalBytes()
        val mimeType = resolver.getType(uri)?.takeIf { it.startsWith("image/") } ?: "image/jpeg"
        val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
            ?.takeIf { it.matches(Regex("[A-Za-z0-9]{1,8}")) } ?: "jpg"
        val temporary = File(directory, "${UUID.randomUUID()}.tmp")
        val destinationName = "${UUID.randomUUID()}.$extension"
        val destination = File(directory, destinationName)
        try {
            val input = resolver.openInputStream(uri) ?: throw IOException("Не удалось открыть выбранную фотографию.")
            input.use { source ->
                temporary.outputStream().buffered().use { output ->
                    val buffer = ByteArray(COPY_BUFFER_BYTES)
                    var copied = 0L
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        copied += count
                        if (copied > MAX_PHOTO_BYTES) throw IOException("Фото превышает лимит ${MAX_PHOTO_BYTES / (1024 * 1024)} МБ.")
                        output.write(buffer, 0, count)
                    }
                    if (copied == 0L) throw IOException("Выбранный файл пуст.")
                }
            }
            val newBytes = temporary.length()
            if (newBytes + usedBytes > MAX_TOTAL_BYTES) {
                throw IOException("Общий объём фотографий GEAR превысит ${MAX_TOTAL_BYTES / (1024 * 1024)} МБ.")
            }
            if (!temporary.renameTo(destination)) throw IOException("Не удалось сохранить фотографию в закрытый каталог.")
            destinationName
        } catch (error: Throwable) {
            temporary.delete()
            destination.delete()
            throw error
        }
    }

    override fun delete(fileName: String): Boolean = synchronized(PHOTO_LOCK) {
        if (!isSafeFileName(fileName)) return@synchronized false
        val target = File(directory, fileName)
        !target.exists() || runCatching { target.delete() }.getOrDefault(false)
    }

    override fun file(fileName: String): File {
        require(isSafeFileName(fileName)) { "Недопустимое имя фото GEAR." }
        return File(directory, fileName)
    }

    override fun totalBytes(): Long = synchronized(PHOTO_LOCK) {
        directory.listFiles().orEmpty().asSequence()
            .filter { it.isFile }
            .sumOf { it.length() }
    }

    private fun isSafeFileName(name: String): Boolean =
        name.isNotBlank() && File(name).name == name && !name.contains('/') && !name.contains('\\') && !name.endsWith(".tmp")

    companion object {
        const val MAX_PHOTO_BYTES = 8L * 1024L * 1024L
        const val MAX_TOTAL_BYTES = 128L * 1024L * 1024L
        private const val COPY_BUFFER_BYTES = 8 * 1024
        private val PHOTO_LOCK = Any()
    }
}
