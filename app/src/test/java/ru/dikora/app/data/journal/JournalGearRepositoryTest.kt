package ru.dikora.app.data.journal

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.gear.GearCategory
import ru.dikora.app.data.gear.GearCondition
import ru.dikora.app.data.gear.GearDirection
import ru.dikora.app.data.gear.GearItem
import ru.dikora.app.data.gear.GearKit
import ru.dikora.app.data.gear.GearSnapshot

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class JournalGearRepositoryTest {
    private lateinit var context: Context
    private lateinit var storage: MemoryJournalGearStorage
    private lateinit var repository: JournalGearRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(SharedPreferencesJournalGearStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
        storage = MemoryJournalGearStorage()
        repository = JournalGearRepository(storage)
    }

    @After
    fun tearDown() {
        context.getSharedPreferences(SharedPreferencesJournalGearStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun outingWithoutGearEntryRemainsAValidEmptyHistory() = runBlocking {
        val loaded = repository.load("legacy-outing")

        assertTrue(loaded is JournalGearListResult.Success)
        assertFalse((loaded as JournalGearListResult.Success).records.containsKey("legacy-outing"))
    }

    @Test
    fun savesOnlyChosenItemsAndKitMembersWithStableIdsAndLabels() = runBlocking {
        val rod = gearItem("gear-rod", "Спиннинг", GearCategory.RODS, "Daiwa", "R-1")
        val reel = gearItem("gear-reel", "Катушка", GearCategory.REELS, "Shimano", "S-2")
        val unrelated = gearItem("gear-tent", "Палатка", GearCategory.CAMPING, null, null, GearDirection.UNIVERSAL)
        val catalog = GearSnapshot(
            items = listOf(rod, reel, unrelated),
            kits = listOf(GearKit("kit-fishing", "Речной комплект", listOf(reel.id), false))
        )

        val saved = repository.saveSelection("outing-1", setOf(rod.id), "kit-fishing", catalog).getOrThrow()

        assertEquals(listOf(rod.id), saved?.items?.map { it.id })
        assertEquals("Спиннинг", saved?.items?.single()?.name)
        assertEquals("Удилища", saved?.items?.single()?.category)
        assertEquals("Daiwa", saved?.items?.single()?.brand)
        assertEquals("kit-fishing", saved?.kit?.id)
        assertEquals("Катушка", saved?.kit?.items?.single()?.name)
        assertFalse(saved?.items.orEmpty().any { it.id == unrelated.id })
        assertEquals(saved, (repository.load("outing-1") as JournalGearListResult.Success).records["outing-1"])
    }

    @Test
    fun sharedPreferencesSnapshotsSurviveRepositoryRecreation() = runBlocking {
        val item = gearItem("persisted-item", "Компактный фонарь", GearCategory.ELECTRONICS, "North", "Mini", GearDirection.UNIVERSAL)
        val catalog = GearSnapshot(
            items = listOf(item),
            kits = listOf(GearKit("persisted-kit", "Ночной выход", listOf(item.id), false))
        )
        val first = JournalGearRepository(SharedPreferencesJournalGearStorage(context))
        val saved = first.saveSelection("persisted-outing", setOf(item.id), "persisted-kit", catalog).getOrThrow()
        val reopened = JournalGearRepository(SharedPreferencesJournalGearStorage(context))

        assertEquals(saved, (reopened.load("persisted-outing") as JournalGearListResult.Success).records["persisted-outing"])
    }

    @Test
    fun inventoryAndKitDeletionDoNotRewriteSavedHistory() = runBlocking {
        val item = gearItem("stable-item", "Старое название", GearCategory.RODS, "Brand", "Model")
        val originalCatalog = GearSnapshot(
            items = listOf(item),
            kits = listOf(GearKit("stable-kit", "Старый комплект", listOf(item.id), false))
        )
        val original = repository.saveSelection("outing-2", setOf(item.id), "stable-kit", originalCatalog).getOrThrow()

        val currentCatalog = GearSnapshot(items = emptyList(), kits = emptyList())
        val savedAgain = repository.saveSelection("outing-2", setOf(item.id), "stable-kit", currentCatalog).getOrThrow()

        assertEquals(original, savedAgain)
        assertEquals("Старое название", savedAgain?.items?.single()?.name)
        assertEquals("Старый комплект", savedAgain?.kit?.name)
        assertEquals("stable-item", savedAgain?.kit?.items?.single()?.id)
    }

    @Test
    fun clearingOptionalSelectionRemovesOnlyThatOutingsRecord() = runBlocking {
        val item = gearItem("item-1", "Куртка", GearCategory.CLOTHING, null, null, GearDirection.UNIVERSAL)
        val catalog = GearSnapshot(items = listOf(item))
        repository.saveSelection("outing-a", setOf(item.id), null, catalog).getOrThrow()
        repository.saveSelection("outing-b", setOf(item.id), null, catalog).getOrThrow()

        assertEquals(null, repository.saveSelection("outing-a", emptySet(), null, catalog).getOrThrow())
        val records = (repository.loadAll() as JournalGearListResult.Success).records
        assertFalse("outing-a" in records)
        assertTrue("outing-b" in records)
    }

    @Test
    fun corruptHistoryIsReportedAndNeverOverwritten() = runBlocking {
        val preferences = context.getSharedPreferences(SharedPreferencesJournalGearStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val damaged = "{broken journal gear data"
        preferences.edit().putString("outing_gear_v1", damaged).commit()
        val actual = JournalGearRepository(SharedPreferencesJournalGearStorage(context))
        val item = gearItem("item-1", "Компас", GearCategory.CAMPING, null, null, GearDirection.UNIVERSAL)

        assertTrue(actual.loadAll() is JournalGearListResult.Failure)
        assertTrue(actual.saveSelection("outing-x", setOf(item.id), null, GearSnapshot(items = listOf(item))).isFailure)
        assertEquals(damaged, preferences.getString("outing_gear_v1", null))
    }

    private fun gearItem(
        id: String,
        name: String,
        category: GearCategory,
        brand: String?,
        model: String?,
        direction: GearDirection = GearDirection.FISHING
    ) = GearItem(
        id = id,
        name = name,
        category = category,
        direction = direction,
        photoFileName = null,
        brand = brand,
        model = model,
        purchasedAt = null,
        condition = GearCondition.GOOD,
        cost = null,
        quantity = 1,
        description = "",
        notes = "",
        createdAt = 1L,
        updatedAt = 1L
    )

    private class MemoryJournalGearStorage : JournalGearStorage {
        private var records: Map<String, JournalGearSelection> = emptyMap()
        var damaged = false

        override fun load(): JournalGearListResult = if (damaged) {
            JournalGearListResult.Failure("Повреждённое тестовое хранилище.")
        } else {
            JournalGearListResult.Success(records)
        }

        override fun update(transform: (Map<String, JournalGearSelection>) -> Map<String, JournalGearSelection>): JournalGearUpdateResult {
            if (damaged) return JournalGearUpdateResult.Rejected("Повреждённое тестовое хранилище.")
            return try {
                records = transform(records)
                JournalGearUpdateResult.Updated(records)
            } catch (error: Exception) {
                JournalGearUpdateResult.Rejected(error.message ?: "Ошибка обновления")
            }
        }
    }
}
