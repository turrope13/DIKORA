package ru.dikora.app.ui.map

import kotlin.math.*

internal object OnlineMapProjection {
    data class Pixel(val x: Double, val y: Double)
    data class Location(val latitude: Double, val longitude: Double)

    fun worldSize(zoom: Int): Double = 256.0 * (1 shl zoom.coerceIn(0, 19))

    fun project(latitude: Double, longitude: Double, zoom: Int): Pixel {
        require(latitude.isFinite() && longitude.isFinite())
        val size = worldSize(zoom)
        val lon = ((longitude % 360.0 + 540.0) % 360.0) - 180.0
        val lat = Math.toRadians(latitude.coerceIn(-85.05112878, 85.05112878))
        return Pixel((lon + 180.0) / 360.0 * size,
            ((1.0 - asinh(tan(lat)) / PI) / 2.0 * size).coerceIn(0.0, size))
    }

    fun unproject(pixel: Pixel, zoom: Int): Location {
        require(pixel.x.isFinite() && pixel.y.isFinite())
        val size = worldSize(zoom)
        val x = ((pixel.x % size) + size) % size
        val y = pixel.y.coerceIn(0.0, size)
        return Location(Math.toDegrees(atan(sinh(PI * (1.0 - 2.0 * y / size)))),
            x / size * 360.0 - 180.0)
    }

    fun relative(point: Pixel, center: Pixel, zoom: Int): Pixel {
        val size = worldSize(zoom)
        val dx = ((point.x - center.x + size / 2) % size + size) % size - size / 2
        return Pixel(dx, point.y - center.y)
    }
}
