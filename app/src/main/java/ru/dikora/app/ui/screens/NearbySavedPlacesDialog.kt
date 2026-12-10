package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.PlaceCategory
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.map.OfflineGeodesy
import ru.dikora.app.data.map.nearbySavedPlaces
import java.util.Locale

@Composable
internal fun NearbySavedPlacesDialog(origin: PlaceCoordinates, originLabel: String, places: List<PlaceEntry>,
    onDismiss: () -> Unit, onOpen: (PlaceEntry) -> Unit) {
    var radius by remember { mutableStateOf(100.0) }
    var category by remember { mutableStateOf<PlaceCategory?>(null) }
    var favorites by remember { mutableStateOf(false) }
    var categoriesOpen by remember { mutableStateOf(false) }
    val report = remember(origin, places, radius, category, favorites) {
        nearbySavedPlaces(origin, places, category, favorites, radius)
    }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Ближайшие сохранённые места") }, text = {
        Column(Modifier.heightIn(max = 500.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Отсчёт: $originLabel", style = MaterialTheme.typography.titleSmall)
            Text("Расстояние по прямой. Последняя позиция может устареть; расчёт не обновляет GPS и не учитывает дороги или препятствия.", style = MaterialTheme.typography.bodySmall)
            Text("Радиус: ${radius.toInt()} км")
            Slider(value = radius.toFloat(), onValueChange = { radius = it.toDouble() }, valueRange = 1f..500f)
            FilterChip(selected = favorites, onClick = { favorites = !favorites }, label = { Text("Только избранное") })
            TextButton(onClick = { categoriesOpen = !categoriesOpen }) { Text(category?.label ?: "Все категории") }
            if (categoriesOpen) {
                TextButton(onClick = { category = null; categoriesOpen = false }) { Text("Все категории") }
                PlaceCategory.entries.forEach { option ->
                    TextButton(onClick = { category = option; categoriesOpen = false }) { Text(option.label) }
                }
            }
            if (report == null) Text("Некорректная точка отсчёта.")
            else {
                Text("Найдено: ${report.totalMatches}; исключено некорректных или неоднозначных записей: ${report.excluded}")
                if (report.matches.isEmpty()) Text("В выбранном радиусе нет подходящих сохранённых мест.")
                report.matches.forEach { row ->
                    TextButton(onClick = { onOpen(row.place) }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth()) {
                            Text(row.place.name, style = MaterialTheme.typography.titleSmall)
                            val direction = row.leg.bearingDegrees?.let { OfflineGeodesy.cardinalDirection(it) }.orEmpty()
                            Text(String.format(Locale.getDefault(), "%.2f км · %s", row.leg.meters / 1000, direction))
                        }
                    }
                }
                if (report.totalMatches > report.matches.size) Text("Показано 50 ближайших. Уточните фильтр.")
            }
        }
    }, confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } })
}
