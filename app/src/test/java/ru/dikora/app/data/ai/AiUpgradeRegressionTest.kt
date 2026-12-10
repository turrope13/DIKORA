package ru.dikora.app.data.ai

import org.junit.Assert.*
import org.junit.Test

class AiUpgradeRegressionTest {
    @Test
    fun fuzzyDistanceHandlesEmptyAndUnequalInputs() {
        assertEquals(0, AiFuzzyMatcher.distance("", ""))
        assertEquals(3, AiFuzzyMatcher.distance("", "abc"))
        assertEquals(3, AiFuzzyMatcher.distance("abc", ""))
        assertEquals(3, AiFuzzyMatcher.distance("kitten", "sitting"))
        assertEquals(3, AiFuzzyMatcher.distance("sitting", "kitten"))
        assertEquals(1, AiFuzzyMatcher.distance("рыбалка", "рыбалкаа"))
    }

    private fun outing(id: Int, pressure: Float? = null, temperature: Float? = null) =
        OutingSummary(id.toString(), "Выезд", "FISHING", 0L, null, 1,
            emptyList(), emptyList(), emptyList(), pressure, temperature, null, null)

    @Test
    fun weatherSampleExcludesMissingAndNonFiniteMeasurements() {
        val outings = listOf(outing(1, 1010f), outing(2, temperature = 12f),
            outing(3), outing(4, Float.NaN), outing(5, Float.POSITIVE_INFINITY))
        val report = CrossDomainAnalyticsEngine().analyzeWeatherCorrelation(outings)
        assertEquals(2, report.sampleSize)
        assertFalse(report.isSampleSufficient)
        assertTrue(report.insights.none { it.contains("NaN") || it.contains("Infinity") })
    }

    @Test
    fun fiveValidWeatherObservationsMeetMinimumSampleThreshold() {
        val report = CrossDomainAnalyticsEngine().analyzeWeatherCorrelation(
            (1..5).map { outing(it, 1000f + it) }
        )
        assertEquals(5, report.sampleSize)
        assertTrue(report.isSampleSufficient)
    }
}
