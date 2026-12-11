package ru.dikora.app.data.weather

import org.junit.Assert.*
import org.junit.Test

class HomeWeatherPreviewTest {
    private val now = 1000L
    private val location = WeatherLocation(id = "lake", name = "Озеро")
    private val forecast = WeatherForecast(
        locationId = location.id, fetchedAt = 900L, validUntil = 1100L,
        sourceName = "Test source", attribution = "Test", current = WeatherForecastPoint(time = now, temperatureC = 5.0)
    )
    private val observation = WeatherObservation(id = "obs", observedAt = 800L, temperatureC = 2.0)

    @Test fun currentForecastWithKnownLocationWins() {
        val result = selectHomeWeatherPreview(WeatherLoadResult.Success(listOf(location), listOf(observation), listOf(forecast)), now)
        assertEquals(forecast, result.forecast)
        assertEquals(location.name, result.locationName)
        assertNull(result.observation)
    }

    @Test fun staleOrUnattributedForecastFallsBackToObservation() {
        for (f in listOf(forecast.copy(validUntil = now), forecast.copy(locationId = "unknown"), forecast.copy(fetchedAt = now + 1))) {
            val result = selectHomeWeatherPreview(WeatherLoadResult.Success(listOf(location), listOf(observation), listOf(f)), now)
            assertNull(result.forecast)
            assertEquals(observation, result.observation)
        }
    }

    @Test fun conflictingLocationAndFutureObservationAreNotDisplayed() {
        val result = selectHomeWeatherPreview(WeatherLoadResult.Success(
            listOf(location, location.copy(name = "Другая точка")),
            listOf(observation.copy(observedAt = now + 1)), listOf(forecast)), now)
        assertNull(result.forecast)
        assertNull(result.observation)
    }
}
