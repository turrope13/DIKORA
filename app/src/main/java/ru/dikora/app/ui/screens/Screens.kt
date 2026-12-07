package ru.dikora.app.ui.screens

import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.DikoraPalette
import ru.dikora.app.ui.theme.DikoraPrimaryButton
import ru.dikora.app.ui.theme.DikoraCard
import ru.dikora.app.ui.theme.DikoraClickableCard
import ru.dikora.app.ui.theme.DikoraSectionHeading
import ru.dikora.app.ui.theme.DikoraEmptyState
import ru.dikora.app.ui.theme.DikoraPageHeading
import ru.dikora.app.ui.theme.DikoraAssetImage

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Water
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
    var placesResult by remember(placeRepository) { mutableStateOf<PlaceLoadResult?>(null) }
    var gearResult by remember(gearRepository) { mutableStateOf<GearLoadResult?>(null) }
    var plannerResult by remember(plannerRepository) { mutableStateOf<PlannerLoadResult?>(null) }
    var prepResult by remember(gearPreparationStore) { mutableStateOf<PlannerGearPreparationLoadResult?>(null) }
    var visitsResult by remember(placeVisitStore) { mutableStateOf<PlaceVisitLoadResult?>(null) }
    var safetyResult by remember(safetyRepository) { mutableStateOf<SafetyLoadResult?>(null) }
    var knowledgeResult by remember(knowledgeRepository) { mutableStateOf<KnowledgeLoadResult?>(null) }
    var weatherResult by remember(weatherRepository) { mutableStateOf<WeatherLoadResult?>(null) }
    var communityResult by remember(communityRepository) { mutableStateOf<CommunityLoadResult?>(null) }
    var intelligenceAnswers by remember(aiRepository) { mutableStateOf<List<AiAnswer>>(emptyList()) }
    var intelligenceWarnings by remember(aiRepository) { mutableStateOf<List<String>>(emptyList()) }
    var intelligenceLoaded by remember(aiRepository) { mutableStateOf(false) }

    LaunchedEffect(refreshKey, communityRepository) {
        communityResult = withContext(Dispatchers.IO) {
            runCatching { communityRepository.load() }.getOrElse {
                CommunityLoadResult.Failure(it.message ?: "Не удалось прочитать материалы COMMUNITY.")
            }
        }
    }
    LaunchedEffect(refreshKey, aiRepository) {
        intelligenceLoaded = false
        val result = withContext(Dispatchers.IO) { runCatching { aiRepository.loadInsights() } }
        result.onSuccess { (answers, warnings) ->
            intelligenceAnswers = answers
            intelligenceWarnings = warnings
        }.onFailure { error ->
            intelligenceAnswers = emptyList()
            intelligenceWarnings = listOf(error.message ?: "Локальная аналитика временно недоступна.")
        }
        intelligenceLoaded = true
    }

    LaunchedEffect(refreshKey, placeRepository, gearRepository, plannerRepository, gearPreparationStore, placeVisitStore, safetyRepository, knowledgeRepository, weatherRepository) {
        val snapshot = withContext(Dispatchers.IO) {
            listOf(
                runCatching { placeRepository.loadPlaces() }.getOrElse { PlaceLoadResult.Failure(it.message ?: "Не удалось прочитать места.") },
                runCatching { gearRepository.load() }.getOrElse { GearLoadResult.Failure(it.message ?: "Не удалось прочитать снаряжение.") },
                runCatching { plannerRepository.load() }.getOrElse { PlannerLoadResult.Failure(it.message ?: "Не удалось прочитать планы.") },
                runCatching { placeVisitStore.load() }.getOrElse { PlaceVisitLoadResult.Failure(it.message ?: "Не удалось прочитать историю мест.") },
                runCatching { gearPreparationStore.load() }.getOrElse { PlannerGearPreparationLoadResult.Failure(it.message ?: "Не удалось прочитать подготовку к выездам.") },
                runCatching { safetyRepository.load() }.getOrElse { SafetyLoadResult.Failure(it.message ?: "Не удалось прочитать планы SAFETY.") },
                runCatching { knowledgeRepository.load() }.getOrElse { KnowledgeLoadResult.Failure(it.message ?: "Не удалось прочитать библиотеку KNOWLEDGE.") },
                runCatching { weatherRepository.load() }.getOrElse { WeatherLoadResult.Failure(it.message ?: "Не удалось прочитать погодный дневник.") }
            )
        }
        placesResult = snapshot[0] as PlaceLoadResult
        gearResult = snapshot[1] as GearLoadResult
        plannerResult = snapshot[2] as PlannerLoadResult
        visitsResult = snapshot[3] as PlaceVisitLoadResult
        prepResult = snapshot[4] as PlannerGearPreparationLoadResult
        safetyResult = snapshot[5] as SafetyLoadResult
        knowledgeResult = snapshot[6] as KnowledgeLoadResult
        weatherResult = snapshot[7] as WeatherLoadResult
    }

    val places = (placesResult as? PlaceLoadResult.Success)?.places.orEmpty()
    val gear = (gearResult as? GearLoadResult.Success)?.snapshot
    val plans = (plannerResult as? PlannerLoadResult.Success)?.plans.orEmpty()
    val preparationStates = (prepResult as? PlannerGearPreparationLoadResult.Success)?.states
    val incompletePreparationPlans = if (preparationStates != null && gear != null) plans.filter { plan ->
        plan.status !in setOf(PlannerStatus.COMPLETED, PlannerStatus.CANCELLED) &&
            plannerPreparationProgress(plan, gear.kits, gear.items, preparationStates).hasIncomplete
    }.sortedBy { it.startsAt } else emptyList()
    val localToday = LocalDate.now(ZoneId.systemDefault())
    val todayPlans = plans.filter { plan ->
        plan.status !in setOf(PlannerStatus.COMPLETED, PlannerStatus.CANCELLED) &&
            Instant.ofEpochMilli(plan.startsAt).atZone(ZoneId.systemDefault()).toLocalDate() == localToday
    }.sortedBy { it.startsAt }
    val now = System.currentTimeMillis()
    val openOuting = outings.firstOrNull { it.status == OutingStatus.ACTIVE || it.status == OutingStatus.PAUSED }
    val upcomingPlan = plans.asSequence()
        .filter { it.startsAt >= now && it.status in setOf(PlannerStatus.DRAFT, PlannerStatus.PLANNED, PlannerStatus.PREPARING) }
        .minByOrNull(PlannerPlan::startsAt)
    val placeById = places.associateBy(PlaceEntry::id)
    val links = (visitsResult as? PlaceVisitLoadResult.Success)?.links.orEmpty()
    val recentlyUsedIds = if (visitsResult is PlaceVisitLoadResult.Success) {
        outings.sortedByDescending(OutingEntity::startedAt).mapNotNull { outing ->
            placeVisitStore.effectivePlaceId(links, outing.id, outing.updatedAt)
        }.distinct().filter { it in placeById }.take(3)
    } else emptyList()
    val favoritePlaces = places.filter(PlaceEntry::isFavorite).sortedByDescending(PlaceEntry::createdAt).take(3)
    val recentOutings = outings.sortedByDescending(OutingEntity::startedAt).take(3)
    val completedCount = outings.count { it.status == OutingStatus.COMPLETED }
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
    val fieldPlanId = if (openOuting == null) upcomingPlan?.id else plans.singleOrNull { openOuting.id in it.linkedOutingIds }?.id

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = DikoraTokens.pageGutter,
            end = DikoraTokens.pageGutter,
            top = DikoraTokens.spaceMedium,
            bottom = DikoraTokens.pageGutter
        ),
        verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)
    ) {
        // 1. Компактная шапка DIKORA & 2. Приветствие и краткий статус
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(top = DikoraTokens.spaceTight)
            ) {
                LogoMark(38.dp)
                Column(Modifier.padding(start = DikoraTokens.spaceSmall).weight(1f)) {
                    Text("DIKORA", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                    Text("ЛИЧНОЕ ПРОСТРАНСТВО ДЛЯ ВЫЕЗДОВ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 0.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = onOpenOfflineCenter, modifier = Modifier.size(DikoraTokens.touchTarget)) {
                    Icon(Icons.Rounded.CloudOff, contentDescription = "Открыть офлайн-центр", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = { onNavigate(AppTab.PROFILE) }, modifier = Modifier.size(DikoraTokens.touchTarget)) {
                    Icon(Icons.Rounded.Person, contentDescription = "Открыть профиль", tint = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.height(DikoraTokens.spaceSmall))
            Text(greetingForNow(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(
                journalFlowError?.let { "Дневник временно недоступен. Исходные записи не изменены." }
                    ?: if (!journalFlowLoaded) "Загружаем статус…" else homeStatusLine(openOuting, upcomingPlan),
                style = MaterialTheme.typography.bodyMedium,
                color = if (journalFlowError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                shape = DikoraTokens.controlRadius,
                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f),
                modifier = Modifier.padding(top = 6.dp)
            ) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                    Text("  Гость · данные хранятся на устройстве", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.height(DikoraTokens.spaceSmall))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(125.dp)
                    .clip(DikoraTokens.cardRadius)
            ) {
                DikoraAssetImage(
                    assetPath = "images/home_hero.jpg",
                    contentDescription = "Атмосфера дикой природы",
                    modifier = Modifier.matchParentSize(),
                    shape = DikoraTokens.cardRadius
                )
                Box(
                    Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, DikoraPalette.OverlayInk.copy(alpha = 0.85f))
                            )
                        )
                )
                Column(
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = DikoraPalette.ForestGreen.copy(alpha = 0.75f)
                    ) {
                        Text(
                            "ЛИЧНАЯ ЭКОСИСТЕМА ДИКОЙ ПРИРОДЫ",
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = DikoraPalette.SoftIvory,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Тайга, реки и озёра · Офлайн на устройстве",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 3. Карточка активного выезда, если он существует
        if (openOuting != null) {
            item {
                SectionHeading("Активный выезд", "СЕЙЧАС В ПОЛЕ")
                val outing = openOuting
                val linkedPlaceId = placeVisitStore.effectivePlaceId(links, outing.id, outing.updatedAt)?.takeIf { it in placeById }
                HomeOutingCard(
                    outing = outing,
                    placeName = linkedPlaceId?.let { placeById[it]?.name } ?: outing.place,
                    onClick = { onOpenOuting(outing.id) },
                    onOpenPlace = linkedPlaceId?.let { id -> { onOpenPlace(id) } }
                )
            }
        }

        // 4. Крупные основные действия: Начать выезд, Сохранить место, Создать план
        item {
            SectionHeading("Основные действия")
            DikoraPrimaryButton(
                onClick = {
                    if (openOuting != null) onOpenFieldMode(fieldPlanId, openOuting.id)
                    else onCreateOuting()
                },
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(Icons.Rounded.Explore, contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (openOuting != null) "Продолжить в полевом режиме" else "Начать выезд",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(DikoraTokens.spaceSmall))
            Row(
                horizontalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall),
                modifier = Modifier.fillMaxWidth()
            ) {
                HomeQuickAction(
                    modifier = Modifier.weight(1f),
                    title = "Сохранить место",
                    subtitle = "Точка на карте",
                    icon = Icons.Rounded.Place,
                    onClick = onCreatePlace
                )
                HomeQuickAction(
                    modifier = Modifier.weight(1f),
                    title = "Создать план",
                    subtitle = "Подготовка выезда",
                    icon = Icons.Rounded.CalendarMonth,
                    onClick = onCreatePlan
                )
            }
        }

        // 5. Блок «Продолжить» — незавершённые действия и ближайший план
        item {
            SectionHeading("Продолжить", "БЛИЖАЙШИЙ ПЛАН")
            when {
                upcomingPlan != null -> {
                    HomePlanCard(
                        plan = upcomingPlan,
                        placeName = upcomingPlan.placeId?.let(placeById::get)?.name,
                        gearCount = gear?.let { snapshot ->
                            val currentItemIds = snapshot.items.mapTo(mutableSetOf()) { it.id }
                            snapshot.kits.filter { it.id in upcomingPlan.gearKitIds }
                                .flatMap { it.itemIds }.distinct().count { it in currentItemIds }
                        } ?: 0,
                        preparationLabel = if (gear != null && preparationStates != null) {
                            val progress = plannerPreparationProgress(upcomingPlan, gear.kits, gear.items, preparationStates)
                            if (progress.totalWork == 0) "Подготовка не задана" else "Подготовка ${progress.percent}%"
                        } else null,
                        onClick = { onOpenPlan(upcomingPlan.id) }
                    )
                }
                incompletePreparationPlans.isNotEmpty() -> {
                    val plan = incompletePreparationPlans.first()
                    val progress = plannerPreparationProgress(plan, gear?.kits.orEmpty(), gear?.items.orEmpty(), preparationStates.orEmpty())
                    HomePlannerShortcutCard(plan, "Подготовка ${progress.percent}% · ${plan.status.label}") { onOpenPlan(plan.id) }
                }
                else -> {
                    HomeQuietEmpty("Нет запланированных поездок или незавершённой подготовки.")
                }
            }
        }

        // 6. Последние записи дневника
        item {
            SectionHeading("Последние записи дневника", "ДНЕВНИК")
            when {
                !journalFlowLoaded -> HomeQuietEmpty("Загружаем историю выездов…")
                journalFlowError != null -> HomeQuietEmpty("История выездов временно недоступна: ${journalFlowError}")
                recentOutings.isEmpty() -> HomeQuietEmpty("Здесь появятся твои записи выездов и трофеев.")
                else -> {
                    recentOutings.forEach { outing ->
                        HomeOutingRow(outing, onClick = { onOpenOuting(outing.id) })
                        Spacer(Modifier.height(6.dp))
                    }
                    TextButton(onClick = { onNavigate(AppTab.DIARY) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Все записи дневника  →")
                    }
                }
            }
        }

        // 7. Компактный блок снаряжения
        item {
            SectionHeading("Снаряжение", "ИНВЕНТАРЬ")
            when (gearResult) {
                null -> HomeQuietEmpty("Загружаем каталог снаряжения…")
                is GearLoadResult.Failure -> HomeQuietEmpty("Каталог снаряжения временно недоступен.")
                is GearLoadResult.Success -> {
                    val items = gear?.items.orEmpty()
                    val itemCount = items.size
                    val kitCount = gear?.kits?.size ?: 0
                    val directionCount = items.map { it.direction }.distinct().size
                    val gearSummary = "$kitCount ${pluralRu(kitCount, "комплект", "комплекта", "комплектов")} · $directionCount ${pluralRu(directionCount, "направление", "направления", "направлений")}"
                    HomeSummaryCard(
                        icon = Icons.Rounded.Build,
                        title = if (itemCount == 0) "Инвентарь пока пуст" else "$itemCount ${pluralRu(itemCount, "предмет", "предмета", "предметов")}",
                        body = gearSummary,
                        action = "Открыть снаряжение",
                        onClick = onOpenGear
                    )
                }
            }
        }

        // 8. Погода и безопасность
        item {
            SectionHeading("Погода и безопасность")
            when (val result = weatherResult) {
                null -> HomeQuietEmpty("Загружаем погодные данные…")
                is WeatherLoadResult.Failure -> HomeEmptyAction(
                    Icons.Rounded.CloudOff,
                    "Погодный дневник недоступен",
                    "Не удалось прочитать сохранённые данные; исходная запись не изменена.",
                    "Открыть погоду",
                    onOpenWeather
                )
                is WeatherLoadResult.Success -> {
                    val observation = result.observations.maxByOrNull(WeatherObservation::observedAt)
                    val forecast = result.forecasts.maxByOrNull(WeatherForecast::fetchedAt)
                    val forecastLocation = forecast?.let { saved -> result.locations.singleOrNull { it.id == saved.locationId } }
                    when {
                        observation != null -> HomeWeatherObservationCard(observation, placeById, onOpenWeather)
                        forecast != null -> HomeSavedForecastCard(forecast, forecastLocation?.name, onOpenWeather)
                        else -> HomeForecastUnavailableCard(onOpenWeather)
                    }
                }
            }
            if (activeSafetyPlan != null) {
                Spacer(Modifier.height(6.dp))
                HomeSafetyCard(activeSafetyPlan, safetyChecklistPending, onOpenSafety)
            }
        }

        // 9. Кнопка «Все возможности»
        item {
            SectionHeading("Все возможности")
            DikoraClickableCard(
                onClick = onOpenCatalog,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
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
                        Text("Все возможности DIKORA", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Каталог 10 разделов: выезды, карта, снаряжение, планирование, справочник, погода, безопасность, помощник, сообщество, управление",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(Icons.Rounded.ArrowForward, contentDescription = "Открыть каталог", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(Modifier.height(DikoraTokens.pageGutter))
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
            Icon(Icons.Rounded.ArrowForward, contentDescription = "Открыть комплект", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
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
                Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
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
            Icon(Icons.Rounded.Cloud, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text("Сохранённый прогноз · ${forecast.status().label}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("${locationName ?: "Место не указано"} · получен ${formatHomeDate(forecast.fetchedAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(measurements, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                Text("Источник: ${forecast.sourceName} · ${forecast.attribution}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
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
                Text("Прогноз не подключён", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("Сохранённых наблюдений нет. Погодные значения не имитируются.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            Icon(Icons.Rounded.ArrowForward, contentDescription = "Открыть запись", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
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
            Icon(Icons.Rounded.ArrowForward, contentDescription = "Открыть место", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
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
            Icon(Icons.Rounded.ArrowForward, contentDescription = action, tint = MaterialTheme.colorScheme.onSurfaceVariant)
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
                icon = Icons.Rounded.MenuBook,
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
        ScreenHeading("Все возможности DIKORA", "Единый каталог инструментов экосистемы")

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
            Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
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
fun ProfileScreen(darkTheme: Boolean, onDarkThemeChange: (Boolean) -> Unit, onOpenCommunity: () -> Unit = {}, onOpenControlCenter: () -> Unit = {}, onOpenOfflineCenter: () -> Unit = {}) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
        ScreenHeading("Профиль", "Настрой DIKORA под себя")
        Card(shape = DikoraTokens.cardRadiusLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(54.dp).background(MaterialTheme.colorScheme.primary, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Person, null, tint = MaterialTheme.colorScheme.onPrimary)
                }
                Column(Modifier.padding(start = 14.dp).weight(1f)) {
                    Text("Гость DIKORA", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Локальный профиль · без регистрации", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(DikoraTokens.spaceSmall))
        TextButton(onClick = onOpenCommunity, modifier = Modifier.fillMaxWidth()) { Text("Открыть локальный профиль участника COMMUNITY  →") }
        Spacer(Modifier.height(DikoraTokens.spaceSmall))
        ActionCard(
            modifier = Modifier.fillMaxWidth(),
            title = "Офлайн-центр",
            subtitle = "Локальные данные, фотографии и доступность модулей",
            icon = Icons.Rounded.CloudOff,
            onClick = onOpenOfflineCenter
        )
        Spacer(Modifier.height(DikoraTokens.spaceSmall))
        ActionCard(
            modifier = Modifier.fillMaxWidth(),
            title = "Центр управления DIKORA",
            subtitle = "Настройки, приватность, мои данные и помощь",
            icon = Icons.Rounded.Settings,
            onClick = onOpenControlCenter
        )
        Spacer(Modifier.height(24.dp))
        SectionHeading("Настройки", "")
        Spacer(Modifier.height(DikoraTokens.spaceSmall))
        Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (darkTheme) Icons.Rounded.DarkMode else Icons.Rounded.LightMode, null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.padding(start = 13.dp).weight(1f)) {
                    Text("Тёмная тема", fontWeight = FontWeight.SemiBold)
                    Text(if (darkTheme) "Комфортно в сумерках" else "Светлая природная палитра", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = darkTheme, onCheckedChange = onDarkThemeChange)
            }
        }
        Spacer(Modifier.height(24.dp))
        SectionHeading("Данные", "")
        Spacer(Modifier.height(DikoraTokens.spaceSmall))
        ActionCard(
            modifier = Modifier.fillMaxWidth(),
            title = "Локальное резервное копирование",
            subtitle = "Создание локального архива данных в Офлайн-центре · без облачной отправки",
            icon = Icons.Rounded.CloudUpload,
            onClick = onOpenOfflineCenter
        )
        Spacer(Modifier.height(24.dp))
        SectionHeading("О приложении", "")
        Spacer(Modifier.height(DikoraTokens.spaceSmall))
        Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Info, null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.padding(start = 13.dp)) {
                    Text("DIKORA", fontWeight = FontWeight.Bold)
                    Text("Локальные инструменты для выездов", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(DikoraTokens.pageGutter))
    }
}

@Composable
private fun ScreenHeading(title: String, subtitle: String) {
    DikoraPageHeading(title, subtitle)
}

@Composable
private fun SectionHeading(title: String, caption: String) {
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
            Icon(Icons.Rounded.ArrowForward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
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
