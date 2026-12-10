package ru.dikora.app.ui.map

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.dikora.app.data.PlaceCategory
import ru.dikora.app.data.PlaceCoordinates
import kotlin.random.Random
import kotlin.math.abs

class SpatialIndexTest {
    private fun point(i: Int, lat: Double, lon: Double) =
        MapPlacePoint(i.toString(), "Point $i", PlaceCoordinates(lat, lon), PlaceCategory.OTHER, false)

    private fun reference(points: List<MapPlacePoint>, threshold: Double): List<List<String>> {
        val remaining = points.toMutableList()
        return buildList {
            while (remaining.isNotEmpty()) {
                val leader = remaining.removeAt(0)
                val matches = remaining.filter {
                    val delta = it.coordinates.longitude - leader.coordinates.longitude
                    abs(it.coordinates.latitude - leader.coordinates.latitude) <= threshold &&
                        abs(((delta + 180.0) % 360.0 + 360.0) % 360.0 - 180.0) <= threshold
                }
                add((listOf(leader) + matches).map { it.placeId })
                remaining.removeAll(matches.toSet())
            }
        }
    }

    @Test fun randomizedClustersMatchReferenceOrder() {
        val random = Random(42)
        val points = List(600) { i -> point(i, random.nextDouble(-5.0, 5.0), random.nextDouble(-180.0, 180.0)) }
        for (threshold in listOf(0.0, 0.0004, 0.5, 5.0, 180.0)) {
            assertEquals(reference(points, threshold), PlaceOverlayProvider.clusterPoints(points, threshold).map { c -> c.points.map { it.placeId } })
        }
    }

    @Test fun preservesGreedyOrderAcrossDateline() {
        val points = listOf(point(0, 60.0, 179.99), point(1, 60.01, -179.99), point(2, 59.99, 179.98), point(3, 60.0, 0.0))
        assertEquals(reference(points, 0.03), PlaceOverlayProvider.clusterPoints(points, 0.03).map { c -> c.points.map { it.placeId } })
    }

    @Test fun zeroThresholdGroupsIdenticalPoints() {
        val points = listOf(point(0, 0.0, 0.0), point(1, 1.0, 1.0), point(2, 0.0, 0.0))
        assertEquals(reference(points, 0.0), PlaceOverlayProvider.clusterPoints(points, 0.0).map { c -> c.points.map { it.placeId } })
    }
}
