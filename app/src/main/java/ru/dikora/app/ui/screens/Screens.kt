package ru.dikora.app.ui.screens

import ru.dikora.app.ui.theme.DikoraNatureMark
import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.DikoraPalette
import ru.dikora.app.ui.theme.DikoraPrimaryButton
import ru.dikora.app.ui.theme.DikoraCard
import ru.dikora.app.ui.theme.DikoraClickableCard
import ru.dikora.app.data.core.SmartTaskKind
import ru.dikora.app.data.core.WorkspaceShortcut
import ru.dikora.app.ui.theme.DikoraSectionHeading
import ru.dikora.app.ui.theme.DikoraEmptyState
import ru.dikora.app.ui.theme.DikoraPageHeading
import ru.dikora.app.ui.theme.DikoraAssetImage
import ru.dikora.app.ui.theme.StatusBadge
import ru.dikora.app.ui.theme.ActionCard
import ru.dikora.app.ui.theme.AppHeader
import ru.dikora.app.ui.theme.SectionHeader
import ru.dikora.app.ui.theme.ModuleCard
import ru.dikora.app.ui.theme.InformationBanner
import ru.dikora.app.ui.theme.PineTreeIcon
import ru.dikora.app.ui.theme.LeafIcon
import ru.dikora.app.ui.theme.StatusBadgeTone
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import java.util.Calendar

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import ru.dikora.app.data.core.HomeAction
import ru.dikora.app.data.core.HomeContext
import ru.dikora.app.data.core.HomeOutingMode
import ru.dikora.app.data.core.homeOutingMode
import ru.dikora.app.ui.theme.DikoraStatusPanel
import ru.dikora.app.ui.theme.DikoraStatusTone
import ru.dikora.app.data.core.prioritizeHome
import ru.dikora.app.data.core.WorkspaceHealth
import ru.dikora.app.data.core.WorkspaceModule
import ru.dikora.app.data.core.workspaceState
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Backpack
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Water
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dikora.app.AppTab
import ru.dikora.app.LogoMark
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.ai.AiAnswer
import ru.dikora.app.data.ai.AiRepository
import ru.dikora.app.data.community.CommunityDraftStatus
import ru.dikora.app.data.community.CommunityLoadResult
import ru.dikora.app.data.community.CommunityRepository
import ru.dikora.app.data.TripEntry
import ru.dikora.app.data.TripKind
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.PlaceLoadResult
import ru.dikora.app.data.PlaceRepository
import ru.dikora.app.data.PlaceVisitLoadResult
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.gear.GearLoadResult
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.journal.JournalRepository
import ru.dikora.app.data.journal.OutingEntity
import ru.dikora.app.data.journal.OutingKind
import ru.dikora.app.data.journal.OutingStatus
import ru.dikora.app.data.knowledge.KnowledgeLoadResult
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.planner.PlannerGearPreparationLoadResult
import ru.dikora.app.data.planner.PlannerGearPreparationStore
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.PlannerPlan
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.data.safety.SafetyLoadResult
import ru.dikora.app.data.safety.SafetyPlan
import ru.dikora.app.data.safety.SafetyPlanStatus
import ru.dikora.app.data.safety.SafetyRepository
import ru.dikora.app.data.weather.WeatherForecast
import ru.dikora.app.data.weather.WeatherLoadResult
import ru.dikora.app.data.weather.WeatherObservation
import ru.dikora.app.data.weather.WeatherRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    journalRepository: JournalRepository,
    placeRepository: PlaceRepository,
    placeVisitStore: PlaceVisitStore,
    gearRepository: GearRepository,
    plannerRepository: PlannerRepository,
    gearPreparationStore: PlannerGearPreparationStore,
    safetyRepository: SafetyRepository,
    knowledgeRepository: KnowledgeRepository,
    weatherRepository: WeatherRepository,
    communityRepository: CommunityRepository,
    aiRepository: AiRepository,
    refreshKey: Int,
    onNavigate: (AppTab) -> Unit,
    onOpenOuting: (String) -> Unit,
    onOpenPlace: (String) -> Unit,
    onCreateOuting: () -> Unit,
    onOpenPlan: (String) -> Unit,
    onOpenPlannerSection: (PlannerWorkspaceSection) -> Unit,
    onCreatePlan: () -> Unit,
    onCreatePlace: () -> Unit = { onNavigate(AppTab.PLACES) },
    onOpenCatalog: () -> Unit,
    onOpenGear: () -> Unit,
    onCreateGearItem: () -> Unit = { onOpenGear() },
    onOpenGearKit: (String) -> Unit = { onOpenGear() },
    onOpenKnowledge: () -> Unit,
    onOpenSafety: () -> Unit,
    onOpenWeather: () -> Unit = {},
    onOpenCommunity: () -> Unit = {},
    onOpenCommunityDraft: (String) -> Unit = {},
    onOpenAi: () -> Unit = {},
    onOpenFieldMode: (String?, String?) -> Unit = { _, _ -> },
    onOpenSearch: (String) -> Unit = {},
    onOpenOfflineCenter: () -> Unit = {}
) {
    var journalFlowLoaded by remember(journalRepository, refreshKey) { mutableStateOf(false) }
    var journalFlowError by remember(journalRepository, refreshKey) { mutableStateOf<String?>(null) }
    val outings by remember(journalRepository, refreshKey) {
        journalRepository.observeOutings()
            .onEach {
                journalFlowLoaded = true
                journalFlowError = null
            }
            .catch { error ->
                journalFlowLoaded = true
                journalFlowError = error.message ?: "Не удалось прочитать локальную историю JOURNAL."
                emit(emptyList())
            }
    }.collectAsState(initial = emptyList())
    var placesResult by remember(placeRepository, refreshKey) { mutableStateOf<PlaceLoadResult?>(null) }
    var gearResult by remember(gearRepository, refreshKey) { mutableStateOf<GearLoadResult?>(null) }
    var plannerResult by remember(plannerRepository, refreshKey) { mutableStateOf<PlannerLoadResult?>(null) }
    var prepResult by remember(gearPreparationStore, refreshKey) { mutableStateOf<PlannerGearPreparationLoadResult?>(null) }
    var visitsResult by remember(placeVisitStore, refreshKey) { mutableStateOf<PlaceVisitLoadResult?>(null) }
    var safetyResult by remember(safetyRepository, refreshKey) { mutableStateOf<SafetyLoadResult?>(null) }
    var knowledgeResult by remember(knowledgeRepository, refreshKey) { mutableStateOf<KnowledgeLoadResult?>(null) }
    var weatherResult by remember(weatherRepository, refreshKey) { mutableStateOf<WeatherLoadResult?>(null) }
    var communityResult by remember(communityRepository, refreshKey) { mutableStateOf<CommunityLoadResult?>(null) }
    var intelligenceAnswers by remember(aiRepository, refreshKey) { mutableStateOf<List<AiAnswer>>(emptyList()) }
    var intelligenceWarnings by remember(aiRepository, refreshKey) { mutableStateOf<List<String>>(emptyList()) }
    var intelligenceLoaded by remember(aiRepository, refreshKey) { mutableStateOf(false) }

    LaunchedEffect(refreshKey, communityRepository) {
        communityResult = withContext(Dispatchers.IO) {
            try { communityRepository.load() } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                CommunityLoadResult.Failure(error.message ?: "Не удалось прочитать материалы COMMUNITY.")
            }
        }
    }
    LaunchedEffect(refreshKey, aiRepository) {
        intelligenceLoaded = false
        val result = withContext(Dispatchers.IO) {
            try { Result.success(aiRepository.loadInsights()) }
            catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (error: Exception) { Result.failure(error) }
        }
        result.onSuccess { (answers, warnings) ->
            intelligenceAnswers = answers
            intelligenceWarnings = warnings
        }.onFailure { error ->
            intelligenceAnswers = emptyList()
            intelligenceWarnings = listOf(error.message ?: "Локальная аналитика временно недоступна.")
        }
        intelligenceLoaded = true
    }

    LaunchedEffect(refreshKey, placeRepository) {
        placesResult = withContext(Dispatchers.IO) {
            try { placeRepository.loadPlaces() } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                PlaceLoadResult.Failure(error.message ?: "Не удалось прочитать места.")
            }
        }
    }

    LaunchedEffect(refreshKey, gearRepository) {
        gearResult = withContext(Dispatchers.IO) {
            try { gearRepository.load() } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                GearLoadResult.Failure(error.message ?: "Не удалось прочитать снаряжение.")
            }
        }
    }

    LaunchedEffect(refreshKey, plannerRepository) {
        plannerResult = withContext(Dispatchers.IO) {
            try { plannerRepository.load() } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                PlannerLoadResult.Failure(error.message ?: "Не удалось прочитать планы.")
            }
        }
    }

    LaunchedEffect(refreshKey, placeVisitStore) {
        visitsResult = withContext(Dispatchers.IO) {
            try { placeVisitStore.load() } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                PlaceVisitLoadResult.Failure(error.message ?: "Не удалось прочитать историю мест.")
            }
        }
    }

    LaunchedEffect(refreshKey, gearPreparationStore) {
        prepResult = withContext(Dispatchers.IO) {
            try { gearPreparationStore.load() } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                PlannerGearPreparationLoadResult.Failure(error.message ?: "Не удалось прочитать подготовку к выездам.")
            }
        }
    }

    LaunchedEffect(refreshKey, safetyRepository) {
        safetyResult = withContext(Dispatchers.IO) {
            try { safetyRepository.load() } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                SafetyLoadResult.Failure(error.message ?: "Не удалось прочитать планы SAFETY.")
            }
        }
    }

    LaunchedEffect(refreshKey, knowledgeRepository) {
        knowledgeResult = withContext(Dispatchers.IO) {
            try { knowledgeRepository.load() } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                KnowledgeLoadResult.Failure(error.message ?: "Не удалось прочитать библиотеку KNOWLEDGE.")
            }
        }
    }

    LaunchedEffect(refreshKey, weatherRepository) {
        weatherResult = withContext(Dispatchers.IO) {
            try { weatherRepository.load() } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                WeatherLoadResult.Failure(error.message ?: "Не удалось прочитать погодный дневник.")
            }
        }
    }

    val workspaceHealth = WorkspaceHealth(mapOf(
        WorkspaceModule.JOURNAL to workspaceState(journalFlowLoaded, journalFlowError != null),
        WorkspaceModule.PLACES to workspaceState(placesResult != null, placesResult is PlaceLoadResult.Failure),
        WorkspaceModule.GEAR to workspaceState(gearResult != null, gearResult is GearLoadResult.Failure),
        WorkspaceModule.PLANNER to workspaceState(plannerResult != null, plannerResult is PlannerLoadResult.Failure),
        WorkspaceModule.PREPARATION to workspaceState(prepResult != null, prepResult is PlannerGearPreparationLoadResult.Failure),
        WorkspaceModule.VISITS to workspaceState(visitsResult != null, visitsResult is PlaceVisitLoadResult.Failure),
        WorkspaceModule.SAFETY to workspaceState(safetyResult != null, safetyResult is SafetyLoadResult.Failure),
        WorkspaceModule.KNOWLEDGE to workspaceState(knowledgeResult != null, knowledgeResult is KnowledgeLoadResult.Failure),
        WorkspaceModule.WEATHER to workspaceState(weatherResult != null, weatherResult is WeatherLoadResult.Failure),
        WorkspaceModule.COMMUNITY to workspaceState(communityResult != null, communityResult is CommunityLoadResult.Failure),
        WorkspaceModule.AI to workspaceState(intelligenceLoaded, false, intelligenceWarnings.isNotEmpty())
    ))

    val places = (placesResult as? PlaceLoadResult.Success)?.places.orEmpty()
    val gear = (gearResult as? GearLoadResult.Success)?.snapshot
    val plans = (plannerResult as? PlannerLoadResult.Success)?.plans.orEmpty()
    val preparationStates = (prepResult as? PlannerGearPreparationLoadResult.Success)?.states
    val incompletePreparationPlans = remember(plans, preparationStates, gear) { if (preparationStates != null && gear != null) plans.filter { plan ->
        plan.status !in setOf(PlannerStatus.COMPLETED, PlannerStatus.CANCELLED) &&
            (plannerPreparationProgress(plan, gear.kits, gear.items, preparationStates).hasIncomplete ||
                ru.dikora.app.data.core.reviewEquipmentReferences(
                    plan.gearKitIds, gear.kits.map { it.id },
                    gear.kits.filter { it.id in plan.gearKitIds }.flatMap { it.itemIds } +
                        preparationStates.filter { (key, state) -> key.planId == plan.id && state.isSelected }.keys.map { it.gearItemId },
                    gear.items.map { it.id }, true
                ) == false)
    }.sortedBy { it.startsAt } else emptyList() }
    val localToday = LocalDate.now(ZoneId.systemDefault())
    val todayPlans = remember(plans, localToday, ZoneId.systemDefault()) { plans.filter { plan ->
        plan.status !in setOf(PlannerStatus.COMPLETED, PlannerStatus.CANCELLED) &&
            Instant.ofEpochMilli(plan.startsAt).atZone(ZoneId.systemDefault()).toLocalDate() == localToday
    }.sortedBy { it.startsAt } }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            kotlinx.coroutines.delay(15_000L)
        }
    }
    val overduePlans = (safetyResult as? SafetyLoadResult.Success)?.snapshot?.let {
        ru.dikora.app.data.safety.overdueSafetyPlans(it, now)
    }
    val safetyDeadlines = (safetyResult as? SafetyLoadResult.Success)?.snapshot?.plans?.let { rows ->
        rows.groupBy { it.id }.values.mapNotNull { it.distinct().singleOrNull() }.filter { it.id.isNotBlank() }
            .groupingBy { ru.dikora.app.data.safety.classifySafetyDeadline(it, now) }.eachCount()
    }
    val approachingReturns = safetyDeadlines?.let { it[ru.dikora.app.data.safety.SafetyDeadlineStatus.APPROACHING] ?: 0 }
    val missingReturnTimes = safetyDeadlines?.let { it[ru.dikora.app.data.safety.SafetyDeadlineStatus.NOT_SET] ?: 0 }
    val openOuting = if (journalFlowError == null) outings.singleOrNull { it.status == OutingStatus.ACTIVE || it.status == OutingStatus.PAUSED } else null
    val upcomingPlan = plans.asSequence()
        .filter { it.startsAt >= now && it.status in setOf(PlannerStatus.DRAFT, PlannerStatus.PLANNED, PlannerStatus.PREPARING) }
        .minByOrNull(PlannerPlan::startsAt)
    val placeById = remember(places) { places.associateBy(PlaceEntry::id) }
    val links = (visitsResult as? PlaceVisitLoadResult.Success)?.links.orEmpty()
    val sortedOutings = remember(outings) { outings.sortedByDescending(OutingEntity::startedAt) }
    val recentlyUsedIds = remember(sortedOutings, visitsResult, links, placeById, placeVisitStore) { if (visitsResult is PlaceVisitLoadResult.Success) {
        sortedOutings.asSequence().mapNotNull { outing ->
            placeVisitStore.effectivePlaceId(links, outing.id, outing.updatedAt)
        }.distinct().filter { it in placeById }.take(3).toList()
    } else emptyList() }
    val favoritePlaces = remember(places) { places.filter(PlaceEntry::isFavorite).sortedByDescending(PlaceEntry::createdAt).take(3) }
    val recentOutings = remember(sortedOutings) { sortedOutings.take(3) }
    val completedCount = remember(outings) { outings.count { it.status == OutingStatus.COMPLETED } }
    val activeSafetyPlan = (safetyResult as? SafetyLoadResult.Success)?.snapshot?.plans
        ?.filter { it.status == SafetyPlanStatus.ACTIVE }
        ?.minByOrNull { it.returnAt ?: Long.MAX_VALUE }
    val knowledgeMaterialCount = (knowledgeResult as? KnowledgeLoadResult.Success)?.entries
        ?.count { !it.article.isArchived }
    val safetyChecklistPending = (safetyResult as? SafetyLoadResult.Success)?.snapshot?.checklists
        ?.sumOf { group -> group.items.count { !it.checked } }
    val communityDrafts = (communityResult as? CommunityLoadResult.Success)?.snapshot?.drafts
        ?.filter { it.status != CommunityDraftStatus.PUBLISHED }
        ?.sortedByDescending { it.updatedAt }.orEmpty()
    val homeInsight = intelligenceAnswers.firstOrNull { it.insightKey != "intelligence:coverage" }
    val fieldPlanId = if (journalFlowError != null || plannerResult !is PlannerLoadResult.Success) null else if (openOuting == null) upcomingPlan?.id else plans.singleOrNull { openOuting.id in it.linkedOutingIds && it.status !in setOf(PlannerStatus.COMPLETED, PlannerStatus.CANCELLED) }?.id
    val activeOutingIds = remember(outings) { outings.filter { it.status == OutingStatus.ACTIVE || it.status == OutingStatus.PAUSED }.map { it.id } }
    val homePriorities = prioritizeHome(HomeContext(workspaceHealth, overduePlans?.size, activeOutingIds,
        incompletePreparationPlans.map { it.id }, todayPlans.map { it.id }, upcomingPlan?.id,
        approachingReturns = approachingReturns, missingReturnTimes = missingReturnTimes))
    val outingMode = homeOutingMode(workspaceHealth.state(WorkspaceModule.JOURNAL), activeOutingIds)
    val fieldOutingId = openOuting?.id.takeIf { outingMode == HomeOutingMode.RESUME }


    val drawer = rememberDrawerState(DrawerValue.Closed)
    val drawerScope = rememberCoroutineScope()
    var overviewOpen by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var routeMode by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Boolean?>(null) }
    val homeScrollState = rememberLazyListState()
    val overviewScrollState = rememberLazyListState()
    routeMode?.let { create -> RouteStudioDialog(places, startNew = create) { routeMode = null } }
    if (overviewOpen) {
        androidx.activity.compose.BackHandler { overviewOpen = false }
        LazyColumn(Modifier.fillMaxSize(), state = overviewScrollState, contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { overviewOpen = false }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад", tint = MaterialTheme.colorScheme.primary)
                    }
                    Icon(Icons.Rounded.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Уведомления и обзор", modifier = Modifier.weight(1f).padding(start = 6.dp),
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { overviewOpen = false; onNavigate(AppTab.PROFILE) }) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Настройки")
                    }
                }
                Text("Локальная сводка · не журнал доставки уведомлений", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item {
                SectionHeader(title = "Ближайшие поездки", actionText = "Все",
                    onActionClick = { overviewOpen = false; onOpenPlannerSection(PlannerWorkspaceSection.ALL) })
                Spacer(Modifier.height(6.dp))
                if (upcomingPlan != null) {
                    Card(onClick = { overviewOpen = false; onOpenPlan(upcomingPlan.id) }, modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = DikoraPalette.ForestGreen)) {
                        Box(Modifier.fillMaxWidth().heightIn(min = 142.dp), contentAlignment = Alignment.BottomStart) {
                            DikoraAssetImage("images/planner_hero.jpg", null, Modifier.matchParentSize(), maxEdge = 640)
                            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color(0x33102119), Color(0xEE102119)))))
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Surface(color = DikoraPalette.ForestGreen, shape = RoundedCornerShape(7.dp)) {
                                    Text(formatHomeDateRange(upcomingPlan.startsAt, upcomingPlan.startsAt + upcomingPlan.durationMinutes * 60_000L),
                                        Modifier.padding(horizontal = 8.dp, vertical = 5.dp), color = Color.White, style = MaterialTheme.typography.labelSmall)
                                }
                                Spacer(Modifier.height(24.dp))
                                Text(upcomingPlan.title, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Text("Открыть план", color = Color.White, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
                else HomeReferenceMini("Нет подтверждённого ближайшего плана", "Открыть планировщик", Icons.Rounded.CalendarMonth,
                    { overviewOpen = false; onOpenPlannerSection(PlannerWorkspaceSection.ALL) }, Modifier.fillMaxWidth())
            }
            item {
                SectionHeader(title = "Напоминания")
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HomeReferenceMini("Проверить снаряжение", if (incompletePreparationPlans.isEmpty()) "Открыть подготовку" else "Планов с незавершённой подготовкой: ${incompletePreparationPlans.size}",
                        Icons.Rounded.Backpack, { overviewOpen = false; onOpenGear() }, Modifier.fillMaxWidth())
                    HomeReferenceMini("Офлайн-карты", "Проверить локальные ресурсы", Icons.Rounded.Download,
                        { overviewOpen = false; onOpenOfflineCenter() }, Modifier.fillMaxWidth())
                    HomeReferenceMini("Проверить прогноз погоды", "Сверить сохранённые данные", Icons.Rounded.Cloud,
                        { overviewOpen = false; onOpenWeather() }, Modifier.fillMaxWidth())
                    HomeReferenceMini("Контроль возвращения",
                        if (overduePlans == null) "Данные недоступны" else "Наступило: ${overduePlans.size} · приближается: ${approachingReturns?.toString() ?: "—"}",
                        Icons.Rounded.Security, { overviewOpen = false; onOpenSafety() }, Modifier.fillMaxWidth())
                }
            }
            item {
                SectionHeader(title = "Сохранённые места", actionText = "На карте",
                    onActionClick = { overviewOpen = false; onNavigate(AppTab.PLACES) })
                val preview = places.groupBy { it.id }.values.mapNotNull { it.singleOrNull() }
                    .filter { it.id.isNotBlank() && it.name.isNotBlank() }
                    .sortedWith(compareByDescending<PlaceEntry> { it.isFavorite }.thenByDescending { it.createdAt }).take(3)
                when {
                    placesResult !is PlaceLoadResult.Success -> Text("Данные мест ещё не подтверждены", style = MaterialTheme.typography.bodySmall)
                    preview.isEmpty() -> Text("Нет сохранённых мест", style = MaterialTheme.typography.bodySmall)
                    else -> androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val columns = if (maxWidth.value >= 300f && androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1.15f) 3 else 1
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            preview.chunked(columns).forEach { group ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    group.forEach { place -> HomeReferencePlace(place, placeRepository,
                                        { overviewOpen = false; onOpenPlace(place.id) }, Modifier.weight(1f)) }
                                    repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
            }
            item {
                HomeReferenceMini("Офлайн-режим", "Доступно модулей: ${workspaceHealth.readyCount} из ${WorkspaceModule.entries.size}. Проверить карты и ресурсы",
                    Icons.Rounded.CloudOff, { overviewOpen = false; onOpenOfflineCenter() }, Modifier.fillMaxWidth())
            }
        }
        return
    }
    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = MaterialTheme.colorScheme.background, modifier = Modifier.widthIn(max = 320.dp)) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp)) {
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(DikoraPalette.ForestGreen),
                        contentAlignment = Alignment.Center
                    ) {
                        DikoraAssetImage("images/home_hero.jpg", null, Modifier.matchParentSize(),
                            shape = RoundedCornerShape(14.dp), maxEdge = 640)
                        Box(Modifier.matchParentSize().background(
                            Brush.verticalGradient(listOf(Color(0xB3102119), Color(0xE6102119)))
                        ))
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            DikoraNatureMark(Modifier.size(width = 128.dp, height = 42.dp), Color.White)
                            Text("DALVETER", style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 3.sp),
                                fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    val destinations = listOf(
                        Triple("Главная", Icons.Rounded.Explore, { onNavigate(AppTab.HOME) }),
                        Triple("Карта", Icons.Rounded.Map, { onNavigate(AppTab.PLACES) }),
                        Triple("Знания", Icons.AutoMirrored.Rounded.MenuBook, onOpenKnowledge),
                        Triple("План", Icons.Rounded.CalendarMonth, { onOpenPlannerSection(PlannerWorkspaceSection.ALL) }),
                        Triple("Снаряжение", Icons.Rounded.Backpack, onOpenGear),
                        Triple("Дневник", Icons.Rounded.EditNote, { onNavigate(AppTab.DIARY) }),
                        Triple("Места", Icons.Rounded.Place, { onNavigate(AppTab.PLACES) }),
                        Triple("Маршруты", Icons.Rounded.Map, { routeMode = false }),
                        Triple("Сезоны", Icons.Rounded.Terrain, { onOpenSearch("сезон") }),
                        Triple("Уведомления и обзор", Icons.Rounded.Notifications, { overviewOpen = true }),
                        Triple("Настройки", Icons.Rounded.Settings, { onNavigate(AppTab.PROFILE) }),
                        Triple("Офлайн-центр", Icons.Rounded.Download, onOpenOfflineCenter),
                        Triple("Все разделы", Icons.Rounded.Search, onOpenCatalog)
                    )
                    destinations.forEachIndexed { index, (label, glyph, action) ->
                        NavigationDrawerItem(
                            label = { Text(label) }, selected = index == 0,
                            icon = { Icon(glyph, contentDescription = null) },
                            onClick = { drawerScope.launch { drawer.close(); action() } }
                        )
                    }
                }
            }
        }
    ) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = homeScrollState,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 10.dp, end = 10.dp, top = 0.dp, bottom = 20.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "reference-hero") {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp)).background(DikoraPalette.ForestGreen)) {
                DikoraAssetImage("images/home_hero.jpg", null, Modifier.matchParentSize(), shape = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp), maxEdge = 960)
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color(0x55102119), Color.Transparent, Color(0xD9102119)))))
                Column(Modifier.fillMaxWidth().heightIn(min = 198.dp).padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { drawerScope.launch { drawer.open() } }) {
                            Icon(Icons.Rounded.Menu, contentDescription = "Открыть меню", tint = Color.White)
                        }
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            DikoraNatureMark(Modifier.size(width = 94.dp, height = 30.dp), Color.White)
                            Text("DALVETER", style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 2.sp), fontWeight = FontWeight.Bold, color = Color.White)
                        }
                        IconButton(onClick = { overviewOpen = true }) {
                            Icon(Icons.Rounded.Notifications, contentDescription = "Уведомления и обзор", tint = Color.White)
                        }
                    }
                    Spacer(Modifier.height(32.dp))
                    Text("Привет!\nКуда сегодня?", modifier = Modifier.padding(start = 8.dp, bottom = 12.dp), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }

        item {
            val modules = listOf(
                HomeModule("Карта", "Места и маршруты", Icons.Rounded.Map, { onNavigate(AppTab.PLACES) }, "images/map_landscape.jpg"),
                HomeModule("Знания", "Природа России", Icons.AutoMirrored.Rounded.MenuBook, onOpenKnowledge, "images/knowledge_hero.jpg"),
                HomeModule("Снаряжение", "Инвентарь и комплекты", Icons.Rounded.Backpack, onOpenGear, "images/gear_hero.jpg"),
                HomeModule("Планировщик", "Планы выездов", Icons.Rounded.CalendarMonth, { onOpenPlannerSection(PlannerWorkspaceSection.ALL) }, "images/planner_hero.jpg")
            )
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
                val columns = ru.dikora.app.ui.theme.dikoraGridColumns(maxWidth.value, fontScale, 2)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    modules.chunked(columns).forEach { group ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            group.forEach { module ->
                                HomeFeatureTile(module.title, module.subtitle, module.icon, module.onClick, Modifier.weight(1f), module.asset)
                            }
                            repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    HomeFeatureTile("Дневник", "Твои выезды и находки", Icons.Rounded.EditNote,
                        { onNavigate(AppTab.DIARY) }, Modifier.fillMaxWidth(), "images/fishing_hero.jpg")

                }
            }
        }
        item(key = "reference-recommendations") {
            var expanded by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionHeader(title = "Умные рекомендации", actionText = if (expanded) "Свернуть" else "Смотреть все",
                    onActionClick = { expanded = !expanded })
                val urgent = homePriorities.filter { it.action in setOf(HomeAction.CHECK_RETURN, HomeAction.CHECK_RETURN_APPROACHING,
                    HomeAction.CHECK_RETURN_TIME_MISSING, HomeAction.CHECK_SAFETY_SOURCE, HomeAction.CHECK_JOURNAL_SOURCE, HomeAction.RESOLVE_ACTIVE_OUTINGS) }
                val visible = if (expanded) homePriorities else (urgent + homePriorities.filterNot { it in urgent }.take(1))
                if (visible.isEmpty()) HomeReferenceRecommendation("Подготовка выезда", "Открыть планировщик", "images/planner_hero.jpg") {
                    onOpenPlannerSection(PlannerWorkspaceSection.ALL)
                }
                visible.forEach { priority ->
                    val (title, detail, action) = when (priority.action) {
                        HomeAction.CHECK_RETURN -> Triple("Проверь возвращение", "Контрольное время наступило: ${priority.count}", onOpenSafety)
                        HomeAction.CHECK_RETURN_APPROACHING -> Triple("Приближается контрольное время", "Планов: ${priority.count}", onOpenSafety)
                        HomeAction.CHECK_RETURN_TIME_MISSING -> Triple("Укажи контрольное время", "Планов без срока: ${priority.count}", onOpenSafety)
                        HomeAction.CHECK_SAFETY_SOURCE -> Triple("Проверь данные безопасности", "Сроки не подтверждены", onOpenSafety)
                        HomeAction.CHECK_JOURNAL_SOURCE -> Triple("Дневник недоступен", "Проверь локальные записи", { onNavigate(AppTab.DIARY) })
                        HomeAction.RESOLVE_ACTIVE_OUTINGS -> Triple("Несколько активных выездов", "Проверь дневник: ${priority.count}", { onNavigate(AppTab.DIARY) })
                        HomeAction.RESUME_OUTING -> Triple("Продолжить выезд", openOuting?.title.orEmpty(), { priority.targetId?.let(onOpenOuting); Unit })
                        HomeAction.PREPARE_TRIP -> Triple("Завершить подготовку", "Планов: ${priority.count}", { priority.targetId?.let(onOpenPlan); Unit })
                        HomeAction.OPEN_TODAY_PLAN, HomeAction.OPEN_NEXT_PLAN -> Triple(
                            if (priority.action == HomeAction.OPEN_TODAY_PLAN) "План на сегодня" else "Следующий выезд",
                            plans.firstOrNull { it.id == priority.targetId }?.title.orEmpty(), { priority.targetId?.let(onOpenPlan); Unit })
                        HomeAction.CREATE_PLAN -> Triple("Запланировать выезд", "Маршрут и подготовка", onCreatePlan)
                    }
                    HomeReferenceRecommendation(title, detail,
                        if (priority in urgent) "images/safety_hero.jpg" else "images/planner_hero.jpg",
                        urgent = priority in urgent, onClick = action)
                }
                if (expanded || workspaceHealth.attentionModules.isNotEmpty()) {
                    val attention = workspaceHealth.attentionModules.size
                    DikoraStatusPanel(title = if (attention > 0) "Данные требуют внимания" else "Локальные данные",
                        subtitle = "Доступно: ${workspaceHealth.readyCount} из ${WorkspaceModule.entries.size} · Загружается: ${workspaceHealth.loadingCount} · Требует внимания: $attention",
                        tone = if (attention > 0) DikoraStatusTone.ATTENTION else DikoraStatusTone.NEUTRAL)
                    if (attention > 0) FeatureRow("Проверить локальные данные", "Состояние источников", Icons.Rounded.Security) { onNavigate(AppTab.PROFILE) }
                }
                if (expanded) FeatureRow("Полевой режим", "Инструменты выезда", Icons.Rounded.Explore) {
                    onOpenFieldMode(fieldPlanId.takeIf { outingMode == HomeOutingMode.RESUME || outingMode == HomeOutingMode.CREATE }, fieldOutingId)
                }
            }
        }
        item(key = "reference-weather-and-place") {
            val weather = weatherResult as? WeatherLoadResult.Success
            val preview = weather?.let { ru.dikora.app.data.weather.selectHomeWeatherPreview(it, now) }
            val forecast = preview?.forecast
            val observation = preview?.observation
            val temperature = forecast?.current?.temperatureC ?: observation?.temperatureC
            val weatherTitle = temperature?.let { "${formatHomeNumber(it)} °C" } ?: "Погода"
            val weatherDetail = when {
                forecast != null -> "Сохранённый прогноз · ${formatHomeDate(forecast.fetchedAt)}"
                observation != null -> "Запись · ${formatHomeDate(observation.observedAt)}"
                weatherResult == null -> "Загрузка данных"
                weatherResult is WeatherLoadResult.Failure -> "Данные недоступны"
                else -> "Нет сохранённых данных"
            }
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                val two = ru.dikora.app.ui.theme.dikoraGridColumns(maxWidth.value, androidx.compose.ui.platform.LocalDensity.current.fontScale, 2) == 2
                val left: @Composable (Modifier) -> Unit = { m -> HomeReferenceMini(weatherTitle, weatherDetail, Icons.Rounded.Cloud, onOpenWeather, m) }
                val right: @Composable (Modifier) -> Unit = { m -> HomeReferenceMini("Места рядом", "Открыть карту · расстояние не рассчитано", Icons.Rounded.Place, { onNavigate(AppTab.PLACES) }, m) }
                if (two) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { left(Modifier.weight(1f)); right(Modifier.weight(1f)) }
                else Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { left(Modifier.fillMaxWidth()); right(Modifier.fillMaxWidth()) }
            }
        }
        item(key = "reference-places") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionHeader(title = "Сохранённые места", actionText = "На карте", onActionClick = { onNavigate(AppTab.PLACES) })
                when (placesResult) {
                    null -> Text("Загрузка мест…", style = MaterialTheme.typography.bodySmall)
                    is PlaceLoadResult.Failure -> Text("Не удалось прочитать сохранённые места.", color = MaterialTheme.colorScheme.error)
                    is PlaceLoadResult.Success -> {
                        val uniquePlaces = places.groupBy { it.id }.values.mapNotNull { it.distinct().singleOrNull() }
                            .filter { it.id.isNotBlank() && it.name.isNotBlank() }
                        val preview = uniquePlaces.sortedWith(compareByDescending<PlaceEntry> { it.isFavorite }.thenByDescending { it.createdAt }).take(3)
                        if (preview.isEmpty()) HomeSummaryCard(Icons.Rounded.Place, "Отметь любимое место",
                            "Сохрани точку для следующего выезда.", "Добавить место", onCreatePlace)
                        else androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val columns = if (maxWidth.value >= 300f && androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1.15f) 3 else 1
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                preview.chunked(columns).forEach { group ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        group.forEach { place ->
                                            HomeReferencePlace(place, placeRepository, { onOpenPlace(place.id) }, Modifier.weight(1f))
                                        }
                                        repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item(key = "reference-seasons") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionHeading("Сезоны в природе")
                val seasons = listOf(Triple("Весна", "Пробуждение", "spring"), Triple("Лето", "Походы", "summer"),
                    Triple("Осень", "Грибы и краски", "autumn"), Triple("Зима", "Снег и маршруты", "winter"))
                androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val columns = if (maxWidth.value >= 300f && androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1.15f) 4 else ru.dikora.app.ui.theme.dikoraGridColumns(maxWidth.value, androidx.compose.ui.platform.LocalDensity.current.fontScale, 2)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        seasons.chunked(columns).forEach { group ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                group.forEach { (name, description, asset) -> HomeSeasonTile(name, description, asset, { onOpenSearch(name) }, Modifier.weight(1f)) }
                                repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
        // Quick actions use real local module callbacks; no simulated route or weather data.
        item {
            SectionHeader(title = "Быстрые действия")
            Spacer(Modifier.height(8.dp))
            val actions = listOf(
                HomeModule("Создать маршрут", "", Icons.Rounded.Add, { routeMode = true }, ""),
                HomeModule("Офлайн-карты", "", Icons.Rounded.Download, onOpenOfflineCenter, ""),
                HomeModule("Отметить место", "", Icons.Rounded.Place, onCreatePlace, ""),
                HomeModule("Добавить в дневник", "", Icons.Rounded.EditNote, { if (outingMode == HomeOutingMode.CREATE) onCreateOuting() else onNavigate(AppTab.DIARY) }, ""),
                HomeModule("Создать план", "", Icons.Rounded.CalendarMonth, onCreatePlan, ""),
                HomeModule("Погода", "", Icons.Rounded.Cloud, onOpenWeather, ""),
                HomeModule("Безопасность", "", Icons.Rounded.Security, onOpenSafety, ""),
                HomeModule("ИИ-помощник", "", Icons.Rounded.AutoAwesome, onOpenAi, "")
            )
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
                val columns = if (maxWidth.value >= 300f && fontScale <= 1.15f) 4 else ru.dikora.app.ui.theme.dikoraGridColumns(maxWidth.value, fontScale, 2)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    actions.chunked(columns).forEach { group ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            group.forEach { action ->
                                HomeQuickTile(title = action.title, icon = action.icon, onClick = action.onClick,
                                    modifier = Modifier.weight(1f))
                            }
                            repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val contextTools = remember(safetyResult, overduePlans?.size, approachingReturns, missingReturnTimes, journalFlowLoaded, journalFlowError, activeOutingIds.size, plannerResult, upcomingPlan, todayPlans, incompletePreparationPlans) { ru.dikora.app.data.core.deriveWorkspaceContext(
                    safetyResult is SafetyLoadResult.Success, overduePlans?.size?.let { it + (approachingReturns ?: 0) + (missingReturnTimes ?: 0) },
                    journalFlowLoaded && journalFlowError == null, activeOutingIds.size,
                    plannerResult is PlannerLoadResult.Success, upcomingPlan != null || todayPlans.isNotEmpty(),
                    incompletePreparationPlans.isNotEmpty()
                ) }
                val inventory = remember(gear) { gear?.let { ru.dikora.app.data.gear.analyzeGearInventory(it) } }
                val tasks = remember(overduePlans?.size, activeOutingIds.size, journalFlowLoaded, journalFlowError, incompletePreparationPlans.size, plannerResult, preparationStates, gear, inventory, approachingReturns, missingReturnTimes) { ru.dikora.app.data.core.smartTasks(
                    overduePlans?.size,
                    activeOutingIds.size.takeIf { journalFlowLoaded && journalFlowError == null },
                    incompletePreparationPlans.size.takeIf { plannerResult is PlannerLoadResult.Success && preparationStates != null && gear != null },
                    inventory?.repairItems?.size, inventory?.wornItems?.size, approachingReturns, missingReturnTimes
                ) }
                var showAllTasks by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
                SectionHeading("Список действий", if (tasks.isEmpty()) "Локальные записи" else "Всего: ${tasks.size}")
                val visibleTasks = if (showAllTasks) tasks else tasks.take(3)
                if (tasks.isEmpty()) Text("По проверенным показателям задач нет.")
                visibleTasks.forEach { task ->
                    val (label, action) = when (task.kind) {
                        SmartTaskKind.RETURN_CHECK -> "Проверить возвращение" to onOpenSafety
                        SmartTaskKind.RETURN_APPROACHING -> "Приближается контрольное время" to onOpenSafety
                        SmartTaskKind.RETURN_TIME_MISSING -> "Указать контрольное время" to onOpenSafety
                        SmartTaskKind.SAFETY_UNAVAILABLE -> "Проверить доступность SAFETY" to onOpenSafety
                        SmartTaskKind.JOURNAL_UNAVAILABLE -> "Проверить дневник" to { onNavigate(AppTab.DIARY) }
                        SmartTaskKind.ACTIVE_OUTINGS -> "Незавершённые выезды" to { onNavigate(AppTab.DIARY) }
                        SmartTaskKind.PREPARATION -> "Завершить подготовку" to { onOpenPlannerSection(PlannerWorkspaceSection.ALL) }
                        SmartTaskKind.PREPARATION_UNAVAILABLE -> "Проверить данные подготовки" to { onOpenPlannerSection(PlannerWorkspaceSection.ALL) }
                        SmartTaskKind.GEAR_REPAIR -> "Снаряжение требует ремонта" to onOpenGear
                        SmartTaskKind.GEAR_WORN -> "Проверить изношенное снаряжение" to onOpenGear
                        SmartTaskKind.GEAR_UNAVAILABLE -> "Проверить доступность GEAR" to onOpenGear
                    }
                    val urgent = task.kind in setOf(SmartTaskKind.RETURN_CHECK, SmartTaskKind.SAFETY_UNAVAILABLE, SmartTaskKind.RETURN_APPROACHING, SmartTaskKind.RETURN_TIME_MISSING)
                    val colors = MaterialTheme.colorScheme
                    androidx.compose.material3.Surface(
                        onClick = action,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = if (urgent) colors.errorContainer else colors.surfaceVariant,
                        contentColor = if (urgent) colors.onErrorContainer else colors.onSurfaceVariant
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(Modifier.weight(1f)) {
                                if (urgent) Text("Приоритет безопасности", style = MaterialTheme.typography.labelMedium)
                                Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                task.count?.let { Text("Количество: $it", style = MaterialTheme.typography.bodySmall) }
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                        }
                    }
                }
                if (tasks.size > 3) {
                    TextButton(onClick = { showAllTasks = !showAllTasks }) {
                        Text(if (showAllTasks) "Свернуть список" else "Все действия (${tasks.size})")
                    }
                }
                var showRecommendations by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
                SectionHeading("Рекомендации по ситуации")
                Text(when (contextTools.mode) {
                    ru.dikora.app.data.core.WorkspaceMode.SAFETY_REVIEW -> "Проверь контрольные сроки и доступность SAFETY"
                    ru.dikora.app.data.core.WorkspaceMode.ACTIVE_OUTING -> "Инструменты текущего выезда"
                    ru.dikora.app.data.core.WorkspaceMode.PREPARATION -> "Заверши подготовку"
                    ru.dikora.app.data.core.WorkspaceMode.PLANNING -> "Подготовь следующий выезд"
                    ru.dikora.app.data.core.WorkspaceMode.EXPLORE -> "Исследуй места и материалы"
                    ru.dikora.app.data.core.WorkspaceMode.UNKNOWN -> "Недостаточно данных для рекомендаций"
                }, style = MaterialTheme.typography.bodyMedium)
                val urgentContext = contextTools.mode == ru.dikora.app.data.core.WorkspaceMode.SAFETY_REVIEW
                if (!urgentContext && contextTools.shortcuts.isNotEmpty()) {
                    TextButton(onClick = { showRecommendations = !showRecommendations }) {
                        Text(if (showRecommendations) "Скрыть инструменты" else "Показать инструменты")
                    }
                }
                if (showRecommendations || urgentContext) contextTools.shortcuts.forEach { shortcut ->
                    OutlinedButton(onClick = {
                        when (shortcut) {
                            WorkspaceShortcut.SAFETY -> onOpenSafety()
                            WorkspaceShortcut.FIELD -> onOpenFieldMode(fieldPlanId, openOuting?.id)
                            WorkspaceShortcut.MAP -> onNavigate(AppTab.PLACES)
                            WorkspaceShortcut.PLANNER -> onOpenPlannerSection(PlannerWorkspaceSection.ALL)
                            WorkspaceShortcut.GEAR -> onOpenGear()
                            WorkspaceShortcut.OFFLINE -> onOpenOfflineCenter()
                            WorkspaceShortcut.WEATHER -> onOpenWeather()
                            WorkspaceShortcut.KNOWLEDGE -> onOpenKnowledge()
                            WorkspaceShortcut.AI -> onOpenAi()
                            WorkspaceShortcut.SEARCH -> onOpenSearch("")
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text(shortcut.label) }
                }
                SectionHeading("Мои инструменты")
                WorkspaceShortcutPanel { shortcut ->
                    when (shortcut) {
                        WorkspaceShortcut.PLANNER -> onOpenPlannerSection(PlannerWorkspaceSection.ALL)
                        WorkspaceShortcut.FIELD -> onOpenFieldMode(fieldPlanId, openOuting?.id)
                        WorkspaceShortcut.AI -> onOpenAi()
                        WorkspaceShortcut.SEARCH -> onOpenSearch("")
                        WorkspaceShortcut.MAP -> onNavigate(AppTab.PLACES)
                        WorkspaceShortcut.GEAR -> onOpenGear()
                        WorkspaceShortcut.SAFETY -> onOpenSafety()
                        WorkspaceShortcut.KNOWLEDGE -> onOpenKnowledge()
                        WorkspaceShortcut.WEATHER -> onOpenWeather()
                        WorkspaceShortcut.OFFLINE -> onOpenOfflineCenter()
                    }
                }
            }
        }

        if (!journalFlowLoaded || plannerResult == null) {
            item {
                Text("Загрузка выездов и планов…", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (journalFlowError != null || plannerResult is PlannerLoadResult.Failure) {
            item {
                Text("Не удалось загрузить часть данных. Проверьте журнал и планы.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
        }

        // Show the actual state of the journal, not a generic readiness claim.
        item {
            val outing = openOuting.takeIf { outingMode == HomeOutingMode.RESUME }
            val effectivePlace = outing?.let {
                val linkedPlaceId = placeVisitStore.effectivePlaceId(links, it.id, it.updatedAt)?.takeIf { id -> id in placeById }
                linkedPlaceId?.let { id -> placeById[id]?.name } ?: it.place
            }
            val heading = when (outingMode) {
                HomeOutingMode.LOADING -> "Проверяем выезды"
                HomeOutingMode.REVIEW -> "Проверь дневник"
                HomeOutingMode.RESUME -> outing?.title ?: "Продолжить выезд"
                HomeOutingMode.CREATE -> "Начать новый выезд"
            }
            val detail = when (outingMode) {
                HomeOutingMode.LOADING -> "Дождись чтения журнала перед созданием выезда."
                HomeOutingMode.REVIEW -> if (activeOutingIds.size > 1) "Найдено несколько незавершённых выездов." else "Состояние журнала не подтверждено."
                HomeOutingMode.RESUME -> if (outing?.status == OutingStatus.PAUSED) "Выезд на паузе" else "Активный выезд"
                HomeOutingMode.CREATE -> "В журнале нет незавершённых выездов."
            }
            Card(shape = DikoraTokens.cardRadiusLarge, modifier = Modifier.fillMaxWidth()) {
                Box(Modifier.fillMaxWidth().height(104.dp)) {
                    DikoraAssetImage("images/planner_hero.jpg", null, Modifier.fillMaxSize(), shape = DikoraTokens.cardRadiusLarge)
                    Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x99102B1C)))))
                }
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(heading, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (outing != null) {
                        Text(formatHomeDateRange(outing.startedAt, outing.completedAt ?: outing.startedAt), style = MaterialTheme.typography.bodySmall)
                        Text(effectivePlace?.takeIf { it.isNotBlank() } ?: "Место не указано", style = MaterialTheme.typography.bodySmall)
                    }
                    if (outingMode == HomeOutingMode.LOADING) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    } else {
                        DikoraPrimaryButton(modifier = Modifier.fillMaxWidth(), onClick = {
                            when (outingMode) {
                                HomeOutingMode.LOADING -> Unit
                                HomeOutingMode.REVIEW -> onNavigate(AppTab.DIARY)
                                HomeOutingMode.RESUME -> outing?.let {
                                    if (fieldPlanId != null) onOpenFieldMode(fieldPlanId, it.id) else onOpenOuting(it.id)
                                }
                                HomeOutingMode.CREATE -> onCreateOuting()
                            }
                        }) {
                            Text(when (outingMode) {
                                HomeOutingMode.LOADING -> "Загрузка"
                                HomeOutingMode.REVIEW -> "Открыть дневник"
                                HomeOutingMode.RESUME -> "Продолжить выезд"
                                HomeOutingMode.CREATE -> "Создать выезд"
                            })
                        }
                    }
                }
            }
        }

        // 4. Блок «Мои планы»
        item {
            SectionHeader(
                title = "Мои планы",
                actionText = "Все планы →",
                onActionClick = { onOpenPlannerSection(PlannerWorkspaceSection.ALL) }
            )
            Spacer(Modifier.height(8.dp))

            val plan = upcomingPlan ?: plans.firstOrNull { it.status !in setOf(PlannerStatus.COMPLETED, PlannerStatus.CANCELLED) }
            if (plan != null) {
                val planEndsAt = plan.startsAt + plan.durationMinutes * 60_000L
                val days = maxOf(1, ((plan.durationMinutes.toLong().coerceAtLeast(0L) + 1439L) / 1440L).toInt())
                val daysText = "$days ${pluralRu(days, "день", "дня", "дней")}"

                Card(
                    onClick = { onOpenPlan(plan.id) },
                    shape = DikoraTokens.cardRadius,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(14.dp))
                        ) {
                            DikoraAssetImage(
                                assetPath = "images/planner_hero.jpg",
                                contentDescription = plan.title,
                                modifier = Modifier.fillMaxSize(),
                                shape = RoundedCornerShape(14.dp)
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp)
                        ) {
                            Text(
                                plan.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.CalendarMonth,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    formatHomeDateRange(plan.startsAt, planEndsAt),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    shape = CircleShape,
                                    color = DikoraPalette.SageBadge
                                ) {
                                    Text(
                                        daysText,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = DikoraPalette.ForestGreen
                                    )
                                }
                            }
                        }

                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            } else if (plannerResult is PlannerLoadResult.Success) {
                Card(
                    onClick = onCreatePlan,
                    shape = DikoraTokens.cardRadius,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(14.dp))
                        ) {
                            DikoraAssetImage(
                                assetPath = "images/planner_hero.jpg",
                                contentDescription = "Создать план",
                                modifier = Modifier.fillMaxSize(),
                                shape = RoundedCornerShape(14.dp)
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp)
                        ) {
                            Text(
                                "Создать первый план",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Маршрут, даты, список снаряжения",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // 7. Все возможности DALVETER — переход ко всем разделам
        item {
            SectionHeader(title = "Все возможности")
            Spacer(Modifier.height(8.dp))
            DikoraClickableCard(
                onClick = onOpenCatalog,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DikoraAssetImage(
                        assetPath = "images/map_landscape.jpg",
                        contentDescription = "Все возможности",
                        modifier = Modifier.size(52.dp),
                        shape = DikoraTokens.controlRadius,
                        fallbackIcon = Icons.Rounded.Explore
                    )
                    Column(Modifier.padding(start = 14.dp).weight(1f)) {
                        Text("Все разделы DALVETER", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Карта, дневник, снаряжение, планы, погода, безопасность, AI-помощник, сообщество",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Открыть каталог", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.height(DikoraTokens.pageGutter))
        }

    }
    }
}

private fun greetingForNow(): String = when (java.time.LocalTime.now().hour) {
    in 5..11 -> "Доброе утро"
    in 12..17 -> "Добрый день"
    in 18..22 -> "Добрый вечер"
    else -> "Хорошего отдыха"
}

private fun homeStatusLine(openOuting: OutingEntity?, plan: PlannerPlan?): String = when {
    openOuting != null -> "${openOuting.status.label} · ${openOuting.title}"
    plan != null -> "Следующий план: ${plan.title}"
    else -> "Твоё личное пространство для выездов · офлайн"
}

private fun formatHomeDateRange(startsAt: Long, endsAt: Long = startsAt): String {
    val calStart = Calendar.getInstance().apply { timeInMillis = startsAt }
    val calEnd = Calendar.getInstance().apply { timeInMillis = endsAt }
    val monthNames = arrayOf("янв.", "февр.", "мар.", "апр.", "мая", "июн.", "июл.", "авг.", "сент.", "окт.", "нояб.", "дек.")
    val startMonth = monthNames[calStart.get(Calendar.MONTH)]
    val year = calStart.get(Calendar.YEAR)
    val startDay = calStart.get(Calendar.DAY_OF_MONTH)
    val endDay = calEnd.get(Calendar.DAY_OF_MONTH)
    return if (endsAt <= startsAt || (calStart.get(Calendar.YEAR) == calEnd.get(Calendar.YEAR) && calStart.get(Calendar.DAY_OF_YEAR) == calEnd.get(Calendar.DAY_OF_YEAR))) {
        "$startDay $startMonth $year"
    } else if (year != calEnd.get(Calendar.YEAR)) {
        "$startDay $startMonth $year – $endDay ${monthNames[calEnd.get(Calendar.MONTH)]} ${calEnd.get(Calendar.YEAR)}"
    } else if (calStart.get(Calendar.MONTH) == calEnd.get(Calendar.MONTH)) {
        "$startDay–$endDay $startMonth $year"
    } else {
        val endMonth = monthNames[calEnd.get(Calendar.MONTH)]
        "$startDay $startMonth – $endDay $endMonth $year"
    }
}

@Composable
private fun HomeOutingCard(outing: OutingEntity, placeName: String?, onClick: () -> Unit, onOpenPlace: (() -> Unit)?) {
    Card(onClick = onClick, shape = DikoraTokens.cardRadiusLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f)) {
                    Icon(if (outing.status == OutingStatus.ACTIVE) Icons.Rounded.Explore else Icons.Rounded.History, contentDescription = null, modifier = Modifier.padding(9.dp).size(20.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Spacer(Modifier.width(8.dp))
                StatusBadge(
                    text = "${outing.status.label.uppercase(Locale("ru"))} · ${outing.kind.label}",
                    containerColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.14f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Text(outing.title, modifier = Modifier.padding(top = 12.dp), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("${formatHomeDate(outing.startedAt)} · ${placeName ?: "Место не указано"}", modifier = Modifier.padding(top = 5.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Открыть JOURNAL  →", modifier = Modifier.weight(1f).padding(top = 12.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold)
                if (onOpenPlace != null) {
                    TextButton(onClick = onOpenPlace) { Text("Место") }
                }
            }
        }
    }
}

@Composable
private fun HomePlannerShortcutCard(plan: PlannerPlan, subtitle: String, onClick: () -> Unit) {
    Card(onClick = onClick, shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.CalendarMonth, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.padding(start = 10.dp).weight(1f)) {
                Text(plan.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("$subtitle · ${plan.type.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun HomeGearKitShortcutCard(name: String, availableItemCount: Int, onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick, modifier = Modifier.padding(top = 6.dp)) {
        Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Build, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.padding(start = 11.dp).weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Комплект GEAR · $availableItemCount доступных предметов по текущему каталогу", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Открыть комплект", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun HomePlanCard(plan: PlannerPlan, placeName: String?, gearCount: Int, preparationLabel: String?, onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusBadge(
                    text = "${plan.type.label} · ${plan.status.label}",
                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    contentColor = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    formatHomeDate(plan.startsAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(plan.title, modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(placeName, preparationLabel, if (gearCount > 0) "$gearCount предметов в выбранных комплектах" else null).joinToString(" · ").ifBlank { "Открой план: детали, чек-лист и комплект" }, modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Открыть план и комплект  →", modifier = Modifier.padding(top = 10.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun HomeSafetyCard(plan: SafetyPlan, pendingChecklistItems: Int?, onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusBadge(text = "${plan.status.label} · ${plan.type.label}")
                }
                Text(plan.title, modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    plan.returnAt?.let { "Контрольное возвращение: ${formatSafetyReturnAt(it)}${if (it < System.currentTimeMillis()) " · время прошло" else ""}" }
                        ?: "Контрольное время возвращения не указано",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                pendingChecklistItems?.let { count -> Text("Невыполненных пунктов чек-листов: $count", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Text("Локальное напоминание · GPS-контроль не выполняется", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun HomeWeatherObservationCard(
    observation: WeatherObservation,
    places: Map<String, PlaceEntry>,
    onClick: () -> Unit
) {
    val location = observation.mapPlaceId?.let(places::get)?.name
        ?: observation.locationName.ifBlank { "Место не указано" }
    val measurements = listOfNotNull(
        observation.temperatureC?.let { "${formatHomeNumber(it)} °C" },
        observation.windSpeedMps?.let { "ветер ${formatHomeNumber(it)} м/с" },
        observation.precipitationMm?.let { "осадки ${formatHomeNumber(it)} мм" },
        observation.pressureHpa?.let { "${formatHomeNumber(it)} гПа" }
    ).joinToString(" · ").ifBlank { "Показатели не заполнены" }
    DikoraClickableCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Cloud, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text("Последнее сохранённое наблюдение", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("$location · ${formatHomeDate(observation.observedAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(measurements, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                Text("Ручная запись · не текущий прогноз", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun HomeSavedForecastCard(forecast: WeatherForecast, locationName: String?, onClick: () -> Unit) {
    val point = forecast.current
    val measurements = listOfNotNull(
        point?.temperatureC?.let { "${formatHomeNumber(it)} °C" },
        point?.windSpeedMps?.let { "ветер ${formatHomeNumber(it)} м/с" },
        point?.precipitationMm?.let { "осадки ${formatHomeNumber(it)} мм" }
    ).joinToString(" · ").ifBlank { "В сохранённом прогнозе нет текущих показателей" }
    DikoraClickableCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Cloud, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text("Сохранённый прогноз погоды", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("${locationName ?: "Точка прогноза"} · получен ${formatHomeDate(forecast.fetchedAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(measurements, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                Text("Локальная копия · не автообновление", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun HomeForecastUnavailableCard(onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(26.dp))
            Column(Modifier.padding(start = 12.dp)) {
                Text("Нет доступных сохранённых данных", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("Открой погодный дневник для проверки источника и записей.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun formatHomeNumber(value: Double): String = String.format(Locale.ROOT, "%.1f", value).trimEnd('0').trimEnd('.')

private fun formatSafetyReturnAt(timestamp: Long): String = SimpleDateFormat("d MMM yyyy · HH:mm", Locale("ru")).format(Date(timestamp))

@Composable
private fun HomeEmptyAction(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String, actionLabel: String, onClick: () -> Unit) {
    Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(title, modifier = Modifier.padding(start = 10.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Text(body, modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onClick, modifier = Modifier.align(Alignment.End)) { Text(actionLabel) }
        }
    }
}

@Composable
private fun HomeQuietEmpty(message: String) {
    Text(message, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun HomeQuickAction(modifier: Modifier, title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick, modifier = modifier) {
        Row(Modifier.fillMaxWidth().heightIn(min = 76.dp).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(42.dp)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.padding(start = 10.dp).weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun HomeOutingRow(outing: OutingEntity, onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius),
                contentAlignment = Alignment.Center
            ) {
                Icon(if (outing.kind == OutingKind.FISHING) Icons.Rounded.Water else Icons.Rounded.Terrain, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.padding(start = 11.dp).weight(1f)) {
                Text(outing.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${outing.kind.label} · ${formatHomeDate(outing.startedAt)} · ${outing.status.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Открыть запись", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun HomePlaceRow(place: PlaceEntry, subtitle: String, onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick, modifier = Modifier.padding(top = 6.dp)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Place, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.padding(start = 10.dp).weight(1f)) {
                Text(place.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${place.category.label} · $subtitle", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Открыть место", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun HomeSummaryCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String, action: String, onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = action, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun HomeStatsCard(
    completed: Int,
    places: Int?,
    gearItems: Int?,
    gearKits: Int?,
    plans: Int?,
    knowledgeMaterials: Int?,
    outings: List<OutingEntity>
) {
    DikoraCard {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                HomeMetric("${outings.size}", "выездов", Modifier.weight(1f))
                places?.let { HomeMetric("$it", "мест", Modifier.weight(1f)) }
                if (gearItems != null && gearKits != null) HomeMetric("$gearItems / $gearKits", "предметов / комплектов", Modifier.weight(1.3f))
            }
            if (plans != null || knowledgeMaterials != null) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    plans?.let { HomeMetric("$it", "планов", Modifier.weight(1f)) }
                    knowledgeMaterials?.let { HomeMetric("$it", "материалов", Modifier.weight(1f)) }
                }
            }
            Text("Завершено выездов: $completed", modifier = Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (outings.isNotEmpty()) {
                Text("ВЫЕЗДЫ ПО ТИПАМ", modifier = Modifier.padding(top = 15.dp, bottom = 6.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                OutingKind.entries.forEach { kind ->
                    val count = outings.count { it.kind == kind }
                    if (count > 0) Text("${kind.label}  ·  $count", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("Последнее изменение: ${formatHomeDate(outings.maxOf(OutingEntity::updatedAt))}", modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun HomeMetric(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

private fun formatHomeDate(timestamp: Long): String = SimpleDateFormat("d MMM · HH:mm", Locale("ru")).format(Date(timestamp))

private fun pluralRu(value: Int, one: String, few: String, many: String): String {
    val lastTwo = value % 100
    val last = value % 10
    return when {
        lastTwo in 11..14 -> many
        last == 1 -> one
        last in 2..4 -> few
        else -> many
    }
}

@Composable
fun FeatureCatalogScreen(
    onBack: () -> Unit,
    onOpenGear: () -> Unit,
    onOpenPlanner: () -> Unit,
    onOpenKnowledge: () -> Unit,
    onOpenSafety: () -> Unit,
    onOpenWeather: () -> Unit = {},
    onOpenCommunity: () -> Unit = {},
    onOpenAi: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onOpenJournal: () -> Unit = {},
    onOpenFieldMode: () -> Unit = {},
    onOpenPlaces: () -> Unit = {},
    onOpenOfflineCenter: () -> Unit = {},
    onOpenBackupCenter: () -> Unit = {},
    onOpenControlCenter: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onSearchPersonalData: (String) -> Unit = {}
) {
    var searchQuery by remember { mutableStateOf("") }

    val capabilities = remember(
        onOpenJournal, onOpenFieldMode, onOpenPlaces, onOpenOfflineCenter,
        onOpenGear, onOpenPlanner, onOpenKnowledge, onOpenAi,
        onOpenWeather, onOpenSafety, onOpenCommunity, onOpenBackupCenter,
        onOpenControlCenter, onOpenProfile
    ) {
        listOf(
            // 1. Выезды и дневник
            CatalogItem(
                title = "Дневник выездов",
                subtitle = "Запись выездов, трофеи, заметки и история",
                moduleTag = "JOURNAL",
                group = "Выезды и дневник",
                icon = Icons.Rounded.Explore,
                imageAssetPath = "images/fishing_hero.jpg",
                keywords = listOf("выезд", "рыбалка", "охота", "дневник", "журнал", "трофеи", "улов", "journal", "начать рыбалку", "запись", "дневник охоты", "дневник рыбалки", "записи выездов"),
                action = onOpenJournal
            ),
            CatalogItem(
                title = "Полевой режим",
                subtitle = "Быстрая фиксация событий прямо на воде или в лесу",
                moduleTag = "FIELD MODE",
                group = "Выезды и дневник",
                icon = Icons.Rounded.Terrain,
                imageAssetPath = "images/hunting_hero.jpg",
                keywords = listOf("полевой режим", "поле", "активный выезд", "field mode", "быстрая запись", "событие"),
                action = onOpenFieldMode
            ),
            CatalogItem(
                title = "История и статистика",
                subtitle = "Все прошлые выезды, хронология и сводка",
                moduleTag = "JOURNAL",
                group = "Выезды и дневник",
                icon = Icons.Rounded.History,
                imageAssetPath = "images/home_hero.jpg",
                keywords = listOf("история", "статистика", "выезды", "архив", "прошлые выезды", "хронология"),
                action = onOpenJournal
            ),

            // 2. Карта и места
            CatalogItem(
                title = "Карта и личные места",
                subtitle = "Сохранённые точки стоянок, глубин, берегов и троп",
                moduleTag = "MAP",
                group = "Карта и места",
                icon = Icons.Rounded.Place,
                imageAssetPath = "images/map_landscape.jpg",
                keywords = listOf("места", "карта", "точка", "координаты", "добавить место", "сохранить точку", "стоянка", "водоем", "map", "gps"),
                action = onOpenPlaces
            ),
            CatalogItem(
                title = "Офлайн-карты",
                subtitle = "Загрузка и проверка пакетов территорий без интернета",
                moduleTag = "OFFLINE",
                group = "Карта и места",
                icon = Icons.Rounded.CloudOff,
                imageAssetPath = "images/map_landscape.jpg",
                keywords = listOf("офлайн карты", "офлайн", "пакеты карт", "загрузка карт", "карты без интернета"),
                action = onOpenOfflineCenter
            ),

            // 3. Снаряжение
            CatalogItem(
                title = "Каталог снаряжения",
                subtitle = "Спиннинги, катушки, приманки, палатки и уход",
                moduleTag = "GEAR",
                group = "Снаряжение",
                icon = Icons.Rounded.Build,
                imageAssetPath = "images/gear_hero.jpg",
                keywords = listOf("снаряжение", "вещи", "спиннинг", "катушка", "блесна", "приманка", "инвентарь", "gear", "посмотреть снаряжение", "что взять с собой", "собрать рюкзак", "рюкзак", "экипировка", "сбор снаряжения", "комплект снаряжения"),
                action = onOpenGear
            ),

            // 4. Планирование
            CatalogItem(
                title = "Планировщик поездок",
                subtitle = "Планы выездов, чек-листы и сбор экипировки",
                moduleTag = "PLANNER",
                group = "Планирование",
                icon = Icons.Rounded.CalendarMonth,
                imageAssetPath = "images/planner_hero.jpg",
                keywords = listOf("план", "поездка", "планирование", "чек-лист", "запланировать поездку", "подготовка", "planner", "задачи", "план поездки", "собрать рюкзак", "сбор экипировки"),
                action = onOpenPlanner
            ),

            // 5. Справочник
            CatalogItem(
                title = "Справочник и определители",
                subtitle = "Виды рыб, птиц, животных, правила ловли и безопасность",
                moduleTag = "KNOWLEDGE",
                group = "Справочник",
                icon = Icons.AutoMirrored.Rounded.MenuBook,
                imageAssetPath = "images/knowledge_hero.jpg",
                keywords = listOf("справочник", "энциклопедия", "рыбы", "щука", "окунь", "судак", "птицы", "животные", "следы", "правила", "knowledge", "найти статью о щуке", "справочник рыб", "определитель рыб", "рыбы россии"),
                action = onOpenKnowledge
            ),

            // 6. Погода
            CatalogItem(
                title = "Погода и наблюдения",
                subtitle = "Дневник погодных условий, давление, температура и ветер",
                moduleTag = "WEATHER",
                group = "Погода",
                icon = Icons.Rounded.Cloud,
                imageAssetPath = "images/weather_hero.jpg",
                keywords = listOf("погода", "прогноз", "ветер", "температура", "давление", "осадки", "weather", "открыть прогноз"),
                action = onOpenWeather
            ),

            // 7. Безопасность
            CatalogItem(
                title = "План безопасности",
                subtitle = "Контрольное время возвращения, памятки и чеклисты",
                moduleTag = "SAFETY",
                group = "Безопасность",
                icon = Icons.Rounded.Security,
                imageAssetPath = "images/safety_hero.jpg",
                keywords = listOf("безопасность", "план возвращения", "контрольное время", "памятка", "чеклист безопасности", "safety", "sos"),
                action = onOpenSafety
            ),

            // 8. Помощник
            CatalogItem(
                title = "Локальный помощник",
                subtitle = "Анализ записей устройства и ответы по справочнику",
                moduleTag = "INTELLIGENCE",
                group = "Помощник",
                icon = Icons.Rounded.AutoAwesome,
                imageAssetPath = null,
                keywords = listOf("помощник", "ai", "intelligence", "вопрос", "совет", "что взять на рыбалку", "поиск"),
                action = onOpenAi
            ),

            // 9. Сообщество
            CatalogItem(
                title = "Сообщество и публикации",
                subtitle = "Локальные черновики отчётов и профиль путешественника",
                moduleTag = "COMMUNITY",
                group = "Сообщество",
                icon = Icons.Rounded.Person,
                imageAssetPath = "images/community_hero.jpg",
                keywords = listOf("сообщество", "community", "публикация", "отчет", "черновик", "материалы"),
                action = onOpenCommunity
            ),

            // 10. Управление приложением
            CatalogItem(
                title = "Офлайн-центр",
                subtitle = "Статус локальных данных, кеша и пакетов территорий",
                moduleTag = "OFFLINE",
                group = "Управление приложением",
                icon = Icons.Rounded.CloudOff,
                imageAssetPath = null,
                keywords = listOf("офлайн центр", "offline center", "кеш", "пакеты", "состояние сети"),
                action = onOpenOfflineCenter
            ),
            CatalogItem(
                title = "Резервное копирование",
                subtitle = "Создание локального архива данных и проверка целостности",
                moduleTag = "BACKUP",
                group = "Управление приложением",
                icon = Icons.Rounded.CloudUpload,
                imageAssetPath = null,
                keywords = listOf("бэкап", "резервная копия", "сделать резервную копию", "архив", "экспорт", "backup"),
                action = onOpenBackupCenter
            ),
            CatalogItem(
                title = "Центр управления",
                subtitle = "Единый пульт контроля хранилищ и модулей",
                moduleTag = "CONTROL",
                group = "Управление приложением",
                icon = Icons.Rounded.Settings,
                imageAssetPath = null,
                keywords = listOf("центр управления", "контрольный центр", "control center", "пульт"),
                action = onOpenControlCenter
            ),
            CatalogItem(
                title = "Профиль и приватность",
                subtitle = "Настройки конфиденциальности и локальные согласия",
                moduleTag = "PROFILE",
                group = "Управление приложением",
                icon = Icons.Rounded.Lock,
                imageAssetPath = null,
                keywords = listOf("профиль", "настройки", "приватность", "конфиденциальность", "согласия"),
                action = onOpenProfile
            )
        )
    }

    val groupDescriptions = remember {
        mapOf(
            "Выезды и дневник" to "Запись выездов на охоту и рыбалку, полевой режим и история",
            "Карта и места" to "Личные точки, стоянки, спуски лодок, глубины и координаты",
            "Снаряжение" to "Инвентарь, готовые комплекты и отметки обслуживания",
            "Планирование" to "Подготовка поездок, маршруты, даты и чек-листы экипировки",
            "Справочник" to "Офлайн-энциклопедия: виды рыб, птиц, зверей, следы и правила",
            "Погода" to "Фактические наблюдения на водоёме и сохранённые прогнозы",
            "Безопасность" to "Контрольное время возвращения, памятки ЧС и правила выживания",
            "Помощник" to "Локальный помощник: поиск по записям и справочнику без интернета",
            "Сообщество" to "Личные черновики полевых отчётов и путевые заметки",
            "Управление приложением" to "Резервные копии, автономный режим, хранилища и приватность"
        )
    }

    val cleanQuery = searchQuery.trim().lowercase(Locale.ROOT).replace('ё', 'е')
    val queryWords = cleanQuery.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length >= 3 }
    val filteredCapabilities = if (cleanQuery.isBlank()) capabilities else {
        capabilities.filter { item ->
            val titleNorm = item.title.lowercase(Locale.ROOT).replace('ё', 'е')
            val subNorm = item.subtitle.lowercase(Locale.ROOT).replace('ё', 'е')
            val tagNorm = item.moduleTag.lowercase(Locale.ROOT)
            titleNorm.contains(cleanQuery) || subNorm.contains(cleanQuery) || tagNorm.contains(cleanQuery) ||
                item.keywords.any { kw ->
                    val kwNorm = kw.lowercase(Locale.ROOT).replace('ё', 'е')
                    kwNorm.contains(cleanQuery) || cleanQuery.contains(kwNorm) ||
                        (queryWords.isNotEmpty() && queryWords.any { word -> kwNorm.contains(word) || word.contains(kwNorm) })
                }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = DikoraTokens.pageGutter)
    ) {
        ScreenHeading("Все возможности DALVETER", "Единый каталог инструментов экосистемы")

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            label = { Text("Найти функцию") },
            placeholder = { Text("Например: добавить место, снаряжение, прогноз…") },
            singleLine = true,
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = if (searchQuery.isNotBlank()) ({
                IconButton(onClick = { searchQuery = "" }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Очистить")
                }
            }) else null
        )

        DikoraPrimaryButton(
            onClick = {
                if (searchQuery.isNotBlank()) onSearchPersonalData(searchQuery)
                else onOpenSearch()
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null)
            Text(if (searchQuery.isNotBlank()) "  Искать «$searchQuery» в личных записях" else "  Глобальный поиск по всем записям")
        }

        Spacer(Modifier.height(DikoraTokens.spaceMedium))

        if (cleanQuery.isNotBlank()) {
            Text(
                "Найдено функций: ${filteredCapabilities.size}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(8.dp))
            if (filteredCapabilities.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = DikoraTokens.cardRadius,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            "По запросу «$searchQuery» функция не найдена.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Возможно, это название статьи, трофея, сохранённой точки или снаряжения в твоём личном архиве.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                        )
                        Button(onClick = { onSearchPersonalData(searchQuery) }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Search, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Искать в личных записях и дневнике")
                        }
                    }
                }
            } else {
                filteredCapabilities.forEach { item ->
                    CatalogCapabilityCard(
                        title = item.title,
                        subtitle = item.subtitle,
                        moduleTag = item.moduleTag,
                        icon = item.icon,
                        imageAssetPath = item.imageAssetPath,
                        onClick = item.action
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
        } else {
            val grouped = capabilities.groupBy { it.group }
            grouped.forEach { (groupName, items) ->
                Column(Modifier.padding(top = 18.dp, bottom = 6.dp)) {
                    Text(
                        groupName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    groupDescriptions[groupName]?.let { desc ->
                        Text(
                            desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
                items.forEach { item ->
                    CatalogCapabilityCard(
                        title = item.title,
                        subtitle = item.subtitle,
                        moduleTag = item.moduleTag,
                        icon = item.icon,
                        imageAssetPath = item.imageAssetPath,
                        onClick = item.action
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
        }

        Spacer(Modifier.height(DikoraTokens.spaceLarge))
        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Назад на Главную") }
        Spacer(Modifier.height(88.dp))
    }
}

private data class CatalogItem(
    val title: String,
    val subtitle: String,
    val moduleTag: String,
    val group: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val imageAssetPath: String? = null,
    val keywords: List<String>,
    val action: () -> Unit
)

@Composable
private fun CatalogCapabilityCard(
    title: String,
    subtitle: String,
    moduleTag: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    imageAssetPath: String? = null,
    onClick: () -> Unit
) {
    DikoraClickableCard(onClick = onClick) {
        Row(
            Modifier.fillMaxWidth().padding(DikoraTokens.spaceMedium),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (imageAssetPath != null) {
                DikoraAssetImage(
                    assetPath = imageAssetPath,
                    contentDescription = title,
                    modifier = Modifier.size(44.dp),
                    shape = DikoraTokens.subtleRadius,
                    fallbackIcon = icon
                )
            } else {
                Box(
                    Modifier.size(44.dp).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
                }
            }
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    ) {
                        Text(
                            moduleTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun OutdoorHero(onStart: () -> Unit) {
    Box(Modifier.fillMaxWidth().heightIn(min = DikoraTokens.heroMinimumHeight).clip(DikoraTokens.heroRadius)) {
        OutdoorLandscape(Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, DikoraPalette.OverlayInk.copy(alpha = 0.85f)))))
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(DikoraTokens.spaceMedium)) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = DikoraPalette.ForestGreen.copy(alpha = 0.75f)
            ) {
                Text(
                    "ПОДГОТОВКА К ВЫЕЗДУ",
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = DikoraPalette.SoftIvory,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp
                )
            }
            Spacer(Modifier.height(4.dp))
            Text("Новый выезд", style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = FontWeight.Bold)
            Text("Сохрани детали и вернись к ним позже.", style = MaterialTheme.typography.bodySmall, color = DikoraPalette.SoftIvory)
            Spacer(Modifier.height(DikoraTokens.spaceSmall))
            DikoraPrimaryButton(
                onClick = onStart,
                modifier = Modifier.fillMaxWidth(),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = DikoraPalette.WarmIvory,
                    contentColor = DikoraPalette.ForestGreen
                )
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(DikoraTokens.spaceSmall))
                Text("Начать выезд", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun OutdoorLandscape(modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(DikoraPalette.LandscapeSky, DikoraPalette.LandscapeHorizon, DikoraPalette.NatureGreen)))
        drawCircle(DikoraPalette.LandscapeSun.copy(alpha = 0.82f), radius = 25.dp.toPx(), center = androidx.compose.ui.geometry.Offset(w * 0.77f, h * 0.26f))
        val farRidge = androidx.compose.ui.graphics.Path().apply {
            moveTo(0f, h * 0.64f)
            cubicTo(w * 0.20f, h * 0.41f, w * 0.25f, h * 0.58f, w * 0.44f, h * 0.49f)
            cubicTo(w * 0.63f, h * 0.38f, w * 0.76f, h * 0.61f, w, h * 0.42f)
            lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(farRidge, Brush.linearGradient(listOf(DikoraPalette.LandscapeRidge, DikoraPalette.NatureGreen), start = androidx.compose.ui.geometry.Offset(0f, h * 0.42f), end = androidx.compose.ui.geometry.Offset(w, h)))
        val nearRidge = androidx.compose.ui.graphics.Path().apply {
            moveTo(0f, h * 0.73f)
            cubicTo(w * 0.28f, h * 0.56f, w * 0.43f, h * 0.81f, w * 0.64f, h * 0.65f)
            cubicTo(w * 0.80f, h * 0.54f, w * 0.90f, h * 0.67f, w, h * 0.58f)
            lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(nearRidge, Brush.linearGradient(listOf(DikoraPalette.LandscapeForest, DikoraPalette.ForestGreen), start = androidx.compose.ui.geometry.Offset(w * 0.2f, h * 0.55f), end = androidx.compose.ui.geometry.Offset(w * 0.8f, h)))
    }
}

@Composable
fun DiaryScreen(store: LocalStore) {
    var selectedKind by remember { mutableStateOf(TripKind.FISHING) }
    var entries by remember { mutableStateOf(store.trips()) }
    var showDialog by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
        ScreenHeading("Мои выезды", "Истории, которые хочется сохранить")
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            TripKind.entries.forEach { kind ->
                FilterChip(selected = selectedKind == kind, onClick = { selectedKind = kind }, label = { Text(kind.label) }, leadingIcon = if (selectedKind == kind) ({ Icon(if (kind == TripKind.FISHING) Icons.Rounded.Water else Icons.Rounded.Terrain, null, Modifier.size(18.dp)) }) else null)
            }
        }
        Spacer(Modifier.height(18.dp))
        Button(onClick = { showDialog = true }, modifier = Modifier.fillMaxWidth().height(DikoraTokens.controlHeight), shape = DikoraTokens.controlRadius) {
            Icon(Icons.Rounded.Add, null)
            Spacer(Modifier.width(8.dp))
            Text("Начать выезд", fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(DikoraTokens.pageGutter))
        val visibleEntries = entries.filter { it.kind == selectedKind }
        if (visibleEntries.isEmpty()) {
            EmptyState(
                icon = if (selectedKind == TripKind.FISHING) Icons.Rounded.Water else Icons.Rounded.Terrain,
                title = "Пока здесь тихо",
                body = "Добавь первый выезд — и сохрани его название в своём дневнике."
            )
        } else {
            Text("ЗАПИСИ · ${visibleEntries.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.2.sp)
            Spacer(Modifier.height(DikoraTokens.spaceSmall))
            visibleEntries.forEach { entry ->
                TripCard(entry)
                Spacer(Modifier.height(DikoraTokens.spaceSmall))
            }
        }
        Spacer(Modifier.height(18.dp))
    }
    if (showDialog) {
        AddTripDialog(
            selectedKind = selectedKind,
            onDismiss = { showDialog = false },
            onSave = { title, kind ->
                entries = store.addTrip(title, kind)
                selectedKind = kind
                showDialog = false
            }
        )
    }
}

@Composable
fun ProfileScreen(
    darkTheme: Boolean,
    onDarkThemeChange: (Boolean) -> Unit,
    onOpenCommunity: () -> Unit,
    onOpenControlCenter: () -> Unit,
    onOpenOfflineCenter: () -> Unit,
    onOpenBackupCenter: () -> Unit
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 640.dp).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = DikoraTokens.pageGutter, vertical = DikoraTokens.spaceSmall),
            verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)
        ) {
            ru.dikora.app.ui.theme.DikoraScenicHeading(
                "Профиль",
                "Личные данные, настройки и резервные копии",
                "images/community_hero.jpg"
            )
            SectionHeading("Личный кабинет")
            FeatureRow("Мой профиль", "Имя, фото, интересы и видимость", Icons.Rounded.Person, onOpenCommunity)

            SectionHeading("Внешний вид")
            DikoraCard {
                Row(
                    Modifier.fillMaxWidth()
                        .heightIn(min = DikoraTokens.touchTarget)
                        .toggleable(value = darkTheme, role = Role.Switch, onValueChange = onDarkThemeChange)
                        .padding(DikoraTokens.spaceMedium),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (darkTheme) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(Modifier.padding(horizontal = DikoraTokens.spaceSmall).weight(1f)) {
                        Text("Тёмная тема", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (darkTheme) "Включена" else "Выключена",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = darkTheme, onCheckedChange = null)
                }
            }
            SectionHeading("Конфиденциальность")
            FeatureRow("Центр управления", "Приватность и диагностика хранилищ", Icons.Rounded.Settings, onOpenControlCenter)

            SectionHeading("Данные и офлайн")
            FeatureRow("Офлайн-центр", "Доступность модулей, данные и фотографии", Icons.Rounded.CloudOff, onOpenOfflineCenter)
            FeatureRow("Резервное копирование", "Создать или проверить архив", Icons.Rounded.CloudUpload, onOpenBackupCenter)
            Text("Доступность функций без сети и состояние локальных данных можно проверить в офлайн-центре. Архив помогает сохранить копию данных.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            SectionHeading("О приложении")
            DikoraCard {
                Row(Modifier.fillMaxWidth().padding(DikoraTokens.spaceMedium), verticalAlignment = Alignment.CenterVertically) {
                    DikoraNatureMark(Modifier.size(44.dp), MaterialTheme.colorScheme.primary)
                    Column(Modifier.padding(start = DikoraTokens.spaceSmall).weight(1f)) {
                        Text("DALVETER", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Версия " + ru.dikora.app.BuildConfig.VERSION_NAME, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun ScreenHeading(title: String, subtitle: String) {
    DikoraPageHeading(title, subtitle)
}

@Composable
private fun SectionHeading(title: String, caption: String = "") {
    DikoraSectionHeading(title = title, caption = caption)
}

@Composable
private fun FeatureRow(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(DikoraTokens.spaceMedium), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius), contentAlignment = Alignment.Center) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) }
            Column(Modifier.padding(start = 13.dp).weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun EmptyState(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String) {
    DikoraEmptyState(icon = icon, title = title, body = body)
}

@Composable
private fun TripCard(entry: TripEntry) {
    DikoraCard {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius), contentAlignment = Alignment.Center) {
                Icon(if (entry.kind == TripKind.FISHING) Icons.Rounded.Water else Icons.Rounded.Terrain, null, tint = MaterialTheme.colorScheme.primary)
            }
            Column(Modifier.padding(start = 13.dp)) {
                Text(entry.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${entry.kind.label} · ${formatDate(entry.createdAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun FutureFeatureCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String) {
    Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.padding(start = 13.dp).weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Surface(shape = DikoraTokens.subtleRadius, color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)) {
                Text("СКОРО", modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun AddTripDialog(selectedKind: TripKind, onDismiss: () -> Unit, onSave: (String, TripKind) -> Unit) {
    var title by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(selectedKind) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новый выезд", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text("Выбери направление и дай записи название.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TripKind.entries.forEach { option ->
                        FilterChip(selected = kind == option, onClick = { kind = option }, label = { Text(option.label) })
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Название выезда") }, placeholder = { Text("Например, выходные у озера") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = { if (title.isNotBlank()) onSave(title.trim(), kind) }, enabled = title.isNotBlank()) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

private fun formatDate(millis: Long): String = SimpleDateFormat("d MMM yyyy", Locale("ru")).format(Date(millis))

private data class HomeModule(
    val title: String,
    val subtitle: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val onClick: () -> Unit,
    val asset: String
)

@Composable
private fun HomeFeatureTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    asset: String
) {
    Card(
        onClick = onClick,
        modifier = modifier.heightIn(min = 76.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = DikoraPalette.ForestGreen)
    ) {
        Box(Modifier.fillMaxWidth().heightIn(min = 76.dp), contentAlignment = Alignment.BottomStart) {
            if (title == "Карта") HomeDecorativeContours(Modifier.matchParentSize())
            else DikoraAssetImage(asset, null, Modifier.matchParentSize(), shape = RoundedCornerShape(14.dp), maxEdge = 640)
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color(0x40102119), Color(0xE6102119)))))
            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val resource = when (title) {
                    "Карта" -> ru.dikora.app.R.drawable.ic_dalveter_map
                    "Знания" -> ru.dikora.app.R.drawable.ic_dalveter_book
                    "Снаряжение" -> ru.dikora.app.R.drawable.ic_dalveter_bag
                    "Планировщик" -> ru.dikora.app.R.drawable.ic_dalveter_calendar
                    "Дневник" -> ru.dikora.app.R.drawable.ic_dalveter_journal
                    else -> null
                }
                if (resource != null) Icon(androidx.compose.ui.res.painterResource(resource), contentDescription = null, modifier = Modifier.size(27.dp), tint = Color.White)
                else Icon(icon, contentDescription = null, modifier = Modifier.size(27.dp), tint = Color.White)
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                if (androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.3f) Text(subtitle, style = MaterialTheme.typography.labelSmall, color = Color.White)
            }
        }
    }
}

@Composable
private fun HomeQuickTile(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Card(onClick = onClick, modifier = modifier.heightIn(min = 72.dp), shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface), border = BorderStroke(1.dp, colors.outlineVariant)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = colors.primary)
            Text(title, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun HomeReferenceRecommendation(title: String, detail: String, asset: String, urgent: Boolean = false, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = if (urgent) colors.errorContainer else colors.surface),
        border = BorderStroke(1.dp, if (urgent) colors.error.copy(alpha = 0.4f) else colors.outlineVariant)) {
        Row(Modifier.fillMaxWidth().padding(6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            DikoraAssetImage(asset, null, Modifier.size(width = 76.dp, height = 60.dp), shape = RoundedCornerShape(9.dp), maxEdge = 320)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                    color = if (urgent) colors.onErrorContainer else colors.onSurface)
                if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodySmall,
                    color = if (urgent) colors.onErrorContainer else colors.onSurfaceVariant)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun HomeReferenceMini(title: String, detail: String, icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Card(onClick = onClick, modifier = modifier.heightIn(min = 64.dp), shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface), border = BorderStroke(1.dp, colors.outlineVariant)) {
        Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(detail, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun HomeReferencePlace(place: PlaceEntry, repository: PlaceRepository, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Card(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(11.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface), border = BorderStroke(1.dp, colors.outlineVariant)) {
        Column(Modifier.fillMaxWidth().padding(4.dp)) {
            val file = place.photoFileNames.firstOrNull()?.let { runCatching { repository.photoFile(it) }.getOrNull() }
            PlacePhoto(file, Modifier.fillMaxWidth().height(64.dp))
            Column(Modifier.padding(4.dp)) {
                Text(place.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(if (place.isFavorite) "Избранное" else place.category.label, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun HomeSeasonTile(name: String, description: String, asset: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(onClick = onClick, modifier = modifier.heightIn(min = 88.dp), shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = DikoraPalette.ForestGreen)) {
        Box(Modifier.fillMaxWidth().heightIn(min = 88.dp), contentAlignment = Alignment.BottomStart) {
            DikoraAssetImage("images/dalveter/season_$asset.webp", null, Modifier.matchParentSize(),
                shape = RoundedCornerShape(10.dp), maxEdge = 160)
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6102119)))))
            Column(Modifier.fillMaxWidth().padding(5.dp)) {
                Text(name, style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.Bold)
                Text(description, style = MaterialTheme.typography.labelSmall, color = Color.White)
            }
        }
    }
}

/** Decorative contour illustration, never cartographic or navigational data. */
@Composable
private fun HomeDecorativeContours(modifier: Modifier) {
    androidx.compose.foundation.Canvas(modifier.background(Brush.horizontalGradient(listOf(Color(0xFF3B6552), Color(0xFF1F3D2E))))) {
        val w = size.width
        val h = size.height
        repeat(13) { index ->
            val t = index / 12f
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(w * (0.25f + t * 0.9f), -h * 0.05f)
                cubicTo(w * (0.12f + t * 0.72f), h * 0.30f, w * (0.94f + t * 0.18f), h * 0.17f, w * (0.60f + t * 0.45f), h * 0.55f)
                cubicTo(w * (0.32f + t * 0.72f), h * 0.86f, w * (1.0f + t * 0.45f), h * 0.76f, w * (0.8f + t * 0.56f), h * 1.07f)
            }
            drawPath(path, Color.White.copy(alpha = 0.12f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 0.8.dp.toPx()))
        }
    }
}
