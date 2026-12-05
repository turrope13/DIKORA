package ru.dikora.app.data.journal

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

class JournalRepository(
    private val database: JournalDatabase,
    private val photoStore: JournalPhotoStore
) {
    private val dao = database.journalDao()

    fun observeOutings(): Flow<List<OutingEntity>> = dao.observeOutings()
    fun observeOpenOuting(): Flow<OutingEntity?> = dao.observeOpenOuting()
    fun observeOuting(id: String): Flow<OutingEntity?> = dao.observeOuting(id)
    fun observeOutingWithEvents(id: String): Flow<OutingWithEvents?> = dao.observeOutingWithEvents(id)

    suspend fun startOuting(
        kind: OutingKind,
        title: String,
        startedAt: Long,
        place: String?,
        note: String?
    ): OutingEntity = database.withTransaction {
        check(dao.getOpenOuting() == null) { "Сначала заверши или приостанови текущий выезд." }
        OutingEntity(
            kind = kind,
            title = title.trim(),
            startedAt = startedAt,
            place = place.cleanOrNull(),
            note = note.cleanOrNull(),
            status = OutingStatus.ACTIVE,
            openSlot = "OPEN"
        ).also { dao.insertOuting(it) }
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
            dao.updateOuting(transform(outing))
        }
    }

    suspend fun completeOuting(id: String, finalComment: String?) {
        database.withTransaction {
            val outing = requireNotNull(dao.getOuting(id)) { "Выезд не найден." }
            check(outing.status != OutingStatus.COMPLETED) { "Выезд уже завершён." }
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
        finalComment: String?
    ) {
        database.withTransaction {
            val old = requireNotNull(dao.getOuting(id)) { "Выезд не найден." }
            dao.updateOuting(
                old.copy(
                    kind = kind,
                    title = title.trim(),
                    startedAt = startedAt,
                    place = place.cleanOrNull(),
                    note = note.cleanOrNull(),
                    finalComment = finalComment.cleanOrNull(),
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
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
            storedPhotos.forEach { photoStore.delete(it.localFileName) }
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
            storedPhotos.forEach { photoStore.delete(it.localFileName) }
            throw error
        }
    }

    suspend fun deleteEvent(eventId: String) {
        val photos = dao.getEventPhotos(eventId)
        database.withTransaction { dao.deleteEvent(eventId) }
        photos.forEach { photoStore.delete(it.localFileName) }
    }

    suspend fun deleteOuting(outingId: String) {
        val photos = dao.getOutingPhotos(outingId)
        database.withTransaction { dao.deleteOuting(outingId) }
        photos.forEach { photoStore.delete(it.localFileName) }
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
