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
    @Test fun ambiguousRoutesAreExcluded() {
        val route = SavedRoute("r","R",stops)
        assertEquals(0,personalRouteStatistics(listOf(route,route)).routes)
    }
}
