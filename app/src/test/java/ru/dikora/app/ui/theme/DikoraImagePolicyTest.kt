package ru.dikora.app.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class DikoraImagePolicyTest {
    @Test fun smallImageUnchanged() = assertEquals(1, dikoraImageSampleSize(800, 600))
    @Test fun largeImageReduced() = assertEquals(4, dikoraImageSampleSize(6000, 4000))
    @Test fun portraitImageReduced() = assertEquals(2, dikoraImageSampleSize(1000, 3000))
    @Test fun invalidDimensionsSafe() = assertEquals(1, dikoraImageSampleSize(0, -1))
    @Test fun oddDimensionsBounded() = assertEquals(4, dikoraImageSampleSize(3201, 2000))
}
