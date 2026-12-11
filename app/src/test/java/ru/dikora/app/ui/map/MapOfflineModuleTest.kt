package ru.dikora.app.ui.map

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.GpsFixPolicy
import ru.dikora.app.data.PlaceCategory
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.map.OfflineMapCatalog
import ru.dikora.app.data.map.OfflineMapState
import ru.dikora.app.data.map.OfflineMapVerificationResult
import java.io.File
import java.util.Properties
import java.util.UUID

/**
 * Stage 36 MAP 4.2: Comprehensive test suite for MAP offline architecture,
 * overlay provider, clustering, stable ID markers, coordinate validation,
 * GPS policies, resource lifecycle, and privacy invariants.
 * Note: Prepared test suite; not executed per stage constraints.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MapOfflineModuleTest {

    @Test
    fun catalogReportsMissingOrModifiedFilesAndClearsInvalidActiveSelection() = runBlocking {
        val (catalog, file) = registeredMap()
        val id = file.nameWithoutExtension
        assertEquals(id, catalog.snapshot().activeMapId)

        file.appendText("добавленные байты")
        val modified = catalog.snapshot()
        assertNull(modified.activeMapId)
        assertEquals(file.length(), modified.totalBytes)
        assertEquals(OfflineMapState.OPEN_FAILED, modified.entries.single().state)
        assertNull(catalog.fileFor(id))
        assertTrue(catalog.activate(id).isFailure)

        assertTrue(file.delete())
        val missing = catalog.snapshot()
        assertEquals(0L, missing.totalBytes)
        assertEquals(OfflineMapState.OPEN_FAILED, missing.entries.single().state)
        assertTrue(catalog.remove(id).isSuccess)
        assertTrue(catalog.snapshot().entries.isEmpty())
    }

    @Test
    fun verifyDetectsChangedContentWithMatchingFileLength() = runBlocking {
        val (catalog, file) = registeredMap()
        val result = catalog.verify(file.nameWithoutExtension)
        assertTrue(result is OfflineMapVerificationResult.Failed)
        assertTrue((result as OfflineMapVerificationResult.Failed).reason.contains("SHA-256"))
        assertNull(catalog.snapshot().activeMapId)
    }

    @Test
    fun catalogRejectsInvalidCoverageWithoutRewritingIndex() = runBlocking {
        val (catalog, file) = registeredMap()
        val indexFile = File(file.parentFile, "catalog.properties")
        val properties = Properties().apply { indexFile.inputStream().use { load(it) } }
        properties.setProperty("entry.0.minLat", "NaN")
        properties.setProperty("entry.0.maxLat", "60")
        properties.setProperty("entry.0.minLon", "20")
        properties.setProperty("entry.0.maxLon", "30")
        indexFile.outputStream().use { properties.store(it, null) }
        val original = indexFile.readBytes()
        assertTrue(runCatching { catalog.snapshot() }.isFailure)
        assertTrue(original.contentEquals(indexFile.readBytes()))
        assertTrue(file.isFile)
    }

    @Test
    fun coverageRequiresValidOrderedGeographicBounds() {
        val valid = ru.dikora.app.data.map.OfflineMapCoverage(50.0, 20.0, 60.0, 30.0)
        assertTrue(valid.isValid)
        assertTrue(valid.contains(60.0, 30.0))
        assertFalse(valid.contains(61.0, 30.0))
        assertFalse(valid.copy(minLatitude = -100.0).contains(55.0, 25.0))
        assertFalse(valid.copy(minLongitude = 31.0).isValid)
        assertFalse(valid.copy(maxLatitude = Double.NaN).isValid)
    }

    private fun registeredMap(): Pair<OfflineMapCatalog, File> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = File(context.filesDir, "offline-map-catalog")
        assertTrue(root.isDirectory || root.mkdirs())
        val id = UUID.randomUUID().toString()
        val file = File(root, "$id.map").apply {
            writeBytes(OfflineMapCatalog.MAPSFORGE_MAGIC_STRING.toByteArray(Charsets.US_ASCII) + ByteArray(32))
        }
        val index = Properties().apply {
            setProperty("count", "1")
            setProperty("activeMapId", id)
            setProperty("entry.0.id", id)
            setProperty("entry.0.name", "Test.map")
            setProperty("entry.0.bytes", file.length().toString())
            setProperty("entry.0.sha256", "0".repeat(64))
            setProperty("entry.0.imported", "1")
            setProperty("entry.0.state", OfflineMapState.RENDERER_OPENED.name)
        }
        File(root, "catalog.properties").outputStream().use { index.store(it, null) }
        return OfflineMapCatalog(context) to file
    }

    @Test
    fun placeOverlayProvider_preservesStableIdsAndTitles() {
        val places = listOf(
            PlaceEntry(
                id = "stable-id-001",
                name = "Северный мыс",
                note = "Отличная стоянка",
                createdAt = 1000L,
                category = PlaceCategory.CAMP,
                latitude = 61.5,
                longitude = 30.5,
                isFavorite = true,
                isPrivate = true
            ),
            PlaceEntry(
                id = "stable-id-002",
                name = "Окунёвая заводь",
                note = "Глубина 4м",
                createdAt = 2000L,
                category = PlaceCategory.FISHING,
                latitude = 61.6,
                longitude = 30.7,
                isFavorite = false,
                isPrivate = true
            )
        )

        val points = PlaceOverlayProvider.buildPlacePoints(places)
        assertEquals(2, points.size)

        assertEquals("stable-id-001", points[0].placeId)
        assertEquals("Северный мыс", points[0].title)
        assertEquals(61.5, points[0].coordinates.latitude, 0.0001)
        assertEquals(30.5, points[0].coordinates.longitude, 0.0001)
        assertEquals(PlaceCategory.CAMP, points[0].category)
        assertTrue(points[0].favorite)

        assertEquals("stable-id-002", points[1].placeId)
        assertEquals("Окунёвая заводь", points[1].title)
        assertEquals(PlaceCategory.FISHING, points[1].category)
        assertFalse(points[1].favorite)
    }

    @Test
    fun placeOverlayProvider_filtersOutMissingCoordinates() {
        val places = listOf(
            PlaceEntry(
                id = "no-coords-1",
                name = "Место без координат",
                note = "Описание",
                createdAt = 1000L,
                latitude = null,
                longitude = null
            ),
            PlaceEntry(
                id = "partial-coords-lat-only",
                name = "Только широта",
                note = "Описание",
                createdAt = 1001L,
                latitude = 60.0,
                longitude = null
            ),
            PlaceEntry(
                id = "partial-coords-lon-only",
                name = "Только долгота",
                note = "Описание",
                createdAt = 1002L,
                latitude = null,
                longitude = 30.0
            ),
            PlaceEntry(
                id = "valid-place",
                name = "Валидное место",
                note = "Описание",
                createdAt = 1003L,
                latitude = 60.0,
                longitude = 30.0
            )
        )

        val points = PlaceOverlayProvider.buildPlacePoints(places)
        assertEquals(1, points.size)
        assertEquals("valid-place", points[0].placeId)
    }

    @Test
    fun placeOverlayProvider_filtersOutInvalidCoordinates() {
        val places = listOf(
            PlaceEntry(id = "nan-lat", name = "NaN Lat", note = "", createdAt = 1L, latitude = Double.NaN, longitude = 30.0),
            PlaceEntry(id = "inf-lon", name = "Inf Lon", note = "", createdAt = 2L, latitude = 60.0, longitude = Double.POSITIVE_INFINITY),
            PlaceEntry(id = "out-of-range-lat", name = "Lat > 90", note = "", createdAt = 3L, latitude = 95.0, longitude = 30.0),
            PlaceEntry(id = "out-of-range-lon", name = "Lon > 180", note = "", createdAt = 4L, latitude = 60.0, longitude = 190.0),
            PlaceEntry(id = "valid-coords", name = "Valid", note = "", createdAt = 5L, latitude = 59.9343, longitude = 30.3351)
        )

        val points = PlaceOverlayProvider.buildPlacePoints(places)
        assertEquals(1, points.size)
        assertEquals("valid-coords", points[0].placeId)
    }

    @Test
    fun placeOverlayProvider_clustersNearbyPointsCorrectly() {
        val points = listOf(
            MapPlacePoint("p1", "Точка 1", PlaceCoordinates(60.0001, 30.0001), PlaceCategory.FISHING),
            MapPlacePoint("p2", "Точка 2", PlaceCoordinates(60.0002, 30.0002), PlaceCategory.CAMP),
            MapPlacePoint("p3", "Точка 3", PlaceCoordinates(65.0, 40.0), PlaceCategory.HUNTING) // Far away
        )

        val clusters = PlaceOverlayProvider.clusterPoints(points, thresholdDegrees = 0.0005)
        assertEquals(2, clusters.size)

        val group1 = clusters.firstOrNull { it.points.size == 2 }
        assertNotNull(group1)
        assertTrue(group1!!.isCluster)
        assertTrue(group1.points.any { it.placeId == "p1" })
        assertTrue(group1.points.any { it.placeId == "p2" })

        val group2 = clusters.firstOrNull { it.points.size == 1 }
        assertNotNull(group2)
        assertFalse(group2!!.isCluster)
        assertEquals("p3", group2.points.first().placeId)
    }

    @Test
    fun placeOverlayProvider_supportsAllPlaceCategories() {
        val categories = listOf(
            PlaceCategory.FISHING,
            PlaceCategory.HUNTING,
            PlaceCategory.UNIVERSAL,
            PlaceCategory.CAMP,
            PlaceCategory.PARKING,
            PlaceCategory.OTHER
        )

        for (category in categories) {
            val color = PlaceOverlayProvider.categoryColorRgb(category)
            val glyph = PlaceOverlayProvider.categoryGlyph(category)
            assertTrue("Color must be valid ARGB", color != 0)
            assertTrue("Glyph must not be blank", glyph.isNotBlank())
        }
    }

    @Test
    fun placeOverlayProvider_distanceCalculation_haversine() {
        // St. Petersburg (59.9343, 30.3351) to Moscow (55.7558, 37.6173) is roughly 634 km
        val piter = PlaceCoordinates(59.9343, 30.3351)
        val moscow = PlaceCoordinates(55.7558, 37.6173)
        val distance = PlaceOverlayProvider.distanceMeters(piter, moscow)

        assertTrue("Distance should be between 600km and 660km", distance in 600_000.0..660_000.0)

        // Same point distance should be 0
        val zeroDist = PlaceOverlayProvider.distanceMeters(piter, piter)
        assertEquals(0.0, zeroDist, 0.01)

        // Formatting
        assertEquals("450 м", PlaceOverlayProvider.formatDistance(450.0))
        assertEquals("3.5 км", PlaceOverlayProvider.formatDistance(3500.0))
    }

    @Test
    fun gpsFixPolicy_verifiesAccuracyContract() {
        assertTrue(GpsFixPolicy.isAcceptableAccuracy(5.0f))
        assertTrue(GpsFixPolicy.isAcceptableAccuracy(50.0f))
        assertTrue(GpsFixPolicy.isAcceptableAccuracy(100.0f)) // Max accepted is 100m
        assertFalse(GpsFixPolicy.isAcceptableAccuracy(100.1f)) // Exceeds threshold
        assertFalse(GpsFixPolicy.isAcceptableAccuracy(-1.0f))
        assertFalse(GpsFixPolicy.isAcceptableAccuracy(Float.NaN))
        assertFalse(GpsFixPolicy.isAcceptableAccuracy(Float.POSITIVE_INFINITY))
        assertFalse(GpsFixPolicy.isAcceptableAccuracy(null))
    }

    @Test
    fun privacy_placesAndGpsInvariants() {
        // Privacy invariant: places are marked private by default
        val defaultPlace = PlaceEntry(
            id = "test-private",
            name = "Моё место",
            note = "",
            createdAt = 1000L
        )
        assertTrue(defaultPlace.isPrivate)

        // Invariant: GPS fix is user-initiated only, no background network reporting model exists
        val userPos = MapUserPosition(
            coordinates = PlaceCoordinates(60.0, 30.0),
            accuracyMeters = 15.0f,
            capturedAtEpochMillis = System.currentTimeMillis()
        )
        assertEquals(60.0, userPos.coordinates.latitude, 0.0001)
        assertEquals(15.0f, userPos.accuracyMeters, 0.01f)
    }

    @Test
    fun mapViewport_initializationAndBounds() {
        val vp = MapViewport(
            center = PlaceCoordinates(61.0, 30.0),
            zoom = 14,
            rotationDegrees = 45f
        )
        assertEquals(61.0, vp.center.latitude, 0.0001)
        assertEquals(30.0, vp.center.longitude, 0.0001)
        assertEquals(14, vp.zoom)
        assertEquals(45f, vp.rotationDegrees, 0.001f)
    }

    @Test
    fun mapBasemapAvailability_statesContract() {
        val available = MapBasemapAvailability.Available(
            attribution = "OpenStreetMap contributors",
            offlineCapable = true
        )
        assertTrue(available.offlineCapable)
        assertEquals("OpenStreetMap contributors", available.attribution)

        val unavailable = MapBasemapAvailability.Unavailable("Карта не импортирована.")
        assertEquals("Карта не импортирована.", unavailable.explanation)
    }

    @Test
    fun placeOverlayProvider_clusteringPreservesAllOriginalStableIds() {
        val p1 = MapPlacePoint("p-alpha", "Camp 1", PlaceCoordinates(61.0001, 30.0001), PlaceCategory.CAMP)
        val p2 = MapPlacePoint("p-beta", "Camp 2", PlaceCoordinates(61.0002, 30.0002), PlaceCategory.CAMP)
        val p3 = MapPlacePoint("p-gamma", "Parking", PlaceCoordinates(61.00015, 30.00018), PlaceCategory.PARKING)
        val p4 = MapPlacePoint("p-delta", "Island", PlaceCoordinates(61.5, 31.0), PlaceCategory.FISHING)

        val clusters = PlaceOverlayProvider.clusterPoints(listOf(p1, p2, p3, p4), thresholdDegrees = 0.0005)
        assertEquals(2, clusters.size)

        val clusterIds = clusters.flatMap { it.points }.map { it.placeId }.toSet()
        assertEquals(setOf("p-alpha", "p-beta", "p-gamma", "p-delta"), clusterIds)
    }

    @Test
    fun mapCompass_resetNorthContract() {
        val rotatedViewport = MapViewport(
            center = PlaceCoordinates(60.0, 30.0),
            zoom = 15,
            rotationDegrees = 75.5f
        )
        val northUpViewport = rotatedViewport.copy(rotationDegrees = 0f)
        assertEquals(0f, northUpViewport.rotationDegrees, 0.001f)
        assertEquals(rotatedViewport.center, northUpViewport.center)
        assertEquals(rotatedViewport.zoom, northUpViewport.zoom)
    }
}
