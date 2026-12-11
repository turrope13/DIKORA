package ru.dikora.app.ui.theme

import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

internal const val DIKORA_IMAGE_MAX_EDGE = 1600
internal const val KNOWLEDGE_THUMBNAIL_EDGE = 512
internal const val KNOWLEDGE_READER_IMAGE_EDGE = 1024

/** All bundled images, including gallery images, share a bounded decoding policy. */
internal fun boundedDikoraImageEdge(requested: Int): Int =
    requested.coerceIn(1, DIKORA_IMAGE_MAX_EDGE)

internal fun dikoraDecodedImageFits(width: Int, height: Int, allocationBytes: Int, maxEdge: Int): Boolean =
    width > 0 && height > 0 && maxOf(width, height) <= boundedDikoraImageEdge(maxEdge) &&
        allocationBytes > 0 && allocationBytes.toLong() <= boundedDikoraImageEdge(maxEdge).toLong() * boundedDikoraImageEdge(maxEdge) * 4

/** Choose a power-of-two sample without overflowing on extreme encoded dimensions. */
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
