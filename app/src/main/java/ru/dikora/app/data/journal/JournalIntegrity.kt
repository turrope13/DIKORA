package ru.dikora.app.data.journal

import android.content.Context
import androidx.room.withTransaction
import java.io.File

data class JournalIntegrityReport(
    val outings: Int, val events: Int, val photos: Int,
    val orphanEvents: Int, val invalidPhotoLinks: Int, val missingPhotoFiles: Int
)

suspend fun inspectJournalIntegrity(context: Context): JournalIntegrityReport {
    val db = JournalDatabase.get(context)
    val dao = db.journalDao()
    val (outings, events, photos) = db.withTransaction {
        Triple(dao.getAllOutingsForBackup(), dao.getAllEventsForBackup(), dao.getAllPhotosForBackup())
    }
    val outingIds = outings.mapTo(hashSetOf()) { it.id }
    val eventOwners = events.associate { it.id to it.outingId }
    val directory = File(context.filesDir, "journal_photos")
    return JournalIntegrityReport(outings.size, events.size, photos.size,
        events.count { it.outingId !in outingIds },
        photos.count { it.outingId !in outingIds || (it.eventId != null && eventOwners[it.eventId] != it.outingId) },
        photos.count {
            val name = it.localFileName
            !isSafeJournalPhotoPath(directory, name) || File(directory, name).let { file ->
                !file.isFile || file.length() == 0L
            }
        })
}
