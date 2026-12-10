package ru.dikora.app.data.backup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.*
import ru.dikora.app.data.map.*
import ru.dikora.app.data.planner.*
import ru.dikora.app.data.gear.GearFavoriteStore
import ru.dikora.app.data.journal.JournalFavoriteStore

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RestoreAuxiliaryBarrierTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test fun placeAndVisitWritesRejectWithoutChangingState() {
        val places = LocalStore(context)
        val visits = PlaceVisitStore(context)
        val before = places.loadPlaces()
        val links = visits.load()
        requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
            assertTrue(places.updatePlaces { throw AssertionError("transform") } is PlaceUpdateResult.Rejected)
            assertTrue(visits.prepareChange("outing", null, 1, "place") is PlaceVisitMutationResult.Failure)
            assertTrue(visits.removeOuting("outing") is PlaceVisitMutationResult.Failure)
            assertEquals(before, places.loadPlaces())
            assertEquals(links, visits.load())
        }
    }

    @Test fun routeAndPlanLinksRejectEvenValidMutations() {
        val routes = RouteStore(context)
        val trips = PlannerTripLinksStore(context)
        val prep = PlannerGearPreparationStore(context)
        val before = routes.load().getOrThrow()
        requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
            assertTrue(routes.delete("route").isFailure)
            assertTrue(routes.linkPlan("plan", null).isFailure)
            assertTrue(trips.setLinked("plan", PlannerTripLinkType.KNOWLEDGE_ARTICLE, "article", true) is PlannerTripLinksWriteResult.Failure)
            assertTrue(prep.setState("plan", "gear", PlannerGearPreparationState(isChecked = true)).isFailure)
            assertEquals(before, routes.load().getOrThrow())
        }
        assertTrue(routes.linkPlan("plan", null).isSuccess)
    }

    @Test fun allThreeFavoriteStoresRejectAndResume() {
        val gear = GearFavoriteStore(context)
        val journal = JournalFavoriteStore(context)
        val planner = PlannerFavoriteStore(context)
        requireNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
            assertTrue(gear.setFavorite("gear", true).isFailure)
            assertTrue(journal.setFavorite("outing", true).isFailure)
            assertTrue(planner.setFavorite("plan", true).isFailure)
        }
        assertTrue(gear.setFavorite("gear", true).isSuccess)
        assertTrue(journal.setFavorite("outing", true).isSuccess)
        assertTrue(planner.setFavorite("plan", true).isSuccess)
    }
}
