package ru.dikora.app.data.map

import ru.dikora.app.data.PlaceCoordinates

/** Renderer-independent camera state shared by map storage and presentation. */
data class MapViewport(
    val center: PlaceCoordinates,
    val zoom: Int,
    val rotationDegrees: Float = 0f
)
