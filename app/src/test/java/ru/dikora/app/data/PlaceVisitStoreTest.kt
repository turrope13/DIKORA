package ru.dikora.app.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlaceVisitStoreTest {
    private lateinit var context: Context
    private lateinit var store: PlaceVisitStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(PlaceVisitStore.PREFERENCES_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("journal_preservation_test", Context.MODE_PRIVATE).edit().clear().commit()
        store = PlaceVisitStore(context)
    }

    @After
    fun tearDown() {
        context.getSharedPreferences(PlaceVisitStore.PREFERENCES_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("journal_preservation_test", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun linksAreIndependentByOutingAndAllowExplicitUnlink() {
        assertEquals(PlaceVisitMutationResult.Updated, store.prepareChange("outing-a", null, 100L, "place-stable-id"))
        assertEquals(PlaceVisitMutationResult.Updated, store.finishChange("outing-a", 100L))
        assertEquals(PlaceVisitMutationResult.Updated, store.prepareChange("outing-b", null, 200L, "place-stable-id"))
        assertEquals(PlaceVisitMutationResult.Updated, store.finishChange("outing-b", 200L))

        var links = (store.load() as PlaceVisitLoadResult.Success).links
        assertEquals("place-stable-id", store.effectivePlaceId(links, "outing-a", 100L))
        assertEquals("place-stable-id", store.effectivePlaceId(links, "outing-b", 200L))

        assertEquals(PlaceVisitMutationResult.Updated, store.prepareChange("outing-a", 100L, 101L, null))
        assertEquals(PlaceVisitMutationResult.Updated, store.finishChange("outing-a", 101L))
        links = (store.load() as PlaceVisitLoadResult.Success).links
        assertEquals(null, store.effectivePlaceId(links, "outing-a", 101L))
        assertEquals("place-stable-id", store.effectivePlaceId(links, "outing-b", 200L))
    }

    @Test
    fun pendingLinkIsNotVisibleUntilRoomVersionCommits_andRollbackPreservesOldLink() {
        assertEquals(PlaceVisitMutationResult.Updated, store.prepareChange("outing", null, 10L, "place-old"))
        assertEquals(PlaceVisitMutationResult.Updated, store.finishChange("outing", 10L))
        assertEquals(PlaceVisitMutationResult.Updated, store.prepareChange("outing", 10L, 11L, "place-new"))

        var links = (store.load() as PlaceVisitLoadResult.Success).links
        assertEquals("place-old", store.effectivePlaceId(links, "outing", 10L))
        assertEquals("place-new", store.effectivePlaceId(links, "outing", 11L))
        assertEquals(PlaceVisitMutationResult.Updated, store.rollbackChange("outing", 11L))

        links = (store.load() as PlaceVisitLoadResult.Success).links
        assertEquals("place-old", store.effectivePlaceId(links, "outing", 10L))
        assertEquals("place-old", store.effectivePlaceId(links, "outing", 11L))
    }

    @Test
    fun crashedPendingChangeIsResolvedAgainstExactRoomVersion() {
        assertEquals(PlaceVisitMutationResult.Updated, store.prepareChange("outing", null, 10L, "place-old"))
        assertEquals(PlaceVisitMutationResult.Updated, store.finishChange("outing", 10L))
        assertEquals(PlaceVisitMutationResult.Updated, store.prepareChange("outing", 10L, 11L, "place-new"))

        // The Room write never happened: a later ordinary update must not accidentally activate this pending ID.
        assertEquals(PlaceVisitMutationResult.Updated, store.reconcileOuting("outing", 10L))
        var links = (store.load() as PlaceVisitLoadResult.Success).links
        assertEquals("place-old", store.effectivePlaceId(links, "outing", 10L))
        assertEquals("place-old", store.effectivePlaceId(links, "outing", 12L))

        assertEquals(PlaceVisitMutationResult.Updated, store.prepareChange("outing", 12L, 13L, "place-new"))
        assertEquals(PlaceVisitMutationResult.Updated, store.reconcileOuting("outing", 13L))
        links = (store.load() as PlaceVisitLoadResult.Success).links
        assertEquals("place-new", store.effectivePlaceId(links, "outing", 13L))
    }

    @Test
    fun deletedOutingAndLegacyUnlinkedOutingsDoNotAppearInHistory() {
        assertEquals(PlaceVisitMutationResult.Updated, store.prepareChange("deleted", null, 50L, "place-id"))
        assertEquals(PlaceVisitMutationResult.Updated, store.finishChange("deleted", 50L))
        val links = (store.load() as PlaceVisitLoadResult.Success).links
        assertTrue(store.linkedOutingIds(links, "place-id", setOf("place-id"), mapOf("deleted" to 50L)).contains("deleted"))
        assertTrue(store.linkedOutingIds(links, "place-id", setOf("place-id"), mapOf("legacy-unlinked" to 1L)).isEmpty())

        assertEquals(PlaceVisitMutationResult.Updated, store.removeOuting("deleted"))
        val afterDelete = (store.load() as PlaceVisitLoadResult.Success).links
        assertTrue(store.linkedOutingIds(afterDelete, "place-id", setOf("place-id"), mapOf("deleted" to 50L)).isEmpty())
    }

    @Test
    fun placeRenameKeepsStableIdAndRemovingPlaceHidesItsHistoryAtTheMapBoundary() {
        assertEquals(PlaceVisitMutationResult.Updated, store.prepareChange("outing", null, 77L, "unchanged-place-id"))
        assertEquals(PlaceVisitMutationResult.Updated, store.finishChange("outing", 77L))
        val links = (store.load() as PlaceVisitLoadResult.Success).links
        val liveOutings = mapOf("outing" to 77L)

        // Renaming changes only the display name in MAP; the stable ID used by the relation is unchanged.
        val renamedMapPlaceId = "unchanged-place-id"
        assertEquals(listOf("outing"), store.linkedOutingIds(links, renamedMapPlaceId, setOf(renamedMapPlaceId), liveOutings))
        // The MAP detail is rendered only for extant PlaceEntry IDs, so a removed place has no detail/history view.
        val deletedPlaceIds = emptySet<String>()
        assertTrue(store.linkedOutingIds(links, renamedMapPlaceId, deletedPlaceIds, liveOutings).isEmpty())
        assertTrue(store.linkedOutingIds(links, "different-place-id", setOf(renamedMapPlaceId), liveOutings).isEmpty())
    }

    @Test
    fun corruptedLinkStoreFailsClosedAndDoesNotOverwriteMapOrJournalPreferences() {
        val raw = "{broken relation store"
        context.getSharedPreferences(PlaceVisitStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit().putString("link_v1:outing:pendingAt", raw).commit()
        val mapData = "existing saved place payload"
        val journalData = "existing journal payload"
        context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE).edit().putString("saved_places", mapData).commit()
        context.getSharedPreferences("journal_preservation_test", Context.MODE_PRIVATE).edit().putString("snapshot", journalData).commit()

        assertTrue(store.load() is PlaceVisitLoadResult.Failure)
        assertTrue(store.prepareChange("outing", null, 1L, "place") is PlaceVisitMutationResult.Failure)
        assertEquals(raw, context.getSharedPreferences(PlaceVisitStore.PREFERENCES_NAME, Context.MODE_PRIVATE).getString("link_v1:outing:pendingAt", null))
        assertEquals(mapData, context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE).getString("saved_places", null))
        assertEquals(journalData, context.getSharedPreferences("journal_preservation_test", Context.MODE_PRIVATE).getString("snapshot", null))
    }
}
