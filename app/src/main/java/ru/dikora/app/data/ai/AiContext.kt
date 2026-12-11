package ru.dikora.app.data.ai

import kotlinx.coroutines.flow.first
import ru.dikora.app.data.LocalPlaceRepository
import ru.dikora.app.data.PlaceLoadResult
import ru.dikora.app.data.PlaceVisitLoadResult
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.gear.GearLoadResult
import ru.dikora.app.data.gear.GearMaintenanceLoadResult
import ru.dikora.app.data.gear.GearMaintenanceStore
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.journal.JournalGearListResult
import ru.dikora.app.data.journal.JournalGearRepository
import ru.dikora.app.data.journal.JournalRepository
import ru.dikora.app.data.journal.unambiguousJournalOutings
import ru.dikora.app.data.journal.selectJournalEvents
import ru.dikora.app.data.journal.OutingKind
import ru.dikora.app.data.journal.JournalEventType
import ru.dikora.app.data.journal.OutingStatus
import ru.dikora.app.data.knowledge.KnowledgeLoadResult
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.knowledge.materialType
import ru.dikora.app.data.planner.PlannerGearPreparationLoadResult
import ru.dikora.app.data.planner.PlannerGearPreparationStore
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.planner.PlannerTripLinkType
import ru.dikora.app.data.planner.PlannerTripLinksLoadResult
import ru.dikora.app.data.planner.PlannerTripLinksStore
import ru.dikora.app.data.safety.SafetyLoadResult
import ru.dikora.app.data.safety.SafetyRepository
import ru.dikora.app.data.weather.WeatherLoadResult
import ru.dikora.app.data.weather.WeatherObservationKind
import ru.dikora.app.data.weather.WeatherRepository
import ru.dikora.app.data.community.CommunityLoadResult
import ru.dikora.app.data.community.CommunityRepository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Domain events are evidence only for their compatible outing kind. */
internal fun isAiJournalEventCompatible(kind: OutingKind?, type: JournalEventType): Boolean =
    kind != null && when (type) {
        JournalEventType.FISHING_RESULT -> kind == OutingKind.FISHING
        JournalEventType.HUNT_OBSERVATION -> kind == OutingKind.HUNTING
        else -> true
    }

data class AiLocalRecord(
    val module: AiModule,
    val id: String,
    val title: String,
    val body: String,
    val kind: String = "record",
    val date: Long? = null,
    val fields: Map<String, String> = emptyMap(),
    val verifiedAt: Long? = null,
    val sourceTitle: String? = null,
    val sourceUrl: String? = null
) {
    fun citation(): AiSource = AiSource(module, id, sanitizeAiText(title, 120), listOf(module.label, kind, fields["status"].orEmpty()).filter(String::isNotBlank).joinToString(" · "))
}

data class AiContextRead(
    val records: List<AiLocalRecord>,
    val warnings: List<String>,
    val usedModules: Set<AiModule>,
    val isPersonalDataEnabled: Boolean = false
)

/** On-demand, permission-gated adapter over existing repositories; it never writes module data. */
class AiContextGateway(
    private val journal: JournalRepository,
    private val placeRepository: ru.dikora.app.data.PlaceRepository,
    private val placeVisits: PlaceVisitStore,
    private val gear: GearRepository,
    private val gearMaintenance: GearMaintenanceStore,
    private val journalGear: JournalGearRepository,
    private val planner: PlannerRepository,
    private val plannerGearPreparation: PlannerGearPreparationStore,
    private val plannerTripLinks: PlannerTripLinksStore,
    private val knowledge: KnowledgeRepository,
    private val weather: WeatherRepository,
    private val safety: SafetyRepository,
    private val community: CommunityRepository
) {
    fun createActionEngine(): AiActionEngine = AiActionEngine(
        gearRepository = gear,
        plannerRepository = planner,
        placeRepository = placeRepository,
        journalRepository = journal
    )

    suspend fun read(preferences: AiPreferences, launch: AiLaunchContext, requested: AiModule?, analyzeAll: Boolean = false, relatedModules: Set<AiModule> = emptySet()): AiContextRead {
        val records = mutableListOf<AiLocalRecord>()
        val warnings = mutableListOf<String>()
        val successfullyRead = mutableSetOf<AiModule>()

        suspend fun loadKnowledgeCatalog() {
            try {
                when (val result = knowledge.load()) {
                    is KnowledgeLoadResult.Failure -> warnings += "${AiModule.KNOWLEDGE.label}: ${result.message}"
                    is KnowledgeLoadResult.Success -> {
                        result.entries.forEach { entry ->
                            val article = entry.article
                            if (article.isArchived || article.sourceStatus == KnowledgeSourceStatus.WITHDRAWN) return@forEach
                            records += AiLocalRecord(
                                AiModule.KNOWLEDGE, article.id, article.title,
                                listOf(article.category.label, article.scientificName.orEmpty(), article.summary, article.body.take(6_000), article.regionalNotes, article.seasonalNotes,
                                    article.subjects.joinToString(), article.evidence.joinToString { "${it.kind.label} (${it.checkedOn})" }
                                ).filter(String::isNotBlank).joinToString(" · "),
                                "article", article.verifiedAt,
                                mapOf("status" to article.sourceStatus.label, "archived" to article.isArchived.toString(), "category" to article.category.label, "materialType" to article.category.materialType().label, "source" to article.sourceTitle, "sourceUrl" to article.sourceUrl.orEmpty(), "regional" to article.regionalNotes, "seasonal" to article.seasonalNotes,
                                    "scientificName" to article.scientificName.orEmpty(), "regions" to article.regions.joinToString { it.label }),
                                article.verifiedAt, article.sourceTitle, article.sourceUrl
                            )
                        }
                        successfullyRead += AiModule.KNOWLEDGE
                    }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                warnings += "${AiModule.KNOWLEDGE.label}: ${error.message ?: "не удалось прочитать справочник"}"
            }
        }

        if (!preferences.usePersonalData) {
            loadKnowledgeCatalog()
            return AiContextRead(records, warnings, successfullyRead, isPersonalDataEnabled = false)
        }
        val allowed = preferences.enabledModules
        val target = requested ?: if (analyzeAll) null else launch.module
        val candidateModules = when {
            analyzeAll -> setOf(AiModule.JOURNAL, AiModule.MAP, AiModule.GEAR, AiModule.PLANNER, AiModule.KNOWLEDGE, AiModule.WEATHER, AiModule.SAFETY, AiModule.COMMUNITY)
            target != null -> setOf(target) + relatedModules + setOf(AiModule.KNOWLEDGE)
            else -> setOf(AiModule.KNOWLEDGE, AiModule.GEAR, AiModule.PLANNER)
        }
        val modules = candidateModules.intersect(allowed + setOf(AiModule.KNOWLEDGE))
        suspend fun guarded(module: AiModule, block: suspend () -> Unit) {
            if (module !in modules) return
            try { block(); successfullyRead += module } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (error: Exception) { warnings += "${module.label}: ${error.message ?: "не удалось прочитать локальные данные"}" }
        }

        var outingRows = emptyList<ru.dikora.app.data.journal.OutingEntity>()
        guarded(AiModule.JOURNAL) {
            val rawOutings = journal.observeOutings().first()
            outingRows = unambiguousJournalOutings(rawOutings)
            val selection = selectJournalEvents(journal.loadAllEventsForAnalytics(), outingRows.mapTo(hashSetOf()) { it.id })
            val outingKinds = outingRows.associate { it.id to it.kind }
            val events = selection.events.filter { isAiJournalEventCompatible(outingKinds[it.outingId], it.type) }
            if (events.size != selection.events.size) {
                warnings += "JOURNAL: исключены события, не соответствующие типу выезда."
            }
            if (selection.ambiguousIds.isNotEmpty() || rawOutings.distinct().size != outingRows.size) {
                warnings += "JOURNAL: неоднозначные записи исключены из контекста."
            }
            val eventRows = events.groupBy { it.outingId }
            val gearHistory = when (val result = journalGear.loadAll()) {
                is JournalGearListResult.Success -> result.records
                is JournalGearListResult.Failure -> { warnings += "${AiModule.JOURNAL.label}: ${result.message}"; emptyMap() }
            }
            outingRows.forEach { outing ->
                val related = eventRows[outing.id].orEmpty()
                val historicGear = gearHistory[outing.id]
                val eventText = related.joinToString("; ") { event ->
                    listOfNotNull(event.type.label, event.title, event.fishSpecies, event.animalSpecies, event.huntOutcome?.label, event.comment, event.lure, event.tackle).joinToString(" · ")
                }
                val gearText = listOfNotNull(historicGear?.kit?.name, historicGear?.kit?.items?.joinToString { it.name }, historicGear?.items?.joinToString { it.name }).joinToString("; ")
                records += AiLocalRecord(AiModule.JOURNAL, outing.id, outing.title, listOfNotNull(outing.kind.label, outing.status.label, outing.note, outing.finalComment, eventText, gearText).joinToString(" · "), "outing", outing.startedAt,
                    mapOf("kind" to outing.kind.name, "status" to outing.status.name, "eventCount" to related.size.toString(), "photoCount" to "${related.count { it.type == ru.dikora.app.data.journal.JournalEventType.PHOTO }}", "gear" to gearText,
                        "actualGearItemIds" to historicGear?.items.orEmpty().map { it.id }.plus(historicGear?.kit?.items.orEmpty().map { it.id }).distinct().joinToString(","),
                        "actualGearKitId" to historicGear?.kit?.id.orEmpty(), "completedAt" to (outing.completedAt?.toString() ?: "")))
            }
            events.forEach { event ->
                records += AiLocalRecord(AiModule.JOURNAL, event.outingId, event.title.ifBlank { event.type.label }, listOfNotNull(event.type.label, event.comment, event.fishSpecies, event.animalSpecies, event.huntOutcome?.label, event.lure, event.tackle).joinToString(" · "), "event", event.occurredAt,
                    mapOf("eventId" to event.id, "outingId" to event.outingId, "eventType" to event.type.name, "fishCount" to (event.fishCount?.toString() ?: ""), "fishSpecies" to event.fishSpecies.orEmpty(), "animalSpecies" to event.animalSpecies.orEmpty()))
            }
        }
        guarded(AiModule.MAP) {
            val places = when (val result = placeRepository.loadPlaces()) { is PlaceLoadResult.Success -> result.places; is PlaceLoadResult.Failure -> error(result.message) }
            var linksLoaded = true
            val links = when (val result = placeVisits.load()) {
                is PlaceVisitLoadResult.Success -> result.links
                is PlaceVisitLoadResult.Failure -> { linksLoaded = false; warnings += "${AiModule.MAP.label}: ${result.message}"; emptyList() }
            }
            val visits = outingRows.associate { outing -> outing.id to placeVisits.effectivePlaceId(links, outing.id, outing.updatedAt) }
            places.forEach { place ->
                val matched = visits.filterValues { it == place.id }.keys.mapNotNull { id -> outingRows.firstOrNull { it.id == id } }
                val rawLinkIds = links.filter { link ->
                    link.placeId == place.id && (
                        outingRows.none { it.id == link.outingId } ||
                            outingRows.any { outing -> outing.id == link.outingId && placeVisits.effectivePlaceId(links, outing.id, outing.updatedAt) == place.id }
                        )
                }.map { it.outingId }.distinct()
                records += AiLocalRecord(AiModule.MAP, place.id, place.name, listOf(place.category.label, place.description, if (place.latitude != null && place.longitude != null) "координаты сохранены" else "без сохранённых координат").joinToString(" · "), "place", place.createdAt,
                    mapOf("category" to place.category.name, "favorite" to place.isFavorite.toString(), "visitCount" to if (AiModule.JOURNAL in modules && linksLoaded) matched.size.toString() else "", "linkedOutingIds" to if (linksLoaded) matched.map { it.id }.distinct().joinToString(",") else "", "rawLinkedOutingIds" to if (linksLoaded) rawLinkIds.joinToString(",") else "", "lastVisit" to (matched.maxOfOrNull { it.startedAt }?.toString() ?: ""), "outingKinds" to matched.joinToString { it.kind.label }))
            }
            if (AiModule.JOURNAL in modules) outingRows.forEach { outing ->
                val linkedPlaceId = visits[outing.id].orEmpty()
                if (linkedPlaceId.isNotBlank()) {
                    val index = records.indexOfFirst { it.module == AiModule.JOURNAL && it.kind == "outing" && it.id == outing.id }
                    if (index >= 0) records[index] = records[index].copy(fields = records[index].fields + ("mapPlaceId" to linkedPlaceId))
                }
            }
        }
        guarded(AiModule.GEAR) {
            val snapshot = when (val loaded = gear.load()) { is GearLoadResult.Success -> loaded.snapshot; is GearLoadResult.Failure -> error(loaded.message) }
            val kitsByItem = snapshot.kits.flatMap { kit -> kit.itemIds.map { it to kit.name } }.groupBy({ it.first }, { it.second })
            var maintenanceLoaded = true
            val maintenance = when (val loaded = gearMaintenance.load()) {
                is GearMaintenanceLoadResult.Success -> loaded.entries
                is GearMaintenanceLoadResult.Failure -> { maintenanceLoaded = false; warnings += "${AiModule.GEAR.label}: ${loaded.message}"; emptyList() }
            }
            snapshot.items.forEach { item ->
                val service = maintenance.filter { it.gearItemId == item.id }
                records += AiLocalRecord(AiModule.GEAR, item.id, item.name, listOf(item.category.label, item.direction.label, item.condition.label, item.brand, item.model, item.description, item.notes, kitsByItem[item.id]?.joinToString()).filterNotNull().joinToString(" · "), "item", item.updatedAt,
                    mapOf("direction" to item.direction.name, "condition" to item.condition.name, "quantity" to item.quantity.toString(), "kitNames" to kitsByItem[item.id].orEmpty().joinToString(), "maintenanceAvailable" to maintenanceLoaded.toString(), "lastMaintenance" to if (maintenanceLoaded) service.maxOfOrNull { it.performedAt }?.toString().orEmpty() else "", "maintenanceCount" to if (maintenanceLoaded) service.size.toString() else ""))
            }
            snapshot.kits.forEach { kit -> records += AiLocalRecord(AiModule.GEAR, kit.id, kit.name, kit.itemIds.mapNotNull { id -> snapshot.items.firstOrNull { it.id == id }?.name }.joinToString("; "), "kit", fields = mapOf("itemIds" to kit.itemIds.joinToString(), "builtIn" to kit.isBuiltIn.toString())) }
        }
        guarded(AiModule.PLANNER) {
            val plans = when (val result = planner.load()) { is PlannerLoadResult.Success -> result.plans; is PlannerLoadResult.Failure -> error(result.message) }
            var prepLoaded = true
            val prep = when (val result = plannerGearPreparation.load()) {
                is PlannerGearPreparationLoadResult.Success -> result.states
                is PlannerGearPreparationLoadResult.Failure -> { prepLoaded = false; warnings += "${AiModule.PLANNER.label}: ${result.message}"; emptyMap() }
            }
            val tripLinks = when (val result = plannerTripLinks.load()) {
                is PlannerTripLinksLoadResult.Success -> result.links
                is PlannerTripLinksLoadResult.Failure -> { warnings += "${AiModule.PLANNER.label}: ${result.message}"; emptyList() }
            }
            plans.forEach { plan ->
                val pendingTasks = plan.checklist.count { !it.isCompleted }
                val checklistText = plan.checklist.joinToString("; ") { "${it.title} (${if (it.isCompleted) "готово" else "не отмечено"})" }
                val gearMarks = prep.filterKeys { it.planId == plan.id }
                records += AiLocalRecord(AiModule.PLANNER, plan.id, plan.title, listOf(plan.type.label, plan.status.label, plan.notes, plan.goals, checklistText, plan.gearKitIds.joinToString()).filterNotNull().joinToString(" · "), "plan", plan.startsAt,
                    mapOf("status" to plan.status.name, "type" to plan.type.name, "placeId" to plan.placeId.orEmpty(), "pendingTasks" to pendingTasks.toString(), "taskCount" to plan.checklist.size.toString(), "kitIds" to plan.gearKitIds.joinToString(","), "linkedOutingIds" to plan.linkedOutingIds.joinToString(","),
                        "safetyPlanIds" to tripLinks.filter { it.planId == plan.id && it.type == PlannerTripLinkType.SAFETY_PLAN }.map { it.targetId }.joinToString(","),
                        "knowledgeArticleIds" to tripLinks.filter { it.planId == plan.id && it.type == PlannerTripLinkType.KNOWLEDGE_ARTICLE }.map { it.targetId }.joinToString(","),
                        "gearPreparationAvailable" to prepLoaded.toString(), "gearMarkedCount" to if (prepLoaded) gearMarks.count { it.value.isChecked || it.value.isPacked || it.value.isSelected }.toString() else "", "gearCheckedIds" to if (prepLoaded) gearMarks.filterValues { it.isChecked }.keys.joinToString(",") else "", "gearPackedIds" to if (prepLoaded) gearMarks.filterValues { it.isPacked }.keys.joinToString(",") else "", "gearSelectedIds" to if (prepLoaded) gearMarks.filterValues { it.isSelected }.keys.joinToString(",") else ""))
            }
        }
        guarded(AiModule.KNOWLEDGE) {
            loadKnowledgeCatalog()
        }
        guarded(AiModule.WEATHER) {
            when (val result = weather.load()) {
                is WeatherLoadResult.Failure -> error(result.message)
                is WeatherLoadResult.Success -> {
                    result.observations.forEach { row ->
                        records += AiLocalRecord(AiModule.WEATHER, row.id, row.locationName.ifBlank { "Наблюдение погоды" }, listOf(row.kind.label, row.comment, row.temperatureC?.let { "${it} °C" }, row.windSpeedMps?.let { "ветер ${it} м/с" }, row.precipitationMm?.let { "осадки ${it} мм" }, row.pressureHpa?.let { "давление ${it} hPa" }).filterNotNull().joinToString(" · "), "observation", row.observedAt,
                            mapOf("kind" to row.kind.name, "temperatureC" to (row.temperatureC?.toString() ?: ""), "windMps" to (row.windSpeedMps?.toString() ?: ""), "precipitationMm" to (row.precipitationMm?.toString() ?: ""), "pressureHpa" to (row.pressureHpa?.toString() ?: ""), "humidity" to (row.humidityPercent?.toString() ?: ""), "outingId" to row.outingId.orEmpty(), "mapPlaceId" to row.mapPlaceId.orEmpty()))
                    }
                    result.forecasts.forEach { forecast ->
                        val point = forecast.current
                        val location = result.locations.singleOrNull { it.id == forecast.locationId }
                        records += AiLocalRecord(AiModule.WEATHER, forecast.locationId, location?.name ?: "Прогноз WEATHER", listOf(
                            point?.temperatureC?.let { "${it} °C" }, point?.windSpeedMps?.let { "ветер ${it} м/с" }, point?.precipitationMm?.let { "осадки ${it} мм" },
                            point?.pressureHpa?.let { "давление ${it} hPa" }, forecast.attribution, forecast.sourceName
                        ).filterNotNull().joinToString(" · "), "forecast", forecast.fetchedAt,
                            mapOf("kind" to "SAVED_PROVIDER_FORECAST", "locationId" to forecast.locationId, "mapPlaceId" to location?.mapPlaceId.orEmpty(), "fetchedAt" to forecast.fetchedAt.toString(), "validUntil" to (forecast.validUntil?.toString() ?: ""), "source" to forecast.sourceName, "attribution" to forecast.attribution, "forecastStatus" to forecast.status().label))
                    }
                }
            }
        }
        guarded(AiModule.SAFETY) {
            when (val result = safety.load()) {
                is SafetyLoadResult.Failure -> error(result.message)
                is SafetyLoadResult.Success -> {
                    result.snapshot.plans.forEach { plan -> records += AiLocalRecord(AiModule.SAFETY, plan.id, plan.title, listOf(plan.type.label, plan.status.label, if (plan.returnAt != null) "контрольное время возврата задано" else "контрольное время не задано", "контакт доверия не включён в контекст").joinToString(" · "), "safety-plan", plan.updatedAt, mapOf("status" to plan.status.name, "hasReturnTime" to (plan.returnAt != null).toString())) }
                    result.snapshot.checklists.forEach { group -> records += AiLocalRecord(AiModule.SAFETY, group.kind.name, group.kind.label, group.items.joinToString("; ") { "${it.title}: ${if (it.checked) "отмечено" else "не отмечено"}" }, "safety-checklist", fields = mapOf("unchecked" to group.items.count { !it.checked }.toString(), "count" to group.items.size.toString())) }
                }
            }
        }
        guarded(AiModule.COMMUNITY) {
            when (val result = community.load()) {
                is CommunityLoadResult.Failure -> error(result.message)
                is CommunityLoadResult.Success -> {
                    val draftCount = result.snapshot.drafts.count { it.status.name != "PUBLISHED" }
                    records += AiLocalRecord(AiModule.COMMUNITY, result.snapshot.profile.id, "Локальный профиль COMMUNITY", "Гостевой профиль; черновиков $draftCount; без сетевой учётной записи.", "community", fields = mapOf("draftCount" to draftCount.toString(), "networkAccount" to "false"))
                }
            }
        }
        // A precise launch ID is looked up only inside the selected module's already-authorized data.
        val grouped = records.groupBy(AiLocalRecord::module)
        grouped.forEach { (module, rows) ->
            if (rows.size > MAX_CONTEXT_RECORDS_PER_MODULE) warnings += "${module.label}: анализ ограничен первыми $MAX_CONTEXT_RECORDS_PER_MODULE записями; статистика может быть неполной."
        }
        val order = listOfNotNull(launch.module, requested).distinct() + AiModule.entries.filterNot { it == launch.module || it == requested }
        val bounded = order.flatMap { module ->
            val rows = grouped[module].orEmpty()
            val match = if (module == launch.module && launch.recordId != null) rows.firstOrNull { it.id == launch.recordId } else null
            listOfNotNull(match) + rows.filterNot { it.id == match?.id }.take(MAX_CONTEXT_RECORDS_PER_MODULE - (if (match == null) 0 else 1))
        }
        return AiContextRead(bounded, warnings, successfullyRead, isPersonalDataEnabled = true)
    }

    companion object { private const val MAX_CONTEXT_RECORDS_PER_MODULE = 600 }
}

internal fun aiDate(time: Long?): String = time?.let { SimpleDateFormat("dd.MM.yyyy", Locale("ru")).format(Date(it)) } ?: "дата не указана"
