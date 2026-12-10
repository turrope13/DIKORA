package ru.dikora.app.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.PlaceLoadResult
import ru.dikora.app.data.PlaceRepository
import ru.dikora.app.data.PlaceVisitLoadResult
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.gear.GearLoadResult
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.gear.GearItem
import ru.dikora.app.data.journal.JournalGearListResult
import ru.dikora.app.data.journal.JournalGearRepository
import ru.dikora.app.data.journal.JournalGearSelection
import ru.dikora.app.data.journal.JournalEventEntity
import ru.dikora.app.data.journal.JournalRepository
import ru.dikora.app.data.journal.OutingEntity
import ru.dikora.app.data.journal.OutingStatus
import ru.dikora.app.data.planner.PlannerChecklistEntry
import ru.dikora.app.data.planner.PlannerChecklistKind
import ru.dikora.app.data.planner.PlannerGearPreparationKey
import ru.dikora.app.data.planner.PlannerGearPreparationLoadResult
import ru.dikora.app.data.planner.PlannerGearPreparationState
import ru.dikora.app.data.planner.PlannerGearPreparationStore
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.PlannerPlan
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.data.planner.PlannerTripLinkType
import ru.dikora.app.data.planner.PlannerTripLinksLoadResult
import ru.dikora.app.data.planner.PlannerTripLinksStore
import ru.dikora.app.data.planner.activePlannerGearItems
import ru.dikora.app.data.safety.SafetyLoadResult
import ru.dikora.app.data.safety.SafetyPlan
import ru.dikora.app.data.safety.SafetyPlanStatus
import ru.dikora.app.data.safety.SafetyRepository
import ru.dikora.app.data.weather.WeatherForecast
import ru.dikora.app.data.weather.WeatherLoadResult
import ru.dikora.app.data.weather.WeatherObservation
import ru.dikora.app.data.weather.WeatherRepository
import ru.dikora.app.data.knowledge.KnowledgeCategory
import ru.dikora.app.data.knowledge.KnowledgeEntry
import ru.dikora.app.data.knowledge.KnowledgeLoadResult
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus
import ru.dikora.app.data.journal.OutingWithEvents
import ru.dikora.app.ui.theme.DikoraModuleHeader
import ru.dikora.app.ui.theme.DikoraPrimaryButton
import ru.dikora.app.ui.theme.DikoraSecondaryButton
import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.DikoraAssetImage
import java.io.File
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.util.Date
import java.util.Locale

private data class FieldModeData(
    val places: PlaceLoadResult,
    val placeVisits: PlaceVisitLoadResult,
    val gear: GearLoadResult,
    val preparation: PlannerGearPreparationLoadResult,
    val journalGear: JournalGearListResult,
    val planner: PlannerLoadResult,
    val tripLinks: PlannerTripLinksLoadResult,
    val safety: SafetyLoadResult,
    val knowledge: KnowledgeLoadResult,
    val weather: WeatherLoadResult
)

private enum class FieldStage(val label: String) {
    PREPARATION("Подготовка"), OUTING("Выезд"), RESULTS("Итоги"), EMPTY("Новая поездка")
}

/** A read-first trip workspace composed from existing stable-ID repositories and module flows. */
@Composable
fun FieldModeScreen(
    journalRepository: JournalRepository,
    placeRepository: PlaceRepository,
    placeVisitStore: PlaceVisitStore,
    gearRepository: GearRepository,
    gearPreparationStore: PlannerGearPreparationStore,
    journalGearRepository: JournalGearRepository,
    plannerRepository: PlannerRepository,
    tripLinksStore: PlannerTripLinksStore,
    safetyRepository: SafetyRepository,
    knowledgeRepository: KnowledgeRepository,
    weatherRepository: WeatherRepository,
    initialPlanId: String?,
    initialOutingId: String?,
    initialPlaceId: String?,
    onBack: () -> Unit,
    onOpenPlan: (String?) -> Unit,
    onCreatePlan: () -> Unit,
    onStartOuting: () -> Unit,
    onOpenJournal: (String?) -> Unit,
    onOpenPlace: (String?) -> Unit,
    onOpenGear: (String?) -> Unit,
    onOpenSafety: (String?) -> Unit,
    onOpenSafetyChecklists: () -> Unit,
    onOpenWeather: (String?, String?, String?) -> Unit,
    onOpenKnowledge: (String?) -> Unit
) {
    val outings by remember(journalRepository) { journalRepository.observeOutings() }.collectAsState(initial = emptyList())
    var data by remember { mutableStateOf<FieldModeData?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var preciseCoordinatesVisible by remember(initialPlaceId) { mutableStateOf(false) }
    var busyGearKey by remember { mutableStateOf<PlannerGearPreparationKey?>(null) }
    var checklistBusyId by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    BackHandler(enabled = true, onBack = onBack)
    LaunchedEffect(retry, placeRepository, placeVisitStore, gearRepository, gearPreparationStore, journalGearRepository, plannerRepository, tripLinksStore, safetyRepository, knowledgeRepository, weatherRepository) {
        data = null
        data = withContext(Dispatchers.IO) {
            FieldModeData(
                places = fieldRead({ placeRepository.loadPlaces() }) { PlaceLoadResult.Failure(it) },
                placeVisits = fieldRead({ placeVisitStore.load() }) { PlaceVisitLoadResult.Failure(it) },
                gear = fieldRead({ gearRepository.load() }) { GearLoadResult.Failure(it) },
                preparation = fieldRead({ gearPreparationStore.load() }) { PlannerGearPreparationLoadResult.Failure(it) },
                journalGear = try { journalGearRepository.loadAll() } catch (cancelled: CancellationException) { throw cancelled } catch (error: Exception) { JournalGearListResult.Failure(error.message ?: "Не удалось прочитать фактическое снаряжение JOURNAL.") },
                planner = fieldRead({ plannerRepository.load() }) { PlannerLoadResult.Failure(it) },
                tripLinks = fieldRead({ tripLinksStore.load() }) { PlannerTripLinksLoadResult.Failure(it) },
                safety = fieldRead({ safetyRepository.load() }) { SafetyLoadResult.Failure(it) },
                knowledge = fieldRead({ knowledgeRepository.load() }) { KnowledgeLoadResult.Failure(it) },
                weather = fieldRead({ weatherRepository.load() }) { WeatherLoadResult.Failure(it) }
            )
        }
    }

    val plans = (data?.planner as? PlannerLoadResult.Success)?.plans.orEmpty()
    val places = (data?.places as? PlaceLoadResult.Success)?.places.orEmpty()
    val gearSnapshot = (data?.gear as? GearLoadResult.Success)?.snapshot
    val prepStates = (data?.preparation as? PlannerGearPreparationLoadResult.Success)?.states
    val tripLinks = (data?.tripLinks as? PlannerTripLinksLoadResult.Success)?.links
    val placeLinks = (data?.placeVisits as? PlaceVisitLoadResult.Success)?.links
    val uniquePlaceIds = places.groupingBy(PlaceEntry::id).eachCount().filterValues { it == 1 }.keys
    val explicitPlan = initialPlanId?.let { id -> plans.singleOrNull { it.id == id } }
    val explicitOuting = initialOutingId?.let { id -> outings.singleOrNull { it.id == id } }
    val openOuting = outings.singleOrNull { it.status == OutingStatus.ACTIVE || it.status == OutingStatus.PAUSED }
    val explicitPlace = initialPlaceId?.let { id -> places.singleOrNull { it.id == id && it.id in uniquePlaceIds } }
    val placeHistory = if (explicitPlace != null && placeLinks != null) {
        val ids = placeVisitStore.linkedOutingIds(
            placeLinks,
            explicitPlace.id,
            uniquePlaceIds,
            outings.associate { it.id to it.updatedAt }
        ).toSet()
        outings.filter { it.id in ids }.sortedByDescending(OutingEntity::startedAt)
    } else emptyList()
    val linkedPlanOutings = explicitPlan?.linkedOutingIds.orEmpty().distinct()
        .mapNotNull { id -> outings.singleOrNull { it.id == id } }
    val chosenOuting = explicitOuting ?: when {
        explicitPlan != null -> linkedPlanOutings.singleOrNull { it.status == OutingStatus.ACTIVE || it.status == OutingStatus.PAUSED }
            ?: linkedPlanOutings.maxByOrNull(OutingEntity::startedAt)
        initialPlaceId != null -> placeHistory.singleOrNull { it.status == OutingStatus.ACTIVE || it.status == OutingStatus.PAUSED }
            ?: placeHistory.firstOrNull()
        initialOutingId != null -> null
        initialPlanId != null -> null
        else -> openOuting
    }
    val outingPlanMatches = chosenOuting?.let { outing -> plans.filter { outing.id in it.linkedOutingIds } }.orEmpty()
    val plan = explicitPlan ?: outingPlanMatches.singleOrNull() ?: if (
        initialPlanId == null && initialOutingId == null && initialPlaceId == null && chosenOuting == null
    ) {
        plans.filter { it.startsAt >= System.currentTimeMillis() && it.status in setOf(PlannerStatus.DRAFT, PlannerStatus.PLANNED, PlannerStatus.PREPARING) }
            .minByOrNull(PlannerPlan::startsAt)
    } else null
    val placeIdFromOuting = chosenOuting?.let { outing ->
        placeLinks?.let { links -> placeVisitStore.effectivePlaceId(links, outing.id, outing.updatedAt) }
    }
    val planPlaceId = plan?.placeId?.takeIf { id -> places.count { it.id == id } == 1 }
    val selectedPlace = explicitPlace ?: placeIdFromOuting?.let { id -> places.singleOrNull { it.id == id && it.id in uniquePlaceIds } }
        ?: planPlaceId?.let { id -> places.singleOrNull { it.id == id } }
    val globalOpenOuting = openOuting
    val otherActiveOuting = globalOpenOuting?.takeIf { chosenOuting?.id != it.id && (initialPlanId != null || initialPlaceId != null) }
    val linkedOutingsForPlan = plan?.linkedOutingIds.orEmpty().distinct().mapNotNull { id -> outings.singleOrNull { it.id == id } }
    val stage = when {
        chosenOuting?.status == OutingStatus.COMPLETED -> FieldStage.RESULTS
        chosenOuting != null -> FieldStage.OUTING
        plan != null -> FieldStage.PREPARATION
        else -> FieldStage.EMPTY
    }
    val stageSubtitle = when (stage) {
        FieldStage.PREPARATION -> "План и отметки подготовки · без создания JOURNAL"
        FieldStage.OUTING -> "Фактический выезд · изменения только через явные действия"
        FieldStage.RESULTS -> "Историческая запись JOURNAL · только просмотр до явного редактирования"
        FieldStage.EMPTY -> "Начни с плана или создай фактическую запись JOURNAL"
    }

    var outingDetails by remember { mutableStateOf<OutingWithEvents?>(null) }
    var outingDetailsLoaded by remember(chosenOuting?.id) { mutableStateOf(false) }
    LaunchedEffect(chosenOuting?.id, journalRepository) {
        val id = chosenOuting?.id
        outingDetailsLoaded = false
        if (id == null) {
            outingDetails = null
            outingDetailsLoaded = true
        } else journalRepository.observeOutingWithEvents(id).collect {
            outingDetails = it
            outingDetailsLoaded = true
        }
    }

    val safetyPlans = (data?.safety as? SafetyLoadResult.Success)?.snapshot?.plans.orEmpty()
    val safetyLinksForPlan = if (plan != null && tripLinks != null) tripLinks.filter {
        it.planId == plan.id && it.type == PlannerTripLinkType.SAFETY_PLAN
    } else emptyList()
    val linkedSafety = safetyLinksForPlan.singleOrNull()?.let { link -> safetyPlans.singleOrNull { it.id == link.targetId } }
    var deadlineNow by remember { mutableStateOf(System.currentTimeMillis()) }
    var largeControls by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            deadlineNow = System.currentTimeMillis()
            kotlinx.coroutines.delay(15_000L)
        }
    }
    val deadlineStatus = linkedSafety?.let {
        ru.dikora.app.data.safety.classifySafetyDeadline(it, deadlineNow)
    }
    val actualGearRecords = (data?.journalGear as? JournalGearListResult.Success)?.records
    val actualGear = chosenOuting?.let { actualGearRecords?.get(it.id) }

    val selectedKitIds = plan?.gearKitIds.orEmpty().distinct()
    val selectedKits = selectedKitIds.mapNotNull { id -> gearSnapshot?.kits?.singleOrNull { it.id == id } }
    val kitItemIds = selectedKits.flatMap { kit -> activePlannerGearItems(kit, gearSnapshot?.items.orEmpty()) }
        .mapTo(mutableSetOf()) { it.id }
    val extraSelectedIds = if (plan != null && prepStates != null) prepStates.filter { (key, state) -> key.planId == plan.id && state.isSelected }
        .keys.mapTo(mutableSetOf()) { it.gearItemId } else emptySet()
    val selectedGearIds = (kitItemIds + extraSelectedIds).intersect(gearSnapshot?.items.orEmpty().mapTo(mutableSetOf()) { it.id })
    val selectedGearItems = selectedGearIds.mapNotNull { id -> gearSnapshot?.items?.singleOrNull { it.id == id } }
    val expectedKitItemIds = selectedKits.flatMap { it.itemIds }.distinct()
    val missingKitItems = ru.dikora.app.data.core.unresolvedReferenceIds(expectedKitItemIds, gearSnapshot?.items.orEmpty().map { it.id }).size
    val missingKits = ru.dikora.app.data.core.unresolvedReferenceIds(selectedKitIds, gearSnapshot?.kits.orEmpty().map { it.id }).size
    val danglingExtraCount = if (plan != null && prepStates != null) prepStates.keys.count { it.planId == plan.id && it.gearItemId !in (gearSnapshot?.items.orEmpty().map { item -> item.id }.toSet()) } else 0
    val gearIdsUnique = gearSnapshot != null && gearSnapshot.items.map(GearItem::id).distinct().size == gearSnapshot.items.size
    val gearReady = gearSnapshot != null && prepStates != null && gearIdsUnique
    val referencesReady = gearSnapshot?.let { snapshot ->
        ru.dikora.app.data.core.reviewEquipmentReferences(
            selectedKitIds, snapshot.kits.map { it.id },
            expectedKitItemIds + extraSelectedIds, snapshot.items.map { it.id }, true
        )
    } == true
    val progressParts = if (plan != null && gearReady && referencesReady && danglingExtraCount == 0) {
        val progress = plannerPreparationProgress(plan, gearSnapshot!!.kits, gearSnapshot.items, prepStates!!)
        if (progress.totalWork > 0) progress.completedWork to progress.totalWork else null
    } else null
    val progressText = when {
        plan == null -> "Нет связанного PLANNER-плана"
        data?.planner is PlannerLoadResult.Failure -> "PLANNER не загружен"
        gearSnapshot == null || prepStates == null || !gearIdsUnique -> "Сводка подготовки частично недоступна"
        missingKits > 0 || missingKitItems > 0 || danglingExtraCount > 0 -> "Подготовка не подтверждена: есть отсутствующие связи"
        progressParts == null -> "Нет задач или предметов подготовки"
        else -> "Подготовлено ${progressParts.first}/${progressParts.second} отметок · ${progressParts.first * 100 / progressParts.second}%"
    }

    val weatherData = data?.weather as? WeatherLoadResult.Success
    val linkedObservations = weatherData?.observations.orEmpty().filter { row ->
        (chosenOuting != null && row.outingId == chosenOuting.id) || (selectedPlace != null && row.mapPlaceId == selectedPlace.id)
    }.distinctBy(WeatherObservation::id).sortedByDescending(WeatherObservation::observedAt)
    val forecastLocations = weatherData?.locations.orEmpty().filter { location -> selectedPlace != null && location.mapPlaceId == selectedPlace.id }
    val linkedForecasts = weatherData?.forecasts.orEmpty().filter { forecast ->
        forecastLocations.count { it.id == forecast.locationId } == 1
    }.sortedByDescending(WeatherForecast::fetchedAt)
    val knowledgeEntries = (data?.knowledge as? KnowledgeLoadResult.Success)?.entries.orEmpty()
    val linkedKnowledgeIds = if (plan != null && tripLinks != null) tripLinks.filter {
        it.planId == plan.id && it.type == PlannerTripLinkType.KNOWLEDGE_ARTICLE
    }.mapTo(mutableSetOf()) { it.targetId } else emptySet()
    val knowledgeCategories = when (plan?.type ?: chosenOuting?.kind?.let { kind -> when (kind.name) {
        "FISHING" -> ru.dikora.app.data.planner.PlannerTripType.FISHING
        "HUNTING" -> ru.dikora.app.data.planner.PlannerTripType.HUNTING
        else -> ru.dikora.app.data.planner.PlannerTripType.REST
    } }) {
        ru.dikora.app.data.planner.PlannerTripType.FISHING -> setOf(KnowledgeCategory.FISH, KnowledgeCategory.TRACKS, KnowledgeCategory.GEAR, KnowledgeCategory.GUIDES, KnowledgeCategory.SEASONAL, KnowledgeCategory.SAFETY, KnowledgeCategory.REGULATIONS)
        ru.dikora.app.data.planner.PlannerTripType.HUNTING -> setOf(KnowledgeCategory.MAMMALS, KnowledgeCategory.BIRDS, KnowledgeCategory.TRACKS, KnowledgeCategory.GEAR, KnowledgeCategory.GUIDES, KnowledgeCategory.SEASONAL, KnowledgeCategory.SAFETY, KnowledgeCategory.REGULATIONS)
        else -> setOf(KnowledgeCategory.BIRDS, KnowledgeCategory.MAMMALS, KnowledgeCategory.PLANTS, KnowledgeCategory.TRACKS, KnowledgeCategory.GUIDES, KnowledgeCategory.SEASONAL, KnowledgeCategory.SAFETY)
    }
    val relevantKnowledge = knowledgeEntries.filter { entry ->
        !entry.article.isArchived && entry.article.sourceStatus != ru.dikora.app.data.knowledge.KnowledgeSourceStatus.WITHDRAWN && entry.article.isOfflineAvailable && (entry.article.id in linkedKnowledgeIds || entry.article.category in knowledgeCategories)
    }.distinctBy { it.article.id }.sortedByDescending { it.article.id in linkedKnowledgeIds }.take(8)
    val missingLinkedKnowledgeCount = linkedKnowledgeIds.count { id -> knowledgeEntries.none { it.article.id == id && !it.article.isArchived && it.article.sourceStatus != ru.dikora.app.data.knowledge.KnowledgeSourceStatus.WITHDRAWN && it.article.isOfflineAvailable } }

    Column(Modifier.fillMaxSize()) {
        ru.dikora.app.ui.theme.DikoraExpeditionHeader(
            assetPath = "images/planner_hero.jpg",
            title = "Полевой режим",
            subtitle = "Маршрут, задачи и безопасность в пути",
            icon = Icons.Rounded.Explore,
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = DikoraTokens.pageGutter, vertical = DikoraTokens.spaceSmall),
            verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)
        ) {
            item {
                FieldCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stage.label.uppercase(Locale("ru")), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(plan?.title ?: chosenOuting?.title ?: selectedPlace?.name ?: "Поездка не выбрана", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(stageSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Rounded.Explore, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    val tripKind = plan?.type?.label ?: chosenOuting?.kind?.label
                    val startTime = plan?.startsAt ?: chosenOuting?.startedAt
                    if (tripKind != null || startTime != null) {
                        Text(listOfNotNull(tripKind, startTime?.let(::fieldDateTime)).joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
                    }
                    if (chosenOuting != null) FieldInfoLine("JOURNAL", "${chosenOuting.status.label} · ${fieldDateTime(chosenOuting.startedAt)}")
                    if (plan != null) FieldInfoLine("PLANNER", "${plan.status.label} · ${fieldDateTime(plan.startsAt)}")
                    selectedPlace?.let { FieldInfoLine("МЕСТО", "${it.name} · ${it.category.label}") }
                    if (plan != null && plan.goals.isNotBlank()) FieldInfoLine("ЦЕЛЬ", plan.goals)
                    if (plan != null) TextButton(onClick = { onOpenPlan(plan.id) }, modifier = Modifier.fillMaxWidth()) { Text("Детали экспедиции") }
                    if (safetyLinksForPlan.size > 1 || (safetyLinksForPlan.size == 1 && linkedSafety == null)) {
                        FieldNotice("Связь с планом безопасности не подтверждена. Проверь SAFETY.", error = true)
                    }
                    if (data?.safety is SafetyLoadResult.Failure) {
                        FieldNotice("Не удалось проверить контрольное время SAFETY.", error = true)
                    }
                    if (linkedSafety?.status == ru.dikora.app.data.safety.SafetyPlanStatus.ACTIVE) {
                        val deadline = linkedSafety.returnAt
                        if (deadline != null && deadline > 0L) {
                            FieldInfoLine("Контрольное время", fieldDateTime(deadline))
                            val remaining = ru.dikora.app.data.safety.safetyRemainingMinutes(linkedSafety, deadlineNow) ?: 0L
                            FieldInfoLine("До контрольного времени", if (remaining > 0L) "$remaining мин" else "Время наступило")
                        } else FieldNotice("Контрольное время не задано.", error = false)
                    }
                    when (deadlineStatus) {
                        ru.dikora.app.data.safety.SafetyDeadlineStatus.DUE_OR_OVERDUE -> {
                            FieldNotice("Контрольное время наступило. Проверь состояние плана.", error = true)
                            OutlinedButton(onClick = { onOpenSafety(linkedSafety?.id) }, modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.controlHeight)) {
                                Text("Открыть план безопасности")
                            }
                        }
                        ru.dikora.app.data.safety.SafetyDeadlineStatus.APPROACHING -> {
                            FieldNotice("До контрольного времени не более 30 минут.", error = false)
                            TextButton(onClick = { onOpenSafety(linkedSafety?.id) }, modifier = Modifier.fillMaxWidth()) { Text("Проверить план безопасности") }
                        }
                        else -> Unit
                    }
                    if (otherActiveOuting != null) {
                        FieldNotice("Есть другой активный выезд JOURNAL: «${otherActiveOuting.title}». Второй выезд не создаётся.", error = false)
                    }
                    if (plan == null && chosenOuting == null && selectedPlace == null) {
                        DikoraAssetImage(
                            assetPath = "images/hunting_hero.jpg",
                            contentDescription = "Полевой режим",
                            modifier = Modifier.fillMaxWidth().height(110.dp),
                            shape = DikoraTokens.cardRadius,
                            fallbackIcon = Icons.Rounded.Explore
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("Здесь появится поездка, связанная с существующими записями. Ничего не создаётся автоматически.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            DikoraPrimaryButton(onClick = onCreatePlan, modifier = Modifier.weight(1f)) { Icon(Icons.Rounded.CalendarMonth, null); Text("Создать план") }
                            OutlinedButton(onClick = onStartOuting, modifier = Modifier.weight(1f).heightIn(min = DikoraTokens.controlHeight), shape = DikoraTokens.controlRadius) { Icon(Icons.Rounded.Explore, null); Text("Начать выезд") }
                        }
                    } else if (plan != null && chosenOuting == null && otherActiveOuting == null) {
                        Text("Начало выезда не автоматическое. Подтверди его через существующие PLANNER и JOURNAL формы.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        DikoraPrimaryButton(onClick = { onOpenPlan(plan.id) }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Explore, null); Text("Открыть план · начать JOURNAL")
                        }
                    } else if (chosenOuting == null && otherActiveOuting != null) {
                        DikoraPrimaryButton(onClick = { onOpenJournal(otherActiveOuting.id) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Открыть уже активный выезд JOURNAL")
                        }
                    } else if (chosenOuting != null) {
                        DikoraPrimaryButton(onClick = { onOpenJournal(chosenOuting.id) }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Explore, null); Text(if (chosenOuting.status == OutingStatus.COMPLETED) "Открыть итоги JOURNAL" else "Продолжить JOURNAL")
                        }
                    }
                }
            }

            item(key = "field-quick-actions") {
                FieldCard(title = "Быстрые действия", icon = Icons.Rounded.Explore) {
                    OutlinedButton(onClick = { largeControls = !largeControls }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text(if (largeControls) "Обычные кнопки" else "Увеличенные кнопки") }
                    val controlHeight = if (largeControls) 76.dp else 56.dp
                    val stacked = largeControls || androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.3f ||
                        androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 360
                    OutlinedButton(onClick = { onOpenSafety(linkedSafety?.id) }, modifier = Modifier.fillMaxWidth().heightIn(min = controlHeight)) { Text("Безопасность и контрольное время") }
                    OutlinedButton(onClick = { onOpenJournal(chosenOuting?.id) }, modifier = Modifier.fillMaxWidth().heightIn(min = controlHeight)) { Text("Журнал выезда") }
                    val actions = listOf<Pair<String, () -> Unit>>(
                        "Места" to { onOpenPlace(selectedPlace?.id) },
                        "Снаряжение" to { onOpenGear(null) },
                        "Погода" to { onOpenWeather(chosenOuting?.id, selectedPlace?.id, plan?.id) },
                        "Справочник" to { onOpenKnowledge(null) }
                    )
                    actions.chunked(if (stacked) 1 else 2).forEach { group ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            group.forEach { (label, action) ->
                                OutlinedButton(onClick = action, modifier = Modifier.weight(1f).heightIn(min = controlHeight)) { Text(label) }
                            }
                        }
                    }
                }
            }
            item(key = "field-calculators") {
                FieldCard(title = "Полевые калькуляторы", icon = Icons.Rounded.Explore) {
                    FieldCalculatorsPanel()
                }
            }
            if (plan != null) item(key = "field-route") { FieldCard { PlanRoutePanel(plan.id) } }
            item {
                FieldCard(title = "План и подготовка", icon = Icons.Rounded.CheckCircle) {
                    when (val result = data?.planner) {
                        null -> FieldLoading("Загружаем план…")
                        is PlannerLoadResult.Failure -> FieldNotice("PLANNER недоступен: ${result.message}", error = true)
                        is PlannerLoadResult.Success -> if (plan == null) {
                            Text(if (initialPlanId != null) "Указанный план не найден или его ID неоднозначен." else "План к этой поездке не привязан.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (initialPlanId != null) FieldNotice("План выбран по stable ID; связанный JOURNAL не был подменён другим планом.", error = false)
                        } else {
                            FieldInfoLine("План", "${plan.title} · ${plan.type.label} · ${fieldDateTime(plan.startsAt)} · ${plan.durationMinutes} мин")
                            FieldInfoLine("Состояние подготовки", progressText)
                            if (progressParts != null) LinearProgressIndicator(progress = { progressParts.first.toFloat() / progressParts.second.toFloat() }, modifier = Modifier.fillMaxWidth())
                            else Text("Индикатор не рассчитан: нет подтверждённых пунктов или не все источники доступны.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            val tasks = plan.checklist.filter { it.kind == PlannerChecklistKind.TASK }
                            val required = plan.checklist.filter { it.kind == PlannerChecklistKind.REQUIRED_ITEM }
                            if (tasks.isEmpty() && required.isEmpty()) Text("Задачи и отдельные пункты вещей не заданы; фиктивные пункты не добавляются.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            tasks.forEach { entry -> FieldChecklistRow(entry, checklistBusyId != null) {
                                if (checklistBusyId != null) return@FieldChecklistRow
                                checklistBusyId = entry.id
                                scope.launch {
                                    try {
                                        val updated = withContext(Dispatchers.IO) { plannerRepository.setChecklistCompleted(plan.id, entry.id, !entry.isCompleted).getOrThrow() }
                                        data = data?.copy(planner = PlannerLoadResult.Success(plans.map { if (it.id == updated.id) updated else it }))
                                    } catch (cancelled: CancellationException) { throw cancelled }
                                    catch (error: Exception) { snackbar.showSnackbar(error.message ?: "Не удалось обновить пункт PLANNER.") }
                                    finally { checklistBusyId = null }
                                }
                            } }
                            required.forEach { entry -> FieldChecklistRow(entry, checklistBusyId != null) {
                                if (checklistBusyId != null) return@FieldChecklistRow
                                checklistBusyId = entry.id
                                scope.launch {
                                    try {
                                        val updated = withContext(Dispatchers.IO) { plannerRepository.setChecklistCompleted(plan.id, entry.id, !entry.isCompleted).getOrThrow() }
                                        data = data?.copy(planner = PlannerLoadResult.Success(plans.map { if (it.id == updated.id) updated else it }))
                                    } catch (cancelled: CancellationException) { throw cancelled }
                                    catch (error: Exception) { snackbar.showSnackbar(error.message ?: "Не удалось обновить пункт PLANNER.") }
                                    finally { checklistBusyId = null }
                                }
                            } }
                            TextButton(onClick = { onOpenPlan(plan.id) }, modifier = Modifier.fillMaxWidth()) { Text("Открыть PLANNER: детали и полный чек-лист") }
                            if (linkedOutingsForPlan.isNotEmpty()) {
                                Text("Фактические JOURNAL-записи по stable ID · ${linkedOutingsForPlan.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                linkedOutingsForPlan.sortedByDescending(OutingEntity::startedAt).forEach { linked ->
                                    TextButton(onClick = { onOpenJournal(linked.id) }, modifier = Modifier.fillMaxWidth()) {
                                        Text("${linked.title} · ${linked.status.label} · ${fieldDateTime(linked.startedAt)}", maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                            val missingLinkedOutings = plan.linkedOutingIds.distinct().size - linkedOutingsForPlan.map { it.id }.distinct().size
                            if (missingLinkedOutings > 0) FieldNotice("Недоступных связанных JOURNAL ID: $missingLinkedOutings. Плановые данные не удалены.", error = false)
                        }
                        else -> Unit
                    }
                    (data?.preparation as? PlannerGearPreparationLoadResult.Failure)?.let { FieldNotice("Отметки подготовки GEAR недоступны: ${it.message}", error = true) }
                }
            }

            item {
                FieldCard(title = "Место и история", icon = Icons.Rounded.Place) {
                    when (val result = data?.places) {
                        null -> FieldLoading("Загружаем MAP…")
                        is PlaceLoadResult.Failure -> FieldNotice("MAP недоступен: ${result.message}", error = true)
                        is PlaceLoadResult.Success -> if (selectedPlace == null) {
                            Text(if (plan?.placeId != null || initialPlaceId != null) "Сохранённое место не найдено или ID неоднозначен." else "Место к поездке не привязано.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            Text(selectedPlace.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            FieldInfoLine("Категория", selectedPlace.category.label)
                            FieldInfoLine("Описание", selectedPlace.description.ifBlank { "Описание не добавлено." })
                            FieldInfoLine("Избранное", if (selectedPlace.isFavorite) "Да" else "Нет")
                            Text("Координаты скрыты до явного действия. Точки и история мест не являются полноценной картой.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (selectedPlace.latitude != null && selectedPlace.longitude != null) {
                                if (preciseCoordinatesVisible) {
                                    Text("${selectedPlace.latitude}, ${selectedPlace.longitude} · только на устройстве", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(onClick = { preciseCoordinatesVisible = !preciseCoordinatesVisible }, modifier = Modifier.weight(1f).heightIn(min = DikoraTokens.touchTarget), shape = DikoraTokens.controlRadius) {
                                        Icon(Icons.Rounded.GpsFixed, null); Text(if (preciseCoordinatesVisible) "Скрыть координаты" else "Показать координаты")
                                    }
                                    OutlinedButton(onClick = {
                                        clipboard.setText(AnnotatedString("${selectedPlace.latitude}, ${selectedPlace.longitude}"))
                                        preciseCoordinatesVisible = true
                                        scope.launch { snackbar.showSnackbar("Координаты скопированы локально.") }
                                    }, modifier = Modifier.weight(1f).heightIn(min = DikoraTokens.touchTarget), shape = DikoraTokens.controlRadius) {
                                        Icon(Icons.Rounded.ContentCopy, null); Text("Копировать")
                                    }
                                }
                                OutlinedButton(onClick = {
                                    val uri = Uri.parse("geo:${selectedPlace.latitude},${selectedPlace.longitude}?q=${selectedPlace.latitude},${selectedPlace.longitude}(${Uri.encode(selectedPlace.name)})")
                                    val intent = Intent(Intent.ACTION_VIEW, uri)
                                    if (intent.resolveActivity(context.packageManager) == null) {
                                        scope.launch { snackbar.showSnackbar("Не найдено внешнее приложение для открытия координат.") }
                                    } else {
                                        runCatching { context.startActivity(Intent.createChooser(intent, "Открыть координаты")) }
                                            .onFailure { scope.launch { snackbar.showSnackbar("Не удалось открыть внешнюю карту.") } }
                                    }
                                }, modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget), shape = DikoraTokens.controlRadius) {
                                    Icon(Icons.Rounded.Place, null); Text("Открыть во внешней карте")
                                }
                            } else Text("Координаты не сохранены.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            val exactHistory = if (placeLinks != null && selectedPlace.id in uniquePlaceIds) {
                                val ids = placeVisitStore.linkedOutingIds(placeLinks, selectedPlace.id, uniquePlaceIds, outings.associate { it.id to it.updatedAt }).toSet()
                                outings.filter { it.id in ids }.sortedByDescending(OutingEntity::startedAt)
                            } else emptyList()
                            when (val visits = data?.placeVisits) {
                                is PlaceVisitLoadResult.Failure -> FieldNotice("История MAP недоступна: ${visits.message}", error = true)
                                is PlaceVisitLoadResult.Success -> if (exactHistory.isEmpty()) Text("Связанных посещений нет.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                else exactHistory.take(5).forEach { visit -> Text("${fieldDateTime(visit.startedAt)} · ${visit.title} · ${visit.status.label}", style = MaterialTheme.typography.bodySmall) }
                                null -> FieldLoading("Проверяем stable-ID связи с JOURNAL…")
                            }
                            TextButton(onClick = { onOpenPlace(selectedPlace.id) }, modifier = Modifier.fillMaxWidth()) { Text("Открыть существующую карточку MAP") }
                        }
                    }
                }
            }

            item {
                FieldCard(title = "Снаряжение", icon = Icons.Rounded.Work) {
                    when (val result = data?.gear) {
                        null -> FieldLoading("Загружаем GEAR…")
                        is GearLoadResult.Failure -> FieldNotice("GEAR недоступен: ${result.message}", error = true)
                        is GearLoadResult.Success -> {
                            if (plan == null) Text("Плановой подборки снаряжения нет.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            else if (selectedGearItems.isEmpty()) Text("В плановом комплекте и отметках нет доступных предметов GEAR.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            selectedKits.forEach { kit -> FieldInfoLine("Комплект", "${kit.name} · текущее содержимое GEAR") }
                            if (missingKits > 0 || missingKitItems > 0 || danglingExtraCount > 0) FieldNotice("Недоступных ссылок в текущем GEAR: комплектов $missingKits · предметов ${missingKitItems + danglingExtraCount}. История и ID не изменены.", error = true)
                            if (!gearIdsUnique) FieldNotice("В каталоге GEAR повторяются ID предметов; прогресс подготовки для него не рассчитывается.", error = true)
                            if (plan != null && selectedGearItems.isNotEmpty() && prepStates != null) {
                                Text("Отметки относятся только к этому плану и не меняют глобальный инвентарь GEAR.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                selectedGearItems.forEach { item ->
                                    val key = PlannerGearPreparationKey(plan.id, item.id)
                                    val state = prepStates[key] ?: PlannerGearPreparationState()
                                    val fromKit = item.id in kitItemIds
                                    FieldPreparationItem(
                                        item = item,
                                        included = fromKit || state.isSelected,
                                        includedFromKit = fromKit,
                                        state = state,
                                        enabled = busyGearKey == null,
                                        onIncluded = { included ->
                                            val next = state.copy(isSelected = if (fromKit) true else included, isPacked = if (included) state.isPacked else false, isChecked = if (included) state.isChecked else false)
                                            updateGearPreparation(plan, item, key, next, gearPreparationStore, scope,
                                                { updated -> data = data?.copy(preparation = PlannerGearPreparationLoadResult.Success(updated)) },
                                                { busyGearKey = it }, snackbar)
                                        },
                                        onPacked = { packed ->
                                            val next = state.copy(isSelected = state.isSelected || !fromKit, isPacked = packed)
                                            updateGearPreparation(plan, item, key, next, gearPreparationStore, scope,
                                                { updated -> data = data?.copy(preparation = PlannerGearPreparationLoadResult.Success(updated)) },
                                                { busyGearKey = it }, snackbar)
                                        },
                                        onChecked = { checked ->
                                            val next = state.copy(isSelected = state.isSelected || !fromKit, isChecked = checked)
                                            updateGearPreparation(plan, item, key, next, gearPreparationStore, scope,
                                                { updated -> data = data?.copy(preparation = PlannerGearPreparationLoadResult.Success(updated)) },
                                                { busyGearKey = it }, snackbar)
                                        }
                                    )
                                }
                            } else if (plan != null && selectedGearItems.isNotEmpty()) {
                                Text("Текущий состав комплекта доступен; отметки подготовки скрыты, пока хранилище отметок не прочитано.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { onOpenGear(null) }, modifier = Modifier.fillMaxWidth()) { Text("Открыть GEAR") }
                        }
                    }
                    (data?.preparation as? PlannerGearPreparationLoadResult.Failure)?.let { FieldNotice("Подготовка GEAR недоступна: ${it.message}", error = true) }
                    if (chosenOuting != null) {
                        Text("ФАКТИЧЕСКИ ИСПОЛЬЗОВАЛОСЬ · JOURNAL", modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        when (val result = data?.journalGear) {
                            null -> FieldLoading("Читаем исторический снимок…")
                            is JournalGearListResult.Failure -> FieldNotice("Фактическое снаряжение JOURNAL недоступно: ${result.message}", error = true)
                            is JournalGearListResult.Success -> FieldActualGear(actualGear, result.records.containsKey(chosenOuting.id))
                        }
                        if (chosenOuting.status != OutingStatus.COMPLETED) TextButton(onClick = { onOpenJournal(chosenOuting.id) }, modifier = Modifier.fillMaxWidth()) { Text("Изменить фактически использованное в JOURNAL") }
                    }
                }
            }

            item {
                FieldCard(title = "Безопасность", icon = Icons.Rounded.Security) {
                    when (val result = data?.safety) {
                        null -> FieldLoading("Загружаем SAFETY…")
                        is SafetyLoadResult.Failure -> FieldNotice("SAFETY недоступен: ${result.message}", error = true)
                        is SafetyLoadResult.Success -> {
                            when (data?.tripLinks) {
                                is PlannerTripLinksLoadResult.Failure -> FieldNotice("Связи поездки не прочитаны; SAFETY-план не подбирается по похожему названию: ${(data?.tripLinks as PlannerTripLinksLoadResult.Failure).message}", error = true)
                                null -> FieldLoading("Проверяем явную связь по stable ID…")
                                else -> if (plan == null) Text("К этой поездке не привязан стабильный ID PLANNER.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                else if (safetyLinksForPlan.isEmpty()) Text("Связанный SAFETY-план не выбран.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                else if (safetyLinksForPlan.size > 1) FieldNotice("Для плана найдено несколько SAFETY-связей. Ничего не выбрано автоматически.", error = true)
                                else if (linkedSafety == null) FieldNotice("Связанный SAFETY ID отсутствует в доступных записях; связь сохранена.", error = true)
                                else FieldSafetyPlan(linkedSafety)
                            }
                            if (result.snapshot.checklists.isEmpty()) Text("Чек-листы SAFETY недоступны.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            else {
                                Text("Общий чек-лист SAFETY · не индивидуальный список этой поездки", modifier = Modifier.padding(top = 5.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                result.snapshot.checklists.forEach { group ->
                                    Text("${group.kind.label} · ${group.items.count { it.checked }}/${group.items.size}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Text("Телефон доверенного контакта не показывается в FIELD MODE. GPS-контроль, автоматическая отправка координат и экстренные вызовы не выполняются.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    TextButton(onClick = { onOpenSafety(linkedSafety?.id) }, modifier = Modifier.fillMaxWidth()) { Text(if (linkedSafety != null) "Открыть связанный план SAFETY" else "Открыть SAFETY") }
                    TextButton(onClick = onOpenSafetyChecklists, modifier = Modifier.fillMaxWidth()) { Text("Перейти к чек-листам и памяткам SAFETY") }
                }
            }

            item {
                FieldCard(title = "Погода", icon = Icons.Rounded.Cloud) {
                    when (val result = data?.weather) {
                        null -> FieldLoading("Загружаем сохранённые WEATHER-данные…")
                        is WeatherLoadResult.Failure -> FieldNotice("WEATHER недоступен: ${result.message}", error = true)
                        is WeatherLoadResult.Success -> {
                            if (linkedObservations.isEmpty()) Text("Связанных наблюдений нет.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            linkedObservations.take(4).forEach { row -> FieldWeatherObservation(row) }
                            if (linkedForecasts.isEmpty()) Text("Связанного сохранённого прогноза нет. Новые данные не запрашиваются.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            linkedForecasts.take(2).forEach { forecast ->
                                FieldForecast(forecast, result.locations.singleOrNull { it.id == forecast.locationId }?.name, deadlineNow)
                            }
                            TextButton(onClick = { onOpenWeather(chosenOuting?.id, selectedPlace?.id, plan?.id) }, modifier = Modifier.fillMaxWidth()) { Text("Открыть WEATHER") }
                        }
                    }
                }
            }

            item {
                FieldCard(title = "Материалы для поездки", icon = Icons.AutoMirrored.Rounded.MenuBook) {
                    when (val result = data?.knowledge) {
                        null -> FieldLoading("Загружаем офлайн-каталог KNOWLEDGE…")
                        is KnowledgeLoadResult.Failure -> FieldNotice("KNOWLEDGE недоступен: ${result.message}", error = true)
                        is KnowledgeLoadResult.Success -> {
                            if (result.personalWarning != null) FieldNotice("Личные отметки: ${result.personalWarning}", error = true)
                            if (result.catalogWarning != null) FieldNotice("Состояние каталога: ${result.catalogWarning}", error = true)
                            (data?.tripLinks as? PlannerTripLinksLoadResult.Failure)?.let { FieldNotice("Связи с материалами PLANNER недоступны: ${it.message}. Материалы ниже подобраны только по категории.", error = true) }
                            if (missingLinkedKnowledgeCount > 0) FieldNotice("Связанных материалов PLANNER отсутствует в активной библиотеке: $missingLinkedKnowledgeCount.", error = false)
                            if (relevantKnowledge.isEmpty()) Text("Подходящих сохранённых материалов нет.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            relevantKnowledge.forEach { entry -> FieldKnowledgeItem(entry, entry.article.id in linkedKnowledgeIds) {
                                onOpenKnowledge(entry.article.id)
                            } }
                            Text("Материалы отбираются по направлению и существующим категориям; сезонные и региональные примечания показываются только если заполнены. Статус проверки не меняется.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            TextButton(onClick = { onOpenKnowledge(null) }, modifier = Modifier.fillMaxWidth()) { Text("Открыть KNOWLEDGE") }
                        }
                    }
                }
            }

            item {
                FieldCard(title = if (stage == FieldStage.RESULTS) "Итоги выезда" else "Текущий выезд", icon = Icons.Rounded.Explore) {
                    when {
                        chosenOuting == null -> Text("Фактический JOURNAL выезд не связан с выбранным планом. Запись не создаётся автоматически.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        !outingDetailsLoaded -> FieldLoading("Загружаем фактическую запись JOURNAL…")
                        outingDetails == null -> FieldNotice("Запись JOURNAL по выбранному stable ID недоступна или удалена.", error = true)
                        else -> {
                            val record = outingDetails
                            Text("${chosenOuting.title} · ${chosenOuting.kind.label} · ${chosenOuting.status.label}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("Начало ${fieldDateTime(chosenOuting.startedAt)}${chosenOuting.completedAt?.let { " · завершён ${fieldDateTime(it)}" }.orEmpty()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            val originPlanIds = plans.filter { chosenOuting.id in it.linkedOutingIds }.map { it.id }
                            if (originPlanIds.size == 1) Text("План связан по JOURNAL ID: ${plans.single { it.id == originPlanIds.single() }.title}", style = MaterialTheme.typography.bodySmall)
                            else if (originPlanIds.size > 1) FieldNotice("JOURNAL ID указан в нескольких планах; автоматический выбор отменён.", error = true)
                            else Text("Связь с исходным планом не найдена.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (record != null && record.events.isNotEmpty()) {
                                Text("ХРОНОЛОГИЯ · ${record.events.size}", modifier = Modifier.padding(top = 5.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                record.events.sortedBy { it.event.occurredAt }.forEach { item -> FieldEventCard(item.event.title, item.event.type.label, item.event.occurredAt, fieldEventSummary(item.event), item.photos.map { journalRepository.photoFile(it.localFileName) }) }
                            } else Text("Сохранённых событий нет.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (stage == FieldStage.RESULTS) {
                                Text("Итоговая запись остаётся неизменной в этом сводном экране. Редактирование доступно только по явному переходу в JOURNAL.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                chosenOuting.finalComment?.takeIf(String::isNotBlank)?.let { FieldInfoLine("Итог", it) }
                                if (chosenOuting.finalComment.isNullOrBlank()) Text("Итоговая заметка не добавлена.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                TextButton(onClick = { onOpenJournal(chosenOuting.id) }, modifier = Modifier.fillMaxWidth()) { Text("Открыть JOURNAL, чтобы добавить или изменить итог") }
                            } else {
                                DikoraPrimaryButton(onClick = { onOpenJournal(chosenOuting.id) }, modifier = Modifier.fillMaxWidth()) { Text("Добавить событие, фото или фактическое снаряжение") }
                                TextButton(onClick = { onOpenSafety(linkedSafety?.id) }, modifier = Modifier.fillMaxWidth()) { Text("Перейти к SAFETY") }
                                if (selectedPlace != null) TextButton(onClick = { onOpenPlace(selectedPlace.id) }, modifier = Modifier.fillMaxWidth()) { Text("Открыть координаты места") }
                            }
                        }
                    }
                    when (val result = data?.journalGear) {
                        is JournalGearListResult.Failure -> FieldNotice("Снимок фактического снаряжения: ${result.message}", error = true)
                        else -> Unit
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = { retry++ }, modifier = Modifier.weight(1f).heightIn(min = DikoraTokens.touchTarget)) { Text("Обновить сводку") }
                    TextButton(onClick = onBack, modifier = Modifier.weight(1f).heightIn(min = DikoraTokens.touchTarget)) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null); Text("Назад") }
                }
                Spacer(Modifier.height(DikoraTokens.spaceMedium))
            }
        }
        SnackbarHost(hostState = snackbar)
    }
}

@Composable
private fun FieldCard(title: String? = null, icon: androidx.compose.ui.graphics.vector.ImageVector? = null, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(DikoraTokens.spaceMedium), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (title != null) Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) androidx.compose.material3.Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.padding(10.dp).size(24.dp))
                }
                Text(title, modifier = Modifier.padding(start = if (icon != null) 8.dp else 0.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            content()
        }
    }
}

@Composable
private fun FieldLoading(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun FieldNotice(text: String, error: Boolean) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun FieldInfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, modifier = Modifier.width(108.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun FieldChecklistRow(entry: PlannerChecklistEntry, busy: Boolean, onToggle: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = entry.isCompleted, onCheckedChange = { onToggle() }, enabled = !busy)
        Column(Modifier.weight(1f)) {
            Text(entry.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(if (entry.kind == PlannerChecklistKind.TASK) "Задача PLANNER" else "Нужно взять · PLANNER", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (busy) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
    }
}

@Composable
private fun FieldPreparationItem(
    item: GearItem,
    included: Boolean,
    includedFromKit: Boolean,
    state: PlannerGearPreparationState,
    enabled: Boolean,
    onIncluded: (Boolean) -> Unit,
    onPacked: (Boolean) -> Unit,
    onChecked: (Boolean) -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = included, onCheckedChange = onIncluded, enabled = enabled && !includedFromKit)
            Column(Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                Text("${item.category.label} · текущий GEAR-инвентарь${if (includedFromKit) " · выбранный комплект" else " · выбран отдельно"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (included) Row(Modifier.fillMaxWidth().padding(start = 36.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = state.isPacked, onCheckedChange = onPacked, enabled = enabled)
                Text("Подготовлено", style = MaterialTheme.typography.labelSmall)
            }
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = state.isChecked, onCheckedChange = onChecked, enabled = enabled)
                Text("Проверено", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

private fun updateGearPreparation(
    plan: PlannerPlan,
    item: GearItem,
    key: PlannerGearPreparationKey,
    state: PlannerGearPreparationState,
    store: PlannerGearPreparationStore,
    scope: kotlinx.coroutines.CoroutineScope,
    onUpdated: (Map<PlannerGearPreparationKey, PlannerGearPreparationState>) -> Unit,
    onBusy: (PlannerGearPreparationKey?) -> Unit,
    snackbar: SnackbarHostState
) {
    onBusy(key)
    scope.launch {
        try {
            val updated = withContext(Dispatchers.IO) { store.setState(plan.id, item.id, state).getOrThrow() }
            onUpdated(updated)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            snackbar.showSnackbar(error.message ?: "Не удалось сохранить отметку подготовки.")
        } finally {
            onBusy(null)
        }
    }
}

@Composable
private fun FieldActualGear(selection: JournalGearSelection?, recordExists: Boolean) {
    when {
        selection == null && !recordExists -> Text("Фактически использованное снаряжение не записано.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        selection == null -> Text("Запись о фактическом снаряжении пуста или повреждена; текущий GEAR не подставляется.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        else -> {
            selection.kit?.let { kit ->
                Text("Исторический снимок комплекта: ${kit.name}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                kit.items.forEach { Text("• ${it.name} · ${it.category}", style = MaterialTheme.typography.bodySmall) }
            }
            selection.items.forEach { Text("• ${it.name} · ${it.category} · отдельно добавлено в JOURNAL", style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
private fun FieldSafetyPlan(plan: SafetyPlan) {
    FieldInfoLine("План SAFETY", plan.title)
    FieldInfoLine("Состояние", plan.status.label)
    FieldInfoLine("Контроль возвращения", plan.returnAt?.let(::fieldDateTime) ?: "Не указано")
    FieldInfoLine("Место в SAFETY", plan.place.ifBlank { "Не указано" })
    if (plan.status == SafetyPlanStatus.ACTIVE) FieldNotice("Это локальная отметка. Автоматическая отправка или GPS-контроль не выполняются.", error = false)
}

@Composable
private fun FieldWeatherObservation(row: WeatherObservation) {
    FieldCard {
        Text("Наблюдение · ${fieldDateTime(row.observedAt)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(row.locationName.ifBlank { "Место наблюдения не указано" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val readings = listOfNotNull(
            row.temperatureC?.let { "${fieldNumber(it)} °C" },
            row.windSpeedMps?.let { "ветер ${fieldNumber(it)} м/с" },
            row.precipitationMm?.let { "осадки ${fieldNumber(it)} мм" },
            row.pressureHpa?.let { "${fieldNumber(it)} гПа" }
        )
        if (readings.isNotEmpty()) Text(readings.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
        if (row.comment.isNotBlank()) Text(row.comment, style = MaterialTheme.typography.bodySmall)
        Text("Внесено пользователем · не прогноз", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun FieldForecast(forecast: WeatherForecast, placeName: String?, now: Long) {
    FieldCard {
        Text("Сохранённый прогноз · ${placeName ?: "место не указано"}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text("Источник: ${forecast.sourceName} · ${forecast.attribution}", style = MaterialTheme.typography.bodySmall)
        Text("Получен ${fieldDateTime(forecast.fetchedAt)} · действует до ${forecast.validUntil?.let(::fieldDateTime) ?: "срок не указан"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(if (forecast.status(now) == ru.dikora.app.data.weather.WeatherDataStatus.CURRENT) "Срок актуальности не истёк" else "Прогноз устарел", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val current = forecast.current
        val values = listOfNotNull(current?.temperatureC?.let { "${fieldNumber(it)} °C" }, current?.windSpeedMps?.let { "ветер ${fieldNumber(it)} м/с" }, current?.precipitationMm?.let { "осадки ${fieldNumber(it)} мм" })
        if (values.isNotEmpty()) Text(values.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun FieldKnowledgeItem(entry: KnowledgeEntry, linked: Boolean, onOpen: () -> Unit) {
    Card(shape = DikoraTokens.subtleRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Text(entry.article.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text("${entry.article.category.label} · ${entry.article.sourceStatus.label}${if (linked) " · связь PLANNER" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (entry.article.summary.isNotBlank()) Text(entry.article.summary, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (entry.article.seasonalNotes.isNotBlank()) Text("Сезон: ${entry.article.seasonalNotes}", style = MaterialTheme.typography.bodySmall)
            if (entry.article.regionalNotes.isNotBlank()) Text("Регион: ${entry.article.regionalNotes}", style = MaterialTheme.typography.bodySmall)
            Text("Офлайн-каталог: ${if (entry.article.isOfflineAvailable) "доступен" else "не отмечен"} · сохранено офлайн: ${if (entry.personal.isSavedOffline) "да" else "нет"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onOpen, modifier = Modifier.fillMaxWidth()) { Text("Открыть материал · ${entry.article.sourceStatus.label}") }
        }
    }
}

@Composable
private fun FieldEventCard(title: String, type: String, at: Long, note: String, photos: List<File>) {
    Card(shape = DikoraTokens.subtleRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Text(title.ifBlank { type }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text("$type · ${fieldDateTime(at)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (note.isNotBlank()) Text(note, style = MaterialTheme.typography.bodySmall)
            if (photos.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    photos.forEachIndexed { index, file -> FieldPhoto(file, index) }
                }
            }
        }
    }
}

@Composable
private fun FieldPhoto(file: File, index: Int) {
    val bitmap by produceState<Bitmap?>(initialValue = null, file) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                val sample = if (bounds.outWidth > 640 || bounds.outHeight > 640) 4 else 1
                BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
            }.getOrNull()
        }
    }
    if (bitmap != null) Image(bitmap!!.asImageBitmap(), contentDescription = "Фото события ${index + 1}", modifier = Modifier.size(86.dp), contentScale = ContentScale.Crop)
    else Box(Modifier.size(86.dp), contentAlignment = Alignment.Center) { Text("Фото", style = MaterialTheme.typography.labelSmall) }
}

private fun fieldEventSummary(event: JournalEventEntity): String = listOfNotNull(
    event.comment?.takeIf(String::isNotBlank),
    event.fishSpecies?.let { "Вид рыбы: $it" },
    event.fishCount?.let { "Количество: $it" },
    event.fishWeight?.let { "Вес: $it кг" },
    event.fishLength?.let { "Длина: $it см" },
    event.lure?.let { "Приманка: $it" },
    event.tackle?.let { "Снасти: $it" },
    event.animalSpecies?.let { "Вид животного: $it" },
    event.huntOutcome?.let { "${it.label}" },
    event.placeName?.let { "Место: $it" }
).joinToString(" · ")

private inline fun <T> fieldRead(read: () -> T, failure: (String) -> T): T = try {
    read()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (error: Exception) {
    failure(error.message ?: "Неизвестная ошибка чтения.")
}

private fun fieldDateTime(timestamp: Long): String = SimpleDateFormat("d MMM yyyy · HH:mm", Locale("ru")).format(Date(timestamp))
private fun fieldNumber(value: Double): String = String.format(Locale.ROOT, "%.1f", value).trimEnd('0').trimEnd('.')
