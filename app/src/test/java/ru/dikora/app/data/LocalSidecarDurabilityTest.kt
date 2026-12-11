package ru.dikora.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.gear.GearFavoriteStore
import ru.dikora.app.data.gear.GearMaintenanceStore
import ru.dikora.app.data.gear.GearMaintenanceLoadResult
import ru.dikora.app.data.planner.PlannerFavoriteStore
import ru.dikora.app.data.journal.JournalFavoriteStore

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocalSidecarDurabilityTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private fun prefs(name: String) = context.getSharedPreferences(name, Context.MODE_PRIVATE).also {
        it.edit().clear().commit()
    }
    private fun failing(actual: SharedPreferences): SharedPreferences = object : SharedPreferences by actual {
        override fun edit(): SharedPreferences.Editor {
            val delegate = actual.edit()
            return object : SharedPreferences.Editor by delegate {
                override fun putString(key: String?, value: String?): SharedPreferences.Editor {
                    delegate.putString(key, value)
                    return this
                }
                override fun commit(): Boolean {
                    delegate.apply()
                    return false
                }
            }
        }
    }

    @Test fun favoriteWritesNeverConfirmMemoryOnlyChanges() {
        val gear = GearFavoriteStore(failing(prefs("test_gear_favorites")))
        val planner = PlannerFavoriteStore(failing(prefs("test_plan_favorites")))
        val journal = JournalFavoriteStore(failing(prefs("test_journal_favorites")))
        assertTrue(gear.setFavorite("id", true).isFailure)
        assertTrue(planner.setFavorite("id", true).isFailure)
        assertTrue(journal.setFavorite("id", true).isFailure)
        assertEquals(setOf("id"), gear.load().getOrThrow())
        assertEquals(setOf("id"), planner.load().getOrThrow())
        assertEquals(setOf("id"), journal.load().getOrThrow())
    }

    @Test fun malformedFavoriteIdsAreNotSilentlyRewritten() {
        val journal = prefs("test_journal_invalid")
        for (raw in listOf("[123]", "[\"a\",\"a\"]")) {
            journal.edit().putString("favorite_outing_ids_v1", raw).commit()
            val store = JournalFavoriteStore(journal)
            assertTrue(store.load().isFailure)
            assertTrue(store.setFavorite("b", true).isFailure)
            assertEquals(raw, journal.getString("favorite_outing_ids_v1", null))
        }
        val gear = prefs("test_gear_invalid")
        val duplicate = "[\"a\",\"a\"]"
        gear.edit().putString("favorite_item_ids_v1", duplicate).commit()
        assertTrue(GearFavoriteStore(gear).setFavorite("b", true).isFailure)
        assertEquals(duplicate, gear.getString("favorite_item_ids_v1", null))
    }

    @Test fun maintenanceNeverConfirmsUncertainCommit() {
        val store = GearMaintenanceStore(failing(prefs("test_maintenance")))
        val result = store.add("item", 1L, "Проверка", "")
        assertTrue(result.isFailure)
        assertEquals(1, (store.load() as GearMaintenanceLoadResult.Success).entries.size)
    }
}
