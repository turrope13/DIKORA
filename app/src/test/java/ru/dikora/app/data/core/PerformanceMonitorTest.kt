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
    @Test fun invalidOperationDoesNotExecuteWork() {
        val monitor = PerformanceMonitor()
        var executed = false
        val failure = runCatching { monitor.measure(" ") { executed = true } }
        assertTrue(failure.exceptionOrNull() is IllegalArgumentException)
        assertFalse(executed)
        assertTrue(monitor.snapshot().isEmpty())
    }
    @Test fun preservesOriginalException() {
        val monitor = PerformanceMonitor()
        val original = IllegalStateException("test")
        val failure = runCatching { monitor.measure("test") { throw original } }
        assertSame(original, failure.exceptionOrNull())
        assertEquals(1, monitor.snapshot().size)
    }
    @Test fun clearRemovesSamples() {
        val monitor = PerformanceMonitor()
        monitor.record("test", 0)
        monitor.clear()
        assertTrue(monitor.snapshot().isEmpty())
    }
}
