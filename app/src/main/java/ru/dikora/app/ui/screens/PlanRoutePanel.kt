package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Place
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import ru.dikora.app.ui.theme.DikoraTokens
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.map.RouteStore
import ru.dikora.app.data.map.SavedRoute
import java.util.Locale

@Composable
fun PlanRoutePanel(planId: String, editable: Boolean = false) {
    val context = LocalContext.current
    val store = remember(context) { RouteStore(context) }
    val scope = rememberCoroutineScope()
    var routes by remember(planId) { mutableStateOf<List<SavedRoute>?>(null) }
    var linkedId by remember(planId) { mutableStateOf<String?>(null) }
    var error by remember(planId) { mutableStateOf<String?>(null) }
    var busy by remember(planId) { mutableStateOf(false) }
    var choosing by remember(planId) { mutableStateOf(false) }
    LaunchedEffect(store, planId) {
        try {
            val result = withContext(Dispatchers.IO) { store.loadForPlan(planId).getOrThrow() }
            routes = result.routes
            linkedId = result.linkedRouteId
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { error = e.message ?: "Ошибка чтения маршрутов" }
    }
    fun select(id: String?) {
        if (busy) return
        val expected = linkedId
        busy = true
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) { store.changePlanLink(planId, expected, id).getOrThrow() }
                routes = result.routes
                linkedId = result.linkedRouteId; choosing = false; error = null
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) {
                val message = e.message ?: "Ошибка сохранения связи"
                val fresh = withContext(Dispatchers.IO) { store.loadForPlan(planId) }.getOrNull()
                routes = fresh?.routes
                linkedId = fresh?.linkedRouteId
                error = message
            }
            finally { busy = false }
        }
    }
    Card(Modifier.fillMaxWidth(), shape = DikoraTokens.cardRadiusLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Place, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Маршрут выезда", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            val route = routes?.singleOrNull { it.id == linkedId }
            when {
                routes == null -> Text(if (error == null) "Загрузка…" else "Маршруты недоступны")
                linkedId == null -> Text("Маршрут не выбран")
                route == null -> Text("Связанный маршрут отсутствует", color = MaterialTheme.colorScheme.error)
                else -> {
                    Text(route.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("${route.stops.size} остановок · " + (route.geometry().completeMeters?.let { String.format(Locale.ROOT,"%.2f км по прямой",it/1000) } ?: "Длина не подтверждена"))
                    RoutePreview(route)
                    RouteLegDetails(route)
                    route.stops.forEachIndexed { index, stop -> Text("${index+1}. ${stop.title}") }
                }
            }
            if (editable && routes != null) {
                OutlinedButton(enabled = !busy, onClick = { choosing = !choosing }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (choosing) "Скрыть маршруты" else if (linkedId == null) "Выбрать маршрут" else "Изменить маршрут")
                }
                if (choosing) {
                    if (routes.orEmpty().isEmpty()) Text("Сохранённых маршрутов пока нет", style = MaterialTheme.typography.bodySmall)
                    routes.orEmpty().forEach { item ->
                        val selected = item.id == linkedId
                        TextButton(enabled = !busy && !selected, onClick = { select(item.id) }, modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(item.title, style = MaterialTheme.typography.titleSmall)
                                    Text("${item.stops.size} остановок" + (if (selected) " · выбран" else ""), style = MaterialTheme.typography.bodySmall)
                                }
                                if (selected) Icon(Icons.Rounded.Check, contentDescription = null)
                            }
                        }
                    }
                }
                if (linkedId != null) TextButton(enabled = !busy, onClick = { select(null) }) { Text("Убрать связь") }
            }
        }
    }
}
