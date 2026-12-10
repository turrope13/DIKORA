package ru.dikora.app.data.map

import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.ui.map.PlaceOverlayProvider
import org.junit.Assert.*
import org.junit.Test

class SharedGeodesyTest {
    @Test fun overlayMatchesDomainAcrossDatelineAndPoles() {
        val pairs = listOf(
            PlaceCoordinates(0.0, 179.9) to PlaceCoordinates(0.0, -179.9),
            PlaceCoordinates(90.0, 0.0) to PlaceCoordinates(-90.0, 0.0),
            PlaceCoordinates(59.0, 24.0) to PlaceCoordinates(60.0, 25.0)
        )
        pairs.forEach { (a,b) ->
            assertEquals(OfflineGeodesy.leg(a,b)!!.meters, PlaceOverlayProvider.distanceMeters(a,b), 0.0)
        }
    }

    @Test fun invalidCoordinatesPreserveOverlayContract() {
        assertTrue(PlaceOverlayProvider.distanceMeters(PlaceCoordinates(Double.NaN, 0.0), PlaceCoordinates(0.0, 0.0)).isNaN())
    }
}
