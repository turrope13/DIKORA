package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.text.font.FontWeight
import ru.dikora.app.ui.theme.DikoraTokens
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.CoordinateValidator
import ru.dikora.app.data.CoordinateInputResult
import ru.dikora.app.data.map.*
import java.util.UUID
import java.util.Locale

@Composable
fun RouteStudioDialog(places: List<PlaceEntry>, startNew: Boolean = false, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { RouteStore(context) }
    val scope = rememberCoroutineScope()
    var routes by remember { mutableStateOf<List<SavedRoute>?>(null) }
    var draft by remember { mutableStateOf<SavedRoute?>(null) }
    var editBaseline by remember { mutableStateOf<SavedRoute?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<SavedRoute?>(null) }
    var placeQuery by remember { mutableStateOf("") }
    var exportMessage by remember { mutableStateOf<String?>(null) }
    val exportPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val bytes = store.exportSnapshot().getOrThrow().toString().toByteArray(Charsets.UTF_8)
                        require(bytes.size <= 4 * 1024 * 1024) { "Снимок превышает лимит импорта 4 МБ" }
                        val output = context.contentResolver.openOutputStream(uri, "wt")
                            ?: throw IllegalStateException("Не удалось открыть файл для записи")
                        output.use { it.write(bytes); it.flush() }
                        val operationContext = currentCoroutineContext()
                        val observed = context.contentResolver.openInputStream(uri)?.use {
                            readRouteDocument(it) { operationContext.ensureActive() }
                        } ?: error("Не удалось открыть записанный файл для проверки")
                        check(observed.contentEquals(bytes)) { "Контрольное чтение не подтвердило экспорт." }
                    }
                    exportMessage = "Файл маршрутов записан и проверен контрольным чтением"
                    error = null
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) { error = e.message ?: "Ошибка экспорта"; exportMessage = null }
                finally { busy = false }
            }
        }
    }
    var importSnapshot by remember { mutableStateOf<org.json.JSONObject?>(null) }
    var importPreview by remember { mutableStateOf<RouteImportPreview?>(null) }
    val importPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                try {
                    val snapshot = withContext(Dispatchers.IO) {
                        val operationContext = currentCoroutineContext()
                        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                            readRouteDocument(input) { operationContext.ensureActive() }
                        } ?: throw IllegalStateException("Не удалось открыть файл")
                        val decoded = Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString()
                        val root = org.json.JSONObject(decoded)
                        root.optJSONObject("routeStudioSnapshot") ?: root
                    }
                    importPreview = withContext(Dispatchers.IO) { store.previewImport(snapshot).getOrThrow() }
                    importSnapshot = snapshot
                    error = null
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) { error = e.message ?: "Ошибка импорта" }
                finally { busy = false }
            }
        }
    }
    LaunchedEffect(store) {
        withContext(Dispatchers.IO) { store.load() }.fold({ loaded ->
            routes = loaded
            if (startNew) {
                editBaseline = null
                draft = SavedRoute(UUID.randomUUID().toString(), "", emptyList())
            }
        }, { error = it.message ?: "Ошибка чтения" })
    }
    AlertDialog(onDismissRequest = { if (!busy) onDismiss() }, title = { Column { Text("DALVETER", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary); Text(if (draft == null) "Маршруты" else "Редактор маршрута", fontWeight = FontWeight.Bold) } }, text = {
        Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            exportMessage?.let { Text(it) }
            val current = draft
            if (current == null) {
                if (routes == null && error == null) CircularProgressIndicator()
                routes?.let { saved ->
                    Text("Сохранённые маршруты · ${saved.size}", style = MaterialTheme.typography.labelLarge)
                    if (saved.isEmpty()) Text("Создайте первый маршрут из сохранённых или ручных точек.", style = MaterialTheme.typography.bodyMedium)
                }
                routes.orEmpty().forEach { route ->
                    Card(modifier = Modifier.fillMaxWidth(), shape = DikoraTokens.cardRadius,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(route.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${route.stops.size} остановок · " + (route.geometry().completeMeters?.let {
                                String.format(Locale.ROOT, "%.2f км по прямой", it / 1000)
                            } ?: "Длина не подтверждена"), style = MaterialTheme.typography.bodySmall)
                            Row {
                                TextButton(onClick = { editBaseline = route; draft = route; error = null }, enabled = !busy, modifier = Modifier.weight(1f)) { Text("Открыть") }
                                TextButton(onClick = { pendingDelete = route }, enabled = !busy) { Text("Удалить") }
                            }
                        }
                    }
                }
                OutlinedButton(onClick = { exportMessage = null; exportPicker.launch("dalveter-routes.json") }, enabled = !busy && routes != null) { Text("Экспорт JSON маршрутов") }
                OutlinedButton(onClick = { importPicker.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }, enabled = !busy && routes != null) { Text("Проверить JSON маршрутов") }
                Button(onClick = { editBaseline = null; draft = SavedRoute(UUID.randomUUID().toString(), "", emptyList()); error = null }, enabled = routes != null && !busy, modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget)) { Text("Новый маршрут") }
            } else {
                OutlinedTextField(current.title, { draft = current.copy(title = it) }, label = { Text("Название") }, enabled = !busy, modifier = Modifier.fillMaxWidth())
                Row { Checkbox(current.returnToStart, { draft = current.copy(returnToStart = it) }, enabled = !busy); Text("Вернуться к старту", Modifier.padding(top = 12.dp)) }
                val geometry = current.geometry()
                Surface(shape = DikoraTokens.cardRadius, color = MaterialTheme.colorScheme.primaryContainer) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Геометрия маршрута", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(geometry.completeMeters?.let { String.format(Locale.ROOT, "%.2f км по прямой", it / 1000) } ?: "Полная длина пока неизвестна", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("${current.stops.size} остановок · не расчёт времени или проходимости", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
                RoutePreview(current)
                RouteLegDetails(current)
                if (editBaseline != null) {
                    TextButton(enabled = !busy, onClick = {
                        editBaseline = null
                        draft = current.copy(id = UUID.randomUUID().toString())
                        error = null
                    }) { Text("Сохранить как отдельный маршрут") }
                }
                TextButton(enabled = !busy && current.stops.size >= 2, onClick = { draft = reverseRoute(current) }) { Text("Развернуть маршрут") }
                current.stops.forEachIndexed { index, stop ->
                    Text("${index + 1}. ${stop.title}")
                    Row {
                        TextButton(enabled = !busy && index > 0, onClick = { draft = current.copy(stops = current.stops.toMutableList().apply { add(index-1, removeAt(index)) }) }) { Text("Выше") }
                        TextButton(enabled = !busy && index < current.stops.lastIndex, onClick = { draft = current.copy(stops = current.stops.toMutableList().apply { add(index+1, removeAt(index)) }) }) { Text("Ниже") }
                        TextButton(enabled = !busy, onClick = { draft = current.copy(stops = current.stops.filterNot { it.id == stop.id }) }) { Text("Убрать") }
                    }
                }
                HorizontalDivider()
                Text("Добавить точку вручную", style = MaterialTheme.typography.titleSmall)
                ManualRouteStopEditor(enabled = !busy && current.stops.size < 500) { title, coordinates ->
                    draft = current.copy(stops = current.stops + RouteStop(UUID.randomUUID().toString(), title, coordinates))
                }
                Text("Добавить сохранённое место")
                OutlinedTextField(placeQuery, { placeQuery = it }, label = { Text("Поиск места") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                places.filter { it.name.contains(placeQuery.trim(), ignoreCase = true) }.take(50).forEach { place ->
                    TextButton(enabled = !busy && current.stops.size < 500, onClick = {
                        val lat = place.latitude
                        val lon = place.longitude
                        val point = if (lat != null && lon != null) PlaceCoordinates(lat,lon) else null
                        draft = current.copy(stops = current.stops + RouteStop(UUID.randomUUID().toString(), place.name, point))
                    }) { Text(place.name) }
                }
            }
        }
    }, confirmButton = {
        val current = draft
        if (current != null) Button(enabled = !busy && current.title.isNotBlank() && current.stops.size >= 2, onClick = {
            val baseline = editBaseline
            busy = true
            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) { store.saveIfUnchanged(current, baseline).getOrThrow(); store.load().getOrThrow() }
                    routes = result; draft = null; editBaseline = null; error = null
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) { error = e.message ?: "Ошибка сохранения" }
                finally { busy = false }
            }
        }) { Text("Сохранить") }
    }, dismissButton = { TextButton(enabled = !busy, onClick = { if (draft != null) { draft = null; editBaseline = null; error = null; scope.launch {
        withContext(Dispatchers.IO) { store.load() }.fold({ routes = it }, { error = it.message ?: "Ошибка чтения" })
    } } else onDismiss() }) { Text(if (draft != null) "Отмена" else "Закрыть") } })
    importPreview?.let { preview ->
        AlertDialog(onDismissRequest = { if (!busy) { importPreview = null; importSnapshot = null } },
            title = { Text("Предварительный анализ") },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Новые: ${preview.newRoutes}")
                Text("Идентичные: ${preview.identicalRoutes}")
                Text("Конфликты маршрутов: ${preview.conflictingRouteIds.size}")
                Text("Отсутствующие маршруты связей: ${preview.danglingPlanIds.size}")
                Text("Конфликты связей: ${preview.conflictingPlanIds.size}")
                Text("До подтверждения локальные данные не изменены.")
                if ((importSnapshot?.getJSONObject("planLinks")?.length() ?: 0) > 0) Text("Импорт связей экспедиций пока недоступен. Этот файл можно только проверить.")
            } },
            confirmButton = {
                val snapshot = importSnapshot
                val canImport = snapshot != null && snapshot.getJSONObject("planLinks").length() == 0 &&
                    preview.conflictingRouteIds.isEmpty() && preview.danglingPlanIds.isEmpty() &&
                    preview.conflictingPlanIds.isEmpty() && preview.newRoutes > 0
                Button(enabled = !busy && canImport, onClick = {
                    val selected = snapshot ?: return@Button
                    busy = true
                    scope.launch {
                        try {
                            routes = withContext(Dispatchers.IO) {
                                store.mergeImport(selected, emptySet()).getOrThrow()
                                store.load().getOrThrow()
                            }
                            importPreview = null; importSnapshot = null; error = null
                            exportMessage = "Маршруты импортированы"
                        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                        catch (e: Exception) { error = e.message ?: "Ошибка импорта"; importPreview = null; importSnapshot = null }
                        finally { busy = false }
                    }
                }) { Text("Добавить маршруты") }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { importPreview = null; importSnapshot = null }) { Text("Закрыть") } })
    }
    pendingDelete?.let { route ->
        AlertDialog(onDismissRequest = { if (!busy) pendingDelete = null }, title = { Text("Удалить маршрут?") },
            text = { Text(route.title + " · сохранённые места MAP не удаляются. Если маршрут связан с планами, сначала убери связи в планировщике.") },
            confirmButton = { TextButton(enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    try {
                        routes = withContext(Dispatchers.IO) { store.deleteIfUnchanged(route).getOrThrow(); store.load().getOrThrow() }
                        pendingDelete = null; error = null
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (e: Exception) {
                        error = e.message ?: "Ошибка удаления"; pendingDelete = null
                        withContext(Dispatchers.IO) { store.load() }.onSuccess { routes = it }
                    }
                    finally { busy = false }
                }
            }) { Text("Удалить") } },
            dismissButton = { TextButton(enabled = !busy, onClick = { pendingDelete = null }) { Text("Отмена") } })
    }
}

@Composable
private fun ManualRouteStopEditor(enabled: Boolean, onAdd: (String, PlaceCoordinates) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var latitude by remember { mutableStateOf("") }
    var longitude by remember { mutableStateOf("") }
    val parsed = remember(latitude, longitude) { CoordinateValidator.parse(latitude, longitude) }
    val point = (parsed as? CoordinateInputResult.Valid)?.coordinates
    TextButton(onClick = { expanded = !expanded }, enabled = enabled) {
        Text(if (expanded) "Скрыть ввод координат" else "Ввести координаты")
    }
    if (expanded) {
        OutlinedTextField(title, { title = it.take(200) }, label = { Text("Название точки") }, enabled = enabled, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(latitude, { latitude = it.take(40) }, label = { Text("Широта") }, singleLine = true, enabled = enabled, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(longitude, { longitude = it.take(40) }, label = { Text("Долгота") }, singleLine = true, enabled = enabled, modifier = Modifier.fillMaxWidth())
        if (parsed is CoordinateInputResult.Invalid) Text(parsed.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        OutlinedButton(enabled = enabled && title.isNotBlank() && point != null, onClick = {
            if (point != null) {
                onAdd(title.trim(), point)
                title = ""; latitude = ""; longitude = ""; expanded = false
            }
        }) { Text("Добавить точку") }
    }
}
