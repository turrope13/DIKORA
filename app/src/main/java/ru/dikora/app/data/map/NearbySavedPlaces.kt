package ru.dikora.app.data.map

import ru.dikora.app.data.CoordinateValidator
import ru.dikora.app.data.PlaceCategory
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.PlaceEntry

data class NearbySavedPlace(val place: PlaceEntry, val leg: DirectLeg)
data class NearbySavedPlaces(val matches: List<NearbySavedPlace>, val totalMatches: Int, val excluded: Int)

/** Read-only, local direct distances; no roads or terrain, no geolocation request. */
fun nearbySavedPlaces(origin: PlaceCoordinates, places: List<PlaceEntry>, category: PlaceCategory? = null,
    favoritesOnly: Boolean = false, radiusKm: Double = 100.0, limit: Int = 50,
    checkCancellation: () -> Unit = {}): NearbySavedPlaces? {
    if (!CoordinateValidator.isValid(origin.latitude, origin.longitude) ||
        !radiusKm.isFinite() || radiusKm !in 0.0..20_100.0 || limit !in 1..100) return null
    // Identical copies collapse; once an ID conflicts, it remains excluded.
    val byId = linkedMapOf<String, PlaceEntry?>()
    for (place in places) {
        checkCancellation()
        if (!byId.containsKey(place.id)) byId[place.id] = place
        else if (byId[place.id] != place) byId[place.id] = null
    }
    val order = compareBy<NearbySavedPlace> { it.leg.meters }.thenBy { it.place.id }
    val nearest = java.util.PriorityQueue<NearbySavedPlace>(limit, order.reversed())
    var excluded = 0
    var total = 0
    for ((id, place) in byId) {
        checkCancellation()
        if (id.isBlank() || place == null) { excluded++; continue }
        if ((category != null && place.category != category) || (favoritesOnly && !place.isFavorite)) continue
        val lat = place.latitude
        val lon = place.longitude
        val leg = if (lat != null && lon != null) OfflineGeodesy.leg(origin, PlaceCoordinates(lat, lon)) else null
        if (leg == null) { excluded++; continue }
        if (leg.meters > radiusKm * 1000.0) continue
        total++
        val row = NearbySavedPlace(place, leg)
        if (nearest.size < limit) nearest.add(row)
        else if (order.compare(row, nearest.peek()) < 0) {
            nearest.poll()
            nearest.add(row)
        }
    }
    checkCancellation()
    return NearbySavedPlaces(nearest.sortedWith(order), total, excluded)
}
