package ru.dikora.app.data.map

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Properties
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OfflineMapIndexIntegrityTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val root = File(context.filesDir, "offline-map-catalog").apply { mkdirs() }
    private val index = File(root, "catalog.properties")

    private fun validIndex(): Properties = Properties().apply {
        setProperty("count", "1")
        val id = UUID.randomUUID().toString()
        setProperty("entry.0.id", id)
        setProperty("entry.0.name", "test.map")
        setProperty("entry.0.bytes", "1")
        setProperty("entry.0.sha256", "a".repeat(64))
        setProperty("entry.0.imported", "1")
        setProperty("entry.0.state", "CANDIDATE")
        File(root, "$id.map").writeBytes(byteArrayOf(1))
    }

    private fun rejectWithoutRewrite(properties: Properties) = runBlocking {
        index.outputStream().use { properties.store(it, null) }
        val before = index.readBytes()
        val catalog = OfflineMapCatalog(context)
        assertTrue(runCatching { catalog.snapshot() }.isFailure)
        assertTrue(catalog.deactivate().isFailure)
        assertArrayEquals(before, index.readBytes())
    }

    @Test fun malformedRowCannotBeSilentlyDiscarded() {
        rejectWithoutRewrite(validIndex().apply { remove("entry.0.sha256") })
    }

    @Test fun truncatedCountCannotHideRows() {
        rejectWithoutRewrite(validIndex().apply { setProperty("count", "0") })
    }

    @Test fun duplicateIdentityCannotBeRewritten() {
        rejectWithoutRewrite(validIndex().apply {
            for (key in stringPropertyNames().filter { it.startsWith("entry.0.") }) {
                setProperty(key.replace("entry.0.", "entry.1."), getProperty(key))
            }
            setProperty("count", "2")
        })
    }

    @Test fun unsupportedStateAndDanglingSelectionAreRejected() {
        rejectWithoutRewrite(validIndex().apply { setProperty("entry.0.state", "UNKNOWN") })
        rejectWithoutRewrite(validIndex().apply { setProperty("activeMapId", UUID.randomUUID().toString()) })
    }

    @Test fun malformedCoverageCannotBeSilentlyDiscarded() {
        rejectWithoutRewrite(validIndex().apply { setProperty("entry.0.minLat", "60") })
        for (minLat in listOf("NaN", "91", "63")) {
            rejectWithoutRewrite(validIndex().apply {
                setProperty("entry.0.minLat", minLat)
                setProperty("entry.0.minLon", "30")
                setProperty("entry.0.maxLat", "62")
                setProperty("entry.0.maxLon", "34")
            })
        }
    }

    @Test fun malformedOptionalMetadataIsRejectedWithoutRewrite() {
        for ((key, value) in listOf("formatVersion" to "6", "formatVersion" to "broken",
            "mapDate" to "broken", "imported" to "0")) {
            rejectWithoutRewrite(validIndex().apply { setProperty("entry.0.$key", value) })
        }
    }

    @Test fun validCoverageAndVersionSurviveIndexRewrite() = runBlocking {
        val properties = validIndex().apply {
            setProperty("entry.0.minLat", "60")
            setProperty("entry.0.minLon", "30")
            setProperty("entry.0.maxLat", "62")
            setProperty("entry.0.maxLon", "34")
            setProperty("entry.0.formatVersion", "5")
        }
        index.outputStream().use { properties.store(it, null) }
        val catalog = OfflineMapCatalog(context)
        val before = catalog.snapshot().entries.single()
        assertEquals(OfflineMapCoverage(60.0, 30.0, 62.0, 34.0), before.coverage)
        assertEquals(5, before.formatVersion)
        assertTrue(catalog.deactivate().isSuccess)
        assertEquals(before, catalog.snapshot().entries.single())
    }

    @Test fun validIndexRemainsReadable() = runBlocking {
        val properties = validIndex()
        index.outputStream().use { properties.store(it, null) }
        val catalog = OfflineMapCatalog(context)
        assertEquals(1, catalog.snapshot().entries.size)
        assertTrue(catalog.deactivate().isSuccess)
        assertEquals(1, catalog.snapshot().entries.size)
    }
}
