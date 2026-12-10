package ru.dikora.app.data.core

import java.math.BigDecimal
import java.math.RoundingMode

data class FieldTravelEstimate(val movingMinutes: Long, val totalMinutes: Long)

/** Arithmetic estimate based on supplied distance and moving speed, not a route or ETA guarantee. */
fun estimateFieldTravel(distanceKm: BigDecimal, speedKmh: BigDecimal, breakMinutes: Int): FieldTravelEstimate? {
    if (distanceKm.signum() < 0 || distanceKm > BigDecimal("10000") ||
        speedKmh < BigDecimal("0.01") || speedKmh > BigDecimal("300") ||
        breakMinutes !in 0..10080) return null
    val moving = distanceKm.multiply(BigDecimal("60")).divide(speedKmh, 0, RoundingMode.CEILING).longValueExact()
    return FieldTravelEstimate(moving, moving + breakMinutes)
}

/** A straight measured segment on a map, not terrain distance. */
fun mapScaleDistanceMeters(mapCentimeters: BigDecimal, denominator: Long): BigDecimal? {
    if (mapCentimeters.signum() < 0 || mapCentimeters > BigDecimal("10000") ||
        denominator !in 1L..100_000_000L) return null
    return mapCentimeters.multiply(BigDecimal.valueOf(denominator)).movePointLeft(2).stripTrailingZeros()
}

fun parseFieldDecimal(text: String): BigDecimal? {
    val normalized = text.trim().replace(',', '.')
    if (!normalized.matches(Regex("[0-9]{1,8}(?:\\.[0-9]{1,6})?"))) return null
    return normalized.toBigDecimalOrNull()
}
