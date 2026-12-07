package ru.dikora.app.ui.map

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import ru.dikora.app.data.PlaceCategory
import ru.dikora.app.data.PlaceCoordinates

/** Stable-ID point sent to a renderer; the place repository remains authoritative. */
data class MapPlacePoint(
    val placeId: String,
    val title: String,
    val coordinates: PlaceCoordinates,
    val category: PlaceCategory = PlaceCategory.OTHER,
    val favorite: Boolean = false
)

data class MapUserPosition(
    val coordinates: PlaceCoordinates,
    val accuracyMeters: Float,
    val capturedAtEpochMillis: Long
)

data class MapViewport(
    val center: PlaceCoordinates,
    val zoom: Int,
    val rotationDegrees: Float = 0f
)

data class MapCameraCommand(
    val commandId: Long,
    val viewport: MapViewport
)

/** Payload for a map surface. Only valid persisted place points are included. */
data class MapViewRequest(
    val points: List<MapPlacePoint>,
    val selectedPlaceId: String? = null,
    val initialCenter: PlaceCoordinates? = null,
    val userPosition: MapUserPosition? = null,
    val viewport: MapViewport? = null,
    val cameraCommand: MapCameraCommand? = null
)

sealed interface MapBasemapAvailability {
    data class Available(val attribution: String, val offlineCapable: Boolean) : MapBasemapAvailability
    data class Unavailable(val explanation: String) : MapBasemapAvailability
}

/** Renderer boundary; renderer types must not become place or JOURNAL persistence models. */
interface MapBasemapProvider {
    val availability: MapBasemapAvailability

    @Composable
    fun Content(
        request: MapViewRequest,
        modifier: Modifier = Modifier,
        onPlaceSelected: (String) -> Unit = {},
        onViewportChanged: (MapViewport) -> Unit = {},
        onRendererError: (String) -> Unit = {}
    )
}

/** Scale bar overlay computing ground resolution from viewport latitude and zoom. */
@Composable
fun MapScaleBar(
    viewport: MapViewport?,
    modifier: Modifier = Modifier
) {
    if (viewport == null) return
    val density = androidx.compose.ui.platform.LocalDensity.current
    val lat = viewport.center.latitude.coerceIn(-85.0511, 85.0511)
    val zoom = viewport.zoom.coerceIn(0, 22)

    val cosLat = kotlin.math.cos(Math.toRadians(lat)).coerceAtLeast(0.01)
    // Meters per pixel at equator is 40_075_016.686 / (256 * 2^zoom)
    val metersPerPixel = (40_075_016.686 * cosLat) / (256.0 * (1 shl zoom))

    val targetWidthPixels = with(density) { 72.dp.toPx() }
    val targetMeters = targetWidthPixels * metersPerPixel

    val steps = listOf(
        1.0, 2.0, 5.0, 10.0, 20.0, 50.0, 100.0, 200.0, 500.0,
        1_000.0, 2_000.0, 5_000.0, 10_000.0, 20_000.0, 50_000.0,
        100_000.0, 200_000.0, 500_000.0
    )
    val chosenMeters = steps.minByOrNull { kotlin.math.abs(it - targetMeters) } ?: 1000.0
    val barWidthPx = (chosenMeters / metersPerPixel).toFloat()
    val barWidthDp = with(density) { barWidthPx.toDp() }.coerceIn(36.androidx.compose.ui.unit.dp, 120.androidx.compose.ui.unit.dp)
    val label = if (chosenMeters >= 1000.0) "${(chosenMeters / 1000.0).toInt()} км" else "${chosenMeters.toInt()} м"

    androidx.compose.material3.Surface(
        modifier = modifier,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(4.androidx.compose.ui.unit.dp),
        color = androidx.compose.material3.MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        shadowElevation = 1.androidx.compose.ui.unit.dp
    ) {
        androidx.compose.foundation.layout.Column(
            modifier = androidx.compose.ui.Modifier.padding(horizontal = 6.androidx.compose.ui.unit.dp, vertical = 3.androidx.compose.ui.unit.dp),
            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
        ) {
            androidx.compose.material3.Text(
                text = label,
                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                fontSize = 10.androidx.compose.ui.unit.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface
            )
            androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.height(2.androidx.compose.ui.unit.dp))
            val lineColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurface
            androidx.compose.foundation.Canvas(
                modifier = androidx.compose.ui.Modifier
                    .width(barWidthDp)
                    .height(6.androidx.compose.ui.unit.dp)
            ) {
                val strokeWidth = 2.androidx.compose.ui.unit.dp.toPx()
                val h = size.height
                val w = size.width
                drawLine(color = lineColor, start = androidx.compose.ui.geometry.Offset(0f, h), end = androidx.compose.ui.geometry.Offset(w, h), strokeWidth = strokeWidth)
                drawLine(color = lineColor, start = androidx.compose.ui.geometry.Offset(0f, 0f), end = androidx.compose.ui.geometry.Offset(0f, h), strokeWidth = strokeWidth)
                drawLine(color = lineColor, start = androidx.compose.ui.geometry.Offset(w, 0f), end = androidx.compose.ui.geometry.Offset(w, h), strokeWidth = strokeWidth)
            }
        }
    }
}

/** Compass indicator showing map orientation and resetting to North on click. */
@Composable
fun MapCompass(
    rotationDegrees: Float,
    onResetNorth: () -> Unit,
    modifier: Modifier = Modifier
) {
    androidx.compose.material3.Surface(
        modifier = modifier
            .androidx.compose.foundation.layout.size(40.androidx.compose.ui.unit.dp)
            .androidx.compose.foundation.clickable(onClick = onResetNorth),
        shape = androidx.compose.foundation.shape.CircleShape,
        color = androidx.compose.material3.MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
        shadowElevation = 2.androidx.compose.ui.unit.dp
    ) {
        androidx.compose.foundation.layout.Box(contentAlignment = androidx.compose.ui.Alignment.Center) {
            androidx.compose.material3.Icon(
                imageVector = androidx.compose.material.icons.Icons.Rounded.Navigation,
                contentDescription = "Сброс на север",
                modifier = androidx.compose.ui.Modifier
                    .androidx.compose.foundation.layout.size(24.androidx.compose.ui.unit.dp)
                    .androidx.compose.ui.draw.rotate(-rotationDegrees),
                tint = if (kotlin.math.abs(rotationDegrees) > 1f) {
                    androidx.compose.material3.MaterialTheme.colorScheme.primary
                } else {
                    androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}
