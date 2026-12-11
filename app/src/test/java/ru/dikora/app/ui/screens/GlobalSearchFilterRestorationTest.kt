package ru.dikora.app.ui.screens

import android.os.Parcelable
import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.Composition
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import java.io.Serializable
import kotlin.coroutines.EmptyCoroutineContext
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.search.GlobalSearchModule

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GlobalSearchFilterRestorationTest {
    @Test fun selectedFiltersSurviveRecreation() {
        val registry = registry()
        withFilters(registry) { filters ->
            filters.module.value = GlobalSearchModule.COMMUNITY
            filters.favorites.value = true
            filters.recent.value = true
            filters.period.value = SearchPeriod.CURRENT_YEAR
            filters.category.value = "Тип"
            filters.status.value = "Статус"
            filters.photos.value = true
            filters.linked.value = true
            withFilters(registry(registry.performSave())) { restored ->
                assertEquals(GlobalSearchModule.COMMUNITY, restored.module.value)
                assertTrue(restored.favorites.value)
                assertTrue(restored.recent.value)
                assertEquals(SearchPeriod.CURRENT_YEAR, restored.period.value)
                assertEquals("Тип", restored.category.value)
                assertEquals("Статус", restored.status.value)
                assertTrue(restored.photos.value)
                assertTrue(restored.linked.value)
            }
        }
    }

    @Test fun freshSearchUsesDefaultFilters() {
        withFilters(registry()) { filters ->
            assertEquals(GlobalSearchModule.ALL, filters.module.value)
            assertFalse(filters.favorites.value)
            assertFalse(filters.recent.value)
            assertEquals(SearchPeriod.ANY, filters.period.value)
            assertNull(filters.category.value)
            assertNull(filters.status.value)
            assertFalse(filters.photos.value)
            assertFalse(filters.linked.value)
        }
    }

    private fun registry(restored: Map<String, List<Any?>>? = null) =
        SaveableStateRegistry(restored) { it is Parcelable || it is Serializable }

    private fun withFilters(registry: SaveableStateRegistry, verify: (GlobalSearchFilters) -> Unit) {
        val recomposer = Recomposer(EmptyCoroutineContext)
        val composition = Composition(object : AbstractApplier<Unit>(Unit) {
            override fun insertBottomUp(index: Int, instance: Unit) = Unit
            override fun insertTopDown(index: Int, instance: Unit) = Unit
            override fun move(from: Int, to: Int, count: Int) = Unit
            override fun remove(index: Int, count: Int) = Unit
            override fun onClear() = Unit
        }, recomposer)
        try {
            lateinit var filters: GlobalSearchFilters
            composition.setContent {
                CompositionLocalProvider(LocalSaveableStateRegistry provides registry) {
                    filters = rememberGlobalSearchFilters()
                }
            }
            verify(filters)
        } finally {
            composition.dispose()
            recomposer.cancel()
        }
    }
}
