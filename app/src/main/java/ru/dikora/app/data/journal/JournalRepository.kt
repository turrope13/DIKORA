package ru.dikora.app.data.journal

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.room.withTransaction
import ru.dikora.app.data.PlaceLinkChange
import ru.dikora.app.data.PlaceVisitMutationResult
import ru.dikora.app.data.PlaceVisitStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

class JournalRepository(
    private val database: JournalDatabase,
    private val photoStore: JournalPhotoStore,
    private val placeVisitStore: PlaceVisitStore? = null
) {
    private val dao = database.journalDao()

    fun observeOutings(): Flow<List<OutingEntity>> = dao.observeOutings()
    fun observeOpenOuting(): Flow<OutingEntity?> = dao.observeOpenOuting()
    fun observeOuting(id: String): Flow<OutingEntity?> = dao.observeOuting(id)
    fun observeOutingWithEvents(id: String): Flow<OutingWithEvents?> = dao.observeOutingWithEvents(id)
    suspend fun loadOutingWithEventsForExport(id: String): OutingWithEvents? = dao.getOutingWithEventsForExport(id)
    suspend fun loadAllEventsForAnalytics(): List<JournalEventEntity> = dao.getAllEventsForAnalytics()
    suspend fun loadOutingPhotosForExport(id: String): List<JournalPhotoEntity> = dao.getOutingPhotos(id)
    fun photoFile(localFileName: String): File = photoStore.file(localFileName)

    suspend fun startOuting(
        kind: OutingKind,
        title: String,
        startedAt: Long,
        place: String?,
        note: String?,
        savedPlaceId: String? = null
    ): OutingEntity {
        var staged: Pair<String, Long>? = null
        val outing = try {
            database.withTransaction {
                check(dao.getOpenOuting() == null) { "Сначала заверши или приостанови текущий выезд." }
                val created = OutingEntity(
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
        return outing
    }

    suspend fun pauseOuting(id: String) = changeOpenOuting(id, OutingStatus.ACTIVE) { outing ->
        outing.copy(status = OutingStatus.PAUSED, pausedAt = System.currentTimeMillis(), updatedAt = System.currentTimeMillis())
    }

    suspend fun resumeOuting(id: String) = changeOpenOuting(id, OutingStatus.PAUSED) { outing ->
        outing.copy(status = OutingStatus.ACTIVE, pausedAt = null, updatedAt = System.currentTimeMillis())
    }

    private suspend fun changeOpenOuting(id: String, expected: OutingStatus, transform: (OutingEntity) -> OutingEntity) {
        database.withTransaction {
            val outing = requireNotNull(dao.getOuting(id)) { "Выезд не найден." }
            check(outing.status == expected) { "Статус выезда уже изменился." }
            reconcilePlaceLinkIfReadable(id, outing.updatedAt)
            dao.updateOuting(transform(outing))
        }
    }

    suspend fun completeOuting(id: String, finalComment: String?) {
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
                    updatedAt = now,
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
    ) {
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

    suspend fun addEvent(outingId: String, draft: JournalEventDraft, photoUris: List<Uri> = emptyList()): JournalEventEntity {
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
            cleanupStagedPhotosOnlyWhenUnreferenced(event.id, storedPhotos)
            throw error
        }
        return event
    }

    /** Updates event fields and appends new attachments; existing photo rows/files are untouched. */
    suspend fun updateEvent(event: JournalEventEntity, photoUris: List<Uri> = emptyList()) {
        val storedPhotos = copyPhotos(photoUris)
        try {
            database.withTransaction {
                requireNotNull(dao.getOuting(event.outingId)) { "Выезд не найден." }
                dao.updateEvent(event)
                if (storedPhotos.isNotEmpty()) {
                    dao.insertPhotos(storedPhotos.map { it.toEntity(event.outingId, event.id) })
                }
            }
        } catch (error: Throwable) {
            cleanupStagedPhotosOnlyWhenUnreferenced(event.id, storedPhotos)
            throw error
        }
    }

    private suspend fun cleanupStagedPhotosOnlyWhenUnreferenced(eventId: String, staged: List<StoredJournalPhoto>) {
        if (staged.isEmpty()) return
        val referencedNames = try {
            dao.getEventPhotos(eventId).mapTo(mutableSetOf()) { it.localFileName }
        } catch (_: Exception) {
            // A failed verification is not proof that Room rolled back. Retain private files rather than risk dangling links.
            return
        }
        staged.filterNot { it.localFileName in referencedNames }.forEach { photoStore.delete(it.localFileName) }
    }

    suspend fun deleteEvent(eventId: String) {
        val photos = dao.getEventPhotos(eventId)
        database.withTransaction { dao.deleteEvent(eventId) }
        photos.forEach { photoStore.delete(it.localFileName) }
    }

    suspend fun deleteOuting(outingId: String) {
        val photos = dao.getOutingPhotos(outingId)
        database.withTransaction { dao.deleteOuting(outingId) }
        // If the isolated link store is damaged, the live-outing join still hides this edge.
        placeVisitStore?.removeOuting(outingId)
        photos.forEach { photoStore.delete(it.localFileName) }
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

    private fun nextUpdatedAt(previous: Long): Long = maxOf(System.currentTimeMillis(), previous + 1L)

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
    private val resolver: ContentResolver = context.applicationContext.contentResolver
    private val directory = File(context.applicationContext.filesDir, "journal_photos").apply { mkdirs() }

    override suspend fun copyIntoPrivateStorage(uri: Uri): StoredJournalPhoto = withContext(Dispatchers.IO) {
        val mime = resolver.getType(uri)?.takeIf { it.startsWith("image/") } ?: "image/jpeg"
        val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)?.take(8) ?: "jpg"
        val name = "${UUID.randomUUID()}.$extension"
        val target = File(directory, name)
        try {
            val input = resolver.openInputStream(uri) ?: throw IOException("Не удалось открыть выбранное изображение.")
            input.use { source -> target.outputStream().use { output -> source.copyTo(output) } }
            StoredJournalPhoto(name, mime)
        } catch (error: Throwable) {
            target.delete()
            throw error
        }
    }

    override fun delete(localFileName: String) {
        // Only accept a filename, never a path supplied by the database or picker.
        if (File(localFileName).name == localFileName) File(directory, localFileName).delete()
    }

    override fun file(localFileName: String): File = File(directory, File(localFileName).name)
}
