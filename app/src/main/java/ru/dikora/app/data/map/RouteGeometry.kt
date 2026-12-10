package ru.dikora.app.data.map

import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.CoordinateValidator

data class RouteStop(val id: String, val title: String, val coordinates: PlaceCoordinates?)
data class RouteSegment(val fromId: String, val toId: String, val geometry: DirectLeg?)
data class RouteGeometry(val segments: List<RouteSegment>, val invalidStopIds: List<String>) {
    val knownMeters: Double get() = segments.sumOf { it.geometry?.meters ?: 0.0 }
    val completeMeters: Double? get() = knownMeters.takeIf {
        segments.isNotEmpty() && invalidStopIds.isEmpty() && segments.all { it.geometry != null }
    }
}

fun calculateRouteGeometry(stops: List<RouteStop>, returnToStart: Boolean = false): RouteGeometry {
    val duplicateIds = stops.groupingBy { it.id }.eachCount().filterValues { it > 1 }.keys
    val invalid = stops.filter { stop ->
        stop.id.isBlank() || stop.id in duplicateIds ||
            stop.coordinates?.let { CoordinateValidator.isValid(it.latitude, it.longitude) } != true
    }.map { it.id }.distinct()
    val invalidIds = invalid.toHashSet()
    val ordered = if (returnToStart && stops.size > 1) stops + stops.first() else stops
    val segments = ordered.zipWithNext().map { (from, to) ->
        val a = from.coordinates
        val b = to.coordinates
        RouteSegment(from.id, to.id, if (from.id in invalidIds || to.id in invalidIds || a == null || b == null) null
            else OfflineGeodesy.leg(a, b))
    }
    return RouteGeometry(segments, invalid)
}
