package ru.dikora.app.data

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.community.CommunityPhotoStore
import ru.dikora.app.data.community.CommunityRepository
import ru.dikora.app.data.community.SharedPreferencesCommunityStorage
import ru.dikora.app.data.gear.GearCategory
import ru.dikora.app.data.gear.GearCondition
import ru.dikora.app.data.gear.GearDirection
import ru.dikora.app.data.gear.GearDraft
import ru.dikora.app.data.gear.GearFavoriteStore
import ru.dikora.app.data.gear.GearKitDraft
import ru.dikora.app.data.gear.GearLoadResult
import ru.dikora.app.data.gear.GearPhotoStorage
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.gear.SharedPreferencesGearStorage
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.journal.JournalEventDraft
import ru.dikora.app.data.journal.JournalEventType
import ru.dikora.app.data.journal.JournalFavoriteStore
import ru.dikora.app.data.journal.JournalPhotoStore
import ru.dikora.app.data.journal.JournalRepository
import ru.dikora.app.data.journal.OutingKind
import ru.dikora.app.data.journal.OutingStatus
import ru.dikora.app.data.journal.StoredJournalPhoto
import ru.dikora.app.data.knowledge.AssetKnowledgeCatalogProvider
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.knowledge.SharedPreferencesKnowledgeCatalogStorage
import ru.dikora.app.data.knowledge.SharedPreferencesKnowledgePersonalStorage
import ru.dikora.app.data.planner.PlannerChecklistKind
import ru.dikora.app.data.planner.PlannerFavoriteStore
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.PlannerPlanDraft
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.data.planner.PlannerTripLinksStore
import ru.dikora.app.data.planner.PlannerTripType
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage
import ru.dikora.app.data.safety.SafetyRepository
import ru.dikora.app.data.safety.SharedPreferencesSafetyStorage
import ru.dikora.app.data.search.GlobalSearchCoordinator
import ru.dikora.app.data.search.GlobalSearchTarget
import ru.dikora.app.data.weather.SharedPreferencesWeatherStorage
import ru.dikora.app.data.weather.WeatherPhotoStore
import ru.dikora.app.data.weather.WeatherRepository
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CrossModuleScenariosTest {

    private lateinit var context: Context
    private lateinit var databaseName: String
    private lateinit var journalDb: JournalDatabase
    private lateinit var photoStore: TestPhotoStore
    private lateinit var placeVisitStore: PlaceVisitStore
    private lateinit var journalRepo: JournalRepository
    private lateinit var localStore: LocalStore
    private lateinit var gearRepo: GearRepository
    private lateinit var plannerRepo: PlannerRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        databaseName = "cross-module-test-${UUID.randomUUID()}.db"
        photoStore = TestPhotoStore()

        // Clear SharedPreferences
        context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(PlaceVisitStore.PREFERENCES_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(SharedPreferencesGearStorage.PREFERENCES_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(SharedPreferencesPlannerStorage.PREFERENCES_NAME, Context.MODE_PRIVATE).edit().clear().commit()

        journalDb = JournalDatabase.create(context, databaseName)
        placeVisitStore = PlaceVisitStore(context)
        journalRepo = JournalRepository(journalDb, photoStore, placeVisitStore)
        localStore = LocalStore(context)
        gearRepo = GearRepository(SharedPreferencesGearStorage(context), TestGearPhotoStorage())
        plannerRepo = PlannerRepository(SharedPreferencesPlannerStorage(context))
    }

    @After
    fun tearDown() {
        if (::journalDb.isInitialized) journalDb.close()
    }

    @Test
    fun globalSearchRefreshUsesCurrentPlaceIds() = runBlocking {
        val places = LocalPlaceRepository(localStore, InternalPlacePhotoStorage(context))
        val coordinator = GlobalSearchCoordinator(
            journalRepo, JournalFavoriteStore(context), places, placeVisitStore,
            gearRepo, GearFavoriteStore(context), plannerRepo, PlannerFavoriteStore(context),
            PlannerTripLinksStore(context),
            KnowledgeRepository(
                SharedPreferencesKnowledgeCatalogStorage(context),
                SharedPreferencesKnowledgePersonalStorage(context),
                AssetKnowledgeCatalogProvider(context)
            ),
            WeatherRepository(SharedPreferencesWeatherStorage(context), WeatherPhotoStore(context)),
            SafetyRepository(SharedPreferencesSafetyStorage(context)),
            CommunityRepository(SharedPreferencesCommunityStorage(context), CommunityPhotoStore(context))
        )
        val oldPlace = PlaceEntry("old", "Тестовая переправа", "", 1000L)
        val newPlace = oldPlace.copy(id = "new", name = "Тестовая переправа верхняя")
        assertTrue(localStore.updatePlaces { listOf(oldPlace) } is PlaceUpdateResult.Updated)
        val first = coordinator.search("Тестовая переправа").results
            .single { it.target == GlobalSearchTarget.MAP_PLACE }
        assertEquals(oldPlace.id, first.recordId)

        assertTrue(localStore.updatePlaces { listOf(newPlace) } is PlaceUpdateResult.Updated)
        coordinator.invalidate()

        val refreshed = coordinator.search("Тестовая переправа").results
            .single { it.target == GlobalSearchTarget.MAP_PLACE }
        assertEquals(newPlace.id, refreshed.recordId)
    }

    @Test
    fun scenarioA_placeToPlannerToGearChecklistCompletion() = runBlocking {
        // 1. Create a Place
        val place = PlaceEntry(
            id = "place-pike-lake",
            name = "Озеро Щучье",
            note = "Глубокая заводь у камышей",
            createdAt = System.currentTimeMillis(),
            category = PlaceCategory.FISHING,
            latitude = 60.1234,
            longitude = 30.5678,
            isFavorite = true,
            isPrivate = true
        )
        localStore.updatePlaces { listOf(place) }
        val loadedPlaces = (localStore.loadPlaces() as PlaceLoadResult.Success).places
        assertEquals(1, loadedPlaces.size)
        assertEquals("Озеро Щучье", loadedPlaces.first().name)

        // 2. Create Gear Items and Kit
        val rod = gearRepo.saveItem(
            GearDraft(
                id = null,
                name = "Спиннинг 2.4м",
                category = GearCategory.RODS,
                direction = GearDirection.FISHING,
                photoFileName = null,
                brand = "Daiwa",
                model = "Ninja",
                purchasedAt = null,
                condition = GearCondition.EXCELLENT,
                cost = 4500.0,
                quantity = 1,
                description = "Тест 5-20г",
                notes = ""
            ),
            emptySet()
        ).getOrThrow().item

        val lure = gearRepo.saveItem(
            GearDraft(
                id = null,
                name = "Воблер Минноу 110",
                category = GearCategory.LURES,
                direction = GearDirection.FISHING,
                photoFileName = null,
                brand = "ZipBaits",
                model = "Orbit",
                purchasedAt = null,
                condition = GearCondition.GOOD,
                cost = 1200.0,
                quantity = 1,
                description = "Суспендер",
                notes = ""
            ),
            emptySet()
        ).getOrThrow().item

        val kit = gearRepo.saveKit(
            GearKitDraft(
                id = null,
                name = "Хищник: Спиннинг",
                itemIds = setOf(rod.id, lure.id)
            )
        ).getOrThrow()

        // 3. Create Planner Plan linking the Place and the Gear Kit
        val plan = plannerRepo.save(
            PlannerPlanDraft(
                id = null,
                title = "Выезд на щуку",
                type = PlannerTripType.FISHING,
                startsAt = System.currentTimeMillis() + 86_400_000L,
                durationMinutes = 360,
                placeId = place.id,
                notes = "Утренний клёв с рассвета",
                goals = "Проверить глубокую бровку",
                status = PlannerStatus.DRAFT,
                gearKitIds = emptySet()
            )
        ).getOrThrow()
        assertEquals(place.id, plan.placeId)

        // 4. Attach Gear Kit to Plan and add tasks to Checklist
        val planWithKit = plannerRepo.setGearKits(plan.id, setOf(kit.id)).getOrThrow()
        assertTrue(planWithKit.gearKitIds.contains(kit.id))

        val planWithTask = plannerRepo.addChecklistEntry(
            plan.id,
            "Зарядить эхолот",
            PlannerChecklistKind.TASK
        ).getOrThrow()
        val task = planWithTask.checklist.single()
        assertFalse(task.isCompleted)

        // 5. Mark items as completed and advance plan status
        plannerRepo.setChecklistCompleted(plan.id, task.id, true).getOrThrow()
        val preparingPlan = plannerRepo.setStatus(plan.id, PlannerStatus.PREPARING).getOrThrow()

        assertEquals(PlannerStatus.PREPARING, preparingPlan.status)
        assertTrue(preparingPlan.checklist.single().isCompleted)
    }

    @Test
    fun scenarioB_journalOutingWithPlaceEventsCatchAndVisitHistory() = runBlocking {
        // 1. Create a Place
        val place = PlaceEntry(
            id = "place-forest-river",
            name = "Река Лесная",
            note = "Перекат за старым мостом",
            createdAt = System.currentTimeMillis(),
            category = PlaceCategory.FISHING,
            latitude = 59.9876,
            longitude = 31.4321
        )
        localStore.updatePlaces { listOf(place) }

        // 2. Start Outing in Journal linked to the Place
        val startedAt = System.currentTimeMillis()
        val outing = journalRepo.startOuting(
            kind = OutingKind.FISHING,
            title = "Ловля на перекате",
            startedAt = startedAt,
            place = place.name,
            note = "Утренний туман, уровень воды в норме",
            savedPlaceId = place.id
        )
        assertEquals(OutingStatus.ACTIVE, outing.status)
        assertEquals("OPEN", outing.openSlot)

        // 3. Add Catch event
        val catchEvent = journalRepo.addEvent(
            outing.id,
            JournalEventDraft(
                type = JournalEventType.FISHING_RESULT,
                title = "Поимка голавля",
                occurredAt = System.currentTimeMillis(),
                fishSpecies = "Голавль",
                fishWeight = 1.25,
                fishLength = 41.0,
                tackle = "Ультралайт",
                lure = "Колеблющаяся блесна 3.5г",
                comment = "Взял на струе у переката"
            )
        )
        assertEquals("Голавль", catchEvent.fishSpecies)
        assertEquals(1.25, catchEvent.fishWeight!!, 0.001)

        // 4. Add Note event
        val noteEvent = journalRepo.addEvent(
            outing.id,
            JournalEventDraft(
                type = JournalEventType.NOTE,
                title = "Погода улучшилась",
                occurredAt = System.currentTimeMillis(),
                comment = "Ветер стих, выглянуло солнце"
            )
        )
        assertNotNull(noteEvent.id)

        // 5. Complete Outing
        journalRepo.completeOuting(outing.id, "Отличный выезд, протестировал новые микроколебалки")
        val completed = journalRepo.loadOutingWithEventsForExport(outing.id)
        assertNotNull(completed)
        assertEquals(OutingStatus.COMPLETED, completed!!.outing.status)
        assertEquals(2, completed.events.size)

        // 6. Verify visit history recorded for the Place
        val links = (placeVisitStore.load() as PlaceVisitLoadResult.Success).links
        val linkedPlace = placeVisitStore.effectivePlaceId(links, outing.id, outing.updatedAt)
        assertEquals(place.id, linkedPlace)
    }

    @Test
    fun scenarioC_gearKitMultiMembershipAndIndependentDeletion() = runBlocking {
        // 1. Create a versatile gear item
        val knife = gearRepo.saveItem(
            GearDraft(
                id = null,
                name = "Нож универсальный",
                category = GearCategory.TOOLS,
                direction = GearDirection.UNIVERSAL,
                photoFileName = null,
                brand = "Mora",
                model = "Companion",
                purchasedAt = null,
                condition = GearCondition.EXCELLENT,
                cost = 1800.0,
                quantity = 1,
                description = "Нержавеющая сталь",
                notes = ""
            ),
            emptySet()
        ).getOrThrow().item

        // 2. Create Kit 1 and Kit 2 including this knife
        val fishingKit = gearRepo.saveKit(
            GearKitDraft(id = null, name = "Комплект рыбака", itemIds = setOf(knife.id))
        ).getOrThrow()

        val huntingKit = gearRepo.saveKit(
            GearKitDraft(id = null, name = "Комплект охотника", itemIds = setOf(knife.id))
        ).getOrThrow()

        var snapshot = (gearRepo.load() as GearLoadResult.Success).snapshot
        assertEquals(2, snapshot.kits.count { knife.id in it.itemIds })

        // 3. Remove knife from Kit 1 only
        gearRepo.saveKit(
            GearKitDraft(id = fishingKit.id, name = fishingKit.name, itemIds = emptySet())
        ).getOrThrow()

        snapshot = (gearRepo.load() as GearLoadResult.Success).snapshot
        val updatedFishingKit = snapshot.kits.single { it.id == fishingKit.id }
        val updatedHuntingKit = snapshot.kits.single { it.id == huntingKit.id }

        assertFalse(knife.id in updatedFishingKit.itemIds)
        assertTrue(knife.id in updatedHuntingKit.itemIds)

        // 4. Verify knife still exists in general inventory
        assertTrue(snapshot.items.any { it.id == knife.id })
    }

    @Test
    fun scenarioD_plannerToJournalLinkingAndSafeCancellation() = runBlocking {
        // 1. Create a Plan
        val plan = plannerRepo.save(
            PlannerPlanDraft(
                id = null,
                title = "Осенняя охота",
                type = PlannerTripType.HUNTING,
                startsAt = System.currentTimeMillis() + 100_000L,
                durationMinutes = 240,
                placeId = null,
                notes = "",
                goals = "",
                status = PlannerStatus.PLANNED,
                gearKitIds = emptySet()
            )
        ).getOrThrow()

        // 2. Start an Outing in Journal
        val outing = journalRepo.startOuting(
            kind = OutingKind.HUNTING,
            title = "Охота на перелётах",
            startedAt = System.currentTimeMillis(),
            place = "Северные озёра",
            note = "Утренний лёт"
        )

        // 3. Link Outing to Plan
        plannerRepo.linkOuting(plan.id, outing.id).getOrThrow()
        val linkedPlan = (plannerRepo.load() as PlannerLoadResult.Success).plans.single { it.id == plan.id }
        assertTrue(linkedPlan.linkedOutingIds.contains(outing.id))

        // 4. Cancel the Plan
        val cancelledPlan = plannerRepo.setStatus(plan.id, PlannerStatus.CANCELLED).getOrThrow()
        assertEquals(PlannerStatus.CANCELLED, cancelledPlan.status)

        // 5. Verify the Outing in JOURNAL is completely untouched
        val outingDetails = journalRepo.loadOutingWithEventsForExport(outing.id)
        assertNotNull(outingDetails)
        assertEquals(outing.id, outingDetails!!.outing.id)
        assertEquals(OutingStatus.ACTIVE, outingDetails.outing.status)
        assertEquals("Охота на перелётах", outingDetails.outing.title)
    }

    @Test
    fun scenarioE_crossModuleFullPersistenceAcrossAppRestart() = runBlocking {
        // 1. Create entities across all modules
        val place = PlaceEntry(
            id = "place-restart-test",
            name = "Заливное озеро",
            note = "Заметка до перезапуска",
            createdAt = 1_000_000L,
            category = PlaceCategory.FISHING,
            latitude = 61.0,
            longitude = 32.0,
            isFavorite = true
        )
        localStore.updatePlaces { listOf(place) }

        val gear = gearRepo.saveItem(
            GearDraft(
                id = null,
                name = "Катушка 3000",
                category = GearCategory.REELS,
                direction = GearDirection.FISHING,
                photoFileName = null,
                brand = "Shimano",
                model = "Catana",
                purchasedAt = null,
                condition = GearCondition.GOOD,
                cost = 3200.0,
                quantity = 1,
                description = "",
                notes = ""
            ),
            emptySet()
        ).getOrThrow().item

        val plan = plannerRepo.save(
            PlannerPlanDraft(
                id = null,
                title = "План до перезапуска",
                type = PlannerTripType.FISHING,
                startsAt = 2_000_000L,
                durationMinutes = 180,
                placeId = place.id,
                notes = "",
                goals = "",
                status = PlannerStatus.PLANNED,
                gearKitIds = emptySet()
            )
        ).getOrThrow()

        val outing = journalRepo.startOuting(
            kind = OutingKind.FISHING,
            title = "Выезд до перезапуска",
            startedAt = 1_500_000L,
            place = place.name,
            note = "Проверка сохранности",
            savedPlaceId = place.id
        )

        // 2. Simulate complete restart: close database, drop references, instantiate new repositories
        journalDb.close()

        val newJournalDb = JournalDatabase.create(context, databaseName)
        val newJournalRepo = JournalRepository(newJournalDb, photoStore, PlaceVisitStore(context))
        val newLocalStore = LocalStore(context)
        val newGearRepo = GearRepository(SharedPreferencesGearStorage(context), TestGearPhotoStorage())
        val newPlannerRepo = PlannerRepository(SharedPreferencesPlannerStorage(context))

        try {
            // 3. Verify MAP place persisted
            val reloadedPlaces = (newLocalStore.loadPlaces() as PlaceLoadResult.Success).places
            val reloadedPlace = reloadedPlaces.single { it.id == place.id }
            assertEquals("Заливное озеро", reloadedPlace.name)
            assertTrue(reloadedPlace.isFavorite)

            // 4. Verify GEAR item persisted
            val reloadedGear = (newGearRepo.load() as GearLoadResult.Success).snapshot.items
            val reloadedItem = reloadedGear.single { it.id == gear.id }
            assertEquals("Катушка 3000", reloadedItem.name)
            assertEquals("Shimano", reloadedItem.brand)

            // 5. Verify PLANNER plan persisted
            val reloadedPlans = (newPlannerRepo.load() as PlannerLoadResult.Success).plans
            val reloadedPlan = reloadedPlans.single { it.id == plan.id }
            assertEquals("План до перезапуска", reloadedPlan.title)
            assertEquals(place.id, reloadedPlan.placeId)

            // 6. Verify JOURNAL outing persisted and remains open/active
            val reloadedOuting = newJournalRepo.observeOpenOuting().first()
            assertNotNull(reloadedOuting)
            assertEquals(outing.id, reloadedOuting!!.id)
            assertEquals(OutingStatus.ACTIVE, reloadedOuting.status)
            assertEquals("Выезд до перезапуска", reloadedOuting.title)
        } finally {
            newJournalDb.close()
        }
    }

    private class TestPhotoStore : JournalPhotoStore {
        override suspend fun copyIntoPrivateStorage(uri: Uri): StoredJournalPhoto =
            StoredJournalPhoto("test-${UUID.randomUUID()}.jpg", "image/jpeg")
        override fun delete(localFileName: String) = Unit
        override fun file(localFileName: String): File = File("/tmp", localFileName)
    }

    private class TestGearPhotoStorage : GearPhotoStorage {
        override suspend fun copyFrom(uri: Uri): String = "gear-photo.jpg"
        override fun delete(fileName: String): Boolean = true
        override fun file(fileName: String): File = File("/tmp", fileName)
        override fun totalBytes(): Long = 0L
    }
}
