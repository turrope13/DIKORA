package ru.dikora.app.ui.map

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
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
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
internal fun OnlineRasterSurface(
    latitude: Double,
    longitude: Double,
    zoom: Int,
    modifier: Modifier = Modifier,
    onCenterChanged: (Double, Double) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current.applicationContext
    val client = remember(context) { OnlineTileClient(context) }
    val z = zoom.coerceIn(0, 19)
    var center by remember(latitude, longitude, z) {
        mutableStateOf(OnlineMapProjection.project(latitude, longitude, z))
    }
    val latestCallback by rememberUpdatedState(onCenterChanged)
    var size by remember { mutableStateOf(IntSize.Zero) }
    val tiles = remember(center, z, size) {
        visibleOnlineTiles(center, z, size.width.coerceAtMost(8192), size.height.coerceAtMost(8192))
    }
    val keys = tiles.map { it.tile }.distinct()
    val images = remember { mutableStateMapOf<OnlineTileCoordinates, ImageBitmap>() }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(keys) {
        images.keys.toList().filterNot { it in keys }.forEach { images.remove(it) }
        failed = false
        for (tile in keys) {
            if (images.containsKey(tile)) continue
            try {
                val bytes = client.load(tile)
                val bitmap = withContext(Dispatchers.Default) {
                    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                    require(options.outWidth == 256 && options.outHeight == 256)
                    requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size)).asImageBitmap()
                }
                images[tile] = bitmap
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                failed = true
                break
            }
        }
    }
    val background = MaterialTheme.colorScheme.surfaceVariant
    Box(modifier.onSizeChanged { size = it }) {
        Canvas(Modifier.fillMaxSize().pointerInput(z) {
            detectDragGestures(onDragEnd = {
                val location = OnlineMapProjection.unproject(center, z)
                latestCallback(location.latitude, location.longitude)
            }) { change, amount ->
                change.consume()
                val location = OnlineMapProjection.unproject(
                    OnlineMapProjection.Pixel(center.x - amount.x, center.y - amount.y), z)
                center = OnlineMapProjection.project(location.latitude, location.longitude, z)
            }
        }) {
            drawRect(background)
            for (visible in tiles) {
                val image = images[visible.tile] ?: continue
                drawImage(image, dstOffset = IntOffset(visible.left.roundToInt(), visible.top.roundToInt()),
                    dstSize = IntSize(256, 256))
            }
        }
        Surface(Modifier.align(Alignment.BottomEnd)) {
            Text("© OpenStreetMap contributors", Modifier.padding(4.dp),
                style = MaterialTheme.typography.labelSmall)
        }
        if (failed) Surface(Modifier.align(Alignment.TopCenter)) {
            Text("Не удалось загрузить карту", Modifier.padding(8.dp))
        }
    }
}
