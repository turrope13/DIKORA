package ru.dikora.app.data.weather

import org.junit.Assert.*
import org.junit.Test

class WeatherObservationAnalyticsTest {
    private fun row(id: String, time: Long, temp: Double?, place: String? = "p", outing: String? = "o") =
        WeatherObservation(id = id, observedAt = time, temperatureC = temp, mapPlaceId = place, outingId = outing)
    @Test fun missingAndInvalidMeasurementsAreNotZeros() {
        val report = summarizeWeatherObservations(listOf(row("1", 1, 10.0), row("2", 2, null), row("3", 3, Double.NaN), row("4", 4, 20.0)))
        val metric = report.metrics.single()
        assertEquals(2, metric.count)
        assertEquals(15.0, metric.mean, 0.001)
        assertNull(metric.endpointDifference)
    }
    @Test fun scopedDifferenceUsesChronologicalEndpoints() {
        val report = summarizeWeatherObservations(listOf(row("2", 20, 15.0), row("1", 10, 10.0), row("3", 30, 60.0, "q")), ObservationScope(ObservationScopeKind.PLACE, "p"))
        assertEquals(2, report.recordCount)
        assertEquals(5.0, report.metrics.single().endpointDifference!!, 0.001)
    }
    @Test fun conflictingSimultaneousEndpointsHaveNoDifference() {
        val report = summarizeWeatherObservations(listOf(row("1", 1, 10.0), row("2", 2, 20.0), row("3", 2, 30.0)), ObservationScope(ObservationScopeKind.OUTING, "o"))
        assertNull(report.metrics.single().latestValue)
        assertNull(report.metrics.single().endpointDifference)
    }
    @Test fun duplicateIdentityIsCollapsedOnlyWhenIdentical() {
        val a = row("1", 1, 10.0)
        val b = row("2", 2, 20.0)
        assertEquals(1, summarizeWeatherObservations(listOf(a, a, b, b.copy(temperatureC = 30.0))).recordCount)
    }
    @Test fun groupIdentityNeverUsesPlaceNameOrMissingId() {
        val rows = listOf(row("1", 1, 10.0, "p").copy(locationName = "Озеро"),
            row("2", 2, 20.0, "q").copy(locationName = "Озеро"), row("3", 3, 10.0, null))
        assertEquals(setOf("p", "q"), observationGroups(rows, ObservationScopeKind.PLACE).map { it.scope.id }.toSet())
    }
}
