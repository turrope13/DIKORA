package ru.dikora.app.ui.screens

import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.DikoraPalette
import ru.dikora.app.ui.theme.DikoraPrimaryButton
import ru.dikora.app.ui.theme.DikoraCard
import ru.dikora.app.ui.theme.DikoraClickableCard
import ru.dikora.app.ui.theme.DikoraSectionHeading
import ru.dikora.app.ui.theme.DikoraEmptyState
import ru.dikora.app.ui.theme.DikoraPageHeading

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
    var homeSearchQuery by remember { mutableStateOf("") }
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
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LogoMark(44.dp)
                Column(Modifier.padding(start = DikoraTokens.spaceSmall).weight(1f)) {
                    Text("DIKORA", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
                    Text("ЛИЧНОЕ ПРОСТРАНСТВО ДЛЯ ВЫЕЗДОВ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 0.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = onOpenOfflineCenter, modifier = Modifier.size(DikoraTokens.touchTarget)) {
                    Icon(Icons.Rounded.CloudOff, contentDescription = "Открыть офлайн-центр", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = { onNavigate(AppTab.PROFILE) }, modifier = Modifier.size(DikoraTokens.touchTarget)) {
                    Icon(Icons.Rounded.Person, contentDescription = "Открыть профиль", tint = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.height(DikoraTokens.spaceMedium))
            Surface(shape = DikoraTokens.controlRadius, color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f)) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                    Text("  Гость · данные на устройстве", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.height(DikoraTokens.spaceSmall))
            Text(greetingForNow(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(
                journalFlowError?.let { "JOURNAL временно недоступен. Историю не удалось прочитать; исходные данные не изменены." }
                    ?: if (!journalFlowLoaded) "Загружаем локальную историю JOURNAL…" else homeStatusLine(openOuting, upcomingPlan),
                style = MaterialTheme.typography.bodyMedium,
                color = if (journalFlowError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = homeSearchQuery,
                onValueChange = { homeSearchQuery = it },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                label = { Text("Поиск по DIKORA") },
                placeholder = { Text("Выезды, места, снаряжение…") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { onOpenSearch(homeSearchQuery) }) {
                        Icon(Icons.Rounded.Search, contentDescription = "Искать по DIKORA")
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onOpenSearch(homeSearchQuery) })
            )
            DikoraPrimaryButton(
                onClick = {
                    if (journalFlowError != null || !journalFlowLoaded) onNavigate(AppTab.DIARY)
                    else onOpenFieldMode(fieldPlanId, openOuting?.id)
                },
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
            ) {
                Icon(Icons.Rounded.Explore, contentDescription = null)
                Text(when {
                    journalFlowError != null -> "  Проверить JOURNAL"
                    !journalFlowLoaded -> "  Открыть JOURNAL"
                    openOuting != null -> "  Продолжить в FIELD MODE"
                    upcomingPlan != null -> "  Открыть подготовку поездки"
                    else -> "  Открыть FIELD MODE"
                })
            }
        }

        item {
            SectionHeading("Быстрые действия", "")
            Row(horizontalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall), modifier = Modifier.fillMaxWidth()) {
                when {
                    journalFlowError != null -> HomeQuickAction(Modifier.weight(1f), "Открыть JOURNAL", "Проверить локальную историю", Icons.Rounded.Explore) { onNavigate(AppTab.DIARY) }
                    !journalFlowLoaded -> HomeQuickAction(Modifier.weight(1f), "Загрузка JOURNAL", "Сначала проверим активный выезд", Icons.Rounded.Explore) { onNavigate(AppTab.DIARY) }
                    openOuting == null -> HomeQuickAction(Modifier.weight(1f), "Начать выезд", "Рыбалка или охота", Icons.Rounded.Explore, onCreateOuting)
                    else -> HomeQuickAction(Modifier.weight(1f), "Открыть выезд", "Продолжить JOURNAL", Icons.Rounded.Explore) { onOpenOuting(openOuting.id) }
                }
                HomeQuickAction(Modifier.weight(1f), "Создать план", "Подготовить поездку", Icons.Rounded.CalendarMonth, onCreatePlan)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall), modifier = Modifier.fillMaxWidth()) {
                HomeQuickAction(Modifier.weight(1f), "Сохранить место", "Личная точка MAP", Icons.Rounded.Place, onCreatePlace)
                HomeQuickAction(Modifier.weight(1f), "Добавить снаряжение", "Новый предмет GEAR", Icons.Rounded.Build, onCreateGearItem)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall), modifier = Modifier.fillMaxWidth()) {
                HomeQuickAction(Modifier.weight(1f), "Погода", "Дневник · прогноз при подключении", Icons.Rounded.CloudOff, onOpenWeather)
                HomeQuickAction(Modifier.weight(1f), "Спросить AI", "Локально и с разрешения", Icons.Rounded.AutoAwesome, onOpenAi)
            }
        }

        item {
            SectionHeading("Текущий выезд", "JOURNAL")
            when {
                !journalFlowLoaded -> HomeQuietEmpty("Загружаем текущий статус JOURNAL…")
                journalFlowError != null -> HomeQuietEmpty("Не удалось проверить активный выезд: ${journalFlowError}. Исходные записи не изменены.")
                openOuting != null -> {
                    val outing = openOuting
                    val linkedPlaceId = placeVisitStore.effectivePlaceId(links, outing.id, outing.updatedAt)?.takeIf { it in placeById }
                    HomeOutingCard(
                        outing = outing,
                        placeName = linkedPlaceId?.let { placeById[it]?.name } ?: outing.place,
                        onClick = { onOpenOuting(outing.id) },
                        onOpenPlace = linkedPlaceId?.let { id -> { onOpenPlace(id) } }
                    )
                }
                else -> HomeEmptyAction(
                    icon = Icons.Rounded.Explore,
                    title = "Готов к рыбалке или охоте?",
                    body = "Выбери направление и начни запись фактического выезда.",
                    actionLabel = "Начать выезд",
                    onClick = onCreateOuting
                )
            }
        }

        item {
            SectionHeading("Ближайший план", "PLANNER")
            when (val result = plannerResult) {
                null -> HomeQuietEmpty("Загружаем ближайший план…")
                is PlannerLoadResult.Failure -> HomeQuietEmpty("Планы временно недоступны. Исходные данные не изменены.")
                is PlannerLoadResult.Success -> if (upcomingPlan != null) {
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
                } else {
                    HomeEmptyAction(
                        icon = Icons.Rounded.CalendarMonth,
                        title = "Нет ближайшего запланированного выезда",
                        body = "Собери детали поездки и комплект заранее.",
                        actionLabel = "Создать план",
                        onClick = onCreatePlan
                    )
                }
            }
        }

        item {
            SectionHeading("Планы на сегодня", "PLANNER")
            when (val result = plannerResult) {
                null -> HomeQuietEmpty("Загружаем планы на сегодня…")
                is PlannerLoadResult.Failure -> HomeQuietEmpty("Планы на сегодня временно недоступны.")
                is PlannerLoadResult.Success -> if (todayPlans.isEmpty()) HomeQuietEmpty("На сегодня планов нет.")
                else todayPlans.take(3).forEach { plan ->
                    HomePlannerShortcutCard(plan, SimpleDateFormat("HH:mm", Locale("ru")).format(Date(plan.startsAt))) { onOpenPlan(plan.id) }
                }
            }
            TextButton(onClick = { onOpenPlannerSection(PlannerWorkspaceSection.CALENDAR) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.CalendarMonth, null); Text("Календарь планов  →")
            }
        }

        item {
            SectionHeading("Подготовка", "PLANNER")
            when {
                prepResult == null -> HomeQuietEmpty("Загружаем подготовку планов…")
                prepResult is PlannerGearPreparationLoadResult.Failure -> HomeQuietEmpty("Локальная подготовка временно недоступна; планы не изменены.")
                plannerResult is PlannerLoadResult.Failure || gearResult is GearLoadResult.Failure -> HomeQuietEmpty("Для сводки подготовки временно недоступны планы или GEAR.")
                plannerResult !is PlannerLoadResult.Success || gear == null -> HomeQuietEmpty("Загружаем планы и GEAR…")
                incompletePreparationPlans.isEmpty() -> HomeQuietEmpty("Незавершённой подготовки нет.")
                else -> {
                    Text("Планов с незавершённой подготовкой: ${incompletePreparationPlans.size}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    incompletePreparationPlans.take(2).forEach { plan ->
                        val progress = plannerPreparationProgress(plan, gear?.kits.orEmpty(), gear?.items.orEmpty(), preparationStates.orEmpty())
                        HomePlannerShortcutCard(plan, "Подготовка ${progress.percent}% · ${plan.status.label}") { onOpenPlan(plan.id) }
                    }
                    TextButton(onClick = { onOpenPlannerSection(PlannerWorkspaceSection.PREPARATION) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Открыть подготовку всех планов  →")
                    }
                }
            }
        }

        item {
            SectionHeading("Последние записи", "JOURNAL")
            when {
                !journalFlowLoaded -> HomeQuietEmpty("Загружаем историю выездов…")
                journalFlowError != null -> HomeQuietEmpty("История выездов временно недоступна: ${journalFlowError}. Данные не заменены пустым списком.")
                recentOutings.isEmpty() -> HomeQuietEmpty("Здесь появятся твои выезды и истории.")
                else -> recentOutings.forEach { outing ->
                    HomeOutingRow(outing, onClick = { onOpenOuting(outing.id) })
                    Spacer(Modifier.height(7.dp))
                }
            }
            TextButton(onClick = { onNavigate(AppTab.DIARY) }, modifier = Modifier.fillMaxWidth()) { Text("Вся история  →") }
        }

        item {
            SectionHeading("Сохранённые места", "MAP · ЛИЧНОЕ")
            when (placesResult) {
                null -> HomeQuietEmpty("Загружаем места…")
                is PlaceLoadResult.Failure -> HomeQuietEmpty("Каталог мест временно недоступен. Данные не изменены.")
                is PlaceLoadResult.Success -> {
                    when {
                        visitsResult == null -> HomeQuietEmpty("Загружаем связи MAP↔JOURNAL; список недавних мест пока не готов.")
                        visitsResult is PlaceVisitLoadResult.Failure -> HomeQuietEmpty("Историю связей с местами не удалось прочитать; сохранённые места и избранное не затронуты.")
                        journalFlowError != null -> HomeQuietEmpty("Недавние места не рассчитаны: историю JOURNAL прочитать не удалось.")
                    }
                    val shownFavorites = favoritePlaces
                    if (shownFavorites.isNotEmpty()) {
                        Text("ИЗБРАННОЕ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        shownFavorites.forEach { place -> HomePlaceRow(place, "Избранное", onClick = { onOpenPlace(place.id) }) }
                    }
                    val recentPlaces = recentlyUsedIds.mapNotNull(placeById::get).filterNot { it.id in shownFavorites.map(PlaceEntry::id) }
                    if (recentPlaces.isNotEmpty()) {
                        Text("НЕДАВНО ИСПОЛЬЗОВАЛИСЬ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.padding(top = 8.dp))
                        recentPlaces.forEach { place -> HomePlaceRow(place, "Есть в истории выездов", onClick = { onOpenPlace(place.id) }) }
                    }
                    if (shownFavorites.isEmpty() && recentPlaces.isEmpty()) {
                        if (places.isEmpty()) {
                            HomeEmptyAction(Icons.Rounded.Place, "Места пока не сохранены", "Добавь точку вручную или сохрани её по явному GPS-действию.", "Открыть места") { onNavigate(AppTab.PLACES) }
                        } else {
                            HomeSummaryCard(
                                icon = Icons.Rounded.Place,
                                title = "${places.size} сохранённых мест",
                                body = "Нет избранных или однозначно связанных с недавней историей точек.",
                                action = "Открыть MAP",
                                onClick = { onNavigate(AppTab.PLACES) }
                            )
                        }
                    } else TextButton(onClick = { onNavigate(AppTab.PLACES) }, modifier = Modifier.fillMaxWidth()) { Text("Все места  →") }
                }
            }
        }

        item {
            SectionHeading("Снаряжение", "GEAR")
            when (gearResult) {
                null -> HomeQuietEmpty("Загружаем каталог снаряжения…")
                is GearLoadResult.Failure -> HomeQuietEmpty("Каталог снаряжения временно недоступен. Данные не изменены.")
                is GearLoadResult.Success -> {
                    val items = gear?.items.orEmpty()
                    val itemCount = items.size
                    val kitCount = gear?.kits?.size ?: 0
                    val directionCount = items.map { it.direction }.distinct().size
                    val knownCost = items.mapNotNull { it.cost }.takeIf { it.isNotEmpty() }?.sum()
                    val gearSummary = buildString {
                        append("$kitCount ${pluralRu(kitCount, "комплект", "комплекта", "комплектов")} · $directionCount ${pluralRu(directionCount, "направление", "направления", "направлений")}")
                        if (knownCost != null) append(" · сумма указанных стоимостей: ${String.format(Locale.ROOT, "%.2f", knownCost).trimEnd('0').trimEnd('.')}")
                        append(" · локальный каталог")
                    }
                    HomeSummaryCard(
                        icon = Icons.Rounded.Build,
                        title = if (itemCount == 0) "Инвентарь пока пуст" else "$itemCount ${pluralRu(itemCount, "предмет", "предмета", "предметов")}",
                        body = gearSummary,
                        action = if (itemCount == 0) "Открыть GEAR" else "Предметы и комплекты",
                        onClick = onOpenGear
                    )
                    val currentItemIds = items.mapTo(mutableSetOf()) { it.id }
                    gear?.kits.orEmpty().take(2).forEach { kit ->
                        val availableCount = kit.itemIds.distinct().count { it in currentItemIds }
                        HomeGearKitShortcutCard(kit.name, availableCount) { onOpenGearKit(kit.id) }
                    }
                }
            }
        }

        item {
            SectionHeading("Личная сводка", "ТОЛЬКО ИЗ ТВОИХ ДАННЫХ")
            if (placesResult == null || gearResult == null) {
                HomeQuietEmpty("Собираем сводку из локальных данных…")
            } else if (!journalFlowLoaded) {
                HomeQuietEmpty("Загружаем JOURNAL для сводки; количество выездов пока не показываем.")
            } else if (journalFlowError != null) {
                HomeQuietEmpty("Статистика JOURNAL недоступна: ${journalFlowError}. Нулевые значения не подставлены.")
            } else {
                HomeStatsCard(
                    completed = completedCount,
                    places = (placesResult as? PlaceLoadResult.Success)?.places?.size,
                    gearItems = (gearResult as? GearLoadResult.Success)?.snapshot?.items?.size,
                    gearKits = (gearResult as? GearLoadResult.Success)?.snapshot?.kits?.size,
                    plans = (plannerResult as? PlannerLoadResult.Success)?.plans?.size,
                    knowledgeMaterials = knowledgeMaterialCount,
                    outings = outings
                )
                (knowledgeResult as? KnowledgeLoadResult.Failure)?.let { failure ->
                    Text("Библиотека KNOWLEDGE недоступна: ${failure.message}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }

        item {
            SectionHeading("Погода", "WEATHER · ЛОКАЛЬНЫЕ ДАННЫЕ")
            when (val result = weatherResult) {
                null -> HomeQuietEmpty("Загружаем сохранённые погодные данные…")
                is WeatherLoadResult.Failure -> HomeEmptyAction(
                    Icons.Rounded.CloudOff,
                    "Погодный дневник недоступен",
                    "Не удалось прочитать сохранённые данные; исходная запись не изменена.",
                    "Открыть WEATHER",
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
        }

        item {
            SectionHeading("Безопасность поездки", "SAFETY · ЛОКАЛЬНО")
            when (val result = safetyResult) {
                null -> HomeQuietEmpty("Загружаем локальные планы SAFETY…")
                is SafetyLoadResult.Failure -> HomeEmptyAction(
                    Icons.Rounded.Security,
                    "Планы SAFETY недоступны",
                    "Не удалось прочитать локальные данные; исходная запись не изменена.",
                    "Открыть SAFETY",
                    onOpenSafety
                )
                is SafetyLoadResult.Success -> if (activeSafetyPlan == null) {
                    HomeEmptyAction(
                        Icons.Rounded.Security,
                        "Активных планов безопасности нет",
                        "Локальные планы и памятки доступны в SAFETY. GPS-контроль не выполняется.",
                        "Открыть SAFETY",
                        onOpenSafety
                    )
                } else HomeSafetyCard(activeSafetyPlan, safetyChecklistPending, onOpenSafety)
            }
        }

        item {
            SectionHeading("DIKORA INTELLIGENCE", "ЛОКАЛЬНО · ПО РАЗРЕШЕНИЮ")
            FeatureRow("Личные сводки и связи по stable ID", "Факты записей · пользовательские наблюдения · метрики · неполнота источников", Icons.Rounded.AutoAwesome, onOpenAi)
            when {
                !intelligenceLoaded -> HomeQuietEmpty("Обновляем персональную сводку из разрешённых источников…")
                homeInsight != null -> {
                    HomeSummaryCard(Icons.Rounded.AutoAwesome, "Персональный вывод", homeInsight.text.take(150) + " · источников: ${homeInsight.sources.size}", "Перейти в DIKORA INTELLIGENCE", onOpenAi)
                    if (intelligenceWarnings.isNotEmpty()) HomeQuietEmpty("Источники прочитаны не полностью: ${intelligenceWarnings.size} предупреждений. Проверь основание в DIKORA INTELLIGENCE.")
                }
                intelligenceWarnings.isNotEmpty() -> HomeQuietEmpty("Сводка временно неполна: ${intelligenceWarnings.size} предупреждений источников. Проверь DIKORA INTELLIGENCE.")
                else -> HomeQuietEmpty("Пока нет выводов из включённых личных данных.")
            }
        }

        item {
            SectionHeading("COMMUNITY", "ЛОКАЛЬНАЯ МАСТЕРСКАЯ")
            FeatureRow("Личные истории и материалы", "Черновики и фотоматериалы остаются на устройстве", Icons.Rounded.Person, onOpenCommunity)
            when (communityResult) {
                null -> Unit
                is CommunityLoadResult.Failure -> HomeQuietEmpty("Материалы COMMUNITY временно недоступны; локальные данные не изменены.")
                is CommunityLoadResult.Success -> communityDrafts.firstOrNull()?.let { draft ->
                    HomeSummaryCard(Icons.Rounded.MenuBook, "Незавершённых материалов: ${communityDrafts.size}",
                        draft.title.ifBlank { "Последний черновик не имеет заголовка" } + " · ${draft.status.label}",
                        "Продолжить черновик", { onOpenCommunityDraft(draft.id) })
                }
            }
        }

        item {
            SectionHeading("Возможности DIKORA", "КАТАЛОГ РАЗДЕЛОВ")
            FeatureRow("Инструменты и справочник", "GEAR · PLANNER · KNOWLEDGE · SAFETY · WEATHER", Icons.Rounded.Explore, onOpenCatalog)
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
                Text("  ${outing.status.label.uppercase(Locale("ru"))} · ${outing.kind.label}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold)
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
            Icon(Icons.Rounded.CalendarMonth, null, tint = MaterialTheme.colorScheme.primary)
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
            Text("${formatHomeDate(plan.startsAt)} · ${plan.type.label} · ${plan.status.label}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            Text(plan.title, modifier = Modifier.padding(top = 5.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(placeName, preparationLabel, if (gearCount > 0) "$gearCount предметов в выбранных комплектах" else null).joinToString(" · ").ifBlank { "Открой план: детали, чек-лист и комплект" }, modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Открыть план и комплект  →", modifier = Modifier.padding(top = 9.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun HomeSafetyCard(plan: SafetyPlan, pendingChecklistItems: Int?, onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text("${plan.status.label} · ${plan.type.label}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Text(plan.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    plan.returnAt?.let { "Контрольное возвращение: ${formatSafetyReturnAt(it)}${if (it < System.currentTimeMillis()) " · время прошло" else ""}" }
                        ?: "Контрольное время возвращения не указано",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                pendingChecklistItems?.let { count -> Text("Невыполненных пунктов личных чек-листов SAFETY: $count", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Text("Состояние напоминания проверь в SAFETY · доставка зависит от Android. GPS-контроль и экстренная отправка не выполняются.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            Icon(Icons.Rounded.Cloud, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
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
        Row(Modifier.fillMaxWidth().heightIn(min = 80.dp).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.padding(start = 10.dp).weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun HomeOutingRow(outing: OutingEntity, onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (outing.kind == OutingKind.FISHING) Icons.Rounded.Water else Icons.Rounded.Terrain, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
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
            Icon(Icons.Rounded.Place, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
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
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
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
fun FeatureCatalogScreen(onBack: () -> Unit, onOpenGear: () -> Unit, onOpenPlanner: () -> Unit, onOpenKnowledge: () -> Unit, onOpenSafety: () -> Unit, onOpenWeather: () -> Unit = {}, onOpenCommunity: () -> Unit = {}, onOpenAi: () -> Unit = {}, onOpenSearch: () -> Unit = {}) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
        ScreenHeading("Возможности DIKORA", "Локальные инструменты личной экосистемы")
        DikoraPrimaryButton(onClick = onOpenSearch, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.Search, contentDescription = null)
            Text("  Глобальный поиск")
        }
        Spacer(Modifier.height(DikoraTokens.spaceSmall))
        FeatureRow("GEAR · Снаряжение", "Предметы и комплекты", Icons.Rounded.Build, onOpenGear)
        Spacer(Modifier.height(DikoraTokens.spaceSmall))
        FeatureRow("PLANNER · Планирование", "Планы, наборы и чек-листы", Icons.Rounded.CalendarMonth, onOpenPlanner)
        Spacer(Modifier.height(DikoraTokens.spaceSmall))
        FeatureRow("KNOWLEDGE · Справочник", "Офлайн-материалы и личные заметки", Icons.Rounded.MenuBook, onOpenKnowledge)
        Spacer(Modifier.height(DikoraTokens.spaceSmall))
        FeatureRow("SAFETY · План возвращения", "Локальные напоминания и чек-листы", Icons.Rounded.Security, onOpenSafety)
        Spacer(Modifier.height(DikoraTokens.spaceSmall))
        FeatureRow("WEATHER · Погода и наблюдения", "Локальный погодный дневник · прогноз пока недоступен", Icons.Rounded.CloudOff, onOpenWeather)
        Spacer(Modifier.height(DikoraTokens.spaceSmall))
        FeatureRow("DIKORA AI · Локальный помощник", "Поиск и анализ разрешённых данных · облака нет", Icons.Rounded.AutoAwesome, onOpenAi)
        Spacer(Modifier.height(DikoraTokens.spaceSmall))
        FeatureRow("COMMUNITY · Сообщество", "Локальный профиль и подготовка публикаций · сеть не подключена", Icons.Rounded.Person, onOpenCommunity)
        Spacer(Modifier.height(DikoraTokens.spaceLarge))
        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Назад") }
    }
}

@Composable
private fun OutdoorHero(onStart: () -> Unit) {
    Box(Modifier.fillMaxWidth().heightIn(min = DikoraTokens.heroMinimumHeight).clip(DikoraTokens.heroRadius)) {
        OutdoorLandscape(Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, DikoraPalette.OverlayInk.copy(alpha = 0.85f)))))
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(DikoraTokens.spaceMedium)) {
            Text("ПОДГОТОВКА К ВЫЕЗДУ", style = MaterialTheme.typography.labelMedium, color = DikoraPalette.LimeAccent, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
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
        FutureFeatureCard(Icons.Rounded.CloudUpload, "Резервное копирование", "Облачная синхронизация и резервная копия не подтверждены")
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
private fun ActionCard(modifier: Modifier, title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick, modifier = modifier.heightIn(min = 148.dp)) {
        Column(Modifier.fillMaxWidth().padding(DikoraTokens.spaceMedium)) {
            Box(Modifier.size(40.dp).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(15.dp))
            Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(3.dp))
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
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
