package ru.dikora.app.ui.screens

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import ru.dikora.app.data.GpsFixPolicy
import ru.dikora.app.data.GpsLocationProvider
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.PlaceLoadResult
import ru.dikora.app.data.journal.OutingEntity
import ru.dikora.app.data.journal.OutingKind
import ru.dikora.app.data.journal.OutingStatus
import ru.dikora.app.data.planner.PlannerPlan
import ru.dikora.app.data.weather.WeatherDataStatus
import ru.dikora.app.data.weather.WeatherForecast
import ru.dikora.app.data.weather.WeatherForecastResult
import ru.dikora.app.data.weather.WeatherLoadResult
import ru.dikora.app.data.weather.WeatherLocation
import ru.dikora.app.data.weather.WeatherObservation
import ru.dikora.app.data.weather.WeatherObservationKind
import ru.dikora.app.data.weather.WeatherRepository
import ru.dikora.app.data.weather.WeatherSnapshot
import ru.dikora.app.data.weather.WeatherWriteResult
import ru.dikora.app.ui.theme.DikoraErrorState
import ru.dikora.app.ui.theme.DikoraLoadingState
import ru.dikora.app.ui.theme.DikoraExpeditionHeader
import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.DikoraIllustratedEmptyState
import ru.dikora.app.ui.theme.DikoraSecondaryButton
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class WeatherSection(val title: String) {
    NOW("Сейчас"), FORECAST("Прогноз"), HOURLY("Почасовая"), DIARY("Дневник"), OUTINGS("На выездах"), PLACES("Места"), HISTORY("История")
}

@Composable
fun WeatherScreen(
    repository: WeatherRepository,
    mapPlaces: List<PlaceEntry>,
    mapLoadError: String?,
    outings: List<OutingEntity>,
    plans: List<PlannerPlan>,
    initialOutingId: String? = null,
    initialMapPlaceId: String? = null,
    initialPlanId: String? = null,
    initialObservationId: String? = null,
    onInitialObservationConsumed: () -> Unit = {},
    initialForecastLocationId: String? = null,
    onInitialForecastConsumed: () -> Unit = {},
    onOpenMapPlace: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var snapshot by remember(repository) { mutableStateOf<WeatherSnapshot?>(null) }
    var loadError by remember(repository) { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var selectedLocationId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedSection by rememberSaveable { mutableStateOf(WeatherSection.NOW) }
    var search by rememberSaveable { mutableStateOf("") }
    var focusedObservationId by rememberSaveable { mutableStateOf<String?>(null) }
    var historyFrom by remember { mutableStateOf<LocalDate?>(null) }
    var historyTo by remember { mutableStateOf<LocalDate?>(null) }
    var historyLocationId by rememberSaveable { mutableStateOf<String?>(null) }
    var favoriteHistoryOnly by rememberSaveable { mutableStateOf(false) }
    var historyPlaceMenu by remember { mutableStateOf(false) }
    var outingFilter by rememberSaveable { mutableStateOf(initialOutingId) }
    var planFilter by rememberSaveable { mutableStateOf(initialPlanId) }
    var observationToEdit by remember { mutableStateOf<WeatherObservation?>(null) }
    var observationPhoto by remember { mutableStateOf<String?>(null) }
    var showObservationForm by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<WeatherObservation?>(null) }
    var deleteLocationTarget by remember { mutableStateOf<WeatherLocation?>(null) }
    var showNamedPlaceForm by remember { mutableStateOf(false) }
    var gpsError by remember { mutableStateOf<String?>(null) }
    var gpsRequesting by remember { mutableStateOf(false) }
    var permissionDenied by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }

    fun resetDiaryFilters() {
        search = ""
        historyFrom = null
        historyTo = null
        historyLocationId = null
        favoriteHistoryOnly = false
    }

    LaunchedEffect(repository, retry, mapPlaces, initialMapPlaceId) {
        val snapshotAtStart = snapshot
        val (result, loadedSnapshot) = withContext(Dispatchers.IO) {
            val loaded = repository.load()
            val weather = (loaded as? WeatherLoadResult.Success)?.let {
                WeatherSnapshot(it.locations, it.observations, it.forecasts)
            }
            val linked = if (weather != null && initialMapPlaceId != null &&
                weather.locations.none { it.mapPlaceId == initialMapPlaceId }
            ) {
                mapPlaces.singleOrNull { it.id == initialMapPlaceId }?.let { place ->
                    repository.saveMapPlace(place.name, place.id, place.latitude, place.longitude)
                } as? WeatherWriteResult.Updated
            } else null
            loaded to (linked?.snapshot ?: weather)
        }
        if (snapshot !== snapshotAtStart) return@LaunchedEffect
        when (result) {
            is WeatherLoadResult.Success -> {
                val current = checkNotNull(loadedSnapshot)
                snapshot = current
                loadError = null
                selectedLocationId = initialMapPlaceId?.let { mapId ->
                    current.locations.firstOrNull { it.mapPlaceId == mapId }?.id
                } ?: selectedLocationId?.takeIf { id -> current.locations.any { it.id == id } }
                    ?: current.locations.firstOrNull()?.id
            }
            is WeatherLoadResult.Failure -> loadError = result.message
        }
    }
    LaunchedEffect(initialOutingId) { if (initialOutingId != null) { outingFilter = initialOutingId; selectedSection = WeatherSection.OUTINGS } }
    LaunchedEffect(initialPlanId) { if (initialPlanId != null) { planFilter = initialPlanId; selectedSection = WeatherSection.OUTINGS } }
    LaunchedEffect(initialObservationId, snapshot, loadError) {
        val target = initialObservationId ?: return@LaunchedEffect
        val rows = snapshot?.observations ?: return@LaunchedEffect
        if (loadError != null) return@LaunchedEffect
        val matches = rows.filter { it.id == target }
        val row = matches.singleOrNull()
        if (row == null) {
            snackbar.showSnackbar("Наблюдение WEATHER больше не найдено. Исходная запись не изменена.")
            onInitialObservationConsumed()
            return@LaunchedEffect
        }
        resetDiaryFilters()
        focusedObservationId = row.id
        selectedSection = WeatherSection.DIARY
        onInitialObservationConsumed()
    }
    LaunchedEffect(initialForecastLocationId, snapshot) {
        val target = initialForecastLocationId ?: return@LaunchedEffect
        if (snapshot?.locations?.any { it.id == target } == true) {
            selectedLocationId = target
            selectedSection = WeatherSection.FORECAST
            onInitialForecastConsumed()
        }
    }
    BackHandler(enabled = true, onBack = onBack)

    val places = snapshot?.locations.orEmpty()
    val rows = snapshot?.observations.orEmpty()
    val selectedLocation = places.singleOrNull { it.id == selectedLocationId }
    val showsForecast = selectedSection == WeatherSection.NOW ||
        selectedSection == WeatherSection.FORECAST || selectedSection == WeatherSection.HOURLY
    val forecast = if (showsForecast && selectedLocation != null) {
        rememberForecast(repository, selectedLocation)
    } else null

    fun applyWrite(result: WeatherWriteResult?, onSuccess: (WeatherSnapshot) -> Unit = {}) {
        when (result) {
            is WeatherWriteResult.Updated -> onSuccess(result.snapshot)
            is WeatherWriteResult.Failure -> {
                scope.launch { snackbar.showSnackbar(result.message) }
                if (result.uncertain) retry++
            }
            null -> Unit
        }
    }
    fun openObservationEditor(row: WeatherObservation? = null) {
        observationToEdit = row
        observationPhoto = row?.photoFileName
        showObservationForm = true
    }
    val selectedOuting = outings.singleOrNull { it.id == outingFilter }
    val selectedPlan = plans.singleOrNull { it.id == planFilter }
    fun requestGpsPlace() {
        if (gpsRequesting) return
        gpsRequesting = true
        gpsError = null
        scope.launch {
            try {
                val fix = withTimeoutOrNull(30_000L) { GpsLocationProvider(context).requestSingleFix() }
                    ?: error("Не удалось получить новую GPS-позицию за 30 секунд.")
                require(GpsFixPolicy.isAcceptableAccuracy(fix.accuracy)) { "Точность GPS недостаточна. Место не сохранено." }
                when (val result = withContext(Dispatchers.IO) { repository.saveGpsPlace(fix.latitude, fix.longitude) }) {
                    is WeatherWriteResult.Updated -> {
                        snapshot = result.snapshot
                        val latitude = kotlin.math.round(fix.latitude * 10_000.0) / 10_000.0
                        val longitude = kotlin.math.round(fix.longitude * 10_000.0) / 10_000.0
                        selectedLocationId = result.snapshot.locations.firstOrNull {
                            it.mapPlaceId == null && it.latitude == latitude && it.longitude == longitude
                        }?.id
                    }
                    is WeatherWriteResult.Failure -> {
                        gpsError = result.message
                        if (result.uncertain) retry++
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                gpsError = error.message ?: "Не удалось получить одноразовую GPS-позицию."
            } finally {
                gpsRequesting = false
            }
        }
    }

    val forecastPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        val preciseGranted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true
        permissionDenied = !preciseGranted
        if (preciseGranted) requestGpsPlace()
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) { repository.copyPhoto(uri) }
                result.onSuccess { copied ->
                    observationPhoto = copied
                }.onFailure { snackbar.showSnackbar(it.message ?: "Не удалось сохранить фотографию.") }
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        DikoraExpeditionHeader(
            title = "Погода",
            assetPath = "images/weather_hero.jpg",
            subtitle = "Погода и личные наблюдения · локально",
            icon = Icons.Rounded.Cloud,
            onBack = onBack
        )
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutterCompact), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            WeatherSection.entries.forEach { section ->
                FilterChip(selected = selectedSection == section, onClick = { selectedSection = section }, label = { Text(section.title) })
            }
        }
        val weatherReadError = loadError
        if (weatherReadError != null) {
            DikoraErrorState(
                message = weatherReadError,
                onRetry = { retry++ },
                modifier = Modifier.padding(DikoraTokens.pageGutter)
            )
        } else if (snapshot == null) {
            DikoraLoadingState(label = "Читаем сохранённые погодные данные…")
        }
        if (snapshot != null) Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
            when (selectedSection) {
                WeatherSection.NOW -> {
                    WeatherSectionHeading("Погода сейчас", "Здесь показываются только данные, реально полученные от подключённого источника.")
                    CurrentLocationCard(
                        places = places,
                        selectedLocation = selectedLocation,
                        menuOpen = menuOpen,
                        onMenu = { menuOpen = true },
                        onMenuDismiss = { menuOpen = false },
                        onSelect = { location ->
                            val write = when {
                                location.mapPlaceId != null -> mapPlaces.firstOrNull { it.id == location.mapPlaceId }?.let { repository.saveMapPlace(it.name, it.id, it.latitude, it.longitude) }
                                location.latitude != null && location.longitude != null -> repository.saveGpsPlace(location.latitude, location.longitude)
                                else -> repository.saveNamedPlace(location.name)
                            }
                            menuOpen = false
                            applyWrite(write) { updated -> snapshot = updated; selectedLocationId = updated.locations.firstOrNull { saved -> location.mapPlaceId != null && saved.mapPlaceId == location.mapPlaceId }?.id ?: location.id }
                        }
                    )
                    if (mapPlaces.isNotEmpty()) {
                        Text("СОХРАНЁННЫЕ МЕСТА MAP", modifier = Modifier.padding(top = 8.dp, bottom = 3.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            mapPlaces.forEach { place ->
                                FilterChip(
                                    selected = selectedLocation?.mapPlaceId == place.id,
                                    onClick = {
                                        applyWrite(repository.saveMapPlace(place.name, place.id, place.latitude, place.longitude)) { updated ->
                                            snapshot = updated
                                            selectedLocationId = updated.locations.singleOrNull { it.mapPlaceId == place.id }?.id
                                        }
                                    },
                                    label = { Text(place.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    if (selectedLocation == null) {
                        StatusCard(WeatherDataStatus.UNAVAILABLE, "Выбери сохранённое место MAP или введи населённый пункт. Названия вручную не геокодируются.")
                    } else when (val current = forecast) {
                        is WeatherForecastResult.Available -> {
                            StatusCard(current.forecast.status(), "${if (current.fromCache) "Локальный кэш · " else ""}Источник: ${current.forecast.sourceName} · получено ${formatWeatherTime(current.forecast.fetchedAt)} · ${forecastValidityLabel(current.forecast)} · ${current.forecast.attribution}")
                            current.forecast.current?.let { point -> WeatherForecastPointCard(point) }
                                ?: Text("Источник не предоставил текущие значения.", modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall)
                        }
                        null -> Text("Проверяем доступность прогноза…")
                        WeatherForecastResult.NotConfigured -> StatusCard(WeatherDataStatus.NOT_CONFIGURED, "Источник прогноза не подключён. Погодные значения не запрашиваются и не подставляются автоматически.")
                        is WeatherForecastResult.Unavailable -> StatusCard(WeatherDataStatus.UNAVAILABLE, current.message)
                        is WeatherForecastResult.Failure -> StatusCard(WeatherDataStatus.ERROR, current.message)
                    }
                    OutlinedButton(onClick = { showNamedPlaceForm = true }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                        Icon(Icons.Rounded.Add, null); Text("Добавить населённый пункт вручную")
                    }
                    OutlinedButton(
                        onClick = {
                            gpsError = null
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                                permissionDenied = false
                                requestGpsPlace()
                            } else {
                                forecastPermission.launch(arrayOf(
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                    Manifest.permission.ACCESS_FINE_LOCATION
                                ))
                            }
                        },
                        enabled = !gpsRequesting,
                        modifier = Modifier.fillMaxWidth().padding(top = 7.dp)
                    ) { Icon(Icons.Rounded.LocationOn, null); Text(if (gpsRequesting) "Получаем свежую GPS-позицию…" else "Определить место по GPS один раз") }
                    gpsError?.let { Text(it, modifier = Modifier.padding(top = 5.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    if (permissionDenied) Text("Точная геопозиция не разрешена. Можно выбрать место на карте или ввести название вручную.", modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("GPS используется только после явного нажатия. Запрашивается новая позиция; фоновое отслеживание и последнее известное местоположение не используются.", modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    selectedLocation?.let { location ->
                        TextButton(onClick = { selectedSection = WeatherSection.PLACES }) { Text("Избранные и недавние места · ${places.size}") }
                        val localCount = rows.count { it.mapPlaceId == location.mapPlaceId && location.mapPlaceId != null }
                        Text("Сохранённых пользовательских наблюдений для выбранного MAP ID: $localCount", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (mapLoadError != null) Text("MAP сейчас недоступен: $mapLoadError. Существующие записи WEATHER не изменены.", modifier = Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                WeatherSection.FORECAST, WeatherSection.HOURLY -> {
                    WeatherSectionHeading(if (selectedSection == WeatherSection.FORECAST) "Прогноз" else "Почасовая погода", "Сохранённые наблюдения пользователя не являются прогнозом.")
                    if (selectedLocation == null) StatusCard(WeatherDataStatus.UNAVAILABLE, "Выбери место, чтобы проверить доступность источника.")
                    else when (val result = forecast) {
                        is WeatherForecastResult.Available -> {
                            val status = result.forecast.status()
                            StatusCard(status, "${if (result.fromCache) "Локальный кэш · " else ""}Источник: ${result.forecast.sourceName} · получено ${formatWeatherTime(result.forecast.fetchedAt)} · ${forecastValidityLabel(result.forecast)} · ${result.forecast.attribution}")
                            val points = if (selectedSection == WeatherSection.HOURLY) result.forecast.hourly else result.forecast.daily
                            if (points.isEmpty()) Text("Для выбранного периода нет значений от источника.", modifier = Modifier.padding(top = 8.dp))
                            points.forEach { WeatherForecastPointCard(it) }
                        }
                        null -> Text("Проверяем доступность прогноза…")
                        WeatherForecastResult.NotConfigured -> StatusCard(WeatherDataStatus.NOT_CONFIGURED, "Прогноз пока недоступен. Ни один источник не подключён; данные не запрашиваются и не имитируются.")
                        is WeatherForecastResult.Unavailable -> StatusCard(WeatherDataStatus.UNAVAILABLE, result.message)
                        is WeatherForecastResult.Failure -> StatusCard(WeatherDataStatus.ERROR, result.message)
                    }
                    Text("Погодные данные не предназначены для решений, связанных с безопасностью. Сверяйся с официальными службами.", modifier = Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                WeatherSection.DIARY -> {
                    WeatherSectionHeading("Погодный дневник", "Ручные заметки работают офлайн и всегда помечаются как пользовательские записи.")
                    Button(onClick = { openObservationEditor() }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Rounded.Add, null); Text("Записать наблюдение") }
                    OutlinedTextField(value = search, onValueChange = { search = it }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true, label = { Text("Поиск по месту и заметке") }, leadingIcon = { Icon(Icons.Rounded.Search, null) })
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = {
                            val date = historyFrom ?: LocalDate.now()
                            DatePickerDialog(context, { _, year, month, day -> historyFrom = LocalDate.of(year, month + 1, day) }, date.year, date.monthValue - 1, date.dayOfMonth).show()
                        }) { Text(historyFrom?.let { "С ${it}" } ?: "Дата с") }
                        OutlinedButton(onClick = {
                            val date = historyTo ?: LocalDate.now()
                            DatePickerDialog(context, { _, year, month, day -> historyTo = LocalDate.of(year, month + 1, day) }, date.year, date.monthValue - 1, date.dayOfMonth).show()
                        }) { Text(historyTo?.let { "По ${it}" } ?: "Дата по") }
                        TextButton(onClick = ::resetDiaryFilters) { Text("Сбросить") }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(selected = favoriteHistoryOnly, onClick = { favoriteHistoryOnly = !favoriteHistoryOnly }, label = { Text("Избранное") })
                        Box {
                            TextButton(onClick = { historyPlaceMenu = true }) { Text("Место: ${places.singleOrNull { it.id == historyLocationId }?.name ?: "любое"}") }
                            DropdownMenu(expanded = historyPlaceMenu, onDismissRequest = { historyPlaceMenu = false }) {
                                DropdownMenuItem(text = { Text("Любое место") }, onClick = { historyLocationId = null; historyPlaceMenu = false })
                                places.forEach { place -> DropdownMenuItem(text = { Text(place.name) }, onClick = { historyLocationId = place.id; historyPlaceMenu = false }) }
                            }
                        }
                    }
                    val historyPlace = places.singleOrNull { it.id == historyLocationId }
                    val visible = rows.filter { row ->
                        val date = Instant.ofEpochMilli(row.observedAt).atZone(ZoneId.systemDefault()).toLocalDate()
                        (search.isBlank() || row.locationName.contains(search, true) || row.comment.contains(search, true)) &&
                            (historyFrom?.let { date >= it } ?: true) && (historyTo?.let { date <= it } ?: true) &&
                            (!favoriteHistoryOnly || row.isFavorite) &&
                            (historyPlace == null || (historyPlace.mapPlaceId != null && row.mapPlaceId == historyPlace.mapPlaceId) || (historyPlace.mapPlaceId == null && row.locationName.equals(historyPlace.name, true)))
                    }
                    WeatherDiaryStats(visible)
                    if (visible.isEmpty()) {
                        if (rows.isEmpty()) {
                            WeatherEmptyState("Наблюдений пока нет", "Добавь личную запись. Приложение не подставит температуру или другие показатели автоматически.")
                        } else {
                            WeatherEmptyState("Наблюдения не найдены", "Поиск или фильтры скрывают сохранённые записи.") {
                                DikoraSecondaryButton(onClick = ::resetDiaryFilters) { Text("Сбросить поиск и фильтры") }
                            }
                        }
                    }
                    val focusedRow = visible.singleOrNull { it.id == focusedObservationId }
                    focusedRow?.let { Text("Открыто из DALVETER AI · ${formatWeatherTime(it.observedAt)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary) }
                    visible.sortedBy { if (it.id == focusedObservationId) 0 else 1 }.forEach { row ->
                        WeatherObservationCard(row, onEdit = { openObservationEditor(row) }, onDelete = { deleteTarget = row }, onFavorite = {
                            applyWrite(repository.setObservationFavorite(row.id, !row.isFavorite), { snapshot = it })
                        }, onOpenOuting = { row.outingId?.let { outingFilter = it; selectedSection = WeatherSection.OUTINGS } })
                    }
                }
                WeatherSection.OUTINGS -> {
                    WeatherSectionHeading("Погода на выездах", "Связь хранится отдельно от JOURNAL и использует стабильный ID выезда.")
                    val outingMenu = remember { mutableStateOf(false) }
                    OutlinedButton(onClick = { outingMenu.value = true }, modifier = Modifier.fillMaxWidth()) { Text(selectedOuting?.let { "Выезд: ${it.title}" } ?: "Выбрать выезд") }
                    DropdownMenu(expanded = outingMenu.value, onDismissRequest = { outingMenu.value = false }) {
                        DropdownMenuItem(text = { Text("Все выезды") }, onClick = { outingFilter = null; outingMenu.value = false })
                        outings.forEach { outing -> DropdownMenuItem(text = { Text("${outing.title} · ${outing.status.label}", maxLines = 1, overflow = TextOverflow.Ellipsis) }, onClick = { outingFilter = outing.id; outingMenu.value = false }) }
                    }
                    val outingRows = rows.filter { outingFilter == null || it.outingId == outingFilter }
                    if (selectedOuting != null) Text("${selectedOuting.kind.label} · ${formatWeatherTime(selectedOuting.startedAt)} · ${selectedOuting.status.label}", modifier = Modifier.padding(vertical = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = { openObservationEditor() }, enabled = selectedOuting != null, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Rounded.Add, null); Text("Добавить наблюдение к выезду") }
                    if (outingRows.isEmpty()) WeatherEmptyState("Связанных погодных записей нет", "Погода не добавляется в выезд автоматически. Создай запись вручную, чтобы она получила этот ID выезда.")
                    outingRows.forEach { row -> WeatherObservationCard(row, onEdit = { openObservationEditor(row) }, onDelete = { deleteTarget = row }, onFavorite = { applyWrite(repository.setObservationFavorite(row.id, !row.isFavorite), { snapshot = it }) }, onOpenOuting = {}) }
                    selectedPlan?.let { plan ->
                        Spacer(Modifier.height(14.dp))
                        WeatherSectionHeading("Наблюдения по плану", "Только пользовательские записи с тем же MAP ID и в интервале плана")
                        val end = plan.startsAt + plan.durationMinutes * 60_000L
                        val planRows = rows.filter { row -> plan.placeId != null && row.mapPlaceId == plan.placeId && row.observedAt in plan.startsAt..end }
                        if (planRows.isEmpty()) Text("Для этого места и периода сохранённых наблюдений нет. Прогноз не подключён.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        planRows.forEach { WeatherObservationCard(it, onEdit = { openObservationEditor(it) }, onDelete = { deleteTarget = it }, onFavorite = { applyWrite(repository.setObservationFavorite(it.id, !it.isFavorite), { snapshot = it }) }, onOpenOuting = { it.outingId?.let { id -> outingFilter = id } }) }
                    }
                }
                WeatherSection.PLACES -> {
                    WeatherSectionHeading("Избранные и недавние места", "MAP-связи хранят stable ID отдельно; приватность и запись MAP не меняются.")
                    if (places.isEmpty()) WeatherEmptyState("Места не выбраны", "Выбери место из MAP, введи населённый пункт вручную или запроси GPS по нажатию.")
                    if (mapLoadError != null) Text("Не удалось загрузить MAP: $mapLoadError", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    if (mapPlaces.isNotEmpty()) {
                        Text("СОХРАНЁННЫЕ МЕСТА MAP", modifier = Modifier.padding(top = 8.dp, bottom = 4.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        mapPlaces.forEach { mapPlace ->
                            OutlinedButton(onClick = {
                                applyWrite(repository.saveMapPlace(mapPlace.name, mapPlace.id, mapPlace.latitude, mapPlace.longitude)) { updated ->
                                    snapshot = updated
                                    selectedLocationId = updated.locations.singleOrNull { it.mapPlaceId == mapPlace.id }?.id
                                }
                            }, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) { Text("${mapPlace.name} · выбрать", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        }
                    }
                    places.sortedWith(compareByDescending<WeatherLocation> { it.isFavorite }.thenByDescending { it.lastUsedAt }).forEach { location ->
                        Card(Modifier.fillMaxWidth().padding(vertical = 4.dp), shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(Modifier.padding(13.dp)) {
                                Text(location.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(location.mapPlaceId?.let { "Связь с MAP ID: $it" } ?: if (location.latitude != null) "Одноразовая GPS-точка · координаты только в WEATHER" else "Ручное название · без геокодирования", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Наблюдений: ${rows.count { it.mapPlaceId == location.mapPlaceId && location.mapPlaceId != null }} · последнее использование: ${formatWeatherTime(location.lastUsedAt)}", style = MaterialTheme.typography.labelSmall)
                                Row {
                                    TextButton(onClick = { selectedLocationId = location.id; selectedSection = WeatherSection.NOW }) { Text("Выбрать") }
                                    TextButton(onClick = { applyWrite(repository.setLocationFavorite(location.id, !location.isFavorite), { snapshot = it }) }) { Text(if (location.isFavorite) "Убрать из избранного" else "В избранное") }
                                    TextButton(onClick = { deleteLocationTarget = location }) { Text("Забыть") }
                                    location.mapPlaceId?.let { id -> TextButton(onClick = { onOpenMapPlace(id) }) { Text("Открыть MAP") } }
                                }
                            }
                        }
                    }
                    Text("Места, выбранные для WEATHER, не создают MAP-точек и не меняют их приватность.", modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                WeatherSection.HISTORY -> {
                    WeatherSectionHeading("История наблюдений", "Аналитика только по пользовательским записям; пропущенные поля не считаются нулями.")
                    WeatherDiaryStats(rows)
                    WeatherObservationAnalyticsPanel(rows)
                    val monthCounts = rows.groupBy { Instant.ofEpochMilli(it.observedAt).atZone(ZoneId.systemDefault()).toLocalDate().withDayOfMonth(1) }.toSortedMap()
                    if (monthCounts.isEmpty()) WeatherEmptyState("История пока пуста", "Когда появятся записи, здесь будут только счётчики сохранённых наблюдений.")
                    monthCounts.forEach { (month, monthRows) ->
                        val temps = monthRows.mapNotNull(WeatherObservation::temperatureC)
                        Card(Modifier.fillMaxWidth().padding(vertical = 3.dp), shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(Modifier.padding(12.dp)) {
                                Text(month.format(DateTimeFormatter.ofPattern("LLLL yyyy", Locale("ru"))).replaceFirstChar { it.titlecase(Locale("ru")) }, fontWeight = FontWeight.Bold)
                                Text("Записей: ${monthRows.size} · температур введено: ${temps.size}${if (temps.isEmpty()) "" else " · диапазон ${formatNumber(temps.minOrNull())}…${formatNumber(temps.maxOrNull())} °C"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Записей с осадками: ${monthRows.count { it.precipitationMm != null }} · наблюдений с ветром: ${monthRows.count { it.windSpeedMps != null }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
        }
        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.CenterHorizontally))
    }

    if (showNamedPlaceForm) NamedWeatherPlaceDialog(
        onDismiss = { showNamedPlaceForm = false },
        onSave = { name -> applyWrite(repository.saveNamedPlace(name), { updated -> snapshot = updated; selectedLocationId = updated.locations.firstOrNull { it.mapPlaceId == null && it.latitude == null && it.name.equals(name.trim(), true) }?.id; showNamedPlaceForm = false }) }
    )
    if (showObservationForm) WeatherObservationDialog(
        initial = observationToEdit,
        locations = places,
        mapPlaces = mapPlaces,
        outings = outings,
        initialOutingId = selectedOuting?.id ?: initialOutingId?.takeIf { id -> outings.any { it.id == id } },
        defaultLocation = selectedLocation,
        photoFileName = observationPhoto,
        onPhotoChange = { observationPhoto = it },
        onPickPhoto = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onDiscardPhoto = { file -> repository.discardPhoto(file) },
        onDismiss = {
            showObservationForm = false
            observationPhoto?.takeIf { it != observationToEdit?.photoFileName }?.let(repository::discardPhoto)
            observationToEdit = null
            observationPhoto = null
        },
        onSave = { draft ->
            val result = repository.saveObservation(draft, expectedUpdatedAt = observationToEdit?.updatedAt)
            when (result) {
                is WeatherWriteResult.Updated -> {
                    snapshot = result.snapshot
                    showObservationForm = false
                    observationToEdit = null
                    observationPhoto = null
                    null
                }
                is WeatherWriteResult.Failure -> result.message
            }
        }
    )
    deleteLocationTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteLocationTarget = null },
            title = { Text("Забыть место WEATHER?") },
            text = { Text("Локальная карточка места и кэш прогноза будут удалены. Сохранённые наблюдения защищены и не будут удалены.") },
            confirmButton = { TextButton(onClick = { applyWrite(repository.forgetLocation(target.id), { snapshot = it; if (selectedLocationId == target.id) selectedLocationId = null; deleteLocationTarget = null }) }) { Text("Забыть") } },
            dismissButton = { TextButton(onClick = { deleteLocationTarget = null }) { Text("Отмена") } }
        )
    }
    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Удалить погодную запись?") },
            text = { Text("Личная запись будет удалена с устройства. Это действие нельзя отменить.") },
            confirmButton = { TextButton(onClick = { applyWrite(repository.deleteObservation(target.id), { snapshot = it; deleteTarget = null }) }) { Text("Удалить") } },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Отмена") } }
        )
    }
}

@Composable
private fun rememberForecast(repository: WeatherRepository, location: WeatherLocation): WeatherForecastResult? {
    val requestKey = listOf(location.id, location.mapPlaceId, location.latitude, location.longitude, location.name)
    var result by remember(repository, requestKey) { mutableStateOf<WeatherForecastResult?>(null) }
    LaunchedEffect(repository, requestKey) {
        result = withContext(Dispatchers.IO) { repository.fetchForecast(location) }
    }
    return result
}

@Composable
private fun CurrentLocationCard(
    places: List<WeatherLocation>,
    selectedLocation: WeatherLocation?,
    menuOpen: Boolean,
    onMenu: () -> Unit,
    onMenuDismiss: () -> Unit,
    onSelect: (WeatherLocation) -> Unit
) {
    Box {
        OutlinedButton(onClick = onMenu, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.LocationOn, null); Spacer(Modifier.width(7.dp)); Text(selectedLocation?.name ?: "Выбрать место", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = onMenuDismiss) {
            places.forEach { place -> DropdownMenuItem(text = { Text(place.name) }, onClick = { onSelect(place) }) }
            if (places.isEmpty()) DropdownMenuItem(text = { Text("Сначала выбери или добавь место ниже") }, onClick = {})
        }
    }
}

@Composable
private fun StatusCard(status: WeatherDataStatus, detail: String) {
    val colors = MaterialTheme.colorScheme
    val unavailable = status == WeatherDataStatus.ERROR || status == WeatherDataStatus.UNAVAILABLE || status == WeatherDataStatus.NOT_CONFIGURED
    Card(Modifier.fillMaxWidth(), shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = if (unavailable) colors.errorContainer else colors.surfaceVariant)) {
        Column(Modifier.padding(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Info, null, tint = if (unavailable) colors.onErrorContainer else colors.onSurfaceVariant)
                Text(status.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = if (unavailable) colors.onErrorContainer else colors.onSurfaceVariant, modifier = Modifier.weight(1f))
            }
            Text(detail, modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = if (unavailable) colors.onErrorContainer else colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun WeatherSectionHeading(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 10.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun WeatherEmptyState(title: String, body: String, action: (@Composable () -> Unit)? = null) = DikoraIllustratedEmptyState(
    title = title,
    body = body,
    assetPath = "images/weather_hero.jpg",
    fallbackIcon = Icons.Rounded.Cloud,
    modifier = Modifier.padding(vertical = DikoraTokens.spaceSmall),
    action = action
)

@Composable
private fun WeatherForecastPointCard(point: ru.dikora.app.data.weather.WeatherForecastPoint) {
    Card(Modifier.fillMaxWidth().padding(vertical = 3.dp), shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(12.dp)) {
            Text(formatWeatherTime(point.time), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            point.temperatureC?.let { temperature ->
                Text("${formatNumber(temperature)} °C", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text("Температура", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val known = buildList {
                point.feelsLikeC?.let { add("Ощущается как: ${formatNumber(it)} °C") }
                point.precipitationProbabilityPercent?.let { add("Вероятность осадков: $it%") }
                point.precipitationMm?.let { add("Осадки: ${formatNumber(it)} мм") }
                point.windSpeedMps?.let { add("Ветер: ${formatNumber(it)} м/с${point.windDirectionDegrees?.let { angle -> " · $angle°" }.orEmpty()}") }
                point.windGustMps?.let { add("Порывы: ${formatNumber(it)} м/с") }
                point.humidityPercent?.let { add("Влажность: $it%") }
                point.pressureHpa?.let { add("Давление: ${formatNumber(it)} гПа") }
                point.cloudCoverPercent?.let { add("Облачность: $it%") }
                point.visibilityKm?.let { add("Видимость: ${formatNumber(it)} км") }
                point.sunriseAt?.let { add("Восход: ${formatWeatherTime(it)}") }
                point.sunsetAt?.let { add("Закат: ${formatWeatherTime(it)}") }
            }
            if (known.isEmpty() && point.temperatureC == null) Text("Источник не предоставил значений для этой точки времени.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            else known.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
private fun WeatherObservationCard(
    row: WeatherObservation,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onFavorite: () -> Unit,
    onOpenOuting: () -> Unit
) {
    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp), shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(row.locationName.ifBlank { "Место не указано" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(formatWeatherTime(row.observedAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onFavorite) { Icon(if (row.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, contentDescription = if (row.isFavorite) "Убрать из избранного" else "В избранное") }
            }
            val metrics = buildList {
                row.temperatureC?.let { add("Температура ${formatNumber(it)} °C") }
                row.feelsLikeC?.let { add("ощущается ${formatNumber(it)} °C") }
                row.windSpeedMps?.let { add("ветер ${formatNumber(it)} м/с${row.windDirectionDegrees?.let { angle -> " · $angle°" }.orEmpty()}") }
                row.precipitationMm?.let { add("осадки ${formatNumber(it)} мм") }
                row.cloudCoverPercent?.let { add("облачность $it%") }
                row.pressureHpa?.let { add("давление ${formatNumber(it)} гПа") }
                row.humidityPercent?.let { add("влажность $it%") }
                row.visibilityKm?.let { add("видимость ${formatNumber(it)} км") }
            }
            Text(if (metrics.isEmpty()) "Показатели не заполнены" else metrics.joinToString(" · "), modifier = Modifier.padding(top = 3.dp), style = MaterialTheme.typography.bodySmall)
            if (row.comment.isNotBlank()) Text(row.comment, modifier = Modifier.padding(top = 5.dp), style = MaterialTheme.typography.bodyMedium)
            Text("${row.kind.label} · не официальное измерение и не прогноз", modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            row.photoFileName?.let { Text("Прикреплено локальное фото", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Row {
                TextButton(onClick = onEdit) { Icon(Icons.Rounded.Edit, null); Text("Изменить") }
                TextButton(onClick = onDelete) { Icon(Icons.Rounded.DeleteOutline, null); Text("Удалить") }
                if (row.outingId != null) TextButton(onClick = onOpenOuting) { Text("Связанный выезд") }
            }
        }
    }
}

@Composable
private fun WeatherDiaryStats(rows: List<WeatherObservation>) {
    val temperatures = rows.mapNotNull(WeatherObservation::temperatureC)
    Card(Modifier.fillMaxWidth().padding(vertical = 8.dp), shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f))) {
        Column(Modifier.padding(12.dp)) {
            Text("Только сохранённые пользовательские данные", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Text("Записей: ${rows.size} · температур: ${temperatures.size} · с указанными осадками: ${rows.count { it.precipitationMm != null }}", style = MaterialTheme.typography.bodySmall)
            if (temperatures.isNotEmpty()) Text("Диапазон введённых температур: ${formatNumber(temperatures.minOrNull())}…${formatNumber(temperatures.maxOrNull())} °C", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun NamedWeatherPlaceDialog(onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Населённый пункт") },
        text = {
            Column {
                OutlinedTextField(value = name, onValueChange = { name = it.take(180) }, label = { Text("Название") }, singleLine = true)
                Text("Название сохраняется локально и не геокодируется. Без координат прогноз недоступен.", modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = { if (name.isNotBlank()) onSave(name) }, enabled = name.isNotBlank()) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeatherObservationDialog(
    initial: WeatherObservation?,
    locations: List<WeatherLocation>,
    mapPlaces: List<PlaceEntry>,
    outings: List<OutingEntity>,
    initialOutingId: String?,
    defaultLocation: WeatherLocation?,
    photoFileName: String?,
    onPhotoChange: (String?) -> Unit,
    onPickPhoto: () -> Unit,
    onDiscardPhoto: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (WeatherObservation) -> String?
) {
    val now = remember(initial?.id) { initial?.observedAt ?: System.currentTimeMillis() }
    var observedAt by remember(initial?.id) { mutableStateOf(now) }
    var mapPlaceId by remember(initial?.id, initial?.mapPlaceId, defaultLocation?.id) { mutableStateOf(initial?.mapPlaceId ?: defaultLocation?.mapPlaceId) }
    var locationName by remember(initial?.id, defaultLocation?.id) { mutableStateOf(initial?.locationName ?: defaultLocation?.name.orEmpty()) }
    var outingId by remember(initial?.id, initialOutingId) { mutableStateOf(initial?.outingId ?: initialOutingId) }
    var kind by remember(initial?.id, initialOutingId) { mutableStateOf(initial?.kind ?: if (initialOutingId != null) WeatherObservationKind.OUTING_ACTUAL else WeatherObservationKind.MANUAL) }
    var kindMenu by remember { mutableStateOf(false) }
    var temperature by remember(initial?.id) { mutableStateOf(initial?.temperatureC?.toString().orEmpty()) }
    var feelsLike by remember(initial?.id) { mutableStateOf(initial?.feelsLikeC?.toString().orEmpty()) }
    var wind by remember(initial?.id) { mutableStateOf(initial?.windSpeedMps?.toString().orEmpty()) }
    var windDirection by remember(initial?.id) { mutableStateOf(initial?.windDirectionDegrees?.toString().orEmpty()) }
    var precipitation by remember(initial?.id) { mutableStateOf(initial?.precipitationMm?.toString().orEmpty()) }
    var cloud by remember(initial?.id) { mutableStateOf(initial?.cloudCoverPercent?.toString().orEmpty()) }
    var pressure by remember(initial?.id) { mutableStateOf(initial?.pressureHpa?.toString().orEmpty()) }
    var humidity by remember(initial?.id) { mutableStateOf(initial?.humidityPercent?.toString().orEmpty()) }
    var visibility by remember(initial?.id) { mutableStateOf(initial?.visibilityKm?.toString().orEmpty()) }
    var comment by remember(initial?.id) { mutableStateOf(initial?.comment.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    var placeMenu by remember { mutableStateOf(false) }
    var outingMenu by remember { mutableStateOf(false) }
    val context = LocalContext.current
    fun setDate(year: Int, month: Int, day: Int) {
        val zone = ZoneId.systemDefault()
        val current = Instant.ofEpochMilli(observedAt).atZone(zone)
        observedAt = LocalDateTime.of(year, month + 1, day, current.hour, current.minute).atZone(zone).toInstant().toEpochMilli()
    }
    fun setTime(hour: Int, minute: Int) {
        val zone = ZoneId.systemDefault()
        val current = Instant.ofEpochMilli(observedAt).atZone(zone)
        observedAt = current.toLocalDate().atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
    }
    fun optionalDouble(value: String, label: String): Double? {
        if (value.isBlank()) return null
        return value.trim().replace(',', '.').toDoubleOrNull()?.takeIf(Double::isFinite)
            ?: throw IllegalArgumentException("Поле «$label» должно быть числом.")
    }
    fun optionalInt(value: String, label: String): Int? {
        if (value.isBlank()) return null
        return value.trim().toIntOrNull() ?: throw IllegalArgumentException("Поле «$label» должно быть целым числом.")
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null || initial.id.isBlank()) "Новое погодное наблюдение" else "Изменить наблюдение") },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("Личная запись · не официальное измерение", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = {
                        val local = Instant.ofEpochMilli(observedAt).atZone(ZoneId.systemDefault())
                        DatePickerDialog(context, { _, y, m, d -> setDate(y, m, d) }, local.year, local.monthValue - 1, local.dayOfMonth).show()
                    }, modifier = Modifier.weight(1f)) { Icon(Icons.Rounded.CalendarMonth, null); Text(formatWeatherDate(observedAt)) }
                    OutlinedButton(onClick = {
                        val local = Instant.ofEpochMilli(observedAt).atZone(ZoneId.systemDefault())
                        TimePickerDialog(context, { _, h, m -> setTime(h, m) }, local.hour, local.minute, true).show()
                    }, modifier = Modifier.weight(1f)) { Text(Instant.ofEpochMilli(observedAt).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))) }
                }
                Box {
                    OutlinedButton(onClick = { placeMenu = true }, modifier = Modifier.fillMaxWidth()) { Text(mapPlaceId?.let { id -> mapPlaces.firstOrNull { it.id == id }?.name } ?: "Связать с местом MAP (необязательно)") }
                    DropdownMenu(expanded = placeMenu, onDismissRequest = { placeMenu = false }) {
                        DropdownMenuItem(text = { Text("Без связи с MAP") }, onClick = { mapPlaceId = null; placeMenu = false })
                        mapPlaces.forEach { place -> DropdownMenuItem(text = { Text(place.name) }, onClick = { mapPlaceId = place.id; locationName = place.name; placeMenu = false }) }
                        if (mapPlaces.isEmpty()) DropdownMenuItem(text = { Text("Сохранённых мест MAP нет") }, onClick = { placeMenu = false })
                    }
                }
                OutlinedTextField(value = locationName, onValueChange = { locationName = it.take(180) }, label = { Text("Место или населённый пункт · необязательно") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Box {
                    OutlinedButton(onClick = { outingMenu = true }, modifier = Modifier.fillMaxWidth()) { Text(outingId?.let { id -> outings.firstOrNull { it.id == id }?.title } ?: "Связать с выездом (необязательно)") }
                    DropdownMenu(expanded = outingMenu, onDismissRequest = { outingMenu = false }) {
                        DropdownMenuItem(text = { Text("Без связи с выездом") }, onClick = { outingId = null; if (kind == WeatherObservationKind.OUTING_ACTUAL) kind = WeatherObservationKind.MANUAL; outingMenu = false })
                        outings.forEach { outing -> DropdownMenuItem(text = { Text("${outing.title} · ${outing.status.label}") }, onClick = { outingId = outing.id; outingMenu = false }) }
                    }
                }
                if (outingId != null) {
                    Box {
                        OutlinedButton(onClick = { kindMenu = true }, modifier = Modifier.fillMaxWidth()) { Text("Тип записи: ${kind.label}") }
                        DropdownMenu(expanded = kindMenu, onDismissRequest = { kindMenu = false }) {
                            WeatherObservationKind.entries.forEach { option ->
                                DropdownMenuItem(text = { Text(option.label) }, onClick = { kind = option; kindMenu = false })
                            }
                        }
                    }
                    Text("Данные выезда — личная запись участника, а не официальный замер.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                WeatherNumberField(temperature, { temperature = it }, "Температура, °C", decimal = true)
                WeatherNumberField(feelsLike, { feelsLike = it }, "Ощущается как, °C", decimal = true)
                WeatherNumberField(wind, { wind = it }, "Ветер, м/с", decimal = true)
                WeatherNumberField(windDirection, { windDirection = it }, "Направление ветра, 0–359°", decimal = false)
                WeatherNumberField(precipitation, { precipitation = it }, "Осадки, мм", decimal = true)
                WeatherNumberField(cloud, { cloud = it }, "Облачность, %", decimal = false)
                WeatherNumberField(pressure, { pressure = it }, "Давление, гПа", decimal = true)
                WeatherNumberField(humidity, { humidity = it }, "Влажность, %", decimal = false)
                WeatherNumberField(visibility, { visibility = it }, "Видимость, км", decimal = true)
                OutlinedTextField(value = comment, onValueChange = { comment = it.take(2000) }, label = { Text("Комментарий") }, minLines = 2, maxLines = 5, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = onPickPhoto) { Icon(Icons.Rounded.Image, null); Text(if (photoFileName == null) "Добавить фото" else "Заменить фото") }
                    if (photoFileName != null) TextButton(onClick = { photoFileName?.let(onDiscardPhoto); onPhotoChange(null) }) { Text("Убрать") }
                }
                photoFileName?.let { WeatherPhotoPreview(it) }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                try {
                    val draft = (initial ?: WeatherObservation()).copy(
                        observedAt = observedAt,
                        locationName = locationName,
                        mapPlaceId = mapPlaceId,
                        outingId = outingId,
                        kind = kind,
                        temperatureC = optionalDouble(temperature, "Температура"),
                        feelsLikeC = optionalDouble(feelsLike, "Ощущаемая температура"),
                        windSpeedMps = optionalDouble(wind, "Ветер"),
                        windDirectionDegrees = optionalInt(windDirection, "Направление ветра"),
                        precipitationMm = optionalDouble(precipitation, "Осадки"),
                        cloudCoverPercent = optionalInt(cloud, "Облачность"),
                        pressureHpa = optionalDouble(pressure, "Давление"),
                        humidityPercent = optionalInt(humidity, "Влажность"),
                        visibilityKm = optionalDouble(visibility, "Видимость"),
                        comment = comment,
                        photoFileName = photoFileName
                    )
                    error = onSave(draft)
                } catch (failure: Exception) { error = failure.message ?: "Проверь введённые значения." }
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun WeatherNumberField(value: String, onValueChange: (String) -> Unit, label: String, decimal: Boolean) {
    OutlinedTextField(
        value = value,
        onValueChange = { input -> onValueChange(input.filter { it.isDigit() || it == '-' || it == ',' || it == '.' }.take(16)) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun WeatherPhotoPreview(fileName: String) {
    val context = LocalContext.current
    val bitmap by produceState<android.graphics.Bitmap?>(initialValue = null, fileName) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val file = java.io.File(context.filesDir, "weather/photos/$fileName")
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, options)
                var sample = 1
                while (options.outWidth / sample > 1400 || options.outHeight / sample > 1400) sample *= 2
                BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
            }.getOrNull()
        }
    }
    bitmap?.let { Image(it.asImageBitmap(), contentDescription = "Фотография погодного наблюдения", modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp), contentScale = androidx.compose.ui.layout.ContentScale.Crop) }
        ?: Text("Фото сохранено локально", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private fun formatWeatherTime(timestamp: Long): String = DateTimeFormatter.ofPattern("dd.MM.yyyy · HH:mm", Locale("ru")).withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(timestamp))
private fun forecastValidityLabel(forecast: WeatherForecast): String = forecast.validUntil?.let { "действует до ${formatWeatherTime(it)}" } ?: "срок действия не указан"
private fun formatWeatherDate(timestamp: Long): String = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale("ru")).withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(timestamp))
private fun formatNumber(number: Double?): String = number?.let { String.format(Locale.ROOT, "%.1f", it).trimEnd('0').trimEnd('.') } ?: "—"
