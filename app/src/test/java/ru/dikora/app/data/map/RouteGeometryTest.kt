package ru.dikora.app.data.map

import ru.dikora.app.data.PlaceCoordinates
import org.junit.Assert.*
import org.junit.Test

class RouteGeometryTest {
    private val a = RouteStop("a", "Start", PlaceCoordinates(0.0,0.0))
    private val b = RouteStop("b", "Stop", PlaceCoordinates(0.0,1.0))
    @Test fun returnLegIsIncluded() {
        val route = calculateRouteGeometry(listOf(a,b), true)
        assertEquals(2, route.segments.size)
        assertEquals(222390.0, route.completeMeters!!, 2.0)
    }
    @Test fun missingStopDoesNotCreateShortcut() {
        val route = calculateRouteGeometry(listOf(a,RouteStop("x","Unknown",null),b))
        assertNull(route.completeMeters)
        assertEquals(0.0, route.knownMeters, 0.0)
        assertEquals(listOf("x"), route.invalidStopIds)
    }
    @Test fun duplicateIdentityIsAmbiguous() {
        assertNull(calculateRouteGeometry(listOf(a,b,a)).completeMeters)
    }
    @Test fun singleStopIsNotRoute() {
        assertNull(calculateRouteGeometry(listOf(a)).completeMeters)
    }
}
