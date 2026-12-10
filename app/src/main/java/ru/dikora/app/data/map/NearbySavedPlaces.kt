package ru.dikora.app.data.map

import ru.dikora.app.data.CoordinateValidator
import ru.dikora.app.data.PlaceCategory
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.PlaceEntry

data class NearbySavedPlace(val place: PlaceEntry, val leg: DirectLeg)
data class NearbySavedPlaces(val matches: List<NearbySavedPlace>, val totalMatches: Int, val excluded: Int)

/** Read-only, local direct distances; no roads or terrain, no geolocation request. */
fun nearbySavedPlaces(origin: PlaceCoordinates, places: List<PlaceEntry>, category: PlaceCategory? = null,
    favoritesOnly: Boolean = false, radiusKm: Double = 100.0, limit: Int = 50): NearbySavedPlaces? {
    if (!CoordinateValidator.isValid(origin.latitude, origin.longitude) ||
        !radiusKm.isFinite() || radiusKm !in 0.0..20_100.0 || limit !in 1..100) return null
    val groups = places.distinct().groupBy { it.id }
    val confirmed = groups.values.mapNotNull { it.singleOrNull()?.takeIf { row -> row.id.isNotBlank() } }
    val scoped = confirmed.filter { (category == null || it.category == category) && (!favoritesOnly || it.isFavorite) }
    var excluded = groups.size - confirmed.size
    val matches = scoped.mapNotNull { place ->
        val lat = place.latitude
        val lon = place.longitude
        val leg = if (lat != null && lon != null) OfflineGeodesy.leg(origin, PlaceCoordinates(lat, lon)) else null
        if (leg == null) { excluded++; null }
        else NearbySavedPlace(place, leg).takeIf { leg.meters <= radiusKm * 1000.0 }
    }.sortedWith(compareBy<NearbySavedPlace> { it.leg.meters }.thenBy { it.place.id })
    return NearbySavedPlaces(matches.take(limit), matches.size, excluded)
}
