package ru.dikora.app.ui.screens

import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.DikoraExpeditionHeader
import ru.dikora.app.ui.theme.DikoraSearchField
import ru.dikora.app.ui.theme.DikoraLoadingState
import ru.dikora.app.ui.theme.DikoraErrorState
import ru.dikora.app.ui.theme.DikoraIllustratedEmptyState
import ru.dikora.app.ui.theme.DikoraSecondaryButton

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.gear.GearCategory
import ru.dikora.app.data.gear.GearCondition
import ru.dikora.app.data.gear.GearDirection
import ru.dikora.app.data.gear.GearFavoriteStore
import ru.dikora.app.data.gear.GearMaintenanceEntry
import ru.dikora.app.data.gear.GearMaintenanceLoadResult
import ru.dikora.app.data.gear.GearMaintenanceStore
import ru.dikora.app.data.gear.GearDraft
import ru.dikora.app.data.gear.GearItem
import ru.dikora.app.data.gear.GearKit
import ru.dikora.app.data.gear.GearKitDraft
import ru.dikora.app.data.gear.GearKitStatus
import ru.dikora.app.ui.theme.StatusBadge
import ru.dikora.app.ui.theme.StatusBadgeTone
import ru.dikora.app.data.gear.GearLoadResult
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.export.gearKitExportRecord
import ru.dikora.app.ui.components.LocalExportButton
import ru.dikora.app.data.gear.GearSnapshot
import ru.dikora.app.data.gear.GearSort
import ru.dikora.app.data.gear.filterGear
import ru.dikora.app.data.gear.analyzeGearInventory
import ru.dikora.app.data.journal.JournalGearListResult
import ru.dikora.app.data.journal.JournalGearRepository
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.PlannerRepository
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun GearScreen(
    repository: GearRepository,
    favoriteStore: GearFavoriteStore,
    maintenanceStore: GearMaintenanceStore,
    plannerRepository: PlannerRepository,
    journalGearRepository: JournalGearRepository,
    onBack: () -> Unit,
    initialItemId: String? = null,
    onInitialItemConsumed: () -> Unit = {},
    initialKitId: String? = null,
    onInitialKitConsumed: () -> Unit = {},
    initialCreateRequest: Int = 0,
    onInitialCreateConsumed: () -> Unit = {},
    onOpenRelatedOuting: (String) -> Unit = {},
    onOpenRelatedPlans: (String) -> Unit = {}
) {
    var snapshot by remember(repository) { mutableStateOf<GearSnapshot?>(null) }
    var favoriteIds by remember(favoriteStore) { mutableStateOf<Set<String>>(emptySet()) }
    var favoriteError by remember(favoriteStore) { mutableStateOf<String?>(null) }
    var maintenanceEntries by remember(maintenanceStore) { mutableStateOf<List<GearMaintenanceEntry>>(emptyList()) }
    var maintenanceError by remember(maintenanceStore) { mutableStateOf<String?>(null) }
    var plannerLoad by remember(plannerRepository) { mutableStateOf<PlannerLoadResult?>(null) }
    var journalGearLoad by remember(journalGearRepository) { mutableStateOf<JournalGearListResult?>(null) }
    var loadError by remember(repository) { mutableStateOf<String?>(null) }
    var loading by remember(repository) { mutableStateOf(true) }
    var photoBytes by remember(repository) { mutableLongStateOf(0L) }
    var showKits by rememberSaveable { mutableStateOf(false) }
    var initialKitQuery by rememberSaveable { mutableStateOf("") }
    var editingItemId by rememberSaveable { mutableStateOf<String?>(null) }
    val editingItem = snapshot?.items?.singleOrNull { it.id == editingItemId }
    var creatingItem by rememberSaveable { mutableStateOf(false) }
    var selectedItemId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedItem = selectedItemId?.let { id -> snapshot?.items?.singleOrNull { it.id == id } }
    var editingKitId by rememberSaveable { mutableStateOf<String?>(null) }
    val editingKit = snapshot?.kits?.singleOrNull { it.id == editingKitId }
    var creatingKit by rememberSaveable { mutableStateOf(false) }
    var deletingKit by remember { mutableStateOf<GearKit?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var direction by rememberSaveable { mutableStateOf<GearDirection?>(null) }
    var category by rememberSaveable { mutableStateOf<GearCategory?>(null) }
    var conditionFilter by rememberSaveable { mutableStateOf<GearCondition?>(null) }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var recentlyAddedOnly by rememberSaveable { mutableStateOf(false) }
    var groupByCategory by rememberSaveable { mutableStateOf(false) }
    var inventoryFiltersOpen by rememberSaveable { mutableStateOf(false) }
    var sort by rememberSaveable { mutableStateOf(GearSort.NAME) }
    var showSortMenu by remember { mutableStateOf(false) }
    var mutationInProgress by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    fun reload() {
        scope.launch {
            loading = true
            try {
                val loaded = withContext(Dispatchers.IO) {
                    Triple(
                        repository.load() to runCatching { repository.photoBytes() }.getOrDefault(0L),
                        runCatching { favoriteStore.load().getOrThrow() },
                        Triple(maintenanceStore.load(), plannerRepository.load(), journalGearRepository.loadAll())
                    )
                }
                photoBytes = loaded.first.second
                loaded.second.onSuccess { favoriteIds = it; favoriteError = null }
                    .onFailure { favoriteError = it.message ?: "Не удалось прочитать избранное." }
                when (val history = loaded.third.first) {
                    is GearMaintenanceLoadResult.Success -> { maintenanceEntries = history.entries; maintenanceError = null }
                    is GearMaintenanceLoadResult.Failure -> maintenanceError = history.message
                }
                plannerLoad = loaded.third.second
                journalGearLoad = loaded.third.third
                when (val result = loaded.first.first) {
                    is GearLoadResult.Success -> {
                        snapshot = result.snapshot
                        loadError = null
                    }
                    is GearLoadResult.Failure -> loadError = result.message
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                loadError = error.message ?: "Не удалось открыть DALVETER GEAR."
            } finally {
                loading = false
            }
        }
    }

    fun runMutation(action: suspend () -> Unit, onSuccess: (() -> Unit)? = null) {
        if (mutationInProgress) return
        mutationInProgress = true
        scope.launch {
            try {
                action()
                reload()
                onSuccess?.invoke()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                snackbar.showSnackbar(error.message ?: "Не удалось сохранить изменения.")
            } finally {
                mutationInProgress = false
            }
        }
    }

    LaunchedEffect(repository) { reload() }
    LaunchedEffect(initialItemId, snapshot) {
        val targetId = initialItemId ?: return@LaunchedEffect
        val loaded = snapshot ?: return@LaunchedEffect
        selectedItemId = loaded.items.singleOrNull { it.id == targetId }?.id
        if (selectedItemId == null) snackbar.showSnackbar("Предмет GEAR не найден. Данные и связи не изменены.")
        onInitialItemConsumed()
    }
    LaunchedEffect(initialKitId, snapshot) {
        val targetId = initialKitId ?: return@LaunchedEffect
        val loaded = snapshot ?: return@LaunchedEffect
        val target = loaded.kits.singleOrNull { it.id == targetId }
        if (target == null) snackbar.showSnackbar("Комплект GEAR не найден. Данные не изменены.")
        else { showKits = true; initialKitQuery = target.name }
        onInitialKitConsumed()
    }
    LaunchedEffect(initialCreateRequest, snapshot, loadError) {
        if (initialCreateRequest > 0 && snapshot != null && loadError == null) {
            showKits = false
            editingItemId = null
            selectedItemId = null
            creatingItem = true
            onInitialCreateConsumed()
        }
    }

    val items = snapshot?.items.orEmpty()
    val kits = snapshot?.kits.orEmpty()
    val availableCategories = GearCategory.entries.filter { selected ->
        direction == null || selected.isAvailableFor(direction!!)
    }
    val filteredItems = filterGear(
        items = items,
        query = query,
        direction = direction,
        category = category,
        sort = sort,
        condition = conditionFilter,
        favoritesOnly = favoritesOnly,
        favoriteIds = favoriteIds
    )
    val recentThreshold = System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000
    val visibleItems = filteredItems.filter { !recentlyAddedOnly || it.createdAt >= recentThreshold }

    Column(Modifier.fillMaxSize()) {
        DikoraExpeditionHeader(
            title = "Снаряжение",
            assetPath = "images/gear_hero.jpg",
            subtitle = "Личный каталог снаряжения",
            icon = Icons.Rounded.Build,
            onBack = onBack
        )
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutter), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !showKits, onClick = { showKits = false }, label = { Text("Инвентарь · ${items.size}") })
            FilterChip(selected = showKits, onClick = { showKits = true }, label = { Text("Комплекты · ${kits.size}") })
        }
        if (loading && snapshot == null) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { DikoraLoadingState(label = "Открываем каталог") }
        } else if (loadError != null && snapshot == null) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(DikoraTokens.pageGutter), contentAlignment = Alignment.TopCenter) {
                DikoraErrorState(loadError.orEmpty(), retryLabel = "Повторить чтение", onRetry = ::reload)
            }
        } else if (showKits) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                GearKitsPanel(
                    kits = kits,
                    items = snapshot?.items.orEmpty(),
                    repository = repository,
                    onCreate = { creatingKit = true },
                    onEdit = { editingKitId = it.id },
                    onDelete = { deletingKit = it },
                    onCopy = { kit -> runMutation({ repository.saveKit(GearKitDraft(null, "${kit.name} — копия", kit.itemIds.toSet())).getOrThrow() }) },
                    onOpenRelatedPlans = onOpenRelatedPlans,
                    initialQuery = initialKitQuery
                )
            }
        } else {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
                val inventory = remember(snapshot) { snapshot?.let(::analyzeGearInventory) }
                if (inventory != null && !loading && loadError == null) {
                    Card(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Мой инвентарь", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("Позиций: ${inventory.distinctItems} · Единиц: ${inventory.totalUnits}")
                            Text("Требуют ремонта: ${inventory.repairItems.size} · Изношены: ${inventory.wornItems.size}")
                            if (inventory.excludedItemIds.isNotEmpty() || inventory.excludedKitIds.isNotEmpty()) {
                                Text("Исключено из итогов: предметов ${inventory.excludedItemIds.size}, комплектов ${inventory.excludedKitIds.size}. Проверьте неоднозначные или некорректные записи.",
                                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = conditionFilter == GearCondition.REPAIR,
                                    onClick = { conditionFilter = if (conditionFilter == GearCondition.REPAIR) null else GearCondition.REPAIR },
                                    label = { Text("Ремонт") })
                                FilterChip(selected = conditionFilter == GearCondition.WORN,
                                    onClick = { conditionFilter = if (conditionFilter == GearCondition.WORN) null else GearCondition.WORN },
                                    label = { Text("Износ") })
                            }
                            Text("По сохранённым данным, не проверка исправности.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                DikoraSearchField(
                    value = query,
                    onValueChange = { query = it },
                    label = "Название, бренд, модель, описание или заметки",
                    modifier = Modifier.padding(top = DikoraTokens.spaceSmall)
                )
                val filterCount = listOf(direction != null, category != null, conditionFilter != null, favoritesOnly, recentlyAddedOnly).count { it }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Найдено: ${visibleItems.size} из ${items.size}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                    TextButton(onClick = { inventoryFiltersOpen = !inventoryFiltersOpen }) {
                        Text((if (inventoryFiltersOpen) "Скрыть фильтры" else "Фильтры") + (if (filterCount > 0) " ($filterCount)" else ""))
                    }
                }
                if (inventoryFiltersOpen) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    FilterChip(selected = direction == null, onClick = { direction = null }, label = { Text("Все направления") })
                    GearDirection.entries.forEach { option ->
                        FilterChip(
                            selected = direction == option,
                            onClick = {
                                direction = if (direction == option) null else option
                                if (category != null && direction != null && !category!!.isAvailableFor(direction!!)) category = null
                            },
                            label = { Text(option.label) }
                        )
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    FilterChip(selected = category == null, onClick = { category = null }, label = { Text("Все категории") })
                    availableCategories.forEach { option ->
                        FilterChip(selected = category == option, onClick = { category = if (category == option) null else option }, label = { Text(option.label) })
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    FilterChip(selected = conditionFilter == null, onClick = { conditionFilter = null }, label = { Text("Все состояния") })
                    GearCondition.entries.forEach { option ->
                        FilterChip(selected = conditionFilter == option, onClick = { conditionFilter = if (conditionFilter == option) null else option }, label = { Text(option.label) })
                    }
                    FilterChip(selected = favoritesOnly, onClick = { favoritesOnly = !favoritesOnly; if (favoritesOnly) recentlyAddedOnly = false }, label = { Text("★ Избранное · ${favoriteIds.size}") })
                    FilterChip(selected = recentlyAddedOnly, onClick = { recentlyAddedOnly = !recentlyAddedOnly; if (recentlyAddedOnly) favoritesOnly = false }, label = { Text("Новые · ${items.count { it.createdAt >= recentThreshold }}") })
                }
                if (filterCount > 0) TextButton(onClick = {
                    direction = null; category = null; conditionFilter = null; favoritesOnly = false; recentlyAddedOnly = false
                }) { Text("Сбросить фильтры") }
                }
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    shape = DikoraTokens.cardRadius,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Сводка каталога", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${items.size} предметов · ${GearCategory.entries.count { c -> items.any { it.category == c } }} категорий · ${GearDirection.entries.count { d -> items.any { it.direction == d } }} направлений",
                            style = MaterialTheme.typography.bodySmall
                        )
                        val knownCost = items.mapNotNull(GearItem::cost).takeIf { it.isNotEmpty() }?.sum()
                        Text(
                            "${kits.size} комплектов · ${favoriteIds.count { id -> items.any { it.id == id } }} избранных · ${items.count { item -> kits.none { item.id in it.itemIds } }} без комплекта",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            if (knownCost == null) "Стоимость не указана ни для одного предмета"
                            else "Сумма сохранённых стоимостей: ${formatCost(knownCost)} · без учёта предметов без указанной стоимости",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                favoriteError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                maintenanceError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Найдено: ${visibleItems.size} из ${items.size}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FilterChip(selected = groupByCategory, onClick = { groupByCategory = !groupByCategory }, label = { Text(if (groupByCategory) "По категориям" else "Без групп") })
                    Box {
                        TextButton(onClick = { showSortMenu = true }) { Text(sort.label) }
                        DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                            GearSort.entries.forEach { option ->
                                DropdownMenuItem(text = { Text(option.label) }, onClick = { sort = option; showSortMenu = false })
                            }
                        }
                    }
                }
                if (items.isEmpty()) {
                    GearEmptyState(
                        title = "Инвентарь пока пуст",
                        body = "Добавь снаряжение, чтобы собрать комплект для следующего выезда. Записи хранятся на устройстве."
                    )
                } else if (visibleItems.isEmpty()) {
                    GearEmptyState(
                        title = "Ничего не найдено",
                        body = "Поиск или фильтры скрывают сохранённые предметы."
                    ) {
                        DikoraSecondaryButton(onClick = {
                            query = ""
                            direction = null
                            category = null
                            conditionFilter = null
                            favoritesOnly = false
                            recentlyAddedOnly = false
                        }) { Text("Сбросить поиск и фильтры") }
                    }
                } else {
                    val sections: Map<GearCategory?, List<GearItem>> = if (groupByCategory) visibleItems.groupBy { it.category } else mapOf(null to visibleItems)
                    sections.forEach { (section, sectionItems) ->
                        if (section != null) Text("${section.label} · ${sectionItems.size}", modifier = Modifier.padding(top = 8.dp, bottom = 5.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                        sectionItems.forEach { item ->
                            GearItemCard(
                                item = item,
                                repository = repository,
                                favorite = item.id in favoriteIds,
                                onFavorite = {
                                    scope.launch {
                                        runCatching { withContext(Dispatchers.IO) { favoriteStore.setFavorite(item.id, item.id !in favoriteIds).getOrThrow() } }
                                            .onSuccess { favoriteIds = it; favoriteError = null }
                                            .onFailure { favoriteError = it.message ?: "Не удалось сохранить избранное." }
                                    }
                                },
                                onClick = { selectedItemId = item.id }
                            )
                            Spacer(Modifier.height(DikoraTokens.spaceSmall))
                        }
                    }
                }
                Text(
                    "Фото: ${formatBytes(photoBytes)} из 128 МБ",
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = { creatingItem = true },
                enabled = snapshot != null && loadError == null,
                modifier = Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutter, vertical = 10.dp).height(DikoraTokens.controlHeight),
                shape = DikoraTokens.controlRadius
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(7.dp))
                Text("Добавить предмет", fontWeight = FontWeight.SemiBold)
            }
        }
        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.CenterHorizontally))
    }

    if (creatingItem && snapshot != null) {
        GearItemEditorDialog(
            initial = null,
            repository = repository,
            kits = kits,
            initialKitIds = emptySet(),
            onDismiss = { creatingItem = false },
            onSave = { draft, selectedKitIds, newPhotoUri, onPhotoCopied ->
                runMutation({
                    val outcome = repository.saveItem(draft, selectedKitIds, newPhotoUri).getOrThrow()
                    onPhotoCopied()
                    if (outcome.photosLeftBehind > 0) snackbar.showSnackbar("Сохранено, но старое фото не удалось удалить из закрытого хранилища.")
                }) { creatingItem = false }
            }
        )
    }
    editingItem?.let { item ->
        GearItemEditorDialog(
            initial = item,
            repository = repository,
            kits = kits,
            initialKitIds = kits.filter { item.id in it.itemIds }.mapTo(mutableSetOf()) { it.id },
            onDismiss = { editingItemId = null },
            onSave = { draft, selectedKitIds, newPhotoUri, onPhotoCopied ->
                runMutation({
                    val outcome = repository.saveItem(draft, selectedKitIds, newPhotoUri).getOrThrow()
                    onPhotoCopied()
                    if (outcome.photosLeftBehind > 0) snackbar.showSnackbar("Сохранено, но старое фото не удалось удалить из закрытого хранилища.")
                }) { editingItemId = null }
            }
        )
    }
    if (editingItem == null && selectedItem != null) {
        val item = selectedItem
        GearItemDetailsDialog(
            item = item,
            kits = kits.filter { item.id in it.itemIds },
            repository = repository,
            favorite = item.id in favoriteIds,
            relatedPlans = (plannerLoad as? PlannerLoadResult.Success)?.plans.orEmpty().filter { plan ->
                kits.any { it.id in plan.gearKitIds && item.id in it.itemIds }
            },
            journalGearResult = journalGearLoad,
            maintenanceEntries = maintenanceEntries.filter { it.gearItemId == item.id },
            maintenanceLoadError = maintenanceError,
            maintenanceStore = maintenanceStore,
            onFavorite = {
                scope.launch {
                    runCatching { withContext(Dispatchers.IO) { favoriteStore.setFavorite(item.id, item.id !in favoriteIds).getOrThrow() } }
                        .onSuccess { favoriteIds = it; favoriteError = null }
                        .onFailure { favoriteError = it.message ?: "Не удалось сохранить избранное." }
                }
            },
            onMaintenanceAdded = ::reload,
            onOpenRelatedPlans = onOpenRelatedPlans,
            onOpenRelatedOuting = onOpenRelatedOuting,
            onDismiss = { selectedItemId = null },
            onEdit = { editingItemId = item.id; selectedItemId = null },
            onDelete = {
                runMutation({
                    val result = repository.deleteItem(item.id).getOrThrow()
                    if (result.kitsUpdated.isNotEmpty()) {
                        snackbar.showSnackbar("Удалено из комплектов: ${result.kitsUpdated.joinToString()}")
                    }
                    if (result.photosLeftBehind > 0) snackbar.showSnackbar("Фото осталось в закрытом хранилище: не удалось удалить файл.")
                }) { selectedItemId = null }
            }
        )
    }
    if (creatingKit && snapshot != null) {
        GearKitEditorDialog(
            initial = null,
            items = items,
            onDismiss = { creatingKit = false },
            onSave = { draft -> runMutation({ repository.saveKit(draft).getOrThrow() }) { creatingKit = false } }
        )
    }
    editingKit?.let { kit ->
        GearKitEditorDialog(
            initial = kit,
            items = items,
            onDismiss = { editingKitId = null },
            onSave = { draft -> runMutation({ repository.saveKit(draft).getOrThrow() }) { editingKitId = null } }
        )
    }
    deletingKit?.let { kit ->
        AlertDialog(
            onDismissRequest = { deletingKit = null },
            title = { Text("Удалить комплект?") },
            text = {
                val related = (plannerLoad as? PlannerLoadResult.Success)?.plans.orEmpty().filter { kit.id in it.gearKitIds }
                Text(buildString {
                    append("Комплект «${kit.name}» будет удалён. Предметы останутся в общем инвентаре.")
                    if (related.isNotEmpty()) append("\n\nСсылки на него есть в планах: ${related.joinToString { it.title }}. Исторические снимки JOURNAL останутся без изменений.")
                })
            },
            confirmButton = {
                TextButton(onClick = {
                    runMutation({ repository.deleteKit(kit.id).getOrThrow() }) { deletingKit = null }
                }) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deletingKit = null }) { Text("Отмена") } }
        )
    }
    loadError?.let { error ->
        if (snapshot != null) {
            AlertDialog(
                onDismissRequest = { loadError = null },
                title = { Text("Ошибка GEAR") },
                text = { Text(error) },
                confirmButton = { TextButton(onClick = { loadError = null }) { Text("Понятно") } }
            )
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun GearKitsPanel(
    kits: List<GearKit>,
    items: List<GearItem>,
    repository: GearRepository,
    onCreate: () -> Unit,
    onEdit: (GearKit) -> Unit,
    onDelete: (GearKit) -> Unit,
    onCopy: (GearKit) -> Unit,
    onOpenRelatedPlans: (String) -> Unit,
    initialQuery: String = ""
) {
    var query by rememberSaveable(initialQuery) { mutableStateOf(initialQuery) }
    var customOnly by rememberSaveable { mutableStateOf(false) }
    var attentionOnly by rememberSaveable { mutableStateOf(false) }
    var loadKitId by rememberSaveable { mutableStateOf<String?>(null) }
    val confirmedItems = remember(items) {
        items.distinct().groupBy { it.id }.mapNotNull { (id, rows) ->
            rows.singleOrNull()?.takeIf { id.isNotBlank() && it.quantity >= 0 }?.let { id to it }
        }.toMap()
    }
    val healthById = remember(kits, items) {
        analyzeGearInventory(GearSnapshot(items, kits)).kits.associateBy { it.kitId }
    }
    val attentionCount = kits.distinctBy { it.id }.count {
        healthById[it.id]?.status != GearKitStatus.NO_RECORDED_ISSUES
    }
    val filteredKits = kits.filter { kit ->
        val memberSearchText = kit.itemIds.mapNotNull { id -> items.firstOrNull { it.id == id } }
            .joinToString(" ") { "${it.name} ${it.category.label} ${it.brand.orEmpty()} ${it.model.orEmpty()}" }
        (!customOnly || !kit.isBuiltIn) &&
            (!attentionOnly || healthById[kit.id]?.status != GearKitStatus.NO_RECORDED_ISSUES) &&
            (query.isBlank() || kit.name.contains(query.trim(), ignoreCase = true) || memberSearchText.contains(query.trim(), ignoreCase = true))
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(vertical = DikoraTokens.spaceSmall),
            shape = DikoraTokens.cardRadius,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Готовность комплектов", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "Без отмеченных проблем: ${healthById.values.count { it.hasNoKnownConditionIssues }} · Проверить: $attentionCount",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text("По записям инвентаря. Перед выездом проверь вещи вручную.", style = MaterialTheme.typography.bodySmall)
            }
        }
        DikoraSearchField(value = query, onValueChange = { query = it }, label = "Найти комплект", modifier = Modifier.padding(bottom = 7.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = customOnly, onClick = { customOnly = !customOnly }, label = { Text("Мои комплекты") })
            FilterChip(selected = attentionOnly, onClick = { attentionOnly = !attentionOnly }, label = { Text("Требуют проверки") })
        }
        Text("Найдено комплектов: ${filteredKits.size} из ${kits.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 6.dp))
        filteredKits.forEach { kit ->
            Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Surface(onClick = { onEdit(kit) }, color = MaterialTheme.colorScheme.surface) {
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Build, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(Modifier.padding(start = 11.dp).weight(1f)) {
                                Text(kit.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                val health = healthById[kit.id]
                                val memberNames = kit.itemIds.distinct().mapNotNull { confirmedItems[it]?.name }
                                Text(if (kit.isBuiltIn) "Встроенный комплект" else "Мой комплект",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                when (health?.status) {
                                    GearKitStatus.NO_RECORDED_ISSUES -> StatusBadge("Нет отмеченных проблем", StatusBadgeTone.ACTIVE)
                                    GearKitStatus.NEEDS_ATTENTION -> StatusBadge("Требует проверки", StatusBadgeTone.WARNING)
                                    GearKitStatus.EMPTY -> StatusBadge("Нет предметов", StatusBadgeTone.COMPLETED)
                                    null -> StatusBadge("Данные требуют проверки", StatusBadgeTone.WARNING)
                                }
                                if (health != null && health.totalReferences > 0) {
                                    Text("Позиций без отмеченных проблем: ${health.knownIssueFreeReferences} из ${health.totalReferences}",
                                        style = MaterialTheme.typography.bodySmall)
                                    LinearProgressIndicator(
                                        progress = { health.knownIssueFreeReferences.toFloat() / health.totalReferences },
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                    )
                                    val issues = listOf(
                                        "Запись недоступна" to health.missingItemIds.size,
                                        "Нет в наличии" to health.outOfStockItemIds.size,
                                        "Ремонт" to health.repairItemIds.size,
                                        "Износ" to health.wornItemIds.size
                                    ).filter { it.second > 0 }
                                    if (issues.isNotEmpty()) Text(
                                        issues.joinToString(" · ") { (label, count) -> "$label: $count" },
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (memberNames.isNotEmpty()) Text(memberNames.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    TextButton(onClick = { loadKitId = kit.id }) { Text("Вес и комплектность") }
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                        LocalExportButton(request = ru.dikora.app.data.export.LocalExportRequest("GEAR", "KIT", kit.id, "GEAR-${kit.name}"))
                        TextButton(onClick = { onOpenRelatedPlans(kit.id) }) { Text("Планы") }
                        TextButton(onClick = { onCopy(kit) }) { Text("Копировать") }
                        if (!kit.isBuiltIn) {
                            TextButton(onClick = { onDelete(kit) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Text("Удалить", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(9.dp))
        }
        if (kits.isEmpty()) {
            GearEmptyState("Комплектов пока нет", "Собери первый комплект из предметов инвентаря.")
        } else if (filteredKits.isEmpty()) {
            GearEmptyState("Комплекты не найдены", "Поиск или фильтр скрывают сохранённые комплекты.") {
                DikoraSecondaryButton(onClick = {
                    query = ""
                    customOnly = false
                    attentionOnly = false
                }) { Text("Сбросить поиск и фильтры") }
            }
        }
        Button(onClick = onCreate, modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 20.dp).height(DikoraTokens.controlHeight), shape = DikoraTokens.controlRadius) {
            Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(6.dp)); Text("Создать комплект")
        }
    }
    kits.singleOrNull { it.id == loadKitId }?.let { kit ->
        GearPackCalculatorDialog(kit, items) { loadKitId = null }
    }
}

@Composable
private fun GearItemCard(item: GearItem, repository: GearRepository, favorite: Boolean, onFavorite: () -> Unit, onClick: () -> Unit) {
    Card(onClick = onClick, shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
            GearPhotoThumb(item.photoFileName?.let { runCatching { repository.photoFile(it) }.getOrNull() }, Modifier.size(76.dp))
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${item.category.label} · ${item.direction.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (item.quantity == 0) "Нет в наличии · ${item.condition.label}" else "В наличии: ${item.quantity} · ${item.condition.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (item.quantity == 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
                val brandModel = listOfNotNull(item.brand, item.model).joinToString(" · ")
                if (brandModel.isNotBlank()) Text(brandModel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onFavorite) {
                Icon(
                    if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (favorite) "Убрать из избранного" else "В избранное",
                    tint = if (favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun GearEmptyState(title: String, body: String, action: (@Composable () -> Unit)? = null) = DikoraIllustratedEmptyState(
    title = title,
    body = body,
    assetPath = "images/gear_hero.jpg",
    fallbackIcon = Icons.Rounded.Build,
    action = action
)

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun GearItemDetailsDialog(
    item: GearItem,
    kits: List<GearKit>,
    repository: GearRepository,
    favorite: Boolean,
    relatedPlans: List<ru.dikora.app.data.planner.PlannerPlan>,
    journalGearResult: JournalGearListResult?,
    maintenanceEntries: List<GearMaintenanceEntry>,
    maintenanceLoadError: String?,
    maintenanceStore: GearMaintenanceStore,
    onFavorite: () -> Unit,
    onMaintenanceAdded: () -> Unit,
    onOpenRelatedPlans: (String) -> Unit,
    onOpenRelatedOuting: (String) -> Unit,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var confirmDelete by remember(item.id) { mutableStateOf(false) }
    var showMaintenanceEditor by rememberSaveable(item.id) { mutableStateOf(false) }
    var maintenanceSummary by rememberSaveable(item.id) { mutableStateOf("") }
    var maintenanceNotes by rememberSaveable(item.id) { mutableStateOf("") }
    var maintenanceDate by rememberSaveable(item.id) { mutableLongStateOf(System.currentTimeMillis()) }
    var showMaintenanceDatePicker by rememberSaveable(item.id) { mutableStateOf(false) }
    var maintenanceSaveError by rememberSaveable(item.id) { mutableStateOf<String?>(null) }
    var maintenanceSaving by remember(item.id) { mutableStateOf(false) }
    val relatedOutingIds = (journalGearResult as? JournalGearListResult.Success)?.records.orEmpty().values
        .filter { record -> record.items.any { it.id == item.id } || record.kit?.items?.any { it.id == item.id } == true }
        .map { it.outingId }.distinct()
    val maintenanceScope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(item.name, modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
                IconButton(onClick = onFavorite) {
                    Icon(if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, contentDescription = if (favorite) "Убрать из избранного" else "В избранное")
                }
                IconButton(onClick = onEdit) { Icon(Icons.Rounded.Edit, contentDescription = "Редактировать") }
            }
        },
        text = {
            Column(Modifier.heightIn(max = 570.dp).verticalScroll(rememberScrollState())) {
                item.photoFileName?.let { GearPhotoThumb(runCatching { repository.photoFile(it) }.getOrNull(), Modifier.fillMaxWidth().height(190.dp)) }
                Text("${item.category.label} · ${item.direction.label}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                GearDetailLine("Состояние", item.condition.label)
                GearDetailLine("Количество", "${item.quantity} шт.")
                item.brand?.let { GearDetailLine("Бренд", it) }
                item.model?.let { GearDetailLine("Модель", it) }
                item.purchasedAt?.let { GearDetailLine("Дата покупки", formatGearDate(it)) }
                item.cost?.let { GearDetailLine("Стоимость", formatCost(it)) }
                if (item.description.isNotBlank()) GearDetailLine("Описание", item.description)
                if (item.notes.isNotBlank()) GearDetailLine("Заметки", item.notes)
                GearDetailLine("Добавлено", formatGearDate(item.createdAt))
                GearDetailLine("Изменено", formatGearDate(item.updatedAt))
                if (kits.isNotEmpty()) GearDetailLine("Комплекты", kits.joinToString { it.name })
                if (relatedPlans.isNotEmpty()) {
                    Text("Связанные планы", modifier = Modifier.padding(top = 10.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    relatedPlans.forEach { plan ->
                        TextButton(onClick = { onOpenRelatedPlans(kits.firstOrNull { it.id in plan.gearKitIds }?.id.orEmpty()) }) {
                            Text("${plan.title} · ${plan.status.label}", maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Text("Отметки в исторических выездах JOURNAL", modifier = Modifier.padding(top = 10.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                when (journalGearResult) {
                    null -> Text("Загружаем локальную историю GEAR…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    is JournalGearListResult.Failure -> Text("История использования недоступна: ${journalGearResult.message}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    is JournalGearListResult.Success -> if (relatedOutingIds.isEmpty()) {
                        Text("Предмет не найден в сохранённых снимках выездов. Это не доказывает, что он не использовался.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text("Предмет явно отмечен в ${relatedOutingIds.size} исторических снимке(ах). Это отметка JOURNAL, не автоматическое распознавание использования.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        relatedOutingIds.forEach { outingId ->
                            TextButton(onClick = { onOpenRelatedOuting(outingId) }) { Text("Открыть выезд · ${outingId.take(12)}…") }
                        }
                    }
                }
                Text("Обслуживание", modifier = Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                when {
                    maintenanceLoadError != null -> Text("История обслуживания недоступна: $maintenanceLoadError", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    maintenanceEntries.isEmpty() -> Text("В локальном журнале нет событий обслуживания.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else -> maintenanceEntries.forEach { entry ->
                        GearDetailLine(formatGearDate(entry.performedAt), entry.summary + if (entry.notes.isBlank()) "" else "\n${entry.notes}")
                    }
                }
                maintenanceSaveError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                OutlinedButton(onClick = { showMaintenanceEditor = true }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(6.dp)); Text("Добавить событие обслуживания")
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } },
        dismissButton = {
            TextButton(onClick = { confirmDelete = true }) {
                Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error)
                Text("Удалить", color = MaterialTheme.colorScheme.error)
            }
        }
    )
    if (showMaintenanceEditor) {
        AlertDialog(
            onDismissRequest = { showMaintenanceEditor = false },
            title = { Text("Записать обслуживание") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Добавляется только новое подтверждённое событие. Заметки предмета не превращаются в историю.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = { showMaintenanceDatePicker = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.CalendarMonth, null); Spacer(Modifier.width(6.dp)); Text("Дата: ${formatGearDate(maintenanceDate)}")
                    }
                    OutlinedTextField(value = maintenanceSummary, onValueChange = { maintenanceSummary = it }, label = { Text("Что сделано *") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                    OutlinedTextField(value = maintenanceNotes, onValueChange = { maintenanceNotes = it }, label = { Text("Дополнительные заметки") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                    maintenanceSaveError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                TextButton(enabled = maintenanceSummary.isNotBlank() && !maintenanceSaving, onClick = {
                    val normalizedDate = Instant.ofEpochMilli(maintenanceDate).atZone(ZoneOffset.UTC).toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                    maintenanceSaving = true
                    maintenanceScope.launch {
                        val result = withContext(Dispatchers.IO) { maintenanceStore.add(item.id, normalizedDate, maintenanceSummary, maintenanceNotes) }
                        result.onSuccess {
                            maintenanceSummary = ""
                            maintenanceNotes = ""
                            maintenanceSaveError = null
                            showMaintenanceEditor = false
                            onMaintenanceAdded()
                        }.onFailure { maintenanceSaveError = it.message ?: "Не удалось сохранить событие обслуживания." }
                        maintenanceSaving = false
                    }
                }) { Text(if (maintenanceSaving) "Сохраняем…" else "Сохранить событие") }
            },
            dismissButton = { TextButton(onClick = { showMaintenanceEditor = false }) { Text("Отмена") } }
        )
        if (showMaintenanceDatePicker) {
            val picker = rememberDatePickerState(initialSelectedDateMillis = maintenanceDate)
            DatePickerDialog(
                onDismissRequest = { showMaintenanceDatePicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        picker.selectedDateMillis?.let { maintenanceDate = it }
                        showMaintenanceDatePicker = false
                    }) { Text("Готово") }
                },
                dismissButton = { TextButton(onClick = { showMaintenanceDatePicker = false }) { Text("Отмена") } }
            ) { DatePicker(state = picker) }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Удалить предмет?") },
            text = {
                Text(if (kits.isEmpty()) "Предмет будет удалён из инвентаря. Это действие нельзя отменить. Фото удалится только если больше нигде не используется. Сохранённые снимки JOURNAL останутся без изменений."
                else "Предмет входит в ${kits.size} комплект(а): ${kits.joinToString { it.name }}. Он будет удалён из комплектов и инвентаря; фото удалится только если больше нигде не используется. Сохранённые снимки JOURNAL останутся без изменений.")
            },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Отмена") } }
        )
    }
}

@Composable
private fun GearDetailLine(label: String, value: String) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GearItemEditorDialog(
    initial: GearItem?,
    repository: GearRepository,
    kits: List<GearKit>,
    initialKitIds: Set<String>,
    onDismiss: () -> Unit,
    onSave: (GearDraft, Set<String>, Uri?, () -> Unit) -> Unit
) {
    val expectedUpdatedAt = rememberSaveable(initial?.id) { initial?.updatedAt ?: 0L }.takeIf { it > 0L }
    val expectedMembership = rememberSaveable(initial?.id, saver = listSaver<Set<String>, String>(
        save = { it.toList() }, restore = { it.toSet() })) { initialKitIds }
    var name by rememberSaveable(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var direction by rememberSaveable(initial?.id) { mutableStateOf(initial?.direction ?: GearDirection.FISHING) }
    var category by rememberSaveable(initial?.id) { mutableStateOf(initial?.category ?: GearCategory.RODS) }
    var brand by rememberSaveable(initial?.id) { mutableStateOf(initial?.brand.orEmpty()) }
    var model by rememberSaveable(initial?.id) { mutableStateOf(initial?.model.orEmpty()) }
    var condition by rememberSaveable(initial?.id) { mutableStateOf(initial?.condition ?: GearCondition.GOOD) }
    var costText by rememberSaveable(initial?.id) { mutableStateOf(initial?.cost?.let(::formatCost).orEmpty()) }
    var quantityText by rememberSaveable(initial?.id) { mutableStateOf(initial?.quantity?.toString() ?: "1") }
    var description by rememberSaveable(initial?.id) { mutableStateOf(initial?.description.orEmpty()) }
    var notes by rememberSaveable(initial?.id) { mutableStateOf(initial?.notes.orEmpty()) }
    var purchasedAt by rememberSaveable(initial?.id) { mutableStateOf(initial?.purchasedAt) }
    var showPurchaseDate by rememberSaveable { mutableStateOf(false) }
    var photoUri by rememberSaveable(initial?.id) { mutableStateOf<Uri?>(null) }
    var photoRemoved by rememberSaveable(initial?.id) { mutableStateOf(false) }
    var selectedKitIds by rememberSaveable(initial?.id, stateSaver = listSaver<Set<String>, String>(save = { it.toList() }, restore = { it.toSet() })) { mutableStateOf(initialKitIds) }
    val resolver = androidx.compose.ui.platform.LocalContext.current.contentResolver
    var ownsPhotoGrant by rememberSaveable(initial?.id) { mutableStateOf(false) }
    fun releasePhotoGrant() {
        val uri = photoUri
        if (ownsPhotoGrant && uri != null) {
            runCatching { resolver.releasePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
        ownsPhotoGrant = false
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            if (uri != photoUri) {
                releasePhotoGrant()
                val alreadyGranted = resolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }
                ownsPhotoGrant = !alreadyGranted && runCatching {
                    resolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }.isSuccess
            }
            photoUri = uri
            photoRemoved = false
        }
    }
    val availableCategories = GearCategory.entries.filter { it.isAvailableFor(direction) }
    val parsedCost = costText.replace(',', '.').toDoubleOrNull()
    val quantity = quantityText.toIntOrNull()
    val valid = name.isNotBlank() && (costText.isBlank() || (parsedCost != null && parsedCost.isFinite() && parsedCost >= 0.0)) && quantity != null && quantity > 0

    AlertDialog(
        onDismissRequest = { releasePhotoGrant(); onDismiss() },
        title = { Text(if (initial == null) "Новое снаряжение" else "Изменить предмет", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 590.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Название *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Направление", style = MaterialTheme.typography.labelMedium)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GearDirection.entries.forEach { option ->
                        FilterChip(
                            selected = direction == option,
                            onClick = {
                                direction = option
                                if (!category.isAvailableFor(option)) category = GearCategory.entries.first { it.isAvailableFor(option) }
                            },
                            label = { Text(option.label) }
                        )
                    }
                }
                Text("Категория", style = MaterialTheme.typography.labelMedium)
                Column {
                    availableCategories.chunked(2).forEach { row ->
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { option ->
                                FilterChip(
                                    selected = category == option,
                                    onClick = { category = option },
                                    label = { Text(option.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text("Бренд (необязательно)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("Модель (необязательно)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Состояние", style = MaterialTheme.typography.labelMedium)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GearCondition.entries.forEach { option -> FilterChip(selected = condition == option, onClick = { condition = option }, label = { Text(option.label) }) }
                }
                OutlinedTextField(
                    value = quantityText,
                    onValueChange = { value -> quantityText = value.filter(Char::isDigit).take(7) },
                    label = { Text("Количество *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = costText,
                    onValueChange = { value -> costText = value.filter { it.isDigit() || it == '.' || it == ',' }.take(15) },
                    label = { Text("Стоимость (необязательно)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(onClick = { showPurchaseDate = true }, modifier = Modifier.fillMaxWidth(), shape = DikoraTokens.controlRadius) {
                    Icon(Icons.Rounded.CalendarMonth, null); Spacer(Modifier.width(7.dp)); Text(purchasedAt?.let { "Покупка: ${formatGearDate(it)}" } ?: "Указать дату покупки")
                }
                if (purchasedAt != null) TextButton(onClick = { purchasedAt = null }) { Text("Убрать дату покупки") }
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Описание") }, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Заметки") }, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4)
                GearPhotoThumb(
                    if (photoUri != null || photoRemoved) null else initial?.photoFileName?.let { runCatching { repository.photoFile(it) }.getOrNull() },
                    Modifier.fillMaxWidth().height(160.dp)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { photoPicker.launch(arrayOf("image/*")) }) { Icon(Icons.Rounded.Image, null); Text(if (photoUri == null) "Выбрать фото" else "Заменить выбранное фото") }
                    if (initial?.photoFileName != null || photoUri != null) TextButton(onClick = { releasePhotoGrant(); photoUri = null; photoRemoved = true }) { Text("Убрать") }
                }
                photoUri?.let { Text("Фото выбрано; оно будет скопировано в закрытое хранилище при сохранении.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Text("До 8 МБ на фото, 128 МБ суммарно. Файлы сохраняются приватно.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (kits.isNotEmpty()) {
                    Text("Добавить в комплекты", style = MaterialTheme.typography.labelMedium)
                    kits.forEach { kit ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = kit.id in selectedKitIds, onCheckedChange = { checked ->
                                selectedKitIds = if (checked) selectedKitIds + kit.id else selectedKitIds - kit.id
                            })
                            Text(kit.name, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                if (costText.isNotBlank() && (parsedCost == null || !parsedCost.isFinite() || parsedCost < 0.0)) {
                    Text("Укажи неотрицательную стоимость.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    val draft = GearDraft(
                        id = initial?.id,
                        name = name,
                        category = category,
                        direction = direction,
                        photoFileName = if (photoRemoved) null else initial?.photoFileName,
                        brand = brand,
                        model = model,
                        purchasedAt = purchasedAt,
                        condition = condition,
                        cost = if (costText.isBlank()) null else parsedCost,
                        quantity = quantity!!,
                        description = description,
                        notes = notes,
                        expectedUpdatedAt = expectedUpdatedAt,
                        expectedKitIds = expectedMembership.takeIf { initial != null }
                    )
                    onSave(draft, selectedKitIds, photoUri, ::releasePhotoGrant)
                }
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = { releasePhotoGrant(); onDismiss() }) { Text("Отмена") } }
    )
    if (showPurchaseDate) {
        val initialMillis = purchasedAt?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }
        val picker = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showPurchaseDate = false },
            confirmButton = {
                TextButton(onClick = {
                    purchasedAt = picker.selectedDateMillis?.let { selected ->
                        Instant.ofEpochMilli(selected).atZone(ZoneOffset.UTC).toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                    }
                    showPurchaseDate = false
                }) { Text("Готово") }
            },
            dismissButton = { TextButton(onClick = { showPurchaseDate = false }) { Text("Отмена") } }
        ) { DatePicker(state = picker) }
    }
}

@Composable
private fun GearKitEditorDialog(
    initial: GearKit?,
    items: List<GearItem>,
    onDismiss: () -> Unit,
    onSave: (GearKitDraft) -> Unit
) {
    var name by rememberSaveable(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var selectedItemIds by rememberSaveable(initial?.id, stateSaver = listSaver<Set<String>, String>(save = { it.toList() }, restore = { it.toSet() })) { mutableStateOf(initial?.itemIds?.toSet().orEmpty()) }
    val missingSelectedIds = selectedItemIds - items.mapTo(hashSetOf()) { it.id }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Новый комплект" else "${initial.name}", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 550.dp).verticalScroll(rememberScrollState())) {
                if (initial?.isBuiltIn != true) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Название комплекта *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                } else {
                    Text("Встроенный комплект. Предметы можно свободно добавлять и убирать.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(8.dp))
                Text("Выбрано позиций: ${selectedItemIds.size}", style = MaterialTheme.typography.titleSmall)
                if (missingSelectedIds.isNotEmpty()) {
                    Text("Недоступные записи: ${missingSelectedIds.size}. Проверь их перед сохранением.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = { selectedItemIds = selectedItemIds - missingSelectedIds }) {
                        Text("Убрать недоступные ссылки из комплекта")
                    }
                }
                if (items.isEmpty()) {
                    Text("Сначала добавь предметы в общий инвентарь.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else items.forEach { item ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = item.id in selectedItemIds, onCheckedChange = { checked ->
                            selectedItemIds = if (checked) selectedItemIds + item.id else selectedItemIds - item.id
                        })
                        Column {
                            Text(item.name, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                listOf(item.category.label, if (item.quantity == 0) "Нет в наличии" else "В наличии: ${item.quantity}").joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = (initial?.isBuiltIn == true || name.isNotBlank()) && missingSelectedIds.isEmpty(),
                onClick = { onSave(GearKitDraft(initial?.id, if (initial?.isBuiltIn == true) initial.name else name, selectedItemIds)) }
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

private fun assignProducedBitmap(scope: MutableState<Bitmap?>, bitmap: Bitmap?) {
    scope.value = bitmap
}

@Composable
private fun GearPhotoThumb(file: File?, modifier: Modifier = Modifier) {
    val bitmap by produceState<Bitmap?>(
        initialValue = null,
        key1 = file?.absolutePath,
        producer = {
            value = null
            val loadedBitmap = file?.let { photo -> withContext(Dispatchers.IO) { decodeGearThumbnail(photo) } }
            assignProducedBitmap(this, loadedBitmap)
        }
    )
    Box(modifier.background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.1f), DikoraTokens.controlRadius), contentAlignment = Alignment.Center) {
        if (bitmap != null) {
            Image(bitmap!!.asImageBitmap(), contentDescription = "Фото снаряжения", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Icon(Icons.Rounded.Image, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
        }
    }
}

private fun decodeGearThumbnail(file: File): Bitmap? = runCatching {
    if (!file.exists()) return@runCatching null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    var sample = 1
    while (bounds.outWidth / sample > 1400 || bounds.outHeight / sample > 1400) sample *= 2
    BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
}.getOrNull()

private fun formatGearDate(millis: Long): String = SimpleDateFormat("dd.MM.yyyy", Locale("ru")).format(Date(millis))
private fun formatCost(value: Double): String = String.format(Locale.ROOT, "%.2f", value).trimEnd('0').trimEnd('.')
private fun formatBytes(value: Long): String = if (value < 1024L * 1024L) "${value / 1024} КБ" else String.format(Locale.ROOT, "%.1f МБ", value / (1024.0 * 1024.0))
