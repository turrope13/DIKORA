package ru.dikora.app.data.weather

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

    fun copyFrom(uri: Uri): String {
        val resolver = appContext.contentResolver
        val mime = resolver.getType(uri).orEmpty()
        require(mime.startsWith("image/", ignoreCase = true)) { "Выбери файл изображения." }
        val used = directory.listFiles()?.filter(File::isFile)?.sumOf { it.length() } ?: 0L
        require(used < MAX_TOTAL_BYTES) { "Локальное место для фотографий WEATHER заполнено." }
        if (!directory.exists() && !directory.mkdirs()) error("Не удалось создать локальную папку фотографии.")

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Выбранный файл не удалось прочитать как изображение." }
        var sample = 1
        while (bounds.outWidth / sample > MAX_EDGE || bounds.outHeight / sample > MAX_EDGE) sample *= 2
        val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
            ?: error("Не удалось прочитать выбранное изображение.")
        val name = "${UUID.randomUUID()}.jpg"
        val target = File(directory, name)
        val temporary = File(directory, "$name.part")
        try {
            FileOutputStream(temporary).use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)) { "Не удалось подготовить фотографию." }
                output.fd.sync()
            }
            require(temporary.length() <= MAX_PHOTO_BYTES && used + temporary.length() <= MAX_TOTAL_BYTES) { "Фотография превышает лимит локального хранилища." }
            check(temporary.renameTo(target)) { "Не удалось завершить запись фотографии." }
            return name
        } catch (error: Exception) {
            temporary.delete()
            target.delete()
            throw error
        } finally {
            bitmap.recycle()
        }
    }

    fun file(name: String): File {
        require(isSafeName(name)) { "Имя файла фотографии недопустимо." }
        return File(directory, name)
    }

    fun delete(name: String): Boolean = runCatching { file(name).delete() || !file(name).exists() }.getOrDefault(false)

    private fun isSafeName(name: String): Boolean = name == File(name).name && !name.contains('/') && !name.contains('\\') && name.endsWith(".jpg")

    private companion object {
        const val MAX_EDGE = 1600
        const val JPEG_QUALITY = 86
        const val MAX_PHOTO_BYTES = 5L * 1024L * 1024L
        const val MAX_TOTAL_BYTES = 30L * 1024L * 1024L
    }
}
