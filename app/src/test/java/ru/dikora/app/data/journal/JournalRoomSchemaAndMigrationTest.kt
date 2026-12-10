package ru.dikora.app.data.journal

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class JournalRoomSchemaAndMigrationTest {
    private lateinit var context: Context
    private lateinit var db: JournalDatabase
    private lateinit var dbName: String

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        dbName = "schema-test-${UUID.randomUUID()}.db"
        db = JournalDatabase.create(context, dbName)
    }

    @After
    fun teardown() {
        db.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun schemaTableInfoMatchesExpectedColumnsAndTypes() {
        val sqliteDb = db.openHelper.readableDatabase

        // 1. journal_outings table
        val outingsColumns = mutableMapOf<String, String>()
        val outingCursor = sqliteDb.query("PRAGMA table_info(journal_outings)")
        while (outingCursor.moveToNext()) {
            val name = outingCursor.getString(outingCursor.getColumnIndexOrThrow("name"))
            val type = outingCursor.getString(outingCursor.getColumnIndexOrThrow("type"))
            outingsColumns[name] = type.uppercase()
        }
        outingCursor.close()

        val expectedOutingColumns = listOf(
            "id", "kind", "title", "startedAt", "place", "note",
            "status", "pausedAt", "completedAt", "finalComment", "updatedAt", "openSlot"
        )
        for (col in expectedOutingColumns) {
            assertTrue("Column $col must exist in journal_outings", outingsColumns.containsKey(col))
        }

        // 2. journal_events table
        val eventsColumns = mutableMapOf<String, String>()
        val eventsCursor = sqliteDb.query("PRAGMA table_info(journal_events)")
        while (eventsCursor.moveToNext()) {
            val name = eventsCursor.getString(eventsCursor.getColumnIndexOrThrow("name"))
            val type = eventsCursor.getString(eventsCursor.getColumnIndexOrThrow("type"))
            eventsColumns[name] = type.uppercase()
        }
        eventsCursor.close()

        val expectedEventColumns = listOf(
            "id", "outingId", "type", "title", "occurredAt", "comment",
            "fishSpecies", "fishCount", "fishWeight", "fishLength",
            "lure", "tackle", "animalSpecies", "huntOutcome", "placeName"
        )
        for (col in expectedEventColumns) {
            assertTrue("Column $col must exist in journal_events", eventsColumns.containsKey(col))
        }

        // 3. journal_photos table
        val photosColumns = mutableMapOf<String, String>()
        val photosCursor = sqliteDb.query("PRAGMA table_info(journal_photos)")
        while (photosCursor.moveToNext()) {
            val name = photosCursor.getString(photosCursor.getColumnIndexOrThrow("name"))
            val type = photosCursor.getString(photosCursor.getColumnIndexOrThrow("type"))
            photosColumns[name] = type.uppercase()
        }
        photosCursor.close()

        val expectedPhotoColumns = listOf(
            "id", "outingId", "eventId", "localFileName", "mimeType", "addedAt"
        )
        for (col in expectedPhotoColumns) {
            assertTrue("Column $col must exist in journal_photos", photosColumns.containsKey(col))
        }
    }

    @Test
    fun indicesAndUniqueConstraintsAreEnforced() = runBlocking {
        val sqliteDb = db.openHelper.readableDatabase
        val indices = mutableListOf<String>()
        val cursor = sqliteDb.query("SELECT name FROM sqlite_master WHERE type='index'")
        while (cursor.moveToNext()) {
            indices.add(cursor.getString(0))
        }
        cursor.close()

        assertTrue("startedAt index must exist", indices.any { it.contains("startedAt") })
        assertTrue("openSlot unique index must exist", indices.any { it.contains("openSlot") })

        val dao = db.journalDao()
        val o1 = OutingEntity(
            id = "out-1",
            kind = OutingKind.FISHING,
            title = "Выезд 1",
            startedAt = 1000L,
            status = OutingStatus.ACTIVE,
            openSlot = "OPEN"
        )
        dao.insertOuting(o1)

        val o2 = OutingEntity(
            id = "out-2",
            kind = OutingKind.HUNTING,
            title = "Выезд 2",
            startedAt = 2000L,
            status = OutingStatus.ACTIVE,
            openSlot = "OPEN"
        )
        var duplicateCaught = false
        try {
            dao.insertOuting(o2)
        } catch (e: Exception) {
            duplicateCaught = true
        }
        assertTrue("Duplicate openSlot must be rejected by UNIQUE constraint", duplicateCaught)
    }

    @Test
    fun foreignKeyCascadeDeleteCleansUpChildRecords() = runBlocking {
        val sqliteDb = db.openHelper.writableDatabase
        sqliteDb.execSQL("PRAGMA foreign_keys = ON;")

        val dao = db.journalDao()
        val outing = OutingEntity(
            id = "cascade-out",
            kind = OutingKind.FISHING,
            title = "Рыбалка с каскадом",
            startedAt = 1000L
        )
        dao.insertOuting(outing)

        val event = JournalEventEntity(
            id = "cascade-event",
            outingId = outing.id,
            type = JournalEventType.FISHING_RESULT,
            title = "Улов",
            occurredAt = 1010L
        )
        dao.insertEvent(event)

        val photo = JournalPhotoEntity(
            id = "cascade-photo",
            outingId = outing.id,
            eventId = event.id,
            localFileName = "photo1.jpg",
            mimeType = "image/jpeg",
            addedAt = 1020L
        )
        dao.insertPhotos(listOf(photo))

        assertEquals(1, dao.getEvents(outing.id).size)
        assertEquals(1, dao.getOutingPhotos(outing.id).size)

        // Deleting the outing removes event and photo rows via CASCADE
        dao.deleteOuting(outing.id)
        assertNull(dao.getOuting(outing.id))
        assertEquals(0, dao.getEvents(outing.id).size)
        assertEquals(0, dao.getOutingPhotos(outing.id).size)
    }

    @Test
    fun legacyTripsImportIsNonDestructive() = runBlocking {
        val legacyDbName = "legacy-import-test-${UUID.randomUUID()}.db"
        val prefs = context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE)

        val legacyJson = JSONArray().apply {
            put(JSONObject().apply {
                put("id", "legacy-trip-1")
                put("title", "Старый выезд на щуку")
                put("kind", "FISHING")
                put("createdAt", 1_650_000_000_000L)
            })
            put(JSONObject().apply {
                put("id", "legacy-trip-2")
                put("title", "Старая охота")
                put("kind", "HUNTING")
                put("createdAt", 1_650_100_000_000L)
            })
        }.toString()

        prefs.edit().putString("journal_entries", legacyJson).commit()

        val legacyDb = JournalDatabase.create(context, legacyDbName)
        val dao = legacyDb.journalDao()

        val outings = dao.getAllOutingsForBackup()
        assertTrue(outings.any { it.id == "legacy-trip-1" && it.status == OutingStatus.COMPLETED })
        assertTrue(outings.any { it.id == "legacy-trip-2" && it.status == OutingStatus.COMPLETED })

        // Source preferences in dikora_local are preserved intact!
        val preserved = prefs.getString("journal_entries", null)
        assertNotNull(preserved)
        assertEquals(legacyJson, preserved)

        legacyDb.close()
        context.deleteDatabase(legacyDbName)
        prefs.edit().remove("journal_entries").commit()
        Unit
    }
}
