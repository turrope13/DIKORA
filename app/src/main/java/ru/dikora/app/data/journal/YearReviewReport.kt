package ru.dikora.app.data.journal

/** Aggregate-only report; deliberately excludes titles, coordinates, notes and identifiers. */
fun formatYearReviewReport(review: YearReview, catchDataAvailable: Boolean): String = buildString {
    appendLine("DIKORA — годовой отчёт")
    appendLine("Год: ${review.year}")
    appendLine("Всего выездов: ${review.statistics.totalOutings}")
    appendLine("Завершено: ${review.statistics.completedOutings}")
    appendLine()
    appendLine("Выезды по месяцам:")
    review.monthlyCounts.forEachIndexed { index, count ->
        appendLine("${(index + 1).toString().padStart(2, '0')}: $count")
    }
    appendLine()
    if (catchDataAvailable) {
        appendLine("Записанный улов: ${review.statistics.recordedFishCount}")
        appendLine("Записи без корректного количества: ${review.statistics.fishingResultsWithoutValidCount}")
    } else {
        appendLine("Данные улова недоступны")
    }
    appendLine("Статистика по датам начала выездов; не оценка безопасности или успешности.")
}
