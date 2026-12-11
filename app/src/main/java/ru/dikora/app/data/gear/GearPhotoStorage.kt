package ru.dikora.app.data.gear

import ru.dikora.app.data.isSafeLocalPhotoName

import ru.dikora.app.data.backup.withRestoreDocumentWrite
import ru.dikora.app.data.backup.withRestoreWriter
import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.graphics.BitmapFactory
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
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
    private val directory = File(appContext.filesDir, "gear_photos")

    override suspend fun copyFrom(uri: Uri): String = withRestoreWriter {
        val operation = currentCoroutineContext()
        synchronized(PHOTO_LOCK) {
        check(directory.exists() || directory.mkdirs()) { "Не удалось создать каталог фотографий GEAR." }
        val usedBytes = directory.listFiles()?.filter { it.isFile }?.sumOf { it.length() }
            ?: throw IOException("Не удалось проверить объём хранилища фотографий.")
        val budget = minOf(MAX_PHOTO_BYTES, MAX_TOTAL_BYTES - usedBytes)
        require(budget > 0) { "Достигнут общий лимит фотографий GEAR." }
        operation.ensureActive()
        val mimeType = resolver.getType(uri)?.takeIf { it.startsWith("image/") } ?: "image/jpeg"
        val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
            ?.takeIf { it.matches(Regex("[A-Za-z0-9]{1,8}")) } ?: "jpg"
        val temporary = File(directory, "${UUID.randomUUID()}.tmp")
        val destinationName = "${UUID.randomUUID()}.$extension"
        val destination = File(directory, destinationName)
        try {
            val input = resolver.openInputStream(uri) ?: throw IOException("Не удалось открыть выбранную фотографию.")
            input.use { source ->
                temporary.outputStream().use { fileOutput ->
                    val output = fileOutput.buffered()
                    copyBoundedGearPhoto(source, output, budget) { operation.ensureActive() }
                    output.flush()
                    fileOutput.fd.sync()
                }
            }
            operation.ensureActive()
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(temporary.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0 ||
                bounds.outWidth.toLong() * bounds.outHeight > 32_000_000L ||
                bounds.outMimeType !in setOf("image/jpeg", "image/png", "image/webp", "image/gif", "image/heif", "image/heic", "image/avif")) {
                throw IOException("Выбранный файл не является поддерживаемым изображением или слишком велик.")
            }
            val newBytes = temporary.length()
            if (newBytes + usedBytes > MAX_TOTAL_BYTES) {
                throw IOException("Общий объём фотографий GEAR превысит ${MAX_TOTAL_BYTES / (1024 * 1024)} МБ.")
            }
            operation.ensureActive()
            if (!temporary.renameTo(destination)) throw IOException("Не удалось сохранить фотографию в закрытый каталог.")
            destinationName
        } catch (error: Throwable) {
            temporary.delete()
            destination.delete()
            throw error
        }
        }
    }

    override fun delete(fileName: String): Boolean = withRestoreDocumentWrite({ false }) {
        synchronized(PHOTO_LOCK) {
        if (!isSafeFileName(fileName)) return@synchronized false
        val target = File(directory, fileName)
        !target.exists() || (target.isFile && runCatching { target.delete() }.getOrDefault(false))
    }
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
        isSafeLocalPhotoName(name) && !name.endsWith(".tmp")

    companion object {
        const val MAX_PHOTO_BYTES = 8L * 1024L * 1024L
        const val MAX_TOTAL_BYTES = 128L * 1024L * 1024L
        private val PHOTO_LOCK = Any()
    }
}
