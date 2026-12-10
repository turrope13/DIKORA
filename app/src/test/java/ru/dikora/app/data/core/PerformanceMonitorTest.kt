package ru.dikora.app.data.core
import org.junit.Assert.*
import org.junit.Test
class PerformanceMonitorTest {
    @Test fun retainsNewestSamples() {
        val monitor = PerformanceMonitor(2)
        monitor.record("a", 1)
        monitor.record("b", 2)
        monitor.record("c", 3)
        assertEquals(listOf("b", "c"), monitor.snapshot().map { it.operation })
    }
    @Test fun measureReturnsResult() {
        val monitor = PerformanceMonitor()
        assertEquals(42, monitor.measure("test") { 42 })
        assertTrue(monitor.snapshot().single().elapsedMillis >= 0)
    }
    @Test fun clearRemovesSamples() {
        val monitor = PerformanceMonitor()
        monitor.record("test", 0)
        monitor.clear()
        assertTrue(monitor.snapshot().isEmpty())
    }
}
