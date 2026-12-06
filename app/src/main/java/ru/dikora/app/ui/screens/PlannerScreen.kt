package ru.dikora.app.ui.screens

import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.DikoraModuleHeader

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Schedule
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
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.PlaceLoadResult
import ru.dikora.app.data.PlaceRepository
import ru.dikora.app.data.gear.GearKit
import ru.dikora.app.data.gear.GearLoadResult
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.planner.PlannerChecklistEntry
import ru.dikora.app.data.planner.PlannerChecklistKind
import ru.dikora.app.data.planner.PlannerJournalLaunch
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.PlannerOutingSummary
import ru.dikora.app.data.planner.PlannerPlan
import ru.dikora.app.data.planner.PlannerPlanDraft
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.export.plannerExportRecord
import ru.dikora.app.ui.components.LocalExportButton
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.data.planner.PlannerTripType
import ru.dikora.app.data.planner.activePlannerGearItems
import ru.dikora.app.data.planner.filterPlannerPlans
import ru.dikora.app.data.planner.visiblePlannerOutings
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Date
import java.util.Locale

@Composable
fun PlannerScreen(
    repository: PlannerRepository,
    placeRepository: PlaceRepository,
    gearRepository: GearRepository,
    liveOutings: List<PlannerOutingSummary>,
    onBack: () -> Unit,
    onStartOuting: (PlannerJournalLaunch) -> Unit
) {
    var plans by remember(repository) { mutableStateOf<List<PlannerPlan>?>(null) }
    var loadError by remember(repository) { mutableStateOf<String?>(null) }
    var places by remember { mutableStateOf<List<PlaceEntry>>(emptyList()) }
    var placesError by remember { mutableStateOf<String?>(null) }
    var gearKits by remember { mutableStateOf<List<GearKit>>(emptyList()) }
    var gearItems by remember { mutableStateOf<List<ru.dikora.app.data.gear.GearItem>>(emptyList()) }
    var gearError by remember { mutableStateOf<String?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var editingPlan by remember { mutableStateOf<PlannerPlan?>(null) }
    var selectedPlanId by remember { mutableStateOf<String?>(null) }
    var deletingPlan by remember { mutableStateOf<PlannerPlan?>(null) }
    var startingPlan by remember { mutableStateOf<PlannerPlan?>(null) }
    var checklistEditor by remember { mutableStateOf<PlannerChecklistEntry?>(null) }
    var creatingChecklistKind by remember { mutableStateOf<PlannerChecklistKind?>(null) }
    var deletingChecklistEntry by remember { mutableStateOf<PlannerChecklistEntry?>(null) }
    var typeFilter by remember { mutableStateOf<PlannerTripType?>(null) }
    var statusFilter by remember { mutableStateOf<PlannerStatus?>(null) }
    var showStatusFilter by remember { mutableStateOf(false) }
    var calendarMode by remember { mutableStateOf(false) }
    var calendarMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedCalendarDate by remember { mutableStateOf(LocalDate.now()) }
    var mutationInProgress by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    suspend fun refresh() {
        val loaded = withContext(Dispatchers.IO) {
            repository.load() to placeRepository.loadPlaces() to gearRepository.load()
        }
        val plannerResult = loaded.first.first
        val placesResult = loaded.first.second
        when (plannerResult) {
            is PlannerLoadResult.Success -> { plans = plannerResult.plans; loadError = null }
            is PlannerLoadResult.Failure -> loadError = plannerResult.message
        }
        when (placesResult) {
            is PlaceLoadResult.Success -> { places = placesResult.places; placesError = null }
            is PlaceLoadResult.Failure -> { places = emptyList(); placesError = placesResult.message }
        }
        when (val result = loaded.second) {
            is GearLoadResult.Success -> { gearKits = result.snapshot.kits; gearItems = result.snapshot.items; gearError = null }
            is GearLoadResult.Failure -> { gearKits = emptyList(); gearItems = emptyList(); gearError = result.message }
        }
    }

    fun reload() { scope.launch { runCatching { refresh() }.onFailure { loadError = it.message ?: "Не удалось обновить Planner." } } }
    fun mutate(action: suspend () -> Unit, onSuccess: (() -> Unit)? = null) {
        if (mutationInProgress) return
        mutationInProgress = true
        scope.launch {
            try {
                action()
                refresh()
                onSuccess?.invoke()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                snackbar.showSnackbar(error.message ?: "Не удалось сохранить план.")
            } finally {
                mutationInProgress = false
            }
        }
    }

    LaunchedEffect(repository, placeRepository, gearRepository) {
        runCatching { refresh() }.onFailure { loadError = it.message ?: "Не удалось открыть Planner." }
    }
    val currentPlans = plans.orEmpty()
    val visible = filterPlannerPlans(currentPlans, typeFilter, statusFilter)
    val selectedPlan = currentPlans.singleOrNull { it.id == selectedPlanId }

    Column(Modifier.fillMaxSize()) {
        DikoraModuleHeader(
            title = "DIKORA PLANNER",
            subtitle = "Планы поездок и подготовка",
            icon = Icons.Rounded.CalendarMonth,
            onBack = onBack
        )
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            FilterChip(selected = typeFilter == null, onClick = { typeFilter = null }, label = { Text("Все типы") })
            PlannerTripType.entries.forEach { kind -> FilterChip(selected = typeFilter == kind, onClick = { typeFilter = if (typeFilter == kind) null else kind }, label = { Text(kind.label) }) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutter), verticalAlignment = Alignment.CenterVertically) {
            Text("Статус: ${statusFilter?.label ?: "любой"}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Box {
                TextButton(onClick = { showStatusFilter = true }) { Text("Фильтр") }
                DropdownMenu(expanded = showStatusFilter, onDismissRequest = { showStatusFilter = false }) {
                    DropdownMenuItem(text = { Text("Все статусы") }, onClick = { statusFilter = null; showStatusFilter = false })
                    PlannerStatus.entries.forEach { status -> DropdownMenuItem(text = { Text(status.label) }, onClick = { statusFilter = status; showStatusFilter = false }) }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutter), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            FilterChip(selected = !calendarMode, onClick = { calendarMode = false }, label = { Text("Список") })
            FilterChip(selected = calendarMode, onClick = { calendarMode = true }, label = { Text("Календарь") })
        }
        when {
            plans == null -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (loadError == null) CircularProgressIndicator() else Column(Modifier.padding(DikoraTokens.pageGutter)) {
                    Text(loadError.orEmpty(), color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = ::reload) { Text("Повторить") }
                }
            }
            else -> Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
                if (loadError != null || placesError != null || gearError != null) {
                    Text("${loadError ?: placesError ?: gearError}. Показаны последние доступные данные; исходные записи не перезаписаны.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 6.dp))
                }
                if (calendarMode) {
                    PlannerMonthCalendar(
                        month = calendarMonth,
                        plans = currentPlans.filter { (typeFilter == null || it.type == typeFilter) && (statusFilter == null || it.status == statusFilter) },
                        selectedDate = selectedCalendarDate,
                        onMonthChange = { month -> calendarMonth = month; selectedCalendarDate = month.atDay(1) },
                        onDateSelected = { selectedCalendarDate = it }
                    )
                    val dayPlans = currentPlans.filter { plan ->
                        (typeFilter == null || plan.type == typeFilter) && (statusFilter == null || plan.status == statusFilter) &&
                            Instant.ofEpochMilli(plan.startsAt).atZone(ZoneId.systemDefault()).toLocalDate() == selectedCalendarDate
                    }.sortedBy { it.startsAt }
                    Text(formatPlannerDay(selectedCalendarDate), modifier = Modifier.padding(top = 14.dp, bottom = 8.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (dayPlans.isEmpty()) PlannerEmptyState("На эту дату планов нет", "Выбери другой день или создай новый план.")
                    dayPlans.forEach { plan -> PlannerPlanCard(plan, places, liveOutings, repository, onOpen = { selectedPlanId = plan.id }); Spacer(Modifier.height(8.dp)) }
                } else {
                    Text("БЛИЖАЙШИЕ · ${visible.first.size}", modifier = Modifier.padding(top = 8.dp, bottom = 9.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    if (visible.first.isEmpty()) PlannerEmptyState("Планов впереди нет", "Создай план поездки, добавь комплект и собери чек-лист.")
                    visible.first.forEach { plan ->
                        PlannerPlanCard(plan, places, liveOutings, repository, onOpen = { selectedPlanId = plan.id })
                        Spacer(Modifier.height(9.dp))
                    }
                    Text("ПРОШЕДШИЕ · ${visible.second.size}", modifier = Modifier.padding(top = 15.dp, bottom = 9.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    if (visible.second.isEmpty() && visible.first.isEmpty()) PlannerEmptyState("История пока пуста", "Прошедшие планы останутся здесь.")
                    visible.second.forEach { plan ->
                        PlannerPlanCard(plan, places, liveOutings, repository, onOpen = { selectedPlanId = plan.id })
                        Spacer(Modifier.height(9.dp))
                    }
                }
                Spacer(Modifier.height(DikoraTokens.spaceSmall))
            }
        }
        Button(onClick = { editingPlan = null; showEditor = true }, enabled = plans != null && !mutationInProgress, modifier = Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutter, vertical = 10.dp).height(DikoraTokens.controlHeight), shape = DikoraTokens.controlRadius) {
            Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(7.dp)); Text("Создать план")
        }
        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.CenterHorizontally))
    }

    if (showEditor) {
        PlannerPlanEditorDialog(
            initial = editingPlan,
            places = places,
            kits = gearKits,
            initialStatus = editingPlan?.status ?: PlannerStatus.DRAFT,
            onDismiss = { showEditor = false },
            onSave = { draft ->
                var savedId: String? = null
                mutate({ savedId = repository.save(draft).getOrThrow().id }) {
                    showEditor = false
                    selectedPlanId = savedId
                }
            }
        )
    }
    selectedPlan?.takeIf { !showEditor }?.let { plan ->
        PlannerPlanDetailsDialog(
            plan = plan,
            places = places,
            kits = gearKits,
            items = gearItems,
            gearError = gearError,
            liveOutings = liveOutings,
            mutationInProgress = mutationInProgress,
            onDismiss = { selectedPlanId = null },
            onEdit = { editingPlan = plan; showEditor = true },
            onStatus = { status -> mutate({ repository.setStatus(plan.id, status).getOrThrow() }) },
            onStart = { startingPlan = plan },
            onDelete = { deletingPlan = plan },
            onAddEntry = { creatingChecklistKind = it },
            onToggleEntry = { entry, checked -> mutate({ repository.setChecklistCompleted(plan.id, entry.id, checked).getOrThrow() }) },
            onEditEntry = { checklistEditor = it },
            onDeleteEntry = { deletingChecklistEntry = it }
        )
    }
    creatingChecklistKind?.let { kind ->
        ChecklistEntryDialog(null, kind, onDismiss = { creatingChecklistKind = null }) { title ->
            mutate({ repository.addChecklistEntry(selectedPlanId ?: error("План не выбран."), title, kind).getOrThrow() }) { creatingChecklistKind = null }
        }
    }
    checklistEditor?.let { entry ->
        ChecklistEntryDialog(entry, entry.kind, onDismiss = { checklistEditor = null }) { title ->
            mutate({ repository.updateChecklistEntry(selectedPlanId ?: error("План не выбран."), entry.id, title, entry.isCompleted).getOrThrow() }) { checklistEditor = null }
        }
    }
    deletingChecklistEntry?.let { entry ->
        AlertDialog(
            onDismissRequest = { deletingChecklistEntry = null },
            title = { Text("Удалить пункт?") },
            text = { Text("«${entry.title}» будет удалён из чек-листа.") },
            confirmButton = { TextButton(onClick = { mutate({ repository.deleteChecklistEntry(selectedPlanId ?: error("План не выбран."), entry.id).getOrThrow() }) { deletingChecklistEntry = null } }) { Text("Удалить", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deletingChecklistEntry = null }) { Text("Отмена") } }
        )
    }
    startingPlan?.let { plan ->
        AlertDialog(
            onDismissRequest = { startingPlan = null },
            title = { Text("Создать фактический выезд?") },
            text = { Text("Planner не запускает выезд автоматически. Подтверди, чтобы открыть форму JOURNAL с названием, типом и местом плана «${plan.title}».") },
            confirmButton = {
                TextButton(onClick = {
                    val place = places.firstOrNull { it.id == plan.placeId }
                    val launch = PlannerJournalLaunch(plan.id, plan.title, plan.type, place?.id, place?.name)
                    startingPlan = null
                    onStartOuting(launch)
                }) { Text("Перейти к форме") }
            },
            dismissButton = { TextButton(onClick = { startingPlan = null }) { Text("Отмена") } }
        )
    }
    deletingPlan?.let { plan ->
        AlertDialog(
            onDismissRequest = { deletingPlan = null },
            title = { Text("Удалить план?") },
            text = { Text("План «${plan.title}» и его чек-лист будут удалены. Связанные фактические выезды JOURNAL останутся.") },
            confirmButton = { TextButton(onClick = { mutate({ repository.deletePlan(plan.id).getOrThrow() }) { deletingPlan = null; selectedPlanId = null } }) { Text("Удалить", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deletingPlan = null }) { Text("Отмена") } }
        )
    }
}

@Composable
private fun PlannerPlanCard(plan: PlannerPlan, places: List<PlaceEntry>, liveOutings: List<PlannerOutingSummary>, repository: PlannerRepository, onOpen: () -> Unit) {
    val placeName = plan.placeId?.let { id -> places.firstOrNull { it.id == id }?.name ?: "Место больше недоступно" }
    Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(15.dp)) {
            Column(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(plan.type.label.uppercase(Locale("ru")), modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                    Text(plan.status.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(plan.title, modifier = Modifier.padding(top = 5.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${formatPlannerDate(plan.startsAt)} · ${formatDuration(plan.durationMinutes)}", modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                placeName?.let { Text("⌖  $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                val outingCount = visiblePlannerOutings(plan, liveOutings).size
                if (outingCount > 0) Text("Фактических выездов: $outingCount", modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            LocalExportButton(
                request = ru.dikora.app.data.export.LocalExportRequest("PLANNER", "PLAN", plan.id, "PLANNER-${plan.title}")
            )
        }
    }
}

@Composable
private fun PlannerEmptyState(title: String, body: String) {
    Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(DikoraTokens.pageGutter), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.CalendarMonth, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
            Text(title, modifier = Modifier.padding(top = 7.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PlannerPlanDetailsDialog(
    plan: PlannerPlan,
    places: List<PlaceEntry>,
    kits: List<GearKit>,
    items: List<ru.dikora.app.data.gear.GearItem>,
    gearError: String?,
    liveOutings: List<PlannerOutingSummary>,
    mutationInProgress: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onStatus: (PlannerStatus) -> Unit,
    onStart: () -> Unit,
    onDelete: () -> Unit,
    onAddEntry: (PlannerChecklistKind) -> Unit,
    onToggleEntry: (PlannerChecklistEntry, Boolean) -> Unit,
    onEditEntry: (PlannerChecklistEntry) -> Unit,
    onDeleteEntry: (PlannerChecklistEntry) -> Unit
) {
    var showStatusMenu by remember { mutableStateOf(false) }
    val place = plan.placeId?.let { id -> places.firstOrNull { it.id == id } }
    val linkedOutings = visiblePlannerOutings(plan, liveOutings)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(plan.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("${plan.type.label} · ${plan.status.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        },
        text = {
            Column(Modifier.heightIn(max = 590.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Начало: ${formatPlannerDate(plan.startsAt)} · ${formatDuration(plan.durationMinutes)}", style = MaterialTheme.typography.bodyMedium)
                if (plan.placeId != null) Text("Место: ${place?.name ?: "Место больше недоступно"}", style = MaterialTheme.typography.bodyMedium, color = if (place == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                if (plan.goals.isNotBlank()) PlannerDetailLine("Цели", plan.goals)
                if (plan.notes.isNotBlank()) PlannerDetailLine("Заметки", plan.notes)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Статус", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                    Box {
                        TextButton(onClick = { showStatusMenu = true }, enabled = !mutationInProgress) { Text(plan.status.label) }
                        DropdownMenu(expanded = showStatusMenu, onDismissRequest = { showStatusMenu = false }) {
                            PlannerStatus.entries.forEach { status -> DropdownMenuItem(text = { Text(status.label) }, onClick = { showStatusMenu = false; if (status != plan.status) onStatus(status) }) }
                        }
                    }
                }
                Text("КОМПЛЕКТЫ GEAR · ${plan.gearKitIds.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                if (plan.gearKitIds.isEmpty()) Text("Комплекты не выбраны.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                plan.gearKitIds.forEach { kitId ->
                    val kit = kits.firstOrNull { it.id == kitId }
                    if (kit == null) Text("Комплект недоступен в GEAR", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else {
                        Text(kit.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        val activeItems = activePlannerGearItems(kit, items)
                        if (activeItems.isEmpty()) Text("В комплекте нет доступных предметов.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        activeItems.forEach { item -> Text("• ${item.name}", style = MaterialTheme.typography.bodySmall) }
                    }
                }
                gearError?.let { Text("GEAR сейчас недоступен: $it", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("ЧЕК-ЛИСТ · ${plan.checklist.count { it.isCompleted }}/${plan.checklist.size}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
                plan.checklist.forEach { entry ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = entry.isCompleted, enabled = !mutationInProgress, onCheckedChange = { onToggleEntry(entry, it) })
                        Column(Modifier.weight(1f)) {
                            Text(entry.title, style = MaterialTheme.typography.bodySmall, textDecoration = if (entry.isCompleted) androidx.compose.ui.text.style.TextDecoration.LineThrough else null)
                            Text(if (entry.kind == PlannerChecklistKind.TASK) "Задача" else "Необходимая вещь", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onEditEntry(entry) }, enabled = !mutationInProgress) { Icon(Icons.Rounded.Edit, "Изменить пункт") }
                        IconButton(onClick = { onDeleteEntry(entry) }, enabled = !mutationInProgress) { Icon(Icons.Rounded.DeleteOutline, "Удалить пункт", tint = MaterialTheme.colorScheme.error) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    TextButton(onClick = { onAddEntry(PlannerChecklistKind.TASK) }, enabled = !mutationInProgress) { Icon(Icons.Rounded.Add, null); Text("Задача") }
                    TextButton(onClick = { onAddEntry(PlannerChecklistKind.REQUIRED_ITEM) }, enabled = !mutationInProgress) { Icon(Icons.Rounded.Add, null); Text("Вещь") }
                }
                Text("ФАКТИЧЕСКИЕ ВЫЕЗДЫ · ${linkedOutings.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                if (linkedOutings.isEmpty()) Text("Связанных действующих выездов нет.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                linkedOutings.forEach { outing -> Text("• ${outing.title} · ${formatPlannerDate(outing.startedAt)} · ${outing.status}", style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = onStart, enabled = !mutationInProgress) { Icon(Icons.Rounded.PlayArrow, null); Text("Начать выезд") }
                TextButton(onClick = onDismiss) { Text("Закрыть") }
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDelete, enabled = !mutationInProgress) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onEdit, enabled = !mutationInProgress) { Text("Изменить") }
            }
        }
    )
}

@Composable
private fun PlannerMonthCalendar(
    month: YearMonth,
    plans: List<PlannerPlan>,
    selectedDate: LocalDate,
    onMonthChange: (YearMonth) -> Unit,
    onDateSelected: (LocalDate) -> Unit
) {
    val firstDay = month.atDay(1)
    val mondayOffset = firstDay.dayOfWeek.value - 1
    val calendarCells: List<LocalDate?> = List(mondayOffset) { null } + (1..month.lengthOfMonth()).map(month::atDay)
    val plansByDate = plans.groupBy { Instant.ofEpochMilli(it.startsAt).atZone(ZoneId.systemDefault()).toLocalDate() }
    Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onMonthChange(month.minusMonths(1)) }) { Icon(Icons.Rounded.ChevronLeft, "Предыдущий месяц") }
                Text(
                    SimpleDateFormat("LLLL yyyy", Locale("ru")).format(Date(firstDay.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli())),
                    modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold
                )
                IconButton(onClick = { onMonthChange(month.plusMonths(1)) }) { Icon(Icons.Rounded.ChevronRight, "Следующий месяц") }
            }
            Row(Modifier.fillMaxWidth()) {
                listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс").forEach { day ->
                    Text(day, modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
            calendarCells.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth()) {
                    week.forEach { date ->
                        if (date == null) {
                            Box(Modifier.weight(1f).height(42.dp))
                        } else {
                            val isSelected = date == selectedDate
                            val hasPlans = plansByDate[date].orEmpty().isNotEmpty()
                            Surface(
                                onClick = { onDateSelected(date) },
                                modifier = Modifier.weight(1f).padding(2.dp),
                                shape = CircleShape,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
                            ) {
                                Column(Modifier.height(42.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                    Text(date.dayOfMonth.toString(), color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodySmall)
                                    if (hasPlans) Text("•", color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall, lineHeight = 8.sp)
                                }
                            }
                        }
                    }
                    repeat((7 - week.size).coerceAtLeast(0)) { Box(Modifier.weight(1f).height(42.dp)) }
                }
            }
        }
    }
}

@Composable
private fun PlannerDetailLine(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlannerPlanEditorDialog(
    initial: PlannerPlan?,
    places: List<PlaceEntry>,
    kits: List<GearKit>,
    initialStatus: PlannerStatus,
    onDismiss: () -> Unit,
    onSave: (PlannerPlanDraft) -> Unit
) {
    var title by remember(initial?.id) { mutableStateOf(initial?.title.orEmpty()) }
    var type by remember(initial?.id) { mutableStateOf(initial?.type ?: PlannerTripType.FISHING) }
    var startsAt by remember(initial?.id) { mutableStateOf(initial?.startsAt ?: System.currentTimeMillis()) }
    var durationHours by remember(initial?.id) { mutableStateOf(((initial?.durationMinutes ?: 240) / 60).coerceAtLeast(1).toString()) }
    var placeId by remember(initial?.id) { mutableStateOf(initial?.placeId) }
    var notes by remember(initial?.id) { mutableStateOf(initial?.notes.orEmpty()) }
    var goals by remember(initial?.id) { mutableStateOf(initial?.goals.orEmpty()) }
    var status by remember(initial?.id) { mutableStateOf(initialStatus) }
    var selectedKitIds by remember(initial?.id) { mutableStateOf(initial?.gearKitIds?.toSet().orEmpty()) }
    var showPlaceMenu by remember { mutableStateOf(false) }
    var showStatusMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    val parsedHours = durationHours.toIntOrNull()
    val valid = title.isNotBlank() && parsedHours != null && parsedHours in 1..8760

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Новый план" else "Редактировать план", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 590.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Название *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlannerTripType.entries.forEach { option -> FilterChip(selected = type == option, onClick = { type = option }, label = { Text(option.label) }) }
                }
                OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth(), shape = DikoraTokens.controlRadius) {
                    Icon(Icons.Rounded.CalendarMonth, null); Spacer(Modifier.width(6.dp)); Text(formatPlannerDate(startsAt))
                }
                OutlinedButton(onClick = { showTimePicker = true }, modifier = Modifier.fillMaxWidth(), shape = DikoraTokens.controlRadius) {
                    Icon(Icons.Rounded.Schedule, null); Spacer(Modifier.width(6.dp)); Text("Изменить время")
                }
                OutlinedTextField(value = durationHours, onValueChange = { durationHours = it.filter(Char::isDigit).take(5) }, label = { Text("Продолжительность, часов") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                Box {
                    OutlinedButton(onClick = { showPlaceMenu = true }, modifier = Modifier.fillMaxWidth(), shape = DikoraTokens.controlRadius) {
                        Icon(Icons.Rounded.Place, null); Spacer(Modifier.width(6.dp)); Text(placeId?.let { id -> places.firstOrNull { it.id == id }?.name ?: "Место недоступно" } ?: "Выбрать место (необязательно)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    DropdownMenu(expanded = showPlaceMenu, onDismissRequest = { showPlaceMenu = false }) {
                        DropdownMenuItem(text = { Text("Без места") }, onClick = { placeId = null; showPlaceMenu = false })
                        places.forEach { place -> DropdownMenuItem(text = { Text(place.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }, onClick = { placeId = place.id; showPlaceMenu = false }) }
                    }
                }
                OutlinedTextField(value = goals, onValueChange = { goals = it }, label = { Text("Цели") }, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 3)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Заметки") }, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 3)
                Box {
                    OutlinedButton(onClick = { showStatusMenu = true }, modifier = Modifier.fillMaxWidth(), shape = DikoraTokens.controlRadius) { Text("Статус: ${status.label}") }
                    DropdownMenu(expanded = showStatusMenu, onDismissRequest = { showStatusMenu = false }) {
                        PlannerStatus.entries.forEach { option -> DropdownMenuItem(text = { Text(option.label) }, onClick = { status = option; showStatusMenu = false }) }
                    }
                }
                Text("Комплекты GEAR", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                if (kits.isEmpty()) Text("Доступных комплектов GEAR нет.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                kits.forEach { kit ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = kit.id in selectedKitIds, onCheckedChange = { checked -> selectedKitIds = if (checked) selectedKitIds + kit.id else selectedKitIds - kit.id })
                        Text("${kit.name} · ${kit.itemIds.size} предметов", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                onSave(PlannerPlanDraft(
                    id = initial?.id, title = title, type = type, startsAt = startsAt,
                    durationMinutes = (parsedHours ?: 1) * 60, placeId = placeId,
                    notes = notes, goals = goals, status = status, gearKitIds = selectedKitIds,
                    checklist = initial?.checklist.orEmpty()
                ))
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
    if (showDatePicker) {
        val localDate = Instant.ofEpochMilli(startsAt).atZone(ZoneId.systemDefault()).toLocalDate()
        val state = rememberDatePickerState(initialSelectedDateMillis = localDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = { TextButton(onClick = {
                state.selectedDateMillis?.let { selected ->
                    val day = Instant.ofEpochMilli(selected).atZone(ZoneOffset.UTC).toLocalDate()
                    val time = Instant.ofEpochMilli(startsAt).atZone(ZoneId.systemDefault()).toLocalTime()
                    startsAt = LocalDateTime.of(day, time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                }
                showDatePicker = false
            }) { Text("Готово") } },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Отмена") } }
        ) { DatePicker(state = state) }
    }
    if (showTimePicker) {
        val time = Instant.ofEpochMilli(startsAt).atZone(ZoneId.systemDefault()).toLocalTime()
        val state = rememberTimePickerState(initialHour = time.hour, initialMinute = time.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { showTimePicker = false }, title = { Text("Время начала") }, text = { TimePicker(state = state) },
            confirmButton = { TextButton(onClick = {
                val date = Instant.ofEpochMilli(startsAt).atZone(ZoneId.systemDefault()).toLocalDate()
                startsAt = LocalDateTime.of(date, java.time.LocalTime.of(state.hour, state.minute)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                showTimePicker = false
            }) { Text("Готово") } },
            dismissButton = { TextButton(onClick = { showTimePicker = false }) { Text("Отмена") } }
        )
    }
}

@Composable
private fun ChecklistEntryDialog(initial: PlannerChecklistEntry?, kind: PlannerChecklistKind, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var title by remember(initial?.id) { mutableStateOf(initial?.title.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) if (kind == PlannerChecklistKind.TASK) "Новая задача" else "Нужная вещь" else "Изменить пункт") },
        text = { OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Название") }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { TextButton(enabled = title.isNotBlank(), onClick = { onSave(title.trim()) }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

private fun formatPlannerDate(millis: Long): String = SimpleDateFormat("EEE, d MMM yyyy · HH:mm", Locale("ru")).format(Date(millis))
private fun formatPlannerDay(date: LocalDate): String = SimpleDateFormat("EEEE, d MMMM yyyy", Locale("ru")).format(Date(date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()))
private fun formatDuration(minutes: Int): String = if (minutes % 60 == 0) "${minutes / 60} ч" else "${minutes / 60} ч ${minutes % 60} мин"
