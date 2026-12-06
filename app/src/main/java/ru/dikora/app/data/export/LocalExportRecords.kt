package ru.dikora.app.data.export

import org.json.JSONArray
import org.json.JSONObject
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.PlaceRepository
import ru.dikora.app.data.gear.GearItem
import ru.dikora.app.data.gear.GearKit
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.journal.JournalGearSelection
import ru.dikora.app.data.journal.JournalGearListResult
import ru.dikora.app.data.journal.JournalGearRepository
import ru.dikora.app.data.journal.JournalRepository
import ru.dikora.app.data.journal.JournalEventWithPhotos
import ru.dikora.app.data.journal.JournalPhotoEntity
import ru.dikora.app.data.journal.OutingWithEvents
import ru.dikora.app.data.knowledge.KnowledgePersonalRecord
import ru.dikora.app.data.planner.PlannerPlan
import ru.dikora.app.data.safety.SafetyPlan
import java.io.File
import java.util.Locale

fun mapExportRecord(place: PlaceEntry, repository: PlaceRepository): DikoraExportRecord {
    val attachments = place.photoFileNames.mapIndexed { index, name ->
        val file = repository.photoFile(name)
        photoAttachment(file, index, name)
    }
    val photoJson = JSONArray().apply { attachments.forEach { put(JSONObject().put("path", it.archivePath).put("mimeType", it.mimeType)) } }
    val json = JSONObject()
        .put("id", place.id).put("name", place.name).put("description", place.description)
        .put("category", place.category.name).put("latitude", place.latitude ?: JSONObject.NULL)
        .put("longitude", place.longitude ?: JSONObject.NULL).put("createdAt", place.createdAt)
        .put("isFavorite", place.isFavorite).put("isPrivate", place.isPrivate).put("photos", photoJson)
    return DikoraExportRecord("MAP", "PLACE", place.id, json.toString(), attachments)
}

fun gearKitExportRecord(kit: GearKit, allItems: List<GearItem>, repository: GearRepository): DikoraExportRecord {
    val itemsById = allItems.associateBy(GearItem::id)
    val selected = kit.itemIds.map { id -> itemsById[id] ?: error("В комплекте есть отсутствующий предмет: $id") }
    val attachments = selected.mapNotNull { item -> item.photoFileName?.let { name ->
        photoAttachment(repository.photoFile(name), selected.indexOf(item), name)
    } }
    val paths = selected.mapIndexedNotNull { index, item -> item.photoFileName?.let { item.id to attachmentPath(index, it) } }.toMap()
    val json = JSONObject().put("id", kit.id).put("name", kit.name).put("isBuiltIn", kit.isBuiltIn)
        .put("itemIds", JSONArray(kit.itemIds)).put("items", JSONArray().apply {
            selected.forEach { item ->
                put(JSONObject().put("id", item.id).put("name", item.name).put("category", item.category.name)
                    .put("direction", item.direction.name).put("brand", item.brand ?: JSONObject.NULL)
                    .put("model", item.model ?: JSONObject.NULL).put("purchasedAt", item.purchasedAt ?: JSONObject.NULL)
                    .put("condition", item.condition.name).put("cost", item.cost ?: JSONObject.NULL).put("quantity", item.quantity)
                    .put("description", item.description).put("notes", item.notes).put("createdAt", item.createdAt)
                    .put("updatedAt", item.updatedAt).put("photo", item.photoFileName?.let { filename ->
                        val path = paths[item.id] ?: error("Не удалось построить путь фотографии предмета.")
                        JSONObject().put("path", path).put("mimeType", attachments.single { it.archivePath == path }.mimeType)
                    } ?: JSONObject.NULL))
            }
        })
    return DikoraExportRecord("GEAR", "KIT", kit.id, json.toString(), attachments)
}

fun plannerExportRecord(plan: PlannerPlan): DikoraExportRecord {
    val json = JSONObject().put("id", plan.id).put("title", plan.title).put("type", plan.type.name)
        .put("startsAt", plan.startsAt).put("durationMinutes", plan.durationMinutes)
        .put("placeId", plan.placeId ?: JSONObject.NULL).put("notes", plan.notes).put("goals", plan.goals)
        .put("status", plan.status.name).put("gearKitIds", JSONArray(plan.gearKitIds))
        .put("linkedOutingIds", JSONArray(plan.linkedOutingIds)).put("createdAt", plan.createdAt)
        .put("updatedAt", plan.updatedAt).put("checklist", JSONArray().apply {
            plan.checklist.forEach { put(JSONObject().put("id", it.id).put("title", it.title).put("kind", it.kind.name).put("isCompleted", it.isCompleted)) }
        })
    return DikoraExportRecord("PLANNER", "PLAN", plan.id, json.toString())
}

fun knowledgePersonalExportRecord(record: KnowledgePersonalRecord): DikoraExportRecord {
    val json = JSONObject().put("articleId", record.articleId).put("isFavorite", record.isFavorite)
        .put("note", record.note).put("isSavedOffline", record.isSavedOffline)
        .put("lastViewedAt", record.lastViewedAt ?: JSONObject.NULL)
    return DikoraExportRecord("KNOWLEDGE", "PERSONAL_RECORD", record.articleId, json.toString())
}

fun safetyPlanExportRecord(plan: SafetyPlan): DikoraExportRecord {
    val json = JSONObject().put("id", plan.id).put("title", plan.title).put("type", plan.type.name)
        .put("place", plan.place).put("returnAt", plan.returnAt ?: JSONObject.NULL)
        .put("participants", plan.participants).put("trustedContact", plan.trustedContact)
        .put("notes", plan.notes).put("status", plan.status.name)
        .put("createdAt", plan.createdAt).put("updatedAt", plan.updatedAt)
    return DikoraExportRecord("SAFETY", "PLAN", plan.id, json.toString())
}

suspend fun prepareJournalExport(outingId: String, repository: JournalRepository, gearRepository: JournalGearRepository): DikoraExportRecord {
    val outing = repository.loadOutingWithEventsForExport(outingId) ?: error("Выезд не найден.")
    val photos = repository.loadOutingPhotosForExport(outingId)
    val gear = when (val loaded = gearRepository.load(outingId)) {
        is JournalGearListResult.Success -> loaded.records[outingId]
        is JournalGearListResult.Failure -> error(loaded.message)
    }
    return journalExportRecord(outing, gear, repository, photos)
}

fun journalExportRecord(
    outing: OutingWithEvents,
    gear: JournalGearSelection?,
    repository: JournalRepository,
    allPhotos: List<JournalPhotoEntity> = outing.events.flatMap { it.photos }
): DikoraExportRecord = journalExportRecord(outing, gear, repository::photoFile, allPhotos)

fun journalExportRecord(
    outing: OutingWithEvents,
    gear: JournalGearSelection?,
    photoFile: (String) -> File,
    allPhotos: List<JournalPhotoEntity>
): DikoraExportRecord {
    val events = outing.events.sortedWith(compareBy<JournalEventWithPhotos> { it.event.occurredAt }.thenBy { it.event.id })
    val eventIds = events.mapTo(mutableSetOf()) { it.event.id }
    val photos = allPhotos.filter { it.outingId == outing.outing.id }
        .sortedWith(compareBy<JournalPhotoEntity> { it.addedAt }.thenBy { it.id }).distinctBy { it.id }
    val pathsById = photos.mapIndexed { index, photo -> photo.id to attachmentPath(index, photo.localFileName) }.toMap()
    val attachments = photos.map { photo ->
        val name = photo.localFileName
        require(name.isNotBlank() && File(name).name == name && '/' !in name && '\\' !in name) { "Имя фотографии JOURNAL небезопасно." }
        val format = imageFormat(name, photo.mimeType)
        DikoraExportAttachment(photoFile(name), pathsById.getValue(photo.id), format.mimeType)
    }
    val photosByEvent = photos.filter { photo -> photo.eventId?.let(eventIds::contains) == true }
        .groupBy { requireNotNull(it.eventId) }
    val unassignedPhotos = photos.filter { photo -> photo.eventId?.let(eventIds::contains) != true }
    val json = JSONObject().put("outing", outing.outing.toExportJson()).put("events", JSONArray().apply {
        events.forEach { withPhotos ->
            put(withPhotos.event.toExportJson().put("photos", photoJsonArray(photosByEvent[withPhotos.event.id].orEmpty(), pathsById)))
        }
    }).put("unassignedPhotos", photoJsonArray(unassignedPhotos, pathsById))
        .put("gearSnapshot", gear?.toExportJson() ?: JSONObject.NULL)
    return DikoraExportRecord("JOURNAL", "OUTING", outing.outing.id, json.toString(), attachments)
}

private fun photoJsonArray(photos: List<JournalPhotoEntity>, pathsById: Map<String, String>) = JSONArray().apply {
    photos.forEach { photo ->
        put(JSONObject().put("id", photo.id).put("path", pathsById[photo.id] ?: error("Не удалось сопоставить фотографию JOURNAL."))
            .put("mimeType", imageFormat(photo.localFileName, photo.mimeType).mimeType).put("addedAt", photo.addedAt))
    }
}

private fun ru.dikora.app.data.journal.OutingEntity.toExportJson() = JSONObject()
    .put("id", id).put("kind", kind.name).put("title", title).put("startedAt", startedAt)
    .put("place", place ?: JSONObject.NULL).put("note", note ?: JSONObject.NULL).put("status", status.name)
    .put("pausedAt", pausedAt ?: JSONObject.NULL).put("completedAt", completedAt ?: JSONObject.NULL)
    .put("finalComment", finalComment ?: JSONObject.NULL).put("updatedAt", updatedAt)

private fun ru.dikora.app.data.journal.JournalEventEntity.toExportJson() = JSONObject()
    .put("id", id).put("outingId", outingId).put("type", type.name).put("title", title)
    .put("occurredAt", occurredAt).put("comment", comment ?: JSONObject.NULL).put("fishSpecies", fishSpecies ?: JSONObject.NULL)
    .put("fishCount", fishCount ?: JSONObject.NULL).put("fishWeight", fishWeight ?: JSONObject.NULL)
    .put("fishLength", fishLength ?: JSONObject.NULL).put("lure", lure ?: JSONObject.NULL).put("tackle", tackle ?: JSONObject.NULL)
    .put("animalSpecies", animalSpecies ?: JSONObject.NULL).put("huntOutcome", huntOutcome?.name ?: JSONObject.NULL)
    .put("placeName", placeName ?: JSONObject.NULL)

private fun JournalGearSelection.toExportJson() = JSONObject().put("outingId", outingId)
    .put("items", JSONArray().apply { items.forEach { put(JSONObject().put("id", it.id).put("name", it.name)
        .put("category", it.category).put("brand", it.brand ?: JSONObject.NULL).put("model", it.model ?: JSONObject.NULL)) } })
    .put("kit", kit?.let { snapshot -> JSONObject().put("id", snapshot.id).put("name", snapshot.name)
        .put("items", JSONArray().apply { snapshot.items.forEach { put(JSONObject().put("id", it.id).put("name", it.name)
            .put("category", it.category).put("brand", it.brand ?: JSONObject.NULL).put("model", it.model ?: JSONObject.NULL)) } }) } ?: JSONObject.NULL)

private fun photoAttachment(file: File, index: Int, originalName: String): DikoraExportAttachment {
    val format = imageFormat(originalName, mime = null)
    return DikoraExportAttachment(file, attachmentPath(index, originalName), format.mimeType)
}

private fun imageFormat(originalName: String, mime: String?): ExportImageFormat {
    val extension = originalName.substringAfterLast('.', "").lowercase(Locale.ROOT)
    val format = ExportImageFormat.values().singleOrNull { it.acceptsExtension(extension) }
        ?: error("Расширение фотографии не поддерживается.")
    require(mime == null || format.acceptsMime(mime)) { "MIME-тип фотографии не соответствует расширению." }
    return format
}

private fun attachmentPath(index: Int, originalName: String): String {
    val format = imageFormat(originalName, mime = null)
    return "photos/${(index + 1).toString().padStart(4, '0')}.${format.extension}"
}

suspend fun resolveMapExport(request: LocalExportRequest, repository: PlaceRepository): DikoraExportRecord {
    require(request.module == "MAP" && request.recordType == "PLACE")
    val places = when (val loaded = repository.loadPlaces()) {
        is ru.dikora.app.data.PlaceLoadResult.Success -> loaded.places
        is ru.dikora.app.data.PlaceLoadResult.Failure -> error(loaded.message)
    }
    return mapExportRecord(places.requireUnique(request.recordId, PlaceEntry::id), repository)
}

fun resolveGearExport(request: LocalExportRequest, repository: GearRepository): DikoraExportRecord {
    require(request.module == "GEAR" && request.recordType == "KIT")
    val snapshot = when (val loaded = repository.load()) {
        is ru.dikora.app.data.gear.GearLoadResult.Success -> loaded.snapshot
        is ru.dikora.app.data.gear.GearLoadResult.Failure -> error(loaded.message)
    }
    return gearKitExportRecord(snapshot.kits.requireUnique(request.recordId, GearKit::id), snapshot.items, repository)
}

suspend fun resolveJournalExport(
    request: LocalExportRequest,
    repository: JournalRepository,
    gearRepository: JournalGearRepository
): DikoraExportRecord {
    require(request.module == "JOURNAL" && request.recordType == "OUTING")
    return prepareJournalExport(request.recordId, repository, gearRepository)
}

fun resolveKnowledgeExport(request: LocalExportRequest, repository: ru.dikora.app.data.knowledge.KnowledgeRepository): DikoraExportRecord {
    require(request.module == "KNOWLEDGE" && request.recordType == "PERSONAL_RECORD")
    val record = if (request.requiresStoredPersonalRow) {
        val matches = repository.loadPersonalRecords().getOrThrow().filter { it.articleId == request.recordId }
        require(matches.size == 1) { "Личная запись больше не существует или имеет неоднозначный ID." }
        matches.single()
    } else {
        repository.loadPersonalRecord(request.recordId).getOrThrow()
    }
    return knowledgePersonalExportRecord(record)
}

fun resolvePlannerExport(request: LocalExportRequest, repository: ru.dikora.app.data.planner.PlannerRepository): DikoraExportRecord {
    require(request.module == "PLANNER" && request.recordType == "PLAN")
    val plans = when (val loaded = repository.load()) {
        is ru.dikora.app.data.planner.PlannerLoadResult.Success -> loaded.plans
        is ru.dikora.app.data.planner.PlannerLoadResult.Failure -> error(loaded.message)
    }
    return plannerExportRecord(plans.requireUnique(request.recordId, PlannerPlan::id))
}

fun resolveSafetyExport(request: LocalExportRequest, repository: ru.dikora.app.data.safety.SafetyRepository): DikoraExportRecord {
    require(request.module == "SAFETY" && request.recordType == "PLAN")
    val snapshot = when (val loaded = repository.load()) {
        is ru.dikora.app.data.safety.SafetyLoadResult.Success -> loaded.snapshot
        is ru.dikora.app.data.safety.SafetyLoadResult.Failure -> error(loaded.message)
    }
    return safetyPlanExportRecord(snapshot.plans.requireUnique(request.recordId, SafetyPlan::id))
}

private fun <T> List<T>.requireUnique(id: String, idOf: (T) -> String): T {
    val matches = filter { idOf(it) == id }
    require(matches.size == 1) {
        if (matches.isEmpty()) "Выбранная запись больше не существует."
        else "Выбранная запись имеет неоднозначный ID; экспорт остановлен."
    }
    return matches.single()
}
