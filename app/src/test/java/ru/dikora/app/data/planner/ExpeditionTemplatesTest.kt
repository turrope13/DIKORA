package ru.dikora.app.data.planner
import org.junit.Assert.*
import org.junit.Test
class ExpeditionTemplatesTest {
    @Test fun allTemplatesHaveValidDurationAndChecklist() {
        ExpeditionTemplate.entries.forEach { template ->
            assertTrue(template.minutes in 1..525600)
            val entries = template.newChecklist()
            assertEquals(template.tasks.size + template.items.size, entries.size)
            assertTrue(entries.all { it.title.isNotBlank() && !it.isCompleted })
            assertEquals(entries.size, entries.map { it.id }.distinct().size)
        }
    }
    @Test fun repeatedTemplatesCreateIndependentEntries() {
        val template = ExpeditionTemplate.FISHING
        assertTrue(template.newChecklist().map { it.id }.intersect(template.newChecklist().map { it.id }.toSet()).isEmpty())
    }
    @Test fun checklistPreservesTaskAndEquipmentKinds() {
        val template = ExpeditionTemplate.EXPEDITION
        assertEquals(template.tasks.size, template.newChecklist().count { it.kind == PlannerChecklistKind.TASK })
        assertEquals(template.items.size, template.newChecklist().count { it.kind == PlannerChecklistKind.REQUIRED_ITEM })
    }
}
