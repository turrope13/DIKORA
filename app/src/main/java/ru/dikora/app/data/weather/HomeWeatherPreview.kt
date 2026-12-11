package ru.dikora.app.data.weather

/** Home displays only a uniquely attributable current cached forecast or a dated observation. */
internal data class HomeWeatherPreview(
    val forecast: WeatherForecast? = null,
    val locationName: String? = null,
    val observation: WeatherObservation? = null
)

internal fun selectHomeWeatherPreview(data: WeatherLoadResult.Success, now: Long): HomeWeatherPreview {
    val locations = data.locations.groupBy { it.id }.mapNotNull { (id, rows) ->
        rows.distinct().singleOrNull()?.takeIf { id.isNotBlank() && it.name.isNotBlank() }?.let { id to it }
    }.toMap()
    val forecast = data.forecasts.groupBy { it.locationId }.values
        .mapNotNull { it.distinct().singleOrNull() }
        .filter { it.locationId in locations && it.status(now) == WeatherDataStatus.CURRENT &&
            it.current != null && it.sourceName.isNotBlank() }
        .maxByOrNull { it.fetchedAt }
    if (forecast != null) return HomeWeatherPreview(forecast = forecast, locationName = locations[forecast.locationId]?.name)
    val observation = data.observations.groupBy { it.id }.values
        .mapNotNull { it.distinct().singleOrNull() }
        .filter { it.id.isNotBlank() && it.observedAt in 1..now }
        .maxByOrNull { it.observedAt }
    return HomeWeatherPreview(observation = observation)
}
