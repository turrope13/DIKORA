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
