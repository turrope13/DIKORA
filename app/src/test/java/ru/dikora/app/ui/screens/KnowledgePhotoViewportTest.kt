package ru.dikora.app.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class KnowledgePhotoViewportTest {
    @Test fun zoomIsBoundedAndInvalidGesturesAreIgnored() {
        assertEquals(4f, boundedKnowledgePhotoZoom(2f, 5f), 0f)
        assertEquals(1f, boundedKnowledgePhotoZoom(2f, .1f), 0f)
        assertEquals(2f, boundedKnowledgePhotoZoom(2f, Float.NaN), 0f)
        assertEquals(1f, boundedKnowledgePhotoZoom(Float.NaN, -1f), 0f)
    }

    @Test fun panIsLimitedByViewportAndZoom() {
        assertEquals(150f, boundedKnowledgePhotoPan(1000f, 300, 2f), 0f)
        assertEquals(-150f, boundedKnowledgePhotoPan(-1000f, 300, 2f), 0f)
        assertEquals(50f, boundedKnowledgePhotoPan(50f, 300, 2f), 0f)
        assertEquals(0f, boundedKnowledgePhotoPan(100f, 300, 1f), 0f)
    }

    @Test fun resizeAndInvalidValuesCannotLeaveUnboundedOffsets() {
        assertEquals(100f, boundedKnowledgePhotoPan(200f, 200, 2f), 0f)
        assertEquals(0f, boundedKnowledgePhotoPan(Float.POSITIVE_INFINITY, 300, 2f), 0f)
        assertEquals(0f, boundedKnowledgePhotoPan(100f, 0, 3f), 0f)
        assertEquals(0f, boundedKnowledgePhotoPan(100f, 300, Float.NaN), 0f)
    }
}
