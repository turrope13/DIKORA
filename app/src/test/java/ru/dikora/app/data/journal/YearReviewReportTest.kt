package ru.dikora.app.data.journal

import org.junit.Assert.*
import org.junit.Test

class YearReviewReportTest {
    private val review = YearReview(2026, JournalStatistics(
        2, 1, emptyMap(), emptyMap(), 7L, 2,
        listOf(JournalSpeciesStatistics("PRIVATE_SPECIES", 7L, 1))
    ), listOf(2) + List(11) { 0 })

    @Test fun reportContainsAggregatesButNotSpeciesDetails() {
        val report = formatYearReviewReport(review, true)
        assertTrue(report.contains("Год: 2026"))
        assertTrue(report.contains("Записанный улов: 7"))
        assertTrue(report.contains("Записи без корректного количества: 2"))
        assertFalse(report.contains("PRIVATE_SPECIES"))
    }

    @Test fun unavailableCatchIsNotReportedAsZeroOrKnown() {
        val report = formatYearReviewReport(review, false)
        assertTrue(report.contains("Данные улова недоступны"))
        assertFalse(report.contains("Записанный улов:"))
        assertFalse(report.contains("Записи без корректного количества:"))
    }

    @Test fun excludedWrongKindResultsAreDisclosedOnlyWhenAvailable() {
        val updated = review.copy(statistics = review.statistics.copy(excludedFishingResults = 3))
        assertTrue(formatYearReviewReport(updated, true).contains("Исключённые записи улова в выездах другого типа: 3"))
        assertTrue(formatYearReviewCsv(updated, true).contains("excluded_wrong_outing_kind,,3"))
        assertFalse(formatYearReviewCsv(updated, false).contains("excluded_wrong_outing_kind"))
    }

    @Test fun reportDisclosesRejectedIdentitiesWithoutLeakingIdentifiers() {
        val updated = review.copy(statistics = review.statistics.copy(excludedOutingIdentities = 2, excludedEventIdentities = 3))
        assertTrue(formatYearReviewReport(updated, true).contains("Исключено идентификаторов событий: 3"))
        assertTrue(formatYearReviewCsv(updated, true).contains("excluded_outing_identities,,2"))
        assertTrue(formatYearReviewCsv(updated, true).contains("excluded_event_identities,,3"))
        assertFalse(formatYearReviewCsv(updated, false).contains("excluded_event_identities"))
    }

    @Test fun allTwelveMonthsAreIncluded() {
        val report = formatYearReviewReport(review, true)
        assertTrue(report.contains("01: 2"))
        assertTrue(report.contains("12: 0"))
        assertEquals(12, report.lineSequence().count { it.matches(Regex("[0-9]{2}: [0-9]+")) })
    }
}
