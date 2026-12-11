package ru.dikora.app.ui.theme

import org.junit.Assert.*
import org.junit.Test

class DikoraLayoutPolicyTest {
    @Test fun smallScreensAndLargeTextUseStackedHeaders() {
        assertTrue(preferStackedDikoraContent(320, 1f))
        assertTrue(preferStackedDikoraContent(420, 1.3f))
        assertTrue(preferStackedDikoraContent(420, 2f))
        assertFalse(preferStackedDikoraContent(420, 1f))
    }

    @Test fun statusPanelUsesActualCardWidthRatherThanDeviceWidth() {
        assertTrue(preferStackedStatusPanel(279f, 1f))
        assertFalse(preferStackedStatusPanel(280f, 1f))
        assertTrue(preferStackedStatusPanel(210f, 1f))
        assertTrue(preferStackedStatusPanel(500f, 1.3f))
    }

    @Test fun invalidStatusPanelDimensionsFailToReadableLayout() {
        for (width in listOf(Float.NaN, Float.POSITIVE_INFINITY, -1f, 0f)) {
            assertTrue(preferStackedStatusPanel(width, 1f))
        }
        for (scale in listOf(Float.NaN, Float.POSITIVE_INFINITY, -1f, 0f)) {
            assertTrue(preferStackedStatusPanel(400f, scale))
        }
    }

    @Test fun illustrationsYieldSpaceToText() {
        assertFalse(showDikoraBannerIllustration(320, 1f))
        assertFalse(showDikoraBannerIllustration(420, 1.5f))
        assertTrue(showDikoraBannerIllustration(420, 1f))
    }
}
