package ru.dikora.app.ui.screens

import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.DikoraModuleHeader
import ru.dikora.app.ui.theme.DikoraSearchField
import ru.dikora.app.ui.theme.DikoraInputField
import ru.dikora.app.ui.theme.DikoraLoadingState
import ru.dikora.app.ui.theme.DikoraErrorState

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Water
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.knowledge.KnowledgeArticle
import ru.dikora.app.data.knowledge.KnowledgeCategory
import ru.dikora.app.data.knowledge.KnowledgeEntry
import ru.dikora.app.data.knowledge.KnowledgeLoadResult
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.knowledge.KnowledgePersonalRecord
import ru.dikora.app.data.export.knowledgePersonalExportRecord
import ru.dikora.app.ui.components.LocalExportButton
import ru.dikora.app.data.knowledge.recentKnowledge
import ru.dikora.app.data.knowledge.searchKnowledge
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun KnowledgeScreen(repository: KnowledgeRepository, onBack: () -> Unit) {
    var entries by remember(repository) { mutableStateOf<List<KnowledgeEntry>?>(null) }
    var catalogRevision by remember(repository) { mutableStateOf(0) }
    var personalWarning by remember(repository) { mutableStateOf<String?>(null) }
    var rawPersonalRecords by remember(repository) { mutableStateOf<List<KnowledgePersonalRecord>>(emptyList()) }
    var catalogWarning by remember(repository) { mutableStateOf<String?>(null) }
    var loadError by remember(repository) { mutableStateOf<String?>(null) }
    var selectedArticleId by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<KnowledgeCategory?>(null) }
    var favoritesOnly by remember { mutableStateOf(false) }
    var offlineOnly by remember { mutableStateOf(false) }
    var recentOnly by remember { mutableStateOf(false) }
    var mutationInProgress by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    suspend fun refresh() {
        when (val result = withContext(Dispatchers.IO) { repository.load() }) {
            is KnowledgeLoadResult.Success -> {
                entries = result.entries
                catalogRevision = result.catalogRevision
                personalWarning = result.personalWarning
                val rawPersonal = withContext(Dispatchers.IO) { repository.loadPersonalRecords() }
                rawPersonalRecords = rawPersonal.getOrElse { error ->
                    personalWarning = error.message ?: "Не удалось прочитать личные записи."
                    emptyList()
                }
                catalogWarning = result.catalogWarning
                loadError = null
            }
            is KnowledgeLoadResult.Failure -> loadError = result.message
        }
    }
    fun reload() { scope.launch { runCatching { refresh() }.onFailure { loadError = it.message ?: "Не удалось обновить библиотеку." } } }
    fun mutate(action: () -> Unit, onSuccess: (() -> Unit)? = null) {
        if (mutationInProgress) return
        mutationInProgress = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) { action() }
                refresh()
                onSuccess?.invoke()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                snackbar.showSnackbar(error.message ?: "Не удалось сохранить личные данные.")
            } finally {
                mutationInProgress = false
            }
        }
    }

    LaunchedEffect(repository) {
        runCatching { refresh() }.onFailure { loadError = it.message ?: "Не удалось открыть библиотеку." }
    }
    BackHandler(enabled = selectedArticleId != null) { selectedArticleId = null }

    val allEntries = entries.orEmpty()
    val filteredEntries = searchKnowledge(allEntries, query, selectedCategory, favoritesOnly, offlineOnly)
    val visibleEntries = if (recentOnly) recentKnowledge(filteredEntries, 30) else filteredEntries
    val selectedEntry = allEntries.firstOrNull { it.article.id == selectedArticleId }

    Column(Modifier.fillMaxSize()) {
        DikoraModuleHeader(
            title = if (selectedEntry == null) "DIKORA KNOWLEDGE" else selectedEntry.article.category.label,
            subtitle = if (selectedEntry == null) "Локальная библиотека природы" else "Справочная карточка · офлайн",
            icon = categoryIcon(selectedEntry?.article?.category ?: KnowledgeCategory.GUIDES),
            onBack = { if (selectedArticleId != null) selectedArticleId = null else onBack() }
        )
        if (selectedEntry == null) {
            DikoraSearchField(
                value = query,
                onValueChange = { query = it },
                label = "Поиск по названию и содержанию",
                modifier = Modifier.padding(horizontal = DikoraTokens.pageGutter, vertical = 5.dp)
            )
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutterCompact), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = selectedCategory == null, onClick = { selectedCategory = null }, label = { Text("Все разделы") })
                KnowledgeCategory.entries.forEach { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = if (selectedCategory == category) null else category; recentOnly = false },
                        label = { Text(category.label) },
                        leadingIcon = { Icon(categoryIcon(category), null, Modifier.size(16.dp)) }
                    )
                }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutterCompact), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = !favoritesOnly, onClick = { favoritesOnly = false }, label = { Text("Все материалы") })
                FilterChip(selected = favoritesOnly, onClick = { favoritesOnly = !favoritesOnly; recentOnly = false }, label = { Text("Избранное") })
                FilterChip(selected = offlineOnly, onClick = { offlineOnly = !offlineOnly; recentOnly = false }, label = { Text("Сохранено офлайн") })
                FilterChip(selected = recentOnly, onClick = { recentOnly = !recentOnly; favoritesOnly = false; offlineOnly = false; selectedCategory = null }, label = { Text("Недавно просмотренные") })
            }
        }
        if (selectedEntry != null) {
            KnowledgeReader(
                entry = selectedEntry,
                personalWarning = personalWarning,
                busy = mutationInProgress,
                onFavorite = { favorite -> mutate({ repository.setFavorite(selectedEntry.article.id, favorite).getOrThrow() }) },
                onOffline = { saved -> mutate({ repository.setSavedOffline(selectedEntry.article.id, saved).getOrThrow() }) },
                onSaveNote = { note -> mutate({ repository.saveNote(selectedEntry.article.id, note).getOrThrow() }) }
            )
        } else when {
            entries == null -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (loadError == null) DikoraLoadingState("Открываем библиотеку")
                else DikoraErrorState(loadError.orEmpty(), onRetry = ::reload, modifier = Modifier.padding(DikoraTokens.pageGutter))
            }
            else -> Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
                Text("${visibleEntries.size} материалов · каталог v$catalogRevision", modifier = Modifier.padding(vertical = 9.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                loadError?.let { Text("$it Показаны последние доступные материалы.", modifier = Modifier.padding(bottom = 8.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                catalogWarning?.let { Text("Локальная копия каталога повреждена; показан встроенный каталог, исходные данные не изменены.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 8.dp)) }
                personalWarning?.let { Text("Личные заметки и избранное не прочитаны: $it. Статьи доступны только для чтения; исходные данные не изменены.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 8.dp)) }
                if (visibleEntries.isEmpty()) KnowledgeEmptyState(if (favoritesOnly) "Избранное пока пусто" else "Материалы не найдены")
                visibleEntries.forEach { entry ->
                    KnowledgeArticleCard(
                        entry = entry,
                        repository = repository,
                        personalWritable = personalWarning == null,
                        onOpen = {
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) { repository.openArticle(entry.article.id).getOrThrow() }
                                    refresh()
                                    selectedArticleId = entry.article.id
                                } catch (error: Exception) {
                                    snackbar.showSnackbar(error.message ?: "Не удалось открыть материал.")
                                }
                            }
                        },
                        onFavorite = { favorite -> mutate({ repository.setFavorite(entry.article.id, favorite).getOrThrow() }) }
                    )
                    Spacer(Modifier.height(9.dp))
                }
                val currentArticleIds = allEntries.mapTo(mutableSetOf()) { it.article.id }
                val retiredRecords = rawPersonalRecords.filterNot { it.articleId in currentArticleIds }
                if (retiredRecords.isNotEmpty()) {
                    Text("ЛИЧНЫЕ ЗАПИСИ БЕЗ СТАТЬИ В ТЕКУЩЕМ КАТАЛОГЕ", modifier = Modifier.padding(top = 12.dp, bottom = 7.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    retiredRecords.forEach { record ->
                        Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(Modifier.fillMaxWidth().padding(13.dp)) {
                                Text("ID статьи: ${record.articleId}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text("${if (record.isFavorite) "В избранном" else "Не в избранном"} · ${if (record.isSavedOffline) "сохранено офлайн" else "не сохранено офлайн"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (record.note.isNotBlank()) Text(record.note, modifier = Modifier.padding(top = 5.dp), style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                LocalExportButton(
                                    request = ru.dikora.app.data.export.LocalExportRequest("KNOWLEDGE", "PERSONAL_RECORD", record.articleId, "KNOWLEDGE-${record.articleId}", requiresStoredPersonalRow = true)
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}

@Composable
private fun KnowledgeArticleCard(
    entry: KnowledgeEntry,
    repository: KnowledgeRepository,
    personalWritable: Boolean,
    onOpen: () -> Unit,
    onFavorite: (Boolean) -> Unit
) {
    Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column {
            Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 5.dp, top = 12.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    onClick = onOpen,
                    shape = DikoraTokens.controlRadius,
                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)
                ) {
                    Icon(categoryIcon(entry.article.category), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(10.dp).size(22.dp))
                }
                Column(Modifier.weight(1f).clickable(onClick = onOpen).padding(horizontal = 11.dp)) {
                    Text(entry.article.category.label.uppercase(Locale("ru")), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(entry.article.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(entry.article.summary, modifier = Modifier.padding(top = 3.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    if (entry.article.isArchived) Text("Архивная версия", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
                TextButton(enabled = personalWritable, onClick = { onFavorite(!entry.personal.isFavorite) }) {
                    Text(if (entry.personal.isFavorite) "★" else "☆", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
            LocalExportButton(
                request = ru.dikora.app.data.export.LocalExportRequest("KNOWLEDGE", "PERSONAL_RECORD", entry.article.id, "KNOWLEDGE-${entry.article.id}")
            )
        }
    }
}

@Composable
private fun KnowledgeReader(
    entry: KnowledgeEntry,
    personalWarning: String?,
    busy: Boolean,
    onFavorite: (Boolean) -> Unit,
    onOffline: (Boolean) -> Unit,
    onSaveNote: (String) -> Unit
) {
    var note by remember(entry.article.id) { mutableStateOf(entry.personal.note) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
        entry.article.imageAssetPath?.let { KnowledgeAssetImage(it, Modifier.fillMaxWidth().heightIn(min = 150.dp, max = 240.dp)) }
        Text(entry.article.title, modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(entry.article.summary, modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(if (entry.article.isOfflineAvailable) "Полный материал включён в приложение и доступен офлайн." else "Для полного материала может потребоваться сеть.", modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        if (entry.article.isArchived) Text("Это архивная версия каталога. Проверь актуальные сведения по указанному источнику.", modifier = Modifier.padding(top = 10.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.padding(top = 10.dp)) {
            TextButton(enabled = !busy && personalWarning == null, onClick = { onFavorite(!entry.personal.isFavorite) }) { Text(if (entry.personal.isFavorite) "★ В избранном" else "☆ В избранное") }
            TextButton(enabled = !busy && personalWarning == null, onClick = { onOffline(!entry.personal.isSavedOffline) }) { Text(if (entry.personal.isSavedOffline) "В офлайн-коллекции" else "В офлайн-коллекцию") }
        }
        entry.article.body.split("\n\n").filter(String::isNotBlank).forEach { paragraph ->
            Text(paragraph, modifier = Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodyLarge, lineHeight = 26.sp)
        }
        if (entry.article.regionalNotes.isNotBlank()) KnowledgeInfoBlock("Региональные особенности", entry.article.regionalNotes)
        if (entry.article.seasonalNotes.isNotBlank()) KnowledgeInfoBlock("Сезонные особенности", entry.article.seasonalNotes)
        Card(modifier = Modifier.fillMaxWidth().padding(top = 16.dp), shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(15.dp)) {
                Text("ИСТОЧНИК И АКТУАЛЬНОСТЬ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Text(entry.article.sourceTitle, modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium)
                entry.article.sourceUrl?.let { Text(it, modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Text("Статус: ${entry.article.sourceStatus.label}", modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                Text(entry.article.verifiedAt?.let { "Проверено: ${formatKnowledgeDate(it)}" } ?: "Дата проверки не указана", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text("ЛИЧНАЯ ЗАМЕТКА", modifier = Modifier.padding(top = 16.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        DikoraInputField(
            value = note,
            onValueChange = { note = it },
            label = "Твои наблюдения",
            enabled = personalWarning == null,
            modifier = Modifier.padding(top = 6.dp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            minLines = 3,
            maxLines = 8
        )
        Button(onClick = { onSaveNote(note) }, enabled = !busy && personalWarning == null, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), shape = DikoraTokens.controlRadius) { Text("Сохранить заметку") }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun KnowledgeInfoBlock(title: String, body: String) {
    Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(body, modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun KnowledgeEmptyState(title: String) {
    Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.MenuBook, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
            Text(title, modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
    }
}

private fun assignProducedBitmap(scope: MutableState<Bitmap?>, bitmap: Bitmap?) {
    scope.value = bitmap
}

@Composable
private fun KnowledgeAssetImage(path: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(
        initialValue = null,
        key1 = path,
        producer = {
            value = null
            val loadedBitmap = withContext(Dispatchers.IO) {
                runCatching { context.assets.open(path).use { BitmapFactory.decodeStream(it) } }.getOrNull()
            }
            assignProducedBitmap(this, loadedBitmap)
        }
    )
    if (bitmap != null) Image(bitmap!!.asImageBitmap(), contentDescription = null, modifier = modifier, contentScale = ContentScale.Crop)
}

private fun categoryIcon(category: KnowledgeCategory): ImageVector = when (category) {
    KnowledgeCategory.FISH -> Icons.Rounded.Water
    KnowledgeCategory.BIRDS -> Icons.Rounded.Explore
    KnowledgeCategory.MAMMALS -> Icons.Rounded.Terrain
    KnowledgeCategory.PLANTS -> Icons.Rounded.Place
    KnowledgeCategory.TRACKS -> Icons.Rounded.Search
    KnowledgeCategory.GEAR -> Icons.Rounded.Build
    KnowledgeCategory.GUIDES -> Icons.Rounded.MenuBook
    KnowledgeCategory.SEASONAL -> Icons.Rounded.CalendarMonth
    KnowledgeCategory.SAFETY, KnowledgeCategory.REGULATIONS -> Icons.Rounded.Info
}

private fun formatKnowledgeDate(millis: Long): String = SimpleDateFormat("dd.MM.yyyy", Locale("ru")).format(Date(millis))
