package ru.dikora.app.ui.screens

import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.DikoraModuleHeader
import ru.dikora.app.ui.theme.DikoraSearchField
import ru.dikora.app.ui.theme.DikoraLoadingState
import ru.dikora.app.ui.theme.DikoraErrorState

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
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
import ru.dikora.app.data.gear.GearDraft
import ru.dikora.app.data.gear.GearItem
import ru.dikora.app.data.gear.GearKit
import ru.dikora.app.data.gear.GearKitDraft
import ru.dikora.app.data.gear.GearLoadResult
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.export.gearKitExportRecord
import ru.dikora.app.ui.components.LocalExportButton
import ru.dikora.app.data.gear.GearSnapshot
import ru.dikora.app.data.gear.GearSort
import ru.dikora.app.data.gear.filterGear
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GearScreen(repository: GearRepository, onBack: () -> Unit) {
    var snapshot by remember(repository) { mutableStateOf<GearSnapshot?>(null) }
    var loadError by remember(repository) { mutableStateOf<String?>(null) }
    var loading by remember(repository) { mutableStateOf(true) }
    var photoBytes by remember(repository) { mutableLongStateOf(0L) }
    var showKits by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<GearItem?>(null) }
    var creatingItem by remember { mutableStateOf(false) }
    var selectedItem by remember { mutableStateOf<GearItem?>(null) }
    var editingKit by remember { mutableStateOf<GearKit?>(null) }
    var creatingKit by remember { mutableStateOf(false) }
    var deletingKit by remember { mutableStateOf<GearKit?>(null) }
    var query by remember { mutableStateOf("") }
    var direction by remember { mutableStateOf<GearDirection?>(null) }
    var category by remember { mutableStateOf<GearCategory?>(null) }
    var sort by remember { mutableStateOf(GearSort.NAME) }
    var showSortMenu by remember { mutableStateOf(false) }
    var mutationInProgress by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    fun reload() {
        scope.launch {
            loading = true
            try {
                val loaded = withContext(Dispatchers.IO) {
                    repository.load() to runCatching { repository.photoBytes() }.getOrDefault(0L)
                }
                photoBytes = loaded.second
                when (val result = loaded.first) {
                    is GearLoadResult.Success -> {
                        snapshot = result.snapshot
                        loadError = null
                    }
                    is GearLoadResult.Failure -> loadError = result.message
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                loadError = error.message ?: "Не удалось открыть DIKORA GEAR."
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

    val items = snapshot?.items.orEmpty()
    val kits = snapshot?.kits.orEmpty()
    val availableCategories = GearCategory.entries.filter { selected ->
        direction == null || selected.isAvailableFor(direction!!)
    }
    val visibleItems = filterGear(items, query, direction, category, sort)

    Column(Modifier.fillMaxSize()) {
        DikoraModuleHeader(
            title = "DIKORA GEAR",
            subtitle = "Личный каталог снаряжения",
            icon = Icons.Rounded.Build,
            onBack = onBack
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutter), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !showKits, onClick = { showKits = false }, label = { Text("Инвентарь · ${items.size}") })
            FilterChip(selected = showKits, onClick = { showKits = true }, label = { Text("Комплекты · ${kits.size}") })
        }
        if (loading && snapshot == null) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { DikoraLoadingState("Открываем каталог") }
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
                    onEdit = { editingKit = it },
                    onDelete = { deletingKit = it }
                )
            }
        } else {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
                DikoraSearchField(
                    value = query,
                    onValueChange = { query = it },
                    label = "Поиск по названию, бренду или модели",
                    modifier = Modifier.padding(top = DikoraTokens.spaceSmall)
                )
                Spacer(Modifier.height(8.dp))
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
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Найдено: ${visibleItems.size}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Box {
                        TextButton(onClick = { showSortMenu = true }) { Text(sort.label) }
                        DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                            GearSort.entries.forEach { option ->
                                DropdownMenuItem(text = { Text(option.label) }, onClick = { sort = option; showSortMenu = false })
                            }
                        }
                    }
                }
                if (visibleItems.isEmpty()) {
                    GearEmptyState(
                        title = if (items.isEmpty()) "Инвентарь пока пуст" else "Ничего не найдено",
                        body = if (items.isEmpty()) "Добавь удилища, одежду, оптику и другое снаряжение — всё останется на устройстве." else "Измени поиск или фильтры, чтобы увидеть предметы."
                    )
                } else {
                    visibleItems.forEach { item ->
                        GearItemCard(item, repository, onClick = { selectedItem = item })
                        Spacer(Modifier.height(DikoraTokens.spaceSmall))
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

    if (creatingItem) {
        GearItemEditorDialog(
            initial = null,
            repository = repository,
            kits = kits,
            initialKitIds = emptySet(),
            onDismiss = { creatingItem = false },
            onSave = { draft, selectedKitIds, newPhotoUri ->
                runMutation({
                    val outcome = repository.saveItem(draft, selectedKitIds, newPhotoUri).getOrThrow()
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
            onDismiss = { editingItem = null },
            onSave = { draft, selectedKitIds, newPhotoUri ->
                runMutation({
                    val outcome = repository.saveItem(draft, selectedKitIds, newPhotoUri).getOrThrow()
                    if (outcome.photosLeftBehind > 0) snackbar.showSnackbar("Сохранено, но старое фото не удалось удалить из закрытого хранилища.")
                }) { editingItem = null }
            }
        )
    }
    if (editingItem == null && selectedItem != null) {
        val item = selectedItem!!
        GearItemDetailsDialog(
            item = item,
            kits = kits.filter { item.id in it.itemIds },
            repository = repository,
            onDismiss = { selectedItem = null },
            onEdit = { editingItem = item; selectedItem = null },
            onDelete = {
                runMutation({
                    val result = repository.deleteItem(item.id).getOrThrow()
                    if (result.kitsUpdated.isNotEmpty()) {
                        snackbar.showSnackbar("Удалено из комплектов: ${result.kitsUpdated.joinToString()}")
                    }
                    if (result.photosLeftBehind > 0) snackbar.showSnackbar("Фото осталось в закрытом хранилище: не удалось удалить файл.")
                }) { selectedItem = null }
            }
        )
    }
    if (creatingKit) {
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
            onDismiss = { editingKit = null },
            onSave = { draft -> runMutation({ repository.saveKit(draft).getOrThrow() }) { editingKit = null } }
        )
    }
    deletingKit?.let { kit ->
        AlertDialog(
            onDismissRequest = { deletingKit = null },
            title = { Text("Удалить комплект?") },
            text = { Text("Комплект «${kit.name}» будет удалён. Предметы останутся в общем инвентаре.") },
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
private fun GearKitsPanel(
    kits: List<GearKit>,
    items: List<GearItem>,
    repository: GearRepository,
    onCreate: () -> Unit,
    onEdit: (GearKit) -> Unit,
    onDelete: (GearKit) -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
        Text("Комплекты собирают вещи вместе, не дублируя предметы.", modifier = Modifier.padding(top = 14.dp, bottom = 12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        kits.forEach { kit ->
            Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        onClick = { onEdit(kit) },
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Row(Modifier.padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Build, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(Modifier.padding(start = 11.dp).weight(1f)) {
                                Text(kit.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text("${kit.itemIds.size} предметов · ${if (kit.isBuiltIn) "встроенный" else "мой комплект"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    LocalExportButton(
                        request = ru.dikora.app.data.export.LocalExportRequest("GEAR", "KIT", kit.id, "GEAR-${kit.name}")
                    )
                    if (!kit.isBuiltIn) {
                        IconButton(onClick = { onDelete(kit) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить комплект", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
            Spacer(Modifier.height(9.dp))
        }
        if (kits.isEmpty()) GearEmptyState("Комплектов пока нет", "Создай свой набор для рыбалки, охоты или похода.")
        Button(onClick = onCreate, modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 20.dp).height(DikoraTokens.controlHeight), shape = DikoraTokens.controlRadius) {
            Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(6.dp)); Text("Создать комплект")
        }
    }
}

@Composable
private fun GearItemCard(item: GearItem, repository: GearRepository, onClick: () -> Unit) {
    Card(onClick = onClick, shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
            GearPhotoThumb(item.photoFileName?.let { runCatching { repository.photoFile(it) }.getOrNull() }, Modifier.size(76.dp))
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${item.category.label} · ${item.direction.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${item.condition.label} · ${item.quantity} шт.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val brandModel = listOfNotNull(item.brand, item.model).joinToString(" · ")
                if (brandModel.isNotBlank()) Text(brandModel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun GearEmptyState(title: String, body: String) {
    Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.Build, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
            Spacer(Modifier.height(DikoraTokens.spaceSmall))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun GearItemDetailsDialog(
    item: GearItem,
    kits: List<GearKit>,
    repository: GearRepository,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var confirmDelete by remember(item.id) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(item.name, modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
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
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Удалить предмет?") },
            text = {
                Text(if (kits.isEmpty()) "Предмет будет удалён из инвентаря. Это действие нельзя отменить."
                else "Предмет входит в ${kits.size} комплект(а): ${kits.joinToString { it.name }}. Он будет удалён из комплектов и инвентаря; фото удалится только если больше нигде не используется.")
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
    onSave: (GearDraft, Set<String>, Uri?) -> Unit
) {
    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var direction by remember(initial?.id) { mutableStateOf(initial?.direction ?: GearDirection.FISHING) }
    var category by remember(initial?.id) { mutableStateOf(initial?.category ?: GearCategory.RODS) }
    var brand by remember(initial?.id) { mutableStateOf(initial?.brand.orEmpty()) }
    var model by remember(initial?.id) { mutableStateOf(initial?.model.orEmpty()) }
    var condition by remember(initial?.id) { mutableStateOf(initial?.condition ?: GearCondition.GOOD) }
    var costText by remember(initial?.id) { mutableStateOf(initial?.cost?.let(::formatCost).orEmpty()) }
    var quantityText by remember(initial?.id) { mutableStateOf(initial?.quantity?.toString() ?: "1") }
    var description by remember(initial?.id) { mutableStateOf(initial?.description.orEmpty()) }
    var notes by remember(initial?.id) { mutableStateOf(initial?.notes.orEmpty()) }
    var purchasedAt by remember(initial?.id) { mutableStateOf(initial?.purchasedAt) }
    var showPurchaseDate by remember { mutableStateOf(false) }
    var photoUri by remember(initial?.id) { mutableStateOf<Uri?>(null) }
    var photoRemoved by remember(initial?.id) { mutableStateOf(false) }
    var selectedKitIds by remember(initial?.id) { mutableStateOf(initialKitIds) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) { photoUri = uri; photoRemoved = false }
    }
    val availableCategories = GearCategory.entries.filter { it.isAvailableFor(direction) }
    val parsedCost = costText.replace(',', '.').toDoubleOrNull()
    val quantity = quantityText.toIntOrNull()
    val valid = name.isNotBlank() && (costText.isBlank() || (parsedCost != null && parsedCost.isFinite() && parsedCost >= 0.0)) && quantity != null && quantity > 0

    AlertDialog(
        onDismissRequest = onDismiss,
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
                    TextButton(onClick = { photoPicker.launch("image/*") }) { Icon(Icons.Rounded.Image, null); Text(if (photoUri == null) "Выбрать фото" else "Заменить выбранное фото") }
                    if (initial?.photoFileName != null || photoUri != null) TextButton(onClick = { photoUri = null; photoRemoved = true }) { Text("Убрать") }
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
                        notes = notes
                    )
                    onSave(draft, selectedKitIds, photoUri)
                }
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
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
    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var selectedItemIds by remember(initial?.id) { mutableStateOf(initial?.itemIds?.toSet().orEmpty()) }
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
                if (items.isEmpty()) {
                    Text("Сначала добавь предметы в общий инвентарь.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else items.forEach { item ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = item.id in selectedItemIds, onCheckedChange = { checked ->
                            selectedItemIds = if (checked) selectedItemIds + item.id else selectedItemIds - item.id
                        })
                        Column {
                            Text(item.name, style = MaterialTheme.typography.bodyMedium)
                            Text(item.category.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = initial?.isBuiltIn == true || name.isNotBlank(),
                onClick = { onSave(GearKitDraft(initial?.id, initial?.name ?: name, selectedItemIds)) }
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
