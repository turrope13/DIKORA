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

    @Test fun invalidCoverageAndImportDatesCannotBeRewritten() {
        rejectWithoutRewrite(validIndex().apply { setProperty("entry.0.imported", "0") })
        rejectWithoutRewrite(validIndex().apply { setProperty("entry.0.minLat", "10") })
        for (minLat in listOf("NaN", "91", "70")) {
            rejectWithoutRewrite(validIndex().apply {
                setProperty("entry.0.minLat", minLat)
                setProperty("entry.0.maxLat", "60")
                setProperty("entry.0.minLon", "20")
                setProperty("entry.0.maxLon", "40")
            })
        }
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
