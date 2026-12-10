package ru.dikora.app.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Test

class DikoraImagePolicyTest {
    @Test fun sharedDecoderLimitsParallelWorkAndReleasesPermitAfterFailure() = runBlocking {
        val limiter = DikoraImageDecodeLimiter(2)
        val active = AtomicInteger()
        val peak = AtomicInteger()
        withTimeout(5_000) {
            (1..12).map {
                async(Dispatchers.Default) {
                    limiter.run {
                        val count = active.incrementAndGet()
                        peak.updateAndGet { previous -> maxOf(previous, count) }
                        try { Thread.sleep(15) } finally { active.decrementAndGet() }
                    }
                }
            }.awaitAll()
        }
        assertTrue(peak.get() in 1..2)
        val failure = runCatching { limiter.run { error("decode failed") } }
        assertTrue(failure.isFailure)
        assertEquals("ok", withTimeout(1_000) { limiter.run { "ok" } })
    }

    @Test fun smallImageUnchanged() = assertEquals(1, dikoraImageSampleSize(800, 600))
    @Test fun largeImageReduced() = assertEquals(4, dikoraImageSampleSize(6000, 4000))
    @Test fun portraitImageReduced() = assertEquals(2, dikoraImageSampleSize(1000, 3000))
    @Test fun invalidDimensionsSafe() = assertEquals(1, dikoraImageSampleSize(0, -1))
    @Test fun oddDimensionsBounded() = assertEquals(4, dikoraImageSampleSize(3201, 2000))
    @Test fun categoryThumbnailAtLimitUnchanged() = assertEquals(1, dikoraImageSampleSize(512, 384, 512))
    @Test fun categoryThumbnailAboveLimitReduced() = assertEquals(2, dikoraImageSampleSize(513, 384, 512))
    @Test fun categoryThumbnailLargeLandscapeReduced() = assertEquals(8, dikoraImageSampleSize(4000, 3000, 512))
    @Test fun categoryThumbnailLargePortraitReduced() = assertEquals(8, dikoraImageSampleSize(3000, 4000, 512))
    @Test fun thumbnailAndDefaultUseDifferentSampling() {
        assertEquals(2, dikoraImageSampleSize(2400, 1600))
        assertEquals(8, dikoraImageSampleSize(2400, 1600, 512))
    }
}
