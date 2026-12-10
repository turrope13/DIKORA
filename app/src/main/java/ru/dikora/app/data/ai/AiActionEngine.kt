package ru.dikora.app.data.ai

import org.json.JSONArray
import org.json.JSONObject
import ru.dikora.app.data.PlaceCategory
import ru.dikora.app.data.PlaceDraft
import ru.dikora.app.data.PlaceRepository
import ru.dikora.app.data.gear.GearCategory
import ru.dikora.app.data.gear.GearCondition
import ru.dikora.app.data.gear.GearDirection
import ru.dikora.app.data.gear.GearDraft
import ru.dikora.app.data.gear.GearLoadResult
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.journal.JournalRepository
import ru.dikora.app.data.journal.OutingKind
import ru.dikora.app.data.planner.PlannerChecklistEntry
import ru.dikora.app.data.planner.PlannerChecklistKind
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.PlannerPlanDraft
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.data.planner.PlannerTripType
import java.util.UUID

enum class ActionDraftStatus {
    PENDING,
    APPLIED,
    DISMISSED
}

sealed interface AiActionDraft {
    val id: String
    val type: String
    val title: String
    val status: ActionDraftStatus

    data class GearKit(
        override val id: String = UUID.randomUUID().toString(),
        override val title: String,
        val category: String,
        val items: List<String>,
        val notes: String = "",
        override val status: ActionDraftStatus = ActionDraftStatus.PENDING
    ) : AiActionDraft {
        override val type: String = "GEAR_KIT"
    }

    data class Checklist(
        override val id: String = UUID.randomUUID().toString(),
        override val title: String,
        val category: String,
        val items: List<String>,
        override val status: ActionDraftStatus = ActionDraftStatus.PENDING
    ) : AiActionDraft {
        override val type: String = "CHECKLIST"
    }

    data class MapPlaceDraft(
        override val id: String = UUID.randomUUID().toString(),
        override val title: String,
        val category: String,
        val description: String,
        val tags: List<String> = emptyList(),
        override val status: ActionDraftStatus = ActionDraftStatus.PENDING
    ) : AiActionDraft {
        override val type: String = "MAP_PLACE"
    }

    data class JournalDraft(
        override val id: String = UUID.randomUUID().toString(),
        override val title: String,
        val notes: String,
        val tags: List<String> = emptyList(),
        override val status: ActionDraftStatus = ActionDraftStatus.PENDING
    ) : AiActionDraft {
        override val type: String = "JOURNAL_NOTE"
    }

    data class TripPlanDraft(
        override val id: String = UUID.randomUUID().toString(),
        override val title: String,
        val tripType: String = "FISHING",
        val durationMinutes: Int = 1440,
        val goals: String = "",
        val notes: String = "",
        val checklistItems: List<String> = emptyList(),
        val gearKitNames: List<String> = emptyList(),
        override val status: ActionDraftStatus = ActionDraftStatus.PENDING
    ) : AiActionDraft {
        override val type: String = "TRIP_PLAN"
    }

    fun toJson(): JSONObject {
        val json = JSONObject()
        json.put("id", id)
        json.put("type", type)
        json.put("title", title)
        json.put("status", status.name)
        when (this) {
            is GearKit -> {
                json.put("category", category)
                json.put("notes", notes)
                json.put("items", JSONArray(items))
            }
            is Checklist -> {
                json.put("category", category)
                json.put("items", JSONArray(items))
            }
            is MapPlaceDraft -> {
                json.put("category", category)
                json.put("description", description)
                json.put("tags", JSONArray(tags))
            }
            is JournalDraft -> {
                json.put("notes", notes)
                json.put("tags", JSONArray(tags))
            }
            is TripPlanDraft -> {
                json.put("tripType", tripType)
                json.put("durationMinutes", durationMinutes)
                json.put("goals", goals)
                json.put("notes", notes)
                json.put("checklistItems", JSONArray(checklistItems))
                json.put("gearKitNames", JSONArray(gearKitNames))
            }
        }
        return json
    }

    companion object {
        fun fromJson(json: JSONObject): AiActionDraft? {
            return try {
                val id = json.optString("id", UUID.randomUUID().toString())
                val type = json.optString("type")
                val title = json.optString("title", "")
                val statusStr = json.optString("status", ActionDraftStatus.PENDING.name)
                val status = runCatching { ActionDraftStatus.valueOf(statusStr) }.getOrDefault(ActionDraftStatus.PENDING)

                when (type) {
                    "GEAR_KIT" -> {
                        val itemsArr = json.optJSONArray("items") ?: JSONArray()
                        val items = (0 until itemsArr.length()).map { itemsArr.getString(it) }
                        GearKit(id, title, json.optString("category", "Снаряжение"), items, json.optString("notes", ""), status)
                    }
                    "CHECKLIST" -> {
                        val itemsArr = json.optJSONArray("items") ?: JSONArray()
                        val items = (0 until itemsArr.length()).map { itemsArr.getString(it) }
                        Checklist(id, title, json.optString("category", "Подготовка"), items, status)
                    }
                    "MAP_PLACE" -> {
                        val tagsArr = json.optJSONArray("tags") ?: JSONArray()
                        val tags = (0 until tagsArr.length()).map { tagsArr.getString(it) }
                        MapPlaceDraft(id, title, json.optString("category", "Рыбалка"), json.optString("description", ""), tags, status)
                    }
                    "JOURNAL_NOTE" -> {
                        val tagsArr = json.optJSONArray("tags") ?: JSONArray()
                        val tags = (0 until tagsArr.length()).map { tagsArr.getString(it) }
                        JournalDraft(id, title, json.optString("notes", ""), tags, status)
                    }
                    "TRIP_PLAN" -> {
                        val checkArr = json.optJSONArray("checklistItems") ?: JSONArray()
                        val checklist = (0 until checkArr.length()).map { checkArr.getString(it) }
                        val gearArr = json.optJSONArray("gearKitNames") ?: JSONArray()
                        val gearKits = (0 until gearArr.length()).map { gearArr.getString(it) }
                        TripPlanDraft(
                            id = id,
                            title = title,
                            tripType = json.optString("tripType", "FISHING"),
                            durationMinutes = json.optInt("durationMinutes", 1440),
                            goals = json.optString("goals", ""),
                            notes = json.optString("notes", ""),
                            checklistItems = checklist,
                            gearKitNames = gearKits,
                            status = status
                        )
                    }
                    else -> null
                }
            } catch (_: Exception) {
                null
            }
        }
    }
}

/**
 * Action Engine responsible for executing user-approved action drafts.
 * Never applies changes silently or without user confirmation.
 */
class AiActionEngine(
    private val gearRepository: GearRepository? = null,
    private val plannerRepository: PlannerRepository? = null,
    private val placeRepository: PlaceRepository? = null,
    private val journalRepository: JournalRepository? = null
) {

    suspend fun applyDraft(draft: AiActionDraft): Result<String> {
        if (draft.status == ActionDraftStatus.APPLIED) {
            return Result.failure(IllegalStateException("Это действие уже было применено."))
        }
        if (draft.status == ActionDraftStatus.DISMISSED) {
            return Result.failure(IllegalStateException("Отклонённое действие нельзя применить."))
        }

        return try {
            when (draft) {
                is AiActionDraft.GearKit -> applyGearKit(draft)
                is AiActionDraft.Checklist -> applyChecklist(draft)
                is AiActionDraft.MapPlaceDraft -> applyMapPlace(draft)
                is AiActionDraft.JournalDraft -> applyJournalDraft(draft)
                is AiActionDraft.TripPlanDraft -> applyTripPlan(draft)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun applyTripPlan(draft: AiActionDraft.TripPlanDraft): Result<String> {
        val repo = plannerRepository ?: return Result.failure(IllegalStateException("Репозиторий планера недоступен"))
        if (draft.title.isBlank()) {
            return Result.failure(IllegalArgumentException("Название плана не может быть пустым."))
        }
        val type = when (draft.tripType.lowercase()) {
            "охота", "hunting" -> PlannerTripType.HUNTING
            "рыбалка", "fishing" -> PlannerTripType.FISHING
            else -> PlannerTripType.REST
        }
        val planDraft = PlannerPlanDraft(
            id = null,
            title = draft.title.trim(),
            type = type,
            startsAt = System.currentTimeMillis() + 86400000L,
            durationMinutes = draft.durationMinutes,
            placeId = null,
            goals = draft.goals.ifBlank { "План сформирован AI ассистентом Dikora" },
            notes = draft.notes,
            status = PlannerStatus.PLANNED,
            gearKitIds = emptySet(),
            checklist = draft.checklistItems.map {
                PlannerChecklistEntry(
                    id = UUID.randomUUID().toString(),
                    title = it.trim(),
                    kind = PlannerChecklistKind.TASK,
                    isCompleted = false
                )
            }
        )
        val saveResult = repo.save(planDraft)
        return if (saveResult.isSuccess) {
            Result.success("Создан новый план поездки '${draft.title}' с ${draft.checklistItems.size} пунктами чеклиста.")
        } else {
            Result.failure(saveResult.exceptionOrNull() ?: IllegalStateException("Не удалось создать план."))
        }
    }

    private suspend fun applyGearKit(draft: AiActionDraft.GearKit): Result<String> {
        val repo = gearRepository ?: return Result.failure(IllegalStateException("Репозиторий снаряжения недоступен"))
        if (draft.items.isEmpty()) {
            return Result.failure(IllegalArgumentException("Список предметов в комплекте пуст."))
        }
        var addedCount = 0

        val category = when (draft.category.lowercase()) {
            "удилища", "спиннинг", "удочки" -> GearCategory.RODS
            "катушки" -> GearCategory.REELS
            "приманки", "блесны", "воблеры" -> GearCategory.LURES
            "лески", "шнуры" -> GearCategory.LINES
            "одежда", "экипировка" -> GearCategory.CLOTHING
            "лагерь", "палатки", "бивуак" -> GearCategory.CAMPING
            else -> GearCategory.OTHER
        }

        val direction = when {
            draft.title.contains("охот", ignoreCase = true) -> GearDirection.HUNTING
            draft.title.contains("рыб", ignoreCase = true) -> GearDirection.FISHING
            draft.title.contains("поход", ignoreCase = true) || draft.title.contains("лагер", ignoreCase = true) -> GearDirection.CAMP_REST
            else -> GearDirection.UNIVERSAL
        }

        for (itemName in draft.items) {
            val itemDraft = GearDraft(
                id = null,
                name = itemName.trim(),
                category = category,
                direction = direction,
                photoFileName = null,
                brand = "",
                model = "",
                purchasedAt = null,
                condition = GearCondition.GOOD,
                cost = null,
                quantity = 1,
                description = "Добавлено через ассистент Dikora: ${draft.title}",
                notes = draft.notes
            )
            val result = repo.saveItem(itemDraft, emptySet(), null)
            if (result.isSuccess) addedCount++
        }

        if (addedCount == 0) {
            return Result.failure(IllegalStateException("Не удалось сохранить предметы из комплекта."))
        }

        return Result.success("В каталог снаряжения сохранено предметов: $addedCount из ${draft.items.size} (${category.label})")
    }

    private suspend fun applyChecklist(draft: AiActionDraft.Checklist): Result<String> {
        val repo = plannerRepository ?: return Result.failure(IllegalStateException("Репозиторий планера недоступен"))
        if (draft.items.isEmpty()) {
            return Result.failure(IllegalArgumentException("Список пунктов чеклиста пуст."))
        }
        val plansResult = repo.load()
        val plans = when (plansResult) {
            is PlannerLoadResult.Success -> plansResult.plans
            is PlannerLoadResult.Failure -> return Result.failure(IllegalStateException("Не удалось загрузить планы: ${plansResult.message}"))
        }

        val targetPlan = plans.firstOrNull { it.title.contains(draft.title, ignoreCase = true) }
            ?: plans.firstOrNull()

        if (targetPlan == null) {
            val tripType = when (draft.category.lowercase()) {
                "охота" -> PlannerTripType.HUNTING
                "рыбалка" -> PlannerTripType.FISHING
                else -> PlannerTripType.REST
            }
            val newPlanDraft = PlannerPlanDraft(
                id = null,
                title = draft.title.ifBlank { "Подготовка к поездке" },
                type = tripType,
                startsAt = System.currentTimeMillis() + 86400000L,
                durationMinutes = 1440,
                placeId = null,
                goals = "Чеклист сформирован AI ассистентом",
                notes = "Категория: ${draft.category}",
                status = PlannerStatus.PLANNED,
                gearKitIds = emptySet(),
                checklist = draft.items.map {
                    PlannerChecklistEntry(
                        id = UUID.randomUUID().toString(),
                        title = it.trim(),
                        kind = PlannerChecklistKind.TASK,
                        isCompleted = false
                    )
                }
            )
            val saveResult = repo.save(newPlanDraft)
            return if (saveResult.isSuccess) {
                Result.success("Создан новый план поездки '${draft.title}' с ${draft.items.size} пунктами чеклиста.")
            } else {
                Result.failure(saveResult.exceptionOrNull() ?: IllegalStateException("Не удалось создать план."))
            }
        }

        var addedCount = 0
        for (item in draft.items) {
            val res = repo.addChecklistEntry(targetPlan.id, item, PlannerChecklistKind.TASK)
            if (res.isSuccess) addedCount++
        }

        if (addedCount == 0) {
            return Result.failure(IllegalStateException("Не удалось добавить пункты в чеклист."))
        }

        return Result.success("В план '${targetPlan.title}' добавлено пунктов: $addedCount из ${draft.items.size}")
    }

    private suspend fun applyMapPlace(draft: AiActionDraft.MapPlaceDraft): Result<String> {
        val repo = placeRepository ?: return Result.failure(IllegalStateException("Репозиторий карты недоступен"))
        if (draft.title.isBlank()) {
            return Result.failure(IllegalArgumentException("Название места не может быть пустым."))
        }
        val placeCategory = when (draft.category.lowercase()) {
            "рыбалка", "клев", "водоем" -> PlaceCategory.FISHING
            "охота", "дичь" -> PlaceCategory.HUNTING
            "лагерь", "стоянка" -> PlaceCategory.CAMP
            else -> PlaceCategory.OTHER
        }

        val placeDraft = PlaceDraft(
            id = null,
            name = draft.title.trim(),
            description = draft.description,
            category = placeCategory,
            latitude = null, // Never invent coordinates!
            longitude = null,
            createdAt = System.currentTimeMillis(),
            photoFileNames = emptyList(),
            isFavorite = false,
            isPrivate = true
        )

        val result = repo.savePlace(placeDraft, emptyList())
        return if (result.isSuccess) {
            Result.success("Черновик места '${draft.title}' сохранён в справочник. Откройте карту, чтобы поставить метку на местности.")
        } else {
            Result.failure(result.exceptionOrNull() ?: IllegalStateException("Не удалось сохранить место."))
        }
    }

    private suspend fun applyJournalDraft(draft: AiActionDraft.JournalDraft): Result<String> {
        val repo = journalRepository ?: return Result.failure(IllegalStateException("Репозиторий дневника недоступен"))
        if (draft.title.isBlank()) {
            return Result.failure(IllegalArgumentException("Заголовок выезда не может быть пустым."))
        }
        return try {
            val outing = repo.startOuting(
                kind = OutingKind.FISHING,
                title = draft.title.trim(),
                startedAt = System.currentTimeMillis(),
                place = null,
                note = draft.notes
            )
            Result.success("Создан новый выезд в дневнике: '${outing.title}'")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
