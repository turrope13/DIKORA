package ru.dikora.app.data.map

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.PlaceCoordinates

class PersonalRouteStatisticsTest {
    private val stops = listOf(RouteStop("a","A",PlaceCoordinates(0.0,0.0)),RouteStop("b","B",PlaceCoordinates(0.0,1.0)))
    @Test fun emptyLibraryHasNoMilestones() {
        assertTrue(personalRouteStatistics(emptyList()).milestones.isEmpty())
    }
    @Test fun completeLoopUnlocksThreeMilestones() {
        val stats = personalRouteStatistics(listOf(SavedRoute("r","R",stops,true)))
        assertEquals(3,stats.milestones.size)
        assertEquals(222390.0,stats.plannedDirectMeters,2.0)
    }
    @Test fun statisticsSeparateIncompleteAndInvalidRoutes() {
        val complete = SavedRoute("r","R",stops)
        val incomplete = SavedRoute("i","I",stops.take(1))
        val invalid = SavedRoute("","Invalid",stops)
        val duplicate = SavedRoute("d","D",stops)
        val stats = personalRouteStatistics(listOf(complete,incomplete,invalid,duplicate,duplicate))
        assertEquals(2,stats.routes)
        assertEquals(1,stats.completeRoutes)
        assertEquals(1,stats.incompleteRoutes)
        assertEquals(3,stats.excludedRouteCount)
    }
    @Test fun ambiguousRoutesAreExcluded() {
        val route = SavedRoute("r","R",stops)
        assertEquals(0,personalRouteStatistics(listOf(route,route)).routes)
    }
}
