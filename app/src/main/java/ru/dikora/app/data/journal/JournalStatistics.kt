package ru.dikora.app.data.journal

import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale

data class JournalSpeciesStatistics(val species: String, val recordedCount: Long, val resultEntries: Int)
data class JournalStatistics(
    val totalOutings: Int,
    val completedOutings: Int,
    val outingsByKind: Map<OutingKind, Int>,
    val outingsByMonth: Map<YearMonth, Int>,
    val recordedFishCount: Long,
    val fishingResultsWithoutValidCount: Int,
    val species: List<JournalSpeciesStatistics>
)

/** Read-only statistics over the supplied outing selection; missing counts are never invented. */
fun calculateJournalStatistics(
    outings: List<OutingEntity>,
    events: List<JournalEventEntity>,
    zoneId: ZoneId
): JournalStatistics {
    val uniqueOutings = outings.distinctBy { it.id }
    val ids = uniqueOutings.mapTo(hashSetOf()) { it.id }
    val results = events.filter { it.outingId in ids && it.type == JournalEventType.FISHING_RESULT }
        .distinctBy { it.id }
    val species = results.filter { !it.fishSpecies.isNullOrBlank() }
        .groupBy { it.fishSpecies.orEmpty().trim().lowercase(Locale.ROOT).replace('ё', 'е') }
        .map { (_, entries) ->
            JournalSpeciesStatistics(entries.first().fishSpecies.orEmpty().trim(),
                entries.sumOf { (it.fishCount ?: 0).coerceAtLeast(0).toLong() }, entries.size)
        }.sortedWith(compareByDescending<JournalSpeciesStatistics> { it.recordedCount }.thenBy { it.species })
    return JournalStatistics(
        uniqueOutings.size,
        uniqueOutings.count { it.status == OutingStatus.COMPLETED },
        uniqueOutings.groupingBy { it.kind }.eachCount(),
        uniqueOutings.groupingBy { YearMonth.from(Instant.ofEpochMilli(it.startedAt).atZone(zoneId)) }.eachCount().toSortedMap(),
        results.sumOf { (it.fishCount ?: 0).coerceAtLeast(0).toLong() },
        results.count { it.fishCount == null || it.fishCount < 0 },
        species
    )
}
