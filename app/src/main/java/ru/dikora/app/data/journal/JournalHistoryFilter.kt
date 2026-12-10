package ru.dikora.app.data.journal

import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

enum class JournalHistoryPeriod(val label: String) {
    ALL_DATES("Все даты"),
    CURRENT_MONTH("Текущий месяц"),
    LAST_30_DAYS("Последние 30 дней"),
    CURRENT_YEAR("Текущий год"),
    CUSTOM("Произвольный диапазон")
}

data class InclusiveJournalDateRange(
    val start: LocalDate,
    val endInclusive: LocalDate
)

sealed interface JournalDateRangeResolution {
    data class Valid(val range: InclusiveJournalDateRange?) : JournalDateRangeResolution
    data class Invalid(val message: String) : JournalDateRangeResolution
}

/** Resolves UI period choices using local calendar dates; custom bounds are inclusive. */
fun resolveJournalDateRange(
    period: JournalHistoryPeriod,
    today: LocalDate,
    customStart: LocalDate? = null,
    customEnd: LocalDate? = null
): JournalDateRangeResolution = when (period) {
    JournalHistoryPeriod.ALL_DATES -> JournalDateRangeResolution.Valid(null)
    JournalHistoryPeriod.CURRENT_MONTH -> JournalDateRangeResolution.Valid(
        InclusiveJournalDateRange(today.withDayOfMonth(1), today.withDayOfMonth(today.lengthOfMonth()))
    )
    JournalHistoryPeriod.LAST_30_DAYS -> JournalDateRangeResolution.Valid(
        InclusiveJournalDateRange(today.minusDays(29), today)
    )
    JournalHistoryPeriod.CURRENT_YEAR -> JournalDateRangeResolution.Valid(
        InclusiveJournalDateRange(today.withDayOfYear(1), today.withDayOfYear(today.lengthOfYear()))
    )
    JournalHistoryPeriod.CUSTOM -> when {
        customStart == null || customEnd == null ->
            JournalDateRangeResolution.Invalid("Выбери начальную и конечную даты.")
        customEnd.isBefore(customStart) ->
            JournalDateRangeResolution.Invalid("Конечная дата не может быть раньше начальной.")
        else -> JournalDateRangeResolution.Valid(InclusiveJournalDateRange(customStart, customEnd))
    }
}

fun normalizeJournalSearchQuery(query: String): String = query.lowercase(Locale.ROOT).replace('ё', 'е').replace(Regex("[\\s\\p{Z}]+"), " ").trim()

/** Searches persisted outing text and, when supplied by the app boundary, the real linked MAP place name. */
fun matchesJournalOutingSearch(outing: OutingEntity, query: String, relatedPlaceName: String? = null): Boolean {
    val normalizedQuery = normalizeJournalSearchQuery(query)
    if (normalizedQuery.isEmpty()) return true
    return sequenceOf(outing.title, outing.note, outing.finalComment, outing.place, relatedPlaceName)
        .filterNotNull()
        .any { field -> normalizeJournalSearchQuery(field).contains(normalizedQuery) }
}

/** Pure in-memory filter over Room's existing outing stream; never mutates the source rows. */
fun filterJournalOutings(
    outings: List<OutingEntity>,
    kind: OutingKind?,
    query: String,
    dateRange: InclusiveJournalDateRange?,
    zoneId: ZoneId,
    relatedPlaceNames: Map<String, String> = emptyMap()
): List<OutingEntity> {
    val normalizedQuery = normalizeJournalSearchQuery(query)
    return outings.filter { outing ->
        (kind == null || outing.kind == kind) &&
            matchesNormalizedJournalSearch(outing, normalizedQuery, relatedPlaceNames[outing.id]) &&
            (dateRange == null || run {
                val outingDate = java.time.Instant.ofEpochMilli(outing.startedAt).atZone(zoneId).toLocalDate()
                !outingDate.isBefore(dateRange.start) && !outingDate.isAfter(dateRange.endInclusive)
            })
    }
}

private fun matchesNormalizedJournalSearch(outing: OutingEntity, normalizedQuery: String, relatedPlaceName: String? = null): Boolean {
    if (normalizedQuery.isEmpty()) return true
    return sequenceOf(outing.title, outing.note, outing.finalComment, outing.place, relatedPlaceName)
        .filterNotNull()
        .any { normalizeJournalSearchQuery(it).contains(normalizedQuery) }
}
