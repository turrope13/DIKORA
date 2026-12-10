package ru.dikora.app.ui.map

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.map.onlineMapViewport

internal class OnlineRasterBasemapProvider : MapBasemapProvider {
    override val availability = MapBasemapAvailability.Available(
        attribution = "© OpenStreetMap contributors",
        offlineCapable = false
    )

    @Composable
    override fun Content(
        request: MapViewRequest,
        modifier: Modifier,
        onPlaceSelected: (String) -> Unit,
        onViewportChanged: (MapViewport) -> Unit,
        onRendererError: (String) -> Unit
    ) {
        var viewport by remember {
            mutableStateOf(onlineMapViewport(request.cameraCommand?.viewport ?: request.viewport ?: MapViewport(
                request.initialCenter ?: request.userPosition?.coordinates
                    ?: request.points.firstOrNull()?.coordinates ?: PlaceCoordinates(0.0, 0.0),
                if (request.initialCenter != null || request.userPosition != null || request.points.isNotEmpty()) 14 else 2
            )))
        }
        LaunchedEffect(request.cameraCommand?.commandId) {
            request.cameraCommand?.viewport?.let { viewport = onlineMapViewport(it) }
        }
        LaunchedEffect(viewport) { onViewportChanged(viewport) }
        OnlineRasterSurface(
            latitude = viewport.center.latitude,
            longitude = viewport.center.longitude,
            zoom = viewport.zoom,
            modifier = modifier,
            points = request.points,
            onPlaceSelected = onPlaceSelected,
            onRendererError = onRendererError,
            userPosition = request.userPosition,
            onZoomChanged = { viewport = viewport.copy(zoom = it) },
            onCenterChanged = { latitude, longitude ->
                viewport = viewport.copy(center = PlaceCoordinates(latitude, longitude))
            }
        )
    }
}
