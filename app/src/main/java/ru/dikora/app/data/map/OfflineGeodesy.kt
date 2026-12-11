package ru.dikora.app.data.map

import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.CoordinateValidator
import kotlin.math.*

data class DirectLeg(val meters: Double, val bearingDegrees: Double?)

object OfflineGeodesy {
    private fun valid(p: PlaceCoordinates) = CoordinateValidator.isValid(p.latitude, p.longitude)

    fun leg(from: PlaceCoordinates, to: PlaceCoordinates): DirectLeg? {
        if (!valid(from) || !valid(to)) return null
        val a = Math.toRadians(from.latitude)
        val b = Math.toRadians(to.latitude)
        // Equal points at either pole have no distinct longitude or bearing.
        if (from.latitude == to.latitude && abs(from.latitude) == 90.0) return DirectLeg(0.0, null)
        val delta = to.longitude - from.longitude
        val wrapped = when {
            delta > 180.0 -> delta - 360.0
            delta < -180.0 -> delta + 360.0
            else -> delta
        }
        val d = Math.toRadians(wrapped)
        val h = sin((b-a)/2).pow(2) + cos(a)*cos(b)*sin(d/2).pow(2)
        val angle = 2 * asin(sqrt(h.coerceIn(0.0, 1.0)))
        val y = sin(d)*cos(b)
        val x = cos(a)*sin(b)-sin(a)*cos(b)*cos(d)
        val bearing = if (angle < 1e-10 || PI-angle < 1e-7 || abs(from.latitude) == 90.0) null
            else (Math.toDegrees(atan2(y,x))+360.0)%360.0
        return DirectLeg(angle*6_371_008.8, bearing)
    }

    fun waypointDistance(points: List<PlaceCoordinates>): Double? {
        val iterator = points.iterator()
        if (!iterator.hasNext()) return null
        var previous = iterator.next()
        if (!iterator.hasNext()) return null
        var meters = 0.0
        while (iterator.hasNext()) {
            val next = iterator.next()
            meters += leg(previous, next)?.meters ?: return null
            previous = next
        }
        return meters
    }

    fun cardinalDirection(degrees: Double): String? {
        if (!degrees.isFinite() || degrees !in 0.0..360.0) return null
        return listOf("С","СВ","В","ЮВ","Ю","ЮЗ","З","СЗ")[((degrees+22.5)/45).toInt()%8]
    }
}
