package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.weather.*
import java.util.Locale

@Composable
internal fun WeatherObservationAnalyticsPanel(rows: List<WeatherObservation>) {
    var kind by remember { mutableStateOf(ObservationScopeKind.PLACE) }
    var selected by remember { mutableStateOf<ObservationScope?>(null) }
    var comparing by remember { mutableStateOf(false) }
    var second by remember { mutableStateOf<ObservationScope?>(null) }
    val groups = remember(rows, kind) { observationGroups(rows, kind) }
    // Keep an explicit selection even if its group disappears after refresh.
    val scope = selected
    val groupUnavailable = scope != null && groups.none { it.scope == scope }
    val other = second?.takeIf { it != scope }
    val comparisonUnavailable = other != null && groups.none { it.scope == other }
    val summary = remember(rows, scope) { summarizeWeatherObservations(rows, scope) }
    val comparison = remember(rows, other) { other?.let { summarizeWeatherObservations(rows, it) } }
    fun number(value: Double) = String.format(Locale.getDefault(), "%.1f", value)
    Card(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Анализ наблюдений", style = MaterialTheme.typography.titleMedium)
            Text("Среднее по записанным измерениям, не по времени. Изменение между первым и последним измерением не является прогнозом.", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(kind == ObservationScopeKind.PLACE, onClick = {
                    kind = ObservationScopeKind.PLACE; selected = null; second = null
                }, label = { Text("Места") })
                FilterChip(kind == ObservationScopeKind.OUTING, onClick = {
                    kind = ObservationScopeKind.OUTING; selected = null; second = null
                }, label = { Text("Выезды") })
            }
            TextButton(onClick = { selected = null; second = null }) { Text("Все наблюдения") }
            var choosing by remember { mutableStateOf(false) }
            TextButton(onClick = { choosing = !choosing }) {
                Text(groups.firstOrNull { it.scope == scope }?.label ?: if (groupUnavailable) "Выбранная группа недоступна" else "Выбрать группу")
            }
            if (choosing) groups.forEach { group ->
                TextButton(onClick = { selected = group.scope; second = null; choosing = false }) {
                    Text("${group.label} (${group.records})")
                }
            }
            if (groupUnavailable) Text("Выбранная группа больше недоступна. Выберите другую группу или все наблюдения.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            Text("Подтверждённых записей: ${summary.recordCount}")
            if (summary.excludedIdentityCount > 0) Text("Исключено некорректных или неоднозначных ID: ${summary.excludedIdentityCount}", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            if (summary.metrics.isEmpty()) Text("Нет измерений для анализа.")
            summary.metrics.forEach { metric ->
                Text("${metric.metric.label} · ${metric.count} изм.", style = MaterialTheme.typography.titleSmall)
                Text("Мин. ${number(metric.minimum)} · макс. ${number(metric.maximum)} · среднее ${number(metric.mean)} ${metric.metric.unit}", style = MaterialTheme.typography.bodySmall)
                if (scope != null && metric.latestValue != null) {
                    Text("Последнее измерение: ${number(metric.latestValue)} ${metric.metric.unit}", style = MaterialTheme.typography.bodySmall)
                } else if (scope != null && metric.latestValue == null) {
                    Text("Последнее значение неоднозначно", style = MaterialTheme.typography.bodySmall)
                }
                metric.endpointDifference?.let { Text("Изменение между крайними записями: ${number(it)} ${metric.metric.unit}", style = MaterialTheme.typography.bodySmall) }
            }
            if (scope != null && !groupUnavailable && (groups.any { it.scope != scope } || comparing)) {
                TextButton(onClick = { comparing = !comparing; second = null }) { Text(if (comparing) "Закрыть сравнение" else "Сравнить с другой группой") }
                if (comparing) {
                    groups.filter { it.scope != scope }.forEach { group ->
                        TextButton(onClick = { second = group.scope }) { Text(group.label) }
                    }
                    if (comparisonUnavailable) Text("Группа сравнения недоступна", color = MaterialTheme.colorScheme.error)
                    comparison?.takeUnless { comparisonUnavailable }?.let { report ->
                        Text("Сравнение средних записанных значений", style = MaterialTheme.typography.titleSmall)
                        if (report.excludedIdentityCount > 0) Text("В группе сравнения исключено ID: ${report.excludedIdentityCount}", style = MaterialTheme.typography.bodySmall)
                        if (summary.metrics.none { metric -> report.metrics.any { it.metric == metric.metric } })
                            Text("Нет общих измеряемых показателей для сравнения.", style = MaterialTheme.typography.bodySmall)
                        summary.metrics.forEach { metric ->
                            report.metrics.firstOrNull { it.metric == metric.metric }?.let { otherMetric ->
                                Text("${metric.metric.label}: ${number(metric.mean)} (${metric.count} изм.) / ${number(otherMetric.mean)} (${otherMetric.count} изм.) ${metric.metric.unit}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
