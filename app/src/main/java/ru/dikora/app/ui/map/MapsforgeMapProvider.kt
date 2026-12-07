package ru.dikora.app.ui.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.drawable.BitmapDrawable
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.Point
import org.mapsforge.core.model.Rotation
import org.mapsforge.map.android.graphics.AndroidGraphicFactory
import org.mapsforge.map.android.util.AndroidUtil
import org.mapsforge.map.android.view.MapView
import org.mapsforge.map.layer.Layer
import org.mapsforge.map.layer.overlay.Marker
import org.mapsforge.map.reader.MapFile
import org.mapsforge.map.reader.header.MapFileInfo
import org.mapsforge.map.rendertheme.internal.MapsforgeThemes
import ru.dikora.app.data.map.OfflineMapCatalogEntry
import ru.dikora.app.data.map.OfflineMapCoverage
import java.io.File
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sqrt

class MapsforgeBasemapProvider(
    private val entry: OfflineMapCatalogEntry?,
    private val mapFile: File?
) : MapBasemapProvider {
    override val availability: MapBasemapAvailability = when {
        entry == null || mapFile == null -> MapBasemapAvailability.Unavailable("Сначала импортируйте, проверьте и активируйте локальный файл Mapsforge .map.")
        entry.stateMessage?.contains("не смог", ignoreCase = true) == true -> MapBasemapAvailability.Unavailable(entry.stateMessage)
        else -> MapBasemapAvailability.Available(
            attribution = entry.attribution ?: entry.sourceComment ?: "Автор/источник/атрибуция не указаны в метаданных файла",
            offlineCapable = true
        )
    }

    @Composable
    override fun Content(
        request: MapViewRequest,
        modifier: Modifier,
        onPlaceSelected: (String) -> Unit,
        onViewportChanged: (MapViewport) -> Unit,
        onRendererError: (String) -> Unit
    ) {
        val file = mapFile
        val selectedEntry = entry
        if (file == null || selectedEntry == null) {
            Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                Text((availability as? MapBasemapAvailability.Unavailable)?.explanation.orEmpty(), textAlign = TextAlign.Center)
            }
        } else {
            MapsforgeMapSurface(
                file = file,
                entry = selectedEntry,
                request = request,
                modifier = modifier,
                onPlaceSelected = onPlaceSelected,
                onViewportChanged = onViewportChanged,
                onRendererError = onRendererError
            )
        }
    }
}

@Composable
private fun MapsforgeMapSurface(
    file: File,
    entry: OfflineMapCatalogEntry,
    request: MapViewRequest,
    modifier: Modifier,
    onPlaceSelected: (String) -> Unit,
    onViewportChanged: (MapViewport) -> Unit,
    onRendererError: (String) -> Unit
) {
    val viewContext = LocalContext.current
    val lifecycleOwner = viewContext as? LifecycleOwner
    val context = viewContext.applicationContext
    val currentRequest by rememberUpdatedState(request)
    val currentOnPlaceSelected by rememberUpdatedState(onPlaceSelected)
    val currentOnViewportChanged by rememberUpdatedState(onViewportChanged)
    val currentOnRendererError by rememberUpdatedState(onRendererError)
    var mapView by remember(entry.id) { mutableStateOf<MapView?>(null) }
    var openedMap by remember(entry.id) { mutableStateOf<MapFile?>(null) }
    var coverage by remember(entry.id) { mutableStateOf<OfflineMapCoverage?>(entry.coverage) }
    var renderMessage by remember(entry.id) { mutableStateOf("Открываем карту движком Mapsforge…") }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    Box(modifier = modifier.fillMaxSize()) {
      androidx.compose.runtime.key(entry.id) {
        AndroidView(
          modifier = Modifier.fillMaxSize(),
          factory = { viewContext ->
              MapsforgeRuntime.initialize(context)
              MapView(viewContext).also { view ->
                  view.setBuiltInZoomControls(false)
                  mapView = view
              }
          },
          update = { view ->
              val command = currentRequest.cameraCommand
              val state = view.tag as? RendererViewState ?: RendererViewState()
              val requestedViewport = currentRequest.viewport
              val commandIsNew = command != null && state.lastCommandId != command.commandId
              val viewportIsNew = requestedViewport != null && requestedViewport != state.lastRequestedViewport
              val targetViewport = when {
                  commandIsNew -> command?.viewport
                  viewportIsNew -> requestedViewport
                  else -> null
              }
              if (targetViewport != null) {
                  val currentBounds = coverage
                  val target = targetViewport.center
                  if (currentBounds == null || currentBounds.contains(target.latitude, target.longitude)) {
                      view.setCenter(LatLong(target.latitude, target.longitude))
                      view.setZoomLevel(targetViewport.zoom.coerceIn(0, 22).toByte())
                      view.rotate(Rotation(targetViewport.rotationDegrees, view.width / 2f, view.height / 2f))
                      renderMessage = null
                  } else {
                      renderMessage = "Выбранная точка находится вне покрытия этой карты."
                  }
                  view.tag = state.copy(
                      lastCommandId = if (commandIsNew) command?.commandId else state.lastCommandId,
                      lastRequestedViewport = requestedViewport
                  )
              }
              syncPlaceMarkers(view, currentRequest, currentOnPlaceSelected, context)
          }
        )
      }
      if (renderMessage != null) {
          androidx.compose.material3.Surface(
              modifier = Modifier.align(Alignment.TopCenter),
              color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
              contentColor = MaterialTheme.colorScheme.onSurface
          ) {
              Text(renderMessage.orEmpty(), style = MaterialTheme.typography.bodySmall)
          }
      }
    }

    LaunchedEffect(mapView, entry.id, file.absolutePath) {
        val view = mapView ?: return@LaunchedEffect
        renderMessage = "Открываем заголовок карты…"
        var candidate: MapFile? = null
        try {
            val opened = withContext(Dispatchers.IO) { MapFile(file) }
            candidate = opened
            val metadata = opened.getMapFileInfo()
            val bounds = metadata.toCoverage()
            coverage = bounds
            withContext(Dispatchers.Main.immediate) {
                val tileCache = AndroidUtil.createTileCache(
                    context,
                    "dikora-map-${entry.id}",
                    view.model.displayModel.tileSize,
                    0.72f,
                    view.model.frameBufferModel.overdrawFactor,
                    false
                )
                val layer = AndroidUtil.createTileRendererLayer(
                    tileCache,
                    view.model.mapViewPosition,
                    opened,
                    MapsforgeThemes.DEFAULT,
                    false,
                    true,
                    false
                )
                view.setZoomLevelMin(metadata.zoomLevelMin)
                view.setZoomLevelMax(metadata.zoomLevelMax)
                view.model.mapViewPosition.setMapLimit(opened.boundingBox())
                view.layerManager.layers.add(0, layer)
                openedMap = opened
                candidate = null // MapView.destroyAll()/layer teardown now owns the data-store lifetime.
                val requestedCenter = currentRequest.cameraCommand?.viewport?.center?.takeIf { bounds.contains(it.latitude, it.longitude) }
                    ?: currentRequest.initialCenter?.takeIf { bounds.contains(it.latitude, it.longitude) }
                    ?: currentRequest.viewport?.center?.takeIf { bounds.contains(it.latitude, it.longitude) }
                val target = requestedCenter
                    ?: metadata.startPosition?.let { ru.dikora.app.data.PlaceCoordinates(it.latitude, it.longitude) }
                    ?: bounds.centerOrNull()
                if (target != null) view.setCenter(LatLong(target.latitude, target.longitude))
                val zoom = when {
                    currentRequest.cameraCommand != null -> currentRequest.cameraCommand?.viewport?.zoom
                    currentRequest.initialCenter != null -> 14
                    requestedCenter != null -> currentRequest.viewport?.zoom
                    else -> metadata.startZoomLevel?.toInt()
                }
                if (zoom != null) view.setZoomLevel(zoom.coerceIn(metadata.zoomLevelMin.toInt(), metadata.zoomLevelMax.toInt()).toByte())
                val rotation = currentRequest.cameraCommand?.viewport?.rotationDegrees
                    ?: currentRequest.viewport?.rotationDegrees
                    ?: 0f
                view.rotate(Rotation(rotation, view.width / 2f, view.height / 2f))
                renderMessage = null
            }
        } catch (cancelled: CancellationException) {
            candidate?.close()
            throw cancelled
        } catch (error: OutOfMemoryError) {
            candidate?.close()
            renderMessage = "Недостаточно памяти для открытия карты. Закройте другие приложения и повторите попытку."
            currentOnRendererError(renderMessage.orEmpty())
        } catch (error: Exception) {
            candidate?.close()
            renderMessage = error.message?.let { "Mapsforge не открыл карту: $it" } ?: "Mapsforge не смог открыть выбранную карту."
            currentOnRendererError(renderMessage.orEmpty())
        }
    }

    DisposableEffect(mapView, lifecycleOwner, entry.id) {
        val view = mapView
        val position = view?.model?.mapViewPosition
        val lifecycle = lifecycleOwner?.lifecycle
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> view?.onResume()
                Lifecycle.Event.ON_PAUSE -> view?.onPause()
                else -> Unit
            }
        }
        lifecycle?.addObserver(lifecycleObserver)
        val pendingUpdate = Runnable {
            val current = view ?: return@Runnable
            val center = current.model.mapViewPosition.center
            val update = MapViewport(
                center = ru.dikora.app.data.PlaceCoordinates(center.latitude, center.longitude),
                zoom = current.model.mapViewPosition.zoomLevel.toInt(),
                rotationDegrees = current.mapRotation.degrees
            )
            currentOnViewportChanged(update)
            val bounds = coverage
            if (bounds != null && !bounds.contains(center.latitude, center.longitude)) {
                renderMessage = "Текущая область просмотра вне покрытия этой карты."
            } else if (renderMessage?.startsWith("Текущая область") == true) {
                renderMessage = null
            }
        }
        val observer = object : org.mapsforge.map.model.common.Observer {
            override fun onChange() {
                mainHandler.removeCallbacks(pendingUpdate)
                mainHandler.postDelayed(pendingUpdate, 350L)
            }
        }
        position?.addObserver(observer)
        onDispose {
            lifecycle?.removeObserver(lifecycleObserver)
            if (lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) == true) view?.onPause()
            mainHandler.removeCallbacks(pendingUpdate)
            position?.removeObserver(observer)
            view?.let { map ->
                runCatching { map.destroyAll() }
            }
            openedMap?.let { runCatching { it.close() } }
            openedMap = null
            mapView = null
        }
    }

}

private fun syncPlaceMarkers(
    mapView: MapView,
    request: MapViewRequest,
    onPlaceSelected: (String) -> Unit,
    context: Context
) {
    val clusters = PlaceOverlayProvider.clusterPoints(request.points)
    val markerKey = buildString {
        append(request.selectedPlaceId.orEmpty())
        request.userPosition?.let { append("|user:").append(it.coordinates.latitude).append(',').append(it.coordinates.longitude).append(':').append(it.accuracyMeters).append(':').append(it.capturedAtEpochMillis) }
        clusters.forEach { cluster ->
            append('|').append(cluster.id).append(':').append(cluster.center.latitude).append(',').append(cluster.center.longitude)
            cluster.points.forEach { append(':').append(it.placeId).append(':').append(it.title).append(':').append(it.category.name).append(':').append(it.favorite) }
        }
    }
    val markerState = mapView.tag as? RendererViewState ?: RendererViewState()
    if (markerState.markerKey == markerKey) return

    // Only DIKORA-owned overlay layers are removed; the base tile renderer remains intact.
    val layers = mapView.layerManager.layers
    layers.filter { it is RendererOwnedLayer }.forEach { layer ->
        layers.remove(layer)
        layer.onDestroy()
    }
    clusters.forEach { cluster ->
        val selected = cluster.points.any { it.placeId == request.selectedPlaceId }
        val bitmap = createPlaceMarkerBitmap(context, cluster.points, selected)
        val marker = Marker(LatLong(cluster.center.latitude, cluster.center.longitude), bitmap, 0, -bitmap.height / 2)
        layers.add(DikoraOverlayLayer(marker))
    }
    request.userPosition?.let { user ->
        layers.add(LocationAccuracyLayer(mapView, user))
        val bitmap = createUserMarkerBitmap(context)
        val marker = Marker(LatLong(user.coordinates.latitude, user.coordinates.longitude), bitmap, 0, -bitmap.height / 2)
        layers.add(DikoraOverlayLayer(marker))
    }
    layers.add(PlaceTapLayer(mapView, clusters, request.selectedPlaceId) { point ->
        onPlaceSelected(point.placeId)
    })
    mapView.tag = markerState.copy(markerKey = markerKey)
}

private data class RendererViewState(
    val lastCommandId: Long? = null,
    val lastRequestedViewport: MapViewport? = null,
    val markerKey: String? = null
)

private interface RendererOwnedLayer

private class DikoraOverlayLayer(private val marker: Marker) : Layer(), RendererOwnedLayer {
    override fun draw(
        boundingBox: org.mapsforge.core.model.BoundingBox,
        zoomLevel: Byte,
        canvas: org.mapsforge.core.graphics.Canvas,
        topLeftPoint: Point,
        rotation: Rotation
    ) = marker.draw(boundingBox, zoomLevel, canvas, topLeftPoint, rotation)

    override fun getPosition(): LatLong = marker.position
    override fun onDestroy() = marker.onDestroy()
}

private class PlaceTapLayer(
    private val mapView: MapView,
    private val clusters: List<MapPlaceCluster>,
    private val selectedPlaceId: String?,
    private val onTapPlace: (MapPlacePoint) -> Unit
) : Layer(), RendererOwnedLayer {

    override fun draw(
        boundingBox: org.mapsforge.core.model.BoundingBox,
        zoomLevel: Byte,
        canvas: org.mapsforge.core.graphics.Canvas,
        topLeftPoint: Point,
        rotation: Rotation
    ) = Unit

    override fun onTap(tapLatLong: LatLong, layerXY: Point, tapXY: Point): Boolean {
        val hitCluster = clusters.mapNotNull { cluster ->
            val projected = mapView.mapViewProjection.toPixels(LatLong(cluster.center.latitude, cluster.center.longitude), true)
                ?: return@mapNotNull null
            val dx = projected.x - tapXY.x
            val dy = projected.y - tapXY.y
            cluster to (dx * dx + dy * dy)
        }.filter { it.second <= (48.0 * mapView.resources.displayMetrics.density).pow(2) }
            .minByOrNull { it.second }
            ?.first ?: return false
        val selectedIndex = hitCluster.points.indexOfFirst { it.placeId == selectedPlaceId }
        val next = if (hitCluster.points.size > 1) {
            hitCluster.points[(selectedIndex + 1).mod(hitCluster.points.size)]
        } else {
            hitCluster.points.first()
        }
        onTapPlace(next)
        return true
    }
}

private class LocationAccuracyLayer(
    private val mapView: MapView,
    private val user: MapUserPosition
) : Layer(), RendererOwnedLayer {
    private val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(48, 26, 127, 255)
        style = AndroidPaint.Style.FILL
    }

    override fun draw(
        boundingBox: org.mapsforge.core.model.BoundingBox,
        zoomLevel: Byte,
        canvas: org.mapsforge.core.graphics.Canvas,
        topLeftPoint: Point,
        rotation: Rotation
    ) {
        val center = mapView.mapViewProjection.toPixels(LatLong(user.coordinates.latitude, user.coordinates.longitude), true) ?: return
        val zoom = mapView.model.mapViewPosition.zoom
        val tileSize = mapView.model.displayModel.tileSize
        val worldPixels = tileSize * 2.0.pow(zoom)
        val cosLatitude = cos(Math.toRadians(user.coordinates.latitude)).coerceAtLeast(0.01)
        val radiusPixels = (user.accuracyMeters * worldPixels / (40_075_016.686 * cosLatitude)).coerceIn(2.0, 500.0)
        AndroidGraphicFactory.getCanvas(canvas).drawCircle(center.x.toFloat(), center.y.toFloat(), radiusPixels.toFloat(), paint)
    }
}

private object MapsforgeRuntime {
    @Volatile private var initialized = false

    fun initialize(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (!initialized) {
                AndroidGraphicFactory.createInstance(context.applicationContext)
                initialized = true
            }
        }
    }
}

private fun createPlaceMarkerBitmap(context: Context, points: List<MapPlacePoint>, selected: Boolean): org.mapsforge.core.graphics.Bitmap {
    val density = context.resources.displayMetrics.density
    val size = (48f * density).toInt().coerceAtLeast(48)
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    val fill = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = PlaceOverlayProvider.categoryColorRgb(points.first().category)
    }
    val center = size / 2f
    if (selected) {
        val outerGlow = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(120, 255, 255, 255)
            style = AndroidPaint.Style.STROKE
            strokeWidth = 6f * density
        }
        canvas.drawCircle(center, center, center * 0.46f, outerGlow)
    }
    canvas.drawCircle(center, center, center * 0.42f, fill)
    val ring = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = if (selected) android.graphics.Color.WHITE else android.graphics.Color.argb(220, 255, 255, 255)
        style = AndroidPaint.Style.STROKE
        strokeWidth = (if (selected) 4f else 2f) * density
    }
    canvas.drawCircle(center, center, center * 0.42f, ring)
    val text = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textAlign = AndroidPaint.Align.CENTER
        textSize = 13f * density
        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
    }
    val label = if (points.size > 1) points.size.toString() else points.first().title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "•"
    canvas.drawText(label, center, center - (text.ascent() + text.descent()) / 2f, text)
    if (points.any(MapPlacePoint::favorite)) {
        val star = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(255, 215, 0)
            textSize = 13f * density
        }
        canvas.drawText("★", size * 0.78f, size * 0.28f, star)
    }
    return AndroidGraphicFactory.convertToBitmap(BitmapDrawable(context.resources, bitmap))
}

private fun createUserMarkerBitmap(context: Context): org.mapsforge.core.graphics.Bitmap {
    val density = context.resources.displayMetrics.density
    val size = (28f * density).toInt().coerceAtLeast(28)
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    canvas.drawCircle(size / 2f, size / 2f, size * 0.42f, AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.BLUE })
    canvas.drawCircle(size / 2f, size / 2f, size * 0.42f, AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE; style = AndroidPaint.Style.STROKE; strokeWidth = 3f * density
    })
    return AndroidGraphicFactory.convertToBitmap(BitmapDrawable(context.resources, bitmap))
}

private fun MapFileInfo.toCoverage() = OfflineMapCoverage(
    boundingBox.minLatitude,
    boundingBox.minLongitude,
    boundingBox.maxLatitude,
    boundingBox.maxLongitude
)

private fun OfflineMapCoverage.centerOrNull(): ru.dikora.app.data.PlaceCoordinates? =
    ru.dikora.app.data.PlaceCoordinates((minLatitude + maxLatitude) / 2.0, (minLongitude + maxLongitude) / 2.0)
