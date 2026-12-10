package ru.dikora.app.data.core

data class PerformanceSample(val operation: String, val elapsedMillis: Long)

class PerformanceMonitor(private val capacity: Int = 64) {
    init { require(capacity > 0) }
    private val samples = ArrayDeque<PerformanceSample>()
    @Synchronized fun record(operation: String, elapsedMillis: Long) {
        require(operation.isNotBlank() && elapsedMillis >= 0)
        if (samples.size == capacity) samples.removeFirst()
        samples.addLast(PerformanceSample(operation, elapsedMillis))
    }
    @Synchronized fun snapshot(): List<PerformanceSample> = samples.toList()
    @Synchronized fun clear() = samples.clear()
    fun <T> measure(operation: String, block: () -> T): T {
        require(operation.isNotBlank())
        val start = System.nanoTime()
        try { return block() }
        finally { record(operation, ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(0)) }
    }
    suspend fun <T> measureSuspending(operation: String, block: suspend () -> T): T {
        require(operation.isNotBlank())
        val start = System.nanoTime()
        try { return block() }
        finally { record(operation, ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(0)) }
    }
    companion object { val session = PerformanceMonitor() }
}
