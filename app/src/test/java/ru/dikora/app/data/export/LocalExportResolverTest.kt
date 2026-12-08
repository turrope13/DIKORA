package ru.dikora.app.data.export

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.PlaceDeleteOutcome
import ru.dikora.app.data.PlaceDraft
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.PlaceLoadResult
import ru.dikora.app.data.PlaceRepository
import ru.dikora.app.data.PlaceSaveOutcome
import ru.dikora.app.data.PlaceCategory
import ru.dikora.app.data.gear.GearCategory
import ru.dikora.app.data.gear.GearCondition
import ru.dikora.app.data.gear.GearDirection
import ru.dikora.app.data.gear.GearItem
import ru.dikora.app.data.gear.GearKit
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.gear.GearSnapshot
import ru.dikora.app.data.gear.GearStorage
import ru.dikora.app.data.gear.GearLoadResult
import ru.dikora.app.data.gear.GearUpdateResult
import ru.dikora.app.data.gear.GearPhotoStorage
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.journal.JournalEventEntity
import ru.dikora.app.data.journal.JournalEventType
import ru.dikora.app.data.journal.JournalGearItemSnapshot
import ru.dikora.app.data.journal.JournalGearKitSnapshot
import ru.dikora.app.data.journal.JournalGearListResult
import ru.dikora.app.data.journal.JournalGearRepository
import ru.dikora.app.data.journal.JournalGearSelection
import ru.dikora.app.data.journal.JournalGearStorage
import ru.dikora.app.data.journal.JournalPhotoEntity
import ru.dikora.app.data.journal.JournalRepository
import ru.dikora.app.data.journal.JournalPhotoStore
import ru.dikora.app.data.journal.OutingKind
import ru.dikora.app.data.journal.OutingEntity
import ru.dikora.app.data.knowledge.KnowledgeCatalog
import ru.dikora.app.data.knowledge.KnowledgeCatalogLoadResult
import ru.dikora.app.data.knowledge.KnowledgeCatalogProvider
import ru.dikora.app.data.knowledge.KnowledgeCatalogStorage
import ru.dikora.app.data.knowledge.KnowledgePersonalLoadResult
import ru.dikora.app.data.knowledge.KnowledgePersonalRecord
import ru.dikora.app.data.knowledge.KnowledgePersonalStorage
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.knowledge.KnowledgeWriteResult
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.PlannerPlan
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.planner.PlannerStorage
import ru.dikora.app.data.planner.PlannerUpdateResult
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.data.planner.PlannerTripType
import ru.dikora.app.data.safety.SafetyContact
import ru.dikora.app.data.safety.SafetyLoadResult
import ru.dikora.app.data.safety.SafetyPlan
import ru.dikora.app.data.safety.SafetyRepository
import ru.dikora.app.data.safety.SafetySnapshot
import ru.dikora.app.data.safety.SafetyStorage
import ru.dikora.app.data.safety.SafetyTripType
import ru.dikora.app.data.safety.SafetyWriteResult
import ru.dikora.app.ui.components.privacySummaryLines
import java.io.File
import java.util.UUID

/** Focused tests for locator resolvers and selected-record boundaries across local modules. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocalExportResolverTest {
    @Test
    fun journalResolvesOneOutingWithLinkedAndUnassignedPhotosAndHistoricalGear() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "export-resolver-${UUID.randomUUID()}.db"
        val db = JournalDatabase.create(context, dbName)
        val photoStore = FakeJournalPhotoStore()
        try {
            val outing = OutingEntity(id = "outing-1", kind = OutingKind.FISHING, title = "Selected outing", startedAt = 100L)
            val event = JournalEventEntity(id = "event-1", outingId = outing.id, type = JournalEventType.NOTE, title = "Selected event")
            db.journalDao().insertOuting(outing)
            db.journalDao().insertEvent(event)
            db.journalDao().insertPhotos(listOf(
                JournalPhotoEntity(id = "linked", outingId = outing.id, eventId = event.id, localFileName = "linked.jpg", mimeType = "image/jpeg", addedAt = 1L),
                JournalPhotoEntity(id = "unassigned", outingId = outing.id, eventId = null, localFileName = "unassigned.png", mimeType = "image/png", addedAt = 2L)
            ))
            val historical = JournalGearSelection(
                outingId = outing.id,
                items = listOf(JournalGearItemSnapshot("old-item", "Old rod", "Удилища", "PastBrand", "PastModel")),
                kit = JournalGearKitSnapshot("old-kit", "Past kit", emptyList())
            )
            val repository = JournalRepository(db, photoStore)
            val gear = JournalGearRepository(FakeJournalGearStorage(mapOf(outing.id to historical)))

            val exported = resolveJournalExport(LocalExportRequest("JOURNAL", "OUTING", outing.id, "JOURNAL-trip"), repository, gear)
            assertEquals(outing.id, exported.recordId)
            assertEquals(setOf("photos/0001.jpg", "photos/0002.png"), exported.attachments.map { it.archivePath }.toSet())
            val json = JSONObject(exported.json)
            assertEquals(1, json.getJSONArray("events").getJSONObject(0).getJSONArray("photos").length())
            assertEquals(1, json.getJSONArray("unassignedPhotos").length())
            assertEquals("old-kit", json.getJSONObject("gearSnapshot").getJSONObject("kit").getString("id"))
            assertFalse(exported.json.contains("current gear"))
            val summary = privacySummaryLines(exported)
            assertTrue(summary.contains("События: 1"))
            assertTrue(summary.contains("Фотографии: 2"))
            assertTrue(summary.any { it.contains("Исторический снимок снаряжения: есть") })

            expectFailure { runBlocking { resolveJournalExport(LocalExportRequest("JOURNAL", "OUTING", "missing", "x"), repository, gear) } }
            val brokenGear = JournalGearRepository(FakeJournalGearStorage(failure = true))
            expectFailure { runBlocking { resolveJournalExport(LocalExportRequest("JOURNAL", "OUTING", outing.id, "x"), repository, brokenGear) } }
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun journalRecordBuilderKeepsPhotoWithDeletedEventIdUnassigned() {
        val outing = ru.dikora.app.data.journal.OutingWithEvents(
            OutingEntity(id = "outing-dangling", kind = OutingKind.FISHING, title = "Outing", startedAt = 1L),
            emptyList()
        )
        val photo = JournalPhotoEntity("dangling", outing.outing.id, "deleted-event", "dangling.jpg", "image/jpeg")
        val record = journalExportRecord(outing, null, { File("/photos/${it}") }, listOf(photo))
        val json = JSONObject(record.json)
        assertEquals(1, json.getJSONArray("unassignedPhotos").length())
        assertEquals("photos/0001.jpg", json.getJSONArray("unassignedPhotos").getJSONObject(0).getString("path"))
    }

    @Test
    fun mapResolvesExactPlaceAndRejectsMissingDuplicateAndCorruptRepository() = runBlocking {
        val selected = place("place-a", "A").copy(latitude = 60.17, longitude = 24.94)
        val unrelated = place("place-b", "B")
        val repository = FakePlaceRepository(listOf(selected, unrelated))
        val result = resolveMapExport(LocalExportRequest("MAP", "PLACE", selected.id, "MAP-A"), repository)
        assertEquals(selected.id, result.recordId)
        assertEquals(listOf("photos/0001.jpg"), result.attachments.map { it.archivePath })
        assertEquals("photos/0001.jpg", JSONObject(result.json).getJSONArray("photos").getJSONObject(0).getString("path"))
        assertTrue(privacySummaryLines(result).any { it.contains("Точные координаты: будут включены") })
        assertTrue(privacySummaryLines(result).contains("Фотографии: 1"))
        expectFailure { runBlocking { resolveMapExport(LocalExportRequest("MAP", "PLACE", "missing", "x"), repository) } }
        expectFailure { runBlocking { resolveMapExport(LocalExportRequest("MAP", "PLACE", "place-a", "x"), FakePlaceRepository(listOf(selected, selected.copy(name = "duplicate")))) } }
        expectFailure { runBlocking { resolveMapExport(LocalExportRequest("MAP", "PLACE", selected.id, "x"), FakePlaceRepository(failure = true)) } }
    }

    @Test
    fun gearResolvesOnlySelectedKitItemsAndRejectsMissingAmbiguousOrCorruptData() {
        val photoItem = gearItem("rod", "Selected rod", "rod.jpg")
        val otherItem = gearItem("tent", "Unrelated tent", null, GearCategory.CAMPING, GearDirection.UNIVERSAL)
        val kit = GearKit("kit-a", "Selected kit", listOf(photoItem.id), false)
        val repository = gearRepository(GearSnapshot(listOf(photoItem, otherItem), listOf(kit)))
        val record = resolveGearExport(LocalExportRequest("GEAR", "KIT", kit.id, "GEAR-kit"), repository)
        assertEquals(kit.id, record.recordId)
        val json = JSONObject(record.json)
        val items = json.getJSONArray("items")
        assertEquals(1, items.length())
        assertEquals(photoItem.id, items.getJSONObject(0).getString("id"))
        assertEquals("photos/0001.jpg", items.getJSONObject(0).getJSONObject("photo").getString("path"))
        assertEquals(1, record.attachments.size)
        val summary = privacySummaryLines(record)
        assertTrue(summary.contains("Связанные предметы: 1"))
        assertTrue(summary.contains("Фотографии: 1"))

        expectFailure { resolveGearExport(LocalExportRequest("GEAR", "KIT", "missing", "x"), repository) }
        expectFailure { resolveGearExport(LocalExportRequest("GEAR", "KIT", kit.id, "x"), gearRepository(GearSnapshot(listOf(photoItem), listOf(kit, kit.copy(name = "duplicate"))))) }
        expectFailure { resolveGearExport(LocalExportRequest("GEAR", "KIT", kit.id, "x"), gearRepository(GearSnapshot(listOf(photoItem), listOf(kit.copy(itemIds = listOf("missing-item")))))) }
        expectFailure { resolveGearExport(LocalExportRequest("GEAR", "KIT", kit.id, "x"), gearRepository(failure = true)) }
    }

    @Test
    fun plannerResolvesOnePlanAndKeepsCrossModuleIdsAsReferencesOnly() {
        val chosen = plannerPlan("plan-a", "Chosen", placeId = "place-ref", kits = listOf("kit-ref"), outings = listOf("outing-ref"))
        val other = plannerPlan("plan-b", "Other")
        val repository = PlannerRepository(FakePlannerStorage(listOf(chosen, other)))
        val record = resolvePlannerExport(LocalExportRequest("PLANNER", "PLAN", chosen.id, "PLANNER-plan"), repository)
        val json = JSONObject(record.json)
        assertEquals(chosen.id, record.recordId)
        assertEquals(listOf("kit-ref"), json.getJSONArray("gearKitIds").toStringList())
        assertEquals(listOf("outing-ref"), json.getJSONArray("linkedOutingIds").toStringList())
        assertFalse(record.json.contains("Other"))
        assertEquals("place-ref", json.getString("placeId"))
        assertFalse(json.has("place"))
        assertTrue(privacySummaryLines(record).any { it.contains("Связанные ID: место 1, комплектов 1, выездов 1") })
        expectFailure { resolvePlannerExport(LocalExportRequest("PLANNER", "PLAN", "missing", "x"), repository) }
        expectFailure { resolvePlannerExport(LocalExportRequest("PLANNER", "PLAN", chosen.id, "x"), PlannerRepository(FakePlannerStorage(listOf(chosen, chosen.copy(title = "Duplicate"))))) }
        expectFailure { resolvePlannerExport(LocalExportRequest("PLANNER", "PLAN", chosen.id, "x"), PlannerRepository(FakePlannerStorage(failure = true))) }
    }

    @Test
    fun knowledgeExportsOrdinaryAndOrphanRowsAndRejectsMissingAmbiguousOrCorruptStorage() {
        val ordinary = KnowledgePersonalRecord("article-current", isFavorite = true, note = "private note", isSavedOffline = true, lastViewedAt = 20L)
        val orphan = KnowledgePersonalRecord("article-retired", note = "retired note")
        val repository = knowledgeRepository(listOf(ordinary, orphan))
        val currentRecord = resolveKnowledgeExport(LocalExportRequest("KNOWLEDGE", "PERSONAL_RECORD", ordinary.articleId, "KNOWLEDGE-current"), repository)
        assertEquals(ordinary.articleId, currentRecord.recordId)
        assertEquals("private note", JSONObject(currentRecord.json).getString("note"))
        val orphanRecord = resolveKnowledgeExport(LocalExportRequest("KNOWLEDGE", "PERSONAL_RECORD", orphan.articleId, "KNOWLEDGE-old", true), repository)
        assertEquals(orphan.articleId, orphanRecord.recordId)
        assertEquals("retired note", JSONObject(orphanRecord.json).getString("note"))
        val summary = privacySummaryLines(currentRecord)
        assertTrue(summary.contains("Личная заметка: есть"))
        assertTrue(summary.contains("Избранное: да"))

        expectFailure { resolveKnowledgeExport(LocalExportRequest("KNOWLEDGE", "PERSONAL_RECORD", "missing", "x", true), repository) }
        expectFailure { resolveKnowledgeExport(LocalExportRequest("KNOWLEDGE", "PERSONAL_RECORD", ordinary.articleId, "x", true), knowledgeRepository(listOf(ordinary, ordinary.copy(note = "duplicate")))) }
        expectFailure { resolveKnowledgeExport(LocalExportRequest("KNOWLEDGE", "PERSONAL_RECORD", ordinary.articleId, "x", true), knowledgeRepository(failure = true)) }
    }

    @Test
    fun safetyExportsOnlyChosenPlanFieldsAndRejectsMissingAmbiguousOrCorruptSnapshot() {
        val chosen = SafetyPlan(id = "safety-a", title = "Chosen trip", type = SafetyTripType.FISHING, place = "Local lake", createdAt = 1L, updatedAt = 2L)
        val other = SafetyPlan(id = "safety-b", title = "Other secret trip", type = SafetyTripType.HIKE, createdAt = 1L, updatedAt = 2L)
        val contact = SafetyContact(id = "secret-contact", name = "Do not export", phone = "123")
        val repository = SafetyRepository(FakeSafetyStorage(SafetySnapshot(listOf(chosen, other), contacts = listOf(contact))))
        val record = resolveSafetyExport(LocalExportRequest("SAFETY", "PLAN", chosen.id, "SAFETY-plan"), repository)
        assertEquals(chosen.id, record.recordId)
        assertTrue(record.json.contains("Chosen trip"))
        assertFalse(record.json.contains("Other secret trip"))
        assertFalse(record.json.contains("Do not export"))
        assertFalse(record.json.contains("123"))
        assertTrue(privacySummaryLines(record).any { it.contains("доверенный контакт не указан") })
        expectFailure { resolveSafetyExport(LocalExportRequest("SAFETY", "PLAN", "missing", "x"), repository) }
        expectFailure { resolveSafetyExport(LocalExportRequest("SAFETY", "PLAN", chosen.id, "x"), SafetyRepository(FakeSafetyStorage(SafetySnapshot(listOf(chosen, chosen.copy(title = "duplicate")))))) }
        expectFailure { resolveSafetyExport(LocalExportRequest("SAFETY", "PLAN", chosen.id, "x"), SafetyRepository(FakeSafetyStorage(failure = true))) }
    }

    private fun place(id: String, suffix: String) = PlaceEntry(id, "Place $suffix", "Description", 1L, PlaceCategory.FISHING, photoFileNames = listOf("$id.jpg"))
    private fun gearRepository(snapshot: GearSnapshot = GearSnapshot(), failure: Boolean = false) = GearRepository(FakeGearStorage(snapshot, failure), FakeGearPhotoStorage())
    private fun gearItem(id: String, name: String, photo: String?, category: GearCategory = GearCategory.RODS, direction: GearDirection = GearDirection.FISHING) =
        GearItem(id, name, category, direction, photo, null, null, null, GearCondition.GOOD, null, 1, "", "", 1L, 1L)
    private fun plannerPlan(id: String, title: String, placeId: String? = null, kits: List<String> = emptyList(), outings: List<String> = emptyList()) =
        PlannerPlan(id, title, PlannerTripType.FISHING, 10L, 60, placeId, "", "", PlannerStatus.PLANNED, kits, emptyList(), outings, 1L, 1L)
    private fun knowledgeRepository(records: List<KnowledgePersonalRecord> = emptyList(), failure: Boolean = false) = KnowledgeRepository(
        FakeKnowledgeCatalogStorage(), FakeKnowledgePersonalStorage(records, failure), KnowledgeCatalogProvider { Result.success(KnowledgeCatalog(1, emptyList())) }
    )

    private inline fun <reified T : Throwable> expectFailure(block: () -> Any?) {
        val failure = runCatching { block() }.exceptionOrNull()
        assertNotNull("Expected ${T::class.java.simpleName}", failure)
        assertTrue("Expected ${T::class.java.simpleName}, got ${failure!!::class.java.simpleName}", failure is T)
    }

    private inline fun expectFailure(block: () -> Any?) {
        expectFailure<Throwable>(block)
    }

    private fun JSONArray.toStringList() = (0 until length()).map { getString(it) }

    private class FakePlaceRepository(private val places: List<PlaceEntry> = emptyList(), private val failure: Boolean = false) : PlaceRepository {
        override fun loadPlaces(): PlaceLoadResult = if (failure) PlaceLoadResult.Failure("corrupt places") else PlaceLoadResult.Success(places)
        override suspend fun savePlace(draft: PlaceDraft, newPhotoUris: List<Uri>) = Result.failure<PlaceSaveOutcome>(UnsupportedOperationException())
        override suspend fun deletePlace(id: String) = Result.failure<PlaceDeleteOutcome>(UnsupportedOperationException())
        override suspend fun setFavorite(id: String, favorite: Boolean) = Result.failure<Unit>(UnsupportedOperationException())
        override fun photoFile(fileName: String) = File("/test/places/$fileName")
    }

    private class FakeGearStorage(private var snapshot: GearSnapshot, private val failure: Boolean) : GearStorage {
        override fun load(): GearLoadResult = if (failure) GearLoadResult.Failure("corrupt gear") else GearLoadResult.Success(snapshot)
        override fun update(transform: (GearSnapshot) -> GearSnapshot): GearUpdateResult = GearUpdateResult.Rejected("not used")
    }

    private class FakeGearPhotoStorage : GearPhotoStorage {
        override suspend fun copyFrom(uri: Uri) = error("not used")
        override fun delete(fileName: String) = false
        override fun file(fileName: String) = File("/test/gear/$fileName")
        override fun totalBytes() = 0L
    }

    private class FakePlannerStorage(private val plans: List<PlannerPlan> = emptyList(), private val failure: Boolean = false) : PlannerStorage {
        override fun load(): PlannerLoadResult = if (failure) PlannerLoadResult.Failure("corrupt planner") else PlannerLoadResult.Success(plans)
        override fun update(transform: (List<PlannerPlan>) -> List<PlannerPlan>): PlannerUpdateResult = PlannerUpdateResult.Rejected("not used")
    }

    private class FakeSafetyStorage(private val snapshot: SafetySnapshot = SafetySnapshot(), private val failure: Boolean = false) : SafetyStorage {
        override fun load(): SafetyLoadResult = if (failure) SafetyLoadResult.Failure("corrupt safety") else SafetyLoadResult.Success(snapshot)
        override fun update(transform: (SafetySnapshot) -> SafetySnapshot): SafetyWriteResult = SafetyWriteResult.Failure("not used")
    }

    private class FakeKnowledgeCatalogStorage : KnowledgeCatalogStorage {
        override fun load() = KnowledgeCatalogLoadResult.Success(null)
        override fun replace(catalog: KnowledgeCatalog) = KnowledgeWriteResult.Updated
    }

    private class FakeKnowledgePersonalStorage(private val records: List<KnowledgePersonalRecord>, private val failure: Boolean) : KnowledgePersonalStorage {
        override fun load(): KnowledgePersonalLoadResult = if (failure) KnowledgePersonalLoadResult.Failure("corrupt personal data") else KnowledgePersonalLoadResult.Success(records)
        override fun update(transform: (List<KnowledgePersonalRecord>) -> List<KnowledgePersonalRecord>) = KnowledgeWriteResult.Updated
    }

    private class FakeJournalPhotoStore : JournalPhotoStore {
        override suspend fun copyIntoPrivateStorage(uri: Uri) = error("not used")
        override fun delete(localFileName: String) = Unit
        override fun file(localFileName: String) = File("/test/journal/$localFileName")
    }

    private class FakeJournalGearStorage(private val records: Map<String, JournalGearSelection> = emptyMap(), private val failure: Boolean = false) : JournalGearStorage {
        override fun load(): JournalGearListResult = if (failure) JournalGearListResult.Failure("corrupt history") else JournalGearListResult.Success(records)
        override fun update(transform: (Map<String, JournalGearSelection>) -> Map<String, JournalGearSelection>) =
            ru.dikora.app.data.journal.JournalGearUpdateResult.Rejected("not used")
    }
}
