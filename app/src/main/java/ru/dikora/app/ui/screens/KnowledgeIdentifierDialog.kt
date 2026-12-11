package ru.dikora.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.text.font.FontWeight
import ru.dikora.app.ui.theme.DikoraTokens
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import ru.dikora.app.data.knowledge.*

@Composable
internal fun KnowledgeIdentifierDialog(
    entries: List<KnowledgeEntry>,
    region: KnowledgeRegion?,
    onDismiss: () -> Unit,
    onOpenArticle: (KnowledgeEntry) -> Unit
) {
    var observations by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<KnowledgeCategory?>(null) }
    var submitted by rememberSaveable { mutableStateOf("") }
    val candidates by produceState<List<KnowledgeCandidate>?>(null, entries, submitted, category, region) {
        value = null
        value = withContext(Dispatchers.Default) {
            val searchContext = currentCoroutineContext()
            identifyKnowledgeCandidates(entries, submitted, category, region) { searchContext.ensureActive() }
        }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.ArrowBack, contentDescription = "Назад") }
                    Text("Определитель", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { observations = ""; submitted = ""; category = null }) { Text("Сбросить") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = {}, enabled = false, modifier = Modifier.weight(1f)) { Icon(Icons.Rounded.PhotoCamera, null); Spacer(Modifier.width(4.dp)); Text("По фото") }
                    Button(onClick = {}, modifier = Modifier.weight(1f), enabled = false,
                        colors = ButtonDefaults.buttonColors(disabledContainerColor = MaterialTheme.colorScheme.primary, disabledContentColor = MaterialTheme.colorScheme.onPrimary)) { Text("По признакам") }
                }
                Text("Распознавание по фото пока недоступно.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Surface(shape = DikoraTokens.cardRadius, color = MaterialTheme.colorScheme.errorContainer) {
                    Text("Поиск показывает совпадения в тексте, а не подтверждённое определение вида. Не используйте его для решения о съедобности или безопасности.", modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                }
                Text("Фильтры поиска", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Введите до 12 разных признаков через запятую, точку с запятой или новую строку.", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = observations, onValueChange = { observations = it.take(240) },
                    label = { Text("Размер, форма, цвет, сезон, среда") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = DikoraTokens.controlRadius,
                    minLines = 2,
                    maxLines = 3
                )
                Text(region?.let { "Приоритет записей: ${it.label}" } ?: "По всей России", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = category == null, onClick = { category = null }, label = { Text("Все группы") })
                    KnowledgeCategory.entries.filter { it.materialType() == KnowledgeMaterialType.SPECIES_PROFILE }.forEach { group ->
                        FilterChip(selected = category == group, onClick = { category = group }, label = { Text(group.label) })
                    }
                }
                Button(onClick = { submitted = observations.trim() }, enabled = observations.isNotBlank(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = DikoraTokens.controlRadius) {
                    Icon(Icons.Rounded.Search, null); Spacer(Modifier.width(8.dp)); Text("Найти виды")
                }
                }
                val results = candidates
                when {
                    submitted.isBlank() -> item { Text("Добавьте наблюдаемые признаки и нажмите «Найти виды».") }
                    submitted != observations.trim() -> item { Text("Признаки изменены. Повторите поиск.") }
                    results == null -> item { CircularProgressIndicator(Modifier.size(24.dp)) }
                    results.isEmpty() -> item { Text("Совпадений в каталоге не найдено.") }
                    else -> {
                        item { Text("Результаты (${results.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                        items(results, key = { it.entry.article.id }) { candidate ->
                            Card(onClick = { onOpenArticle(candidate.entry) }, modifier = Modifier.fillMaxWidth(),
                                shape = DikoraTokens.cardRadius,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                                Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    candidate.entry.article.imageAssetPath?.takeIf { it.isNotBlank() }?.let { path ->
                                        KnowledgeAssetImage(candidate.entry.article.id, path, Modifier.size(64.dp))
                                    }
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(candidate.entry.article.title, style = MaterialTheme.typography.titleMedium)
                                    candidate.entry.article.scientificName?.takeIf { it.isNotBlank() }?.let { name ->
                                        Text(name, style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text(candidate.entry.article.sourceStatus.label, style = MaterialTheme.typography.labelSmall)
                                    Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                                        Text("Найдено признаков: ${candidate.matchedTraits.size}", Modifier.padding(6.dp), style = MaterialTheme.typography.labelSmall)
                                    }
                                    Text("Совпадения в тексте: ${candidate.matchedTraits.joinToString()}", style = MaterialTheme.typography.bodySmall)
                                    if (candidate.unconfirmedTraits.isNotEmpty()) {
                                        Text("В описании не найдено: ${candidate.unconfirmedTraits.joinToString()}")
                                    }
                                    if (region != null) {
                                        Text(if (candidate.regionRecorded) "Регион указан в каталоге" else "Для региона сведений в карточке нет")
                                    }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
