package ru.dikora.app.ui.map

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
internal fun OnlineRasterSurface(
    latitude: Double,
    longitude: Double,
    zoom: Int,
    modifier: Modifier = Modifier,
    points: List<MapPlacePoint> = emptyList(),
    userPosition: MapUserPosition? = null,
    onZoomChanged: (Int) -> Unit = {},
    onPlaceSelected: (String) -> Unit = {},
    onRendererError: (String) -> Unit = {},
    onCenterChanged: (Double, Double) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current.applicationContext
    val client = remember(context) { OnlineTileClient(context) }
    val z = zoom.coerceIn(0, 19)
    var center by remember(z) {
        mutableStateOf(OnlineMapProjection.project(latitude, longitude, z))
    }
    LaunchedEffect(latitude, longitude, z) {
        val target = OnlineMapProjection.project(latitude, longitude, z)
        if (kotlin.math.abs(target.x - center.x) > 0.01 || kotlin.math.abs(target.y - center.y) > 0.01) center = target
    }
    val latestCallback by rememberUpdatedState(onCenterChanged)
    val latestZoom by rememberUpdatedState(onZoomChanged)
    val latestSelection by rememberUpdatedState(onPlaceSelected)
    var size by remember { mutableStateOf(IntSize.Zero) }
    val tiles = remember(center, z, size) {
        visibleOnlineTiles(center, z, size.width.coerceAtMost(8192), size.height.coerceAtMost(8192))
    }
    val selection = remember(tiles, size) {
        selectVisibleOnlineTiles(tiles, size.width, size.height)
    }
    val keys = selection.keys
    val keySet = remember(keys) { keys.toSet() }
    val projectedPoints = remember(points, z) {
        points.map { point ->
            point.placeId to OnlineMapProjection.project(point.coordinates.latitude, point.coordinates.longitude, z)
        }
    }
    val latestProjectedPoints by rememberUpdatedState(projectedPoints)
    val images = remember { mutableStateMapOf<OnlineTileCoordinates, ImageBitmap>() }
    var failed by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    val latestError by rememberUpdatedState(onRendererError)
    LaunchedEffect(keySet, retry) {
        images.keys.toList().filterNot { it in keySet }.forEach { images.remove(it) }
        failed = false
        val missing = keys.filterNot(images::containsKey)
        // Avoid starting new network batches during continuous tile-boundary changes.
        if (missing.isNotEmpty()) delay(120)
        val report = loadVisibleTiles(missing) { tile ->
            val bytes = client.load(tile)
            val bitmap = withContext(Dispatchers.Default) {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                require(options.outWidth == 256 && options.outHeight == 256) { "Неверные размеры тайла" }
                val decoded = requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size,
                    BitmapFactory.Options().apply {
                        inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
                        inScaled = false
                    }))
                if (decoded.width != 256 || decoded.height != 256 || decoded.allocationByteCount > 256 * 256 * 4) {
                    decoded.recycle()
                    throw IllegalArgumentException("Недопустимый размер памяти тайла")
                }
                decoded.asImageBitmap()
            }
            currentCoroutineContext().ensureActive()
            images[tile] = bitmap
        }
        failed = report.failed > 0
        latestError(if (failed) "Часть онлайн-карты недоступна. Сохранённые точки доступны." else "")
    }
    val background = MaterialTheme.colorScheme.surfaceVariant
    val markerColor = MaterialTheme.colorScheme.primary
    val userColor = MaterialTheme.colorScheme.tertiary
    Box(modifier.onSizeChanged { size = it }) {
        Canvas(Modifier.fillMaxSize().pointerInput(z) {
            detectTapGestures { tap ->
                val radius = 24.dp.toPx()
                var nearestId: String? = null
                var nearestDistance = (radius * radius).toDouble()
                for ((id, pixel) in latestProjectedPoints) {
                    val relative = OnlineMapProjection.relative(pixel, center, z)
                    val dx = this.size.width / 2.0 + relative.x - tap.x
                    val dy = this.size.height / 2.0 + relative.y - tap.y
                    val distance = dx * dx + dy * dy
                    if (distance <= nearestDistance && (nearestId == null || distance < nearestDistance)) {
                        nearestId = id
                        nearestDistance = distance
                    }
                }
                nearestId?.let { latestSelection(it) }
            }
        }.pointerInput(z) {
            var accumulatedZoom = 1f
            detectTransformGestures(panZoomLock = true) { _, pan, zoomChange, _ ->
                val location = OnlineMapProjection.unproject(
                    OnlineMapProjection.Pixel(center.x - pan.x, center.y - pan.y), z)
                center = OnlineMapProjection.project(location.latitude, location.longitude, z)
                latestCallback(location.latitude, location.longitude)
                accumulatedZoom *= zoomChange
                if (accumulatedZoom >= 1.6f || accumulatedZoom <= 0.625f) {
                    val next = (z + if (accumulatedZoom >= 1.6f) 1 else -1).coerceIn(0, 19)
                    accumulatedZoom = 1f
                    if (next != z) latestZoom(next)
                }
            }
        }) {
            drawRect(background)
            for (visible in tiles) {
                val image = images[visible.tile] ?: continue
                drawImage(image, dstOffset = IntOffset(visible.left.roundToInt(), visible.top.roundToInt()),
                    dstSize = IntSize(256, 256))
            }
            for ((_, pixel) in projectedPoints) {
                val relative = OnlineMapProjection.relative(pixel, center, z)
                drawCircle(markerColor, radius = 6.dp.toPx(), center = androidx.compose.ui.geometry.Offset(
                    size.width / 2f + relative.x.toFloat(), size.height / 2f + relative.y.toFloat()))
            }
            userPosition?.let { position ->
                val pixel = OnlineMapProjection.project(position.coordinates.latitude, position.coordinates.longitude, z)
                val relative = OnlineMapProjection.relative(pixel, center, z)
                drawCircle(userColor, radius = 8.dp.toPx(), center = androidx.compose.ui.geometry.Offset(
                    size.width / 2f + relative.x.toFloat(), size.height / 2f + relative.y.toFloat()))
            }
        }
        Column(Modifier.align(Alignment.CenterEnd).padding(8.dp)) {
            androidx.compose.material3.FilledTonalButton(onClick = { onZoomChanged((z + 1).coerceAtMost(19)) }, enabled = z < 19) { Text("+") }
            androidx.compose.material3.FilledTonalButton(onClick = { onZoomChanged((z - 1).coerceAtLeast(0)) }, enabled = z > 0) { Text("−") }
        }
        Surface(Modifier.align(Alignment.BottomEnd)) {
            Text("© OpenStreetMap contributors", Modifier.padding(4.dp),
                style = MaterialTheme.typography.labelSmall)
        }
        if (failed || selection.limited) Surface(Modifier.align(Alignment.TopCenter)) {
            Column(Modifier.padding(8.dp)) {
                if (selection.limited) Text("Часть карты ограничена для экономии памяти")
                if (failed) {
                    Text("Часть карты недоступна")
                    androidx.compose.material3.TextButton(onClick = { retry++ }) { Text("Повторить") }
                }
            }
        }
    }
}
