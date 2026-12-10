package ru.dikora.app.data.map

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.PlaceCoordinates

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MapViewportIdentityTest {
    @Test fun offlineAndOnlineCameraRecordsRemainIndependent() {
        val store = MapViewportStore(ApplicationProvider.getApplicationContext<Context>())
        val first = requireNotNull(mapViewportStorageKey(true, "first"))
        val second = requireNotNull(mapViewportStorageKey(true, "second"))
        val online = requireNotNull(mapViewportStorageKey(false, "first"))
        val a = MapViewport(PlaceCoordinates(55.0, 37.0), 12, 45f)
        val b = MapViewport(PlaceCoordinates(60.0, 30.0), 10)
        store.save(first, a)
        store.save(second, b)
        store.save(online, b.copy(zoom = 8))
        assertEquals(a, store.load(first))
        assertEquals(b, store.load(second))
        assertEquals(b.copy(zoom = 8), store.load(online))
        assertNull(mapViewportStorageKey(true, null))
        assertEquals(online, mapViewportStorageKey(false, "second"))
    }

    @Test fun malformedViewportDoesNotCrashOrOverwriteValidState() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = MapViewportStore(context)
        val valid = MapViewport(PlaceCoordinates(55.0, 37.0), 12)
        store.save("valid", valid)
        store.save("valid", valid.copy(zoom = 100))
        assertEquals(valid, store.load("valid"))
        context.getSharedPreferences("dikora_map_viewport_v1", Context.MODE_PRIVATE).edit()
            .putInt("viewport.valid.lat", 55).commit()
        assertNull(store.load("valid"))
    }

    @Test fun onlineCameraAlwaysUsesSupportedZoomAndNorthUp() {
        val viewport = MapViewport(PlaceCoordinates(60.0, 30.0), 22, 90f)
        assertEquals(viewport.copy(zoom = 19, rotationDegrees = 0f), onlineMapViewport(viewport))
        assertEquals(0, onlineMapViewport(viewport.copy(zoom = -1)).zoom)
    }
}
