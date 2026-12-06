package ru.dikora.app.ui.screens

import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.DikoraSearchField
import ru.dikora.app.ui.theme.DikoraPageHeading
import ru.dikora.app.ui.theme.DikoraErrorState
import ru.dikora.app.ui.theme.DikoraLoadingState

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.location.Location
import android.net.Uri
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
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
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import ru.dikora.app.data.CoordinateInputResult
import ru.dikora.app.data.CoordinateValidator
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
import ru.dikora.app.ui.components.LocalExportButton
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PlacesScreen(
    repository: PlaceRepository,
    historySource: PlaceVisitHistorySource,
    placeVisitStore: PlaceVisitStore,
    onOpenOuting: (String) -> Unit
) {
    val outings by historySource.observeOutings().collectAsState(initial = emptyList())
    var visitLinks by remember(placeVisitStore) { mutableStateOf<PlaceVisitLoadResult?>(null) }
    LaunchedEffect(placeVisitStore) { visitLinks = placeVisitStore.load() }
    var loadResult by remember(repository) { mutableStateOf<PlaceLoadResult?>(null) }
    var isLoadingPlaces by remember(repository) { mutableStateOf(true) }
    var searchText by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<PlaceCategory?>(null) }
    var favoritesOnly by remember { mutableStateOf(false) }
    var showEditor by remember { mutableStateOf(false) }
    var editingPlace by remember { mutableStateOf<PlaceEntry?>(null) }
    var selectedPlace by remember { mutableStateOf<PlaceEntry?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(repository) {
        isLoadingPlaces = true
        try {
            loadResult = loadPlacesOnIo(repository)
        } finally {
            isLoadingPlaces = false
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
    val visible = places.filter { place ->
        (searchText.isBlank() || place.name.contains(searchText.trim(), ignoreCase = true)) &&
            (selectedCategory == null || place.category == selectedCategory) &&
            (!favoritesOnly || place.isFavorite)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = DikoraTokens.pageGutter)
    ) {
        item {
            ScreenHeading("Мои места", "Личный каталог точек для выездов")
            DikoraSearchField(
                value = searchText,
                onValueChange = { searchText = it },
                label = "Поиск по названию"
            )
            Spacer(Modifier.height(12.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = selectedCategory == null, onClick = { selectedCategory = null }, label = { Text("Все") })
                PlaceCategory.entries.forEach { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = if (selectedCategory == category) null else category },
                        label = { Text(category.label) }
                    )
                }
            }
            FilterChip(
                selected = favoritesOnly,
                onClick = { favoritesOnly = !favoritesOnly },
                label = { Text("Избранное") },
                leadingIcon = { Icon(Icons.Rounded.Favorite, contentDescription = null, modifier = Modifier.size(17.dp)) }
            )
            Spacer(Modifier.height(8.dp))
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
            Spacer(Modifier.height(18.dp))
        }

        when (val result = loadResult) {
            null -> item { DikoraLoadingState("Загружаем места") }
            is PlaceLoadResult.Failure -> item { ErrorCard(result.message) { reload() } }
            is PlaceLoadResult.Success -> when {
                places.isEmpty() -> item { EmptyPlacesState { editingPlace = null; showEditor = true } }
                visible.isEmpty() -> item {
                    Text("По этим условиям места не найдены.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                else -> {
                    item {
                        Text("МЕСТА · ${visible.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(DikoraTokens.spaceSmall))
                    }
                    itemsIndexed(visible, key = { index, place -> "${place.id}-$index" }) { _, place ->
                        PlaceCard(
                            place = place,
                            photoFile = place.photoFileNames.firstOrNull()?.let(repository::photoFile),
                            repository = repository,
                            onOpen = {
                                visitLinks = placeVisitStore.load()
                                selectedPlace = place
                            },
                            onFavorite = {
                                scope.launch {
                                    repository.setFavorite(place.id, !place.isFavorite)
                                        .onSuccess { reload() }
                                        .onFailure { message = it.message ?: "Не удалось изменить избранное." }
                                }
                            }
                        )
                        Spacer(Modifier.height(DikoraTokens.spaceSmall))
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showEditor) {
        PlaceEditorDialog(
            repository = repository,
            initial = editingPlace,
            onDismiss = { showEditor = false },
            onSaved = { outcome ->
                showEditor = false
                reload()
                selectedPlace = outcome.place
                if (outcome.photosLeftBehind > 0) {
                    message = "Место сохранено, но ${outcome.photosLeftBehind} старых фото не удалось удалить. Они остались в закрытом хранилище приложения."
                }
            }
        )
    }
    selectedPlace?.let { place ->
        PlaceDetailDialog(
            place = (places.firstOrNull { it.id == place.id } ?: place),
            repository = repository,
            visitLinks = visitLinks,
            placeVisitStore = placeVisitStore,
            outings = outings,
            livePlaceIds = places.mapTo(mutableSetOf()) { it.id },
            onOpenOuting = onOpenOuting,
            onDismiss = { selectedPlace = null },
            onEdit = { latest ->
                selectedPlace = null
                editingPlace = latest
                showEditor = true
            },
            onDeleted = { outcome ->
                selectedPlace = null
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
private fun PlaceCard(
    place: PlaceEntry,
    photoFile: java.io.File?,
    repository: PlaceRepository,
    onOpen: () -> Unit,
    onFavorite: () -> Unit
) {
    Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column {
            Row(Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                PlacePhoto(photoFile, Modifier.size(width = 82.dp, height = 76.dp))
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text(place.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(place.category.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text(
                        place.description.ifBlank { place.latitude?.let { "Координаты сохранены" } ?: formatPlaceDate(place.createdAt) },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onFavorite) {
                    Icon(
                        if (place.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (place.isFavorite) "Убрать из избранного" else "В избранное",
                        tint = if (place.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            LocalExportButton(
                request = ru.dikora.app.data.export.LocalExportRequest("MAP", "PLACE", place.id, "MAP-${place.name}")
            )
        }
    }
}

private fun assignProducedBitmap(scope: MutableState<Bitmap?>, bitmap: Bitmap?) {
    scope.value = bitmap
}

@Composable
private fun PlacePhoto(file: java.io.File?, modifier: Modifier = Modifier) {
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
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.Place, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
            Spacer(Modifier.height(12.dp))
            Text("Каталог пока пуст", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
private fun PlaceDetailDialog(
    place: PlaceEntry,
    repository: PlaceRepository,
    visitLinks: PlaceVisitLoadResult?,
    placeVisitStore: PlaceVisitStore,
    outings: List<PlaceVisitHistoryOuting>,
    livePlaceIds: Set<String>,
    onOpenOuting: (String) -> Unit,
    onDismiss: () -> Unit,
    onEdit: (PlaceEntry) -> Unit,
    onDeleted: (PlaceDeleteOutcome) -> Unit,
    onFailure: (String) -> Unit
) {
    var confirmDelete by remember(place.id) { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val contentMaxHeight = dialogContentMaxHeight(480.dp)
    val visitHistory = (visitLinks as? PlaceVisitLoadResult.Success)?.let { result ->
        val liveVersions = outings.associate { it.id to it.updatedAt }
        val linkedIds = placeVisitStore.linkedOutingIds(result.links, place.id, livePlaceIds, liveVersions).toSet()
        outings.filter { it.id in linkedIds }.sortedByDescending(PlaceVisitHistoryOuting::startedAt)
    }.orEmpty()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(place.name, modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
                IconButton(onClick = { onEdit(place) }) { Icon(Icons.Rounded.Edit, contentDescription = "Редактировать") }
            }
        },
        text = {
            Column(Modifier.heightIn(max = contentMaxHeight).verticalScroll(rememberScrollState())) {
                Text(place.category.label, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                if (place.description.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(place.description)
                }
                Spacer(Modifier.height(DikoraTokens.spaceSmall))
                if (place.latitude != null && place.longitude != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f).padding(start = 8.dp)) {
                            Text("${place.latitude}, ${place.longitude}", style = MaterialTheme.typography.bodySmall)
                            Text("Координаты хранятся только на устройстве", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = {
                            clipboard.setText(AnnotatedString("${place.latitude}, ${place.longitude}"))
                        }) { Icon(Icons.Rounded.ContentCopy, contentDescription = "Копировать координаты") }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text(" Личное · не публикуется", style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    Text(" Создано ${formatPlaceDate(place.createdAt)}", style = MaterialTheme.typography.bodySmall)
                }
                if (place.photoFileNames.isNotEmpty()) {
                    Spacer(Modifier.height(DikoraTokens.spaceSmall))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        place.photoFileNames.forEach { name ->
                            PlacePhoto(repository.photoFile(name), Modifier.size(width = 150.dp, height = 110.dp))
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("История посещений", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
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
    var latitude by remember(initial?.id) { mutableStateOf(initial?.latitude?.toString().orEmpty()) }
    var longitude by remember(initial?.id) { mutableStateOf(initial?.longitude?.toString().orEmpty()) }
    var gpsAccuracyMeters by remember(initial?.id) { mutableStateOf<Float?>(null) }
    var favorite by remember(initial?.id) { mutableStateOf(initial?.isFavorite ?: false) }
    val creationPreview = remember(initial?.id) { initial?.createdAt ?: System.currentTimeMillis() }
    val retainedPhotos = remember(initial?.id) { mutableStateListOf<String>().apply { addAll(initial?.photoFileNames.orEmpty()) } }
    val newPhotoUris = remember { mutableStateListOf<Uri>() }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }

    fun requestGps() {
        scope.launch {
            loading = true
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

private fun formatPlaceDate(millis: Long): String = SimpleDateFormat("d MMM yyyy", Locale("ru")).format(Date(millis))
