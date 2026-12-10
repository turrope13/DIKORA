package ru.dikora.app.ui.theme

import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** Bound decoded decorative assets; full-resolution gallery uses its own loader. */
internal fun dikoraImageSampleSize(width: Int, height: Int, maxEdge: Int = 1600): Int {
    if (width <= 0 || height <= 0 || maxEdge <= 0) return 1
    val edge = maxOf(width, height).toLong()
    var sample = 1
    while ((edge + sample - 1) / sample > maxEdge && sample < (1 shl 30)) sample *= 2
    return sample
}

/** Shared bound across decorative assets and local photo cards. Cancellation releases the permit. */
internal class DikoraImageDecodeLimiter(parallelism: Int = 2) {
    private val permits = Semaphore(parallelism)
    suspend fun <T> run(block: () -> T): T = permits.withPermit(block)
}

internal val dikoraImageDecodeLimiter = DikoraImageDecodeLimiter()
