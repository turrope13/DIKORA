package ru.dikora.app.ui.screens

import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.DikoraNatureMark
import ru.dikora.app.ui.theme.DikoraPalette
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.foundation.BorderStroke
import ru.dikora.app.ui.theme.DikoraSearchField
import ru.dikora.app.ui.theme.DikoraPageHeading
import ru.dikora.app.ui.theme.DikoraErrorState
import ru.dikora.app.ui.theme.DikoraLoadingState
import ru.dikora.app.ui.theme.DikoraAssetImage

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.location.Location
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import ru.dikora.app.data.CoordinateDisplayFormat
import ru.dikora.app.data.CoordinateInputResult
import ru.dikora.app.data.CoordinateValidator
import ru.dikora.app.data.PlaceCoordinateFormatter
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.GpsFixPolicy
import ru.dikora.app.data.GpsLocationProvider
import ru.dikora.app.data.PlaceCategory
import ru.dikora.app.data.PlaceDraft
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.PlaceLoadResult
import ru.dikora.app.data.PlaceRepository
import ru.dikora.app.data.PlaceSaveOutcome
import ru.dikora.app.data.PlaceDeleteOutcome
import ru.dikora.app.data.PlaceVisitHistoryOuting
import ru.dikora.app.data.PlaceVisitHistorySource
import ru.dikora.app.data.PlaceVisitLoadResult
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.export.mapExportRecord
import ru.dikora.app.data.map.OfflineMapCatalog
import ru.dikora.app.data.map.OfflineMapCatalogEntry
import ru.dikora.app.data.map.OfflineMapImportResult
import ru.dikora.app.data.map.OfflineMapCatalogSnapshot
import ru.dikora.app.data.map.OfflineMapState
import ru.dikora.app.data.map.OfflineMapVerificationResult
import ru.dikora.app.data.map.MapViewportStore
import ru.dikora.app.data.map.mapViewportStorageKey
import ru.dikora.app.ui.components.LocalExportButton
import ru.dikora.app.ui.map.MapBasemapAvailability
import ru.dikora.app.ui.map.selectMapBasemapProvider
import ru.dikora.app.ui.map.MapBasemapProvider
import ru.dikora.app.ui.map.MapPlacePoint
import ru.dikora.app.ui.map.MapViewRequest
import ru.dikora.app.ui.map.MapCameraCommand
import ru.dikora.app.ui.map.MapUserPosition
import ru.dikora.app.ui.map.MapViewport
import ru.dikora.app.ui.map.OnlineRasterBasemapProvider
import ru.dikora.app.ui.map.MapsforgeBasemapProvider
import ru.dikora.app.ui.map.MapScaleBar
import ru.dikora.app.ui.map.MapCompass
import ru.dikora.app.ui.map.PlaceOverlayProvider
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class PlaceHistoryFilter(val label: String) {
    ALL("Вся история"), VISITED("Есть посещения"), NEVER_VISITED("Нет связанной истории")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlacesScreen(
    repository: PlaceRepository,
    historySource: PlaceVisitHistorySource,
    placeVisitStore: PlaceVisitStore,
    onOpenOuting: (String) -> Unit,
    onCreateOutingAtPlace: (String) -> Unit = {},
    initialPlaceId: String? = null,
    onInitialPlaceConsumed: () -> Unit = {},
    initialCreateRequest: Int = 0,
    onInitialCreateConsumed: () -> Unit = {},
    basemapProvider: MapBasemapProvider? = null,
    onOpenWeather: (String) -> Unit = {},
    onOpenFieldMode: (String, String) -> Unit = { _, _ -> },
    onInitialPlaceBack: () -> Unit = {},
    onlineBasemapProvider: MapBasemapProvider? = null,
    networkMapsEnabled: Boolean = false
) {
    val outings by remember(historySource) { historySource.observeOutings() }.collectAsState(initial = emptyList())
    var visitLinks by remember(placeVisitStore) { mutableStateOf<PlaceVisitLoadResult?>(null) }
    LaunchedEffect(placeVisitStore, outings) {
        visitLinks = withContext(Dispatchers.IO) { placeVisitStore.load() }
    }
    var loadResult by remember(repository) { mutableStateOf<PlaceLoadResult?>(null) }
    var isLoadingPlaces by remember(repository) { mutableStateOf(true) }
    var searchText by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf<PlaceCategory?>(null) }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var coordinatesOnly by rememberSaveable { mutableStateOf(false) }
    var historyFilter by rememberSaveable { mutableStateOf(PlaceHistoryFilter.ALL) }
    var sortOption by rememberSaveable { mutableStateOf(PlaceSortOption.NEWEST) }
    var compactCards by rememberSaveable { mutableStateOf(false) }
    var showMapOverview by rememberSaveable { mutableStateOf(true) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showEditor by remember { mutableStateOf(false) }
    var showRoutes by remember { mutableStateOf(false) }
    var editingPlace by remember { mutableStateOf<PlaceEntry?>(null) }
    var selectedPlaceId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedPlace = selectedPlaceId?.let { id ->
        (loadResult as? PlaceLoadResult.Success)?.places?.singleOrNull { it.id == id }
    }
    var initialSearchPlaceId by rememberSaveable { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val offlineMapCatalog = remember(context) { OfflineMapCatalog(context) }
    val mapViewportStore = remember(context) { MapViewportStore(context) }
    var mapCatalog by remember { mutableStateOf(OfflineMapCatalogSnapshot(emptyList(), null, 0L)) }
    var activeMapFile by remember(mapCatalog.activeMapId) { mutableStateOf<java.io.File?>(null) }
    var mapImportMessage by remember { mutableStateOf<String?>(null) }
    var importingMap by remember { mutableStateOf(false) }
    var mapPendingDeletion by remember { mutableStateOf<OfflineMapCatalogEntry?>(null) }
    var mapPendingActivation by remember { mutableStateOf<OfflineMapCatalogEntry?>(null) }
    var mapPendingVerification by remember { mutableStateOf<OfflineMapCatalogEntry?>(null) }
    var showMapCatalog by remember { mutableStateOf(false) }
    var showLayerControls by remember { mutableStateOf(false) }
    var nearbyOrigin by remember { mutableStateOf<PlaceCoordinates?>(null) }
    var nearbyOriginLabel by remember { mutableStateOf("") }
    var showPlaceLayer by rememberSaveable { mutableStateOf(true) }
    var showUserLayer by rememberSaveable { mutableStateOf(true) }
    var mapUserPosition by remember { mutableStateOf<MapUserPosition?>(null) }
    var mapGpsMessage by remember { mutableStateOf<String?>(null) }
    var mapRendererMessage by remember { mutableStateOf<String?>(null) }
    var mapGpsBusy by remember { mutableStateOf(false) }
    var mapSelectedClusterIndex by remember { mutableIntStateOf(0) }
    var editingInitialCoordinates by remember { mutableStateOf<PlaceCoordinates?>(null) }
    var showPlaceDetail by rememberSaveable { mutableStateOf(false) }
    val mapFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            importingMap = true
            try {
                when (val result = offlineMapCatalog.import(uri)) {
                    is OfflineMapImportResult.Imported -> {
                        mapCatalog = offlineMapCatalog.snapshot()
                        mapImportMessage = "Проверяем ${result.entry.displayName} движком Mapsforge…"
                        when (val checked = offlineMapCatalog.verify(result.entry.id)) {
                            is OfflineMapVerificationResult.Opened -> mapImportMessage = "Mapsforge прочитал заголовок карты. Открытая карта может содержать повреждённые блоки; выберите её для просмотра."
                            is OfflineMapVerificationResult.Failed -> mapImportMessage = checked.reason
                        }
                    }
                    is OfflineMapImportResult.Rejected -> mapImportMessage = result.reason
                }
                mapCatalog = offlineMapCatalog.snapshot()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                mapImportMessage = failure.message ?: "Не удалось прочитать каталог карт."
            } finally {
                importingMap = false
            }
        }
    }
    LaunchedEffect(offlineMapCatalog) {
        runCatching { offlineMapCatalog.snapshot() }
            .onSuccess { mapCatalog = it }
            .onFailure { mapImportMessage = it.message ?: "Не удалось прочитать каталог карт." }
    }
    LaunchedEffect(mapCatalog.activeMapId) {
        val activeId = mapCatalog.activeMapId
        activeMapFile = null
        activeMapFile = if (activeId == null) null else runCatching { offlineMapCatalog.fileFor(activeId) }.getOrNull()
    }
    val mapNetworkPreferences = remember(context) { context.applicationContext.getSharedPreferences("map_network", 0) }
    var allowOnlineMap by rememberSaveable { mutableStateOf(mapNetworkPreferences.getBoolean("enabled", networkMapsEnabled)) }
    val defaultOnlineProvider = remember { OnlineRasterBasemapProvider() }
    val mapProvider = remember(basemapProvider, mapCatalog.activeMap, activeMapFile, onlineBasemapProvider, allowOnlineMap) {
        basemapProvider ?: selectMapBasemapProvider(MapsforgeBasemapProvider(mapCatalog.activeMap, activeMapFile), onlineBasemapProvider ?: defaultOnlineProvider, allowOnlineMap)
    }
    val viewportKey = (mapProvider.availability as? MapBasemapAvailability.Available)?.let {
        mapViewportStorageKey(it.offlineCapable, mapCatalog.activeMapId)
    }
    // A renderer and its pending callbacks may only access their own camera state.
    var mapViewport by remember(viewportKey) { mutableStateOf<MapViewport?>(null) }
    var viewportReady by remember(viewportKey) { mutableStateOf(viewportKey == null) }
    var mapCameraCommandId by remember(viewportKey) { mutableLongStateOf(0L) }
    var mapCameraCommand by remember(viewportKey) { mutableStateOf<MapCameraCommand?>(null) }
    LaunchedEffect(viewportKey) {
        val key = viewportKey ?: return@LaunchedEffect
        mapViewport = withContext(Dispatchers.IO) { mapViewportStore.load(key) }
        viewportReady = true
    }
    LaunchedEffect(viewportKey, viewportReady, mapViewport) {
        val key = viewportKey ?: return@LaunchedEffect
        val current = mapViewport ?: return@LaunchedEffect
        if (!viewportReady) return@LaunchedEffect
        kotlinx.coroutines.delay(600L)
        withContext(Dispatchers.IO) { mapViewportStore.save(key, current) }
    }
    val mapGpsProvider = remember(context) { GpsLocationProvider(context) }
    fun requestMapGps() {
        if (mapGpsBusy) return
        mapGpsBusy = true
        mapUserPosition = null
        scope.launch {
            mapGpsMessage = "Ожидаем свежую позицию GPS с точностью до 100 м…"
            try {
                val fix = withTimeout(30_000L) { mapGpsProvider.requestSingleFix() }
                if (!CoordinateValidator.isValid(fix.latitude, fix.longitude)) {
                    mapGpsMessage = "GPS вернул некорректные координаты."
                } else if (!GpsFixPolicy.isAcceptableAccuracy(fix.accuracy.takeIf { fix.hasAccuracy() })) {
                    mapGpsMessage = "Точность хуже допустимых ±100 м; позиция не принята."
                } else {
                    val position = MapUserPosition(PlaceCoordinates(fix.latitude, fix.longitude), fix.accuracy, fix.time)
                    mapUserPosition = position
                    mapGpsMessage = "Разовый GPS-фикс от ${SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(fix.time))} · ±${fix.accuracy.toInt()} м; не отслеживается"
                    mapCameraCommandId++
                    mapCameraCommand = MapCameraCommand(mapCameraCommandId, MapViewport(position.coordinates, mapViewport?.zoom ?: 14))
                }
            } catch (_: kotlinx.coroutines.TimeoutCancellationException) {
                mapGpsMessage = "Нет свежего GPS-фикса за 30 секунд. Попробуйте снова на открытом месте."
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: SecurityException) {
                mapGpsMessage = error.message ?: "Разрешение точной геолокации не выдано."
            } catch (error: Exception) {
                mapGpsMessage = error.message ?: "GPS сейчас недоступен. Проверьте, включена ли геолокация устройства."
            } finally {
                mapGpsBusy = false
            }
        }
    }
    fun centerMapAt(coordinates: PlaceCoordinates, zoom: Int = mapViewport?.zoom ?: 14) {
        mapCameraCommandId += 1
        mapCameraCommand = MapCameraCommand(
            mapCameraCommandId,
            MapViewport(coordinates, zoom, mapViewport?.rotationDegrees ?: 0f)
        )
    }
    val mapGpsPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        ) requestMapGps() else {
            mapUserPosition = null
            mapGpsMessage = "Разрешение точной геолокации не выдано. Положение не запрашивалось."
        }
    }

    LaunchedEffect(repository) {
        isLoadingPlaces = true
        try {
            loadResult = loadPlacesOnIo(repository)
        } finally {
            isLoadingPlaces = false
        }
    }
    LaunchedEffect(initialPlaceId, loadResult) {
        val targetId = initialPlaceId ?: return@LaunchedEffect
        val loadedPlaces = (loadResult as? PlaceLoadResult.Success)?.places ?: return@LaunchedEffect
        selectedPlaceId = loadedPlaces.singleOrNull { it.id == targetId }?.id
        initialSearchPlaceId = selectedPlaceId
        showPlaceDetail = false
        showMapOverview = true
        if (selectedPlaceId == null) message = "Место MAP больше не найдено или его ID неоднозначен. Запись и связи не изменены."
        onInitialPlaceConsumed()
    }
    fun closePlaceDetail() {
        val returnToSearch = selectedPlaceId != null && selectedPlaceId == initialSearchPlaceId
        showPlaceDetail = false
        selectedPlaceId = null
        initialSearchPlaceId = null
        if (returnToSearch) onInitialPlaceBack()
    }
    BackHandler(enabled = showPlaceDetail || selectedPlaceId != null || showEditor) {
        when {
            showEditor -> {
                showEditor = false
                editingPlace = null
                editingInitialCoordinates = null
            }
            else -> closePlaceDetail()
        }
    }
    LaunchedEffect(initialCreateRequest, loadResult) {
        if (initialCreateRequest > 0 && loadResult is PlaceLoadResult.Success) {
            showMapOverview = false
            editingPlace = null
            editingInitialCoordinates = null
            selectedPlaceId = null
            showEditor = true
            onInitialCreateConsumed()
        }
    }

    fun reload() {
        scope.launch {
            isLoadingPlaces = true
            try {
                loadResult = loadPlacesOnIo(repository)
            } finally {
                isLoadingPlaces = false
            }
        }
    }

    val places = (loadResult as? PlaceLoadResult.Success)?.places.orEmpty()
    val uniqueLivePlaceIds = places.groupingBy(PlaceEntry::id).eachCount()
        .filterValues { it == 1 }.keys
    val successfulLinks = (visitLinks as? PlaceVisitLoadResult.Success)?.links
    val historyAvailable = successfulLinks != null
    LaunchedEffect(visitLinks) {
        if (visitLinks is PlaceVisitLoadResult.Failure) historyFilter = PlaceHistoryFilter.ALL
    }
    val lastVisitedAtByPlaceId = remember(outings, places, visitLinks, placeVisitStore) {
        if (successfulLinks == null) emptyMap<String, Long>() else outings.mapNotNull { outing ->
            placeVisitStore.effectivePlaceId(successfulLinks, outing.id, outing.updatedAt)
                ?.takeIf { it in uniqueLivePlaceIds }
                ?.let { placeId -> placeId to outing.startedAt }
        }.groupBy({ it.first }, { it.second }).mapValues { (_, timestamps) -> timestamps.maxOrNull() ?: 0L }
    }
    val normalizedSearch = searchText.trim().lowercase(Locale.ROOT)
    val visible = places.filter { place ->
        (normalizedSearch.isBlank() || place.name.lowercase(Locale.ROOT).contains(normalizedSearch) ||
            place.description.lowercase(Locale.ROOT).contains(normalizedSearch)) &&
            (selectedCategory == null || place.category == selectedCategory) &&
            (!favoritesOnly || place.isFavorite) &&
            (!coordinatesOnly || (place.latitude != null && place.longitude != null)) &&
            (historyFilter == PlaceHistoryFilter.ALL || !historyAvailable || when (historyFilter) {
                PlaceHistoryFilter.ALL -> true
                PlaceHistoryFilter.VISITED -> place.id in lastVisitedAtByPlaceId
                PlaceHistoryFilter.NEVER_VISITED -> place.id !in lastVisitedAtByPlaceId
            })
    }.let { filtered ->
        when (sortOption) {
            PlaceSortOption.NEWEST -> filtered.sortedWith(compareByDescending<PlaceEntry> { it.createdAt }.thenBy { it.name.lowercase(Locale.ROOT) })
            PlaceSortOption.NAME -> filtered.sortedBy { it.name.lowercase(Locale.ROOT) }
            PlaceSortOption.LAST_VISITED -> filtered.sortedWith(
                compareByDescending<PlaceEntry> { lastVisitedAtByPlaceId[it.id] ?: Long.MIN_VALUE }
                    .thenBy { it.name.lowercase(Locale.ROOT) }
            )
        }
    }
    val quickFavorites = places.filter(PlaceEntry::isFavorite).sortedByDescending(PlaceEntry::createdAt).take(3)
    val quickRecent = lastVisitedAtByPlaceId.entries.sortedByDescending { it.value }.take(3)
        .mapNotNull { (id, _) -> places.singleOrNull { it.id == id } }
    val pointsForMap = places.mapNotNull { place ->
        val lat = place.latitude
        val lon = place.longitude
        if (lat != null && lon != null && CoordinateValidator.isValid(lat, lon) && place.id in uniqueLivePlaceIds) {
            MapPlacePoint(place.id, place.name, PlaceCoordinates(lat, lon), place.category, place.isFavorite)
        } else null
    }
    val mapRequest = MapViewRequest(
        points = pointsForMap.filter { showPlaceLayer },
        selectedPlaceId = selectedPlace?.id?.takeIf { showPlaceLayer && it in uniqueLivePlaceIds },
        initialCenter = pointsForMap.firstOrNull { it.placeId == selectedPlace?.id && it.placeId in uniqueLivePlaceIds }?.coordinates,
        userPosition = mapUserPosition.takeIf { showUserLayer },
        viewport = mapViewport,
        cameraCommand = mapCameraCommand
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = DikoraTokens.pageGutter, vertical = DikoraTokens.spaceSmall),
        verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)
    ) {
        item {
            Surface(color = DikoraPalette.ForestGreen, shape = RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showMapCatalog = true }) { Icon(Icons.Rounded.Layers, contentDescription = "Карты и офлайн", tint = Color.White) }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        DikoraNatureMark(Modifier.size(width = 94.dp, height = 30.dp), Color.White)
                        Text("DALVETER", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    IconButton(onClick = { showLayerControls = true }) { Icon(Icons.Rounded.Place, contentDescription = "Слои карты", tint = Color.White) }
                }
            }
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
                    FilterChip(selected = showMapOverview, onClick = { showMapOverview = true }, label = { Text("Карта") })
                    TextButton(onClick = { showRoutes = true }, enabled = loadResult is PlaceLoadResult.Success) { Text("Маршруты") }
                    FilterChip(selected = !showMapOverview, onClick = { showMapOverview = false }, label = { Text("Сохранённое") })
                }
            }
        }

        if (showMapOverview) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)) {
                    val selectedMapPlace = selectedPlace
                    val viewportHeight = (LocalConfiguration.current.screenHeightDp.dp - 220.dp).coerceIn(240.dp, 640.dp)
                    Box(
                        Modifier.fillMaxWidth().height(viewportHeight).clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        when {
                            isLoadingPlaces -> DikoraLoadingState(label = "Подготавливаем сохранённые точки")
                            loadResult is PlaceLoadResult.Failure -> ErrorCard((loadResult as PlaceLoadResult.Failure).message) { reload() }
                            !viewportReady -> DikoraLoadingState(label = "Восстанавливаем положение карты")
                            else -> when (val availability = mapProvider.availability) {
                                is MapBasemapAvailability.Unavailable -> MapUnavailableCard(pointsForMap.size, selectedMapPlace?.name, availability.explanation)
                                is MapBasemapAvailability.Available -> {
                                    androidx.compose.runtime.key(viewportKey) {
                                    mapProvider.Content(
                                        request = mapRequest,
                                        modifier = Modifier.fillMaxSize(),
                                        onPlaceSelected = { placeId ->
                                            val place = places.singleOrNull { it.id == placeId }
                                            if (place != null && place.id in uniqueLivePlaceIds) {
                                                selectedPlaceId = place.id
                                                showPlaceDetail = false
                                                val lat = place.latitude
                                                val lon = place.longitude
                                                if (lat != null && lon != null) centerMapAt(PlaceCoordinates(lat, lon))
                                            }
                                        },
                                        onViewportChanged = { mapViewport = it },
                                        onRendererError = { mapRendererMessage = it.takeIf(String::isNotBlank) }
                                    )
                                    }
                                }
                            }
                        }
                        MapCompass(
                            rotationDegrees = mapViewport?.rotationDegrees ?: 0f,
                            onResetNorth = {
                                val current = mapViewport
                                if (current != null) {
                                    mapCameraCommandId++
                                    mapCameraCommand = MapCameraCommand(mapCameraCommandId, current.copy(rotationDegrees = 0f))
                                }
                            },
                            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                        )
                        Column(Modifier.align(Alignment.CenterEnd).padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            MapReferenceControl(Icons.Rounded.MyLocation, if (mapGpsBusy) "GPS…" else "Моё местоположение", !mapGpsBusy) {
                                val position = mapUserPosition
                                if (position != null) centerMapAt(position.coordinates)
                                else {
                                    val fineGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                    if (fineGranted) requestMapGps() else mapGpsPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
                                }
                            }
                            MapReferenceControl(Icons.Rounded.Add, "Приблизить", mapViewport != null && mapProvider.availability is MapBasemapAvailability.Available) { mapViewport?.let { centerMapAt(it.center, it.zoom + 1) } }
                            MapReferenceControl(Icons.Rounded.Remove, "Отдалить", mapViewport != null && mapProvider.availability is MapBasemapAvailability.Available) { mapViewport?.let { centerMapAt(it.center, it.zoom - 1) } }
                            MapReferenceControl(Icons.Rounded.Layers, "Слои карты", true) { showLayerControls = true }
                        }
                        MapScaleBar(
                            viewport = mapViewport,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(start = 8.dp, bottom = 8.dp)
                        )
                    }
                    mapCatalog.activeMap?.let { active -> Text("Активная карта: ${active.displayName}", style = MaterialTheme.typography.labelMedium) }
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Рядом с вами", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(if (mapUserPosition == null) "Для расчёта расстояний нужна GPS-позиция." else "Расстояния по прямой от последней GPS-позиции.", style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = {
                                nearbyOrigin = mapUserPosition?.coordinates
                                nearbyOriginLabel = "Последний GPS-фикс"
                            }, enabled = mapUserPosition != null && loadResult is PlaceLoadResult.Success) { Text("Ближайшие сохранённые места") }
                            OutlinedButton(onClick = { showMapOverview = false }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Rounded.Search, null); Spacer(Modifier.width(6.dp)); Text("Поиск по сохранённым местам") }
                        }
                    }
                    selectedMapPlace?.let { place ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = DikoraTokens.cardRadiusLarge,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        place.photoFileNames.firstOrNull()?.let { photo ->
                                            PlacePhoto(repository.photoFile(photo), Modifier.size(56.dp))
                                        }
                                        Column(Modifier.weight(1f)) {
                                            Text(place.name.ifBlank { "Место без названия" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${place.category.label}${if (place.isFavorite) " · ★ Избранное" else ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                        IconButton(onClick = ::closePlaceDetail) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Закрыть карточку места")
                                        }
                                    }
                                    if (place.description.isNotBlank()) Text(place.description, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    val latitude = place.latitude
                                    val longitude = place.longitude
                                    if (latitude != null && longitude != null) {
                                        Text("${"%.5f".format(Locale.ROOT, latitude)}, ${"%.5f".format(Locale.ROOT, longitude)} · посещения: ${if (place.id in lastVisitedAtByPlaceId) formatPlaceDate(lastVisitedAtByPlaceId[place.id]!!) else "нет связанных записей"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        val user = mapUserPosition
                                        if (user != null) {
                                            ru.dikora.app.data.map.OfflineGeodesy.leg(user.coordinates, PlaceCoordinates(latitude, longitude))?.let { leg ->
                                                val direction = leg.bearingDegrees?.let { degrees ->
                                                    " · ${ru.dikora.app.data.map.OfflineGeodesy.cardinalDirection(degrees)} ${"%.0f".format(Locale.ROOT, degrees)}°"
                                                }.orEmpty()
                                                Text("${PlaceOverlayProvider.formatDistance(leg.meters)} по прямой$direction · не маршрут", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                    }
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        androidx.compose.material3.OutlinedButton(
                                            onClick = { showPlaceDetail = true },
                                            modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)
                                        ) { Text("Карточка") }
                                        if (latitude != null && longitude != null) {
                                            androidx.compose.material3.OutlinedButton(
                                                onClick = { centerMapAt(PlaceCoordinates(latitude, longitude), 16) },
                                                modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)
                                            ) { Text("В центр") }
                                        }
                                        androidx.compose.material3.OutlinedButton(
                                            onClick = {
                                                selectedPlaceId = null
                                                editingPlace = place
                                                editingInitialCoordinates = null
                                                showEditor = true
                                            },
                                            modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)
                                        ) { Text("Изменить") }
                                        IconButton(
                                            onClick = {
                                                scope.launch {
                                                    repository.setFavorite(place.id, !place.isFavorite)
                                                        .onSuccess { reload() }
                                                }
                                            }
                                        ) {
                                            Icon(
                                                if (place.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                                contentDescription = if (place.isFavorite) "Убрать из избранного" else "В избранное",
                                                tint = if (place.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        androidx.compose.material3.OutlinedButton(
                                            onClick = { showPlaceDetail = true },
                                            modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)
                                        ) { Text("История") }
                                    }
                                }
                            }
                        }
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(onClick = { showMapCatalog = true }) { Text("Карты · ${mapCatalog.entries.size}") }
                        TextButton(onClick = {
                            val center = mapViewport?.center ?: selectedMapPlace?.let { place ->
                                if (place.latitude != null && place.longitude != null) PlaceCoordinates(place.latitude, place.longitude) else null
                            }
                            if (center != null) {
                                val current = mapViewport ?: MapViewport(center, 14)
                                mapCameraCommandId++
                                mapCameraCommand = MapCameraCommand(mapCameraCommandId, current.copy(center = center, rotationDegrees = current.rotationDegrees + 45f))
                            }
                        }, modifier = Modifier.heightIn(min = DikoraTokens.touchTarget), enabled = mapCatalog.activeMap != null) { Text("Поворот") }
                        androidx.compose.material3.OutlinedButton(
                            onClick = {
                                editingPlace = null
                                editingInitialCoordinates = mapUserPosition?.coordinates
                                showEditor = true
                            },
                            enabled = !mapGpsBusy && mapUserPosition != null && loadResult is PlaceLoadResult.Success,
                            modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)
                        ) { Text("Сохранить GPS") }
                    }
                    Text(
                        when {
                            mapGpsMessage != null -> mapGpsMessage.orEmpty()
                            mapUserPosition != null -> "Текущая GPS-позиция · ±${mapUserPosition!!.accuracyMeters.toInt()} м · ${pointsForMap.size} сохранённых точек"
                            else -> "${pointsForMap.size} мест с координатами · нет фонового отслеживания"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (mapGpsMessage != null && mapUserPosition == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    (mapProvider.availability as? MapBasemapAvailability.Available)?.let { available ->
                        Text("${if (available.offlineCapable) "Офлайн" else "Онлайн"} · ${available.attribution}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    TextButton(onClick = {
                        mapRendererMessage = null
                        allowOnlineMap = !allowOnlineMap
                        mapNetworkPreferences.edit().putBoolean("enabled", allowOnlineMap).apply()
                    }) { Text(if (allowOnlineMap) "Отключить онлайн-карту" else "Включить онлайн-карту") }
                    if (!allowOnlineMap) {
                        Text("Онлайн-карта передаёт серверу IP-адрес и область просмотра.", style = MaterialTheme.typography.bodySmall)
                    }
                    if (mapProvider.availability is MapBasemapAvailability.Unavailable) {
                        Text("Подложка пока недоступна. GPS и сохранённые места работают без неё.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    mapRendererMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                    mapImportMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    OutlinedButton(onClick = {
                        nearbyOrigin = mapViewport?.center
                        nearbyOriginLabel = "Центр карты"
                    }, enabled = mapViewport != null && loadResult is PlaceLoadResult.Success, modifier = Modifier.fillMaxWidth()) { Text("Ближайшие места к центру карты") }
                    mapUserPosition?.let { position ->
                        OutlinedButton(onClick = {
                            nearbyOrigin = position.coordinates
                            nearbyOriginLabel = "Последний GPS-фикс · " + SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(position.capturedAtEpochMillis))
                        }, enabled = loadResult is PlaceLoadResult.Success, modifier = Modifier.fillMaxWidth()) { Text("Ближайшие места к GPS-позиции") }
                    }
                    if (mapUserPosition != null) {
                        TextButton(onClick = {
                            val position = mapUserPosition ?: return@TextButton
                            editingPlace = null
                            editingInitialCoordinates = position.coordinates
                            showEditor = true
                        }, modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget)) { Text("Сохранить текущую позицию как место…") }
                    }
                }
            }
        } else {
            item {
                DikoraSearchField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    label = "Поиск по названию и описанию"
                )
                Spacer(Modifier.height(4.dp))
                Text("Места по категориям", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = selectedCategory == null, onClick = { selectedCategory = null }, label = { Text("Все · ${places.size}") })
                    PlaceCategory.entries.forEach { category ->
                        val count = places.count { it.category == category }
                        FilterChip(
                            selected = selectedCategory == category,
                            onClick = { selectedCategory = if (selectedCategory == category) null else category },
                            label = { Text("${category.label} · $count") }
                        )
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = favoritesOnly,
                        onClick = { favoritesOnly = !favoritesOnly },
                        label = { Text("Избранное") },
                        leadingIcon = { Icon(Icons.Rounded.Favorite, contentDescription = null, modifier = Modifier.size(17.dp)) }
                    )
                    FilterChip(
                        selected = coordinatesOnly,
                        onClick = { coordinatesOnly = !coordinatesOnly },
                        label = { Text("Есть координаты") },
                        leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(17.dp)) }
                    )
                    PlaceHistoryFilter.entries.forEach { option ->
                        FilterChip(
                            selected = historyFilter == option,
                            enabled = historyAvailable,
                            onClick = { historyFilter = option },
                            label = { Text(option.label) }
                        )
                    }
                }
                if (visitLinks is PlaceVisitLoadResult.Failure) {
                    Text("История посещений недоступна: ${(visitLinks as PlaceVisitLoadResult.Failure).message}. Фильтр по истории отключён.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box {
                        androidx.compose.material3.OutlinedButton(onClick = { showSortMenu = true }, shape = DikoraTokens.controlRadius) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("  ${sortOption.label}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        androidx.compose.material3.DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                            PlaceSortOption.entries.forEach { option ->
                                androidx.compose.material3.DropdownMenuItem(
                                    text = { Text(option.label) },
                                    onClick = { sortOption = option; showSortMenu = false }
                                )
                            }
                        }
                    }
                    FilterChip(selected = !compactCards, onClick = { compactCards = false }, label = { Text("Карточки") })
                    FilterChip(selected = compactCards, onClick = { compactCards = true }, label = { Text("Компактно") })
                }
                Button(
                    onClick = { editingPlace = null; showEditor = true },
                    enabled = loadResult is PlaceLoadResult.Success && !isLoadingPlaces,
                    modifier = Modifier.fillMaxWidth().height(DikoraTokens.controlHeight),
                    shape = DikoraTokens.controlRadius
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Добавить место", fontWeight = FontWeight.SemiBold)
                }
                (visitLinks as? PlaceVisitLoadResult.Failure)?.let { failure ->
                    Text("История посещений временно недоступна: ${failure.message}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                if (quickFavorites.isNotEmpty()) {
                    Text("ИЗБРАННОЕ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        quickFavorites.forEach { place ->
                            PlaceQuickChip(place, "Избранное") {
                                scope.launch {
                                    visitLinks = withContext(Dispatchers.IO) { placeVisitStore.load() }
                                    selectedPlaceId = place.id
                                    showPlaceDetail = true
                                }
                            }
                        }
                    }
                }
                if (quickRecent.isNotEmpty()) {
                    Text("НЕДАВНО ПОСЕЩАЛИСЬ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        quickRecent.forEach { place ->
                            PlaceQuickChip(place, "${formatPlaceDate(lastVisitedAtByPlaceId[place.id] ?: place.createdAt)}") {
                                scope.launch {
                                    visitLinks = withContext(Dispatchers.IO) { placeVisitStore.load() }
                                    selectedPlaceId = place.id
                                    showPlaceDetail = true
                                }
                            }
                        }
                    }
                }
                Text("МЕСТА · ${visible.size} из ${places.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            when (val result = loadResult) {
                null -> item { DikoraLoadingState(label = "Загружаем места") }
                is PlaceLoadResult.Failure -> item { ErrorCard(result.message) { reload() } }
                is PlaceLoadResult.Success -> when {
                    places.isEmpty() -> item { EmptyPlacesState { editingPlace = null; showEditor = true } }
                    visible.isEmpty() -> item {
                        Text("По этим условиям места не найдены.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    else -> itemsIndexed(visible, key = { index, place -> "${place.id}-$index" }) { _, place ->
                        PlaceCard(
                            place = place,
                            photoFile = place.photoFileNames.firstOrNull()?.let(repository::photoFile),
                            repository = repository,
                            compact = compactCards,
                            lastVisitedAt = lastVisitedAtByPlaceId[place.id],
                            onOpen = {
                                scope.launch {
                                    visitLinks = withContext(Dispatchers.IO) { placeVisitStore.load() }
                                    selectedPlaceId = place.id
                                    showPlaceDetail = true
                                }
                            },
                            onFavorite = {
                                scope.launch {
                                    repository.setFavorite(place.id, !place.isFavorite)
                                        .onSuccess { reload() }
                                        .onFailure { message = it.message ?: "Не удалось изменить избранное." }
                                }
                            }
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(DikoraTokens.pageGutter)) }
    }

    if (showRoutes) RouteStudioDialog((loadResult as? PlaceLoadResult.Success)?.places.orEmpty()) { showRoutes = false }
    if (showEditor) {
        PlaceEditorDialog(
            repository = repository,
            initial = editingPlace,
            initialCoordinates = editingInitialCoordinates,
            onDismiss = { showEditor = false; editingInitialCoordinates = null },
            onSaved = { outcome ->
                showEditor = false
                editingInitialCoordinates = null
                reload()
                selectedPlaceId = outcome.place.id
                showPlaceDetail = true
                if (outcome.photosLeftBehind > 0) {
                    message = "Место сохранено, но ${outcome.photosLeftBehind} старых фото не удалось удалить. Они остались в закрытом хранилище приложения."
                }
            }
        )
    }
    nearbyOrigin?.let { origin ->
        NearbySavedPlacesDialog(origin, nearbyOriginLabel, places, onDismiss = { nearbyOrigin = null }) { place ->
            nearbyOrigin = null
            selectedPlaceId = place.id
            showPlaceDetail = true
            scope.launch { visitLinks = withContext(Dispatchers.IO) { placeVisitStore.load() } }
        }
    }
    if (showLayerControls) {
        AlertDialog(
            onDismissRequest = { showLayerControls = false },
            title = { Text("Доступные слои") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Показывайте только имеющиеся локальные данные. Новые базовые слои и онлайн-источники не подключены.", style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { showPlaceLayer = !showPlaceLayer }, modifier = Modifier.fillMaxWidth()) { Text("${if (showPlaceLayer) "☑" else "☐"} Сохранённые места (${pointsForMap.size})") }
                    TextButton(onClick = { showUserLayer = !showUserLayer }, modifier = Modifier.fillMaxWidth(), enabled = mapUserPosition != null) { Text("${if (showUserLayer) "☑" else "☐"} Текущая GPS-позиция${if (mapUserPosition == null) " · запросите GPS" else ""}") }
                    Text("Базовая карта: ${mapCatalog.activeMap?.displayName ?: "не выбрана"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(onClick = { showLayerControls = false }) { Text("Готово") } }
        )
    }
    if (showMapCatalog) {
        AlertDialog(
            onDismissRequest = { showMapCatalog = false },
            title = { Text("Локальный каталог карт") },
            text = {
                Column(Modifier.heightIn(max = dialogContentMaxHeight(520.dp)).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${mapCatalog.entries.size} файлов · ${formatMapBytes(mapCatalog.totalBytes)}. Только Mapsforge .map; источник и права могут быть неизвестны.", style = MaterialTheme.typography.bodySmall)
                    mapCatalog.entries.forEach { entry ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(entry.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text("${formatMapBytes(entry.byteCount)} · ${mapStateLabel(entry.state)}${if (mapCatalog.activeMapId == entry.id) " · АКТИВНА" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Text("Дата импорта: ${SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(entry.importedAtEpochMillis))}", style = MaterialTheme.typography.bodySmall)
                                entry.formatVersion?.let { Text("Формат: Mapsforge binary v$it (поддерживается движком)", style = MaterialTheme.typography.bodySmall) }
                                entry.coverage?.let { bounds -> Text("Покрытие: ${"%.3f".format(Locale.ROOT, bounds.minLatitude)}, ${"%.3f".format(Locale.ROOT, bounds.minLongitude)} — ${"%.3f".format(Locale.ROOT, bounds.maxLatitude)}, ${"%.3f".format(Locale.ROOT, bounds.maxLongitude)}", style = MaterialTheme.typography.bodySmall) }
                                Text("SHA-256: ${entry.sha256}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Источник/атрибуция: ${entry.attribution ?: entry.sourceComment ?: "не указаны"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                entry.stateMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(
                                        enabled = !importingMap && entry.state != OfflineMapState.VERIFYING,
                                        onClick = {
                                            mapPendingVerification = entry
                                            scope.launch {
                                                importingMap = true
                                                mapCatalog = mapCatalog.copy(entries = mapCatalog.entries.map { if (it.id == entry.id) it.copy(state = OfflineMapState.VERIFYING, stateMessage = "Проверяем движком Mapsforge…") else it })
                                                try {
                                                    when (val result = offlineMapCatalog.verify(entry.id)) {
                                                        is OfflineMapVerificationResult.Opened -> mapImportMessage = "Заголовок Mapsforge прочитан: ${entry.displayName}. Полная целостность всех блоков не гарантируется."
                                                        is OfflineMapVerificationResult.Failed -> mapImportMessage = result.reason
                                                    }
                                                    mapCatalog = offlineMapCatalog.snapshot()
                                                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                                    throw cancelled
                                                } catch (failure: Exception) {
                                                    mapImportMessage = failure.message ?: "Проверка файла не завершена."
                                                } finally {
                                                    mapPendingVerification = null
                                                    importingMap = false
                                                }
                                            }
                                        }
                                    ) { Text(if (entry.state == OfflineMapState.VERIFYING) "Проверка…" else "Проверить") }
                                    TextButton(
                                        enabled = !importingMap && (entry.state == OfflineMapState.RENDERER_OPENED || entry.state == OfflineMapState.RENDER_VERIFIED) && mapCatalog.activeMapId != entry.id,
                                        onClick = { mapPendingActivation = entry }
                                    ) { Text(if (mapCatalog.activeMapId == entry.id) "Используется" else "Выбрать") }
                                    IconButton(onClick = { mapPendingDeletion = entry }, enabled = !importingMap) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Удалить только этот файл карты")
                                    }
                                }
                            }
                        }
                    }
                    if (mapCatalog.entries.isEmpty()) Text("Каталог пуст. Импортируйте файл через SAF.", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { mapFilePicker.launch(arrayOf("*/*")) }, enabled = !importingMap) { Text("Импорт .map") }
            },
            dismissButton = { TextButton(onClick = { showMapCatalog = false }) { Text("Готово") } }
        )
    }
    mapPendingActivation?.let { entry ->
        AlertDialog(
            onDismissRequest = { mapPendingActivation = null },
            title = { Text("Переключить офлайн-карту?") },
            text = { Text("Будет активирован файл ${entry.displayName}. Предыдущая карта перестанет использоваться; места и их координаты не изменятся.") },
            confirmButton = {
                TextButton(onClick = {
                    mapPendingActivation = null
                    scope.launch {
                        importingMap = true
                        try {
                            offlineMapCatalog.activate(entry.id)
                                .onSuccess { mapCatalog = offlineMapCatalog.snapshot(); mapImportMessage = "Активна карта ${entry.displayName}." }
                                .onFailure { mapImportMessage = it.message ?: "Не удалось активировать карту." }
                        } catch (cancelled: kotlinx.coroutines.CancellationException) {
                            throw cancelled
                        } catch (failure: Exception) {
                            mapImportMessage = failure.message ?: "Не удалось активировать карту."
                        } finally {
                            importingMap = false
                        }
                    }
                }) { Text("Переключить") }
            },
            dismissButton = { TextButton(onClick = { mapPendingActivation = null }) { Text("Отмена") } }
        )
    }
    mapPendingDeletion?.let { entry ->
        AlertDialog(
            onDismissRequest = { mapPendingDeletion = null },
            title = { Text("Удалить импортированный файл?") },
            text = { Text(if (mapCatalog.activeMapId == entry.id) "Активная карта будет отключена. Будет удалён только этот app-private файл; места, фотографии, JOURNAL, GEAR и PLANNER не затрагиваются." else "Будет удалён только этот app-private файл. Места, фотографии и записи других разделов не затрагиваются.") },
            confirmButton = {
                TextButton(onClick = {
                    mapPendingDeletion = null
                    scope.launch {
                        importingMap = true
                        try {
                            if (mapCatalog.activeMapId == entry.id) {
                                offlineMapCatalog.deactivate().getOrThrow()
                                mapCatalog = offlineMapCatalog.snapshot()
                                androidx.compose.runtime.withFrameNanos { }
                            }
                            offlineMapCatalog.remove(entry.id).getOrThrow()
                            mapCatalog = offlineMapCatalog.snapshot()
                            mapImportMessage = "Файл удалён из локального каталога."
                        } catch (cancelled: kotlinx.coroutines.CancellationException) {
                            throw cancelled
                        } catch (failure: Exception) {
                            mapImportMessage = failure.message ?: "Не удалось удалить карту."
                            mapCatalog = runCatching { offlineMapCatalog.snapshot() }.getOrDefault(mapCatalog)
                        } finally {
                            importingMap = false
                        }
                    }
                }) { Text("Удалить") }
            },
            dismissButton = { TextButton(onClick = { mapPendingDeletion = null }) { Text("Отмена") } }
        )
    }
    if (showPlaceDetail) selectedPlace?.let { place ->
        PlaceDetailDialog(
            place = place,
            repository = repository,
            visitLinks = visitLinks,
            placeVisitStore = placeVisitStore,
            outings = outings,
            livePlaceIds = uniqueLivePlaceIds,
            onOpenOuting = onOpenOuting,
            onCreateOutingAtPlace = { onCreateOutingAtPlace(place.id) },
            onOpenWeather = { onOpenWeather(place.id) },
            onOpenFieldMode = { outingId -> onOpenFieldMode(place.id, outingId) },
            onFavorite = {
                val currentFavorite = places.singleOrNull { it.id == place.id }?.isFavorite ?: place.isFavorite
                scope.launch {
                    repository.setFavorite(place.id, !currentFavorite)
                        .onSuccess { reload() }
                        .onFailure { message = it.message ?: "Не удалось изменить избранное." }
                }
            },
            onDismiss = ::closePlaceDetail,
            onEdit = { latest ->
                showPlaceDetail = false
                selectedPlaceId = null
                editingPlace = latest
                editingInitialCoordinates = null
                showEditor = true
            },
            onDeleted = { outcome ->
                showPlaceDetail = false
                selectedPlaceId = null
                reload()
                if (outcome.photosLeftBehind > 0) {
                    message = "Место удалено, но ${outcome.photosLeftBehind} фото не удалось удалить. Файлы остались в закрытом хранилище приложения."
                }
            },
            onFailure = { message = it }
        )
    }
    message?.let { text ->
        AlertDialog(
            onDismissRequest = { message = null },
            title = { Text("Сообщение MAP") },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = { message = null }) { Text("Понятно") } }
        )
    }
}

private suspend fun loadPlacesOnIo(repository: PlaceRepository): PlaceLoadResult = withContext(Dispatchers.IO) {
    try {
        repository.loadPlaces()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        PlaceLoadResult.Failure(error.message ?: "Не удалось прочитать сохранённые места.")
    }
}

@Composable
private fun PlaceQuickChip(place: PlaceEntry, hint: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier.width(176.dp).clickable(onClick = onClick),
        shape = DikoraTokens.controlRadius,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.fillMaxWidth().padding(11.dp)) {
            Text(place.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(hint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PlaceCard(
    place: PlaceEntry,
    photoFile: java.io.File?,
    repository: PlaceRepository,
    compact: Boolean,
    lastVisitedAt: Long?,
    onOpen: () -> Unit,
    onFavorite: () -> Unit
) {
    Card(shape = DikoraTokens.cardRadiusLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column {
            if (!compact) {
                PlacePhoto(photoFile, Modifier.fillMaxWidth().height(196.dp).clickable(onClick = onOpen))
                Row(Modifier.fillMaxWidth().padding(start = 15.dp, end = 8.dp, top = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable(onClick = onOpen)) {
                        Text(place.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(place.category.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    FavoritePlaceButton(place, onFavorite)
                }
                Column(Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(horizontal = 15.dp, vertical = 5.dp)) {
                    Text(place.description.ifBlank { "Описание пока не добавлено." }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    PlaceMetadata(place, lastVisitedAt)
                }
            } else {
                Row(Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(start = 10.dp, end = 6.dp, top = 10.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    PlacePhoto(photoFile, Modifier.size(width = 70.dp, height = 64.dp))
                    Column(Modifier.padding(start = 10.dp).weight(1f)) {
                        Text(place.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(place.category.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text(place.description.ifBlank { if (place.latitude != null) "Координаты сохранены" else "Без описания" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FavoritePlaceButton(place, onFavorite)
                }
                Row(Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(horizontal = 12.dp, vertical = 4.dp)) {
                    PlaceMetadata(place, lastVisitedAt)
                }
            }
            LocalExportButton(
                request = ru.dikora.app.data.export.LocalExportRequest("MAP", "PLACE", place.id, "MAP-${place.name}")
            )
        }
    }
}

@Composable
private fun FavoritePlaceButton(place: PlaceEntry, onFavorite: () -> Unit) {
    IconButton(onClick = onFavorite) {
        Icon(
            if (place.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = if (place.isFavorite) "Убрать из избранного" else "Добавить в избранное",
            tint = if (place.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlaceMetadata(place: PlaceEntry, lastVisitedAt: Long?) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text("Создано ${formatPlaceDate(place.createdAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        lastVisitedAt?.let { Text("Посещено ${formatPlaceDate(it)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) }
        if (place.latitude != null && place.longitude != null) {
            Icon(Icons.Rounded.LocationOn, contentDescription = "Координаты сохранены", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        }
    }
}

private fun assignProducedBitmap(scope: MutableState<Bitmap?>, bitmap: Bitmap?) {
    scope.value = bitmap
}

@Composable
internal fun PlacePhoto(file: java.io.File?, modifier: Modifier = Modifier) {
    val bitmap by produceState<Bitmap?>(
        initialValue = null,
        key1 = file?.absolutePath,
        producer = {
            value = null
            val loadedBitmap = file?.let { imageFile ->
                withContext(Dispatchers.IO) { decodeThumbnail(imageFile) }
            }
            value = loadedBitmap
        }
    )
    Box(
        modifier.clip(DikoraTokens.controlRadius).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(bitmap!!.asImageBitmap(), contentDescription = "Фотография места", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Icon(Icons.Rounded.Place, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun EmptyPlacesState(onAdd: () -> Unit) {
    Card(shape = DikoraTokens.cardRadiusLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            DikoraAssetImage(
                assetPath = "images/map_landscape.jpg",
                contentDescription = "Сохранённые места",
                modifier = Modifier.fillMaxWidth().height(110.dp),
                shape = DikoraTokens.cardRadius,
                fallbackIcon = Icons.Rounded.Place
            )
            Spacer(Modifier.height(12.dp))
            Text("Каталог мест пока пуст", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("Добавь первое место — название можно дополнить описанием, координатами и фотографиями.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = onAdd) { Text("Добавить первое место") }
        }
    }
}

@Composable
private fun ErrorCard(message: String, onRetry: () -> Unit) {
    DikoraErrorState(message = message, retryLabel = "Повторить чтение", onRetry = onRetry)
}

@Composable
private fun MapUnavailableCard(pointCount: Int, selectedPlaceName: String?, explanation: String? = null) {
    Card(shape = DikoraTokens.cardRadiusLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Icon(Icons.Rounded.Place, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
            Text("Настоящая карта пока не подключена", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                explanation ?: "В проекте нет картографического источника. Мы не показываем фиктивную карту и не загружаем публичные тайлы. Сохранённые места и их координаты остаются в личной библиотеке.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                if (pointCount == 0) "Сохранённых мест с координатами: 0" else "Точек с сохранёнными координатами для будущей карты: $pointCount",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            selectedPlaceName?.let { Text("Выбрано место: $it", style = MaterialTheme.typography.bodySmall) }
            Text("Координаты не отправляются внешним сервисам. Открыть внешнюю карту можно только вручную из карточки места.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PlaceDetailDialog(
    place: PlaceEntry,
    repository: PlaceRepository,
    visitLinks: PlaceVisitLoadResult?,
    placeVisitStore: PlaceVisitStore,
    outings: List<PlaceVisitHistoryOuting>,
    livePlaceIds: Set<String>,
    onOpenOuting: (String) -> Unit,
    onCreateOutingAtPlace: () -> Unit,
    onOpenWeather: () -> Unit,
    onOpenFieldMode: (String) -> Unit,
    onFavorite: () -> Unit,
    onDismiss: () -> Unit,
    onEdit: (PlaceEntry) -> Unit,
    onDeleted: (PlaceDeleteOutcome) -> Unit,
    onFailure: (String) -> Unit
) {
    var confirmDelete by remember(place.id) { mutableStateOf(false) }
    var coordinateFormat by remember(place.id) { mutableStateOf(CoordinateDisplayFormat.DECIMAL) }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val contentMaxHeight = dialogContentMaxHeight(520.dp)
    val visitHistory = (visitLinks as? PlaceVisitLoadResult.Success)?.let { result ->
        val liveVersions = outings.associate { it.id to it.updatedAt }
        val linkedIds = placeVisitStore.linkedOutingIds(result.links, place.id, livePlaceIds, liveVersions).toSet()
        outings.filter { it.id in linkedIds }.sortedByDescending(PlaceVisitHistoryOuting::startedAt)
    }.orEmpty()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(place.name, modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                IconButton(onClick = onFavorite) {
                    Icon(if (place.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (place.isFavorite) "Убрать из избранного" else "Добавить в избранное",
                        tint = if (place.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { onEdit(place) }) { Icon(Icons.Rounded.Edit, contentDescription = "Редактировать место") }
            }
        },
        text = {
            Column(Modifier.heightIn(max = contentMaxHeight).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("ОБЗОР", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                place.photoFileNames.firstOrNull()?.let { mainPhoto ->
                    PlacePhoto(repository.photoFile(mainPhoto), Modifier.fillMaxWidth().height(166.dp))
                }
                Text(place.category.label, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                Text(place.description.ifBlank { "Описание не добавлено." }, color = if (place.description.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    Text(" Создано ${formatPlaceDate(place.createdAt)}", style = MaterialTheme.typography.bodySmall)
                }
                when (val historyResult = visitLinks) {
                    null -> Text("Проверяем дату последнего посещения…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    is PlaceVisitLoadResult.Failure -> Text("Дата посещения недоступна: ${historyResult.message}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    is PlaceVisitLoadResult.Success -> visitHistory.firstOrNull()?.let { recent ->
                        Text("Последнее посещение · ${formatPlaceDate(recent.startedAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    } ?: Text("Посещения ещё не зарегистрированы.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text(" Личное · хранится на устройстве", style = MaterialTheme.typography.bodySmall)
                }

                if (place.latitude != null && place.longitude != null) {
                    Spacer(Modifier.height(4.dp))
                    Text("КООРДИНАТЫ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CoordinateDisplayFormat.entries.forEach { format ->
                            FilterChip(selected = coordinateFormat == format, onClick = { coordinateFormat = format }, label = {
                                Text(when (format) {
                                    CoordinateDisplayFormat.DECIMAL -> "DD"
                                    CoordinateDisplayFormat.DEGREES_MINUTES -> "DDM"
                                    CoordinateDisplayFormat.DEGREES_MINUTES_SECONDS -> "DMS"
                                })
                            })
                        }
                    }
                    Text(
                        PlaceCoordinateFormatter.format(place.latitude, place.longitude, coordinateFormat),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text("Широта ${place.latitude} · Долгота ${place.longitude}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = {
                            clipboard.setText(AnnotatedString("${place.latitude}, ${place.longitude}"))
                        }) { Icon(Icons.Rounded.ContentCopy, contentDescription = null); Text("Копировать DD") }
                        TextButton(onClick = {
                            val lat = place.latitude
                            val lon = place.longitude
                            val uri = android.net.Uri.parse("geo:$lat,$lon?q=$lat,$lon(${android.net.Uri.encode(place.name)})")
                            val intent = Intent(Intent.ACTION_VIEW, uri)
                            if (intent.resolveActivity(context.packageManager) == null) {
                                onFailure("На устройстве не найдено приложение, которое может открыть координаты.")
                            } else {
                                runCatching { context.startActivity(Intent.createChooser(intent, "Открыть координаты")) }
                                    .onFailure { onFailure("Не удалось открыть внешнее картографическое приложение.") }
                            }
                        }) { Icon(Icons.Rounded.Place, contentDescription = null); Text("Открыть карту") }
                    }
                } else {
                    Text("Координаты не сохранены.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                Text("ЗАМЕТКИ И ФОТОГРАФИИ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                if (place.photoFileNames.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        place.photoFileNames.forEach { name ->
                            PlacePhoto(repository.photoFile(name), Modifier.size(width = 150.dp, height = 110.dp))
                        }
                    }
                } else Text("Фотографий нет. Добавь их через редактирование места.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = onCreateOutingAtPlace, enabled = place.id in livePlaceIds, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Text("  Начать выезд с этим местом")
                }
                TextButton(onClick = onOpenWeather, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Cloud, contentDescription = null)
                    Text("  Погодная история для этого места")
                }
                if (place.id !in livePlaceIds) {
                    Text("Связь с выездом недоступна: ID места неоднозначен.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(5.dp))
                Text("ИСТОРИЯ ПОСЕЩЕНИЙ", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                when (val result = visitLinks) {
                    null -> Text("Загружаем историю…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    is PlaceVisitLoadResult.Failure -> Text(
                        "${result.message} История временно недоступна; дневник и места не изменены.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    is PlaceVisitLoadResult.Success -> if (visitHistory.isEmpty()) {
                        Text(
                            "Связанных выездов пока нет.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        visitHistory.forEach { outing ->
                            Card(
                                onClick = { onOpenOuting(outing.id) },
                                modifier = Modifier.fillMaxWidth().padding(top = 7.dp),
                                shape = DikoraTokens.controlRadius,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                    Text(formatPlaceDate(outing.startedAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    Text(outing.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(outing.kindLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("Открыть выезд", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            TextButton(onClick = { onOpenFieldMode(outing.id) }, modifier = Modifier.fillMaxWidth()) {
                                Text("Открыть связанную поездку в FIELD MODE")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { confirmDelete = true }) {
                Icon(Icons.Rounded.Delete, contentDescription = null)
                Text("Удалить")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } }
    )
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Удалить место?") },
            text = { Text("Запись и её локальные фотографии будут удалены. Это действие нельзя отменить.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        repository.deletePlace(place.id)
                            .onSuccess(onDeleted)
                            .onFailure { onFailure(it.message ?: "Не удалось удалить место.") }
                    }
                }) { Text("Удалить") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Отмена") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlaceEditorDialog(
    repository: PlaceRepository,
    initial: PlaceEntry?,
    initialCoordinates: PlaceCoordinates?,
    onDismiss: () -> Unit,
    onSaved: (PlaceSaveOutcome) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gps = remember(context) { GpsLocationProvider(context) }
    val contentMaxHeight = dialogContentMaxHeight(510.dp)
    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var description by remember(initial?.id) { mutableStateOf(initial?.description.orEmpty()) }
    var category by remember(initial?.id) { mutableStateOf(initial?.category ?: PlaceCategory.OTHER) }
    var latitude by remember(initial?.id, initialCoordinates) { mutableStateOf(initial?.latitude?.toString() ?: initialCoordinates?.latitude?.toString().orEmpty()) }
    var longitude by remember(initial?.id, initialCoordinates) { mutableStateOf(initial?.longitude?.toString() ?: initialCoordinates?.longitude?.toString().orEmpty()) }
    var gpsAccuracyMeters by remember(initial?.id) { mutableStateOf<Float?>(null) }
    var favorite by remember(initial?.id) { mutableStateOf(initial?.isFavorite ?: false) }
    val creationPreview = remember(initial?.id) { initial?.createdAt ?: System.currentTimeMillis() }
    val retainedPhotos = remember(initial?.id) { mutableStateListOf<String>().apply { addAll(initial?.photoFileNames.orEmpty()) } }
    val newPhotoUris = remember { mutableStateListOf<Uri>() }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }

    fun requestGps() {
        if (loading) return
        loading = true
        scope.launch {
            errorMessage = null
            try {
                val fix: Location = withTimeout(30_000) { gps.requestSingleFix() }
                val parsed = CoordinateValidator.parse(fix.latitude.toString(), fix.longitude.toString())
                if (parsed !is CoordinateInputResult.Valid || parsed.coordinates == null) {
                    errorMessage = "GPS вернул некорректные координаты."
                } else if (!GpsFixPolicy.isAcceptableAccuracy(fix.accuracy.takeIf { fix.hasAccuracy() })) {
                    errorMessage = "GPS-сигнал недостаточно точный (предел ±${GpsFixPolicy.MAX_ACCEPTED_ACCURACY_METERS.toInt()} м). Координаты не подставлены."
                } else {
                    latitude = fix.latitude.toString()
                    longitude = fix.longitude.toString()
                    gpsAccuracyMeters = fix.accuracy
                }
            } catch (_: kotlinx.coroutines.TimeoutCancellationException) {
                errorMessage = "Не удалось получить GPS-координаты за 30 секунд. Попробуй на открытом месте."
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: SecurityException) {
                errorMessage = "Нет разрешения на точную геолокацию. Разреши доступ и повтори попытку."
            } catch (error: Throwable) {
                errorMessage = error.message ?: "Не удалось определить местоположение."
            } finally {
                loading = false
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        val fineGranted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (fineGranted) requestGps()
        else errorMessage = "Для получения координат требуется разрешение на точную геолокацию. Приблизительное местоположение не используется."
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        val room = 6 - retainedPhotos.size - newPhotoUris.size
        if (uris.size > room) errorMessage = "Для одного места можно сохранить не более 6 фотографий."
        else newPhotoUris.addAll(uris)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Новое место" else "Редактировать место", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = contentMaxHeight).verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Название *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Описание") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(DikoraTokens.spaceSmall))
                Text("Категория", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    PlaceCategory.entries.forEach { option ->
                        FilterChip(selected = category == option, onClick = { category = option }, label = { Text(option.label) })
                    }
                }
                OutlinedTextField(
                    value = latitude,
                    onValueChange = { latitude = it; gpsAccuracyMeters = null },
                    label = { Text("Широта") },
                    placeholder = { Text("−90 … 90") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = longitude,
                    onValueChange = { longitude = it; gpsAccuracyMeters = null },
                    label = { Text("Долгота") },
                    placeholder = { Text("−180 … 180") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(
                    onClick = {
                        val fineGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        if (fineGranted) requestGps()
                        else permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
                    },
                    enabled = !loading
                ) {
                    Icon(Icons.Rounded.MyLocation, contentDescription = null)
                    Text(if (loading) "Определяем GPS…" else "Определить моё местоположение")
                }
                Text("Разрешение запрашивается только после нажатия. Используется разовый GPS-запрос.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                gpsAccuracyMeters?.let { accuracy ->
                    Text("Точность последнего GPS-фикса: ±${accuracy.toInt()} м", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { photoPicker.launch("image/*") }, enabled = retainedPhotos.size + newPhotoUris.size < 6) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Text("Добавить фото (${retainedPhotos.size + newPhotoUris.size}/6)")
                }
                if (retainedPhotos.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        retainedPhotos.toList().forEach { fileName ->
                            Box {
                                PlacePhoto(repository.photoFile(fileName), Modifier.size(86.dp))
                                IconButton(
                                    onClick = { retainedPhotos.remove(fileName) },
                                    modifier = Modifier.align(Alignment.TopEnd).size(28.dp).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f), CircleShape)
                                ) { Icon(Icons.Rounded.Close, contentDescription = "Убрать фото", modifier = Modifier.size(18.dp)) }
                            }
                        }
                    }
                }
                if (newPhotoUris.isNotEmpty()) {
                    Text("Выбрано новых фото: ${newPhotoUris.size}. Они будут скопированы в закрытый каталог приложения при сохранении.", style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(selected = favorite, onClick = { favorite = !favorite }, label = { Text("Избранное") }, leadingIcon = { Icon(Icons.Rounded.Favorite, null, modifier = Modifier.size(16.dp)) })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(" Личное · хранится на устройстве и не публикуется", style = MaterialTheme.typography.bodySmall)
                }
                Text("Создано: ${formatPlaceDate(creationPreview)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !loading && name.isNotBlank(),
                onClick = {
                    val coordinateResult = CoordinateValidator.parse(latitude, longitude)
                    if (coordinateResult is CoordinateInputResult.Invalid) {
                        errorMessage = coordinateResult.message
                    } else {
                        val coordinates = (coordinateResult as CoordinateInputResult.Valid).coordinates
                        loading = true
                        scope.launch {
                            val result = repository.savePlace(
                                PlaceDraft(
                                    id = initial?.id,
                                    name = name,
                                    description = description,
                                    category = category,
                                    latitude = coordinates?.latitude,
                                    longitude = coordinates?.longitude,
                                    createdAt = initial?.createdAt,
                                    photoFileNames = retainedPhotos.toList(),
                                    isFavorite = favorite,
                                    isPrivate = true
                                ),
                                newPhotoUris.toList()
                            )
                            loading = false
                            result.onSuccess(onSaved).onFailure {
                                errorMessage = it.message ?: "Не удалось сохранить место."
                            }
                        }
                    }
                }
            ) { Text(if (loading) "Сохраняем…" else "Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !loading) { Text("Отмена") } }
    )
}

@Composable
private fun dialogContentMaxHeight(preferred: Dp): Dp {
    val available = (LocalConfiguration.current.screenHeightDp.dp - 220.dp).coerceAtLeast(180.dp)
    return minOf(preferred, available)
}

@Composable
private fun ScreenHeading(title: String, subtitle: String) {
    DikoraPageHeading(title, subtitle)
}

private fun decodeThumbnail(file: java.io.File): Bitmap? {
    return try {
        if (!file.isFile) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 512 && sample < 4_194_304) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeFile(file.absolutePath, options)
    } catch (_: Exception) {
        null
    }
}

private fun formatDirectDistance(from: PlaceCoordinates, to: PlaceCoordinates): String {
    val earthRadiusMeters = 6_371_008.8
    val lat1 = Math.toRadians(from.latitude)
    val lat2 = Math.toRadians(to.latitude)
    val deltaLat = lat2 - lat1
    val deltaLon = Math.toRadians(to.longitude - from.longitude)
    val a = kotlin.math.sin(deltaLat / 2).let { it * it } +
        kotlin.math.cos(lat1) * kotlin.math.cos(lat2) * kotlin.math.sin(deltaLon / 2).let { it * it }
    val distanceMeters = 2 * earthRadiusMeters * kotlin.math.asin(kotlin.math.sqrt(a.coerceIn(0.0, 1.0)))
    return if (distanceMeters < 1000) "${distanceMeters.toInt()} м" else "%.1f км".format(Locale.ROOT, distanceMeters / 1000)
}

private fun mapStateLabel(state: OfflineMapState): String = when (state) {
    OfflineMapState.CANDIDATE -> "импортирован (ожидает проверки)"
    OfflineMapState.VERIFYING -> "проверяется…"
    OfflineMapState.HEADER_VALID -> "сигнатура проверена"
    OfflineMapState.RENDERER_OPENED -> "заголовок открыт"
    OfflineMapState.RENDER_VERIFIED -> "блоки данных проверены"
    OfflineMapState.OPEN_FAILED -> "ошибка открытия"
}

private fun formatMapBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> "%.2f ГиБ".format(Locale.ROOT, bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L -> "%.1f МиБ".format(Locale.ROOT, bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> "%.1f КиБ".format(Locale.ROOT, bytes / 1024.0)
    else -> "$bytes Б"
}

private fun formatPlaceDate(millis: Long): String = SimpleDateFormat("d MMM yyyy", Locale("ru")).format(Date(millis))

@Composable
private fun MapReferenceControl(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(48.dp)) { Icon(icon, contentDescription = label, modifier = Modifier.size(22.dp)) }
    }
}
