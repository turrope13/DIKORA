package ru.dikora.app.data.search

/** Caller serializes access. Time is monotonic elapsed milliseconds, not a wall clock. */
internal class ExpiringSearchCache<T : Any>(private val ttlMillis: Long) {
    init { require(ttlMillis > 0) }
    private var entry: Pair<T, Long>? = null
    fun put(value: T, now: Long) { entry = value to now }
    fun get(now: Long): T? {
        val (value, savedAt) = entry ?: return null
        val age = now - savedAt
        if (now < savedAt || age < 0L || age >= ttlMillis) {
            clear()
            return null
        }
        return value
    }
    fun clear() { entry = null }
}
