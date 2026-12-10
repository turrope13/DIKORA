package ru.dikora.app.data.journal

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import java.util.UUID

/**
 * The first Room schema version. Keep exported schemas in app/schemas and add an explicit
 * Migration before incrementing the version; no destructive fallback is configured.
 */
@Database(
    entities = [OutingEntity::class, JournalEventEntity::class, JournalPhotoEntity::class],
    version = 1,
    exportSchema = true
)
@TypeConverters(JournalConverters::class)
abstract class JournalDatabase : RoomDatabase() {
    abstract fun journalDao(): JournalDao

    companion object {
        private const val DATABASE_NAME = "dikora_journal.db"
        private val MIGRATIONS = emptyArray<Migration>()

        @Volatile
        private var instance: JournalDatabase? = null

        fun get(context: Context): JournalDatabase = instance ?: synchronized(this) {
            instance ?: create(context, DATABASE_NAME).also { instance = it }
        }

        fun create(context: Context, databaseName: String): JournalDatabase = Room.databaseBuilder(
            context.applicationContext,
            JournalDatabase::class.java,
            databaseName
        )
            .addMigrations(*MIGRATIONS)
            .addCallback(object : RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    super.onCreate(db)
                    importLegacyTrips(context, db)
                }
            })
            .build()

        /** Import first-release SharedPreferences entries once, without deleting the source data. */
        private fun importLegacyTrips(context: Context, db: SupportSQLiteDatabase) {
            val jsonText = context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE)
                .getString("journal_entries", "[]") ?: "[]"
            val legacyTrips = runCatching { JSONArray(jsonText) }.getOrNull() ?: return
            for (index in 0 until legacyTrips.length()) {
                val item = runCatching { legacyTrips.getJSONObject(index) }.getOrNull() ?: continue
                val id = item.optString("id").ifBlank { UUID.randomUUID().toString() }
                val kind = if (item.optString("kind") == "HUNTING") OutingKind.HUNTING else OutingKind.FISHING
                val title = item.optString("title").ifBlank { "Выезд" }
                val startedAt = item.optLong("createdAt", System.currentTimeMillis())
                db.execSQL(
                    """INSERT OR IGNORE INTO journal_outings
                        (id, kind, title, startedAt, place, note, status, pausedAt, completedAt,
                         finalComment, updatedAt, openSlot)
                        VALUES (?, ?, ?, ?, NULL, NULL, 'COMPLETED', NULL, ?, NULL, ?, NULL)""".trimIndent(),
                    arrayOf(id, kind.name, title, startedAt, startedAt, startedAt)
                )
            }
        }
    }
}

@Entity(
    tableName = "journal_outings",
    indices = [Index(value = ["startedAt"]), Index(value = ["openSlot"], unique = true)]
)
data class OutingEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val kind: OutingKind,
    val title: String,
    val startedAt: Long,
    val place: String? = null,
    val note: String? = null,
    val status: OutingStatus = OutingStatus.ACTIVE,
    val pausedAt: Long? = null,
    val completedAt: Long? = null,
    val finalComment: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    /** Non-null only while ACTIVE or PAUSED; a unique index enforces a single open trip. */
    val openSlot: String? = "OPEN"
)

@Entity(
    tableName = "journal_events",
    foreignKeys = [ForeignKey(entity = OutingEntity::class, parentColumns = ["id"], childColumns = ["outingId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("outingId"), Index("occurredAt")]
)
data class JournalEventEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val outingId: String,
    val type: JournalEventType,
    val title: String,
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

@Entity(
    tableName = "journal_photos",
    foreignKeys = [
        ForeignKey(entity = OutingEntity::class, parentColumns = ["id"], childColumns = ["outingId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = JournalEventEntity::class, parentColumns = ["id"], childColumns = ["eventId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("outingId"), Index("eventId")]
)
data class JournalPhotoEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val outingId: String,
    val eventId: String?,
    /** File name relative to the app-private journal_photos directory. */
    val localFileName: String,
    val mimeType: String,
    val addedAt: Long = System.currentTimeMillis()
)

data class JournalEventWithPhotos(
    @Embedded val event: JournalEventEntity,
    @Relation(parentColumn = "id", entityColumn = "eventId", entity = JournalPhotoEntity::class)
    val photos: List<JournalPhotoEntity>
)

data class OutingWithEvents(
    @Embedded val outing: OutingEntity,
    @Relation(parentColumn = "id", entityColumn = "outingId", entity = JournalEventEntity::class)
    val events: List<JournalEventWithPhotos>
)

@Dao
interface JournalDao {
    @Query("SELECT * FROM journal_outings ORDER BY startedAt DESC, id ASC")
    fun observeOutings(): Flow<List<OutingEntity>>

    /** Read-only bulk rows used only inside one database transaction for a backup snapshot. */
    @Query("SELECT * FROM journal_outings ORDER BY startedAt DESC, id ASC")
    suspend fun getAllOutingsForBackup(): List<OutingEntity>

    @Query("SELECT * FROM journal_events ORDER BY occurredAt ASC, id ASC")
    suspend fun getAllEventsForBackup(): List<JournalEventEntity>

    @Query("SELECT * FROM journal_photos ORDER BY addedAt ASC, id ASC")
    suspend fun getAllPhotosForBackup(): List<JournalPhotoEntity>

    @Query("SELECT * FROM journal_outings WHERE status IN ('ACTIVE', 'PAUSED') LIMIT 1")
    fun observeOpenOuting(): Flow<OutingEntity?>

    @Query("SELECT * FROM journal_outings WHERE status IN ('ACTIVE', 'PAUSED') LIMIT 1")
    suspend fun getOpenOuting(): OutingEntity?

    @Query("SELECT * FROM journal_outings WHERE id = :id LIMIT 1")
    suspend fun getOuting(id: String): OutingEntity?

    @Query("SELECT * FROM journal_outings WHERE id = :id LIMIT 1")
    fun observeOuting(id: String): Flow<OutingEntity?>

    @Transaction
    @Query("SELECT * FROM journal_outings WHERE id = :id LIMIT 1")
    fun observeOutingWithEvents(id: String): Flow<OutingWithEvents?>

    @Transaction
    @Query("SELECT * FROM journal_outings WHERE id = :id LIMIT 1")
    suspend fun getOutingWithEventsForExport(id: String): OutingWithEvents?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOuting(outing: OutingEntity)

    @Update
    suspend fun updateOuting(outing: OutingEntity)

    @Query("DELETE FROM journal_outings WHERE id = :id")
    suspend fun deleteOuting(id: String)

    @Query("SELECT * FROM journal_events WHERE outingId = :outingId ORDER BY occurredAt DESC, id ASC")
    suspend fun getEvents(outingId: String): List<JournalEventEntity>

    @Query("SELECT * FROM journal_events ORDER BY occurredAt ASC, id ASC")
    suspend fun getAllEventsForAnalytics(): List<JournalEventEntity>

    @Query("SELECT * FROM journal_events ORDER BY occurredAt ASC, id ASC")
    fun observeAllEventsForAnalytics(): Flow<List<JournalEventEntity>>

    @Query("SELECT * FROM journal_events WHERE id = :id LIMIT 1")
    suspend fun getEvent(id: String): JournalEventEntity?

    @Query("SELECT COUNT(*) FROM journal_photos WHERE localFileName = :name")
    suspend fun countPhotoReferences(name: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEvent(event: JournalEventEntity)

    @Update
    suspend fun updateEvent(event: JournalEventEntity)

    @Query("DELETE FROM journal_events WHERE id = :id")
    suspend fun deleteEvent(id: String)

    @Query("SELECT * FROM journal_photos WHERE eventId = :eventId")
    suspend fun getEventPhotos(eventId: String): List<JournalPhotoEntity>

    @Query("SELECT * FROM journal_photos WHERE outingId = :outingId")
    suspend fun getOutingPhotos(outingId: String): List<JournalPhotoEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPhotos(photos: List<JournalPhotoEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOutings(outings: List<OutingEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEvents(events: List<JournalEventEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPhotosOrIgnore(photos: List<JournalPhotoEntity>)

    @Query("DELETE FROM journal_photos")
    suspend fun deleteAllPhotos()

    @Query("DELETE FROM journal_events")
    suspend fun deleteAllEvents()

    @Query("DELETE FROM journal_outings")
    suspend fun deleteAllOutings()
}

enum class OutingKind(val label: String) {
    FISHING("Рыбалка"), HUNTING("Охота"), REST("Отдых")
}

enum class OutingStatus(val label: String) {
    ACTIVE("Идёт"), PAUSED("На паузе"), COMPLETED("Завершён")
}

enum class JournalEventType(val label: String) {
    NOTE("Заметка"), PHOTO("Фотография"), FISHING_RESULT("Результат рыбалки"),
    HUNT_OBSERVATION("Наблюдение / добыча"), PLACE("Место")
}

enum class HuntOutcome(val label: String) {
    OBSERVATION("Наблюдение"), HARVEST("Добыча")
}

class JournalConverters {
    @TypeConverter fun outingKindToString(value: OutingKind): String = value.name
    @TypeConverter fun stringToOutingKind(value: String): OutingKind = OutingKind.valueOf(value)
    @TypeConverter fun outingStatusToString(value: OutingStatus): String = value.name
    @TypeConverter fun stringToOutingStatus(value: String): OutingStatus = OutingStatus.valueOf(value)
    @TypeConverter fun eventTypeToString(value: JournalEventType): String = value.name
    @TypeConverter fun stringToEventType(value: String): JournalEventType = JournalEventType.valueOf(value)
    @TypeConverter fun huntOutcomeToString(value: HuntOutcome?): String? = value?.name
    @TypeConverter fun stringToHuntOutcome(value: String?): HuntOutcome? = value?.let(HuntOutcome::valueOf)
}
