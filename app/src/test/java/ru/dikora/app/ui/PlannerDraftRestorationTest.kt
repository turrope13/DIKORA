package ru.dikora.app.ui

import android.os.Parcel
import android.os.Parcelable
import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.Composition
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import java.io.Serializable
import kotlin.coroutines.EmptyCoroutineContext
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.planner.ExpeditionTemplate
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.data.planner.PlannerTripType
import ru.dikora.app.ui.screens.PlannerPlanEditorFields
import ru.dikora.app.ui.screens.rememberPlannerPlanEditorFields

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlannerDraftRestorationTest {
    @Test
    fun plannerEditorFieldsSurviveSavedInstanceStateRestoration() {
        val registry = registry()
        withEditor(registry) { editor ->
            editor.title.value = "Ночной маршрут"
            editor.type.value = PlannerTripType.REST
            editor.startsAt.value = 1_700_000_000_000L
            editor.durationMinutes.value = "75"
            editor.placeId.value = "lake"
            editor.notes.value = "Привал"
            editor.goals.value = "К северному берегу"
            editor.status.value = PlannerStatus.PLANNED
            editor.selectedKitIds.value = arrayListOf("gear-1")
            editor.selectedTemplate.value = ExpeditionTemplate.WALK

            // Save before disposing the original composition and its registry providers.
            val recreated = registry(parcelRoundTrip(registry.performSave()))
            withEditor(recreated) { restored ->
                assertEquals("Ночной маршрут", restored.title.value)
                assertEquals(PlannerTripType.REST, restored.type.value)
                assertEquals(1_700_000_000_000L, restored.startsAt.value)
                assertEquals("75", restored.durationMinutes.value)
                assertEquals("lake", restored.placeId.value)
                assertEquals("Привал", restored.notes.value)
                assertEquals("К северному берегу", restored.goals.value)
                assertEquals(PlannerStatus.PLANNED, restored.status.value)
                assertEquals(listOf("gear-1"), restored.selectedKitIds.value)
                assertEquals(ExpeditionTemplate.WALK, restored.selectedTemplate.value)
            }
        }
    }

    private fun registry(restored: Map<String, List<Any?>>? = null) =
        SaveableStateRegistry(restored) { it is Parcelable || it is Serializable }

    private fun withEditor(registry: SaveableStateRegistry, verify: (PlannerPlanEditorFields) -> Unit) {
        val recomposer = Recomposer(EmptyCoroutineContext)
        val composition = Composition(object : AbstractApplier<Unit>(Unit) {
            override fun insertBottomUp(index: Int, instance: Unit) = Unit
            override fun insertTopDown(index: Int, instance: Unit) = Unit
            override fun move(from: Int, to: Int, count: Int) = Unit
            override fun remove(index: Int, count: Int) = Unit
            override fun onClear() = Unit
        }, recomposer)
        try {
            lateinit var editor: PlannerPlanEditorFields
            composition.setContent {
                CompositionLocalProvider(LocalSaveableStateRegistry provides registry) {
                    editor = rememberPlannerPlanEditorFields(null, PlannerStatus.DRAFT)
                }
            }
            verify(editor)
        } finally {
            composition.dispose()
            recomposer.cancel()
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun parcelRoundTrip(saved: Map<String, List<Any?>>): Map<String, List<Any?>> {
        val parcel = Parcel.obtain()
        try {
            parcel.writeMap(saved)
            parcel.setDataPosition(0)
            return parcel.readHashMap(javaClass.classLoader, String::class.java, List::class.java)
                as Map<String, List<Any?>>
        } finally {
            parcel.recycle()
        }
    }
}
