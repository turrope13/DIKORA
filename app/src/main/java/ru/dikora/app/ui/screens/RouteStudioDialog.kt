package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.map.*
import java.util.UUID
import java.util.Locale

@Composable
fun RouteStudioDialog(places: List<PlaceEntry>, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { RouteStore(context) }
    val scope = rememberCoroutineScope()
    var routes by remember { mutableStateOf<List<SavedRoute>?>(null) }
    var draft by remember { mutableStateOf<SavedRoute?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<SavedRoute?>(null) }
    var placeQuery by remember { mutableStateOf("") }
    LaunchedEffect(store) {
        withContext(Dispatchers.IO) { store.load() }.fold({ routes = it }, { error = it.message ?: "Ошибка чтения" })
    }
    AlertDialog(onDismissRequest = { if (!busy) onDismiss() }, title = { Text("Маршруты") }, text = {
        Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            val current = draft
            if (current == null) {
                if (routes == null && error == null) CircularProgressIndicator()
                routes.orEmpty().forEach { route ->
                    Row {
                        TextButton(onClick = { draft = route; error = null }, enabled = !busy, modifier = Modifier.weight(1f)) { Text(route.title) }
                        TextButton(onClick = { pendingDelete = route }, enabled = !busy) { Text("Удалить") }
                    }
                }
                Button(onClick = { draft = SavedRoute(UUID.randomUUID().toString(), "", emptyList()) }, enabled = routes != null && !busy) { Text("Новый маршрут") }
            } else {
                OutlinedTextField(current.title, { draft = current.copy(title = it) }, label = { Text("Название") }, enabled = !busy, modifier = Modifier.fillMaxWidth())
                Row { Checkbox(current.returnToStart, { draft = current.copy(returnToStart = it) }, enabled = !busy); Text("Вернуться к старту", Modifier.padding(top = 12.dp)) }
                val geometry = current.geometry()
                Text(geometry.completeMeters?.let { String.format(Locale.ROOT, "%.2f км по прямой", it / 1000) } ?: "Полная длина пока неизвестна")
                RoutePreview(current)
                current.stops.forEachIndexed { index, stop ->
                    Text("${index + 1}. ${stop.title}")
                    Row {
                        TextButton(enabled = !busy && index > 0, onClick = { draft = current.copy(stops = current.stops.toMutableList().apply { add(index-1, removeAt(index)) }) }) { Text("Выше") }
                        TextButton(enabled = !busy && index < current.stops.lastIndex, onClick = { draft = current.copy(stops = current.stops.toMutableList().apply { add(index+1, removeAt(index)) }) }) { Text("Ниже") }
                        TextButton(enabled = !busy, onClick = { draft = current.copy(stops = current.stops.filterNot { it.id == stop.id }) }) { Text("Убрать") }
                    }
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
            busy = true
            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) { store.save(current).getOrThrow(); store.load().getOrThrow() }
                    routes = result; draft = null; error = null
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) { error = e.message ?: "Ошибка сохранения" }
                finally { busy = false }
            }
        }) { Text("Сохранить") }
    }, dismissButton = { TextButton(enabled = !busy, onClick = { if (draft != null) draft = null else onDismiss() }) { Text(if (draft != null) "Отмена" else "Закрыть") } })
    pendingDelete?.let { route ->
        AlertDialog(onDismissRequest = { if (!busy) pendingDelete = null }, title = { Text("Удалить маршрут?") },
            text = { Text(route.title + " · сохранённые места MAP не удаляются.") },
            confirmButton = { TextButton(enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    try {
                        routes = withContext(Dispatchers.IO) { store.delete(route.id).getOrThrow(); store.load().getOrThrow() }
                        pendingDelete = null; error = null
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (e: Exception) { error = e.message ?: "Ошибка удаления"; pendingDelete = null }
                    finally { busy = false }
                }
            }) { Text("Удалить") } },
            dismissButton = { TextButton(enabled = !busy, onClick = { pendingDelete = null }) { Text("Отмена") } })
    }
}
