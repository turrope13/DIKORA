package ru.dikora.app.data.map

import android.content.Context
import ru.dikora.app.data.CoordinateValidator
import ru.dikora.app.data.PlaceCoordinates

/** Small private viewport record. This uses a new preference file and leaves all existing keys untouched. */
class MapViewportStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("dikora_map_viewport_v1", Context.MODE_PRIVATE)

    fun load(mapId: String): MapViewport? = try {
        loadValid(mapId)
    } catch (_: ClassCastException) {
        // Viewport is optional; malformed preferences must not prevent opening the map.
        null
    }

    private fun loadValid(mapId: String): MapViewport? {
        val prefix = "viewport.$mapId."
        val values = preferences.all
        val latitude = (values[prefix + "lat"] as? String)?.toDoubleOrNull() ?: return null
        val longitude = (values[prefix + "lon"] as? String)?.toDoubleOrNull() ?: return null
        val zoom = values[prefix + "zoom"] as? Int ?: return null
        val rotation = if (values.containsKey(prefix + "rotation")) values[prefix + "rotation"] as? Float ?: return null else 0f
        if (!latitude.isFinite() || latitude !in -90.0..90.0 || !longitude.isFinite() || longitude !in -180.0..180.0) return null
        if (zoom !in 0..22 || !rotation.isFinite()) return null
        return MapViewport(PlaceCoordinates(latitude, longitude), zoom, rotation)
    }

    fun save(mapId: String, viewport: MapViewport) {
        // Preserve the last valid viewport if a renderer emits an invalid intermediate state.
        if (!CoordinateValidator.isValid(viewport.center.latitude, viewport.center.longitude) ||
            viewport.zoom !in 0..22 || !viewport.rotationDegrees.isFinite()) return
        val prefix = "viewport.$mapId."
        preferences.edit()
            .putString(prefix + "lat", viewport.center.latitude.toString())
            .putString(prefix + "lon", viewport.center.longitude.toString())
            .putInt(prefix + "zoom", viewport.zoom)
            .putFloat(prefix + "rotation", viewport.rotationDegrees)
            .apply()
    }
}
