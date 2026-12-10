package ru.dikora.app.data.map

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.PlaceCoordinates

class RouteLegDetailsTest {
    private val a = RouteStop("a", "Старт", PlaceCoordinates(0.0, 0.0))
    private val b = RouteStop("b", "Восток", PlaceCoordinates(0.0, 1.0))
    private val c = RouteStop("c", "Север", PlaceCoordinates(1.0, 1.0))
    private val route = SavedRoute("route", "Маршрут", listOf(a, b, c))

    @Test fun detailsContainDistanceAndTrueBearing() {
        val summary = routeLegSummary(route)
        assertEquals(2, summary.legs.size)
        assertEquals("Старт", summary.legs.first().fromTitle)
        assertEquals(90.0, summary.legs.first().direct!!.bearingDegrees!!, 0.01)
        assertEquals(0, summary.unknownLegCount)
        assertNotNull(summary.completeMeters)
    }

    @Test fun missingPointDoesNotCreateShortcut() {
        val summary = routeLegSummary(route.copy(stops = listOf(a, b.copy(coordinates = null), c)))
        assertEquals(2, summary.unknownLegCount)
        assertNull(summary.completeMeters)
        assertEquals(0.0, summary.knownMeters, 0.0)
    }

    @Test fun loopIncludesReturnAndKeepsStartWhenReversed() {
        val loop = route.copy(returnToStart = true)
        val reversed = reverseRoute(loop)
        assertEquals(listOf(a, c, b), reversed.stops)
        assertEquals(3, routeLegSummary(reversed).legs.size)
        assertEquals("Старт", routeLegSummary(reversed).legs.last().toTitle)
        assertEquals(loop.geometry().completeMeters!!, reversed.geometry().completeMeters!!, 0.01)
    }

    @Test fun openReversePreservesIdentityAndSwapsEndpoints() {
        val reversed = reverseRoute(route)
        assertEquals(route.id, reversed.id)
        assertEquals(listOf(c, b, a), reversed.stops)
        assertEquals(route, reverseRoute(reversed))
    }
}
