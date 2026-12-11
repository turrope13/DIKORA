package ru.dikora.app.ui.map

import kotlin.math.floor
import kotlin.math.ceil

internal data class VisibleOnlineTile(
    val tile: OnlineTileCoordinates,
    val left: Double,
    val top: Double
)

internal fun visibleOnlineTiles(
    center: OnlineMapProjection.Pixel,
    zoom: Int,
    width: Int,
    height: Int
): List<VisibleOnlineTile> {
    require(center.x.isFinite() && center.y.isFinite())
    require(zoom in 0..19)
    if (width <= 0 || height <= 0) return emptyList()
    require(width <= 8192 && height <= 8192)
    val n = 1 shl zoom
    val left = center.x - width / 2.0
    val top = center.y - height / 2.0
    val firstX = floor(left / 256).toInt()
    val lastX = ceil((left + width) / 256).toInt() - 1
    val firstY = floor(top / 256).toInt().coerceAtLeast(0)
    val lastY = (ceil((top + height) / 256).toInt() - 1).coerceAtMost(n - 1)
    return buildList {
        for (y in firstY..lastY) {
            for (x in firstX..lastX) {
                add(VisibleOnlineTile(
                    OnlineTileCoordinates(zoom, Math.floorMod(x, n), y),
                    x * 256.0 - left,
                    y * 256.0 - top
                ))
            }
        }
    }
}

internal const val MAX_VISIBLE_ONLINE_TILES = 96

internal data class VisibleTileSelection(val keys: List<OnlineTileCoordinates>, val limited: Boolean)

/** Deduplicate wrapped tiles before ranking; retain the nearest displayed copy. */
internal fun selectVisibleOnlineTiles(
    tiles: List<VisibleOnlineTile>,
    width: Int,
    height: Int,
    limit: Int = MAX_VISIBLE_ONLINE_TILES
): VisibleTileSelection {
    require(limit in 1..MAX_VISIBLE_ONLINE_TILES)
    if (width <= 0 || height <= 0) return VisibleTileSelection(emptyList(), false)
    val distances = HashMap<OnlineTileCoordinates, Double>()
    for (visible in tiles) {
        val dx = visible.left + 128.0 - width / 2.0
        val dy = visible.top + 128.0 - height / 2.0
        val distance = dx * dx + dy * dy
        val previous = distances[visible.tile]
        if (previous == null || distance < previous) distances[visible.tile] = distance
    }
    val keys = distances.entries.sortedWith(
        compareBy<Map.Entry<OnlineTileCoordinates, Double>> { it.value }
            .thenBy { it.key.zoom }.thenBy { it.key.y }.thenBy { it.key.x }
    ).take(limit).map { it.key }
    return VisibleTileSelection(keys, distances.size > limit)
}
