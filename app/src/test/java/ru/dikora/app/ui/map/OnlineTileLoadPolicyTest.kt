package ru.dikora.app.ui.map

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class OnlineTileLoadPolicyTest {
    private val tiles = (0..5).map { OnlineTileCoordinates(3, it, 1) }

    @Test fun missingTileDoesNotBlockHealthyNeighbors() = runBlocking {
        val attempted = mutableListOf<Int>()
        val report = loadVisibleTiles(tiles) {
            attempted += it.x
            if (it.x == 1) throw OnlineTileMissingException("missing")
        }
        assertEquals((0..5).toList(), attempted)
        assertEquals(VisibleTileLoadReport(5, 1), report)
    }

    @Test fun throttlingStopsFurtherRequestsImmediately() = runBlocking {
        val attempted = mutableListOf<Int>()
        val report = loadVisibleTiles(tiles) {
            attempted += it.x
            if (it.x == 1) throw OnlineTileRequestPausedException("paused")
        }
        assertEquals(listOf(0, 1), attempted)
        assertEquals(VisibleTileLoadReport(1, 1), report)
    }

    @Test fun repeatedBadTilesStopBatch() = runBlocking {
        var attempts = 0
        val report = loadVisibleTiles(tiles) {
            attempts++
            throw IllegalArgumentException("bad tile")
        }
        assertEquals(3, attempts)
        assertEquals(VisibleTileLoadReport(0, 3), report)
    }

    @Test fun cancellationPropagates() = runBlocking {
        val failure = runCatching { loadVisibleTiles(tiles) { throw CancellationException("cancel") } }.exceptionOrNull()
        assertTrue(failure is CancellationException)
    }

    @Test fun retryDelayRespectsServerAndSafeMinimum() {
        assertEquals(60_000L, onlineTileRetryDelayMillis(429, 1, -1, 1000))
        assertEquals(120_000L, onlineTileRetryDelayMillis(429, 120, -1, 1000))
        assertEquals(180_000L, onlineTileRetryDelayMillis(503, null, 181_000, 1000))
        assertEquals(300_000L, onlineTileRetryDelayMillis(403, null, -1, 1000))
    }
}
