package ru.dikora.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaceCoordinatesTest {
    @Test
    fun bothBlankCoordinatesAreAllowed() {
        assertEquals(CoordinateInputResult.Valid(null), CoordinateValidator.parse("", "  "))
    }

    @Test
    fun coordinateBoundariesAreInclusive() {
        val result = CoordinateValidator.parse("-90", "180")
        assertTrue(result is CoordinateInputResult.Valid)
        assertEquals(PlaceCoordinates(-90.0, 180.0), (result as CoordinateInputResult.Valid).coordinates)
    }

    @Test
    fun oneMissingCoordinateIsRejected() {
        assertTrue(CoordinateValidator.parse("60.1", "").let { it is CoordinateInputResult.Invalid })
    }

    @Test
    fun outOfRangeAndNonFiniteCoordinatesAreRejected() {
        assertFalse(CoordinateValidator.isValid(90.0001, 0.0))
        assertFalse(CoordinateValidator.isValid(0.0, -180.0001))
        assertFalse(CoordinateValidator.isValid(Double.NaN, 0.0))
        assertTrue(CoordinateValidator.parse("91", "20") is CoordinateInputResult.Invalid)
    }

    @Test
    fun gpsFixMustHaveFiniteAccuracyWithinThreshold() {
        assertTrue(GpsFixPolicy.isAcceptableAccuracy(100f))
        assertFalse(GpsFixPolicy.isAcceptableAccuracy(100.1f))
        assertFalse(GpsFixPolicy.isAcceptableAccuracy(Float.NaN))
        assertFalse(GpsFixPolicy.isAcceptableAccuracy(null))
    }

    @Test
    fun gpsWaitsForFreshValidAccurateFix() {
        fun accepted(lat: Double = 60.0, lon: Double = 30.0, accuracy: Float? = 80f, time: Long = 120L) =
            GpsFixPolicy.isUsableFix(lat, lon, accuracy, time, 100L, 150L)
        assertTrue(accepted())
        assertFalse(accepted(accuracy = 120f))
        assertFalse(accepted(accuracy = null))
        assertFalse(accepted(lat = Double.NaN))
        assertFalse(accepted(lon = 181.0))
        assertFalse(accepted(time = 99L))
        assertFalse(accepted(time = 151L))
    }

    @Test
    fun gpsFixRejectsInvalidClockAndExpiredRequest() {
        fun accepted(fix: Long, start: Long, now: Long) =
            GpsFixPolicy.isUsableFix(60.0, 30.0, 80f, fix, start, now)
        assertFalse(accepted(0L, 0L, 0L))
        assertFalse(accepted(1L, -1L, 2L))
        assertFalse(accepted(30_000_000_002L, 1L, 30_000_000_002L))
        assertTrue(accepted(30_000_000_001L, 1L, 30_000_000_001L))
    }

    @Test
    fun decimalCommaIsAcceptedForManualInput() {
        assertEquals(
            CoordinateInputResult.Valid(PlaceCoordinates(60.17, 24.94)),
            CoordinateValidator.parse("60,17", "24,94")
        )
    }
    @Test
    fun manualCoordinatesRejectNonDecimalJvmNumberSyntax() {
        for (invalid in listOf("0x1.0p2", "1f", "1D", "1e1", "NaN", "Infinity", "1,2.3")) {
            assertTrue(invalid, CoordinateValidator.parse(invalid, "24") is CoordinateInputResult.Invalid)
            assertTrue(invalid, CoordinateValidator.parse("60", invalid) is CoordinateInputResult.Invalid)
        }
    }

    @Test
    fun manualCoordinatesAcceptSignedDecimalFractions() {
        assertEquals(
            CoordinateInputResult.Valid(PlaceCoordinates(-0.5, 24.0)),
            CoordinateValidator.parse(" -,5 ", "+24.")
        )
    }
}
