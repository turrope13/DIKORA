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

    @Test fun decodeEdgeIsBoundedForEveryCaller() {
        assertEquals(1, boundedDikoraImageEdge(Int.MIN_VALUE))
        assertEquals(512, boundedDikoraImageEdge(KNOWLEDGE_THUMBNAIL_EDGE))
        assertEquals(1024, boundedDikoraImageEdge(KNOWLEDGE_READER_IMAGE_EDGE))
        assertEquals(1600, boundedDikoraImageEdge(Int.MAX_VALUE))
    }

    @Test fun actualDecodedDimensionsAndAllocationMustFit() {
        assertTrue(dikoraDecodedImageFits(512, 384, 512 * 384 * 4, KNOWLEDGE_THUMBNAIL_EDGE))
        assertTrue(dikoraDecodedImageFits(1600, 1600, 1600 * 1600 * 4, Int.MAX_VALUE))
        assertTrue(!dikoraDecodedImageFits(513, 384, 512 * 384 * 4, KNOWLEDGE_THUMBNAIL_EDGE))
        assertTrue(!dikoraDecodedImageFits(1, 1, Int.MAX_VALUE, 1600))
        assertTrue(!dikoraDecodedImageFits(0, 1, 4, 512))
        assertTrue(!dikoraDecodedImageFits(1, 1, 0, 512))
    }

    @Test fun thumbnailAllocationUsesItsOwnBudget() {
        assertTrue(dikoraDecodedImageFits(512, 512, 512 * 512 * 4, KNOWLEDGE_THUMBNAIL_EDGE))
        assertTrue(!dikoraDecodedImageFits(512, 512, 512 * 512 * 4 + 1, KNOWLEDGE_THUMBNAIL_EDGE))
    }

    @Test fun knowledgePreviewAndGalleryHaveSeparateDecodeBudgets() {
        assertEquals(8, dikoraImageSampleSize(4000, 3000, KNOWLEDGE_THUMBNAIL_EDGE))
        assertEquals(4, dikoraImageSampleSize(4000, 3000, KNOWLEDGE_READER_IMAGE_EDGE))
        assertEquals(4, dikoraImageSampleSize(4000, 3000, DIKORA_IMAGE_MAX_EDGE))
        assertEquals(1 shl 30, dikoraImageSampleSize(Int.MAX_VALUE, 1, 1))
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
