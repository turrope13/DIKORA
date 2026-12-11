package ru.dikora.app.data.weather

import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherForecastClockTest {
    @Test fun forecastCannotBeCurrentBeforeItsFetchTime() {
        val forecast = WeatherForecast("place", 1000L, 2000L, "source", "attribution")
        assertEquals(WeatherDataStatus.STALE, forecast.status(999L))
        assertEquals(WeatherDataStatus.STALE, forecast.copy(fetchedAt = 0L).status(1500L))
        assertEquals(WeatherDataStatus.CURRENT, forecast.status(1000L))
        assertEquals(WeatherDataStatus.CURRENT, forecast.status(1999L))
        assertEquals(WeatherDataStatus.STALE, forecast.status(2000L))
        assertEquals(WeatherDataStatus.STALE, forecast.copy(validUntil = null).status(1500L))
    }
}
