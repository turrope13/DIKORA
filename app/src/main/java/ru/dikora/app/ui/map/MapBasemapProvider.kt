package ru.dikora.app.ui.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dikora.app.data.PlaceCategory
import ru.dikora.app.data.PlaceCoordinates
import kotlin.math.abs
import kotlin.math.cos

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

// Compatibility alias for existing renderer clients; storage owns no UI dependency.
typealias MapViewport = ru.dikora.app.data.map.MapViewport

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

/** Prefer a usable offline map; network rendering requires explicit permission. */
internal fun selectMapBasemapProvider(
    offline: MapBasemapProvider,
    online: MapBasemapProvider?,
    networkEnabled: Boolean
): MapBasemapProvider = when {
    offline.availability is MapBasemapAvailability.Available -> offline
    networkEnabled && online != null && online.availability is MapBasemapAvailability.Available -> online
    else -> offline
}

/** Scale bar overlay computing ground resolution from viewport latitude and zoom. */
@Composable
fun MapScaleBar(
    viewport: MapViewport?,
    modifier: Modifier = Modifier
) {
    if (viewport == null) return
    val density = LocalDensity.current
    val lat = viewport.center.latitude.coerceIn(-85.0511, 85.0511)
    val zoom = viewport.zoom.coerceIn(0, 22)

    val cosLat = cos(Math.toRadians(lat)).coerceAtLeast(0.01)
    // Meters per pixel at equator is 40_075_016.686 / (256 * 2^zoom)
    val metersPerPixel = (40_075_016.686 * cosLat) / (256.0 * (1 shl zoom))

    val targetWidthPixels = with(density) { 72.dp.toPx() }
    val targetMeters = targetWidthPixels * metersPerPixel

    val steps = listOf(
        1.0, 2.0, 5.0, 10.0, 20.0, 50.0, 100.0, 200.0, 500.0,
        1_000.0, 2_000.0, 5_000.0, 10_000.0, 20_000.0, 50_000.0,
        100_000.0, 200_000.0, 500_000.0
    )
    val chosenMeters = steps.minByOrNull { abs(it - targetMeters) } ?: 1000.0
    val barWidthPx = (chosenMeters / metersPerPixel).toFloat()
    val barWidthDp = with(density) { barWidthPx.toDp() }.coerceIn(36.dp, 120.dp)
    val label = if (chosenMeters >= 1000.0) "${(chosenMeters / 1000.0).toInt()} км" else "${chosenMeters.toInt()} м"

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(4.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(2.dp))
            val lineColor = MaterialTheme.colorScheme.onSurface
            Canvas(
                modifier = Modifier
                    .width(barWidthDp)
                    .height(6.dp)
            ) {
                val strokeWidth = 2.dp.toPx()
                val h = size.height
                val w = size.width
                drawLine(color = lineColor, start = Offset(0f, h), end = Offset(w, h), strokeWidth = strokeWidth)
                drawLine(color = lineColor, start = Offset(0f, 0f), end = Offset(0f, h), strokeWidth = strokeWidth)
                drawLine(color = lineColor, start = Offset(w, 0f), end = Offset(w, h), strokeWidth = strokeWidth)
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
    Surface(
        modifier = modifier
            .size(40.dp)
            .clickable(onClick = onResetNorth),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
        shadowElevation = 2.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.Navigation,
                contentDescription = "Сброс на север",
                modifier = Modifier
                    .size(24.dp)
                    .rotate(-rotationDegrees),
                tint = if (abs(rotationDegrees) > 1f) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}
