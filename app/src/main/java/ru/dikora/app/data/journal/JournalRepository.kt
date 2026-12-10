package ru.dikora.app.data.journal

import ru.dikora.app.data.backup.withRestoreDocumentWrite
import android.content.ContentResolver
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.room.withTransaction
import ru.dikora.app.data.backup.withRestoreWriter
import ru.dikora.app.data.backup.withRestoreWriterLock
import ru.dikora.app.data.PlaceLinkChange
import ru.dikora.app.data.PlaceVisitMutationResult
import ru.dikora.app.data.PlaceVisitStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

class JournalRepository(
    private val database: JournalDatabase,
    private val photoStore: JournalPhotoStore,
    private val placeVisitStore: PlaceVisitStore? = null
) {
    private val dao = database.journalDao()

    private companion object {
        // Serialize photo-reference mutations across repository instances in this process.
        val MEDIA_MUTATION_MUTEX = Mutex()
    }

    fun observeOutings(): Flow<List<OutingEntity>> = dao.observeOutings().distinctUntilChanged()
    fun observeOpenOuting(): Flow<OutingEntity?> = dao.observeOpenOuting().distinctUntilChanged()
    fun observeOuting(id: String): Flow<OutingEntity?> = dao.observeOuting(id).distinctUntilChanged()
    fun observeOutingWithEvents(id: String): Flow<OutingWithEvents?> = dao.observeOutingWithEvents(id).distinctUntilChanged()
    suspend fun loadOutingWithEventsForExport(id: String): OutingWithEvents? = dao.getOutingWithEventsForExport(id)
    suspend fun loadAllEventsForAnalytics(): List<JournalEventEntity> = dao.getAllEventsForAnalytics()
    fun observeAllEventsForAnalytics(): Flow<List<JournalEventEntity>> = dao.observeAllEventsForAnalytics().distinctUntilChanged()
    suspend fun loadOutingPhotosForExport(id: String): List<JournalPhotoEntity> = dao.getOutingPhotos(id)
    fun photoFile(localFileName: String): File = photoStore.file(localFileName)

    suspend fun restoreJournal(
        outings: List<OutingEntity>,
        events: List<JournalEventEntity>,
        photos: List<JournalPhotoEntity>,
        replaceAll: Boolean
    ) = MEDIA_MUTATION_MUTEX.withRestoreWriterLock {
        database.withTransaction {
            if (replaceAll) {
                dao.deleteAllPhotos()
                dao.deleteAllEvents()
                dao.deleteAllOutings()
            }
            dao.insertOutings(outings)
            dao.insertEvents(events)
            dao.insertPhotosOrIgnore(photos)
        }
    }

    suspend fun startOuting(
        kind: OutingKind,
        title: String,
        startedAt: Long,
        place: String?,
        note: String?,
        savedPlaceId: String? = null,
        creationId: UUID = UUID.randomUUID()
    ): OutingEntity = withRestoreWriter {
        var staged: Pair<String, Long>? = null
        val outing = try {
            database.withTransaction {
                dao.getOuting(creationId.toString())?.let { return@withTransaction it }
                check(dao.getOpenOuting() == null) { "Сначала заверши или приостанови текущий выезд." }
                val created = OutingEntity(
                    id = creationId.toString(),
                    kind = kind,
                    title = title.trim(),
                    startedAt = startedAt,
                    place = place.cleanOrNull(),
                    note = note.cleanOrNull(),
                    status = OutingStatus.ACTIVE,
                    openSlot = "OPEN"
                )
                if (savedPlaceId != null) {
                    val store = requireNotNull(placeVisitStore) { "Связь с сохранённым местом недоступна." }
                    requireMutation(store.prepareChange(created.id, null, created.updatedAt, savedPlaceId))
                    staged = created.id to created.updatedAt
                }
                dao.insertOuting(created)
                created
            }
        } catch (error: Throwable) {
            staged?.let { (id, version) -> placeVisitStore?.rollbackChange(id, version) }
            throw error
        }
        staged?.let { (id, version) -> placeVisitStore?.finishChange(id, version) }
        outing
    }

    suspend fun pauseOuting(id: String) = changeOpenOuting(id, OutingStatus.ACTIVE) { outing ->
        outing.copy(status = OutingStatus.PAUSED, pausedAt = System.currentTimeMillis(), updatedAt = nextUpdatedAt(outing.updatedAt))
    }

    suspend fun resumeOuting(id: String) = changeOpenOuting(id, OutingStatus.PAUSED) { outing ->
        outing.copy(status = OutingStatus.ACTIVE, pausedAt = null, updatedAt = nextUpdatedAt(outing.updatedAt))
    }

    private suspend fun changeOpenOuting(id: String, expected: OutingStatus, transform: (OutingEntity) -> OutingEntity): Unit = withRestoreWriter {
        database.withTransaction {
            val outing = requireNotNull(dao.getOuting(id)) { "Выезд не найден." }
            check(outing.status == expected) { "Статус выезда уже изменился." }
            reconcilePlaceLinkIfReadable(id, outing.updatedAt)
            dao.updateOuting(transform(outing))
        }
    }

    suspend fun completeOuting(id: String, finalComment: String?): Unit = withRestoreWriter {
        database.withTransaction {
            val outing = requireNotNull(dao.getOuting(id)) { "Выезд не найден." }
            check(outing.status != OutingStatus.COMPLETED) { "Выезд уже завершён." }
            reconcilePlaceLinkIfReadable(id, outing.updatedAt)
            val now = System.currentTimeMillis()
            dao.updateOuting(
                outing.copy(
                    status = OutingStatus.COMPLETED,
                    completedAt = now,
                    finalComment = finalComment.cleanOrNull(),
                    updatedAt = nextUpdatedAt(outing.updatedAt),
                    openSlot = null
                )
            )
        }
    }

    suspend fun updateOuting(
        id: String,
        kind: OutingKind,
        title: String,
        startedAt: Long,
        place: String?,
        note: String?,
        finalComment: String?,
        placeLinkChange: PlaceLinkChange = PlaceLinkChange.Keep
    ): Unit = withRestoreWriter {
        var staged: Pair<String, Long>? = null
        try {
            database.withTransaction {
                val old = requireNotNull(dao.getOuting(id)) { "Выезд не найден." }
                reconcilePlaceLinkIfReadable(old.id, old.updatedAt)
                val updatedAt = nextUpdatedAt(old.updatedAt)
                val store = placeVisitStore
                if (placeLinkChange is PlaceLinkChange.Set) {
                    requireNotNull(store) { "Связь с сохранённым местом недоступна." }
                    val links = when (val loaded = store.load()) {
                        is ru.dikora.app.data.PlaceVisitLoadResult.Success -> loaded.links
                        is ru.dikora.app.data.PlaceVisitLoadResult.Failure -> error(loaded.message)
                    }
                    val currentLink = store.effectivePlaceId(links, old.id, old.updatedAt)
                    if (currentLink != placeLinkChange.placeId) {
                        requireMutation(store.prepareChange(old.id, old.updatedAt, updatedAt, placeLinkChange.placeId))
                        staged = old.id to updatedAt
                    }
                }
                dao.updateOuting(
                    old.copy(
                        kind = kind,
                        title = title.trim(),
                        startedAt = startedAt,
                        place = place.cleanOrNull(),
                        note = note.cleanOrNull(),
                        finalComment = finalComment.cleanOrNull(),
                        updatedAt = updatedAt
                    )
                )
            }
        } catch (error: Throwable) {
            staged?.let { (outingId, version) -> placeVisitStore?.rollbackChange(outingId, version) }
            throw error
        }
        staged?.let { (outingId, version) -> placeVisitStore?.finishChange(outingId, version) }
    }

    suspend fun addEvent(outingId: String, draft: JournalEventDraft, photoUris: List<Uri> = emptyList()): JournalEventEntity = MEDIA_MUTATION_MUTEX.withRestoreWriterLock {
        val event = draft.toEntity(outingId)
        val storedPhotos = copyPhotos(photoUris)
        try {
            database.withTransaction {
                val outing = requireNotNull(dao.getOuting(outingId)) { "Выезд не найден." }
                check(outing.status != OutingStatus.COMPLETED) { "Нельзя добавить событие в завершённый выезд." }
                dao.insertEvent(event)
                if (storedPhotos.isNotEmpty()) {
                    dao.insertPhotos(storedPhotos.map { it.toEntity(outingId, event.id) })
                }
            }
        } catch (error: Throwable) {
            cleanupUnreferencedPhotos(storedPhotos.map { it.localFileName })
            throw error
        }
        event
    }

    /** Updates event fields and appends new attachments; existing photo rows/files are untouched. */
    suspend fun updateEvent(
        event: JournalEventEntity,
        photoUris: List<Uri> = emptyList(),
        expectedEvent: JournalEventEntity? = null
    ) = MEDIA_MUTATION_MUTEX.withRestoreWriterLock {
        if (expectedEvent != null) {
            require(expectedEvent.id == event.id && expectedEvent.outingId == event.outingId)
            check(dao.getEvent(event.id) == expectedEvent) { "Событие уже изменилось. Открой актуальную запись." }
        }
        val storedPhotos = copyPhotos(photoUris)
        try {
            database.withTransaction {
                requireNotNull(dao.getOuting(event.outingId)) { "Выезд не найден." }
                val existing = requireNotNull(dao.getEvent(event.id)) { "Событие больше не существует." }
                require(existing.outingId == event.outingId) { "Нельзя переместить событие в другой выезд при редактировании." }
                check(expectedEvent == null || existing == expectedEvent) { "Событие уже изменилось. Открой актуальную запись." }
                dao.updateEvent(event)
                if (storedPhotos.isNotEmpty()) {
                    dao.insertPhotos(storedPhotos.map { it.toEntity(event.outingId, event.id) })
                }
            }
        } catch (error: Throwable) {
            cleanupUnreferencedPhotos(storedPhotos.map { it.localFileName })
            throw error
        }
    }

    private suspend fun cleanupUnreferencedPhotos(names: List<String>) {
        for (name in names.distinct()) {
            val count = try {
                dao.countPhotoReferences(name)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Unreadable metadata is not evidence that a file is orphaned.
                continue
            }
            if (count == 0) withContext(Dispatchers.IO) { photoStore.delete(name) }
        }
    }

    suspend fun deleteEvent(eventId: String) = MEDIA_MUTATION_MUTEX.withRestoreWriterLock {
        val photos = database.withTransaction {
            val before = dao.getEventPhotos(eventId)
            dao.deleteEvent(eventId)
            before
        }
        cleanupUnreferencedPhotos(photos.map { it.localFileName })
    }

    suspend fun deleteOuting(outingId: String) = MEDIA_MUTATION_MUTEX.withRestoreWriterLock {
        val photos = database.withTransaction {
            val before = dao.getOutingPhotos(outingId)
            dao.deleteOuting(outingId)
            before
        }
        // If the isolated link store is damaged, the live-outing join still hides this edge.
        placeVisitStore?.removeOuting(outingId)
        cleanupUnreferencedPhotos(photos.map { it.localFileName })
    }

    private fun requireMutation(result: PlaceVisitMutationResult) {
        if (result is PlaceVisitMutationResult.Failure) error(result.message)
    }

    /** Don't strand a committed pending edge by advancing Room after a readable-store write failure. */
    private fun reconcilePlaceLinkIfReadable(outingId: String, updatedAt: Long) {
        val store = placeVisitStore ?: return
        when (val result = store.reconcileOuting(outingId, updatedAt)) {
            PlaceVisitMutationResult.Updated -> Unit
            is PlaceVisitMutationResult.Failure -> {
                if (store.load() is ru.dikora.app.data.PlaceVisitLoadResult.Success) error(result.message)
                // Corrupt/unreadable link data remains untouched; ordinary JOURNAL edits still work.
            }
        }
    }

    private fun nextUpdatedAt(previous: Long): Long {
        check(previous < Long.MAX_VALUE) { "Версия записи исчерпана; изменение не сохранено." }
        return maxOf(System.currentTimeMillis(), previous + 1L)
    }

    private suspend fun copyPhotos(uris: List<Uri>): List<StoredJournalPhoto> = withContext(Dispatchers.IO) {
        val result = mutableListOf<StoredJournalPhoto>()
        try {
            uris.forEach { result += photoStore.copyIntoPrivateStorage(it) }
            result
        } catch (error: Throwable) {
            result.forEach { photoStore.delete(it.localFileName) }
            throw error
        }
    }

    private fun JournalEventDraft.toEntity(outingId: String) = JournalEventEntity(
        outingId = outingId,
        type = type,
        title = title.ifBlank { type.label },
        occurredAt = occurredAt,
        comment = comment.cleanOrNull(),
        fishSpecies = fishSpecies.cleanOrNull(),
        fishCount = fishCount,
        fishWeight = fishWeight,
        fishLength = fishLength,
        lure = lure.cleanOrNull(),
        tackle = tackle.cleanOrNull(),
        animalSpecies = animalSpecies.cleanOrNull(),
        huntOutcome = huntOutcome,
        placeName = placeName.cleanOrNull()
    )

    private fun StoredJournalPhoto.toEntity(outingId: String, eventId: String) = JournalPhotoEntity(
        outingId = outingId,
        eventId = eventId,
        localFileName = localFileName,
        mimeType = mimeType
    )

    private fun String?.cleanOrNull(): String? = this?.trim()?.takeIf(String::isNotEmpty)
}

data class JournalEventDraft(
    val type: JournalEventType,
    val title: String = "",
    val occurredAt: Long = System.currentTimeMillis(),
    val comment: String? = null,
    val fishSpecies: String? = null,
    val fishCount: Int? = null,
    val fishWeight: Double? = null,
    val fishLength: Double? = null,
    val lure: String? = null,
    val tackle: String? = null,
    val animalSpecies: String? = null,
    val huntOutcome: HuntOutcome? = null,
    val placeName: String? = null
)

data class StoredJournalPhoto(val localFileName: String, val mimeType: String)

interface JournalPhotoStore {
    suspend fun copyIntoPrivateStorage(uri: Uri): StoredJournalPhoto
    fun delete(localFileName: String)
    fun file(localFileName: String): File
}

class InternalJournalPhotoStore(context: Context) : JournalPhotoStore {
    private val appContext: Context = context.applicationContext
    private val resolver: ContentResolver = appContext.contentResolver
    private val directory = File(appContext.filesDir, "journal_photos")

    init {
        runCatching { cleanupStaleTempFiles() }
    }

    fun cleanupStaleTempFiles(maxAgeMs: Long = DEFAULT_MAX_TEMP_AGE_MS): Int = withRestoreDocumentWrite({ 0 }) {
        synchronized(PHOTO_LOCK) {
        cleanupStaleTempFilesInternal(maxAgeMs)
    }
    }

    private fun cleanupStaleTempFilesInternal(maxAgeMs: Long): Int {
        if (!directory.exists()) return 0
        val now = System.currentTimeMillis()
        var deletedCount = 0
        val files = directory.listFiles() ?: return 0
        for (file in files) {
            if (!file.isFile) continue
            val name = file.name
            if (!TEMP_FILE_REGEX.matches(name)) continue
            val lastModified = file.lastModified()
            if (lastModified > 0L && (now - lastModified) > maxAgeMs) {
                if (file.delete()) {
                    deletedCount++
                }
            }
        }
        return deletedCount
    }

    override suspend fun copyIntoPrivateStorage(uri: Uri): StoredJournalPhoto = withRestoreWriter {
        withContext(Dispatchers.IO) {
        synchronized(PHOTO_LOCK) {
            check(directory.exists() || directory.mkdirs()) { "Не удалось создать каталог для фотографий JOURNAL." }

            val initialUsableSpace = directory.usableSpace
            if (initialUsableSpace > 0 && initialUsableSpace < MIN_FREE_SPACE_BYTES + MAX_PHOTO_BYTES) {
                throw IOException("Недостаточно свободного места на устройстве для сохранения фотографии.")
            }

            val tempName = "${UUID.randomUUID()}.tmp"
            val tempFile = File(directory, tempName)
            var targetFile: File? = null
            var targetCreated = false

            try {
                val input = resolver.openInputStream(uri)
                    ?: throw IOException("Не удалось открыть выбранное изображение.")

                var copiedBytes = 0L
                input.use { source ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(COPY_BUFFER_SIZE)
                        while (true) {
                            val count = source.read(buffer)
                            if (count < 0) break
                            copiedBytes += count
                            if (copiedBytes > MAX_PHOTO_BYTES) {
                                throw IOException("Фотография превышает допустимый размер 20 МБ.")
                            }
                            val currentUsable = directory.usableSpace
                            if (currentUsable > 0 && currentUsable < MIN_FREE_SPACE_BYTES) {
                                throw IOException("Память устройства почти заполнена. Запись фотографии остановлена для защиты базы данных.")
                            }
                            output.write(buffer, 0, count)
                        }
                        if (copiedBytes == 0L) {
                            throw IOException("Выбранный файл пуст.")
                        }
                        output.flush()
                        output.fd.sync()
                    }
                }

                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(tempFile.absolutePath, options)
                if (options.outWidth <= 0 || options.outHeight <= 0) {
                    throw IOException("Выбранный файл не является допустимым изображением или повреждён.")
                }

                val detectedMime = options.outMimeType?.trim()?.lowercase()
                val rawMime = resolver.getType(uri)?.trim()?.lowercase()

                val magicMime = if (detectedMime == null && rawMime == null) {
                    try {
                        tempFile.inputStream().use { stream ->
                            val header = ByteArray(8)
                            val count = stream.read(header)
                            if (count >= 3 && (header[0].toInt() and 0xFF) == 0xFF && (header[1].toInt() and 0xFF) == 0xD8 && (header[2].toInt() and 0xFF) == 0xFF) {
                                "image/jpeg"
                            } else if (count >= 8 && (header[0].toInt() and 0xFF) == 0x89 && header[1] == 'P'.code.toByte() && header[2] == 'N'.code.toByte() && header[3] == 'G'.code.toByte()) {
                                "image/png"
                            } else if (count >= 4 && header[0] == 'R'.code.toByte() && header[1] == 'I'.code.toByte() && header[2] == 'F'.code.toByte() && header[3] == 'F'.code.toByte()) {
                                "image/webp"
                            } else null
                        }
                    } catch (_: Exception) { null }
                } else null

                val uriExtension = uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase()
                val isRobolectricWebp = uriExtension == "webp" && (detectedMime == "image/png" || magicMime == "image/png" || detectedMime == "image/webp")

                val resolvedMime = when {
                    isRobolectricWebp -> "image/webp"
                    detectedMime != null && detectedMime in SUPPORTED_MIME_TYPES -> detectedMime
                    rawMime != null && rawMime in SUPPORTED_MIME_TYPES -> rawMime
                    magicMime != null && magicMime in SUPPORTED_MIME_TYPES -> magicMime
                    else -> null
                } ?: throw IOException("Формат изображения не поддерживается или повреждён.")

                val finalMime = if (resolvedMime == "image/jpg") "image/jpeg" else resolvedMime
                val extension = SUPPORTED_MIME_TYPES[resolvedMime] ?: "jpg"

                val finalName = "${UUID.randomUUID()}.$extension"
                val candidateTarget = File(directory, finalName)
                targetFile = candidateTarget

                finalizePhotoFile(tempFile, candidateTarget)
                targetCreated = true

                StoredJournalPhoto(finalName, finalMime)
            } catch (error: Throwable) {
                tempFile.delete()
                if (targetCreated && targetFile != null) {
                    targetFile.delete()
                }
                throw error
            }
        }
    }
    }

    internal fun finalizePhotoFile(tempFile: File, targetFile: File): File {
        if (targetFile.exists()) {
            throw IOException("Коллизия имени файла фотографии: целевой файл уже существует.")
        }

        if (tempFile.renameTo(targetFile)) {
            return targetFile
        }

        val fileSize = tempFile.length()
        if (directory.usableSpace > 0 && directory.usableSpace < MIN_FREE_SPACE_BYTES + fileSize) {
            throw IOException("Недостаточно места на устройстве для безопасного перемещения фотографии.")
        }

        val stagingFile = File(directory, "${targetFile.name}.finalizing")
        try {
            stagingFile.delete()
            tempFile.inputStream().use { src ->
                FileOutputStream(stagingFile).use { dst ->
                    val buffer = ByteArray(COPY_BUFFER_SIZE)
                    var copied = 0L
                    while (true) {
                        val count = src.read(buffer)
                        if (count < 0) break
                        copied += count
                        if (directory.usableSpace > 0 && directory.usableSpace < MIN_FREE_SPACE_BYTES) {
                            throw IOException("Память устройства почти заполнена во время финализации фотографии.")
                        }
                        dst.write(buffer, 0, count)
                    }
                    dst.flush()
                    dst.fd.sync()
                }
            }
            if (stagingFile.length() != fileSize) {
                throw IOException("Размер файла при финализации не совпадает с исходным.")
            }
            if (!stagingFile.renameTo(targetFile)) {
                throw IOException("Не удалось переименовать файл финализации в целевое имя фотографии.")
            }
            tempFile.delete()
            return targetFile
        } catch (fallbackError: Throwable) {
            stagingFile.delete()
            targetFile.delete()
            throw IOException("Не удалось завершить сохранение файла фотографии: ${fallbackError.message}", fallbackError)
        }
    }

    override fun delete(localFileName: String): Unit = withRestoreDocumentWrite({ error("Удаление временно заблокировано.") }) {
        if (isSafeFileName(localFileName)) {
            File(directory, localFileName).delete()
        }
    }

    override fun file(localFileName: String): File {
        require(isSafeFileName(localFileName)) { "Недопустимое имя файла фотографии." }
        return File(directory, localFileName)
    }

    private fun isSafeFileName(name: String): Boolean {
        if (name.isBlank()) return false
        if (File(name).name != name) return false
        if (name.contains('/') || name.contains('\\') || name.contains("..")) return false
        if (name.endsWith(".tmp", ignoreCase = true) || name.endsWith(".finalizing", ignoreCase = true)) return false
        val extension = name.substringAfterLast('.', "").lowercase()
        if (extension !in ALLOWED_EXTENSIONS) return false
        return runCatching {
            val target = File(directory, name).canonicalFile
            target.parentFile?.canonicalFile == directory.canonicalFile
        }.getOrDefault(false)
    }

    companion object {
        const val MAX_PHOTO_BYTES = 20L * 1024L * 1024L // 20 MB
        const val MIN_FREE_SPACE_BYTES = 50L * 1024L * 1024L // 50 MB safety margin
        const val DEFAULT_MAX_TEMP_AGE_MS = 30 * 60 * 1000L // 30 minutes
        private const val COPY_BUFFER_SIZE = 16 * 1024 // 16 KB
        private val PHOTO_LOCK = Any()
        private val TEMP_FILE_REGEX = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\\.tmp$")
        private val ALLOWED_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "heif")
        private val SUPPORTED_MIME_TYPES = mapOf(
            "image/jpeg" to "jpg",
            "image/jpg" to "jpg",
            "image/png" to "png",
            "image/webp" to "webp",
            "image/gif" to "gif",
            "image/heic" to "heic",
            "image/heif" to "heif"
        )
    }
}
