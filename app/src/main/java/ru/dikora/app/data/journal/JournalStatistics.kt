package ru.dikora.app.data.journal

import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

data class JournalSpeciesStatistics(val species: String, val recordedCount: Long, val resultEntries: Int)
data class JournalStatistics(
    val totalOutings: Int,
    val completedOutings: Int,
    val outingsByKind: Map<OutingKind, Int>,
    val outingsByMonth: Map<YearMonth, Int>,
    val recordedFishCount: Long,
    val fishingResultsWithoutValidCount: Int,
    val species: List<JournalSpeciesStatistics>,
    val excludedFishingResults: Int = 0,
    val excludedOutingIdentities: Int = 0,
    val excludedEventIdentities: Int = 0
)

/** Read-only statistics over the supplied outing selection; missing counts are never invented. */
fun calculateJournalStatistics(
    outings: List<OutingEntity>,
    events: List<JournalEventEntity>,
    zoneId: ZoneId
): JournalStatistics {
    val uniqueOutings = unambiguousJournalOutings(outings)
    val ids = uniqueOutings.mapTo(hashSetOf()) { it.id }
    val fishingIds = uniqueOutings.filter { it.kind == OutingKind.FISHING }.mapTo(hashSetOf()) { it.id }
    val selection = selectJournalEvents(events, ids)
    val fishingResults = selection.events.filter { it.type == JournalEventType.FISHING_RESULT }
    val results = fishingResults.filter { it.outingId in fishingIds }
    val species = results.filter { !it.fishSpecies.isNullOrBlank() }
        .groupBy { normalizeJournalSearchQuery(it.fishSpecies.orEmpty()) }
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
        species,
        fishingResults.size - results.size,
        outings.map { it.id }.toSet().size - uniqueOutings.size,
        selection.ambiguousIds.size
    )
}
