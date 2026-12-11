package ru.dikora.app.data.weather

import ru.dikora.app.data.backup.withRestoreDocumentWrite
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/** Compressed, private app-files image store. Image bytes are never embedded in SharedPreferences JSON. */
class WeatherPhotoStore(context: Context) {
    private val appContext = context.applicationContext
    private val directory = File(appContext.filesDir, "weather/photos")

    fun copyFrom(uri: Uri): String = withRestoreDocumentWrite({ error("Запись временно заблокирована.") }) {
        synchronized(PHOTO_LOCK) {
        val resolver = appContext.contentResolver
        val mime = resolver.getType(uri).orEmpty()
        require(mime.startsWith("image/", ignoreCase = true)) { "Выбери файл изображения." }
        if (!directory.exists() && !directory.mkdirs()) error("Не удалось создать локальную папку фотографии.")
        val used = requireNotNull(directory.listFiles()) { "Не удалось проверить объём фотографий WEATHER." }
            .filter(File::isFile).sumOf { it.length() }
        require(used < MAX_TOTAL_BYTES) { "Локальное место для фотографий WEATHER заполнено." }

        val name = "${UUID.randomUUID()}.jpg"
        val target = File(directory, name)
        val temporary = File(directory, "$name.part")
        val inputCopy = File(directory, "$name.source.part")
        var bitmap: Bitmap? = null
        var committed = false
        try {
            // Freeze the selected input once: a content provider can return different bytes
            // on repeated opens. Bound the encoded input before decoding its pixels.
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(inputCopy).use { output ->
                    val buffer = ByteArray(8192)
                    var copied = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        require(count > 0) { "Чтение выбранного изображения остановилось." }
                        copied += count
                        require(copied <= MAX_INPUT_BYTES) { "Исходное изображение превышает 20 МБ." }
                        output.write(buffer, 0, count)
                    }
                    require(copied > 0) { "Выбранный файл пуст." }
                }
            } ?: error("Не удалось открыть выбранное изображение.")
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(inputCopy.absolutePath, bounds)
            require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Выбранный файл не удалось прочитать как изображение." }
            val edge = maxOf(bounds.outWidth, bounds.outHeight).toLong()
            var sample = 1
            while ((edge + sample - 1) / sample > MAX_EDGE) sample *= 2
            val decoded = BitmapFactory.decodeFile(inputCopy.absolutePath, BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }) ?: error("Не удалось прочитать выбранное изображение.")
            bitmap = decoded
            require(decoded.width <= MAX_EDGE && decoded.height <= MAX_EDGE) { "Декодированное изображение превышает допустимый размер." }
            FileOutputStream(temporary).use { output ->
                check(decoded.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)) { "Не удалось подготовить фотографию." }
                output.fd.sync()
            }
            require(temporary.length() in 1..MAX_PHOTO_BYTES && used + temporary.length() <= MAX_TOTAL_BYTES) { "Фотография превышает лимит локального хранилища." }
            check(temporary.renameTo(target)) { "Не удалось завершить запись фотографии." }
            committed = true
            name
        } finally {
            bitmap?.recycle()
            inputCopy.delete()
            temporary.delete()
            if (!committed) target.delete()
        }
    }
    }

    fun file(name: String): File {
        require(isSafeName(name)) { "Имя файла фотографии недопустимо." }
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

    private fun isSafeName(name: String): Boolean = ru.dikora.app.data.isSafeLocalPhotoName(name) && name.endsWith(".jpg")

    private companion object {
        val PHOTO_LOCK = Any()
        const val MAX_INPUT_BYTES = 20L * 1024L * 1024L
        const val MAX_EDGE = 1600
        const val JPEG_QUALITY = 86
        const val MAX_PHOTO_BYTES = 5L * 1024L * 1024L
        const val MAX_TOTAL_BYTES = 30L * 1024L * 1024L
    }
}
