package ru.dikora.app.data

sealed interface CoordinateInputResult {
    data class Valid(val coordinates: PlaceCoordinates?) : CoordinateInputResult
    data class Invalid(val message: String) : CoordinateInputResult
}

data class PlaceCoordinates(val latitude: Double, val longitude: Double)

enum class CoordinateDisplayFormat(val label: String) {
    DECIMAL("Десятичные градусы"),
    DEGREES_MINUTES("Градусы и минуты"),
    DEGREES_MINUTES_SECONDS("Градусы, минуты, секунды")
}

/** Formatting only: the persisted decimal coordinates are never rounded or rewritten. */
object PlaceCoordinateFormatter {
    fun format(latitude: Double, longitude: Double, format: CoordinateDisplayFormat): String {
        require(CoordinateValidator.isValid(latitude, longitude)) { "Некорректная пара координат." }
        return "${formatOne(latitude, true, format)}, ${formatOne(longitude, false, format)}"
    }

    private fun formatOne(value: Double, latitude: Boolean, format: CoordinateDisplayFormat): String {
        val hemisphere = when {
            latitude && value < 0 -> "S"
            latitude -> "N"
            value < 0 -> "W"
            else -> "E"
        }
        val absolute = kotlin.math.abs(value)
        return when (format) {
            CoordinateDisplayFormat.DECIMAL ->
                String.format(java.util.Locale.ROOT, "%.6f° %s", absolute, hemisphere)
            CoordinateDisplayFormat.DEGREES_MINUTES -> {
                val scaledMinutes = (absolute * 60.0 * 10_000.0).toLongRounded()
                val degrees = scaledMinutes / 600_000L
                val minuteUnits = scaledMinutes % 600_000L
                val minutes = minuteUnits / 10_000L
                val fraction = minuteUnits % 10_000L
                String.format(java.util.Locale.ROOT, "%02d° %02d.%04d′ %s", degrees, minutes, fraction, hemisphere)
            }
            CoordinateDisplayFormat.DEGREES_MINUTES_SECONDS -> {
                val scaledSeconds = (absolute * 3_600.0 * 100.0).toLongRounded()
                val degrees = scaledSeconds / 360_000L
                val remainder = scaledSeconds % 360_000L
                val minutes = remainder / 6_000L
                val secondUnits = remainder % 6_000L
                val seconds = secondUnits / 100L
                val fraction = secondUnits % 100L
                String.format(java.util.Locale.ROOT, "%02d° %02d′ %02d.%02d″ %s", degrees, minutes, seconds, fraction, hemisphere)
            }
        }
    }

    private fun Double.toLongRounded(): Long = kotlin.math.round(this).toLong()
}

object CoordinateValidator {
    private val decimalPattern = Regex("[+-]?(?:[0-9]+(?:[.,][0-9]*)?|[.,][0-9]+)")

    private fun parseDecimal(text: String): Double? =
        text.takeIf { decimalPattern.matches(it) }?.replace(',', '.')?.toDoubleOrNull()

    fun parse(latitude: String, longitude: String): CoordinateInputResult {
        val latText = latitude.trim()
        val lonText = longitude.trim()
        if (latText.isEmpty() && lonText.isEmpty()) return CoordinateInputResult.Valid(null)
        if (latText.isEmpty() || lonText.isEmpty()) {
            return CoordinateInputResult.Invalid("Укажи и широту, и долготу.")
        }
        val lat = parseDecimal(latText)
            ?: return CoordinateInputResult.Invalid("Широта должна быть числом.")
        val lon = parseDecimal(lonText)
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
