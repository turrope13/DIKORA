package ru.dikora.app.data.backup

import java.io.Closeable

/**
 * In-process admission primitive. Non-blocking, no suspension while acquiring.
 * A writer lease covers its entire mutation, including confirmation and cleanup.
 * This is not a full app-wide barrier until every mutation path participates.
 */
internal class RestoreWriteBarrier {
    private val lock = Any()
    private var writers = 0
    private var exclusive = false

    internal data class State(val writers: Int, val exclusive: Boolean)
    internal fun state(): State = synchronized(lock) { State(writers, exclusive) }

    fun tryWriter(): Closeable? = synchronized(lock) {
        if (exclusive) return@synchronized null
        check(writers < Int.MAX_VALUE)
        writers++
        Lease(false)
    }

    /** Do not wait while holding other store locks. */
    fun tryExclusive(): Closeable? = synchronized(lock) {
        if (exclusive || writers != 0) return@synchronized null
        exclusive = true
        Lease(true)
    }

    private inner class Lease(private val isExclusive: Boolean) : Closeable {
        private var closed = false
        override fun close() = synchronized(lock) {
            if (closed) return@synchronized
            if (isExclusive) {
                check(exclusive)
                exclusive = false
            } else {
                check(writers > 0)
                writers--
            }
            closed = true
        }
    }
}

/** Pilot coverage only: no production restore code may acquire exclusive mode yet. */
internal object LocalRestoreWriteBarrier {
    val instance = RestoreWriteBarrier()
}
