package ru.dikora.app.data.journal

import java.time.YearMonth
import org.junit.Assert.*
import org.junit.Test

class PersonalAchievementsTest {
    private fun stats(completed: Int, months: Int) = JournalStatistics(
        completed, completed, emptyMap(),
        (0 until months).associate { YearMonth.of(2025, 1).plusMonths(it.toLong()) to 1 },
        0L, 0, emptyList()
    )

    @Test fun emptyHistoryHasNoAchievements() {
        assertTrue(journalMilestones(stats(0, 0)).all { !it.achieved && it.fraction == 0f })
    }

    @Test fun exactThresholdsUnlockMilestones() {
        val entries = journalMilestones(stats(5, 3)).associateBy { it.milestone }
        assertTrue(entries.getValue(JournalMilestone.FIVE_OUTINGS).achieved)
        assertTrue(entries.getValue(JournalMilestone.THREE_MONTHS).achieved)
        assertFalse(entries.getValue(JournalMilestone.TWENTY_OUTINGS).achieved)
    }

    @Test fun progressIsBoundedAfterExceedingTargets() {
        assertTrue(journalMilestones(stats(100, 24)).all { it.achieved && it.fraction == 1f })
    }
}
