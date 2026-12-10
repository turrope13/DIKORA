package ru.dikora.app.data.journal


data class FishingLureStat(
    val lure: String,
    val recordedFish: Long,
    val outingCount: Int,
    val resultEntries: Int
)

data class FishingAnalytics(
    val completedOutings: Int,
    val outingsWithRecordedCatch: Int,
    val outingsWithExplicitZeroCatch: Int,
    val outingsWithUnknownResult: Int,
    val lures: List<FishingLureStat>
)

/** Descriptive journal statistics, not a prediction of lure effectiveness. */
fun calculateFishingAnalytics(
    outings: List<OutingEntity>,
    events: List<JournalEventEntity>
): FishingAnalytics {
    val completed = unambiguousJournalOutings(outings).filter { it.kind == OutingKind.FISHING && it.status == OutingStatus.COMPLETED }
        .map { it.id }.toSet()
    val selection = selectJournalEvents(events, completed)
    val results = selection.events.filter { it.type == JournalEventType.FISHING_RESULT }
    val byOuting = results.groupBy { it.outingId }
    val positive = completed.count { id -> byOuting[id].orEmpty().any { (it.fishCount ?: 0) > 0 } }
    val zero = completed.count { id ->
        val entries = byOuting[id].orEmpty()
        id !in selection.affectedOutingIds && entries.isNotEmpty() && entries.all { it.fishCount == 0 }
    }
    val lures = results.filter { !it.lure.isNullOrBlank() && it.fishCount != null && it.fishCount >= 0 }
        .groupBy { normalizeJournalSearchQuery(it.lure.orEmpty()) }
        .map { (_, entries) ->
            FishingLureStat(entries.first().lure.orEmpty().trim(),
                entries.sumOf { (it.fishCount ?: 0).toLong() },
                entries.map { it.outingId }.distinct().size, entries.size)
        }.sortedWith(compareByDescending<FishingLureStat> { it.recordedFish }.thenBy { it.lure })
    return FishingAnalytics(completed.size, positive, zero, completed.size - positive - zero, lures)
}
