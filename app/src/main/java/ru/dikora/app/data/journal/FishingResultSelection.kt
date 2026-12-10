package ru.dikora.app.data.journal

/** Identical repeated rows are safe to collapse. Conflicting identities must not become facts. */
internal fun unambiguousJournalOutings(outings: List<OutingEntity>): List<OutingEntity> =
    outings.distinct().filter { it.id.isNotBlank() }.groupBy { it.id }.values.mapNotNull { it.singleOrNull() }

internal data class JournalEventSelection(
    val events: List<JournalEventEntity>,
    val ambiguousIds: Set<String>,
    val affectedOutingIds: Set<String>
)

internal fun selectJournalEvents(events: List<JournalEventEntity>, outingIds: Set<String>): JournalEventSelection {
    val grouped = events.filter { it.outingId in outingIds }.distinct().groupBy { it.id }
    val rejected = grouped.filter { (id, rows) -> id.isBlank() || rows.size != 1 }
    return JournalEventSelection(grouped.filterKeys { it !in rejected }.values.map { it.single() },
        rejected.keys, rejected.values.flatten().mapTo(hashSetOf()) { it.outingId })
}

/** Filter to the selected scope before checking identity; reject ambiguity across event types. */
internal fun selectedFishingResults(events: List<JournalEventEntity>, outingIds: Set<String>): List<JournalEventEntity> =
    selectJournalEvents(events, outingIds).events.filter { it.type == JournalEventType.FISHING_RESULT }
