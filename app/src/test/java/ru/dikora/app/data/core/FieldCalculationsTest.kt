package ru.dikora.app.data.core

import java.math.BigDecimal
import org.junit.Assert.*
import org.junit.Test

class FieldCalculationsTest {
    private fun decimal(value: String) = BigDecimal(value)
    @Test fun travelIncludesBreaksAndRoundsUp() {
        assertEquals(FieldTravelEstimate(121, 151), estimateFieldTravel(decimal("10.01"), decimal("5"), 30))
    }
    @Test fun invalidSpeedAndNegativeInputsAreRejected() {
        assertNull(estimateFieldTravel(decimal("10"), BigDecimal.ZERO, 0))
        assertNull(estimateFieldTravel(decimal("-1"), decimal("5"), 0))
        assertNull(estimateFieldTravel(decimal("1"), decimal("5"), -1))
        assertEquals(FieldTravelEstimate(0, 0), estimateFieldTravel(BigDecimal.ZERO, decimal("1"), 0))
    }
    @Test fun paperMapScaleUsesCentimetersAndMeters() {
        assertEquals("1250", mapScaleDistanceMeters(decimal("2.5"), 50000)?.toPlainString())
        assertNull(mapScaleDistanceMeters(decimal("1"), 0))
        assertNull(mapScaleDistanceMeters(decimal("-1"), 50000))
    }
    @Test fun decimalCommaAcceptedButExponentRejected() {
        assertEquals(decimal("2.5"), parseFieldDecimal(" 2,5 "))
        assertNull(parseFieldDecimal("1e3"))
        assertNull(parseFieldDecimal("NaN"))
    }
}
