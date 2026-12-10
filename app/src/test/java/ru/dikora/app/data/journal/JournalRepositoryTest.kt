package ru.dikora.app.data.journal

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import ru.dikora.app.data.PlaceLinkChange
import ru.dikora.app.data.PlaceVisitLoadResult
import ru.dikora.app.data.PlaceVisitStore
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage
import ru.dikora.app.data.planner.PlannerPlanDraft
import ru.dikora.app.data.planner.PlannerTripType
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.data.planner.PlannerLoadResult
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class JournalRepositoryTest {
    private lateinit var context: Context
    private lateinit var database: JournalDatabase
    private lateinit var photoStore: FakePhotoStore
    private lateinit var placeVisitStore: PlaceVisitStore
    private lateinit var repository: JournalRepository
    private lateinit var databaseName: String

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        databaseName = "journal-test-${UUID.randomUUID()}.db"
        photoStore = FakePhotoStore()
        context.getSharedPreferences(PlaceVisitStore.PREFERENCES_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        placeVisitStore = PlaceVisitStore(context)
        database = newDatabase()
        repository = JournalRepository(database, photoStore, placeVisitStore)
    }

    @After
    fun tearDown() {
        if (::database.isInitialized) database.close()
        if (::databaseName.isInitialized) context.deleteDatabase(databaseName)
        context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(PlaceVisitStore.PREFERENCES_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun exclusiveAdmissionRejectsJournalMutations() = runBlocking {
        val existing = repository.startOuting(OutingKind.FISHING, "Выезд", 100, null, null)
        requireNotNull(ru.dikora.app.data.backup.LocalRestoreWriteBarrier.instance.tryExclusive()).use {
            assertTrue(runCatching { repository.pauseOuting(existing.id) }.isFailure)
            assertTrue(runCatching { repository.deleteOuting(existing.id) }.isFailure)
            assertEquals(existing, repository.observeOuting(existing.id).first())
        }
        repository.pauseOuting(existing.id)
        assertEquals(OutingStatus.PAUSED, repository.observeOuting(existing.id).first()?.status)
    }

    @Test
    fun retryAfterReopeningKeepsTheOriginalOutingAndPlaceAndCanLinkPlanner() = runBlocking {
        val creationId = UUID.randomUUID()
        val created = repository.startOuting(OutingKind.FISHING, "Выезд", 100, null, null, "lake", creationId)
        database.close()
        database = newDatabase()
        repository = JournalRepository(database, photoStore, PlaceVisitStore(context))

        val restored = repository.startOuting(OutingKind.FISHING, "Повтор", 101, null, null, "other", creationId)
        assertEquals(created, restored)
        assertEquals(listOf(created.id), repository.observeOutings().first().map { it.id })
        assertEquals("lake", placeVisitStore.effectivePlaceId(
            (placeVisitStore.load() as PlaceVisitLoadResult.Success).links, restored.id, restored.updatedAt
        ))

        val planner = PlannerRepository(SharedPreferencesPlannerStorage(context))
        val plan = planner.save(PlannerPlanDraft(
            title = "Рыбалка", type = PlannerTripType.FISHING, startsAt = 100, durationMinutes = 60,
            placeId = "lake", notes = "", goals = "", status = PlannerStatus.DRAFT, gearKitIds = emptySet()
        )).getOrThrow()
        repeat(2) { planner.linkOuting(plan.id, restored.id).getOrThrow() }
        val savedPlan = (planner.load() as PlannerLoadResult.Success).plans.single { it.id == plan.id }
        assertEquals(listOf(created.id), savedPlan.linkedOutingIds)
        assertEquals("lake", savedPlan.placeId)
    }

    @Test
    fun statusChangesKeepOutingVersionIncreasingAfterClockMovesBack() = runBlocking {
        val created = repository.startOuting(OutingKind.FISHING, "Выезд", 100, null, null)
        val futureVersion = System.currentTimeMillis() + 86_400_000L
        database.journalDao().updateOuting(created.copy(updatedAt = futureVersion))
        repository.pauseOuting(created.id)
        assertEquals(futureVersion + 1, database.journalDao().getOuting(created.id)?.updatedAt)
        repository.resumeOuting(created.id)
        assertEquals(futureVersion + 2, database.journalDao().getOuting(created.id)?.updatedAt)
        repository.completeOuting(created.id, null)
        assertEquals(futureVersion + 3, database.journalDao().getOuting(created.id)?.updatedAt)
    }

    @Test
    fun staleEventEditorCannotOverwriteNewerFields() = runBlocking {
        val outing = repository.startOuting(OutingKind.FISHING, "Выезд", 100, null, null)
        val original = JournalEventEntity(outingId = outing.id, type = JournalEventType.FISHING_RESULT, title = "Первичная запись")
        database.journalDao().insertEvent(original)
        val newer = original.copy(title = "Новые данные")
        repository.updateEvent(newer, expectedEvent = original)
        assertTrue(runCatching {
            repository.updateEvent(original.copy(title = "Старый черновик"), expectedEvent = original)
        }.isFailure)
        assertEquals(newer, database.journalDao().getEvent(original.id))
        assertEquals(listOf(newer), repository.observeAllEventsForAnalytics().first())
    }

    @Test
    fun onlyOneOpenOutingCanExist_andPauseResumeIsPersisted() = runBlocking {
        val fishing = repository.startOuting(OutingKind.FISHING, "Утро у реки", 1_700_000_000_000, null, null)
        assertEquals(OutingStatus.ACTIVE, fishing.status)

        val duplicate = runCatching {
            repository.startOuting(OutingKind.HUNTING, "Лес", 1_700_000_000_100, null, null)
        }
        assertTrue("A second open outing must be rejected", duplicate.exceptionOrNull() is IllegalStateException)

        repository.pauseOuting(fishing.id)
        assertEquals(OutingStatus.PAUSED, database.journalDao().getOuting(fishing.id)?.status)
        repository.resumeOuting(fishing.id)
        assertEquals(OutingStatus.ACTIVE, database.journalDao().getOpenOuting()?.status)
    }

    @Test
    fun concurrentStartRequestsCreateOnlyOneOutingAndKeepItsPlaceLink() = runBlocking {
        val results = (1..2).map { request ->
            async {
                runCatching {
                    repository.startOuting(
                        OutingKind.FISHING, "Выезд $request", 1_700_000_000_000,
                        null, null, "place-$request"
                    )
                }
            }
        }.awaitAll()

        assertEquals(1, results.count { it.isSuccess })
        assertEquals(1, results.count { it.isFailure })
        val winner = results.single { it.isSuccess }.getOrThrow()
        assertEquals(winner.id, database.journalDao().getOpenOuting()?.id)
        assertEquals(listOf(winner.id), repository.observeOutings().first().map { it.id })
        val links = (placeVisitStore.load() as PlaceVisitLoadResult.Success).links
        val expectedPlace = "place-${winner.title.substringAfterLast(' ')}"
        assertEquals(expectedPlace, placeVisitStore.effectivePlaceId(links, winner.id, winner.updatedAt))
    }

    @Test
    fun activeOutingSurvivesClosingAndReopeningDatabase() = runBlocking {
        val active = repository.startOuting(OutingKind.FISHING, "Ночная рыбалка", 1_700_000_000_000, "Озеро", "Тихо")
        database.close()

        database = newDatabase()
        repository = JournalRepository(database, photoStore, placeVisitStore)
        val restored = database.journalDao().getOpenOuting()

        assertNotNull(restored)
        assertEquals(active.id, restored?.id)
        assertEquals(OutingStatus.ACTIVE, repository.observeOpenOuting().first()?.status)
    }

    @Test
    fun outingTypesEventsCompletionEditingAndPhotoRelationsWorkOffline() = runBlocking {
        val fishing = repository.startOuting(OutingKind.FISHING, "Спиннинг", 1_700_000_000_000, "Река", null)
        var catchEvent = repository.addEvent(
            fishing.id,
            JournalEventDraft(
                type = JournalEventType.FISHING_RESULT,
                fishSpecies = "Щука",
                fishCount = 2,
                fishWeight = 1.4,
                fishLength = 45.0,
                lure = "Воблер",
                tackle = "Спиннинг",
                comment = "Утренний клёв"
            ),
            listOf(Uri.parse("content://test/photo/one"))
        )
        var detail = repository.observeOutingWithEvents(fishing.id).first()
        assertEquals("Щука", detail?.events?.single()?.event?.fishSpecies)
        assertEquals(1, detail?.events?.single()?.photos?.size)
        val oldPhotoName = detail!!.events.single().photos.single().localFileName

        // Editing event fields and appending no image must keep the existing photo linked.
        catchEvent = catchEvent.copy(title = "Щучий выход")
        repository.updateEvent(catchEvent)
        detail = repository.observeOutingWithEvents(fishing.id).first()
        assertEquals("Щучий выход", detail?.events?.single()?.event?.title)
        assertEquals(oldPhotoName, detail?.events?.single()?.photos?.single()?.localFileName)

        repository.completeOuting(fishing.id, "Хорошее утро")
        repository.updateOuting(fishing.id, OutingKind.FISHING, "Рыбалка на реке", fishing.startedAt, "Большая река", "С берега", "Два улова")
        val completed = database.journalDao().getOuting(fishing.id)
        assertEquals(OutingStatus.COMPLETED, completed?.status)
        assertEquals("Два улова", completed?.finalComment)
        assertEquals("Большая река", completed?.place)

        val hunting = repository.startOuting(OutingKind.HUNTING, "Выезд в лес", 1_700_000_100_000, null, null)
        repository.addEvent(hunting.id, JournalEventDraft(type = JournalEventType.HUNT_OBSERVATION, animalSpecies = "Лось", huntOutcome = HuntOutcome.OBSERVATION))
        assertEquals(OutingKind.HUNTING, database.journalDao().getOuting(hunting.id)?.kind)
        assertEquals(1, repository.observeOutingWithEvents(hunting.id).first()?.events?.size)

        // Deleting the outing cascades the event/photo rows and removes private files.
        repository.deleteOuting(fishing.id)
        assertNull(database.journalDao().getOuting(fishing.id))
        assertTrue(photoStore.deleted.contains(oldPhotoName))
        assertFalse(database.journalDao().getEvents(fishing.id).isNotEmpty())
    }

    @Test
    fun sharedJournalMediaRemainsUntilLastReferenceIsDeleted() = runBlocking {
        val first = repository.startOuting(OutingKind.FISHING, "First", 100, null, null)
        val a = repository.addEvent(first.id, JournalEventDraft(type = JournalEventType.FISHING_RESULT),
            listOf(Uri.parse("content://test/photo/shared")))
        val photo = database.journalDao().getEventPhotos(a.id).single()
        repository.completeOuting(first.id, null)
        val second = repository.startOuting(OutingKind.FISHING, "Second", 200, null, null)
        val b = repository.addEvent(second.id, JournalEventDraft(type = JournalEventType.FISHING_RESULT))
        database.journalDao().insertPhotos(listOf(photo.copy(id = UUID.randomUUID().toString(), outingId = second.id, eventId = b.id)))
        repository.deleteEvent(a.id)
        assertFalse(photo.localFileName in photoStore.deleted)
        assertEquals(photo.localFileName, database.journalDao().getEventPhotos(b.id).single().localFileName)
        repository.deleteOuting(second.id)
        assertTrue(photo.localFileName in photoStore.deleted)
    }

    @Test
    fun editingEventCannotMoveItToAnotherOutingOrRecreateDeletedEvent() = runBlocking {
        val first = repository.startOuting(OutingKind.FISHING, "First", 100, null, null)
        val event = repository.addEvent(first.id, JournalEventDraft(type = JournalEventType.FISHING_RESULT),
            listOf(Uri.parse("content://test/photo/one")))
        repository.completeOuting(first.id, null)
        val second = repository.startOuting(OutingKind.FISHING, "Second", 200, null, null)
        assertTrue(runCatching { repository.updateEvent(event.copy(outingId = second.id)) }.isFailure)
        assertEquals(first.id, database.journalDao().getEvents(first.id).single().outingId)
        assertEquals(first.id, database.journalDao().getEventPhotos(event.id).single().outingId)
        assertTrue(database.journalDao().getEvents(second.id).isEmpty())
        repository.deleteEvent(event.id)
        assertTrue(runCatching { repository.updateEvent(event.copy(title = "stale")) }.isFailure)
        assertTrue(database.journalDao().getEvents(first.id).isEmpty())
    }

    @Test
    fun savedPlaceLinksSurviveOutingEditsAndMultipleVisits_butDeletedOutingsLeaveNoHistory() = runBlocking {
        val stablePlaceId = "stable-place-id"
        val first = repository.startOuting(OutingKind.FISHING, "Первый выезд", 1_700_000_000_000, null, null, stablePlaceId)
        repository.completeOuting(first.id, null)
        val second = repository.startOuting(OutingKind.HUNTING, "Второй выезд", 1_700_000_100_000, null, null, stablePlaceId)
        repository.completeOuting(second.id, null)

        val beforeDelete = (placeVisitStore.load() as PlaceVisitLoadResult.Success).links
        assertEquals(stablePlaceId, placeVisitStore.effectivePlaceId(beforeDelete, first.id, database.journalDao().getOuting(first.id)!!.updatedAt))
        assertEquals(stablePlaceId, placeVisitStore.effectivePlaceId(beforeDelete, second.id, database.journalDao().getOuting(second.id)!!.updatedAt))

        repository.deleteOuting(first.id)
        val remaining = (placeVisitStore.load() as PlaceVisitLoadResult.Success).links
        val liveVersions = listOfNotNull(database.journalDao().getOuting(first.id), database.journalDao().getOuting(second.id))
            .associate { it.id to it.updatedAt }
        assertEquals(listOf(second.id), placeVisitStore.linkedOutingIds(remaining, stablePlaceId, setOf(stablePlaceId), liveVersions))

        val legacyOuting = repository.startOuting(OutingKind.FISHING, "Старая запись без связи", 1_700_000_200_000, null, null)
        assertNull(placeVisitStore.effectivePlaceId(remaining, legacyOuting.id, legacyOuting.updatedAt))
    }

    @Test
    fun corruptedVisitStoreRejectsOnlyTheRequestedLinkAndDoesNotCreatePartialOuting() = runBlocking {
        val existing = repository.startOuting(OutingKind.FISHING, "Существующий выезд", 1_699_999_000_000, null, null)
        repository.completeOuting(existing.id, null)
        val prefs = context.getSharedPreferences(PlaceVisitStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val damaged = "not a link document"
        prefs.edit().putString("link_v1:outing:pendingAt", damaged).commit()

        val failure = runCatching {
            repository.startOuting(OutingKind.FISHING, "Не должно сохраниться частично", 1_700_000_000_000, null, null, "place-id")
        }.exceptionOrNull()

        assertNotNull(failure)
        assertNull(database.journalDao().getOpenOuting())
        assertEquals(existing.id, database.journalDao().getOuting(existing.id)?.id)
        assertEquals(damaged, prefs.getString("link_v1:outing:pendingAt", null))
    }

    @Test
    fun journalCreatesAndReadsOutingsWithoutInternetPermission() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).denyPermissions(Manifest.permission.INTERNET)
        assertEquals(PackageManager.PERMISSION_DENIED, app.checkSelfPermission(Manifest.permission.INTERNET))

        val outing = repository.startOuting(OutingKind.REST, "Автономный выезд", 1_700_000_000_000, null, null)
        assertEquals(outing.id, repository.observeOpenOuting().first()?.id)
        repository.completeOuting(outing.id, null)
        assertEquals(OutingStatus.COMPLETED, repository.observeOutings().first().single().status)
    }

    @Test
    fun firstRoomOpenImportsPreviousSharedPreferencesJournalWithoutDeletingIt() = runBlocking {
        val prefs = context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE)
        val oldJson = """[{"id":"legacy-1","title":"Старый выезд","kind":"HUNTING","createdAt":1700000000000}]"""
        prefs.edit().putString("journal_entries", oldJson).commit()

        val imported = database.journalDao().getOuting("legacy-1")
        assertNotNull(imported)
        assertEquals(OutingKind.HUNTING, imported?.kind)
        assertEquals(OutingStatus.COMPLETED, imported?.status)
        assertEquals(oldJson, prefs.getString("journal_entries", null))
    }

    @Test
    fun deletingPlannerPlanPreservesRealJournalOutingAndMapLink() = runBlocking {
        val prefs = context.getSharedPreferences(SharedPreferencesPlannerStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        try {
            val planner = PlannerRepository(SharedPreferencesPlannerStorage(context))
            val plan = planner.save(PlannerPlanDraft(
                title = "План", type = PlannerTripType.FISHING,
                startsAt = 1_700_000_000_000L, durationMinutes = 60,
                placeId = "place-1", notes = "", goals = "",
                status = PlannerStatus.DRAFT, gearKitIds = emptySet()
            )).getOrThrow()
            val outing = repository.startOuting(OutingKind.FISHING, "Выезд", plan.startsAt, null, null, "place-1")
            planner.linkOuting(plan.id, outing.id).getOrThrow()
            planner.linkOuting(plan.id, outing.id).getOrThrow()
            assertEquals(listOf(outing.id), (planner.load() as PlannerLoadResult.Success).plans.single().linkedOutingIds)
            planner.deletePlan(plan.id).getOrThrow()
            assertTrue((planner.load() as PlannerLoadResult.Success).plans.isEmpty())
            val restored = database.journalDao().getOuting(outing.id)
            assertEquals(outing, restored)
            val links = (placeVisitStore.load() as PlaceVisitLoadResult.Success).links
            assertEquals("place-1", placeVisitStore.effectivePlaceId(links, outing.id, outing.updatedAt))
        } finally {
            prefs.edit().clear().commit()
        }
    }

    private fun newDatabase(): JournalDatabase = JournalDatabase.create(context, databaseName)

    private class FakePhotoStore : JournalPhotoStore {
        private var next = 0
        val deleted = mutableSetOf<String>()
        private val directory = File(System.getProperty("java.io.tmpdir"), "dikora-test-photos").apply { mkdirs() }

        override suspend fun copyIntoPrivateStorage(uri: Uri): StoredJournalPhoto {
            next += 1
            return StoredJournalPhoto("test-$next.jpg", "image/jpeg")
        }

        override fun delete(localFileName: String) { deleted += localFileName }
        override fun file(localFileName: String): File = File(directory, localFileName)
    }
}
