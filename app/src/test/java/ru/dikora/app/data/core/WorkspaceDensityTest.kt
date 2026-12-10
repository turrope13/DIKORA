package ru.dikora.app.data.core
import org.junit.Assert.*
import org.junit.Test
class WorkspaceDensityTest {
    @Test fun unknownDensityDefaultsToStandard() {
        assertEquals(WorkspaceDensity.STANDARD, decodeWorkspaceDensity(null))
        assertEquals(WorkspaceDensity.STANDARD, decodeWorkspaceDensity("unknown"))
    }
    @Test fun allDensitiesRoundTrip() {
        WorkspaceDensity.entries.forEach { assertEquals(it, decodeWorkspaceDensity(it.name)) }
    }
    @Test fun minimumTargetsRemainAccessible() {
        assertTrue(WorkspaceDensity.entries.all { it.minimumHeight >= 48 })
        assertTrue(WorkspaceDensity.COMFORT.minimumHeight > WorkspaceDensity.STANDARD.minimumHeight)
    }
}
