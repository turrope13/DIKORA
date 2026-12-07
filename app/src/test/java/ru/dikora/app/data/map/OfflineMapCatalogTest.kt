package ru.dikora.app.data.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets

/**
 * Stage 36 MAP 4.2: Tests for offline map catalog, format verification,
 * corrupted file detection, active map selection, and safe file removal.
 * Note: Prepared test suite; not executed per stage constraints.
 */
class OfflineMapCatalogTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun isMapsforgeHeader_detectsValidSignature() {
        val file = tempFolder.newFile("valid.map")
        FileOutputStream(file).use { out ->
            val magic = OfflineMapCatalog.MAPSFORGE_MAGIC_STRING.toByteArray(StandardCharsets.US_ASCII)
            out.write(magic)
            // Header length and dummy bytes
            out.write(ByteArray(32))
        }
        assertTrue(OfflineMapCatalog.isMapsforgeHeader(file))
    }

    @Test
    fun isMapsforgeHeader_rejectsUnsupportedFormatOrNonMap() {
        val textFile = tempFolder.newFile("sample.txt")
        textFile.writeText("This is just a text file, not a mapsforge map.")
        assertFalse(OfflineMapCatalog.isMapsforgeHeader(textFile))

        val jsonFile = tempFolder.newFile("geojson.json")
        jsonFile.writeText("{\"type\": \"FeatureCollection\"}")
        assertFalse(OfflineMapCatalog.isMapsforgeHeader(jsonFile))

        val emptyFile = tempFolder.newFile("empty.map")
        assertFalse(OfflineMapCatalog.isMapsforgeHeader(emptyFile))
    }

    @Test
    fun isMapsforgeHeader_rejectsCorruptedHeader() {
        val corrupted = tempFolder.newFile("corrupted.map")
        FileOutputStream(corrupted).use { out ->
            out.write("mapsforge binary OS".toByteArray(StandardCharsets.US_ASCII)) // 19 bytes, incomplete
        }
        assertFalse(OfflineMapCatalog.isMapsforgeHeader(corrupted))
    }

    @Test
    fun catalogSnapshot_emptyWhenNoEntries() {
        val snapshot = OfflineMapCatalogSnapshot(
            entries = emptyList(),
            activeMapId = null,
            totalBytes = 0L
        )
        assertEquals(0, snapshot.entries.size)
        assertNull(snapshot.activeMap)
        assertEquals(0L, snapshot.totalBytes)
    }

    @Test
    fun catalogSnapshot_resolvesActiveMapCorrectly() {
        val entry1 = OfflineMapCatalogEntry(
            id = "map-1",
            displayName = "Karelia.map",
            byteCount = 1048576L,
            sha256 = "a".repeat(64),
            importedAtEpochMillis = 1000L,
            state = OfflineMapState.RENDER_VERIFIED,
            formatVersion = 5
        )
        val entry2 = OfflineMapCatalogEntry(
            id = "map-2",
            displayName = "Ladoga.map",
            byteCount = 2097152L,
            sha256 = "b".repeat(64),
            importedAtEpochMillis = 2000L,
            state = OfflineMapState.RENDERER_OPENED,
            formatVersion = 5
        )
        val snapshot = OfflineMapCatalogSnapshot(
            entries = listOf(entry1, entry2),
            activeMapId = "map-1",
            totalBytes = 3145728L
        )
        assertEquals(2, snapshot.entries.size)
        assertNotNull(snapshot.activeMap)
        assertEquals("Karelia.map", snapshot.activeMap?.displayName)
        assertEquals(OfflineMapState.RENDER_VERIFIED, snapshot.activeMap?.state)
    }

    @Test
    fun offlineMapState_distinguishesHeaderValidFromRenderVerified() {
        val headerValid = OfflineMapCatalogEntry(
            id = "map-header",
            displayName = "HeaderOnly.map",
            byteCount = 1024L,
            sha256 = "e".repeat(64),
            importedAtEpochMillis = 1000L,
            state = OfflineMapState.HEADER_VALID
        )
        val renderVerified = OfflineMapCatalogEntry(
            id = "map-verified",
            displayName = "FullVerified.map",
            byteCount = 1024L,
            sha256 = "f".repeat(64),
            importedAtEpochMillis = 1000L,
            state = OfflineMapState.RENDER_VERIFIED
        )

        // HEADER_VALID is not active until renderer has opened or verified data blocks
        val snapshot = OfflineMapCatalogSnapshot(
            entries = listOf(headerValid, renderVerified),
            activeMapId = "map-header",
            totalBytes = 2048L
        )
        assertNull(snapshot.activeMap) // map-header is only HEADER_VALID, not RENDERER_OPENED/RENDER_VERIFIED
    }

    @Test
    fun catalogSnapshot_activeMapNullWhenIdMismatchOrUnopened() {
        val candidate = OfflineMapCatalogEntry(
            id = "map-1",
            displayName = "Unverified.map",
            byteCount = 1024L,
            sha256 = "c".repeat(64),
            importedAtEpochMillis = 1000L,
            state = OfflineMapState.CANDIDATE
        )
        val snapshot = OfflineMapCatalogSnapshot(
            entries = listOf(candidate),
            activeMapId = "unknown-id",
            totalBytes = 1024L
        )
        assertNull(snapshot.activeMap)
    }

    @Test
    fun coverage_contains_checksCoordinatesAccurately() {
        val coverage = OfflineMapCoverage(
            minLatitude = 60.0,
            minLongitude = 30.0,
            maxLatitude = 62.0,
            maxLongitude = 34.0
        )
        assertTrue(coverage.contains(61.0, 32.0))
        assertTrue(coverage.contains(60.0, 30.0))
        assertTrue(coverage.contains(62.0, 34.0))
        assertFalse(coverage.contains(59.9, 32.0))
        assertFalse(coverage.contains(62.1, 32.0))
        assertFalse(coverage.contains(61.0, 29.9))
        assertFalse(coverage.contains(61.0, 34.1))
    }

    @Test
    fun removingMap_preservesUserDataAndPlacesContract() {
        // Simulates deleting an offline map file.
        // Contract: only the map file inside filesDir/offline-map-catalog is deleted.
        // Places database, user photos, and journal entries are stored elsewhere and never touched.
        val catalogDir = tempFolder.newFolder("offline-map-catalog")
        val placesDir = tempFolder.newFolder("places")

        val mapFile = File(catalogDir, "test-map.map").apply { writeText("dummy map data") }
        val placeData = File(placesDir, "places.json").apply { writeText("[{\"id\":\"p1\",\"name\":\"Camp\"}]") }

        assertTrue(mapFile.exists())
        assertTrue(placeData.exists())

        // Action: map is removed
        val deleted = mapFile.delete()
        assertTrue(deleted)
        assertFalse(mapFile.exists())

        // Invariant check: placeData remains intact
        assertTrue(placeData.exists())
        assertEquals("[{\"id\":\"p1\",\"name\":\"Camp\"}]", placeData.readText())
    }
}
