package ru.dikora.app.data.journal

enum class JournalMilestone(val target: Int, val label: String) {
    FIRST_OUTING(1, "Первый завершённый выезд"),
    FIVE_OUTINGS(5, "Пять завершённых выездов"),
    TWENTY_OUTINGS(20, "Двадцать завершённых выездов"),
    THREE_MONTHS(3, "Три месяца с выездами"),
    TWELVE_MONTHS(12, "Двенадцать месяцев с выездами")
}

data class JournalMilestoneProgress(val milestone: JournalMilestone, val count: Int) {
    val achieved get() = count >= milestone.target
    val fraction get() = (count.toFloat() / milestone.target).coerceIn(0f, 1f)
}

fun journalMilestones(stats: JournalStatistics): List<JournalMilestoneProgress> =
    JournalMilestone.entries.map { milestone ->
        val count = when (milestone) {
            JournalMilestone.FIRST_OUTING, JournalMilestone.FIVE_OUTINGS, JournalMilestone.TWENTY_OUTINGS -> stats.completedOutings
            JournalMilestone.THREE_MONTHS, JournalMilestone.TWELVE_MONTHS -> stats.outingsByMonth.size
        }
        JournalMilestoneProgress(milestone, count.coerceAtLeast(0))
    }
