package ru.dikora.app.data.map

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.json.JSONObject
import ru.dikora.app.data.PlaceCoordinates

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RouteImportTest {
    private val store = RouteStore(RuntimeEnvironment.getApplication())
    private fun route(id: String, title: String = id) = SavedRoute(id, title,
        listOf(RouteStop("a", "A", PlaceCoordinates(0.0, 0.0)), RouteStop("b", "B", null)))

    @Test fun identicalImportIsIdempotent() {
        store.save(route("one")).getOrThrow()
        val snapshot = store.exportSnapshot().getOrThrow()
        assertEquals(1, store.mergeImport(snapshot, emptySet()).getOrThrow().identicalRoutes)
        assertEquals(listOf(route("one")), store.load().getOrThrow())
    }

    @Test fun conflictingRouteDoesNotOverwrite() {
        store.save(route("one")).getOrThrow()
        val snapshot = store.exportSnapshot().getOrThrow()
        store.save(route("one", "local")).getOrThrow()
        assertEquals(listOf("one"), store.previewImport(snapshot).getOrThrow().conflictingRouteIds)
        assertTrue(store.mergeImport(snapshot, emptySet()).isFailure)
        assertEquals("local", store.load().getOrThrow().single().title)
    }

    @Test fun newRoutePreservesLocalLibrary() {
        store.save(route("incoming")).getOrThrow()
        val snapshot = store.exportSnapshot().getOrThrow()
        store.delete("incoming").getOrThrow()
        store.save(route("local")).getOrThrow()
        assertEquals(1, store.mergeImport(snapshot, emptySet()).getOrThrow().newRoutes)
        assertEquals(setOf("incoming", "local"), store.load().getOrThrow().map { it.id }.toSet())
    }

    @Test fun missingPlanBlocksImport() {
        store.save(route("one")).getOrThrow()
        store.linkPlan("plan", "one").getOrThrow()
        val snapshot = store.exportSnapshot().getOrThrow()
        store.linkPlan("plan", null).getOrThrow()
        assertTrue(store.mergeImport(snapshot, emptySet()).isFailure)
        assertNull(store.linkedRouteId("plan").getOrThrow())
        store.mergeImport(snapshot, setOf("plan")).getOrThrow()
        assertEquals("one", store.linkedRouteId("plan").getOrThrow())
    }

    @Test fun danglingRouteBlocksImport() {
        val snapshot = store.exportSnapshot().getOrThrow()
        snapshot.getJSONObject("planLinks").put("plan", "missing")
        assertEquals(listOf("plan"), store.previewImport(snapshot).getOrThrow().danglingPlanIds)
        assertTrue(store.mergeImport(snapshot, setOf("plan")).isFailure)
    }

    @Test fun stringVersionIsRejected() {
        val snapshot = JSONObject(store.exportSnapshot().getOrThrow().toString()).put("schemaVersion", "1")
        assertTrue(store.previewImport(snapshot).isFailure)
    }
}
