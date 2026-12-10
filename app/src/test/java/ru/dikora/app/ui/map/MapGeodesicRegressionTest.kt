package ru.dikora.app.ui.map

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.PlaceCategory
import ru.dikora.app.data.PlaceCoordinates
import kotlin.math.abs

class MapGeodesicRegressionTest {
    @Test
    fun antipodalDistanceIsFinite() {
        val distance = PlaceOverlayProvider.distanceMeters(
            PlaceCoordinates(48.123, 12.456), PlaceCoordinates(-48.123, -167.544))
        // IUGG mean Earth radius used by the shared OfflineGeodesy engine.
        assertEquals(Math.PI * 6_371_008.8, distance, 1.0)
    }

    @Test
    fun invalidCoordinatesHaveNoDistance() {
        assertTrue(PlaceOverlayProvider.distanceMeters(
            PlaceCoordinates(91.0, 0.0), PlaceCoordinates(0.0, 0.0)).isNaN())
    }

    @Test
    fun pointsAcrossAntimeridianClusterNearDateline() {
        val points = listOf(
            MapPlacePoint("a", "A", PlaceCoordinates(60.0, 179.9999), PlaceCategory.OTHER, false),
            MapPlacePoint("b", "B", PlaceCoordinates(60.0, -179.9999), PlaceCategory.OTHER, false)
        )
        val cluster = PlaceOverlayProvider.clusterPoints(points).single()
        assertEquals(2, cluster.points.size)
        assertEquals(180.0, abs(cluster.center.longitude), 0.00001)
    }

    @Test
    fun distanceAcrossAntimeridianUsesShortArc() {
        val distance = PlaceOverlayProvider.distanceMeters(
            PlaceCoordinates(0.0, 179.9), PlaceCoordinates(0.0, -179.9))
        assertEquals(22239.0, distance, 2.0)
    }
    @Test
    fun invalidPointsDoNotProduceClusters() {
        val points = listOf(
            MapPlacePoint("a", "A", PlaceCoordinates(Double.NaN, 0.0), PlaceCategory.OTHER, false),
            MapPlacePoint("b", "B", PlaceCoordinates(60.0, 181.0), PlaceCategory.OTHER, false),
            MapPlacePoint("c", "C", PlaceCoordinates(60.0, 24.0), PlaceCategory.OTHER, false)
        )
        assertEquals("c", PlaceOverlayProvider.clusterPoints(points).single().id)
        assertTrue(PlaceOverlayProvider.clusterPoints(points.take(2)).isEmpty())
    }

    @Test
    fun equivalentDatelineCoordinatesHaveZeroDistance() {
        assertEquals(0.0, PlaceOverlayProvider.distanceMeters(
            PlaceCoordinates(60.0, 180.0), PlaceCoordinates(60.0, -180.0)), 0.0)
    }
}
