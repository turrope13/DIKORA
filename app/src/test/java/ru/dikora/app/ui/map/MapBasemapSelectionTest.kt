package ru.dikora.app.ui.map

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.junit.Assert.assertSame
import org.junit.Test

class MapBasemapSelectionTest {
    private class Provider(override val availability: MapBasemapAvailability) : MapBasemapProvider {
        @Composable
        override fun Content(
            request: MapViewRequest,
            modifier: Modifier,
            onPlaceSelected: (String) -> Unit,
            onViewportChanged: (MapViewport) -> Unit,
            onRendererError: (String) -> Unit
        ) {}
    }

    private val offline = Provider(MapBasemapAvailability.Available("offline", true))
    private val online = Provider(MapBasemapAvailability.Available("online", false))
    private val unavailable = Provider(MapBasemapAvailability.Unavailable("missing"))

    @Test fun offlineHasPriority() {
        assertSame(offline, selectMapBasemapProvider(offline, online, true))
    }

    @Test fun onlineUsedWhenOfflineMissingAndNetworkEnabled() {
        assertSame(online, selectMapBasemapProvider(unavailable, online, true))
    }

    @Test fun networkDisabledPreservesOfflineFallback() {
        assertSame(unavailable, selectMapBasemapProvider(unavailable, online, false))
    }

    @Test fun unavailableOnlinePreservesOfflineFallback() {
        val failedOnline = Provider(MapBasemapAvailability.Unavailable("network"))
        assertSame(unavailable, selectMapBasemapProvider(unavailable, failedOnline, true))
    }

    @Test fun absentOnlinePreservesOfflineFallback() {
        assertSame(unavailable, selectMapBasemapProvider(unavailable, null, true))
    }
}
