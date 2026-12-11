package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.knowledge.*

@Composable
internal fun KnowledgeReadingQueueDialog(entries: List<KnowledgeEntry>, region: KnowledgeRegion?,
    personalUnavailable: Boolean, onDismiss: () -> Unit, onOpen: (KnowledgeEntry) -> Unit) {
    var regionalOnly by remember(region) { mutableStateOf(region != null) }
    val queue = remember(entries, region, regionalOnly) {
        knowledgeReadingQueue(entries, if (regionalOnly) region else null)
    }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Личный список к чтению") }, text = {
        Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (personalUnavailable) Text("Личные данные недоступны.", color = MaterialTheme.colorScheme.error)
            else {
                Text("Только избранные и сохранённые материалы с локальным содержимым. Просмотр не означает изучение.", style = MaterialTheme.typography.bodySmall)
                if (region != null) FilterChip(regionalOnly, onClick = { regionalOnly = !regionalOnly }, label = { Text(region.label) })
                if (queue.excludedCount > 0) Text("Исключено недоступных, неоднозначных или устаревших материалов: ${queue.excludedCount}", style = MaterialTheme.typography.bodySmall)
                listOf("Ещё не открывали (${queue.unopened.size} из ${queue.unopenedTotal})" to queue.unopened, "Повторить просмотр (${queue.revisit.size} из ${queue.revisitTotal})" to queue.revisit).forEach { (label, rows) ->
                    Text(label, style = MaterialTheme.typography.titleSmall)
                    if (rows.isEmpty()) Text("Нет материалов.", style = MaterialTheme.typography.bodySmall)
                    rows.forEach { entry ->
                        TextButton(onClick = { onOpen(entry) }, modifier = Modifier.fillMaxWidth()) {
                            Column {
                                Text(entry.article.title)
                                Text(entry.article.sourceStatus.label, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                Text("Показано до 30 материалов в каждой группе. Статус источника сохраняется; справочник не подтверждает безопасность действий.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }, confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } })
}
