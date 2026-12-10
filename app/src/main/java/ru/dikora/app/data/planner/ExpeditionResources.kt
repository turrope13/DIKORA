package ru.dikora.app.data.planner

import java.math.BigDecimal
import java.math.RoundingMode

data class ExpeditionResources(
    val participantDays: BigDecimal,
    val waterLiters: BigDecimal?,
    val foodKilograms: BigDecimal?,
    val budget: BigDecimal?
)

/** Elapsed trip duration, not a calendar-day count or a safety assessment. */
fun plannedExpeditionEnd(startsAt: Long, durationMinutes: Int): Long? {
    if (durationMinutes !in 1..525_600) return null
    val millis = durationMinutes.toLong() * 60_000L
    if (startsAt > Long.MAX_VALUE - millis) return null
    return startsAt + millis
}

/** User-supplied rates only. Round estimated quantities upward to 0.01 units. */
fun estimateExpeditionResources(
    durationMinutes: Int,
    participants: Int,
    waterPerPersonDay: BigDecimal?,
    foodPerPersonDay: BigDecimal?,
    costPerPersonDay: BigDecimal?,
    reservePercent: Int
): ExpeditionResources? {
    if (durationMinutes !in 1..525_600 || participants !in 1..1000 || reservePercent !in 0..100) return null
    val rates = listOf(waterPerPersonDay, foodPerPersonDay, costPerPersonDay)
    if (rates.any { it != null && (it.signum() < 0 || it > BigDecimal("1000000") || it.scale() !in 0..4) }) return null
    val personMinutes = BigDecimal.valueOf(durationMinutes.toLong() * participants)
    val dayMinutes = BigDecimal("1440")
    val multiplier = BigDecimal.valueOf(100L + reservePercent).movePointLeft(2)
    fun total(rate: BigDecimal?): BigDecimal? = rate?.multiply(personMinutes)?.multiply(multiplier)
        ?.divide(dayMinutes, 2, RoundingMode.CEILING)
    return ExpeditionResources(personMinutes.divide(dayMinutes, 2, RoundingMode.CEILING),
        total(waterPerPersonDay), total(foodPerPersonDay), total(costPerPersonDay))
}

/** Accept ordinary nonnegative decimal input in Russian or international notation. */
fun parseExpeditionRate(raw: String): BigDecimal? {
    val value = raw.trim().replace(',', '.')
    if (!value.matches(Regex("[0-9]{1,7}(?:\\.[0-9]{1,4})?"))) return null
    return value.toBigDecimalOrNull()?.takeIf { it <= BigDecimal("1000000") }
}
