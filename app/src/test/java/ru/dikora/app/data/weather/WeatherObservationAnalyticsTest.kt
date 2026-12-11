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
    @Test fun additionalMetricsPreserveMissingAndInvalidValues() {
        val a = row("1", 1, null).copy(feelsLikeC = -2.0, cloudCoverPercent = 0)
        val b = row("2", 2, null).copy(feelsLikeC = null, cloudCoverPercent = 100)
        val c = row("3", 3, null).copy(feelsLikeC = Double.POSITIVE_INFINITY, cloudCoverPercent = 101)
        val report = summarizeWeatherObservations(listOf(a, b, c))
        val feels = report.metrics.single { it.metric == ObservationMetric.FEELS_LIKE }
        val cloud = report.metrics.single { it.metric == ObservationMetric.CLOUD_COVER }
        assertEquals(1, feels.count)
        assertEquals(-2.0, feels.mean, 0.001)
        assertEquals(2, cloud.count)
        assertEquals(50.0, cloud.mean, 0.001)
    }

    @Test fun scopedConflictingIdentityIsRejectedAndDisclosed() {
        val a = row("1", 1, 10.0, "p")
        val b = a.copy(mapPlaceId = "q", temperatureC = 20.0)
        val good = row("2", 2, 15.0, "p")
        val report = summarizeWeatherObservations(listOf(a, b, good), ObservationScope(ObservationScopeKind.PLACE, "p"))
        assertEquals(1, report.recordCount)
        assertEquals(1, report.excludedIdentityCount)
        assertEquals(15.0, report.metrics.single().mean, 0.001)
    }

    @Test fun vanishedScopeNeverReturnsOtherGroupsData() {
        val report = summarizeWeatherObservations(listOf(row("1", 1, 10.0)), ObservationScope(ObservationScopeKind.PLACE, "removed"))
        assertEquals(0, report.recordCount)
        assertTrue(report.metrics.isEmpty())
    }

    @Test fun identicalCopiesDoNotInflateExclusionCount() {
        val a = row("1", 1, 10.0)
        val invalid = row("2", 0, 20.0)
        val report = summarizeWeatherObservations(listOf(a, a, invalid, invalid))
        assertEquals(1, report.recordCount)
        assertEquals(1, report.excludedIdentityCount)
    }

    @Test fun earlierAmbiguousEndpointsDoNotPoisonNewExtrema() {
        val records = listOf(row("1", 10, 10.0), row("2", 10, 20.0),
            row("3", 5, 5.0), row("4", 15, 15.0))
        val metric = summarizeWeatherObservations(records,
            ObservationScope(ObservationScopeKind.PLACE, "p")).metrics.single()
        assertEquals(4, metric.count)
        assertEquals(5.0, metric.minimum, 0.0)
        assertEquals(20.0, metric.maximum, 0.0)
        assertEquals(12.5, metric.mean, 0.0)
        assertEquals(10.0, metric.endpointDifference!!, 0.0)
    }

    @Test fun endpointConflictsAreIndependentOfRecordOrder() {
        val records = listOf(row("1", 1, 10.0), row("2", 1, 20.0),
            row("3", 3, 30.0), row("4", 3, 30.0))
        val scope = ObservationScope(ObservationScopeKind.PLACE, "p")
        val metric = summarizeWeatherObservations(records, scope).metrics.single()
        assertEquals(metric, summarizeWeatherObservations(records.reversed(), scope).metrics.single())
        assertEquals(30.0, metric.latestValue!!, 0.0)
        assertNull(metric.endpointDifference)
    }

    @Test fun signedZerosAtSameEndpointRemainDistinct() {
        val records = listOf(row("1", 1, 0.0), row("2", 1, -0.0))
        assertNull(summarizeWeatherObservations(records).metrics.single().latestValue)
    }

    @Test fun groupNameUsesNewestNonblankLabelAndStableTieBreak() {
        val rows = listOf(row("z", 10, 1.0).copy(locationName = " "),
            row("b", 9, 1.0).copy(locationName = "Второе"),
            row("a", 9, 1.0).copy(locationName = " Первое "))
        assertEquals("Первое · p", observationGroups(rows, ObservationScopeKind.PLACE).single().label)
    }

    @Test fun groupIdentityNeverUsesPlaceNameOrMissingId() {
        val rows = listOf(row("1", 1, 10.0, "p").copy(locationName = "Озеро"),
            row("2", 2, 20.0, "q").copy(locationName = "Озеро"), row("3", 3, 10.0, null))
        assertEquals(setOf("p", "q"), observationGroups(rows, ObservationScopeKind.PLACE).map { it.scope.id }.toSet())
    }
}
