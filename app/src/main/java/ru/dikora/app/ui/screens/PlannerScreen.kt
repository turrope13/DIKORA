package ru.dikora.app.ui.screens

import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.DikoraAssetImage
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import ru.dikora.app.ui.theme.DikoraExpeditionHeader
import ru.dikora.app.ui.theme.DikoraSearchField
import ru.dikora.app.ui.theme.DikoraIllustratedEmptyState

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
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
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
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import ru.dikora.app.data.knowledge.KnowledgeCategory
import ru.dikora.app.data.knowledge.KnowledgeEntry
import ru.dikora.app.data.knowledge.KnowledgeLoadResult
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus
import ru.dikora.app.data.planner.PlannerTripLink
import ru.dikora.app.data.planner.PlannerTripLinkType
import ru.dikora.app.data.planner.PlannerTripLinksLoadResult
import ru.dikora.app.data.planner.PlannerTripLinksStore
import ru.dikora.app.data.planner.PlannerTripLinksWriteResult
import ru.dikora.app.data.safety.SafetyLoadResult
import ru.dikora.app.data.safety.SafetyPlan
import ru.dikora.app.data.safety.SafetyRepository
import ru.dikora.app.data.planner.PlannerChecklistEntry
import ru.dikora.app.data.planner.PlannerChecklistKind
import ru.dikora.app.data.planner.PlannerJournalLaunch
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.PlannerOutingSummary
import ru.dikora.app.data.planner.PlannerPlan
import ru.dikora.app.data.planner.plannedExpeditionEnd
import ru.dikora.app.data.planner.PlannerGearPreparationKey
import ru.dikora.app.data.planner.PlannerGearPreparationLoadResult
import ru.dikora.app.data.planner.PlannerGearPreparationState
import ru.dikora.app.data.planner.PlannerGearPreparationStore
import ru.dikora.app.data.planner.PlannerFavoriteStore
import ru.dikora.app.data.planner.PlannerPlanDraft
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.weather.WeatherObservation
import ru.dikora.app.data.export.plannerExportRecord
import ru.dikora.app.ui.components.LocalExportButton
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.data.planner.ExpeditionTemplate
import ru.dikora.app.data.planner.PlannerTripType
import ru.dikora.app.data.planner.activePlannerGearItems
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
import java.util.UUID

@Composable
fun PlannerScreen(
    repository: PlannerRepository,
    placeRepository: PlaceRepository,
    gearRepository: GearRepository,
    gearPreparationStore: PlannerGearPreparationStore,
    tripLinksStore: PlannerTripLinksStore,
    safetyRepository: SafetyRepository,
    knowledgeRepository: KnowledgeRepository,
    favoriteStore: PlannerFavoriteStore,
    liveOutings: List<PlannerOutingSummary>,
    onBack: () -> Unit,
    onStartOuting: (PlannerJournalLaunch) -> Unit,
    onOpenMapPlace: (String) -> Unit = {},
    onOpenJournalOuting: (String) -> Unit = {},
    onOpenGearItem: (String) -> Unit = {},
    weatherObservations: List<WeatherObservation> = emptyList(),
    weatherLoadError: String? = null,
    weatherLoading: Boolean = false,
    onOpenWeather: (String?) -> Unit = {},
    onOpenSafetyPlan: (String, String) -> Unit = { _, _ -> },
    onCreateSafetyPlan: (PlannerPlan, String?) -> Unit = { _, _ -> },
    onOpenSafety: (String) -> Unit = {},
    onOpenKnowledgeArticle: (String, String) -> Unit = { _, _ -> },
    onAskAiAboutPlan: (PlannerPlan) -> Unit = {},
    onOpenFieldMode: (String) -> Unit = {},
    initialPlanId: String? = null,
    onInitialPlanConsumed: () -> Unit = {},
    initialCreateRequest: Int = 0,
    onInitialCreateConsumed: () -> Unit = {},
    initialGearKitId: String? = null,
    onInitialGearKitConsumed: () -> Unit = {},
    initialWorkspaceSection: PlannerWorkspaceSection? = null,
    onInitialWorkspaceSectionConsumed: () -> Unit = {}
) {
    var plans by remember(repository) { mutableStateOf<List<PlannerPlan>?>(null) }
    var loadError by remember(repository) { mutableStateOf<String?>(null) }
    var places by remember { mutableStateOf<List<PlaceEntry>>(emptyList()) }
    var placesError by remember { mutableStateOf<String?>(null) }
    var gearKits by remember { mutableStateOf<List<GearKit>>(emptyList()) }
    var gearItems by remember { mutableStateOf<List<ru.dikora.app.data.gear.GearItem>>(emptyList()) }
    var gearPreparation by remember(gearPreparationStore) { mutableStateOf<Map<PlannerGearPreparationKey, PlannerGearPreparationState>>(emptyMap()) }
    var gearPreparationError by remember(gearPreparationStore) { mutableStateOf<String?>(null) }
    var favoritePlanIds by remember(favoriteStore) { mutableStateOf<Set<String>>(emptySet()) }
    var favoriteStoreError by remember(favoriteStore) { mutableStateOf<String?>(null) }
    var linkedSafetyPlans by remember { mutableStateOf<List<SafetyPlan>?>(null) }
    var linkedSafetyLoadError by remember { mutableStateOf<String?>(null) }
    var knowledgeEntries by remember { mutableStateOf<List<KnowledgeEntry>?>(null) }
    var knowledgeLoadError by remember { mutableStateOf<String?>(null) }
    var knowledgeWarnings by remember { mutableStateOf<List<String>>(emptyList()) }
    var tripLinks by remember { mutableStateOf<List<PlannerTripLink>?>(null) }
    var tripLinksLoadError by remember { mutableStateOf<String?>(null) }
    var tripLinkWriteInProgress by remember { mutableStateOf(false) }
    var tripLinksRevision by remember { mutableIntStateOf(0) }
    var gearError by remember { mutableStateOf<String?>(null) }
    var showEditor by rememberSaveable { mutableStateOf(false) }
    var editingPlanId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedPlanId by rememberSaveable { mutableStateOf<String?>(null) }
    var gearKitFilterId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingPlan by remember { mutableStateOf<PlannerPlan?>(null) }
    var startingPlan by remember { mutableStateOf<PlannerPlan?>(null) }
    var checklistEditor by remember { mutableStateOf<PlannerChecklistEntry?>(null) }
    var creatingChecklistKind by remember { mutableStateOf<PlannerChecklistKind?>(null) }
    var deletingChecklistEntry by remember { mutableStateOf<PlannerChecklistEntry?>(null) }
    var typeFilter by rememberSaveable { mutableStateOf<PlannerTripType?>(null) }
    var statusFilter by rememberSaveable { mutableStateOf<PlannerStatus?>(null) }
    var showStatusFilter by remember { mutableStateOf(false) }
    var workspaceSection by rememberSaveable { mutableStateOf(PlannerWorkspaceSection.UPCOMING) }
    var query by rememberSaveable { mutableStateOf("") }
    var period by rememberSaveable { mutableStateOf(PlannerPeriod.ANY) }
    var sort by rememberSaveable { mutableStateOf(PlannerPlanSort.DATE) }
    var groupByMonth by rememberSaveable { mutableStateOf(true) }
    var advancedFiltersOpen by rememberSaveable { mutableStateOf(false) }
    var summaryExpanded by rememberSaveable { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showPeriodMenu by remember { mutableStateOf(false) }
    var calendarMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedCalendarDate by remember { mutableStateOf(LocalDate.now()) }
    var mutationInProgress by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    suspend fun refresh() {
        val loaded = withContext(Dispatchers.IO) {
            (repository.load() to placeRepository.loadPlaces() to gearRepository.load()) to gearPreparationStore.load()
        }
        val plannerResult = loaded.first.first.first
        val placesResult = loaded.first.first.second
        when (plannerResult) {
            is PlannerLoadResult.Success -> { plans = plannerResult.plans; loadError = null }
            is PlannerLoadResult.Failure -> loadError = plannerResult.message
        }
        when (placesResult) {
            is PlaceLoadResult.Success -> { places = placesResult.places; placesError = null }
            is PlaceLoadResult.Failure -> { places = emptyList(); placesError = placesResult.message }
        }
        when (val result = loaded.first.second) {
            is GearLoadResult.Success -> { gearKits = result.snapshot.kits; gearItems = result.snapshot.items; gearError = null }
            is GearLoadResult.Failure -> { gearKits = emptyList(); gearItems = emptyList(); gearError = result.message }
        }
        when (val result = loaded.second) {
            is PlannerGearPreparationLoadResult.Success -> { gearPreparation = result.states; gearPreparationError = null }
            is PlannerGearPreparationLoadResult.Failure -> gearPreparationError = result.message
        }
        withContext(Dispatchers.IO) { favoriteStore.load() }
            .onSuccess { favoritePlanIds = it; favoriteStoreError = null }
            .onFailure { favoriteStoreError = it.message ?: "Не удалось прочитать избранные планы." }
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
    fun toggleFavorite(planId: String) {
        val targetState = planId !in favoritePlanIds
        scope.launch {
            withContext(Dispatchers.IO) { favoriteStore.setFavorite(planId, targetState) }
                .onSuccess { favoritePlanIds = it; favoriteStoreError = null }
                .onFailure { favoriteStoreError = it.message ?: "Не удалось сохранить избранное." }
        }
    }
    fun changeTripLink(planId: String, type: PlannerTripLinkType, targetId: String, linked: Boolean) {
        if (tripLinkWriteInProgress) return
        tripLinkWriteInProgress = true
        scope.launch {
            try {
                when (val result = withContext(Dispatchers.IO) { tripLinksStore.setLinked(planId, type, targetId, linked) }) {
                    is PlannerTripLinksWriteResult.Saved -> { tripLinksRevision++ }
                    is PlannerTripLinksWriteResult.Failure -> snackbar.showSnackbar(result.message)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                snackbar.showSnackbar(error.message ?: "Не удалось сохранить связь. Исходные записи не изменены.")
            } finally {
                tripLinkWriteInProgress = false
            }
        }
    }

    LaunchedEffect(repository, placeRepository, gearRepository, gearPreparationStore, favoriteStore) {
        runCatching { refresh() }.onFailure { loadError = it.message ?: "Не удалось открыть Planner." }
    }
    LaunchedEffect(initialCreateRequest, plans) {
        if (initialCreateRequest > 0 && plans != null) {
            editingPlanId = null
            showEditor = true
            onInitialCreateConsumed()
        }
    }
    LaunchedEffect(initialGearKitId) {
        if (initialGearKitId != null) {
            gearKitFilterId = initialGearKitId
            workspaceSection = PlannerWorkspaceSection.ALL
            onInitialGearKitConsumed()
        }
    }
    LaunchedEffect(initialWorkspaceSection) {
        if (initialWorkspaceSection != null) {
            workspaceSection = initialWorkspaceSection
            onInitialWorkspaceSectionConsumed()
        }
    }
    val currentPlans = plans.orEmpty()
    LaunchedEffect(initialPlanId, plans) {
        val targetId = initialPlanId ?: return@LaunchedEffect
        val loadedPlans = plans ?: return@LaunchedEffect
        if (loadedPlans.any { it.id == targetId }) selectedPlanId = targetId
        else snackbar.showSnackbar("План PLANNER не найден. Сохранённые связи не изменены.")
        onInitialPlanConsumed()
    }
    LaunchedEffect(selectedPlanId, safetyRepository, knowledgeRepository, tripLinksStore, tripLinksRevision) {
        if (selectedPlanId == null) {
            linkedSafetyPlans = null
            linkedSafetyLoadError = null
            knowledgeEntries = null
            knowledgeLoadError = null
            knowledgeWarnings = emptyList()
            tripLinks = null
            tripLinksLoadError = null
            return@LaunchedEffect
        }
        linkedSafetyPlans = null
        linkedSafetyLoadError = null
        knowledgeEntries = null
        knowledgeLoadError = null
        knowledgeWarnings = emptyList()
        tripLinks = null
        tripLinksLoadError = null
        val loaded = withContext(Dispatchers.IO) {
            Triple(
                runCatching { safetyRepository.load() }.getOrElse { SafetyLoadResult.Failure(it.message ?: "Не удалось прочитать SAFETY.") },
                runCatching { knowledgeRepository.load() }.getOrElse { KnowledgeLoadResult.Failure(it.message ?: "Не удалось прочитать KNOWLEDGE.") },
                runCatching { tripLinksStore.load() }.getOrElse { PlannerTripLinksLoadResult.Failure(it.message ?: "Не удалось прочитать связи поездок.") }
            )
        }
        when (val result = loaded.first) {
            is SafetyLoadResult.Success -> { linkedSafetyPlans = result.snapshot.plans; linkedSafetyLoadError = null }
            is SafetyLoadResult.Failure -> linkedSafetyLoadError = result.message
        }
        when (val result = loaded.second) {
            is KnowledgeLoadResult.Success -> {
                knowledgeEntries = result.entries
                knowledgeWarnings = listOfNotNull(result.catalogWarning, result.personalWarning).distinct()
                knowledgeLoadError = null
            }
            is KnowledgeLoadResult.Failure -> knowledgeLoadError = result.message
        }
        when (val result = loaded.third) {
            is PlannerTripLinksLoadResult.Success -> { tripLinks = result.links; tripLinksLoadError = null }
            is PlannerTripLinksLoadResult.Failure -> tripLinksLoadError = result.message
        }
    }
    val today = LocalDate.now(ZoneId.systemDefault())
    val now = System.currentTimeMillis()
    val zone = ZoneId.systemDefault()
    val basePlans = currentPlans.filter { gearKitFilterId == null || gearKitFilterId in it.gearKitIds }
        .filter { period == PlannerPeriod.ANY || plannerMatchesPeriod(it, period, today, zone) }
        .filter { typeFilter == null || it.type == typeFilter }
        .filter { statusFilter == null || it.status == statusFilter }
        .filter { plan -> plannerMatchesQuery(plan, plan.placeId?.let { id -> places.firstOrNull { it.id == id }?.name }, query) }
    val filteredPlans = when (sort) {
        PlannerPlanSort.DATE -> basePlans.sortedWith(compareBy<PlannerPlan> { it.startsAt }.thenBy { it.title.lowercase(Locale.ROOT) })
        PlannerPlanSort.TITLE -> basePlans.sortedWith(compareBy<PlannerPlan> { it.title.lowercase(Locale.ROOT) }.thenBy { it.startsAt })
        PlannerPlanSort.UPDATED -> basePlans.sortedWith(compareByDescending<PlannerPlan> { it.updatedAt }.thenBy { it.title.lowercase(Locale.ROOT) })
    }
    val preparationDataAvailable = gearError == null && gearPreparationError == null
    val progressByPlanId = if (preparationDataAvailable) currentPlans.associate { plan -> plan.id to plannerPreparationProgress(plan, gearKits, gearItems, gearPreparation) } else emptyMap()
    val sectionPlans = when (workspaceSection) {
        PlannerWorkspaceSection.UPCOMING -> filteredPlans.filter { it.startsAt >= now && it.status !in setOf(PlannerStatus.COMPLETED, PlannerStatus.CANCELLED) }
        PlannerWorkspaceSection.ALL -> filteredPlans
        PlannerWorkspaceSection.CALENDAR -> filteredPlans
        PlannerWorkspaceSection.PREPARATION -> filteredPlans.filter { plan ->
            plan.status !in setOf(PlannerStatus.COMPLETED, PlannerStatus.CANCELLED) &&
                (if (preparationDataAvailable) progressByPlanId[plan.id]?.hasIncomplete == true else true)
        }
        PlannerWorkspaceSection.COMPLETED -> filteredPlans.filter { it.status == PlannerStatus.COMPLETED }
        PlannerWorkspaceSection.CANCELLED -> filteredPlans.filter { it.status == PlannerStatus.CANCELLED }
        PlannerWorkspaceSection.FAVORITES -> filteredPlans.filter { it.id in favoritePlanIds }
    }
    val plansByStatus = PlannerStatus.entries.associateWith { status -> currentPlans.count { it.status == status } }
    val upcomingCount = currentPlans.count { it.startsAt >= now && it.status !in setOf(PlannerStatus.COMPLETED, PlannerStatus.CANCELLED) }
    val completedWithOutings = currentPlans.count { it.status == PlannerStatus.COMPLETED && plannerFactualOutingCount(it, liveOutings) > 0 }
    val plansWithoutPlace = currentPlans.count { it.placeId == null }
    val plansWithIncompletePrep: Int? = if (preparationDataAvailable) currentPlans.count { it.status !in setOf(PlannerStatus.COMPLETED, PlannerStatus.CANCELLED) && progressByPlanId[it.id]?.hasIncomplete == true } else null
    val selectedPlan = currentPlans.singleOrNull { it.id == selectedPlanId }

    Column(Modifier.fillMaxSize()) {
        DikoraExpeditionHeader(
            title = "План",
            assetPath = "images/planner_hero.jpg",
            subtitle = "Путешествия и подготовка к выездам",
            icon = Icons.Rounded.CalendarMonth,
            onBack = onBack
        )
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            PlannerWorkspaceSection.entries.forEach { section ->
                val count = when (section) {
                    PlannerWorkspaceSection.UPCOMING -> upcomingCount
                    PlannerWorkspaceSection.ALL -> currentPlans.size
                    PlannerWorkspaceSection.CALENDAR -> currentPlans.size
                    PlannerWorkspaceSection.PREPARATION -> plansWithIncompletePrep?.toString() ?: "?"
                    PlannerWorkspaceSection.COMPLETED -> plansByStatus[PlannerStatus.COMPLETED] ?: 0
                    PlannerWorkspaceSection.CANCELLED -> plansByStatus[PlannerStatus.CANCELLED] ?: 0
                    PlannerWorkspaceSection.FAVORITES -> currentPlans.count { it.id in favoritePlanIds }
                }
                FilterChip(selected = workspaceSection == section, onClick = { workspaceSection = section }, label = { Text("${section.label} · $count") })
            }
        }
        DikoraSearchField(value = query, onValueChange = { query = it }, label = "Название, место, цели или заметки", modifier = Modifier.padding(horizontal = DikoraTokens.pageGutter, vertical = 4.dp))
        val activeFilterCount = listOf(typeFilter != null, statusFilter != null, period != PlannerPeriod.ANY,
            sort != PlannerPlanSort.DATE, !groupByMonth).count { it }
        Row(Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutter), verticalAlignment = Alignment.CenterVertically) {
            Text("Найдено: ${if (plans == null) "—" else sectionPlans.size.toString()}",
                modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = { advancedFiltersOpen = !advancedFiltersOpen }) {
                Text((if (advancedFiltersOpen) "Скрыть фильтры" else "Фильтры") +
                    (if (activeFilterCount > 0) " ($activeFilterCount)" else ""))
            }
        }
        if (advancedFiltersOpen) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter), horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(selected = typeFilter == null, onClick = { typeFilter = null }, label = { Text("Все направления") })
            PlannerTripType.entries.forEach { kind -> FilterChip(selected = typeFilter == kind, onClick = { typeFilter = if (typeFilter == kind) null else kind }, label = { Text(kind.label) }) }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { showPeriodMenu = true }) { Text(period.label) }
            DropdownMenu(expanded = showPeriodMenu, onDismissRequest = { showPeriodMenu = false }) {
                PlannerPeriod.entries.forEach { option -> DropdownMenuItem(text = { Text(option.label) }, onClick = { period = option; showPeriodMenu = false }) }
            }
            TextButton(onClick = { showStatusFilter = true }) { Text("Статус: ${statusFilter?.label ?: "любой"}") }
            DropdownMenu(expanded = showStatusFilter, onDismissRequest = { showStatusFilter = false }) {
                DropdownMenuItem(text = { Text("Все статусы") }, onClick = { statusFilter = null; showStatusFilter = false })
                PlannerStatus.entries.forEach { status -> DropdownMenuItem(text = { Text("${status.label} · ${plansByStatus[status] ?: 0}") }, onClick = { statusFilter = if (statusFilter == status) null else status; showStatusFilter = false }) }
            }
            TextButton(onClick = { showSortMenu = true }) { Text(sort.label) }
            DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                PlannerPlanSort.entries.forEach { option -> DropdownMenuItem(text = { Text(option.label) }, onClick = { sort = option; showSortMenu = false }) }
            }
            FilterChip(selected = groupByMonth, onClick = { groupByMonth = !groupByMonth }, label = { Text(if (groupByMonth) "По месяцам" else "Без групп") })
        }
        if (activeFilterCount > 0) {
            TextButton(onClick = {
                typeFilter = null; statusFilter = null; period = PlannerPeriod.ANY
                sort = PlannerPlanSort.DATE; groupByMonth = true
            }, modifier = Modifier.padding(horizontal = DikoraTokens.pageGutter)) { Text("Сбросить фильтры") }
        }
        }
        when {
            plans == null -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (loadError == null) CircularProgressIndicator() else Column(Modifier.padding(DikoraTokens.pageGutter)) {
                    Text(loadError.orEmpty(), color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = ::reload) { Text("Повторить") }
                }
            }
            else -> Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
                if (loadError != null || placesError != null || gearError != null || gearPreparationError != null) {
                    Text("${loadError ?: placesError ?: gearError ?: gearPreparationError}. Подготовка может быть показана не полностью; исходные записи не перезаписаны.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 6.dp))
                }
                gearKitFilterId?.let { kitId ->
                    val kitName = gearKits.firstOrNull { it.id == kitId }?.name ?: "выбранным комплектом"
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Связанные планы · $kitName", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        TextButton(onClick = { gearKitFilterId = null }) { Text("Сбросить") }
                    }
                }
                val availableProgress = currentPlans.mapNotNull { plan -> progressByPlanId[plan.id] }
                val averageProgress = averagePlannerPreparationProgress(availableProgress)
                val evaluatedPlans = availableProgress.count { it.percent != null }
                val factualOutingIds = currentPlans.flatMap { plan -> plan.linkedOutingIds.filter { id -> liveOutings.any { it.id == id } } }.distinct()
                Card(shape = DikoraTokens.cardRadiusLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Мои путешествия", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            TextButton(onClick = { summaryExpanded = !summaryExpanded }) {
                                Text(if (summaryExpanded) "Свернуть" else "Подробнее")
                            }
                        }
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val columns = ru.dikora.app.ui.theme.dikoraGridColumns(maxWidth.value, LocalDensity.current.fontScale, 2)
                            val metrics = listOf("Всего планов" to currentPlans.size.toString(), "Ближайшие" to upcomingCount.toString(),
                                "Завершённые" to (plansByStatus[PlannerStatus.COMPLETED] ?: 0).toString(), "Подготовка" to (averageProgress?.let { "$it%" } ?: "—"))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                metrics.chunked(columns).forEach { group ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        group.forEach { (label, value) ->
                                            Surface(modifier = Modifier.weight(1f), shape = DikoraTokens.controlRadius, color = MaterialTheme.colorScheme.primaryContainer) {
                                                Column(Modifier.padding(12.dp)) {
                                                    Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                                    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                                }
                                            }
                                        }
                                        repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }
                        if (summaryExpanded) {
                        Text("${currentPlans.size} планов · ${upcomingCount} ближайших · запланировано ${plansByStatus[PlannerStatus.PLANNED] ?: 0} · завершено ${plansByStatus[PlannerStatus.COMPLETED] ?: 0} · отменено ${plansByStatus[PlannerStatus.CANCELLED] ?: 0}", style = MaterialTheme.typography.bodySmall)
                        Text("Черновики ${plansByStatus[PlannerStatus.DRAFT] ?: 0} · подготовка ${plansByStatus[PlannerStatus.PREPARING] ?: 0} · в процессе ${plansByStatus[PlannerStatus.IN_PROGRESS] ?: 0}", style = MaterialTheme.typography.bodySmall)
                        Text("${completedWithOutings} завершённых планов связаны с фактическими выездами · выездов JOURNAL: ${factualOutingIds.size}", style = MaterialTheme.typography.bodySmall)
                        Text("Без места: $plansWithoutPlace · ${plansWithIncompletePrep?.let { "с незавершённой подготовкой: $it" } ?: "прогресс подготовки неизвестен (GEAR или локальные отметки недоступны)"}${averageProgress?.let { " · средний прогресс: $it% (оценено $evaluatedPlans/${currentPlans.size})" }.orEmpty()}", style = MaterialTheme.typography.bodySmall)
                        Text("Рыбалка ${currentPlans.count { it.type == PlannerTripType.FISHING }} · охота ${currentPlans.count { it.type == PlannerTripType.HUNTING }} · отдых ${currentPlans.count { it.type == PlannerTripType.REST }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                favoriteStoreError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                if (workspaceSection == PlannerWorkspaceSection.CALENDAR) {
                    PlannerMonthCalendar(
                        month = calendarMonth,
                        plans = filteredPlans,
                        selectedDate = selectedCalendarDate,
                        onMonthChange = { month -> calendarMonth = month; selectedCalendarDate = month.atDay(1) },
                        onDateSelected = { selectedCalendarDate = it }
                    )
                    val dayPlans = filteredPlans.filter { plan ->
                        Instant.ofEpochMilli(plan.startsAt).atZone(zone).toLocalDate() == selectedCalendarDate
                    }
                    Text("${formatPlannerDay(selectedCalendarDate)} · ${dayPlans.size} планов", modifier = Modifier.padding(top = 14.dp, bottom = 8.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (dayPlans.isEmpty()) PlannerEmptyState("На эту дату планов нет", "Измени фильтры, выбери другой день или создай план.")
                    dayPlans.forEach { plan ->
                        PlannerPlanCard(plan, places, liveOutings, progressByPlanId[plan.id], plan.id in favoritePlanIds,
                            onFavorite = { toggleFavorite(plan.id) }, onOpen = { selectedPlanId = plan.id })
                        Spacer(Modifier.height(8.dp))
                    }
                } else if (sectionPlans.isEmpty()) {
                    val (title, body) = when (workspaceSection) {
                        PlannerWorkspaceSection.UPCOMING -> "Ближайших планов нет" to "Создай план и начни подготовку заранее."
                        PlannerWorkspaceSection.ALL -> "Планов пока нет" to "Создай первую поездку — её можно будет подготовить и связать с фактическим выездом."
                        PlannerWorkspaceSection.CALENDAR -> "На эту дату планов нет" to "Выбери день в календаре."
                        PlannerWorkspaceSection.PREPARATION -> "Незавершённых подготовок нет" to "Планы с открытыми задачами и неподготовленным снаряжением появятся здесь."
                        PlannerWorkspaceSection.COMPLETED -> "Завершённых планов пока нет" to "Статус плана меняется вручную; фактические выезды JOURNAL не меняют его автоматически."
                        PlannerWorkspaceSection.CANCELLED -> "Отменённых планов пока нет" to "Здесь отображаются отменённые планы поездок."
                        PlannerWorkspaceSection.FAVORITES -> "Избранных планов пока нет" to "Добавляй планы в избранное значком сердца на карточке."
                    }
                    PlannerEmptyState(title, body)
                } else {
                    if (workspaceSection == PlannerWorkspaceSection.PREPARATION) {
                        Text("РАБОЧАЯ ПОДГОТОВКА · ${sectionPlans.size} планов", modifier = Modifier.padding(top = 10.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Text(if (preparationDataAvailable) "Открой план, чтобы отмечать задачи, отдельные предметы и состав комплекта." else "Показаны активные планы: полный прогресс неизвестен, пока локальные данные GEAR и подготовки недоступны.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    val monthGroups = sectionPlans.groupBy { YearMonth.from(Instant.ofEpochMilli(it.startsAt).atZone(zone)) }.toSortedMap()
                    if (groupByMonth) {
                        monthGroups.forEach { (month, groupedPlans) ->
                            Text(month.atDay(1).format(java.time.format.DateTimeFormatter.ofPattern("LLLL yyyy", Locale("ru"))).replaceFirstChar { it.titlecase(Locale("ru")) }, modifier = Modifier.padding(top = 13.dp, bottom = 7.dp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            groupedPlans.forEach { plan ->
                                PlannerPlanCard(plan, places, liveOutings, progressByPlanId[plan.id], plan.id in favoritePlanIds,
                                    onFavorite = { toggleFavorite(plan.id) }, onOpen = { selectedPlanId = plan.id })
                                Spacer(Modifier.height(9.dp))
                            }
                        }
                    } else sectionPlans.forEach { plan ->
                        PlannerPlanCard(plan, places, liveOutings, progressByPlanId[plan.id], plan.id in favoritePlanIds,
                            onFavorite = { toggleFavorite(plan.id) }, onOpen = { selectedPlanId = plan.id })
                        Spacer(Modifier.height(9.dp))
                    }
                }
                Spacer(Modifier.height(DikoraTokens.spaceSmall))
            }
        }
        Button(onClick = { editingPlanId = null; showEditor = true }, enabled = plans != null && !mutationInProgress, modifier = Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutter, vertical = 10.dp).heightIn(min = DikoraTokens.controlHeight), shape = DikoraTokens.controlRadius) {
            Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(7.dp)); Text("Создать план")
        }
        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.CenterHorizontally))
    }

    val editingPlan = currentPlans.singleOrNull { it.id == editingPlanId }
    LaunchedEffect(showEditor, editingPlanId, plans) {
        if (showEditor && editingPlanId != null && plans != null && editingPlan == null) {
            showEditor = false
            snackbar.showSnackbar("План для редактирования больше недоступен.")
        }
    }
    if (showEditor && plans != null && (editingPlanId == null || editingPlan != null)) {
        val creationId = rememberSaveable { UUID.randomUUID().toString() }
        PlannerPlanEditorDialog(
            initial = editingPlan,
            places = places,
            kits = gearKits,
            initialStatus = editingPlan?.status ?: PlannerStatus.DRAFT,
            onDismiss = { if (!mutationInProgress) showEditor = false },
            saving = mutationInProgress,
            onSave = { draft ->
                var savedId: String? = null
                mutate({ savedId = repository.save(draft, UUID.fromString(creationId)).getOrThrow().id }) {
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
            preparation = gearPreparation.filterKeys { it.planId == plan.id },
            preparationError = gearPreparationError,
            progress = progressByPlanId[plan.id],
            favorite = plan.id in favoritePlanIds,
            liveOutings = liveOutings,
            weatherObservations = weatherObservations,
            weatherLoadError = weatherLoadError,
            weatherLoading = weatherLoading,
            linkedSafetyPlans = linkedSafetyPlans,
            safetyLoadError = linkedSafetyLoadError,
            knowledgeEntries = knowledgeEntries,
            knowledgeLoadError = knowledgeLoadError,
            knowledgeWarnings = knowledgeWarnings,
            tripLinks = tripLinks,
            tripLinksLoadError = tripLinksLoadError,
            tripLinkWriteInProgress = tripLinkWriteInProgress,
            onOpenSafetyPlan = { safetyId -> onOpenSafetyPlan(plan.id, safetyId) },
            onCreateSafetyPlan = { onCreateSafetyPlan(plan, places.singleOrNull { it.id == plan.placeId }?.name) },
            onOpenSafety = { onOpenSafety(plan.id) },
            onOpenKnowledgeArticle = { articleId -> onOpenKnowledgeArticle(plan.id, articleId) },
            onAskAi = { onAskAiAboutPlan(plan) },
            onSetTripLink = { type, targetId, linked -> changeTripLink(plan.id, type, targetId, linked) },
            onOpenWeather = { onOpenWeather(plan.id) },
            mutationInProgress = mutationInProgress,
            onDismiss = { selectedPlanId = null },
            onFavorite = { toggleFavorite(plan.id) },
            onOpenMapPlace = onOpenMapPlace,
            onOpenJournalOuting = onOpenJournalOuting,
            onOpenGearItem = onOpenGearItem,
            onOpenFieldMode = { onOpenFieldMode(plan.id) },
            onEdit = { editingPlanId = plan.id; showEditor = true },
            onStatus = { status -> mutate({ repository.setStatus(plan.id, status).getOrThrow() }) },
            onStart = { startingPlan = plan },
            onDelete = { deletingPlan = plan },
            onAddEntry = { creatingChecklistKind = it },
            onToggleEntry = { entry, checked -> mutate({ repository.setChecklistCompleted(plan.id, entry.id, checked).getOrThrow() }) },
            onEditEntry = { checklistEditor = it },
            onDeleteEntry = { deletingChecklistEntry = it },
            onGearPreparation = { item, expectedState, updatedState ->
                mutate({
                    try {
                        gearPreparation = withContext(Dispatchers.IO) {
                            gearPreparationStore.setState(plan.id, item.id, updatedState, expectedState).getOrThrow()
                        }
                        gearPreparationError = null
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        when (val fresh = withContext(Dispatchers.IO) { gearPreparationStore.load() }) {
                            is PlannerGearPreparationLoadResult.Success -> gearPreparation = fresh.states
                            is PlannerGearPreparationLoadResult.Failure -> gearPreparationError = fresh.message
                        }
                        throw failure
                    }
                })
            }
        )
    }
    creatingChecklistKind?.let { kind ->
        ChecklistEntryDialog(null, kind, onDismiss = { creatingChecklistKind = null }) { title ->
            mutate({ repository.addChecklistEntry(selectedPlanId ?: error("План не выбран."), title, kind).getOrThrow() }) { creatingChecklistKind = null }
        }
    }
    checklistEditor?.let { entry ->
        ChecklistEntryDialog(entry, entry.kind, onDismiss = { checklistEditor = null }) { title ->
            mutate({ repository.renameChecklistEntry(selectedPlanId ?: error("План не выбран."), entry.id, title).getOrThrow() }) { checklistEditor = null }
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
            text = {
                val prep = progressByPlanId[plan.id]
                val openTasks = plan.checklist.count { !it.isCompleted }
                val selectedKitRows = plan.gearKitIds.mapNotNull { kitId -> gearKits.firstOrNull { it.id == kitId } }
                val selectedKitItemIds = selectedKitRows.flatMap { kit -> activePlannerGearItems(kit, gearItems) }.mapTo(mutableSetOf()) { it.id }
                val selectedExtraGear = gearPreparation.filter { (key, state) -> key.planId == plan.id && state.isSelected }
                    .keys.mapNotNull { key -> gearItems.firstOrNull { it.id == key.gearItemId } }.filterNot { it.id in selectedKitItemIds }
                Text(buildString {
                    append("Выезд будет создан только после твоего подтверждения формы JOURNAL; план сам по себе выездом не становится.")
                    if (selectedKitRows.isNotEmpty()) append("\n\nПодготовленные комплекты: ${selectedKitRows.joinToString { it.name }}.")
                    if (selectedExtraGear.isNotEmpty()) append("\nОтдельно выбрано снаряжение: ${selectedExtraGear.take(5).joinToString { it.name }}${if (selectedExtraGear.size > 5) " и ещё ${selectedExtraGear.size - 5}" else ""}.")
                    prep?.let { append("\nОтметки: взято ${it.packedGear}/${it.selectedGear}, проверено ${it.checkedGear}/${it.selectedGear}.") }
                    append("\nПодготовительный список не записывается как фактически использованное снаряжение; снимок GEAR для JOURNAL выбирается отдельно.")
                    if (!preparationDataAvailable) append("\nПолный статус подготовки сейчас неизвестен: локальные данные GEAR или отметки не прочитаны.")
                    prep?.let {
                        if (it.missingGearCount > 0 || it.unresolvedKitCount > 0)
                            append("\nНедоступные предметы: ${it.missingGearCount}; недоступные или неоднозначные комплекты: ${it.unresolvedKitCount}.")
                    }
                    if (openTasks > 0 || prep?.hasIncomplete == true) {
                        append("\n\nПодготовка ещё не завершена: $openTasks пунктов чек-листа не выполнено")
                        prep?.let { append("; снаряжение взято ${it.packedGear}/${it.selectedGear}, проверено ${it.checkedGear}/${it.selectedGear}") }
                        append(". Можно продолжить к выезду или вернуться к подготовке.")
                    } else append("\n\nФорма JOURNAL получит название, тип, сохранённое место, цели и заметки плана.")
                })
            },
            confirmButton = {
                TextButton(onClick = {
                    val place = places.firstOrNull { it.id == plan.placeId }
                    val launch = PlannerJournalLaunch(
                        planId = plan.id,
                        title = plan.title,
                        type = plan.type,
                        placeId = place?.id,
                        placeName = place?.name,
                        goals = plan.goals,
                        notes = plan.notes
                    )
                    startingPlan = null
                    onStartOuting(launch)
                }) { Text("Продолжить в JOURNAL") }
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
private fun PlannerPlanCard(
    plan: PlannerPlan,
    places: List<PlaceEntry>,
    liveOutings: List<PlannerOutingSummary>,
    progress: PlannerPreparationProgress?,
    favorite: Boolean,
    onFavorite: () -> Unit,
    onOpen: () -> Unit
) {
    val placeName = plan.placeId?.let { id -> places.firstOrNull { it.id == id }?.name ?: "Место больше недоступно" }
    Card(shape = DikoraTokens.cardRadiusLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.fillMaxWidth()) {
            DikoraAssetImage(assetPath = "images/planner_hero.jpg", contentDescription = null,
                modifier = Modifier.fillMaxWidth().height(96.dp).clickable(onClick = onOpen), shape = DikoraTokens.cardRadiusLarge, maxEdge = 640)
            Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Column(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(plan.type.label.uppercase(Locale("ru")), modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                    Text(plan.status.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    IconButton(onClick = onFavorite, modifier = Modifier.size(DikoraTokens.touchTarget)) {
                        Icon(if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, contentDescription = if (favorite) "Убрать из избранного" else "В избранное", tint = if (favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text(plan.title, modifier = Modifier.padding(top = 5.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${formatPlannerDate(plan.startsAt)} · ${formatDuration(plan.durationMinutes)}", modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                placeName?.let {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Place, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                PlannerPreparationPanel(progress)
                val outingCount = visiblePlannerOutings(plan, liveOutings).size
                if (outingCount > 0) Text("Фактических выездов: $outingCount", modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            LocalExportButton(
                request = ru.dikora.app.data.export.LocalExportRequest("PLANNER", "PLAN", plan.id, "PLANNER-${plan.title}")
            )
            }
        }
    }
}

@Composable
private fun PlannerEmptyState(title: String, body: String) = DikoraIllustratedEmptyState(
    title = title,
    body = body,
    assetPath = "images/planner_hero.jpg",
    fallbackIcon = Icons.Rounded.CalendarMonth
)

@Composable
private fun PlannerPlanDetailsDialog(
    plan: PlannerPlan,
    places: List<PlaceEntry>,
    kits: List<GearKit>,
    items: List<ru.dikora.app.data.gear.GearItem>,
    gearError: String?,
    preparation: Map<PlannerGearPreparationKey, PlannerGearPreparationState>,
    preparationError: String?,
    progress: PlannerPreparationProgress?,
    favorite: Boolean,
    liveOutings: List<PlannerOutingSummary>,
    weatherObservations: List<WeatherObservation>,
    weatherLoadError: String? = null,
    weatherLoading: Boolean,
    linkedSafetyPlans: List<SafetyPlan>?,
    safetyLoadError: String?,
    knowledgeEntries: List<KnowledgeEntry>?,
    knowledgeLoadError: String?,
    knowledgeWarnings: List<String>,
    tripLinks: List<PlannerTripLink>?,
    tripLinksLoadError: String?,
    tripLinkWriteInProgress: Boolean,
    onOpenSafetyPlan: (String) -> Unit,
    onCreateSafetyPlan: () -> Unit,
    onOpenSafety: () -> Unit,
    onOpenKnowledgeArticle: (String) -> Unit,
    onAskAi: () -> Unit,
    onSetTripLink: (PlannerTripLinkType, String, Boolean) -> Unit,
    onOpenWeather: () -> Unit,
    mutationInProgress: Boolean,
    onDismiss: () -> Unit,
    onFavorite: () -> Unit,
    onOpenMapPlace: (String) -> Unit,
    onOpenJournalOuting: (String) -> Unit,
    onOpenGearItem: (String) -> Unit,
    onOpenFieldMode: () -> Unit,
    onEdit: () -> Unit,
    onStatus: (PlannerStatus) -> Unit,
    onStart: () -> Unit,
    onDelete: () -> Unit,
    onAddEntry: (PlannerChecklistKind) -> Unit,
    onToggleEntry: (PlannerChecklistEntry, Boolean) -> Unit,
    onEditEntry: (PlannerChecklistEntry) -> Unit,
    onDeleteEntry: (PlannerChecklistEntry) -> Unit,
    onGearPreparation: (ru.dikora.app.data.gear.GearItem, PlannerGearPreparationState, PlannerGearPreparationState) -> Unit
) {
    var showStatusMenu by remember { mutableStateOf(false) }
    var onlyUnfinishedChecklist by remember(plan.id) { mutableStateOf(false) }
    var gearSearch by remember(plan.id) { mutableStateOf("") }
    val place = plan.placeId?.let { id -> places.firstOrNull { it.id == id } }
    val linkedOutings = visiblePlannerOutings(plan, liveOutings)
    val taskEntries = plan.checklist.filter { it.kind == PlannerChecklistKind.TASK }
    val requiredEntries = plan.checklist.filter { it.kind == PlannerChecklistKind.REQUIRED_ITEM }
    val displayedTaskEntries = taskEntries.filter { !onlyUnfinishedChecklist || !it.isCompleted }
    val displayedRequiredEntries = requiredEntries.filter { !onlyUnfinishedChecklist || !it.isCompleted }
    val selectedKitItemIdsForProgress = plan.gearKitIds.mapNotNull { kitId -> kits.firstOrNull { it.id == kitId } }
        .flatMap { activePlannerGearItems(it, items) }.mapTo(mutableSetOf()) { it.id }
    val selectedGearIdsForProgress = selectedKitItemIdsForProgress + preparation.filterValues { it.isSelected }.keys.map { it.gearItemId }
    val filteredGearItems = items.distinctBy { it.id }.filter { item ->
        gearSearch.isBlank() || listOf(item.name, item.brand.orEmpty(), item.model.orEmpty(), item.category.label)
            .any { it.contains(gearSearch.trim(), ignoreCase = true) }
    }.sortedBy { it.name.lowercase(Locale.ROOT) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(plan.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("${plan.type.label} · ${plan.status.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onFavorite) {
                    Icon(if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, contentDescription = if (favorite) "Убрать из избранного" else "В избранное", tint = if (favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        text = {
            Column(Modifier.heightIn(max = 590.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PlannerPreparationPanel(if (gearError == null && preparationError == null) progress else null)
                Text("Процент отражает отметки подготовки, а не безопасность выезда.", style = MaterialTheme.typography.bodySmall)
                Text("ОСНОВНАЯ ИНФОРМАЦИЯ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Text("Начало: ${formatPlannerDate(plan.startsAt)} · ${formatDuration(plan.durationMinutes)}", style = MaterialTheme.typography.bodyMedium)
                PlannerResourcePanel(plan)
                TextButton(onClick = onOpenFieldMode, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Explore, contentDescription = null)
                    Text("  Открыть поездку в FIELD MODE")
                }
                Text("МЕСТО · MAP", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                if (plan.placeId != null) {
                    if (place == null) {
                        PlannerDetailLine("MAP · сохранённый ID", "Место больше недоступно · ${plan.placeId}")
                    } else {
                        PlannerDetailLine("MAP · ${place.category.label}", place.name)
                        if (place.latitude != null && place.longitude != null) {
                            PlannerDetailLine("Координаты", String.format(Locale.ROOT, "%.5f, %.5f", place.latitude, place.longitude))
                        }
                        TextButton(onClick = { onOpenMapPlace(place.id) }) { Icon(Icons.Rounded.Place, null); Text("Открыть место в MAP") }
                    }
                } else Text("Место не выбрано", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                PlanRoutePanel(plan.id, editable = true)
                Text("ПОГОДНЫЕ НАБЛЮДЕНИЯ", modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Text("Только ручные записи WEATHER с тем же MAP ID и внутри интервала плана. Прогноз не подключён.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val planEnd = plannedExpeditionEnd(plan.startsAt, plan.durationMinutes)
                if (planEnd == null) Text("Период плана некорректен. Наблюдения не сопоставлены.", color = MaterialTheme.colorScheme.error)
                val weatherRows = if (plan.placeId == null || planEnd == null) emptyList() else weatherObservations.filter { it.mapPlaceId == plan.placeId && it.observedAt in plan.startsAt..planEnd }.sortedBy(WeatherObservation::observedAt)
                val expedition = ru.dikora.app.data.core.reviewExpedition(
                    ru.dikora.app.data.core.ExpeditionReviewInput(
                        destinationSelected = plan.placeId != null,
                        destinationResolved = place != null && places.count { it.id == plan.placeId } == 1,
                        coordinatesValid = place?.latitude?.let { lat -> place.longitude?.let { lon -> lat in -90.0..90.0 && lon in -180.0..180.0 } } == true,
                        checklistTotal = plan.checklist.size,
                        checklistDone = plan.checklist.count { it.isCompleted },
                        equipmentConfigured = plan.gearKitIds.isNotEmpty() || selectedGearIdsForProgress.isNotEmpty(),
                        equipmentReady = ru.dikora.app.data.core.reviewEquipmentReferences(
                            plan.gearKitIds, kits.map { it.id },
                            selectedGearIdsForProgress, items.map { it.id },
                            progress?.let { it.selectedGear > 0 && it.packedGear == it.selectedGear && it.checkedGear == it.selectedGear }
                        ),
                        safetyLinked = if (safetyLoadError != null) null else linkedSafetyPlans?.isNotEmpty(),
                        weatherRecorded = if (weatherLoading || weatherLoadError != null) null else weatherRows.isNotEmpty()
                    )
                )
                Card(shape = DikoraTokens.cardRadius, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("ЦЕНТР ЭКСПЕДИЦИИ", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Заполнено разделов: ${expedition.readyCount} из ${expedition.areas.size}", style = MaterialTheme.typography.bodyMedium)
                        expedition.areas.forEach { (area, state) ->
                            val label = when (area) {
                                ru.dikora.app.data.core.ExpeditionArea.DESTINATION -> "Место"
                                ru.dikora.app.data.core.ExpeditionArea.COORDINATES -> "Координаты"
                                ru.dikora.app.data.core.ExpeditionArea.CHECKLIST -> "Задачи"
                                ru.dikora.app.data.core.ExpeditionArea.EQUIPMENT -> "Снаряжение"
                                ru.dikora.app.data.core.ExpeditionArea.SAFETY -> "Связь с SAFETY"
                                ru.dikora.app.data.core.ExpeditionArea.WEATHER -> "Погодные записи"
                            }
                            val status = when (state) {
                                ru.dikora.app.data.core.ReviewState.READY -> "Заполнено"
                                ru.dikora.app.data.core.ReviewState.ACTION_NEEDED -> "Требует внимания"
                                ru.dikora.app.data.core.ReviewState.UNKNOWN -> "Нет подтверждения"
                                ru.dikora.app.data.core.ReviewState.NOT_CONFIGURED -> "Не задано"
                            }
                            ru.dikora.app.ui.theme.DikoraStatusPanel(label, status, when (state) {
                                ru.dikora.app.data.core.ReviewState.READY -> ru.dikora.app.ui.theme.DikoraStatusTone.POSITIVE
                                ru.dikora.app.data.core.ReviewState.ACTION_NEEDED -> ru.dikora.app.ui.theme.DikoraStatusTone.ATTENTION
                                else -> ru.dikora.app.ui.theme.DikoraStatusTone.NEUTRAL
                            })
                        }
                        Text("Это обзор заполненности данных, а не разрешение на выезд или оценка безопасности.", style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (weatherLoadError != null) Text("Не удалось прочитать погодный дневник: $weatherLoadError", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                else if (weatherLoading) Text("Загружаем погодный дневник…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else if (weatherRows.isEmpty()) Text("Для выбранного места и периода погодных наблюдений нет.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                weatherRows.forEach { row ->
                    val values = listOfNotNull(
                        row.temperatureC?.let { "${it} °C" },
                        row.windSpeedMps?.let { "ветер ${it} м/с" },
                        row.precipitationMm?.let { "осадки ${it} мм" },
                        row.pressureHpa?.let { "${it} гПа" }
                    )
                    PlannerDetailLine("${row.kind.label} · ${formatPlannerDate(row.observedAt)}", values.ifEmpty { listOf("показатели не заполнены") }.joinToString(" · ") + row.comment.takeIf(String::isNotBlank)?.let { " · $it" }.orEmpty())
                }
                TextButton(onClick = onOpenWeather) { Icon(Icons.Rounded.Cloud, null); Text("Открыть WEATHER") }
                if (plan.goals.isNotBlank()) PlannerDetailLine("Цели", plan.goals)
                if (plan.notes.isNotBlank()) PlannerDetailLine("Заметки", plan.notes)
                Text("Участники и онлайн-приглашения не поддерживаются в локальной модели Planner.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("ПОДГОТОВКА И ЗАДАЧИ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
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
                val selectedKitItemIds = plan.gearKitIds.mapNotNull { kitId -> kits.firstOrNull { it.id == kitId } }
                    .flatMap { activePlannerGearItems(it, items) }.mapTo(mutableSetOf()) { it.id }
                if (items.isNotEmpty()) {
                    Text("ПОДГОТОВКА СНАРЯЖЕНИЯ · ТОЛЬКО ДЛЯ ЭТОГО ПЛАНА", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text("Состав комплекта уже включён. Можно добавить предметы по отдельности; отметки не меняют общий инвентарь.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    DikoraSearchField(value = gearSearch, onValueChange = { gearSearch = it }, label = "Найти предмет GEAR")
                    filteredGearItems.forEach { item ->
                        val key = PlannerGearPreparationKey(plan.id, item.id)
                        val state = preparation[key] ?: PlannerGearPreparationState()
                        val inSelectedKit = item.id in selectedKitItemIds
                        val included = inSelectedKit || state.isSelected
                        Column(Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = included,
                                    enabled = !inSelectedKit && !mutationInProgress && preparationError == null,
                                    onCheckedChange = { selected ->
                                        onGearPreparation(item, state, state.copy(isSelected = selected, isPacked = if (selected) state.isPacked else false, isChecked = if (selected) state.isChecked else false))
                                    }
                                )
                                Column {
                                    Text(item.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    Text(if (inSelectedKit) "В выбранном комплекте · ${item.category.label}" else item.category.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (included) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(checked = state.isPacked, enabled = !mutationInProgress && preparationError == null, onCheckedChange = { onGearPreparation(item, state, state.copy(isSelected = state.isSelected || !inSelectedKit, isPacked = it)) })
                                        Text("Взято", style = MaterialTheme.typography.labelSmall)
                                    }
                                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(checked = state.isChecked, enabled = !mutationInProgress && preparationError == null, onCheckedChange = { onGearPreparation(item, state, state.copy(isSelected = state.isSelected || !inSelectedKit, isChecked = it)) })
                                        Text("Проверено", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                TextButton(onClick = { onOpenGearItem(item.id) }) { Text("Открыть предмет в GEAR") }
                            }
                        }
                    }
                } else if (gearError == null) {
                    Text("Добавь или выбери комплект с предметами в GEAR, либо составь текстовый чек-лист.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                preparationError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                gearError?.let { Text("GEAR сейчас недоступен: $it", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                FilterChip(selected = onlyUnfinishedChecklist, onClick = { onlyUnfinishedChecklist = !onlyUnfinishedChecklist }, label = { Text(if (onlyUnfinishedChecklist) "Только незавершённые" else "Показать только незавершённые") })
                Text("НУЖНО СДЕЛАТЬ · ${taskEntries.count { !it.isCompleted }} осталось", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                if (displayedTaskEntries.isEmpty()) Text(if (taskEntries.isEmpty()) "Задач нет." else "Все задачи выполнены.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                displayedTaskEntries.forEach { entry -> PlannerChecklistRow(entry, mutationInProgress, onToggleEntry, onEditEntry, onDeleteEntry) }
                Text("НУЖНО ВЗЯТЬ · ${requiredEntries.count { !it.isCompleted }} осталось", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                if (displayedRequiredEntries.isEmpty()) Text(if (requiredEntries.isEmpty()) "Отдельные пункты списка вещей не добавлены." else "Все пункты списка вещей отмечены.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                displayedRequiredEntries.forEach { entry -> PlannerChecklistRow(entry, mutationInProgress, onToggleEntry, onEditEntry, onDeleteEntry) }
                val preparedGear = selectedGearIdsForProgress.mapNotNull { gearId -> items.firstOrNull { it.id == gearId } }
                Text("ПРОВЕРЕНО · ${preparedGear.count { preparation[PlannerGearPreparationKey(plan.id, it.id)]?.isChecked == true }}/${preparedGear.size} предметов", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                if (preparedGear.isEmpty()) Text("Сначала выбери предметы или комплект снаряжения ниже.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    TextButton(onClick = { onAddEntry(PlannerChecklistKind.TASK) }, enabled = !mutationInProgress) { Icon(Icons.Rounded.Add, null); Text("Задача") }
                    TextButton(onClick = { onAddEntry(PlannerChecklistKind.REQUIRED_ITEM) }, enabled = !mutationInProgress) { Icon(Icons.Rounded.Add, null); Text("Вещь") }
                }
                PlannerEcosystemSection(
                    plan = plan,
                    safetyPlans = linkedSafetyPlans,
                    safetyLoadError = safetyLoadError,
                    knowledgeEntries = knowledgeEntries,
                    knowledgeLoadError = knowledgeLoadError,
                    knowledgeWarnings = knowledgeWarnings,
                    tripLinks = tripLinks,
                    tripLinksLoadError = tripLinksLoadError,
                    linkWriteInProgress = tripLinkWriteInProgress,
                    onOpenSafetyPlan = onOpenSafetyPlan,
                    onCreateSafetyPlan = onCreateSafetyPlan,
                    onOpenSafety = onOpenSafety,
                    onOpenKnowledgeArticle = onOpenKnowledgeArticle,
                    onAskAi = onAskAi,
                    onSetTripLink = onSetTripLink
                )
                Text("ФАКТИЧЕСКИЕ ВЫЕЗДЫ JOURNAL · ${linkedOutings.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                if (linkedOutings.isEmpty()) Text("Связанных фактических выездов нет. План не является выездом.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val unavailableOutingLinks = plan.linkedOutingIds.distinct().size - linkedOutings.map { it.id }.distinct().size
                if (unavailableOutingLinks > 0) Text("Недоступных связанных записей JOURNAL: $unavailableOutingLinks · ID плана сохранены.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                linkedOutings.forEach { outing ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        Text("${outing.title} · ${formatPlannerDate(outing.startedAt)} · ${outing.status}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        outing.finalComment?.takeIf(String::isNotBlank)?.let { PlannerDetailLine("Фактический итог", it) }
                        outing.note?.takeIf(String::isNotBlank)?.let { PlannerDetailLine("Заметка выезда", it) }
                        TextButton(onClick = { onOpenJournalOuting(outing.id) }) { Text("Открыть запись JOURNAL") }
                    }
                }
                Text("Фактические расходы в модели Planner не записываются. История переходов статуса плана не ведётся; показан только текущий статус.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("План создан ${formatPlannerDate(plan.createdAt)} · последнее изменение ${formatPlannerDate(plan.updatedAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
private fun PlannerEcosystemSection(
    plan: PlannerPlan,
    safetyPlans: List<SafetyPlan>?,
    safetyLoadError: String?,
    knowledgeEntries: List<KnowledgeEntry>?,
    knowledgeLoadError: String?,
    knowledgeWarnings: List<String>,
    tripLinks: List<PlannerTripLink>?,
    tripLinksLoadError: String?,
    linkWriteInProgress: Boolean,
    onOpenSafetyPlan: (String) -> Unit,
    onCreateSafetyPlan: () -> Unit,
    onOpenSafety: () -> Unit,
    onOpenKnowledgeArticle: (String) -> Unit,
    onAskAi: () -> Unit,
    onSetTripLink: (PlannerTripLinkType, String, Boolean) -> Unit
) {
    var showSafetyChoices by remember(plan.id) { mutableStateOf(false) }
    val planLinks = tripLinks.orEmpty().filter { it.planId == plan.id }
    val safetyLink = planLinks.singleOrNull { it.type == PlannerTripLinkType.SAFETY_PLAN }
    val linkedSafety = safetyLink?.let { link -> safetyPlans?.singleOrNull { it.id == link.targetId } }
    val categoryFilter = when (plan.type) {
        PlannerTripType.FISHING -> setOf(KnowledgeCategory.FISH, KnowledgeCategory.GEAR, KnowledgeCategory.GUIDES, KnowledgeCategory.SEASONAL, KnowledgeCategory.SAFETY, KnowledgeCategory.REGULATIONS)
        PlannerTripType.HUNTING -> setOf(KnowledgeCategory.MAMMALS, KnowledgeCategory.BIRDS, KnowledgeCategory.TRACKS, KnowledgeCategory.GEAR, KnowledgeCategory.GUIDES, KnowledgeCategory.SEASONAL, KnowledgeCategory.SAFETY, KnowledgeCategory.REGULATIONS)
        PlannerTripType.REST -> setOf(KnowledgeCategory.PLANTS, KnowledgeCategory.BIRDS, KnowledgeCategory.MAMMALS, KnowledgeCategory.TRACKS, KnowledgeCategory.GUIDES, KnowledgeCategory.SEASONAL, KnowledgeCategory.SAFETY)
    }
    val linkedArticleIds = planLinks.filter { it.type == PlannerTripLinkType.KNOWLEDGE_ARTICLE }.mapTo(mutableSetOf()) { it.targetId }
    val linkedArticles = linkedArticleIds.mapNotNull { id -> knowledgeEntries?.singleOrNull { it.article.id == id } }
    val unavailableArticleIds = linkedArticleIds - linkedArticles.mapTo(mutableSetOf()) { it.article.id }
    val suggestedArticles = knowledgeEntries.orEmpty().filter { entry ->
        !entry.article.isArchived && entry.article.sourceStatus != KnowledgeSourceStatus.WITHDRAWN &&
            entry.article.category in categoryFilter && entry.article.id !in linkedArticleIds
    }

    Spacer(Modifier.height(4.dp))
    Text("ПОЛЕЗНЫЕ МАТЕРИАЛЫ · KNOWLEDGE", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
    when {
        knowledgeLoadError != null -> Text("Библиотека недоступна: $knowledgeLoadError. Материалы не подменены пустым списком.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        knowledgeEntries == null -> Text("Загружаем материалы библиотеки…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        else -> {
            knowledgeWarnings.forEach { warning -> Text("Предупреждение KNOWLEDGE: $warning", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            Text("Показаны существующие статьи по категории плана; регион и сезон не предполагаются. Статус проверки и источник не меняются.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            linkedArticles.forEach { entry ->
                PlannerKnowledgeArticleRow(entry, onOpen = { onOpenKnowledgeArticle(entry.article.id) })
                TextButton(onClick = { onSetTripLink(PlannerTripLinkType.KNOWLEDGE_ARTICLE, entry.article.id, false) }, enabled = !linkWriteInProgress && tripLinksLoadError == null && tripLinks != null) { Text("Убрать связь с планом") }
            }
            unavailableArticleIds.forEach { articleId ->
                Text("Связанный материал недоступен · ID сохранён: $articleId", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { onSetTripLink(PlannerTripLinkType.KNOWLEDGE_ARTICLE, articleId, false) }, enabled = !linkWriteInProgress && tripLinksLoadError == null && tripLinks != null) { Text("Удалить только связь") }
            }
            if (suggestedArticles.isEmpty() && linkedArticles.isEmpty() && unavailableArticleIds.isEmpty()) {
                Text("В доступном каталоге нет материалов по категории этого плана.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            suggestedArticles.take(8).forEach { entry ->
                PlannerKnowledgeArticleRow(entry, onOpen = { onOpenKnowledgeArticle(entry.article.id) })
                TextButton(onClick = { onSetTripLink(PlannerTripLinkType.KNOWLEDGE_ARTICLE, entry.article.id, true) }, enabled = !linkWriteInProgress && tripLinksLoadError == null && tripLinks != null) { Text("Связать с планом") }
            }
        }
    }

    Spacer(Modifier.height(4.dp))
    Text("БЕЗОПАСНОСТЬ · SAFETY", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
    when {
        tripLinksLoadError != null -> Text("Связи поездки не прочитаны: $tripLinksLoadError. Новая связь не создаётся.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        tripLinks == null -> Text("Загружаем связи поездки…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        safetyLoadError != null -> Text("SAFETY недоступен: $safetyLoadError. Существующие планы не изменены.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        safetyPlans == null -> Text("Загружаем планы SAFETY…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        safetyLink != null && linkedSafety != null -> {
            Text("Связанный план: ${linkedSafety.title} · ${linkedSafety.status.label}", style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = { onOpenSafetyPlan(linkedSafety.id) }) { Text("Открыть безопасность этой поездки") }
            TextButton(onClick = { onSetTripLink(PlannerTripLinkType.SAFETY_PLAN, safetyLink.targetId, false) }, enabled = !linkWriteInProgress) { Text("Убрать связь") }
        }
        safetyLink != null -> {
            Text("Связанный SAFETY-план недоступен · ID сохранён: ${safetyLink.targetId}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            TextButton(onClick = { onSetTripLink(PlannerTripLinkType.SAFETY_PLAN, safetyLink.targetId, false) }, enabled = !linkWriteInProgress) { Text("Удалить только связь") }
        }
        else -> {
            Text("План SAFETY не связан. Связь хранит только стабильные ID и не копирует поля.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (safetyPlans.orEmpty().isEmpty()) Text("Планов безопасности ещё нет.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            else {
                TextButton(onClick = { showSafetyChoices = true }, enabled = !linkWriteInProgress) { Text("Связать существующий план SAFETY") }
                DropdownMenu(expanded = showSafetyChoices, onDismissRequest = { showSafetyChoices = false }) {
                    safetyPlans.orEmpty().forEach { safety -> DropdownMenuItem(
                        text = { Text("${safety.title} · ${safety.status.label}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        onClick = { showSafetyChoices = false; onSetTripLink(PlannerTripLinkType.SAFETY_PLAN, safety.id, true) }
                    ) }
                }
            }
            TextButton(onClick = onCreateSafetyPlan, enabled = !linkWriteInProgress) { Text("Создать план SAFETY для этой поездки") }
        }
    }
    TextButton(onClick = onOpenSafety) { Text("Открыть модуль SAFETY") }

    Spacer(Modifier.height(4.dp))
    Text("AI-ПОМОЩНИК", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
    Text("Вопрос будет подготовлен по этому плану. AI читает только модули, разрешённые в настройках приватности; отправка не выполняется автоматически.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    TextButton(onClick = onAskAi) { Text("Спросить локальный AI об этом плане") }
}

@Composable
private fun PlannerKnowledgeArticleRow(entry: KnowledgeEntry, onOpen: () -> Unit) {
    val article = entry.article
    Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        TextButton(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth()) {
                Text(article.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${article.category.label} · ${article.sourceStatus.label}", style = MaterialTheme.typography.labelSmall, color = if (article.sourceStatus == KnowledgeSourceStatus.VERIFIED) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
            }
        }
        Text("Источник: ${article.sourceTitle.ifBlank { "не указан" }} · личная отметка: ${if (entry.personal.isSavedOffline) "сохранено офлайн" else "не сохранено офлайн"}${if (entry.personal.isFavorite) " · избранное" else ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (article.regionalNotes.isNotBlank()) Text("Региональные заметки: ${article.regionalNotes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (article.seasonalNotes.isNotBlank()) Text("Сезонные заметки: ${article.seasonalNotes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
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
                            val dayPlanCount = plansByDate[date].orEmpty().size
                            val hasPlans = dayPlanCount > 0
                            Surface(
                                onClick = { onDateSelected(date) },
                                modifier = Modifier.weight(1f).padding(2.dp),
                                shape = CircleShape,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
                            ) {
                                Column(Modifier.height(42.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                    Text(date.dayOfMonth.toString(), color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodySmall)
                                    if (hasPlans) Text(dayPlanCount.toString(), color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall, lineHeight = 8.sp)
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
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: (PlannerPlanDraft) -> Unit
) {
    val expectedUpdatedAt = rememberSaveable(initial?.id) { initial?.updatedAt ?: 0L }.takeIf { it > 0L }
    val fields = rememberPlannerPlanEditorFields(initial, initialStatus)
    var title by fields.title
    var type by fields.type
    var startsAt by fields.startsAt
    var durationMinutes by fields.durationMinutes
    var placeId by fields.placeId
    var notes by fields.notes
    var goals by fields.goals
    var status by fields.status
    var selectedKitIds by fields.selectedKitIds
    var selectedTemplate by fields.selectedTemplate
    var showPlaceMenu by remember { mutableStateOf(false) }
    var showStatusMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    val parsedMinutes = durationMinutes.toIntOrNull()?.takeIf { it in 1..525_600 }
    val valid = title.isNotBlank() && parsedMinutes != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Новый план" else "Редактировать план", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 590.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (initial == null) {
                    Text("Быстрый старт", style = MaterialTheme.typography.titleSmall)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ExpeditionTemplate.entries.forEach { template ->
                            FilterChip(selected = selectedTemplate == template, onClick = {
                                selectedTemplate = template
                                type = template.type
                                durationMinutes = template.minutes.toString()
                                if (title.isBlank()) title = template.label
                            }, label = { Text(template.label) })
                        }
                    }
                    selectedTemplate?.let { template ->
                        Text("Будут добавлены задачи и необходимые вещи: ${template.tasks.size + template.items.size}. Тип и длительность можно изменить.")
                        TextButton(onClick = { selectedTemplate = null }) { Text("Без шаблона чек-листа") }
                    }
                }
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
                OutlinedTextField(
                    value = durationMinutes,
                    onValueChange = { durationMinutes = it.filter(Char::isDigit).take(6) },
                    label = { Text("Продолжительность, минут") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = durationMinutes.isNotBlank() && parsedMinutes == null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Box {
                    OutlinedButton(onClick = { showPlaceMenu = true }, modifier = Modifier.fillMaxWidth(), shape = DikoraTokens.controlRadius) {
                        Icon(Icons.Rounded.Place, null); Spacer(Modifier.width(6.dp)); Text(placeId?.let { id -> places.firstOrNull { it.id == id }?.name ?: "Место недоступно" } ?: "Выбрать место (необязательно)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    DropdownMenu(expanded = showPlaceMenu, onDismissRequest = { showPlaceMenu = false }) {
                        DropdownMenuItem(text = { Text("Без места") }, onClick = { placeId = null; showPlaceMenu = false })
                        places.forEach { place ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(place.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            buildString {
                                                append(place.category.label)
                                                if (place.latitude != null && place.longitude != null) append(" · ${String.format(Locale.ROOT, "%.4f, %.4f", place.latitude, place.longitude)}")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                },
                                onClick = { placeId = place.id; showPlaceMenu = false }
                            )
                        }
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
                        Checkbox(checked = kit.id in selectedKitIds, onCheckedChange = { checked -> selectedKitIds = ArrayList(if (checked) selectedKitIds + kit.id else selectedKitIds - kit.id) })
                        Text("${kit.name} · ${kit.itemIds.size} предметов", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = valid && !saving, onClick = savePlan@{
                val minutes = parsedMinutes ?: return@savePlan
                onSave(PlannerPlanDraft(
                    id = initial?.id, title = title, type = type, startsAt = startsAt,
                    durationMinutes = minutes, placeId = placeId,
                    notes = notes, goals = goals, status = status, gearKitIds = selectedKitIds.toSet(),
                    checklist = initial?.checklist ?: selectedTemplate?.newChecklist().orEmpty(),
                    expectedUpdatedAt = expectedUpdatedAt
                ))
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("Отмена") } }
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
