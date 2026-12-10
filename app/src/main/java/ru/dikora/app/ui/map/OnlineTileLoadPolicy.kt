package ru.dikora.app.ui.map

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.IOException

internal class OnlineTileMissingException(message: String) : IOException(message)
internal class OnlineTileRequestPausedException(message: String) : IOException(message)
internal data class VisibleTileLoadReport(val loaded: Int, val failed: Int)

/** Sequential visible-only loading. Individual invalid/missing tiles do not hide healthy neighbors.
 * Transport failures and server throttling stop the batch; no aggressive retry or prefetch.
 */
internal suspend fun loadVisibleTiles(
    tiles: List<OnlineTileCoordinates>,
    load: suspend (OnlineTileCoordinates) -> Unit
): VisibleTileLoadReport {
    var loaded = 0
    var failed = 0
    var consecutiveFailures = 0
    for (tile in tiles.distinct().take(96)) {
        currentCoroutineContext().ensureActive()
        try {
            load(tile)
            loaded++
            consecutiveFailures = 0
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: OnlineTileMissingException) {
            failed++
            if (++consecutiveFailures >= 3) break
        } catch (_: IllegalArgumentException) {
            failed++
            if (++consecutiveFailures >= 3) break
        } catch (_: Exception) {
            failed++
            break
        }
    }
    return VisibleTileLoadReport(loaded, failed)
}

internal fun onlineTileRetryDelayMillis(status: Int, seconds: Long?, dateMillis: Long, nowMillis: Long): Long {
    val minimum = if (status == 403) 300_000L else 60_000L
    val relative = seconds?.takeIf { it >= 0 }?.coerceAtMost(Long.MAX_VALUE / 1000)?.times(1000) ?: 0L
    val absolute = if (dateMillis > nowMillis && nowMillis >= 0) dateMillis - nowMillis else 0L
    return maxOf(minimum, relative, absolute)
}
