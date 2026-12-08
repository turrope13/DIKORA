package ru.dikora.app.ui

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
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
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.AppTab
import ru.dikora.app.MainActivity
import ru.dikora.app.data.CoordinateDisplayFormat
import ru.dikora.app.data.journal.HuntOutcome
import ru.dikora.app.data.InternalPlacePhotoStorage
import ru.dikora.app.data.JournalPlaceVisitHistorySource
import ru.dikora.app.data.LocalPlaceRepository
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PlaceCategory
import ru.dikora.app.data.PlaceCoordinateFormatter
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.PlaceDraft
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.PlaceLoadResult
import ru.dikora.app.data.PlaceVisitLoadResult
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.backup.BackupArchiveManager
import ru.dikora.app.data.backup.BackupRestoreMode
import ru.dikora.app.data.backup.BackupValidationStatus
import ru.dikora.app.data.gear.GearCategory
import ru.dikora.app.data.gear.GearCondition
import ru.dikora.app.data.gear.GearDirection
import ru.dikora.app.data.gear.GearDraft
import ru.dikora.app.data.gear.GearItem
import ru.dikora.app.data.gear.GearKit
import ru.dikora.app.data.gear.GearKitDraft
import ru.dikora.app.data.gear.GearLoadResult
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.gear.InternalGearPhotoStorage
import ru.dikora.app.data.gear.SharedPreferencesGearStorage
import ru.dikora.app.data.journal.InternalJournalPhotoStore
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.journal.JournalEventDraft
import ru.dikora.app.data.journal.JournalEventType
import ru.dikora.app.data.journal.JournalRepository
import ru.dikora.app.data.journal.OutingKind
import ru.dikora.app.data.journal.OutingStatus
import ru.dikora.app.data.planner.PlannerChecklistEntry
import ru.dikora.app.data.planner.PlannerChecklistKind
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.PlannerPlanDraft
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.data.planner.PlannerTripType
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppProductFlowsUiTest {
    private lateinit var context: Context
    private lateinit var db: JournalDatabase
    private lateinit var journalRepo: JournalRepository
    private lateinit var placeRepo: LocalPlaceRepository
    private lateinit var placeVisitStore: PlaceVisitStore
    private lateinit var gearRepo: GearRepository
    private lateinit var plannerRepo: PlannerRepository
    private lateinit var store: LocalStore
    private lateinit var dbName: String

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        dbName = "ui-test-${UUID.randomUUID()}.db"
        db = JournalDatabase.create(context, dbName)
        placeVisitStore = PlaceVisitStore(context)
        journalRepo = JournalRepository(db, InternalJournalPhotoStore(context), placeVisitStore)
        store = LocalStore(context)
        placeRepo = LocalPlaceRepository(store, InternalPlacePhotoStorage(context))
        gearRepo = GearRepository(SharedPreferencesGearStorage(context), InternalGearPhotoStorage(context))
        plannerRepo = PlannerRepository(SharedPreferencesPlannerStorage(context))
    }

    @After
    fun teardown() {
        db.close()
        context.deleteDatabase(dbName)
        context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(PlaceVisitStore.PREFERENCES_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("dikora_gear", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("dikora_planner", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun mainActivityLaunchesSuccessfullyAndHostsTabs() {
        val controller = Robolectric.buildActivity(MainActivity::class.java)
        controller.create().start().resume()
        val activity = controller.get()
        assertNotNull(activity)
        assertFalse(activity.isFinishing)

        // Verify tabs enumeration and titles
        assertEquals(4, AppTab.entries.size)
        assertEquals("Главная", AppTab.HOME.title)
        assertEquals("Дневник", AppTab.DIARY.title)
        assertEquals("Места", AppTab.PLACES.title)
        assertEquals("Профиль", AppTab.PROFILE.title)

        controller.pause().stop().destroy()
    }

    @Test
    fun journalFishingOutingFullUserFlow() = runBlocking {
        // 1. Create a Place first
        val place = placeRepo.savePlace(
            PlaceDraft(
                id = null,
                name = "Ладожские шхеры",
                description = "Каменистый мыс",
                createdAt = System.currentTimeMillis(),
                category = PlaceCategory.FISHING,
                latitude = 61.350,
                longitude = 30.150,
                photoFileNames = emptyList(),
                isFavorite = false
            )
        ).getOrThrow().place

        // 2. Start fishing outing linked to place
        val started = journalRepo.startOuting(
            kind = OutingKind.FISHING,
            title = "Осенний джиг",
            startedAt = 1_700_000_000_000L,
            place = place.name,
            note = "Ветер 3 м/с",
            savedPlaceId = place.id
        )
        assertEquals(OutingStatus.ACTIVE, started.status)
        assertEquals(started.id, journalRepo.observeOpenOuting().first()?.id)

        // 3. Add catch event
        val catchEvent = journalRepo.addEvent(
            outingId = started.id,
            draft = JournalEventDraft(
                type = JournalEventType.FISHING_RESULT,
                title = "Поимка судака",
                comment = "Глубина 7 метров",
                fishSpecies = "Судак",
                fishCount = 1,
                fishWeight = 2.4,
                fishLength = 56.0,
                lure = "Keitech Easy Shiner 4",
                tackle = "Hearty Rise Jig Force"
            )
        )
        assertNotNull(catchEvent.id)

        // 4. Add field note
        val noteEvent = journalRepo.addEvent(
            outingId = started.id,
            draft = JournalEventDraft(
                type = JournalEventType.NOTE,
                title = "Смена точки",
                comment = "Переход к дальнему острову"
            )
        )
        assertNotNull(noteEvent.id)

        // 5. Pause and resume
        journalRepo.pauseOuting(started.id)
        assertEquals(OutingStatus.PAUSED, db.journalDao().getOuting(started.id)?.status)

        journalRepo.resumeOuting(started.id)
        assertEquals(OutingStatus.ACTIVE, db.journalDao().getOuting(started.id)?.status)

        // 6. Complete outing
        journalRepo.completeOuting(started.id, "Отличная рыбалка, судак активен")
        val completed = db.journalDao().getOuting(started.id)
        assertEquals(OutingStatus.COMPLETED, completed?.status)
        assertEquals("Отличная рыбалка, судак активен", completed?.finalComment)

        // 7. Verify place visit history
        val links = (placeVisitStore.load() as PlaceVisitLoadResult.Success).links
        val visitedPlace = placeVisitStore.effectivePlaceId(links, started.id, completed!!.updatedAt)
        assertEquals(place.id, visitedPlace)

        val outingDetail = journalRepo.observeOutingWithEvents(started.id).first()
        assertNotNull(outingDetail)
        assertEquals(2, outingDetail!!.events.size)
    }

    @Test
    fun journalHuntingOutingWithObservationUserFlow() = runBlocking {
        // Start hunting outing
        val outing = journalRepo.startOuting(
            kind = OutingKind.HUNTING,
            title = "Осенняя охота",
            startedAt = 1_700_100_000_000L,
            place = "Северный бор",
            note = "Утренний туман"
        )
        assertEquals(OutingKind.HUNTING, outing.kind)

        // Add observation event without prey
        val observation = journalRepo.addEvent(
            outingId = outing.id,
            draft = JournalEventDraft(
                type = JournalEventType.HUNT_OBSERVATION,
                title = "Наблюдение тетеревов",
                animalSpecies = "Тетерев",
                huntOutcome = HuntOutcome.OBSERVATION,
                comment = "Стая из 6 птиц на берёзах"
            )
        )
        assertEquals(HuntOutcome.OBSERVATION, observation.huntOutcome)
        assertEquals("Тетерев", observation.animalSpecies)

        // Complete outing
        journalRepo.completeOuting(outing.id, "Выход без выстрела, отличная разведка")
        val completed = db.journalDao().getOuting(outing.id)
        assertEquals(OutingStatus.COMPLETED, completed?.status)
        assertEquals("Выход без выстрела, отличная разведка", completed?.finalComment)
    }

    @Test
    fun placesMapFullUserFlow() = runBlocking {
        // 1. Create place
        val place = placeRepo.savePlace(
            PlaceDraft(
                id = null,
                name = "Лесная стоянка",
                description = "Родник рядом, сухие дрова",
                createdAt = System.currentTimeMillis(),
                category = PlaceCategory.CAMP,
                latitude = 59.93863,
                longitude = 30.31413,
                photoFileNames = emptyList(),
                isFavorite = true
            )
        ).getOrThrow().place

        // 2. Load places
        val loadResult = placeRepo.loadPlaces()
        assertTrue(loadResult is PlaceLoadResult.Success)
        val loadedPlaces = (loadResult as PlaceLoadResult.Success).places
        val found = loadedPlaces.single { it.id == place.id }
        assertEquals("Лесная стоянка", found.name)
        assertTrue(found.isFavorite)

        // 3. Format coordinates: DD, DDM, DMS
        val dd = PlaceCoordinateFormatter.format(found.latitude!!, found.longitude!!, CoordinateDisplayFormat.DECIMAL)
        val ddm = PlaceCoordinateFormatter.format(found.latitude!!, found.longitude!!, CoordinateDisplayFormat.DEGREES_MINUTES)
        val dms = PlaceCoordinateFormatter.format(found.latitude!!, found.longitude!!, CoordinateDisplayFormat.DEGREES_MINUTES_SECONDS)

        assertTrue(dd.contains("59.938630° N"))
        assertTrue(ddm.contains("59°"))
        assertTrue(dms.contains("59°"))

        // 4. Update place
        val updated = PlaceDraft(
            id = found.id,
            name = found.name,
            description = "Оборудовано кострище",
            createdAt = found.createdAt,
            category = found.category,
            latitude = found.latitude,
            longitude = found.longitude,
            photoFileNames = found.photoFileNames,
            isFavorite = found.isFavorite
        )
        placeRepo.savePlace(updated).getOrThrow()
        assertEquals("Оборудовано кострище", (placeRepo.loadPlaces() as PlaceLoadResult.Success).places.single().note)

        // 5. Delete place
        placeRepo.deletePlace(found.id).getOrThrow()
        assertTrue((placeRepo.loadPlaces() as PlaceLoadResult.Success).places.isEmpty())
    }

    @Test
    fun gearInventoryFullUserFlow() = runBlocking {
        // 1. Create gear items
        val rod = gearRepo.saveItem(
            GearDraft(
                id = null,
                name = "Favorite Blue Bird",
                category = GearCategory.RODS,
                direction = GearDirection.FISHING,
                photoFileName = null,
                brand = "Favorite",
                model = "BB-682SUL",
                purchasedAt = null,
                condition = GearCondition.EXCELLENT,
                cost = 4500.0,
                quantity = 1,
                description = "Ультралайт 0.5-5г",
                notes = ""
            ),
            emptySet()
        ).getOrThrow().item

        val reel = gearRepo.saveItem(
            GearDraft(
                id = null,
                name = "Shimano Sahara 1000",
                category = GearCategory.REELS,
                direction = GearDirection.FISHING,
                photoFileName = null,
                brand = "Shimano",
                model = "Sahara C2000S",
                purchasedAt = null,
                condition = GearCondition.GOOD,
                cost = 6000.0,
                quantity = 1,
                description = "Катушка 1000",
                notes = ""
            ),
            emptySet()
        ).getOrThrow().item

        // 2. Create Kit and add items
        val kit = gearRepo.saveKit(
            GearKitDraft(id = null, name = "Окунёвый комплект", itemIds = setOf(rod.id, reel.id))
        ).getOrThrow()
        assertEquals("Окунёвый комплект", kit.name)
        assertEquals(2, kit.itemIds.size)

        // 3. Item can belong to multiple kits
        val multiKit = gearRepo.saveKit(
            GearKitDraft(id = null, name = "Универсальный ультралайт", itemIds = setOf(rod.id))
        ).getOrThrow()
        assertTrue(multiKit.itemIds.contains(rod.id))

        // 4. Safe delete: deleting kit does not delete items
        gearRepo.deleteKit(kit.id).getOrThrow()
        val snapshot = (gearRepo.load() as GearLoadResult.Success).snapshot
        assertEquals(2, snapshot.items.size)
        // 4 built-in preset kits + 1 custom multiKit = 5 kits total
        assertEquals(5, snapshot.kits.size)
        assertEquals(1, snapshot.kits.count { !it.isBuiltIn })
        assertEquals(multiKit.id, snapshot.kits.first { !it.isBuiltIn }.id)
    }

    @Test
    fun plannerTripPlanningFullUserFlow() = runBlocking {
        // 1. Create Plan
        val plan = plannerRepo.save(
            PlannerPlanDraft(
                id = null,
                title = "Выезд на глухариный ток",
                type = PlannerTripType.HUNTING,
                startsAt = System.currentTimeMillis() + 86_400_000L,
                durationMinutes = 240,
                placeId = null,
                notes = "Сбор в 04:00 утра",
                goals = "Разведка токовища",
                status = PlannerStatus.PLANNED,
                gearKitIds = emptySet(),
                checklist = listOf(
                    PlannerChecklistEntry(id = "task-1", title = "Проверить фонари", kind = PlannerChecklistKind.TASK),
                    PlannerChecklistEntry(id = "task-2", title = "Взять патронташ", kind = PlannerChecklistKind.TASK)
                )
            )
        ).getOrThrow()

        assertEquals(PlannerStatus.PLANNED, plan.status)
        assertEquals(2, plan.checklist.size)

        // 2. Complete a checklist task
        val toggled = plannerRepo.setChecklistCompleted(plan.id, "task-1", true).getOrThrow()
        assertTrue(toggled.checklist.first { it.id == "task-1" }.isCompleted)

        // 3. Status transition: IN_PROGRESS -> COMPLETED
        plannerRepo.setStatus(plan.id, PlannerStatus.IN_PROGRESS).getOrThrow()
        assertEquals(PlannerStatus.IN_PROGRESS, (plannerRepo.load() as PlannerLoadResult.Success).plans.single().status)

        plannerRepo.setStatus(plan.id, PlannerStatus.COMPLETED).getOrThrow()
        assertEquals(PlannerStatus.COMPLETED, (plannerRepo.load() as PlannerLoadResult.Success).plans.single().status)
    }

    @Test
    fun themeSwitchingAndStatePersistenceAcrossRestart() {
        val initialStore = LocalStore(context)
        assertFalse(initialStore.isDarkTheme)

        // Switch theme
        initialStore.isDarkTheme = true
        assertTrue(initialStore.isDarkTheme)

        // Recreate LocalStore instance to simulate app restart
        val reopenedStore = LocalStore(context)
        assertTrue("Theme must persist across app restart", reopenedStore.isDarkTheme)

        // Revert
        reopenedStore.isDarkTheme = false
        assertFalse(LocalStore(context).isDarkTheme)
    }

    @Test
    fun backupCenterFullWorkflow() = runBlocking {
        // Add sample data
        store.updatePlaces {
            listOf(PlaceEntry("bp-place-1", "Тестовая точка", "Заметка", System.currentTimeMillis()))
        }

        val manager = BackupArchiveManager(context)
        val plan = manager.prepare()
        val archiveBytes = ByteArrayOutputStream().use { out ->
            manager.write(out, plan)
            out.toByteArray()
        }

        // Validate
        val report = manager.validate(ByteArrayInputStream(archiveBytes))
        assertTrue(report.status == BackupValidationStatus.VALID || report.status == BackupValidationStatus.VALID_WITH_WARNINGS)

        // Restore MERGE
        val mergeOutcome = manager.restore(ByteArrayInputStream(archiveBytes), BackupRestoreMode.MERGE_ADD_NEW).getOrThrow()
        assertTrue(mergeOutcome.isSuccess)
        assertEquals(BackupRestoreMode.MERGE_ADD_NEW, mergeOutcome.mode)

        // Restore FULL_REPLACE
        val replaceOutcome = manager.restore(ByteArrayInputStream(archiveBytes), BackupRestoreMode.FULL_REPLACE).getOrThrow()
        assertTrue(replaceOutcome.isSuccess)
        assertEquals(BackupRestoreMode.FULL_REPLACE, replaceOutcome.mode)
        assertNotNull(replaceOutcome.preRestoreBackupPath)
    }
}
