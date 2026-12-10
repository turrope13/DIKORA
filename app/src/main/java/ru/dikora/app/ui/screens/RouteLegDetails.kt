package ru.dikora.app.ui.screens

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import ru.dikora.app.data.map.OfflineGeodesy
import ru.dikora.app.data.map.SavedRoute
import ru.dikora.app.data.map.routeLegSummary
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun RouteLegDetails(route: SavedRoute) {
    val summary = remember(route) { routeLegSummary(route) }
    if (summary.legs.isEmpty()) return
    var visible by remember(route.id) { mutableStateOf(0) }
    Text("Участки: ${summary.legs.size} · без координат: ${summary.unknownLegCount}", style = MaterialTheme.typography.bodySmall)
    if (summary.completeMeters == null && summary.knownMeters > 0) {
        Text(String.format(Locale.ROOT, "Известные участки: %.2f км", summary.knownMeters / 1000), style = MaterialTheme.typography.bodySmall)
    }
    TextButton(onClick = { visible = if (visible == 0) 20 else 0 }) {
        Text(if (visible == 0) "Расстояния и азимуты" else "Скрыть участки")
    }
    if (visible > 0) {
        Text("Прямые расстояния и начальный азимут от истинного севера. Не учитываются рельеф, дороги, препятствия и магнитное склонение.", style = MaterialTheme.typography.bodySmall)
        summary.legs.take(visible).forEachIndexed { index, leg ->
            val direct = leg.direct
            val distance = direct?.let { String.format(Locale.ROOT, "%.2f км", it.meters / 1000) } ?: "Расстояние неизвестно"
            val bearing = direct?.bearingDegrees?.let { degrees ->
                "${degrees.roundToInt() % 360}° ${OfflineGeodesy.cardinalDirection(degrees).orEmpty()}"
            } ?: "Азимут неизвестен"
            Text("${index + 1}. ${leg.fromTitle} → ${leg.toTitle}", style = MaterialTheme.typography.labelLarge)
            Text("$distance · $bearing", style = MaterialTheme.typography.bodySmall)
        }
        if (visible < summary.legs.size) TextButton(onClick = { visible += 20 }) { Text("Показать ещё участки") }
    }
}
