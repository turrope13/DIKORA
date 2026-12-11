package ru.dikora.app.data.journal

/** Aggregate-only report; deliberately excludes titles, coordinates, notes and identifiers. */
fun formatYearReviewReport(review: YearReview, catchDataAvailable: Boolean): String = buildString {
    appendLine("DIKORA — годовой отчёт")
    appendLine("Год: ${review.year}")
    appendLine("Всего выездов: ${review.statistics.totalOutings}")
    appendLine("Завершено: ${review.statistics.completedOutings}")
    if (review.statistics.excludedOutingIdentities > 0) appendLine("Исключено идентификаторов выездов: ${review.statistics.excludedOutingIdentities}")
    appendLine()
    appendLine("Выезды по месяцам:")
    review.monthlyCounts.forEachIndexed { index, count ->
        appendLine("${(index + 1).toString().padStart(2, '0')}: $count")
    }
    appendLine()
    if (catchDataAvailable) {
        if (review.statistics.excludedEventIdentities > 0) appendLine("Исключено идентификаторов событий: ${review.statistics.excludedEventIdentities}")
        appendLine("Записанный улов: ${review.statistics.recordedFishCount}")
        appendLine("Записи без корректного количества: ${review.statistics.fishingResultsWithoutValidCount}")
        if (review.statistics.excludedFishingResults > 0)
            appendLine("Исключённые записи улова в выездах другого типа: ${review.statistics.excludedFishingResults}")
    } else {
        appendLine("Данные улова недоступны")
    }
    appendLine("Статистика по датам начала выездов; не оценка безопасности или успешности.")
}

/** Stable machine-readable aggregate rows; no user-controlled text fields. */
fun formatYearReviewCsv(review: YearReview, catchDataAvailable: Boolean): String = buildString {
    append("year,metric,month,value\r\n")
    fun row(metric: String, month: String, value: String) {
        append("${review.year},$metric,$month,$value\r\n")
    }
    row("total_outings", "", review.statistics.totalOutings.toString())
    row("completed_outings", "", review.statistics.completedOutings.toString())
    review.monthlyCounts.forEachIndexed { index, count -> row("monthly_outings", (index + 1).toString(), count.toString()) }
    row("excluded_outing_identities", "", review.statistics.excludedOutingIdentities.toString())
    row("catch_data_available", "", if (catchDataAvailable) "1" else "0")
    if (catchDataAvailable) {
        row("excluded_event_identities", "", review.statistics.excludedEventIdentities.toString())
        row("recorded_fish_count", "", review.statistics.recordedFishCount.toString())
        row("invalid_count_entries", "", review.statistics.fishingResultsWithoutValidCount.toString())
        if (review.statistics.excludedFishingResults > 0)
            row("excluded_wrong_outing_kind", "", review.statistics.excludedFishingResults.toString())
    }
}
