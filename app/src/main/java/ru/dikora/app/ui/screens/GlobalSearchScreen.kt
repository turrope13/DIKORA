package ru.dikora.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import ru.dikora.app.data.search.GlobalSearchCoordinator
import ru.dikora.app.data.search.GlobalSearchLoad
import ru.dikora.app.data.search.GlobalSearchModule
import ru.dikora.app.data.search.GlobalSearchResult
import ru.dikora.app.data.search.searchFacetChoices
import ru.dikora.app.data.search.searchVisibleDiagnostics
import ru.dikora.app.data.search.searchResultsLimited
import ru.dikora.app.ui.theme.DikoraClickableCard
import ru.dikora.app.ui.theme.DikoraModuleHeader
import ru.dikora.app.ui.theme.DikoraTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GlobalSearchScreen(
    coordinator: GlobalSearchCoordinator,
    query: String,
    onQueryChange: (String) -> Unit,
    onBack: () -> Unit,
    onOpenResult: (GlobalSearchResult) -> Unit,
    onOpenFieldMode: (GlobalSearchResult) -> Unit
) {
    var loadedQuery by remember(coordinator) { mutableStateOf<String?>(null) }
    var load by remember(coordinator) { mutableStateOf<GlobalSearchLoad?>(null) }
    var loading by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var lastAttemptedRetry by remember { mutableIntStateOf(0) }
    val filters = rememberGlobalSearchFilters()
    var moduleFilter by filters.module
    var favoritesOnly by filters.favorites
    var recentOnly by filters.recent
    var period by filters.period
    var categoryFilter by filters.category
    var statusFilter by filters.status
    var photosOnly by filters.photos
    var linkedOnly by filters.linked
    val resultsListState = rememberLazyListState()

    LaunchedEffect(coordinator, query, retry) {
        val normalized = query.trim()
        if (normalized.isBlank()) {
            loadedQuery = ""
            load = GlobalSearchLoad(emptyList(), emptyMap(), emptyMap(), emptySet())
            loading = false
            return@LaunchedEffect
        }
        loading = true
        loadedQuery = null
        val forceRefresh = retry != lastAttemptedRetry
        lastAttemptedRetry = retry
        delay(250)
        try {
            val result = coordinator.search(normalized, forceRefresh)
            currentCoroutineContext().ensureActive()
            load = result
            loadedQuery = normalized
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            currentCoroutineContext().ensureActive()
            load = GlobalSearchLoad(emptyList(), mapOf(GlobalSearchModule.ALL to (error.message ?: "Поиск временно недоступен.")), emptyMap(), emptySet())
            loadedQuery = normalized
        } finally {
            loading = false
        }
    }

    val currentLoad = load.takeIf { loadedQuery == query.trim() }
    val moduleResults = remember(currentLoad, moduleFilter) {
        currentLoad?.results.orEmpty().filter { moduleFilter == GlobalSearchModule.ALL || it.module == moduleFilter }
    }
    val now = System.currentTimeMillis()
    val yearStart = if (period == SearchPeriod.CURRENT_YEAR) currentYearStartMillis() else Long.MIN_VALUE
    val filteredResults = moduleResults.filter { result ->
        (!favoritesOnly || result.isFavorite == true) &&
            (moduleFilter != GlobalSearchModule.COMMUNITY || !photosOnly || result.hasPhotos == true) &&
            (moduleFilter != GlobalSearchModule.COMMUNITY || !linkedOnly || result.hasLinks == true) &&
            (!recentOnly || result.timestamp?.let { it in (now - RECENT_WINDOW_MILLIS)..now } == true) &&
            when (period) {
                SearchPeriod.ANY -> true
                SearchPeriod.LAST_30_DAYS -> result.timestamp?.let { it in (now - THIRTY_DAYS_MILLIS)..now } == true
                SearchPeriod.CURRENT_YEAR -> result.timestamp?.let { it in yearStart..now } == true
            } &&
            (categoryFilter == null || result.category == categoryFilter) &&
            (statusFilter == null || result.status == statusFilter)
    }
    val dynamicCategories = searchFacetChoices(moduleResults.mapNotNull(GlobalSearchResult::category), categoryFilter, MAX_TYPE_CHIPS)
    val dynamicStatuses = searchFacetChoices(moduleResults.mapNotNull(GlobalSearchResult::status), statusFilter, MAX_TYPE_CHIPS)
    val hasFilters = moduleFilter != GlobalSearchModule.ALL || favoritesOnly || recentOnly ||
        period != SearchPeriod.ANY || categoryFilter != null || statusFilter != null || photosOnly || linkedOnly
    val resultsLimited = searchResultsLimited(currentLoad?.limitedModules.orEmpty(), moduleFilter)
    val orderedGroups = remember(filteredResults) {
        filteredResults.groupBy(GlobalSearchResult::module).entries.sortedWith(
        compareBy<Map.Entry<GlobalSearchModule, List<GlobalSearchResult>>> { it.value.minOfOrNull(GlobalSearchResult::relevance) ?: Int.MAX_VALUE }
            .thenByDescending { entry -> entry.value.maxOfOrNull { it.timestamp ?: Long.MIN_VALUE } ?: Long.MIN_VALUE }
        )
    }
    val visibleErrors = searchVisibleDiagnostics(currentLoad?.errors.orEmpty(), moduleFilter)
    val visibleWarnings = searchVisibleDiagnostics(currentLoad?.warnings.orEmpty(), moduleFilter)
    val failedModuleCount = currentLoad?.errors?.keys?.count { it != GlobalSearchModule.ALL } ?: 0
    val anySearchSourceWorked = GlobalSearchModule.ALL !in currentLoad?.errors.orEmpty() && failedModuleCount < SEARCHABLE_MODULE_COUNT

    Column(Modifier.fillMaxSize()) {
        DikoraModuleHeader("Глобальный поиск", "Локальный поиск по данным DALVETER", Icons.Rounded.Search, onBack)
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutter, vertical = 6.dp),
            label = { Text("Что найти?") },
            placeholder = { Text("Выезды, места, планы, материалы…") },
            singleLine = true,
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (query.isNotEmpty()) IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Очистить запрос")
                    }
                    IconButton(onClick = { retry++ }, enabled = query.isNotBlank() && !loading) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Повторить поиск")
                    }
                }
            }
        )
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutterCompact), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GlobalSearchModule.entries.forEach { module ->
                FilterChip(selected = moduleFilter == module, onClick = {
                    if (moduleFilter != module) {
                        moduleFilter = module
                        categoryFilter = null
                        statusFilter = null
                        photosOnly = false
                        linkedOnly = false
                    }
                }, label = { Text(module.label) })
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutterCompact), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = favoritesOnly, onClick = { favoritesOnly = !favoritesOnly }, label = { Text("Избранное") }, leadingIcon = { Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(16.dp)) })
            FilterChip(selected = recentOnly, onClick = { recentOnly = !recentOnly }, label = { Text("Недавние · 7 дней") }, leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp)) })
            SearchPeriod.entries.forEach { option ->
                FilterChip(selected = period == option, onClick = { period = option }, label = { Text(option.label) })
            }
        }
        if (dynamicCategories.size > 1 || categoryFilter != null || moduleFilter == GlobalSearchModule.COMMUNITY) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutterCompact), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Тип:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FilterChip(selected = categoryFilter == null, onClick = { categoryFilter = null }, label = { Text("Любой") })
                dynamicCategories.forEach { category ->
                    FilterChip(selected = categoryFilter == category, onClick = { categoryFilter = if (categoryFilter == category) null else category }, label = { Text(category, maxLines = 1, overflow = TextOverflow.Ellipsis) })
                }
            }
        }
        if (dynamicStatuses.size > 1 || statusFilter != null || moduleFilter == GlobalSearchModule.COMMUNITY) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutterCompact), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Статус:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FilterChip(selected = statusFilter == null, onClick = { statusFilter = null }, label = { Text("Любой") })
                dynamicStatuses.forEach { status ->
                    FilterChip(selected = statusFilter == status, onClick = { statusFilter = if (statusFilter == status) null else status }, label = { Text(status, maxLines = 1, overflow = TextOverflow.Ellipsis) })
                }
            }
        }
        if (moduleFilter == GlobalSearchModule.COMMUNITY) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutterCompact), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = photosOnly, onClick = { photosOnly = !photosOnly }, label = { Text("Есть фото") })
                FilterChip(selected = linkedOnly, onClick = { linkedOnly = !linkedOnly }, label = { Text("Есть сохранённые связи") })
            }
        }

        if (hasFilters) {
            TextButton(onClick = {
                moduleFilter = GlobalSearchModule.ALL
                favoritesOnly = false
                recentOnly = false
                period = SearchPeriod.ANY
                categoryFilter = null
                statusFilter = null
                photosOnly = false
                linkedOnly = false
            }, modifier = Modifier.padding(horizontal = DikoraTokens.pageGutter)) { Text("Сбросить фильтры") }
        }

        when {
            query.isBlank() -> SearchMessage("Введите запрос", "Поиск выполняется только по сохранённым данным на этом устройстве.")
            loading && currentLoad == null -> SearchMessage("Ищем…", "Проверяем подключённые локальные модули.")
            currentLoad == null -> SearchMessage("Ищем…", "Подготавливаем результаты нового запроса.")
            else -> {
                if (visibleErrors.isNotEmpty() || visibleWarnings.isNotEmpty()) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutter, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        visibleErrors.forEach { (module, message) ->
                            Text("${module.label}: $message", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        visibleWarnings.forEach { (module, message) ->
                            Text("${module.label}: $message", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { retry++ }, enabled = !loading) { Text("Повторить поиск") }
                    }
                }
                when {
                    filteredResults.isNotEmpty() -> LazyColumn(
                        state = resultsListState,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = DikoraTokens.pageGutter, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)
                    ) {
                        if (resultsLimited) {
                            item(key = "result-limit-note") {
                                Text("Показаны первые 40 совпадений на модуль; уточните запрос, чтобы сузить выдачу.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        orderedGroups.forEach { (module, records) ->
                            item(key = "heading-${module.name}") {
                                Text("${module.label} · ${records.size}${if (module in currentLoad.limitedModules) "+" else ""}", modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            }
                            items(records, key = GlobalSearchResult::resultKey) { result ->
                                GlobalSearchResultCard(result, onOpen = { onOpenResult(result) }, onFieldMode = { onOpenFieldMode(result) })
                            }
                        }
                    }
                    currentLoad.errors.isNotEmpty() && !anySearchSourceWorked -> SearchMessage("Источники недоступны", "Не удалось прочитать локальные данные. Проверьте сообщения выше и повторите поиск.")
                    visibleErrors.isNotEmpty() && filteredResults.isEmpty() -> SearchMessage("Модуль недоступен", "Не удалось прочитать выбранный модуль. Повторите поиск.")
                    resultsLimited -> SearchMessage("Нет совпадений среди показанных результатов", "Выдача ограничена первыми 40 совпадениями на модуль. Уточните запрос или сбросьте фильтры: другие записи могут существовать.")
                    else -> SearchMessage("Совпадений нет", "Попробуйте изменить запрос или фильтры. Совпадения ищутся буквально, без приблизительных догадок.")
                }
            }
        }
    }
}

@Composable
private fun GlobalSearchResultCard(result: GlobalSearchResult, onOpen: () -> Unit, onFieldMode: () -> Unit) {
    DikoraClickableCard(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(iconFor(result.module), contentDescription = result.module.label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp))
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Text(result.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(result.module.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                result.isFavorite?.takeIf { it }?.let { Icon(Icons.Rounded.Star, contentDescription = "Избранное", tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp)) }
            }
            if (result.description.isNotBlank()) Text(result.description, modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(Modifier.fillMaxWidth().padding(top = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                result.category?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                result.status?.let { status ->
                    Text(if (result.category == null) status else " · $status", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.weight(1f))
                result.timestamp?.let { Text(formatSearchDate(it), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            if (result.fieldModePlanId != null || result.fieldModeOutingId != null || result.fieldModePlaceId != null) {
                TextButton(onClick = onFieldMode, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Explore, contentDescription = null)
                    Text("  Открыть в FIELD MODE")
                }
            }
        }
    }
}

@Composable
private fun SearchMessage(title: String, detail: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutter, vertical = 26.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun iconFor(module: GlobalSearchModule): ImageVector = when (module) {
    GlobalSearchModule.JOURNAL -> Icons.AutoMirrored.Rounded.MenuBook
    GlobalSearchModule.MAP -> Icons.Rounded.Place
    GlobalSearchModule.GEAR -> Icons.Rounded.Build
    GlobalSearchModule.PLANNER -> Icons.Rounded.CalendarMonth
    GlobalSearchModule.KNOWLEDGE -> Icons.AutoMirrored.Rounded.MenuBook
    GlobalSearchModule.WEATHER -> Icons.Rounded.Cloud
    GlobalSearchModule.SAFETY -> Icons.Rounded.Security
    GlobalSearchModule.COMMUNITY -> Icons.Rounded.Person
    GlobalSearchModule.ALL -> Icons.Rounded.Search
}

private fun currentYearStartMillis(): Long = java.time.LocalDate.now().withDayOfYear(1)
    .atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
private fun formatSearchDate(value: Long): String = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(value))

private const val SEARCHABLE_MODULE_COUNT = 8
private const val MAX_TYPE_CHIPS = 8
private const val RECENT_WINDOW_MILLIS = 7L * 24 * 60 * 60 * 1000
private const val THIRTY_DAYS_MILLIS = 30L * 24 * 60 * 60 * 1000
