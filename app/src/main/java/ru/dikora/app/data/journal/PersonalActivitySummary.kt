package ru.dikora.app.data.journal

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class PersonalActivitySummary(
    val dailyCounts: Map<LocalDate, Int>,
    val currentOutings: Int,
    val previousOutings: Int,
    val currentCompleted: Int,
    val activeDays: Int,
    val excludedIdentities: Int
)

/** Two adjacent 28-day calendar windows, including today. Future dates do not count. */
fun personalActivitySummary(outings: List<OutingEntity>, today: LocalDate, zone: ZoneId): PersonalActivitySummary {
    val confirmed = unambiguousJournalOutings(outings)
    val currentStart = today.minusDays(27)
    val previousStart = today.minusDays(55)
    val days = linkedMapOf<LocalDate, Int>()
    repeat(28) { days[currentStart.plusDays(it.toLong())] = 0 }
    var current = 0
    var previous = 0
    var completed = 0
    for (outing in confirmed) {
        val date = Instant.ofEpochMilli(outing.startedAt).atZone(zone).toLocalDate()
        when {
            date > today -> Unit
            date >= currentStart -> {
                current++
                days[date] = days.getValue(date) + 1
                if (outing.status == OutingStatus.COMPLETED) completed++
            }
            date >= previousStart -> previous++
        }
    }
    val rejected = outings.map { it.id }.toSet().size - confirmed.size
    return PersonalActivitySummary(days.toMap(), current, previous, completed,
        days.values.count { it > 0 }, rejected.coerceAtLeast(0))
}
