package ru.dikora.app.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class DikoraGridPolicyTest {
    @Test fun normalPhoneUsesThreeHomeColumns() = assertEquals(3, dikoraGridColumns(360f, 1f, 3))
    @Test fun narrowPhoneUsesTwoColumns() = assertEquals(2, dikoraGridColumns(300f, 1f, 3))
    @Test fun largeTextUsesOneColumn() = assertEquals(1, dikoraGridColumns(360f, 2f, 3))
    @Test fun catalogLimitsColumns() = assertEquals(2, dikoraGridColumns(800f, 1f, 2))
    @Test fun invalidWidthFallsBackToOneColumn() {
        listOf(Float.NaN, Float.POSITIVE_INFINITY, -1f, 0f).forEach { assertEquals(1, dikoraGridColumns(it, 1f, 3)) }
    }
    @Test fun invalidFontScaleFallsBackToOneColumn() {
        listOf(Float.NaN, Float.POSITIVE_INFINITY, -1f, 0f).forEach { assertEquals(1, dikoraGridColumns(800f, it, 3)) }
    }
}
