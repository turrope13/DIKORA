package ru.dikora.app.data.journal

import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

data class YearReview(val year: Int, val statistics: JournalStatistics, val monthlyCounts: List<Int>) {
    val busiestMonths: List<Int> get() {
        val maximum = monthlyCounts.maxOrNull() ?: 0
        return if (maximum == 0) emptyList() else monthlyCounts.mapIndexedNotNull { index, count ->
            (index + 1).takeIf { count == maximum }
        }
    }
}

fun availableReviewYears(outings: List<OutingEntity>, zone: ZoneId): List<Int> =
    unambiguousJournalOutings(outings).map { Instant.ofEpochMilli(it.startedAt).atZone(zone).year }.distinct().sortedDescending()

fun calculateYearReview(year: Int, outings: List<OutingEntity>, events: List<JournalEventEntity>, zone: ZoneId): YearReview {
    val confirmed = unambiguousJournalOutings(outings)
    val selected = confirmed.filter { Instant.ofEpochMilli(it.startedAt).atZone(zone).year == year }
    val confirmedIds = confirmed.mapTo(hashSetOf()) { it.id }
    val rejectedIds = outings.asSequence().filter {
        it.id !in confirmedIds && Instant.ofEpochMilli(it.startedAt).atZone(zone).year == year
    }.map { it.id }.toSet()
    val stats = calculateJournalStatistics(selected, events, zone).copy(excludedOutingIdentities = rejectedIds.size)
    return YearReview(year, stats, (1..12).map { stats.outingsByMonth[YearMonth.of(year, it)] ?: 0 })
}
