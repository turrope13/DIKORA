package ru.dikora.app.data.community

import ru.dikora.app.data.backup.withRestoreDocumentWrite
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/** Private files for media explicitly chosen for COMMUNITY; EXIF is preserved, never claimed to be stripped. */
class CommunityPhotoStore(context: Context) {
    private val appContext = context.applicationContext
    private val directory = File(appContext.filesDir, "community_media")

    fun copyFrom(uri: Uri): String = withRestoreDocumentWrite({ error("Запись временно заблокирована.") }) {
        synchronized(PHOTO_LOCK) {
        val resolver = appContext.contentResolver
        require(resolver.getType(uri)?.startsWith("image/", ignoreCase = true) == true) { "Выбери файл изображения." }
        if (!directory.exists() && !directory.mkdirs()) error("Не удалось создать закрытое хранилище фото COMMUNITY.")
        val used = requireNotNull(directory.listFiles()) { "Не удалось проверить объём фотографий COMMUNITY." }
            .filter { it.isFile }.sumOf { it.length() }
        require(used < MAX_TOTAL_BYTES) { "Локальное место для медиа COMMUNITY заполнено." }
        val name = "${UUID.randomUUID()}.img"
        val target = File(directory, name)
        val temporary = File(directory, "${UUID.randomUUID()}.tmp")
        try {
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(temporary).use { output ->
                    val buffer = ByteArray(COPY_BUFFER_BYTES)
                    var copied = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        require(count > 0) { "Чтение выбранного изображения остановилось." }
                        copied += count
                        require(copied <= MAX_PHOTO_BYTES) { "Фото превышает лимит ${MAX_PHOTO_BYTES / (1024 * 1024)} МБ." }
                        output.write(buffer, 0, count)
                    }
                    require(copied > 0L) { "Выбранный файл пуст." }
                    output.fd.sync()
                }
            } ?: error("Не удалось открыть выбранное фото.")
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(temporary.absolutePath, options)
            require(options.outWidth > 0 && options.outHeight > 0 &&
                options.outWidth.toLong() * options.outHeight <= 32_000_000L) { "Изображение повреждено или превышает допустимое разрешение 32 Мп." }
            require(used + temporary.length() <= MAX_TOTAL_BYTES) { "Фото превысит общий лимит хранилища COMMUNITY." }
            check(temporary.renameTo(target)) { "Не удалось завершить сохранение фото COMMUNITY." }
            name
        } catch (error: Exception) {
            temporary.delete()
            target.delete()
            throw error
        }
    }
    }

    fun file(name: String): File {
        require(isSafeName(name)) { "Имя файла COMMUNITY недопустимо." }
        return File(directory, name)
    }

    fun delete(name: String): Boolean = withRestoreDocumentWrite({ false }) {
        synchronized(PHOTO_LOCK) {
            runCatching {
                val target = file(name)
                !target.exists() || (target.isFile && target.delete())
            }.getOrDefault(false)
        }
    }

    fun totalBytes(): Long = synchronized(PHOTO_LOCK) { directory.listFiles().orEmpty().filter { it.isFile }.sumOf { it.length() } }

    private fun isSafeName(name: String): Boolean = name.matches(Regex("[0-9a-fA-F-]{36}\\.img"))

    companion object {
        const val MAX_PHOTO_BYTES = 6L * 1024L * 1024L
        const val MAX_TOTAL_BYTES = 40L * 1024L * 1024L
        const val MAX_PHOTOS_PER_DRAFT = 5
        private const val COPY_BUFFER_BYTES = 8 * 1024
        private val PHOTO_LOCK = Any()
    }
}
