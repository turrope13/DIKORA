package ru.dikora.app.data.ai

import org.junit.Assert.assertEquals
import org.junit.Test

class AiRecordedCatchTest {
    @Test fun onlyExplicitFishingCountsAreIncluded() {
        assertEquals(3, recordedFishCount(mapOf("eventType" to "FISHING_RESULT", "fishCount" to "3")))
        assertEquals(0, recordedFishCount(mapOf("eventType" to "FISHING_RESULT", "fishSpecies" to "Окунь")))
        assertEquals(0, recordedFishCount(mapOf("eventType" to "FISHING_RESULT", "fishCount" to "-2")))
        assertEquals(0, recordedFishCount(mapOf("eventType" to "HUNT_OBSERVATION", "animalSpecies" to "Лось")))
    }
}
