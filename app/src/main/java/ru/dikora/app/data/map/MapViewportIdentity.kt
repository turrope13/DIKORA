package ru.dikora.app.data.map

/** Offline IDs retain their existing preference keys; online camera has a separate namespace. */
internal fun mapViewportStorageKey(offlineCapable: Boolean, activeOfflineId: String?): String? =
    if (offlineCapable) activeOfflineId?.takeIf { it.isNotBlank() } else "online-osm-v1"

internal fun onlineMapViewport(viewport: MapViewport): MapViewport =
    viewport.copy(zoom = viewport.zoom.coerceIn(0, 19), rotationDegrees = 0f)
