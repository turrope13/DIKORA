package ru.dikora.app.ui.theme

import org.junit.Assert.*
import org.junit.Test

class DikoraContainerPolicyTest {
    @Test fun narrowContainersStackRegardlessOfDeviceWidth() {
        assertTrue(stackDikoraSection(280f, 1f))
        assertTrue(stackDikoraSection(359f, 1f))
        assertFalse(stackDikoraSection(360f, 1f))
    }

    @Test fun largeOrInvalidFontScalePrioritizesText() {
        for (scale in listOf(1.3f, 2f, 0f, -1f, Float.NaN, Float.POSITIVE_INFINITY)) {
            assertTrue(stackDikoraSection(500f, scale))
            assertFalse(showDikoraContainerIllustration(500f, scale))
        }
    }

    @Test fun decorationRequiresFiniteRoomAndNormalText() {
        assertFalse(showDikoraContainerIllustration(399f, 1f))
        assertTrue(showDikoraContainerIllustration(400f, 1f))
        for (width in listOf(0f, -1f, Float.NaN, Float.POSITIVE_INFINITY)) {
            assertTrue(stackDikoraSection(width, 1f))
            assertFalse(showDikoraContainerIllustration(width, 1f))
        }
    }
}
