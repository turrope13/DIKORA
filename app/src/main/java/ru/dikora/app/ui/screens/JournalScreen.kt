package ru.dikora.app.ui.screens

import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.DikoraPageHeading
import ru.dikora.app.ui.theme.DikoraSecondaryButton

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Image
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Water
import androidx.compose.material.icons.rounded.Terrain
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.PlaceLinkChange
import ru.dikora.app.data.PlaceLoadResult
import ru.dikora.app.data.PlaceRepository
import ru.dikora.app.data.PlaceVisitLoadResult
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.gear.GearLoadResult
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.journal.HuntOutcome
import ru.dikora.app.data.journal.InternalJournalPhotoStore
import ru.dikora.app.data.journal.JournalEventDraft
import ru.dikora.app.data.journal.JournalEventEntity
import ru.dikora.app.data.journal.JournalEventType
import ru.dikora.app.data.journal.JournalEventWithPhotos
import ru.dikora.app.data.journal.JournalGearListResult
import ru.dikora.app.data.journal.JournalGearRepository
import ru.dikora.app.data.journal.JournalGearSelection
import ru.dikora.app.data.journal.JournalPhotoEntity
import ru.dikora.app.data.journal.JournalRepository
import ru.dikora.app.data.export.prepareJournalExport
import ru.dikora.app.ui.components.LocalExportButton
import ru.dikora.app.data.journal.OutingEntity
import ru.dikora.app.data.journal.OutingKind
import ru.dikora.app.data.journal.OutingStatus
import ru.dikora.app.data.planner.PlannerJournalLaunch
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private typealias JournalAction = suspend () -> Unit

@Composable
fun JournalScreen(
    repository: JournalRepository,
    gearRepository: GearRepository,
    journalGearRepository: JournalGearRepository,
    placeRepository: PlaceRepository,
    placeVisitStore: PlaceVisitStore,
    initialOutingId: String? = null,
    onInitialOutingConsumed: () -> Unit = {},
    plannerLaunch: PlannerJournalLaunch? = null,
    onPlannerLaunchConsumed: () -> Unit = {},
    onPlannerOutingCreated: suspend (String, String) -> Result<Unit> = { _, _ -> Result.success(Unit) }
) {
    val outings by repository.observeOutings().collectAsState(initial = emptyList())
    val savedPlacesResult = remember(placeRepository) { placeRepository.loadPlaces() }
    val savedPlaces = (savedPlacesResult as? PlaceLoadResult.Success)?.places.orEmpty()
    var selectedOutingId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(initialOutingId) {
        if (initialOutingId != null) {
            selectedOutingId = initialOutingId
            onInitialOutingConsumed()
        }
    }
    val openOuting by repository.observeOpenOuting().collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var gearRecordsResult by remember(journalGearRepository) { mutableStateOf<JournalGearListResult?>(null) }
    LaunchedEffect(journalGearRepository) {
        gearRecordsResult = withContext(Dispatchers.IO) { journalGearRepository.loadAll() }
    }
    val reloadGearHistory: () -> Unit = {
        scope.launch { gearRecordsResult = withContext(Dispatchers.IO) { journalGearRepository.loadAll() } }
        Unit
    }
    val updateGearHistory: (String, JournalGearSelection?) -> Unit = { outingId, selection ->
        val current = (gearRecordsResult as? JournalGearListResult.Success)?.records.orEmpty()
        val updated = if (selection == null) current - outingId else current + (outingId to selection)
        gearRecordsResult = JournalGearListResult.Success(updated)
    }
    var selectedKind by remember { mutableStateOf(OutingKind.FISHING) }
    var showStartForm by remember { mutableStateOf(false) }
    var plannerLaunchForForm by remember { mutableStateOf<PlannerJournalLaunch?>(null) }
    LaunchedEffect(plannerLaunch?.planId) {
        plannerLaunch?.let { launch ->
            plannerLaunchForForm = launch
            selectedKind = launch.type.toJournalKind()
            showStartForm = true
            onPlannerLaunchConsumed()
        }
    }

    val perform: (JournalAction, (() -> Unit)?) -> Unit = { action, onSuccess ->
        scope.launch {
            try {
                action()
                onSuccess?.invoke()
            } catch (error: Exception) {
                snackbar.showSnackbar(error.message ?: "Не удалось сохранить изменения.")
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (selectedOutingId == null) {
            JournalListScreen(
                repository = repository,
                journalGearRepository = journalGearRepository,
                outings = outings,
                openOuting = openOuting,
                gearRecords = (gearRecordsResult as? JournalGearListResult.Success)?.records.orEmpty(),
                gearLoadError = (gearRecordsResult as? JournalGearListResult.Failure)?.message,
                onReloadGear = reloadGearHistory,
                selectedKind = selectedKind,
                onKindSelected = { selectedKind = it },
                onStart = { showStartForm = true },
                onOpen = { selectedOutingId = it.id },
                onPauseResume = { outing ->
                    perform({
                        if (outing.status == OutingStatus.ACTIVE) repository.pauseOuting(outing.id)
                        else repository.resumeOuting(outing.id)
                    }, null)
                },
                onComplete = { outing ->
                    selectedOutingId = outing.id
                }
            )
        } else {
            JournalDetailScreen(
                outingId = selectedOutingId!!,
                repository = repository,
                gearRepository = gearRepository,
                journalGearRepository = journalGearRepository,
                gearRecordsResult = gearRecordsResult,
                onReloadGear = reloadGearHistory,
                onGearSaved = updateGearHistory,
                savedPlaces = savedPlaces,
                placeVisitStore = placeVisitStore,
                onBack = { selectedOutingId = null },
                perform = perform
            )
        }

        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.BottomCenter))
    }

    if (showStartForm) {
        OutingFormDialog(
            initial = null,
            defaultKind = selectedKind,
            savedPlaces = savedPlaces,
            initialPlaceId = plannerLaunchForForm?.placeId,
            initialLinkKnown = true,
            prefill = plannerLaunchForForm,
            onDismiss = { showStartForm = false; plannerLaunchForForm = null },
            onSave = { values ->
                perform({
                    val outing = repository.startOuting(values.kind, values.title, values.startedAt, values.place, values.note, values.savedPlaceId)
                    plannerLaunchForForm?.let { launch ->
                        val linked = onPlannerOutingCreated(launch.planId, outing.id)
                        if (linked.isFailure) snackbar.showSnackbar("Выезд создан, но связь с планом не сохранилась: ${linked.exceptionOrNull()?.message ?: "ошибка записи"}")
                    }
                    selectedOutingId = outing.id
                }) { showStartForm = false; plannerLaunchForForm = null }
            }
        )
    }
}

@Composable
private fun JournalListScreen(
    repository: JournalRepository,
    journalGearRepository: JournalGearRepository,
    outings: List<OutingEntity>,
    openOuting: OutingEntity?,
    gearRecords: Map<String, JournalGearSelection>,
    gearLoadError: String?,
    onReloadGear: () -> Unit,
    selectedKind: OutingKind,
    onKindSelected: (OutingKind) -> Unit,
    onStart: () -> Unit,
    onOpen: (OutingEntity) -> Unit,
    onPauseResume: (OutingEntity) -> Unit,
    onComplete: (OutingEntity) -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
        DikoraPageHeading("Мои выезды", "Локальный дневник рыбалки и охоты", modifier = Modifier.padding(top = DikoraTokens.spaceTight))
        gearLoadError?.let { message ->
            Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(message, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = onReloadGear) { Text("Повторить") }
                }
            }
            Spacer(Modifier.height(DikoraTokens.spaceSmall))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            OutingKind.entries.forEach { kind ->
                FilterChip(
                    selected = selectedKind == kind,
                    onClick = { onKindSelected(kind) },
                    label = { Text(kind.label) },
                    leadingIcon = if (selectedKind == kind) ({ Icon(kindIcon(kind), null, Modifier.size(18.dp)) }) else null
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        openOuting?.let { outing ->
            ActiveOutingCard(
                outing = outing,
                gear = gearRecords[outing.id],
                onOpen = { onOpen(outing) },
                onPauseResume = { onPauseResume(outing) },
                onFinish = { onComplete(outing) }
            )
            Spacer(Modifier.height(16.dp))
        }

        Button(
            onClick = onStart,
            enabled = openOuting == null,
            modifier = Modifier.fillMaxWidth().height(DikoraTokens.controlHeight),
            shape = DikoraTokens.controlRadius
        ) {
            Icon(Icons.Rounded.Add, null)
            Spacer(Modifier.width(8.dp))
            Text(if (openOuting == null) "Начать выезд" else "Сначала заверши текущий выезд", fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(DikoraTokens.pageGutter))

        val visible = outings.filter { it.kind == selectedKind }
        Text("${selectedKind.label.uppercase(Locale("ru"))} · ${visible.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.1.sp)
        Spacer(Modifier.height(DikoraTokens.spaceSmall))
        if (visible.isEmpty()) {
            JournalEmptyState(selectedKind)
        } else {
            visible.forEach { outing ->
                OutingListCard(outing, gearRecords[outing.id], repository, journalGearRepository, onOpen = { onOpen(outing) })
                Spacer(Modifier.height(DikoraTokens.spaceSmall))
            }
        }
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun ActiveOutingCard(
    outing: OutingEntity,
    gear: JournalGearSelection?,
    onOpen: () -> Unit,
    onPauseResume: () -> Unit,
    onFinish: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Card(shape = DikoraTokens.cardRadiusLarge, colors = CardDefaults.cardColors(containerColor = colors.primaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(kindIcon(outing.kind), null, tint = colors.onPrimaryContainer)
                Text(
                    if (outing.status == OutingStatus.PAUSED) "  ВЫЕЗД НА ПАУЗЕ" else "  АКТИВНЫЙ ВЫЕЗД",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onPrimaryContainer,
                    letterSpacing = 1.2.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(outing.title, style = MaterialTheme.typography.titleLarge, color = colors.onPrimaryContainer, fontWeight = FontWeight.Bold)
            Text("${outing.kind.label} · ${formatDateTime(outing.startedAt)}", color = colors.onPrimaryContainer.copy(alpha = 0.82f), style = MaterialTheme.typography.bodySmall)
            outing.place?.let { Text("⌖  $it", color = colors.onPrimaryContainer.copy(alpha = 0.82f), style = MaterialTheme.typography.bodySmall) }
            gearSummary(gear)?.let { summary ->
                Text(
                    summary,
                    color = colors.onPrimaryContainer.copy(alpha = 0.82f),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onPauseResume, shape = DikoraTokens.controlRadius) {
                    Icon(if (outing.status == OutingStatus.ACTIVE) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null)
                    Spacer(Modifier.width(4.dp))
                    Text(if (outing.status == OutingStatus.ACTIVE) "Пауза" else "Продолжить")
                }
                OutlinedButton(onClick = onOpen, shape = DikoraTokens.controlRadius) { Text("Подробнее") }
                TextButton(onClick = onFinish) { Text("Завершить", color = colors.onPrimaryContainer) }
            }
        }
    }
}

@Composable
private fun OutingListCard(
    outing: OutingEntity,
    gear: JournalGearSelection?,
    repository: JournalRepository,
    journalGearRepository: JournalGearRepository,
    onOpen: () -> Unit
) {
    Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column {
            Row(Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius), contentAlignment = Alignment.Center) {
                    Icon(kindIcon(outing.kind), null, tint = MaterialTheme.colorScheme.primary)
                }
                Column(Modifier.padding(start = 13.dp).weight(1f)) {
                    Text(outing.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${formatDateTime(outing.startedAt)}${outing.place?.let { " · $it" } ?: ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    gearSummary(gear)?.let { summary ->
                        Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                Text(outing.status.label, style = MaterialTheme.typography.labelSmall, color = if (outing.status == OutingStatus.COMPLETED) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary)
            }
            LocalExportButton(
                request = ru.dikora.app.data.export.LocalExportRequest("JOURNAL", "OUTING", outing.id, "JOURNAL-${outing.title}")
            )
        }
    }
}

@Composable
private fun JournalEmptyState(kind: OutingKind) {
    Card(shape = DikoraTokens.cardRadiusLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(kindIcon(kind), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
            Spacer(Modifier.height(12.dp))
            Text("Записей пока нет", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("Начни выезд, чтобы сохранить его ход и результат.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun JournalDetailScreen(
    outingId: String,
    repository: JournalRepository,
    gearRepository: GearRepository,
    journalGearRepository: JournalGearRepository,
    gearRecordsResult: JournalGearListResult?,
    onReloadGear: () -> Unit,
    onGearSaved: (String, JournalGearSelection?) -> Unit,
    savedPlaces: List<PlaceEntry>,
    placeVisitStore: PlaceVisitStore,
    onBack: () -> Unit,
    perform: (JournalAction, (() -> Unit)?) -> Unit
) {
    val detail by repository.observeOutingWithEvents(outingId).collectAsState(initial = null)
    var editingOuting by remember { mutableStateOf(false) }
    var showFinish by remember { mutableStateOf(false) }
    var showDeleteOuting by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<JournalEventEntity?>(null) }
    var creatingEvent by remember { mutableStateOf(false) }
    var deletingEvent by remember { mutableStateOf<JournalEventEntity?>(null) }
    var viewingPhoto by remember { mutableStateOf<JournalPhotoEntity?>(null) }
    var showGearPicker by remember { mutableStateOf(false) }
    var gearCatalogResult by remember { mutableStateOf<GearLoadResult?>(null) }
    var gearCatalogLoading by remember { mutableStateOf(false) }
    var gearCatalogRetry by remember { mutableLongStateOf(0L) }
    var savingGear by remember { mutableStateOf(false) }
    val gearSelection = (gearRecordsResult as? JournalGearListResult.Success)?.records?.get(outingId)

    LaunchedEffect(showGearPicker, gearRepository, gearCatalogRetry) {
        if (showGearPicker) {
            gearCatalogLoading = true
            gearCatalogResult = try {
                withContext(Dispatchers.IO) { gearRepository.load() }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                GearLoadResult.Failure(error.message ?: "Не удалось открыть инвентарь DIKORA GEAR.")
            } finally {
                gearCatalogLoading = false
            }
        }
    }

    val outing = detail?.outing
    val outingLinkResult = remember(outing?.id, outing?.updatedAt, placeVisitStore) {
        outing?.let { current ->
            when (val loaded = placeVisitStore.load()) {
                is PlaceVisitLoadResult.Success -> Pair(true, placeVisitStore.effectivePlaceId(loaded.links, current.id, current.updatedAt))
                is PlaceVisitLoadResult.Failure -> Pair(false, null)
            }
        }
    }
    if (outing == null) {
        Column(Modifier.fillMaxSize().padding(DikoraTokens.pageGutter)) {
            TextButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, null); Text("  К дневнику") }
            Text("Запись не найдена.", style = MaterialTheme.typography.titleMedium)
        }
        return
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
        Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, null); Text("  Дневник") }
            Spacer(Modifier.weight(1f))
            Text(outing.status.label.uppercase(Locale("ru")), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
        Text(outing.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("${outing.kind.label} · ${formatDateTime(outing.startedAt)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LocalExportButton(
            request = ru.dikora.app.data.export.LocalExportRequest("JOURNAL", "OUTING", outing.id, "JOURNAL-${outing.title}")
        )
        outing.place?.let { DetailLine(Icons.Rounded.Place, it) }
        outing.note?.let { DetailLine(Icons.Rounded.Edit, it) }
        outing.completedAt?.let { DetailLine(Icons.Rounded.CheckCircle, "Завершён ${formatDateTime(it)}") }
        outing.finalComment?.let {
            Spacer(Modifier.height(8.dp))
            Text("ИТОГ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.1.sp)
            Text(it, style = MaterialTheme.typography.bodyLarge)
        }
        Spacer(Modifier.height(14.dp))
        JournalGearSection(
            selection = gearSelection,
            loading = gearRecordsResult == null,
            loadError = (gearRecordsResult as? JournalGearListResult.Failure)?.message,
            editable = outing.status != OutingStatus.COMPLETED,
            onChoose = { showGearPicker = true },
            onRetry = onReloadGear
        )
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { editingOuting = true }, modifier = Modifier.weight(1f), shape = DikoraTokens.controlRadius) {
                Icon(Icons.Rounded.Edit, null); Spacer(Modifier.width(5.dp)); Text("Редактировать")
            }
            if (outing.status == OutingStatus.ACTIVE) {
                OutlinedButton(onClick = { perform({ repository.pauseOuting(outing.id) }, null) }, shape = DikoraTokens.controlRadius) { Icon(Icons.Rounded.Pause, null); Text("Пауза") }
            } else if (outing.status == OutingStatus.PAUSED) {
                OutlinedButton(onClick = { perform({ repository.resumeOuting(outing.id) }, null) }, shape = DikoraTokens.controlRadius) { Icon(Icons.Rounded.PlayArrow, null); Text("Продолжить") }
            }
        }
        if (outing.status != OutingStatus.COMPLETED) {
            Button(onClick = { creatingEvent = true }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(DikoraTokens.controlHeight), shape = DikoraTokens.controlRadius) {
                Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(7.dp)); Text("Добавить событие")
            }
            DikoraSecondaryButton(onClick = { showFinish = true }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Icon(Icons.Rounded.CheckCircle, null); Spacer(Modifier.width(7.dp)); Text("Завершить выезд")
            }
        }
        Spacer(Modifier.height(22.dp))
        Text("ХРОНОЛОГИЯ · ${detail?.events?.size ?: 0}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.1.sp)
        Spacer(Modifier.height(DikoraTokens.spaceSmall))
        if (detail?.events.isNullOrEmpty()) {
            Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Text("События выезда появятся здесь. Добавляй заметки, результаты и фотографии.", modifier = Modifier.padding(18.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            detail!!.events.forEach { eventWithPhotos ->
                JournalEventCard(
                    item = eventWithPhotos,
                    onEdit = { editingEvent = eventWithPhotos.event },
                    onDelete = { deletingEvent = eventWithPhotos.event },
                    onPhotoClick = { viewingPhoto = it }
                )
                Spacer(Modifier.height(DikoraTokens.spaceSmall))
            }
        }
        Spacer(Modifier.height(DikoraTokens.pageGutter))
        TextButton(onClick = { showDeleteOuting = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error)
            Text("  Удалить выезд", color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(DikoraTokens.pageGutter))
    }

    if (editingOuting) OutingFormDialog(
        initial = outing,
        defaultKind = outing.kind,
        savedPlaces = savedPlaces,
        initialPlaceId = outingLinkResult?.second,
        initialLinkKnown = outingLinkResult?.first == true,
        onDismiss = { editingOuting = false },
        onSave = { values ->
            perform({ repository.updateOuting(outing.id, values.kind, values.title, values.startedAt, values.place, values.note, values.finalComment, values.placeLinkChange) }) { editingOuting = false }
        },
        onAutoSave = { values ->
            perform({ repository.updateOuting(outing.id, values.kind, values.title, values.startedAt, values.place, values.note, values.finalComment, values.placeLinkChange) }, null)
        }
    )
    if (showFinish) FinishOutingDialog(outing.finalComment.orEmpty(), onDismiss = { showFinish = false }) { comment ->
        perform({ repository.completeOuting(outing.id, comment) }) { showFinish = false }
    }
    if (showDeleteOuting) ConfirmDeleteDialog(
        title = "Удалить выезд?",
        body = "Выезд, события и связанные фотографии будут удалены с устройства. Это действие нельзя отменить.",
        onDismiss = { showDeleteOuting = false }
    ) {
        perform({
            repository.deleteOuting(outing.id)
            journalGearRepository.removeOuting(outing.id).getOrElse { cleanupError ->
                throw IllegalStateException(
                    "Выезд удалён, но не удалось очистить его локальную связь со снаряжением: ${cleanupError.message}"
                )
            }
            onGearSaved(outing.id, null)
        }) { showDeleteOuting = false; onBack() }
    }
    if (creatingEvent || editingEvent != null) {
        EventEditorDialog(
            kind = outing.kind,
            event = editingEvent,
            existingPhotoCount = detail?.events?.firstOrNull { it.event.id == editingEvent?.id }?.photos?.size ?: 0,
            onDismiss = { creatingEvent = false; editingEvent = null }
        ) { draft, photoUris ->
            val existing = editingEvent
            if (existing == null) {
                perform({ repository.addEvent(outing.id, draft, photoUris) }) { creatingEvent = false }
            } else {
                val updated = draft.toEntity(existing)
                perform({ repository.updateEvent(updated, photoUris) }) { editingEvent = null }
            }
        }
    }
    deletingEvent?.let { event ->
        ConfirmDeleteDialog(
            title = "Удалить событие?",
            body = "Событие и прикреплённые к нему фотографии будут удалены.",
            onDismiss = { deletingEvent = null }
        ) { perform({ repository.deleteEvent(event.id) }) { deletingEvent = null } }
    }
    viewingPhoto?.let { photo ->
        val context = LocalContext.current
        val store = remember(context) { InternalJournalPhotoStore(context) }
        PhotoViewerDialog(store.file(photo.localFileName), onDismiss = { viewingPhoto = null })
    }
    if (showGearPicker) {
        JournalGearPickerDialog(
            current = gearSelection,
            catalogResult = gearCatalogResult,
            loading = gearCatalogLoading,
            saving = savingGear,
            onRetry = { gearCatalogRetry++ },
            onDismiss = { if (!savingGear) showGearPicker = false },
            onSave = { selectedItemIds, selectedKitId ->
                val catalog = (gearCatalogResult as? GearLoadResult.Success)?.snapshot
                if (catalog != null && !savingGear) {
                    savingGear = true
                    perform({
                        try {
                            val saved = journalGearRepository.saveSelection(
                                outingId = outing.id,
                                selectedItemIds = selectedItemIds,
                                selectedKitId = selectedKitId,
                                catalog = catalog
                            ).getOrThrow()
                            onGearSaved(outing.id, saved)
                        } finally {
                            savingGear = false
                        }
                    }) { showGearPicker = false }
                }
            }
        )
    }
}

@Composable
private fun JournalGearSection(
    selection: JournalGearSelection?,
    loading: Boolean,
    loadError: String?,
    editable: Boolean,
    onChoose: () -> Unit,
    onRetry: () -> Unit
) {
    Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("СНАРЯЖЕНИЕ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.1.sp)
            Spacer(Modifier.height(8.dp))
            when {
                loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text("  Загружаем историю снаряжения…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                loadError != null -> {
                    Text(loadError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = onRetry) { Text("Повторить загрузку") }
                }
                selection == null -> Text(
                    "Снаряжение не выбрано. Это необязательно — выезд можно продолжить без него.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                else -> {
                    selection.kit?.let { kit ->
                        Text("Комплект: ${kit.name}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        if (kit.items.isEmpty()) {
                            Text("В комплекте не было предметов.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            kit.items.forEach { item -> JournalGearItemLine(item, prefix = "В комплекте") }
                        }
                    }
                    val kitItemIds = selection.kit?.items?.mapTo(mutableSetOf()) { it.id }.orEmpty()
                    selection.items.filterNot { it.id in kitItemIds }
                        .forEach { item -> JournalGearItemLine(item, prefix = "Предмет") }
                }
            }
            if (editable && loadError == null && !loading) {
                OutlinedButton(
                    onClick = onChoose,
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    shape = DikoraTokens.controlRadius
                ) {
                    Text(if (selection == null) "Добавить снаряжение" else "Изменить снаряжение")
                }
            }
        }
    }
}

@Composable
private fun JournalGearItemLine(item: ru.dikora.app.data.journal.JournalGearItemSnapshot, prefix: String) {
    Text(
        "$prefix · ${item.name} · ${item.category} · ${item.brandModel}",
        modifier = Modifier.padding(top = 4.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun JournalGearPickerDialog(
    current: JournalGearSelection?,
    catalogResult: GearLoadResult?,
    loading: Boolean,
    saving: Boolean,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (Set<String>, String?) -> Unit
) {
    var selectedItemIds by remember(current) { mutableStateOf(current?.items?.map { it.id }?.toSet().orEmpty()) }
    var selectedKitId by remember(current) { mutableStateOf(current?.kit?.id) }
    var query by remember { mutableStateOf("") }
    val catalog = (catalogResult as? GearLoadResult.Success)?.snapshot

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Снаряжение выезда") },
        text = {
            when {
                loading -> Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                catalogResult is GearLoadResult.Failure -> Column {
                    Text(catalogResult.message, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = onRetry) { Text("Повторить") }
                }
                catalog != null -> {
                    val normalized = query.trim().lowercase(Locale.ROOT)
                    val visibleItems = catalog.items.filter { item ->
                        normalized.isBlank() || listOf(item.name, item.brand.orEmpty(), item.model.orEmpty(), item.category.label)
                            .any { it.lowercase(Locale.ROOT).contains(normalized) }
                    }.sortedBy { it.name.lowercase(Locale.ROOT) }
                    val liveIds = catalog.items.mapTo(mutableSetOf()) { it.id }
                    val archivedItems = current?.items.orEmpty().filter { it.id in selectedItemIds && it.id !in liveIds }
                        .filter { item ->
                            normalized.isBlank() || listOf(item.name, item.brand.orEmpty(), item.model.orEmpty(), item.category)
                                .any { it.lowercase(Locale.ROOT).contains(normalized) }
                        }
                    val archivedKit = current?.kit?.takeIf { kit -> catalog.kits.none { it.id == kit.id } && selectedKitId == kit.id }
                    Column(Modifier.fillMaxWidth().heightIn(max = 520.dp)) {
                        Text("Готовый комплект", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LazyColumn(Modifier.heightIn(max = 110.dp)) {
                            item(key = "kit-none") {
                                Row(
                                    Modifier.fillMaxWidth().clickable { selectedKitId = null }.padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(selected = selectedKitId == null, onClick = null)
                                    Text("Без комплекта", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            items(catalog.kits, key = { "catalog-kit-${it.id}" }) { kit ->
                                Row(
                                    Modifier.fillMaxWidth().clickable { selectedKitId = kit.id }.padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(selected = selectedKitId == kit.id, onClick = null)
                                    Column {
                                        Text(kit.name, style = MaterialTheme.typography.bodyMedium)
                                        Text("${kit.itemIds.size} предмет(ов)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            archivedKit?.let { kit ->
                                item(key = "saved-kit-${kit.id}") {
                                    Row(
                                        Modifier.fillMaxWidth().clickable { selectedKitId = kit.id }.padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(selected = true, onClick = null)
                                        Column {
                                            Text(kit.name, style = MaterialTheme.typography.bodyMedium)
                                            Text("Сохранённый снимок · комплект удалён из GEAR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                        Text("Предметы инвентаря", modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            label = { Text("Поиск по инвентарю") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        LazyColumn(Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 220.dp)) {
                            if (visibleItems.isEmpty() && archivedItems.isEmpty()) {
                                item(key = "gear-empty") {
                                    Text(
                                        if (catalog.items.isEmpty()) "Инвентарь пуст. Можно сохранить выезд без снаряжения или выбрать комплект."
                                        else "По запросу ничего не найдено.",
                                        modifier = Modifier.padding(12.dp),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            items(visibleItems, key = { "item-${it.id}" }) { item ->
                                GearItemChoice(
                                    name = item.name,
                                    details = "${item.category.label} · ${listOfNotNull(item.brand, item.model).joinToString(" ").ifBlank { "Без бренда и модели" }}",
                                    checked = item.id in selectedItemIds,
                                    onCheckedChange = { checked ->
                                        selectedItemIds = if (checked) selectedItemIds + item.id else selectedItemIds - item.id
                                    }
                                )
                            }
                            items(archivedItems, key = { "archived-${it.id}" }) { item ->
                                GearItemChoice(
                                    name = item.name,
                                    details = "${item.category} · ${item.brandModel} · снимок из истории",
                                    checked = true,
                                    onCheckedChange = { checked -> if (!checked) selectedItemIds = selectedItemIds - item.id }
                                )
                            }
                        }
                    }
                }
                else -> Text("Каталог GEAR пока не загружен.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(selectedItemIds, selectedKitId) },
                enabled = catalog != null && !loading && !saving
            ) { Text(if (saving) "Сохраняем…" else "Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving) { Text("Отмена") }
        }
    )
}

@Composable
private fun GearItemChoice(name: String, details: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }.padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(details, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun gearSummary(selection: JournalGearSelection?): String? {
    if (selection == null) return null
    return buildList {
        selection.kit?.let { kit ->
            val memberNames = kit.items.joinToString { it.name }
            add(if (memberNames.isBlank()) "Комплект: ${kit.name}" else "Комплект: ${kit.name} ($memberNames)")
        }
        val kitItemIds = selection.kit?.items?.mapTo(mutableSetOf()) { it.id }.orEmpty()
        val extraItems = selection.items.filterNot { it.id in kitItemIds }
        if (extraItems.isNotEmpty()) add("Предметы: ${extraItems.joinToString { it.name }}")
    }.joinToString(" · ").ifBlank { "Снаряжение не выбрано" }
}

@Composable
private fun DetailLine(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
        Text("  $text", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun JournalEventCard(
    item: JournalEventWithPhotos,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onPhotoClick: (JournalPhotoEntity) -> Unit
) {
    val event = item.event
    Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(event.type.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(formatDateTime(event.occurredAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(5.dp))
            Text(event.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            eventSummary(event).forEach { line -> Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            event.comment?.let { Text(it, modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium) }
            if (item.photos.isNotEmpty()) {
                Spacer(Modifier.height(9.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    item.photos.forEachIndexed { index, photo ->
                        Surface(
                            onClick = { onPhotoClick(photo) },
                            shape = DikoraTokens.subtleRadius,
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)
                        ) {
                            Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Image, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                Text(" Фото ${index + 1}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onEdit) { Text("Изменить") }
                TextButton(onClick = onDelete) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

private fun eventSummary(event: JournalEventEntity): List<String> = buildList {
    event.fishSpecies?.let { add("Вид рыбы: $it") }
    event.fishCount?.let { add("Количество: $it") }
    event.fishWeight?.let { add("Вес: $it кг") }
    event.fishLength?.let { add("Длина: $it см") }
    event.lure?.let { add("Приманка: $it") }
    event.tackle?.let { add("Снасти: $it") }
    event.animalSpecies?.let { add("Вид животного: $it") }
    event.huntOutcome?.let { add("Тип: ${it.label}") }
    event.placeName?.let { add("Место: $it") }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OutingFormDialog(
    initial: OutingEntity?,
    defaultKind: OutingKind,
    savedPlaces: List<PlaceEntry>,
    initialPlaceId: String?,
    initialLinkKnown: Boolean,
    prefill: PlannerJournalLaunch? = null,
    onDismiss: () -> Unit,
    onSave: (OutingFormValues) -> Unit,
    onAutoSave: ((OutingFormValues) -> Unit)? = null
) {
    var kind by remember(initial?.id, prefill?.planId) { mutableStateOf(initial?.kind ?: prefill?.type?.toJournalKind() ?: defaultKind) }
    var title by remember(initial?.id, prefill?.planId) { mutableStateOf(initial?.title ?: prefill?.title.orEmpty()) }
    var place by remember(initial?.id, prefill?.planId) { mutableStateOf(initial?.place ?: prefill?.placeName.orEmpty()) }
    var note by remember(initial?.id) { mutableStateOf(initial?.note.orEmpty()) }
    var finalComment by remember(initial?.id) { mutableStateOf(initial?.finalComment.orEmpty()) }
    var startedAt by remember(initial?.id) { mutableLongStateOf(initial?.startedAt ?: System.currentTimeMillis()) }
    var selectedSavedPlaceId by remember(initial?.id, initialPlaceId) { mutableStateOf(initialPlaceId) }
    var savedPlaceTouched by remember(initial?.id) { mutableStateOf(false) }
    var showSavedPlaceMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    fun currentValues() = OutingFormValues(
        kind, title.trim(), startedAt, place, note, finalComment, selectedSavedPlaceId,
        if (initial == null || savedPlaceTouched) PlaceLinkChange.Set(selectedSavedPlaceId) else PlaceLinkChange.Keep
    )

    LaunchedEffect(initial?.id, kind, title, startedAt, place, note, finalComment, selectedSavedPlaceId) {
        if (initial != null && initial.status != OutingStatus.COMPLETED && title.isNotBlank()) {
            delay(700)
            onAutoSave?.invoke(currentValues())
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Начать выезд" else "Редактировать выезд", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 540.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutingKind.entries.forEach { option ->
                        FilterChip(selected = kind == option, onClick = { kind = option }, label = { Text(option.label) })
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Название выезда *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth(), shape = DikoraTokens.controlRadius) {
                    Icon(Icons.Rounded.CalendarMonth, null); Spacer(Modifier.width(8.dp)); Text("Начало: ${formatDateTime(startedAt)}")
                }
                OutlinedButton(onClick = { showTimePicker = true }, modifier = Modifier.fillMaxWidth(), shape = DikoraTokens.controlRadius) {
                    Icon(Icons.Rounded.Timer, null); Spacer(Modifier.width(8.dp)); Text("Изменить время")
                }
                OutlinedTextField(value = place, onValueChange = { place = it }, label = { Text("Место (необязательно)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Box {
                    OutlinedButton(onClick = { showSavedPlaceMenu = true }, modifier = Modifier.fillMaxWidth(), shape = DikoraTokens.controlRadius) {
                        Text(
                            selectedSavedPlaceId?.let { id ->
                                savedPlaces.firstOrNull { it.id == id }?.name ?: "Сохранённое место недоступно"
                            } ?: "Без связи с сохранённым местом",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    DropdownMenu(expanded = showSavedPlaceMenu, onDismissRequest = { showSavedPlaceMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Без связи с сохранённым местом") },
                            onClick = {
                                selectedSavedPlaceId = null
                                savedPlaceTouched = true
                                showSavedPlaceMenu = false
                            }
                        )
                        savedPlaces.forEach { savedPlace ->
                            DropdownMenuItem(
                                text = { Text(savedPlace.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                onClick = {
                                    selectedSavedPlaceId = savedPlace.id
                                    savedPlaceTouched = true
                                    showSavedPlaceMenu = false
                                }
                            )
                        }
                    }
                }
                Text("Связь с местом хранится отдельно от дневника и остаётся на устройстве.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (initial != null && !initialLinkKnown) {
                    Text("Хранилище связей не читается. Текущая связь будет сохранена без изменений.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Заметка (необязательно)") }, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4)
                if (initial?.status == OutingStatus.COMPLETED) {
                    OutlinedTextField(value = finalComment, onValueChange = { finalComment = it }, label = { Text("Итоговый комментарий") }, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4)
                }
            }
        },
        confirmButton = { TextButton(onClick = { if (title.isNotBlank()) onSave(currentValues()) }, enabled = title.isNotBlank()) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )

    if (showDatePicker) {
        val zone = ZoneId.systemDefault()
        val date = Instant.ofEpochMilli(startedAt).atZone(zone).toLocalDate()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { selected ->
                        val selectedDate = Instant.ofEpochMilli(selected).atZone(ZoneOffset.UTC).toLocalDate()
                        val currentTime = Instant.ofEpochMilli(startedAt).atZone(zone).toLocalTime()
                        startedAt = LocalDateTime.of(selectedDate, currentTime).atZone(zone).toInstant().toEpochMilli()
                    }
                    showDatePicker = false
                }) { Text("Готово") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Отмена") } }
        ) { DatePicker(state = pickerState) }
    }

    if (showTimePicker) {
        val localTime = Instant.ofEpochMilli(startedAt).atZone(ZoneId.systemDefault()).toLocalTime()
        val state = rememberTimePickerState(initialHour = localTime.hour, initialMinute = localTime.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Время начала") },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    val local = Instant.ofEpochMilli(startedAt).atZone(ZoneId.systemDefault()).toLocalDate().atTime(state.hour, state.minute)
                    startedAt = local.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    showTimePicker = false
                }) { Text("Готово") }
            },
            dismissButton = { TextButton(onClick = { showTimePicker = false }) { Text("Отмена") } }
        )
    }
}

private data class OutingFormValues(
    val kind: OutingKind,
    val title: String,
    val startedAt: Long,
    val place: String,
    val note: String,
    val finalComment: String,
    val savedPlaceId: String?,
    val placeLinkChange: PlaceLinkChange
)

@Composable
private fun FinishOutingDialog(initialComment: String, onDismiss: () -> Unit, onFinish: (String) -> Unit) {
    var comment by remember { mutableStateOf(initialComment) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Завершить выезд?", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text("Запись и события останутся в дневнике. Добавь итог, если хочешь.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(DikoraTokens.spaceSmall))
                OutlinedTextField(value = comment, onValueChange = { comment = it }, label = { Text("Итоговый комментарий") }, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4)
            }
        },
        confirmButton = { TextButton(onClick = { onFinish(comment) }) { Text("Завершить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Продолжить выезд") } }
    )
}

@Composable
private fun EventEditorDialog(
    kind: OutingKind,
    event: JournalEventEntity?,
    existingPhotoCount: Int,
    onDismiss: () -> Unit,
    onSave: (JournalEventDraft, List<Uri>) -> Unit
) {
    val options = when (kind) {
        OutingKind.FISHING -> listOf(JournalEventType.NOTE, JournalEventType.PHOTO, JournalEventType.FISHING_RESULT, JournalEventType.PLACE)
        OutingKind.HUNTING -> listOf(JournalEventType.NOTE, JournalEventType.PHOTO, JournalEventType.HUNT_OBSERVATION, JournalEventType.PLACE)
        OutingKind.REST -> listOf(JournalEventType.NOTE, JournalEventType.PHOTO, JournalEventType.PLACE)
    }
    var type by remember(event?.id) { mutableStateOf(event?.type ?: JournalEventType.NOTE) }
    var title by remember(event?.id) { mutableStateOf(event?.title.orEmpty()) }
    var comment by remember(event?.id) { mutableStateOf(event?.comment.orEmpty()) }
    var fishSpecies by remember(event?.id) { mutableStateOf(event?.fishSpecies.orEmpty()) }
    var fishCount by remember(event?.id) { mutableStateOf(event?.fishCount?.toString().orEmpty()) }
    var fishWeight by remember(event?.id) { mutableStateOf(event?.fishWeight?.toString().orEmpty()) }
    var fishLength by remember(event?.id) { mutableStateOf(event?.fishLength?.toString().orEmpty()) }
    var lure by remember(event?.id) { mutableStateOf(event?.lure.orEmpty()) }
    var tackle by remember(event?.id) { mutableStateOf(event?.tackle.orEmpty()) }
    var animalSpecies by remember(event?.id) { mutableStateOf(event?.animalSpecies.orEmpty()) }
    var outcome by remember(event?.id) { mutableStateOf(event?.huntOutcome ?: HuntOutcome.OBSERVATION) }
    var placeName by remember(event?.id) { mutableStateOf(event?.placeName.orEmpty()) }
    var photoUris by remember(event?.id) { mutableStateOf(emptyList<Uri>()) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(5)) { selected ->
        // Picker cancellation returns an empty list; keep the form's current attachments unchanged.
        if (selected.isNotEmpty()) photoUris = (photoUris + selected).distinct().take(5)
    }
    val canSave = type != JournalEventType.PHOTO || photoUris.isNotEmpty() || existingPhotoCount > 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (event == null) "Добавить событие" else "Изменить событие", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { option ->
                    FilterChip(selected = type == option, onClick = { type = option }, label = { Text(option.label) })
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Название (необязательно)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                when (type) {
                    JournalEventType.FISHING_RESULT -> {
                        OutlinedTextField(value = fishSpecies, onValueChange = { fishSpecies = it }, label = { Text("Вид рыбы") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = fishCount, onValueChange = { fishCount = it.filter(Char::isDigit) }, label = { Text("Количество") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = fishWeight, onValueChange = { fishWeight = it.filter { c -> c.isDigit() || c == '.' || c == ',' } }, label = { Text("Вес, кг") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = fishLength, onValueChange = { fishLength = it.filter { c -> c.isDigit() || c == '.' || c == ',' } }, label = { Text("Длина, см") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = lure, onValueChange = { lure = it }, label = { Text("Приманка") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = tackle, onValueChange = { tackle = it }, label = { Text("Снасти") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    JournalEventType.HUNT_OBSERVATION -> {
                        OutlinedTextField(value = animalSpecies, onValueChange = { animalSpecies = it }, label = { Text("Вид животного") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            HuntOutcome.entries.forEach { option -> FilterChip(selected = outcome == option, onClick = { outcome = option }, label = { Text(option.label) }) }
                        }
                    }
                    JournalEventType.PLACE -> OutlinedTextField(value = placeName, onValueChange = { placeName = it }, label = { Text("Место") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    else -> Unit
                }
                OutlinedTextField(value = comment, onValueChange = { comment = it }, label = { Text("Комментарий / заметка") }, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4)
                OutlinedButton(onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.fillMaxWidth(), shape = DikoraTokens.controlRadius) {
                    Icon(Icons.Rounded.Image, null); Spacer(Modifier.width(8.dp)); Text("Добавить фотографии")
                }
                val totalPhotos = existingPhotoCount + photoUris.size
                if (totalPhotos > 0) Text("Фотографий прикреплено: $totalPhotos", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                photoUris.forEach { uri ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(uri.lastPathSegment ?: "Изображение", modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = { photoUris = photoUris - uri }) { Text("Убрать") }
                    }
                }
                if (!canSave) Text("Для события «Фотография» выбери хотя бы одно изображение.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = {
                    val draft = JournalEventDraft(
                        type = type,
                        title = title.trim(),
                        occurredAt = event?.occurredAt ?: System.currentTimeMillis(),
                        comment = comment,
                        fishSpecies = fishSpecies,
                        fishCount = fishCount.toIntOrNull(),
                        fishWeight = fishWeight.replace(',', '.').toDoubleOrNull(),
                        fishLength = fishLength.replace(',', '.').toDoubleOrNull(),
                        lure = lure,
                        tackle = tackle,
                        animalSpecies = animalSpecies,
                        huntOutcome = if (type == JournalEventType.HUNT_OBSERVATION) outcome else null,
                        placeName = placeName
                    )
                    onSave(draft, photoUris)
                }
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun ConfirmDeleteDialog(title: String, body: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text(body) },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Удалить", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun PhotoViewerDialog(file: File, onDismiss: () -> Unit) {
    val bitmap = remember(file.absolutePath) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sample = 1
            while (bounds.outWidth / sample > 1800 || bounds.outHeight / sample > 1800) sample *= 2
            BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
        }.getOrNull()
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxWidth(0.94f).heightIn(max = 680.dp), shape = DikoraTokens.cardRadius, color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Закрыть") }
                if (bitmap != null) Image(bitmap = bitmap, contentDescription = "Фотография выезда", modifier = Modifier.fillMaxWidth().weight(1f))
                else Text("Фотография не найдена на устройстве.", modifier = Modifier.padding(24.dp))
            }
        }
    }
}

private fun kindIcon(kind: OutingKind) = when (kind) {
    OutingKind.FISHING -> Icons.Rounded.Water
    OutingKind.HUNTING -> Icons.Rounded.Terrain
    OutingKind.REST -> Icons.Rounded.Place
}
private val dateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale("ru"))
private fun formatDateTime(millis: Long): String = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(dateTimeFormatter)

private fun JournalEventDraft.toEntity(original: JournalEventEntity) = JournalEventEntity(
    id = original.id,
    outingId = original.outingId,
    type = type,
    title = title.ifBlank { type.label },
    occurredAt = occurredAt,
    comment = comment?.trim()?.takeIf(String::isNotEmpty),
    fishSpecies = fishSpecies?.trim()?.takeIf(String::isNotEmpty),
    fishCount = fishCount,
    fishWeight = fishWeight,
    fishLength = fishLength,
    lure = lure?.trim()?.takeIf(String::isNotEmpty),
    tackle = tackle?.trim()?.takeIf(String::isNotEmpty),
    animalSpecies = animalSpecies?.trim()?.takeIf(String::isNotEmpty),
    huntOutcome = huntOutcome,
    placeName = placeName?.trim()?.takeIf(String::isNotEmpty)
)
