package ru.dikora.app.data.journal

/** Filter before deduplication to preserve the selected outing scope. */
internal fun selectedFishingResults(events: List<JournalEventEntity>, outingIds: Set<String>): List<JournalEventEntity> =
    events.filter { it.outingId in outingIds && it.type == JournalEventType.FISHING_RESULT }.distinctBy { it.id }
