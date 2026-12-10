package ru.dikora.app.data.core
import org.junit.Assert.*
import org.junit.Test
class SmartTasksTest {
    @Test fun noKnownTasks() { assertTrue(smartTasks(0,0,0,0,0).isEmpty()) }
    @Test fun unknownSourcesAreNotEmpty() { assertEquals(4, smartTasks(null,null,null,null,null).size) }
    @Test fun returnCheckComesFirst() {
        val tasks = smartTasks(2,1,3,4,5)
        assertEquals(SmartTask(SmartTaskKind.RETURN_CHECK,2), tasks.first())
        assertEquals(SmartTask(SmartTaskKind.GEAR_WORN,5), tasks.last())
    }
}
