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

    @Test fun illustrationsYieldSpaceToText() {
        assertFalse(showDikoraBannerIllustration(320, 1f))
        assertFalse(showDikoraBannerIllustration(420, 1.5f))
        assertTrue(showDikoraBannerIllustration(420, 1f))
    }
}
