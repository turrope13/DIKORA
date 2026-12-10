package ru.dikora.app.ui.map

import kotlin.math.*

internal data class OnlineTileCoordinates(val zoom: Int, val x: Int, val y: Int) {
    init {
        require(zoom in 0..19)
        require(x in 0 until (1 shl zoom))
        require(y in 0 until (1 shl zoom))
    }

    companion object {
        fun fromLocation(latitude: Double, longitude: Double, zoom: Int): OnlineTileCoordinates {
            require(latitude.isFinite() && longitude.isFinite())
            val z = zoom.coerceIn(0, 19)
            val n = 1 shl z
            val lon = ((longitude % 360.0 + 540.0) % 360.0) - 180.0
            val lat = Math.toRadians(latitude.coerceIn(-85.05112878, 85.05112878))
            val x = floor((lon + 180.0) / 360.0 * n).toInt().coerceIn(0, n - 1)
            val y = floor((1.0 - asinh(tan(lat)) / PI) / 2.0 * n).toInt().coerceIn(0, n - 1)
            return OnlineTileCoordinates(z, x, y)
        }
    }
}
