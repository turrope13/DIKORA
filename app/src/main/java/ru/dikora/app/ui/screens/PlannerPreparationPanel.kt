package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.dikora.app.ui.theme.DikoraTokens

/** The same preparation presentation in the plan list and details. Unknown is never a percentage. */
@Composable
internal fun PlannerPreparationPanel(progress: PlannerPreparationProgress?) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), shape = DikoraTokens.controlRadius,
        color = colors.surfaceVariant) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("Подготовка к выезду", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            val percent = progress?.percent
            when {
                progress == null -> Text("Данные подготовки недоступны", style = MaterialTheme.typography.bodySmall)
                progress.invalidChecklistCount > 0 -> Text("Некорректные пункты: ${progress.invalidChecklistCount}. Оценка недоступна.", color = colors.error)
                progress.unresolvedKitCount > 0 -> Text("Не удалось подтвердить комплекты: ${progress.unresolvedKitCount}. Оценка недоступна.", color = colors.error)
                percent == null -> Text("Нет пунктов для оценки", style = MaterialTheme.typography.bodySmall)
                else -> {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("$percent%", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = colors.primary)
                        Text(if (progress.hasIncomplete) "Есть открытые пункты" else "Все учтённые пункты выполнены",
                            modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.End,
                            color = colors.onSurfaceVariant)
                    }
                    LinearProgressIndicator(progress = { progress.fraction }, modifier = Modifier.fillMaxWidth())
                }
            }
            if (progress != null) {
                val metrics = listOf(
                    "Задачи" to "${progress.completedTasks}/${progress.totalTasks}",
                    "Обязательные вещи" to "${progress.completedRequiredItems}/${progress.totalRequiredItems}",
                    "Упаковано" to "${progress.packedGear}/${progress.selectedGear}",
                    "Проверено" to "${progress.checkedGear}/${progress.selectedGear}"
                )
                androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val columns = ru.dikora.app.ui.theme.dikoraGridColumns(maxWidth.value, androidx.compose.ui.platform.LocalDensity.current.fontScale, 2)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        metrics.chunked(columns).forEach { group ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                group.forEach { (label, value) ->
                                    Column(Modifier.weight(1f)) {
                                        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
                if (progress.missingGearCount > 0) Text("Недоступные предметы: ${progress.missingGearCount}", color = colors.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
