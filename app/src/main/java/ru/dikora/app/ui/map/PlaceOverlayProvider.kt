package ru.dikora.app.ui.map

import ru.dikora.app.data.CoordinateValidator
import ru.dikora.app.data.PlaceCategory
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.PlaceEntry
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Represents a cluster of one or more points to be rendered on the map overlay. */
data class MapPlaceCluster(
    val id: String,
    val center: PlaceCoordinates,
    val points: List<MapPlacePoint>
) {
    val isCluster: Boolean get() = points.size > 1
}

/**
 * Architectural bridge between domain Place models and UI map renderer overlay elements.
 * Separates place business logic, styling, clustering, and distance calculation from the map engine.
 */
object PlaceOverlayProvider {

    /** Validates and converts persisted PlaceEntry models into immutable MapPlacePoint instances. */
    fun buildPlacePoints(places: List<PlaceEntry>): List<MapPlacePoint> =
        places.mapNotNull { place ->
            val lat = place.latitude ?: return@mapNotNull null
            val lon = place.longitude ?: return@mapNotNull null
            if (!lat.isFinite() || !lon.isFinite() || lat !in -90.0..90.0 || lon !in -180.0..180.0) {
                return@mapNotNull null
            }
            MapPlacePoint(
                placeId = place.id,
                title = place.name,
                coordinates = PlaceCoordinates(lat, lon),
                category = place.category,
                favorite = place.isFavorite
            )
        }

    /**
     * Groups nearby points into clusters to prevent visual marker cluttering.
     * Preserves stable place identifiers.
     */
    fun clusterPoints(
        points: List<MapPlacePoint>,
        thresholdDegrees: Double = 0.0004
    ): List<MapPlaceCluster> =
        ru.dikora.app.data.core.PerformanceMonitor.session.measure("Кластеризация карты") {
            clusterInternal(points, thresholdDegrees)
        }

    private fun clusterInternal(points: List<MapPlacePoint>, thresholdDegrees: Double): List<MapPlaceCluster> {
        require(thresholdDegrees.isFinite() && thresholdDegrees in 0.0..180.0)
        if (points.isEmpty()) return emptyList()
        val clusters = mutableListOf<MapPlaceCluster>()
        val valid = points.filter {
            CoordinateValidator.isValid(it.coordinates.latitude, it.coordinates.longitude)
        }
        val byLatitude = valid.indices.sortedBy { valid[it].coordinates.latitude }
        val assigned = BooleanArray(valid.size)
        fun lowerBound(latitude: Double): Int {
            var low = 0
            var high = byLatitude.size
            while (low < high) {
                val mid = low + (high - low) / 2
                if (valid[byLatitude[mid]].coordinates.latitude < latitude) low = mid + 1
                else high = mid
            }
            return low
        }

        for (leaderIndex in valid.indices) {
            if (assigned[leaderIndex]) continue
            assigned[leaderIndex] = true
            val leader = valid[leaderIndex]
            val grouped = mutableListOf(leader)
            val matches = mutableListOf<Int>()
            val latitude = leader.coordinates.latitude
            var cursor = lowerBound(Math.nextDown(latitude - thresholdDegrees))
            while (cursor < byLatitude.size) {
                val index = byLatitude[cursor++]
                val candidate = valid[index]
                if (candidate.coordinates.latitude > Math.nextUp(latitude + thresholdDegrees)) break
                if (assigned[index]) continue
                val dLat = Math.abs(candidate.coordinates.latitude - latitude)
                val dLon = Math.abs(wrappedLongitudeDelta(candidate.coordinates.longitude - leader.coordinates.longitude))
                if (dLat <= thresholdDegrees && dLon <= thresholdDegrees) {
                    assigned[index] = true
                    matches.add(index)
                }
            }
            matches.sort()
            matches.forEach { grouped.add(valid[it]) }
            val centerLat = grouped.sumOf { it.coordinates.latitude } / grouped.size
            val centerLon = wrappedLongitudeDelta(leader.coordinates.longitude + grouped.sumOf {
                wrappedLongitudeDelta(it.coordinates.longitude - leader.coordinates.longitude)
            } / grouped.size)
            val clusterId = if (grouped.size == 1) leader.placeId else "cluster-${leader.placeId}-${grouped.size}"
            clusters.add(MapPlaceCluster(clusterId, PlaceCoordinates(centerLat, centerLon), grouped))
        }
        return clusters
    }

    private fun wrappedLongitudeDelta(value: Double): Double =
        ((value + 180.0) % 360.0 + 360.0) % 360.0 - 180.0

    /** Returns RGB color integer for place category marker styling. */
    fun categoryColorRgb(category: PlaceCategory): Int = when (category) {
        PlaceCategory.FISHING -> android.graphics.Color.rgb(0, 119, 170)    // #0077AA Teal/Blue
        PlaceCategory.HUNTING -> android.graphics.Color.rgb(125, 82, 0)     // #7D5200 Amber-Brown
        PlaceCategory.UNIVERSAL -> android.graphics.Color.rgb(44, 112, 70)  // #2C7046 Forest Green
        PlaceCategory.CAMP -> android.graphics.Color.rgb(217, 119, 6)       // #D97706 Warm Amber
        PlaceCategory.PARKING -> android.graphics.Color.rgb(37, 99, 235)    // #2563EB Blue
        PlaceCategory.OTHER -> android.graphics.Color.rgb(74, 82, 91)       // #4A525B Neutral Slate
    }

    /** Returns short category symbol. */
    fun categoryGlyph(category: PlaceCategory): String = when (category) {
        PlaceCategory.FISHING -> "🎣"
        PlaceCategory.HUNTING -> "🎯"
        PlaceCategory.UNIVERSAL -> "✦"
        PlaceCategory.CAMP -> "⛺"
        PlaceCategory.PARKING -> "🅿"
        PlaceCategory.OTHER -> "📍"
    }

    /**
     * Pure Kotlin Haversine distance calculation in meters between two coordinates.
     * Works offline on all platforms without Android Location service dependency.
     */
    fun distanceMeters(from: PlaceCoordinates, to: PlaceCoordinates): Double {
        if (!CoordinateValidator.isValid(from.latitude, from.longitude) ||
            !CoordinateValidator.isValid(to.latitude, to.longitude)) return Double.NaN
        val r = 6371000.0 // Earth mean radius in meters
        val dLat = Math.toRadians(to.latitude - from.latitude)
        val dLon = Math.toRadians(wrappedLongitudeDelta(to.longitude - from.longitude))
        val lat1 = Math.toRadians(from.latitude)
        val lat2 = Math.toRadians(to.latitude)
        val a = sin(dLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
        val bounded = a.coerceIn(0.0, 1.0)
        val c = 2 * atan2(sqrt(bounded), sqrt(1 - bounded))
        return r * c
    }

    /** Formats distance into localized string (e.g. "450 м" or "3.4 км"). */
    fun formatDistance(meters: Double): String = when {
        !meters.isFinite() || meters < 0.0 -> "—"
        meters < 1000.0 -> "${meters.toInt()} м"
        else -> "%.1f км".format(java.util.Locale.ROOT, meters / 1000.0)
    }
}
