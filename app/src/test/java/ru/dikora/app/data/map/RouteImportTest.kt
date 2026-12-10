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

    @Test fun linkedRouteCannotBeDeletedUntilExplicitlyUnlinked() {
        store.save(route("one")).getOrThrow()
        store.linkPlan("plan-a", "one").getOrThrow()
        store.linkPlan("plan-b", "one").getOrThrow()
        assertTrue(store.delete("one").isFailure)
        assertEquals("one", store.linkedRouteId("plan-a").getOrThrow())
        store.linkPlan("plan-a", null).getOrThrow()
        assertTrue(store.delete("one").isFailure)
        val snapshot = store.loadForPlan("plan-b").getOrThrow()
        assertEquals(listOf(route("one")), snapshot.routes)
        assertEquals("one", snapshot.linkedRouteId)
        store.linkPlan("plan-b", null).getOrThrow()
        store.delete("one").getOrThrow()
        assertTrue(store.load().getOrThrow().isEmpty())
    }

    @Test fun stalePlanLinkChangeDoesNotOverwriteAnotherSelection() {
        store.save(route("one")).getOrThrow()
        store.save(route("two")).getOrThrow()
        store.linkPlan("plan", "one").getOrThrow()
        val snapshot = store.loadForPlan("plan").getOrThrow()
        store.linkPlan("plan", "two").getOrThrow()
        assertTrue(store.changePlanLink("plan", snapshot.linkedRouteId, null).isFailure)
        assertEquals("two", store.linkedRouteId("plan").getOrThrow())
    }

    @Test fun stringVersionIsRejected() {
        val snapshot = JSONObject(store.exportSnapshot().getOrThrow().toString()).put("schemaVersion", "1")
        assertTrue(store.previewImport(snapshot).isFailure)
    }
}
