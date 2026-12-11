package ru.dikora.app.data

import ru.dikora.app.data.backup.withRestoreDocumentWrite
import ru.dikora.app.data.backup.withRestoreWriter
import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import ru.dikora.app.data.backup.withRestoreWriterResult
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

interface PlaceRepository {
    fun loadPlaces(): PlaceLoadResult
    suspend fun savePlace(draft: PlaceDraft, newPhotoUris: List<Uri> = emptyList()): Result<PlaceSaveOutcome>
    suspend fun deletePlace(id: String): Result<PlaceDeleteOutcome>
    suspend fun setFavorite(id: String, favorite: Boolean): Result<Unit>
    fun photoFile(fileName: String): File
}

/** UI-independent editor model. Existing file references are carried forward unless removed by the user. */
data class PlaceDraft(
    val id: String?,
    val name: String,
    val description: String,
    val category: PlaceCategory,
    val latitude: Double?,
    val longitude: Double?,
    val createdAt: Long?,
    val photoFileNames: List<String>,
    val isFavorite: Boolean,
    val isPrivate: Boolean = true
)

data class PlaceSaveOutcome(val place: PlaceEntry, val photosLeftBehind: Int = 0)
data class PlaceDeleteOutcome(val photosLeftBehind: Int = 0)

interface PlacePhotoStorage {
    suspend fun copyFrom(uri: Uri): String
    fun delete(fileName: String): Boolean
    fun file(fileName: String): File
}

class LocalPlaceRepository(
    private val storage: PlaceStorage,
    private val photoStorage: PlacePhotoStorage
) : PlaceRepository {
    private val mutationMutex = MAP_MUTATION_MUTEX

    override fun loadPlaces(): PlaceLoadResult = storage.loadPlaces()

    override suspend fun savePlace(draft: PlaceDraft, newPhotoUris: List<Uri>): Result<PlaceSaveOutcome> =
        withContext(Dispatchers.IO) {
            mutationMutex.withRestoreWriterResult {
                captureResult {
                    val cleanName = draft.name.trim()
                    require(cleanName.isNotEmpty()) { "Укажи название места." }
                    require((draft.latitude == null) == (draft.longitude == null)) {
                        "Укажи обе координаты или оставь обе пустыми."
                    }
                    if (draft.latitude != null && draft.longitude != null) {
                        require(CoordinateValidator.isValid(draft.latitude, draft.longitude)) {
                            "Координаты вне допустимого диапазона."
                        }
                    }

                    val initial = when (val result = storage.loadPlaces()) {
                        is PlaceLoadResult.Success -> result.places
                        is PlaceLoadResult.Failure -> error(result.message)
                    }
                    val oldEntry = draft.id?.let { id ->
                        val matches = initial.filter { it.id == id }
                        require(matches.size == 1) {
                            if (matches.isEmpty()) "Место больше не найдено." else "У места повторяется ID; изменение заблокировано для защиты данных."
                        }
                        matches.single()
                    }
                    val retainedPhotos = draft.photoFileNames.distinct()
                    require(retainedPhotos.all { name -> oldEntry?.photoFileNames?.contains(name) == true }) {
                        "Список сохранённых фотографий изменился. Перезагрузи место и повтори попытку."
                    }
                    require(newPhotoUris.isEmpty() || retainedPhotos.size + newPhotoUris.distinct().size <= MAX_PHOTOS_PER_PLACE) {
                        "Можно добавить не более $MAX_PHOTOS_PER_PLACE фотографий к одному месту."
                    }

                    val copiedPhotoNames = mutableListOf<String>()
                    try {
                        newPhotoUris.distinct().forEach { uri -> copiedPhotoNames += photoStorage.copyFrom(uri) }
                    } catch (error: Throwable) {
                        copiedPhotoNames.forEach(photoStorage::delete)
                        throw error
                    }

                    val entry = PlaceEntry(
                        id = oldEntry?.id ?: UUID.randomUUID().toString(),
                        name = cleanName,
                        note = draft.description.trim(),
                        createdAt = oldEntry?.createdAt ?: draft.createdAt ?: System.currentTimeMillis(),
                        category = draft.category,
                        latitude = draft.latitude,
                        longitude = draft.longitude,
                        photoFileNames = retainedPhotos + copiedPhotoNames,
                        isFavorite = draft.isFavorite,
                        // MAP is local and private by policy; incoming values cannot make a place public.
                        isPrivate = true
                    )

                    val updateResult = try {
                        storage.updatePlaces { latest ->
                            if (oldEntry == null) {
                                require(latest.none { it.id == entry.id }) { "Не удалось назначить уникальный ID месту." }
                                listOf(entry) + latest
                            } else {
                                val matches = latest.filter { it.id == oldEntry.id }
                                require(matches.size == 1) {
                                    "ID места изменился или стал неоднозначным. Перезагрузи каталог."
                                }
                                val latestEntry = matches.single()
                                require(latestEntry == oldEntry) {
                                    "Место изменилось во время редактирования. Перезагрузи его и повтори попытку."
                                }
                                latest.map { current -> if (current.id == oldEntry.id) entry else current }
                            }
                        }
                    } catch (cancelled: CancellationException) {
                        // Storage was invoked: persistence may already have occurred.
                        throw cancelled
                    } catch (error: Exception) {
                        // Only an explicit pre-write Rejected permits removing copies.
                        throw error
                    }

                    when (updateResult) {
                        is PlaceUpdateResult.Updated -> {
                            val candidates = oldEntry?.photoFileNames.orEmpty().toSet() - entry.photoFileNames.toSet()
                            val orphanCandidates = candidates.filterNot { fileName ->
                                updateResult.places.any { place -> fileName in place.photoFileNames }
                            }
                            val cleanupFailures = orphanCandidates.count { fileName -> !photoStorage.delete(fileName) }
                            PlaceSaveOutcome(entry, cleanupFailures)
                        }
                        is PlaceUpdateResult.Rejected -> {
                            copiedPhotoNames.forEach(photoStorage::delete)
                            error(updateResult.message)
                        }
                        is PlaceUpdateResult.WriteFailed -> {
                            // A failed commit can have an uncertain outcome; retain copies to avoid dangling references.
                            error(updateResult.message)
                        }
                    }
                }
            }
        }

    override suspend fun deletePlace(id: String): Result<PlaceDeleteOutcome> = withContext(Dispatchers.IO) {
        mutationMutex.withRestoreWriterResult {
            captureResult {
                var target: PlaceEntry? = null
                when (val update = storage.updatePlaces { current ->
                    val matches = current.filter { it.id == id }
                    require(matches.size == 1) {
                        if (matches.isEmpty()) "Место больше не найдено." else "Удаление заблокировано: у места повторяется ID."
                    }
                    target = matches.single()
                    current.filterNot { it.id == id }
                }) {
                    is PlaceUpdateResult.Updated -> {
                        val orphanCandidates = requireNotNull(target).photoFileNames
                            .filterNot { fileName -> update.places.any { fileName in it.photoFileNames } }
                        val cleanupFailures = orphanCandidates.count { fileName -> !photoStorage.delete(fileName) }
                        PlaceDeleteOutcome(cleanupFailures)
                    }
                    is PlaceUpdateResult.Rejected -> error(update.message)
                    is PlaceUpdateResult.WriteFailed -> error(update.message)
                }
            }
        }
    }

    override suspend fun setFavorite(id: String, favorite: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        mutationMutex.withRestoreWriterResult {
            captureResult {
                when (val update = storage.updatePlaces { current ->
                    val matches = current.count { it.id == id }
                    require(matches == 1) {
                        if (matches == 0) "Место больше не найдено." else "Избранное не изменено: у места повторяется ID."
                    }
                    current.map { place -> if (place.id == id) place.copy(isFavorite = favorite) else place }
                }) {
                    is PlaceUpdateResult.Updated -> Unit
                    is PlaceUpdateResult.Rejected -> error(update.message)
                    is PlaceUpdateResult.WriteFailed -> error(update.message)
                }
            }
        }
    }

    override fun photoFile(fileName: String): File = photoStorage.file(fileName)

    private companion object {
        val MAP_MUTATION_MUTEX = Mutex()
        const val MAX_PHOTOS_PER_PLACE = 6
    }
}

private suspend fun <T> captureResult(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (error: Exception) {
    Result.failure(error)
}

class InternalPlacePhotoStorage(context: Context) : PlacePhotoStorage {
    private val resolver = context.applicationContext.contentResolver
    private val directory = File(context.applicationContext.filesDir, "places/photos")

    override suspend fun copyFrom(uri: Uri): String = withRestoreWriter {
        withContext(Dispatchers.IO) {
        val coroutine = currentCoroutineContext()
        coroutine.ensureActive()
        val mimeType = resolver.getType(uri)
        require(mimeType?.startsWith("image/") == true) { "Выбери файл изображения." }
        synchronized(PHOTO_STORAGE_LOCK) {
            check(directory.exists() || directory.mkdirs()) { "Не удалось создать каталог фотографий." }
            val existingBytes = requireNotNull(directory.listFiles()) { "Не удалось проверить размер хранилища фотографий MAP." }
                .filter { it.isFile }.sumOf { it.length() }
            check(existingBytes < MAX_TOTAL_PHOTO_BYTES) {
                "Достигнут лимит локального хранилища фотографий MAP (256 МБ). Удали ненужные фото и повтори попытку."
            }
            val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
                ?.takeIf { it.matches(Regex("[A-Za-z0-9]{1,8}")) } ?: "img"
            val (fileName, target) = generateSequence {
                val candidate = "${UUID.randomUUID()}.$extension"
                candidate to File(directory, candidate)
            }.first { it.second.createNewFile() }
            try {
                val input = resolver.openInputStream(uri) ?: throw IOException("Не удалось открыть выбранное изображение.")
                input.use { source ->
                    target.outputStream().use { output ->
                        val budget = minOf(MAX_PHOTO_BYTES, MAX_TOTAL_PHOTO_BYTES - existingBytes)
                        copyPlacePhotoBytes(source, output, budget) { coroutine.ensureActive() }
                        output.fd.sync()
                    }
                }
                coroutine.ensureActive()
                val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeFile(target.absolutePath, bounds)
                require(bounds.outWidth > 0 && bounds.outHeight > 0 &&
                    bounds.outWidth.toLong() * bounds.outHeight <= 32_000_000L) {
                    "Изображение повреждено или превышает допустимое разрешение 32 Мп."
                }
                fileName
            } catch (error: Throwable) {
                target.delete()
                throw error
            }
        }
    }
    }

    override fun delete(fileName: String): Boolean = withRestoreDocumentWrite({ false }) {
        if (!isSafeFileName(fileName)) false
        else {
            val target = File(directory, fileName)
            !target.exists() || (target.isFile && runCatching { target.delete() }.getOrDefault(false))
        }
    }

    override fun file(fileName: String): File {
        require(isSafeFileName(fileName)) { "Недопустимое имя файла." }
        return File(directory, fileName)
    }

    private fun isSafeFileName(name: String): Boolean =
        isSafeLocalPhotoName(name)

    private companion object {
        val PHOTO_STORAGE_LOCK = Any()
        const val MAX_PHOTO_BYTES = 20L * 1024L * 1024L
        const val MAX_TOTAL_PHOTO_BYTES = 256L * 1024L * 1024L
    }
}
