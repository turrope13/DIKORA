package ru.dikora.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.dikora.app.data.planner.PlannerJournalLaunch
import ru.dikora.app.data.planner.PlannerTripType

class PlannerJournalLaunchSaverTest {
    @Test
    fun roundTripPreservesContext() {
        for (type in PlannerTripType.entries) {
            for (place in listOf(null, "", "place-1")) {
                val launch = PlannerJournalLaunch("plan-1", "Выезд", type, place, place, "Цели", "Заметки")
                assertEquals(launch, decodePlannerJournalLaunch(encodePlannerJournalLaunch(launch)))
            }
        }
    }

    @Test
    fun invalidStateIsRejected() {
        assertNull(decodePlannerJournalLaunch(emptyList()))
        val launch = PlannerJournalLaunch("plan", "title", PlannerTripType.entries.first(), null, null)
        val invalid = encodePlannerJournalLaunch(launch).toMutableList()
        invalid[2] = "unknown"
        assertNull(decodePlannerJournalLaunch(invalid))
    }
}
