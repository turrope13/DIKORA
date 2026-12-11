package ru.dikora.app.data.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommunityProfileTest {
    @Test
    fun legacyGuestNameDisplaysNewBrandWithoutChangingStoredName() {
        val profile = CommunityProfile(displayName = "Гость DIKORA")

        assertEquals("Гость DIKORA", profile.displayName)
        assertEquals("Гость DALVETER", profile.visibleName)
        assertFalse(profile.hasCustomName)
    }

    @Test
    fun onlyAuthoredNamesCountTowardsProfileCompletion() {
        assertFalse(CommunityProfile().hasCustomName)
        assertFalse(CommunityProfile(displayName = " ").hasCustomName)
        val profile = CommunityProfile(displayName = "Наталья")
        assertEquals("Наталья", profile.visibleName)
        assertTrue(profile.hasCustomName)
    }
}
