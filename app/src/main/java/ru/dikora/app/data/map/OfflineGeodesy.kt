package ru.dikora.app.data.map

import ru.dikora.app.data.PlaceCoordinates
import kotlin.math.*

data class DirectLeg(val meters: Double, val bearingDegrees: Double?)

object OfflineGeodesy {
    private fun valid(p: PlaceCoordinates) = p.latitude.isFinite() && p.longitude.isFinite() &&
        p.latitude in -90.0..90.0 && p.longitude in -180.0..180.0

    fun leg(from: PlaceCoordinates, to: PlaceCoordinates): DirectLeg? {
        if (!valid(from) || !valid(to)) return null
        val a = Math.toRadians(from.latitude)
        val b = Math.toRadians(to.latitude)
        val d = Math.toRadians(((to.longitude - from.longitude + 540.0) % 360.0) - 180.0)
        val h = sin((b-a)/2).pow(2) + cos(a)*cos(b)*sin(d/2).pow(2)
        val angle = 2 * asin(sqrt(h.coerceIn(0.0, 1.0)))
        val y = sin(d)*cos(b)
        val x = cos(a)*sin(b)-sin(a)*cos(b)*cos(d)
        val bearing = if (angle < 1e-10 || PI-angle < 1e-7 || abs(from.latitude) == 90.0) null
            else (Math.toDegrees(atan2(y,x))+360.0)%360.0
        return DirectLeg(angle*6_371_008.8, bearing)
    }

    fun waypointDistance(points: List<PlaceCoordinates>): Double? {
        if (points.size < 2 || points.any { !valid(it) }) return null
        return points.zipWithNext().sumOf { (a,b) -> leg(a,b)!!.meters }
    }

    fun cardinalDirection(degrees: Double): String? {
        if (!degrees.isFinite() || degrees !in 0.0..360.0) return null
        return listOf("С","СВ","В","ЮВ","Ю","ЮЗ","З","СЗ")[((degrees+22.5)/45).toInt()%8]
    }
}
