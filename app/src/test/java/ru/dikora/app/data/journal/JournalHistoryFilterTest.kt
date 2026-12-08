package ru.dikora.app.data.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class JournalHistoryFilterTest {
    private val zone = ZoneId.of("Europe/Helsinki")
    private val today = LocalDate.of(2026, 12, 5)

    @Test
    fun searchIgnoresCaseAndMatchesRussianTextInAllRequestedFields() {
        val title = outing("Зимняя ЩУКА")
        val note = outing("Выезд", note = "Заметка: ЛЁД")
        val finalComment = outing("Выезд", finalComment = "ИТОГ — отличный клёв")
        val place = outing("Выезд", place = "Озеро Саймаа")

        assertTrue(matchesJournalOutingSearch(title, "щука"))
        assertTrue(matchesJournalOutingSearch(note, "лёд"))
        assertTrue(matchesJournalOutingSearch(finalComment, "ОТЛИЧНЫЙ КЛЁВ"))
        assertTrue(matchesJournalOutingSearch(place, "саймаа"))
        assertFalse(matchesJournalOutingSearch(title, "охота"))
    }

    @Test
    fun searchMatchesOnlyExplicitlyAssociatedPlaceNames() {
        val linked = outing("Выезд у воды")
        val unrelated = outing("Обычный выезд", startedAt = millis(today.minusDays(1)))

        assertTrue(matchesJournalOutingSearch(linked, "Саймаа", "Озеро Саймаа"))
        assertEquals(
            listOf(linked),
            filterJournalOutings(
                listOf(linked, unrelated), null, "саймаа", null, zone,
                relatedPlaceNames = mapOf(linked.id to "Озеро Саймаа")
            )
        )
        assertEquals(listOf(linked, unrelated), filterJournalOutings(listOf(linked, unrelated), null, "", null, zone))
    }

    @Test
    fun searchCombinesWithKindFilterWithoutChangingSourceRecords() {
        val fishing = outing("Утро у озера", kind = OutingKind.FISHING, note = "Щука")
        val hunting = outing("Утро у озера", kind = OutingKind.HUNTING, note = "Щука")
        val otherFishing = outing("Вечер", kind = OutingKind.FISHING, note = "Окунь")
        val source = listOf(fishing, hunting, otherFishing)
        val before = source.toList()

        val result = filterJournalOutings(source, OutingKind.FISHING, "ЩУКА", null, zone)

        assertEquals(listOf(fishing), result)
        assertEquals(before, source)
    }

    @Test
    fun currentMonthUsesLocalCalendarDates() {
        val range = validRange(JournalHistoryPeriod.CURRENT_MONTH)!!

        assertEquals(LocalDate.of(2026, 12, 1), range.start)
        assertEquals(LocalDate.of(2026, 12, 31), range.endInclusive)
        val inside = outing("Начало месяца", startedAt = millis(LocalDate.of(2026, 12, 1)))
        val outside = outing("Предыдущий месяц", startedAt = millis(LocalDate.of(2026, 11, 30)))
        assertEquals(listOf(inside), filterJournalOutings(listOf(inside, outside), null, "", range, zone))
    }

    @Test
    fun lastThirtyDaysIncludesTodayAndThePreviousTwentyNineLocalDates() {
        val range = validRange(JournalHistoryPeriod.LAST_30_DAYS)!!

        assertEquals(LocalDate.of(2026, 11, 6), range.start)
        assertEquals(today, range.endInclusive)
        val firstIncluded = outing("First included", startedAt = millis(range.start))
        val todayOuting = outing("Today", startedAt = millis(today))
        val excluded = outing("Too old", startedAt = millis(range.start.minusDays(1)))
        assertEquals(
            listOf(firstIncluded, todayOuting),
            filterJournalOutings(listOf(firstIncluded, todayOuting, excluded), null, "", range, zone)
        )
    }

    @Test
    fun currentYearUsesLocalCalendarYear() {
        val range = validRange(JournalHistoryPeriod.CURRENT_YEAR)!!

        assertEquals(LocalDate.of(2026, 1, 1), range.start)
        assertEquals(LocalDate.of(2026, 12, 31), range.endInclusive)
        val firstDay = outing("First day", startedAt = millis(range.start))
        val lastDay = outing("Last day", startedAt = millis(range.endInclusive))
        val previousYear = outing("Previous year", startedAt = millis(range.start.minusDays(1)))
        assertEquals(
            listOf(firstDay, lastDay),
            filterJournalOutings(listOf(firstDay, lastDay, previousYear), null, "", range, zone)
        )
    }

    @Test
    fun customRangeIncludesBothBoundaries() {
        val start = LocalDate.of(2026, 11, 20)
        val end = LocalDate.of(2026, 11, 22)
        val range = validRange(JournalHistoryPeriod.CUSTOM, start, end)!!
        val before = outing("Before", startedAt = millis(start.minusDays(1)))
        val first = outing("Start", startedAt = millis(start))
        val last = outing("End", startedAt = millis(end))
        val after = outing("After", startedAt = millis(end.plusDays(1)))

        assertEquals(
            listOf(first, last),
            filterJournalOutings(listOf(before, first, last, after), null, "", range, zone)
        )
    }

    @Test
    fun customRangeRejectsMissingOrReversedDates() {
        val missing = resolveJournalDateRange(JournalHistoryPeriod.CUSTOM, today)
        val reversed = resolveJournalDateRange(
            JournalHistoryPeriod.CUSTOM,
            today,
            customStart = today,
            customEnd = today.minusDays(1)
        )

        assertTrue(missing is JournalDateRangeResolution.Invalid)
        assertTrue(reversed is JournalDateRangeResolution.Invalid)
        assertTrue((reversed as JournalDateRangeResolution.Invalid).message.contains("раньше"))
    }

    @Test
    fun allDatesAndNoFiltersRestoreTheFullHistory() {
        val records = listOf(
            outing("Рыбалка", kind = OutingKind.FISHING),
            outing("Охота", kind = OutingKind.HUNTING)
        )
        val allDates = validRange(JournalHistoryPeriod.ALL_DATES)

        assertEquals(null, allDates)
        assertEquals(records, filterJournalOutings(records, null, "", null, zone))
    }

    private fun validRange(
        period: JournalHistoryPeriod,
        customStart: LocalDate? = null,
        customEnd: LocalDate? = null
    ): InclusiveJournalDateRange? = when (val result = resolveJournalDateRange(period, today, customStart, customEnd)) {
        is JournalDateRangeResolution.Valid -> result.range
        is JournalDateRangeResolution.Invalid -> error(result.message)
    }

    private fun millis(date: LocalDate): Long = date.atStartOfDay(zone).toInstant().toEpochMilli()

    private fun outing(
        title: String,
        kind: OutingKind = OutingKind.FISHING,
        note: String? = null,
        finalComment: String? = null,
        place: String? = null,
        startedAt: Long = millis(today)
    ) = OutingEntity(
        id = title + (note ?: "") + (finalComment ?: "") + (place ?: "") + startedAt,
        kind = kind,
        title = title,
        startedAt = startedAt,
        note = note,
        finalComment = finalComment,
        place = place
    )
}
