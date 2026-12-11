package ru.dikora.app.ui.map

import org.junit.Assert.*
import org.junit.Test

class OnlineMapGeometryTest {
    @Test fun originAtZoomOne() {
        assertEquals(OnlineTileCoordinates(1, 1, 1), OnlineTileCoordinates.fromLocation(0.0, 0.0, 1))
    }

    @Test fun longitudeWraps() {
        assertEquals(OnlineTileCoordinates.fromLocation(0.0, -180.0, 8),
            OnlineTileCoordinates.fromLocation(0.0, 180.0, 8))
    }

    @Test fun polesStayWithinTileBounds() {
        assertEquals(0, OnlineTileCoordinates.fromLocation(90.0, 0.0, 8).y)
        assertEquals(255, OnlineTileCoordinates.fromLocation(-90.0, 0.0, 8).y)
    }

    @Test fun projectionRoundTrip() {
        val point = OnlineMapProjection.project(59.437, 24.7536, 14)
        val result = OnlineMapProjection.unproject(point, 14)
        assertEquals(59.437, result.latitude, 1e-8)
        assertEquals(24.7536, result.longitude, 1e-8)
    }

    @Test fun relativePositionCrossesDateLine() {
        val a = OnlineMapProjection.project(0.0, 179.9, 8)
        val b = OnlineMapProjection.project(0.0, -179.9, 8)
        assertTrue(kotlin.math.abs(OnlineMapProjection.relative(b, a, 8).x) < 40.0)
    }

    @Test fun visibleTilesWrapAtWorldEdge() {
        val tiles = visibleOnlineTiles(OnlineMapProjection.Pixel(0.0, 256.0), 1, 256, 256)
        assertEquals(4, tiles.size)
        assertEquals(setOf(0, 1), tiles.map { it.tile.x }.toSet())
    }

    @Test fun visibleTilesDoNotCrossPolarBoundary() {
        val tiles = visibleOnlineTiles(OnlineMapProjection.Pixel(256.0, 0.0), 1, 256, 256)
        assertTrue(tiles.isNotEmpty())
        assertTrue(tiles.all { it.tile.y == 0 })
    }

    @Test fun emptyViewportRequestsNothing() {
        assertTrue(visibleOnlineTiles(OnlineMapProjection.Pixel(0.0, 0.0), 1, 0, 256).isEmpty())
    }

    @Test fun wrappedCopiesUseNearestDistanceWithoutDuplicateRequests() {
        val a = OnlineTileCoordinates(2, 0, 0)
        val b = OnlineTileCoordinates(2, 1, 0)
        val selected = selectVisibleOnlineTiles(listOf(
            VisibleOnlineTile(a, -1024.0, 0.0),
            VisibleOnlineTile(b, 256.0, 0.0),
            VisibleOnlineTile(a, 0.0, 0.0)
        ), 256, 256)
        assertEquals(listOf(a, b), selected.keys)
        assertFalse(selected.limited)
    }

    @Test fun visibleSelectionCapsUniqueRequestsAndSignalsLimit() {
        val tiles = visibleOnlineTiles(OnlineMapProjection.Pixel(4096.0, 4096.0), 6, 4096, 4096)
        val selected = selectVisibleOnlineTiles(tiles, 4096, 4096)
        assertEquals(MAX_VISIBLE_ONLINE_TILES, selected.keys.size)
        assertEquals(selected.keys.size, selected.keys.distinct().size)
        assertTrue(selected.limited)
    }

    @Test fun equalDistancesHaveStableOrder() {
        val a = VisibleOnlineTile(OnlineTileCoordinates(2, 0, 0), 0.0, 0.0)
        val b = VisibleOnlineTile(OnlineTileCoordinates(2, 1, 0), 256.0, 0.0)
        val first = selectVisibleOnlineTiles(listOf(a, b), 512, 256, 1)
        assertEquals(first, selectVisibleOnlineTiles(listOf(b, a), 512, 256, 1))
        assertEquals(listOf(a.tile), first.keys)
        assertTrue(first.limited)
    }

    @Test fun emptyViewportDoesNotSelectTiles() {
        assertEquals(VisibleTileSelection(emptyList(), false),
            selectVisibleOnlineTiles(emptyList(), 0, 256))
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidCoordinatesRejected() {
        OnlineTileCoordinates.fromLocation(Double.NaN, 0.0, 8)
    }
}
