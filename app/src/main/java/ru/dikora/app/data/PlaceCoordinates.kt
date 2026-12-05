package ru.dikora.app.data

sealed interface CoordinateInputResult {
    data class Valid(val coordinates: PlaceCoordinates?) : CoordinateInputResult
    data class Invalid(val message: String) : CoordinateInputResult
}

data class PlaceCoordinates(val latitude: Double, val longitude: Double)

object CoordinateValidator {
    fun parse(latitude: String, longitude: String): CoordinateInputResult {
        val latText = latitude.trim()
        val lonText = longitude.trim()
        if (latText.isEmpty() && lonText.isEmpty()) return CoordinateInputResult.Valid(null)
        if (latText.isEmpty() || lonText.isEmpty()) {
            return CoordinateInputResult.Invalid("Укажи и широту, и долготу.")
        }
        val lat = latText.replace(',', '.').toDoubleOrNull()
            ?: return CoordinateInputResult.Invalid("Широта должна быть числом.")
        val lon = lonText.replace(',', '.').toDoubleOrNull()
            ?: return CoordinateInputResult.Invalid("Долгота должна быть числом.")
        if (!isValid(lat, lon)) {
            return CoordinateInputResult.Invalid("Широта: от −90 до 90, долгота: от −180 до 180.")
        }
        return CoordinateInputResult.Valid(PlaceCoordinates(lat, lon))
    }

    fun isValid(latitude: Double, longitude: Double): Boolean =
        latitude.isFinite() && longitude.isFinite() &&
            latitude in -90.0..90.0 && longitude in -180.0..180.0
}
