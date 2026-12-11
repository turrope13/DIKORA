package ru.dikora.app.data.backup

import android.content.Context
import android.net.Uri
import android.content.SharedPreferences
import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PlaceLoadResult
import ru.dikora.app.data.PlaceVisitLoadResult
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.gear.GearLoadResult
import ru.dikora.app.data.gear.GearMaintenanceLoadResult
import ru.dikora.app.data.gear.GearFavoriteStore
import ru.dikora.app.data.gear.GearMaintenanceStore
import ru.dikora.app.data.gear.SharedPreferencesGearStorage
import ru.dikora.app.data.journal.JournalGearListResult
import ru.dikora.app.data.journal.JournalGearRepository
import ru.dikora.app.data.journal.JournalFavoriteStore
import ru.dikora.app.data.journal.SharedPreferencesJournalGearStorage
import ru.dikora.app.data.planner.PlannerGearPreparationLoadResult
import ru.dikora.app.data.planner.PlannerGearPreparationStore
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.PlannerTripLinksLoadResult
import ru.dikora.app.data.planner.PlannerTripLinksStore
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.planner.PlannerFavoriteStore
import ru.dikora.app.data.knowledge.CollectionLoadResult
import ru.dikora.app.data.knowledge.KnowledgeCatalogLoadResult
import ru.dikora.app.data.knowledge.KnowledgePersonalLoadResult
import ru.dikora.app.data.knowledge.KnowledgeSearchHistoryStore
import ru.dikora.app.data.knowledge.SharedPreferencesKnowledgeCatalogStorage
import ru.dikora.app.data.knowledge.SharedPreferencesKnowledgeCollectionStorage
import ru.dikora.app.data.knowledge.SharedPreferencesKnowledgePersonalStorage
import ru.dikora.app.data.weather.WeatherLoadResult
import ru.dikora.app.data.weather.SharedPreferencesWeatherStorage
import ru.dikora.app.data.safety.SafetyLoadResult
import ru.dikora.app.data.safety.SharedPreferencesSafetyStorage
import ru.dikora.app.data.community.CommunityLoadResult
import ru.dikora.app.data.community.SharedPreferencesCommunityStorage
import ru.dikora.app.data.ai.AiLoadResult
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ru.dikora.app.data.weather.WeatherSnapshot
import ru.dikora.app.data.weather.WeatherLocation
import ru.dikora.app.data.weather.WeatherObservation
import ru.dikora.app.data.weather.WeatherObservationKind
import ru.dikora.app.data.safety.SafetySnapshot
import ru.dikora.app.data.safety.SafetyPlan
import ru.dikora.app.data.safety.SafetyTripType
import ru.dikora.app.data.safety.SafetyPlanStatus
import ru.dikora.app.data.safety.SafetyContact
import ru.dikora.app.data.safety.SafetyChecklistGroup
import ru.dikora.app.data.safety.SafetyChecklistKind
import ru.dikora.app.data.safety.SafetyChecklistItem
import ru.dikora.app.data.community.CommunitySnapshot
import ru.dikora.app.data.community.CommunityProfile
import ru.dikora.app.data.community.CommunityDraft
import ru.dikora.app.data.community.CommunityPostType
import ru.dikora.app.data.community.CommunityPlaceDisclosure
import ru.dikora.app.data.community.CommunityVisibility
import ru.dikora.app.data.community.CommunityDraftStatus
import ru.dikora.app.data.ai.AiSnapshot
import ru.dikora.app.data.ai.AiConversation
import ru.dikora.app.data.ai.AiMessage
import ru.dikora.app.data.ai.AiMessageRole
import ru.dikora.app.data.knowledge.KnowledgePersonalRecord
import ru.dikora.app.data.PlaceVisitLink
import ru.dikora.app.data.PlaceCategory
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.gear.GearItem
import ru.dikora.app.data.gear.GearKit
import ru.dikora.app.data.gear.GearCategory
import ru.dikora.app.data.gear.GearDirection
import ru.dikora.app.data.gear.GearCondition
import ru.dikora.app.data.gear.GearSnapshot
import ru.dikora.app.data.planner.PlannerPlan
import ru.dikora.app.data.planner.PlannerTripType
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.data.planner.PlannerChecklistEntry
import ru.dikora.app.data.planner.PlannerChecklistKind
import ru.dikora.app.data.journal.OutingEntity
import ru.dikora.app.data.journal.JournalEventEntity
import ru.dikora.app.data.journal.JournalPhotoEntity
import ru.dikora.app.data.journal.OutingKind
import ru.dikora.app.data.journal.OutingStatus
import ru.dikora.app.data.journal.JournalEventType
import ru.dikora.app.data.journal.HuntOutcome
import ru.dikora.app.data.journal.InternalJournalPhotoStore
import ru.dikora.app.data.journal.JournalRepository
import ru.dikora.app.data.ai.SharedPreferencesAiStorage
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.map.OfflineMapState
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.Properties
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.DataFormatException
import java.util.zip.Inflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Format compatibility status. */
enum class BackupFormatCompatibility { SUPPORTED, UNSUPPORTED_VERSION, PARTIALLY_SUPPORTED }

/** Relationship graph verification outcome. */
enum class BackupRelationshipIntegrity { VALID, ISSUES_FOUND, NOT_VERIFIED }

/** Read-only restore readiness indicator. */
enum class BackupRestoreReadiness { READY_FOR_RESTORE, READY_FOR_FUTURE_IMPLEMENTATION, BLOCKED, UNSUPPORTED }

/** Strategy for applying restored records to local storage. */
enum class BackupRestoreMode(val label: String) {
    MERGE_ADD_NEW("Объединить (только новые записи по ID)"),
    FULL_REPLACE("Полное замещение (с автокопией текущих данных)")
}

enum class BackupRestoreExecutionStatus { SUCCESS, PARTIAL, FAILED }

/** Result of executing a local backup restore. */
data class BackupRestoreOutcome(
    val status: BackupRestoreExecutionStatus = BackupRestoreExecutionStatus.SUCCESS,
    val isSuccess: Boolean = status == BackupRestoreExecutionStatus.SUCCESS,
    val isPartial: Boolean = status == BackupRestoreExecutionStatus.PARTIAL,
    val mode: BackupRestoreMode,
    val preRestoreBackupPath: String?,
    val placesRestored: Int = 0,
    val gearItemsRestored: Int = 0,
    val gearKitsRestored: Int = 0,
    val plannerPlansRestored: Int = 0,
    val journalOutingsRestored: Int = 0,
    val journalEventsRestored: Int = 0,
    val photosRestored: Int = 0,
    val weatherLocationsRestored: Int = 0,
    val weatherObservationsRestored: Int = 0,
    val safetyPlansRestored: Int = 0,
    val safetyContactsRestored: Int = 0,
    val communityDraftsRestored: Int = 0,
    val aiConversationsRestored: Int = 0,
    val knowledgeRecordsRestored: Int = 0,
    val warnings: List<String> = emptyList(),
    val errorMessage: String? = null
)

/** Exception thrown when backup restore fails, providing rollback outcome details. */
class RestoreRollbackException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

/** Consistency indicator: whether the underlying source data remained unchanged during the snapshot capture. */
enum class BackupConsistencyStatus { CONSISTENT, CHANGED_DURING_EXPORT, BEST_EFFORT, UNKNOWN }

/** Integrity indicator: whether the generated or verified archive container matches declared checksums, sizes, and formats. */
enum class BackupIntegrityStatus { VALID, INVALID, NOT_VERIFIED }

/** 4-state verification status for individual archive security dimensions (Stage 35). */
enum class BackupVerificationStatus { VALID, INVALID, NOT_VERIFIED, PARTIAL }

/** Archive verification result. INVALID never mutates application storage. */
enum class BackupValidationStatus { VALID, VALID_WITH_WARNINGS, INVALID, UNSUPPORTED_VERSION }

data class BackupModuleSummary(
    val id: String,
    val recordCount: Int,
    val schemaVersion: Int = 1,
    val portableRecordCount: Int? = null,
    val exportStatus: PortableDataStatus? = null,
    val coverage: PortableDataStatus? = null,
    val consistency: BackupConsistencyStatus? = null
)

data class BackupValidationReport(
    val status: BackupValidationStatus,
    val backupId: String? = null,
    val createdAt: String? = null,
    val modules: List<BackupModuleSummary> = emptyList(),
    val entryCount: Int = 0,
    val totalBytes: Long = 0L,
    val photoCount: Int = 0,
    val warnings: List<String> = emptyList(),
    val errors: List<String> = emptyList(),
    val archiveCompleteness: PortableDataStatus? = null,
    val portableLimitations: List<String> = emptyList(),
    val portableRecordCount: Int? = null,
    val relationshipCount: Int? = null,
    val coverage: PortableDataStatus = archiveCompleteness ?: PortableDataStatus.PARTIAL,
    val consistency: BackupConsistencyStatus = BackupConsistencyStatus.BEST_EFFORT,
    val integrity: BackupIntegrityStatus = when (status) {
        BackupValidationStatus.VALID, BackupValidationStatus.VALID_WITH_WARNINGS -> BackupIntegrityStatus.VALID
        BackupValidationStatus.INVALID, BackupValidationStatus.UNSUPPORTED_VERSION -> BackupIntegrityStatus.INVALID
    },
    val formatCompatibility: BackupFormatCompatibility = when (status) {
        BackupValidationStatus.UNSUPPORTED_VERSION -> BackupFormatCompatibility.UNSUPPORTED_VERSION
        BackupValidationStatus.VALID -> BackupFormatCompatibility.SUPPORTED
        else -> BackupFormatCompatibility.PARTIALLY_SUPPORTED
    },
    val relationshipIntegrity: BackupRelationshipIntegrity = if (status == BackupValidationStatus.INVALID) BackupRelationshipIntegrity.ISSUES_FOUND else BackupRelationshipIntegrity.VALID,
    val restoreReadiness: BackupRestoreReadiness = if (status == BackupValidationStatus.INVALID) BackupRestoreReadiness.BLOCKED else if (status == BackupValidationStatus.UNSUPPORTED_VERSION) BackupRestoreReadiness.UNSUPPORTED else BackupRestoreReadiness.BLOCKED,
    val archiveStructure: BackupVerificationStatus = if (status == BackupValidationStatus.INVALID) BackupVerificationStatus.INVALID else BackupVerificationStatus.VALID,
    val crcIntegrity: BackupVerificationStatus = if (status == BackupValidationStatus.INVALID) BackupVerificationStatus.INVALID else BackupVerificationStatus.VALID,
    val sha256Integrity: BackupVerificationStatus = if (status == BackupValidationStatus.INVALID) BackupVerificationStatus.INVALID else BackupVerificationStatus.VALID,
    val mediaValidation: BackupVerificationStatus = if (status == BackupValidationStatus.INVALID) BackupVerificationStatus.INVALID else BackupVerificationStatus.VALID,
    val dataContract: BackupVerificationStatus = if (status == BackupValidationStatus.INVALID) BackupVerificationStatus.INVALID else BackupVerificationStatus.VALID,
    val relationshipValidation: BackupVerificationStatus = if (status == BackupValidationStatus.INVALID) BackupVerificationStatus.INVALID else BackupVerificationStatus.VALID,
    val resourceLimits: BackupVerificationStatus = if (status == BackupValidationStatus.INVALID) BackupVerificationStatus.INVALID else BackupVerificationStatus.VALID,
    val overallVerification: BackupVerificationStatus = if (status == BackupValidationStatus.INVALID) BackupVerificationStatus.INVALID else if (status == BackupValidationStatus.VALID) BackupVerificationStatus.VALID else BackupVerificationStatus.PARTIAL
)

data class BackupPreview(
    val createdAt: String,
    val modules: List<BackupModuleSummary>,
    val estimatedBytes: Long,
    val photoCount: Int,
    val offlineMapCount: Int,
    val warnings: List<String>,
    val exportStatus: PortableDataStatus = PortableDataStatus.PARTIAL,
    val portableRecordCount: Int = 0,
    val relationshipCount: Int = 0,
    val coverage: PortableDataStatus = exportStatus,
    val consistency: BackupConsistencyStatus = BackupConsistencyStatus.BEST_EFFORT,
    val integrity: BackupIntegrityStatus = BackupIntegrityStatus.NOT_VERIFIED
)

internal data class BackupSource(
    val path: String,
    val module: String,
    val expectedBytes: Long,
    val bytes: ByteArray? = null,
    val file: File? = null,
    val expectedMime: String? = null,
    val expectedSha256: String? = null,
    val ownerRecordId: String? = null,
    val mediaId: String? = null,
    val mediaKind: String? = null,
    val localReference: String? = null
) {
    fun open(): InputStream = bytes?.let(::ByteArrayInputStream) ?: requireNotNull(file).inputStream()
}

private data class BackupEntryDigest(
    val path: String,
    val module: String,
    val size: Long,
    val sha256: String,
    val mimeType: String? = null,
    val ownerRecordId: String? = null,
    val mediaId: String? = null,
    val mediaKind: String? = null
) {
    fun toJson() = JSONObject()
        .put("path", path)
        .put("module", module)
        .put("size", size)
        .put("sha256", sha256)
        .put("mimeType", mimeType ?: JSONObject.NULL)
        .put("ownerRecordId", ownerRecordId ?: JSONObject.NULL)
        .put("mediaId", mediaId ?: JSONObject.NULL)
        .put("mediaKind", mediaKind ?: JSONObject.NULL)
}

/** Immutable-at-capture list of JSON bytes and file references; media itself is streamed, never buffered. */
class BackupPlan internal constructor(
    internal val backupId: String,
    internal val createdAt: String,
    internal val sources: List<BackupSource>,
    internal val modules: List<BackupModuleSummary>,
    internal val warnings: List<String>,
    internal val exportStatus: PortableDataStatus = PortableDataStatus.PARTIAL,
    internal val portableRecordCount: Int = 0,
    internal val relationshipCount: Int = 0,
    internal val coverage: PortableDataStatus = exportStatus,
    internal val consistency: BackupConsistencyStatus = BackupConsistencyStatus.BEST_EFFORT,
    internal val integrity: BackupIntegrityStatus = BackupIntegrityStatus.NOT_VERIFIED,
    internal val sourceFingerprints: Map<String, String> = emptyMap(),
    internal val changedSources: List<String> = emptyList()
) {
    val preview: BackupPreview
        get() = BackupPreview(
            createdAt = createdAt,
            modules = modules,
            estimatedBytes = sources.sumOf { it.expectedBytes },
            photoCount = sources.count { it.mediaKind == "photo" },
            offlineMapCount = sources.count { it.mediaKind == "offline-map" },
            warnings = warnings,
            exportStatus = exportStatus,
            portableRecordCount = portableRecordCount,
            relationshipCount = relationshipCount,
            coverage = coverage,
            consistency = consistency,
            integrity = integrity
        )
}

/**
 * Local, read-only data collection and streaming archive writer/validator.
 * This does not apply a restore or merge: the current stores have no common generation/rollback layer.
 */
class BackupArchiveManager(private val context: Context) {
    suspend fun prepare(): BackupPlan = withContext(Dispatchers.IO) {
        globalOperationLock.withLock {
            prepareInternal()
        }
    }

    internal suspend fun prepareInternal(): BackupPlan = withContext(Dispatchers.IO) {
        val operationJob = currentCoroutineContext()[Job]
        val checkCancellation = { operationJob?.ensureActive(); Unit }
        checkCancellation()
        val sources = mutableListOf<BackupSource>()
        val counts = linkedMapOf<String, Int>()
        val warnings = mutableListOf(
            "Источники читаются последовательно: приложение пока не имеет общего lock для всех локальных writers.",
            "Полное восстановление и объединение отключены до появления проверяемого staging/rollback для Room, preferences и файлов.",
            "Неизменяемый встроенный каталог KNOWLEDGE исключён; локально сохранённые WEATHER forecasts экспортируются без обновления из сети.",
            "Для offline-карт проверяется размер и каталог SHA-256; Mapsforge-парсер архива верификатором не запускается.",
            "Отдельные ID-ссылки между модулями сохраняются, но текущие хранилища не обеспечивают FK для всех таких связей.",
            "Архив не зашифрован и может содержать личные записи, фото и координаты. Храни его в защищённом месте. API-ключ и согласие на облачный AI не экспортируются."
        )
        validateReadableStores()
        if (prefs("dikora_knowledge_catalog").all["catalog_v1"] != null) {
            warnings += "Локальный KNOWLEDGE catalog snapshot включён; связанные bundled imageAssetPath остаются внешними asset references."
        }

        fun addJson(path: String, module: String, json: JSONObject, count: Int) {
            val bytes = json.toString().toByteArray(Charsets.UTF_8)
            require(bytes.size <= MAX_JSON_BYTES) { "JSON $path превышает лимит архива." }
            sources += BackupSource(path, module, bytes.size.toLong(), bytes = bytes)
            counts[module] = count
        }

        val local = prefs("dikora_local")
        val journalPrefs = takePrefs(local, exact = setOf("journal_entries"))
        val legacyTripsRaw = (local.all["journal_entries"] as? String)
        if (legacyTripsRaw != null) JSONArray(legacyTripsRaw)
        val journalGearPrefs = prefs("dikora_journal_gear")
        val journalFavorites = prefs("dikora_journal_preferences")
        rawObject(journalGearPrefs.all["outing_gear_v1"])?.let { root ->
            if (root.optInt("version", -1) != 1 || root.optJSONArray("outings") == null) throw JSONException("JOURNAL gear sidecar has an unsupported schema.")
        }
        rawArray(journalFavorites.all["favorite_outing_ids_v1"])
        val journal = JSONObject().put("schemaVersion", 1)
            .put("legacyStores", journalPrefs)
            .put("sidecars", JSONObject()
                .put("dikora_journal_gear", takePrefs(journalGearPrefs, exact = setOf("outing_gear_v1")))
                .put("dikora_journal_preferences", takePrefs(journalFavorites, exact = setOf("favorite_outing_ids_v1"))))
        // Never call JournalDatabase.get() for a missing DB: its onCreate callback imports live legacy preferences.
        val journalSnapshot = if (context.getDatabasePath("dikora_journal.db").isFile) {
            val db = JournalDatabase.get(context)
            val dao = db.journalDao()
            db.withTransaction {
                Triple(dao.getAllOutingsForBackup(), dao.getAllEventsForBackup(), dao.getAllPhotosForBackup())
            }
        } else {
            Triple(emptyList(), emptyList(), emptyList())
        }
        val outings = journalSnapshot.first
        val events = journalSnapshot.second
        val photos = journalSnapshot.third
        val liveOutingIds = outings.mapTo(mutableSetOf()) { it.id }
        val eventsById = events.associateBy { it.id }
        require(events.all { it.outingId in liveOutingIds }) { "JOURNAL event refers to a missing outing." }
        require(photos.all { photo ->
            photo.outingId in liveOutingIds && (photo.eventId == null || eventsById[photo.eventId]?.outingId == photo.outingId)
        }) { "JOURNAL photo has a missing or mismatched outing/event owner." }
        journal.put("outings", JSONArray().apply { outings.forEach { outing ->
            put(JSONObject().put("id", outing.id).put("kind", outing.kind.name).put("title", outing.title)
                .put("startedAt", outing.startedAt).put("place", outing.place ?: JSONObject.NULL)
                .put("note", outing.note ?: JSONObject.NULL).put("status", outing.status.name)
                .put("pausedAt", outing.pausedAt ?: JSONObject.NULL).put("completedAt", outing.completedAt ?: JSONObject.NULL)
                .put("finalComment", outing.finalComment ?: JSONObject.NULL).put("updatedAt", outing.updatedAt).put("openSlot", outing.openSlot ?: JSONObject.NULL))
        } })
        journal.put("events", JSONArray().apply { events.forEach { event ->
            put(JSONObject().put("id", event.id).put("outingId", event.outingId).put("type", event.type.name)
                .put("title", event.title).put("occurredAt", event.occurredAt).put("comment", event.comment ?: JSONObject.NULL)
                .put("fishSpecies", event.fishSpecies ?: JSONObject.NULL).put("fishCount", event.fishCount ?: JSONObject.NULL)
                .put("fishWeight", event.fishWeight ?: JSONObject.NULL).put("fishLength", event.fishLength ?: JSONObject.NULL)
                .put("lure", event.lure ?: JSONObject.NULL).put("tackle", event.tackle ?: JSONObject.NULL)
                .put("animalSpecies", event.animalSpecies ?: JSONObject.NULL).put("huntOutcome", event.huntOutcome?.name ?: JSONObject.NULL)
                .put("placeName", event.placeName ?: JSONObject.NULL))
        } })
        journal.put("photos", JSONArray())
        photos.forEach { photo ->
            require(photo.outingId in liveOutingIds) { "Фото JOURNAL ссылается на отсутствующий выезд ${photo.outingId}." }
            val file = safeChild(File(context.filesDir, "journal_photos"), photo.localFileName)
            addPhoto(sources, "JOURNAL", photo.id, photo.outingId, photo.localFileName, file, photo.mimeType)
            journal.getJSONArray("photos").put(JSONObject().put("id", photo.id).put("outingId", photo.outingId)
                .put("eventId", photo.eventId ?: JSONObject.NULL).put("archivePath", sources.last().path)
                .put("mimeType", sources.last().expectedMime ?: photo.mimeType).put("addedAt", photo.addedAt))
        }
        warnAboutUnreferencedMedia(warnings, "JOURNAL", File(context.filesDir, "journal_photos"), photos.mapTo(mutableSetOf()) { it.localFileName })
        val journalGearCount = rawObject(journalGearPrefs.all["outing_gear_v1"])?.optJSONArray("outings")?.length() ?: 0
        val journalFavoriteCount = rawArray(journalFavorites.all["favorite_outing_ids_v1"])?.length() ?: 0
        addJson("data/journal.json", "JOURNAL", journal,
            outings.size + events.size + photos.size + journalGearCount + journalFavoriteCount + (legacyTripsRaw?.let(::JSONArray)?.length() ?: 0))

        val mapPlaces = takePrefs(local, exact = setOf("saved_places"))
        val mapViewport = takePrefs(prefs("dikora_map_viewport_v1"), prefixes = setOf("viewport."))
        val mapData = JSONObject().put("schemaVersion", 1).put("stores", JSONObject()
            .put("dikora_local", mapPlaces).put("dikora_map_viewport_v1", mapViewport))
        val placeIds = linkedSetOf<String>()
        val placePhotoNames = linkedSetOf<String>()
        val placeRaw = rawString(local.all["saved_places"])
        if (placeRaw != null) {
            val array = JSONArray(placeRaw)
            for (i in 0 until array.length()) {
                val place = array.optJSONObject(i) ?: throw JSONException("MAP place #${i + 1} is not an object.")
                val id = requiredString(place, "id")
                require(placeIds.add(id)) { "MAP contains duplicate stable ID $id." }
                val names = place.optJSONArray("photoFileNames") ?: JSONArray()
                for (n in 0 until names.length()) {
                    val name = names.optString(n).takeIf(String::isNotBlank) ?: throw JSONException("MAP photo filename is invalid.")
                    placePhotoNames += name
                    val file = safeChild(File(context.filesDir, "places/photos"), name)
                    addPhoto(sources, "MAP", "${id}#photo-$n", id, name, file, null)
                }
            }
        }
        warnAboutUnreferencedMedia(warnings, "MAP", File(context.filesDir, "places/photos"), placePhotoNames)
        val offlineMaps = addOfflineMaps(sources, context.filesDir, checkCancellation)
        mapData.put("offlineMaps", JSONArray().apply { offlineMaps.forEach { put(it) } })
        val routeSnapshot = ru.dikora.app.data.map.RouteStore(context).exportSnapshot().getOrElse {
            throw IllegalStateException("ROUTE STUDIO store is unreadable.", it)
        }
        mapData.put("routeStudioSnapshot", routeSnapshot)
        if (routeSnapshot.getJSONObject("library").getJSONArray("routes").length() > 0 ||
            routeSnapshot.getJSONObject("planLinks").length() > 0) {
            warnings.add("ROUTE STUDIO: маршруты и связи включены в архив как дополнительный снимок; автоматическое восстановление пока не поддерживается.")
        }
        addJson("data/map.json", "MAP", mapData, placeIds.size + offlineMaps.size)

        val gearPrefs = prefs("dikora_gear")
        val maintenancePrefs = prefs("dikora_gear_maintenance")
        val gear = JSONObject().put("schemaVersion", 1).put("stores", JSONObject()
            .put("dikora_gear", takePrefs(gearPrefs, exact = setOf("snapshot_v1", "favorite_item_ids_v1")))
            .put("dikora_gear_maintenance", takePrefs(maintenancePrefs, exact = setOf("events_v1"))))
        val gearSnapshot = rawObject(gearPrefs.all["snapshot_v1"])
        val gearItems = gearSnapshot?.optJSONArray("items") ?: JSONArray()
        val gearItemIds = linkedSetOf<String>()
        val gearPhotoNames = linkedSetOf<String>()
        for (i in 0 until gearItems.length()) {
            val item = gearItems.optJSONObject(i) ?: throw JSONException("GEAR item #${i + 1} is invalid.")
            val id = requiredString(item, "id")
            require(gearItemIds.add(id)) { "GEAR contains duplicate item ID $id." }
            val name = item.optString("photoFileName").takeIf(String::isNotBlank) ?: continue
            gearPhotoNames += name
            addPhoto(sources, "GEAR", id, id, name, safeChild(File(context.filesDir, "gear_photos"), name), null)
        }
        val kits = gearSnapshot?.optJSONArray("kits") ?: JSONArray()
        val maintenance = rawArray(maintenancePrefs.all["events_v1"])
        warnAboutUnreferencedMedia(warnings, "GEAR", File(context.filesDir, "gear_photos"), gearPhotoNames)
        val gearFavoritesCount = rawArray(gearPrefs.all["favorite_item_ids_v1"])?.length() ?: 0
        addJson("data/gear.json", "GEAR", gear, gearItemIds.size + kits.length() + (maintenance?.length() ?: 0) + gearFavoritesCount)

        val planner = JSONObject().put("schemaVersion", 1).put("stores", JSONObject()
            .put("dikora_planner", takePrefs(prefs("dikora_planner"), exact = setOf("plans_v1")))
            .put("dikora_planner_favorites", takePrefs(prefs("dikora_planner_favorites"), exact = setOf("favorite_plan_ids_v1")))
            .put("dikora_planner_gear_prep", takePrefs(prefs("dikora_planner_gear_prep"), exact = setOf("item_states_v1")))
            .put("dikora_planner_trip_links", takePrefs(prefs("dikora_planner_trip_links"), exact = setOf("trip_links_v1"))))
        val plannerPrefs = prefs("dikora_planner")
        val planRows = rawArray(plannerPrefs.all["plans_v1"])
        val plannerChecklistCount = planRows?.let { rows -> (0 until rows.length()).sumOf { rows.optJSONObject(it)?.optJSONArray("checklist")?.length() ?: 0 } } ?: 0
        val plannerFavoritesCount = rawArray(prefs("dikora_planner_favorites").all["favorite_plan_ids_v1"])?.length() ?: 0
        val plannerPreparationCount = rawArray(prefs("dikora_planner_gear_prep").all["item_states_v1"])?.length() ?: 0
        addJson("data/planner.json", "PLANNER", planner,
            (planRows?.length() ?: 0) + plannerChecklistCount + plannerFavoritesCount + plannerPreparationCount)

        val knowledgePersonal = prefs("dikora_knowledge_personal")
        val knowledgePreferences = prefs("dikora_knowledge_preferences")
        val knowledge = JSONObject().put("schemaVersion", 1).put("stores", JSONObject()
            .put("dikora_knowledge_personal", takePrefs(knowledgePersonal, exact = setOf("personal_v1")))
            .put("dikora_knowledge_collections", takePrefs(prefs("dikora_knowledge_collections"), exact = setOf("collections_v1")))
            .put("dikora_knowledge_search", takePrefs(prefs("dikora_knowledge_search"), exact = setOf("queries_v1")))
            .put("dikora_knowledge_catalog", takePrefs(prefs("dikora_knowledge_catalog"), exact = setOf("catalog_v1")))
            .put("dikora_knowledge_preferences", takePrefs(knowledgePreferences, exact = setOf("reader_text_scale_percent"))))
        val personalCount = rawArray(knowledgePersonal.all["personal_v1"])?.length() ?: 0
        val collectionsCount = rawObject(prefs("dikora_knowledge_collections").all["collections_v1"])?.optJSONArray("collections")?.length() ?: 0
        val searchCount = rawArray(prefs("dikora_knowledge_search").all["queries_v1"])?.length() ?: 0
        val catalogRoot = rawObject(prefs("dikora_knowledge_catalog").all["catalog_v1"])
        val catalogCount = (catalogRoot?.optJSONArray("articles")?.length() ?: 0) + if (catalogRoot == null) 0 else 1
        val readerPreferenceCount = if (knowledgePreferences.all.containsKey("reader_text_scale_percent")) 1 else 0
        addJson("data/knowledge.json", "KNOWLEDGE", knowledge, personalCount + collectionsCount + searchCount + catalogCount + readerPreferenceCount)

        val weatherPrefs = prefs("dikora_weather")
        val weatherRoot = rawObject(weatherPrefs.all["weather_v1"])
        val weatherUserData = JSONObject().put("schemaVersion", weatherRoot?.optInt("schemaVersion", 1) ?: 1)
            .put("locations", weatherRoot?.optJSONArray("locations") ?: JSONArray())
            .put("observations", weatherRoot?.optJSONArray("observations") ?: JSONArray())
            .put("forecasts", weatherRoot?.optJSONArray("forecasts") ?: JSONArray())
        val weatherData = JSONObject().put("schemaVersion", 1).put("stores", JSONObject().put("dikora_weather", JSONObject()
            .put("weather_v1", typedValue(weatherUserData.toString()))))
        val observations = weatherRoot?.optJSONArray("observations") ?: JSONArray()
        val weatherPhotoNames = linkedSetOf<String>()
        for (i in 0 until observations.length()) {
            val row = observations.optJSONObject(i) ?: throw JSONException("WEATHER observation #${i + 1} is invalid.")
            val name = row.optString("photoFileName").takeIf(String::isNotBlank) ?: continue
            val id = requiredString(row, "id")
            weatherPhotoNames += name
            addPhoto(sources, "WEATHER", id, id, name, safeChild(File(context.filesDir, "weather/photos"), name), null)
        }
        warnAboutUnreferencedMedia(warnings, "WEATHER", File(context.filesDir, "weather/photos"), weatherPhotoNames)
        val locations = weatherRoot?.optJSONArray("locations")?.length() ?: 0
        val forecastCount = weatherRoot?.optJSONArray("forecasts")?.length() ?: 0
        addJson("data/weather.json", "WEATHER", weatherData, locations + observations.length() + forecastCount)

        val safetyPrefs = prefs("dikora_safety")
        val safety = JSONObject().put("schemaVersion", 1).put("stores", JSONObject()
            .put("dikora_safety", takePrefs(safetyPrefs, exact = setOf("safety_v1"))))
        val safetyRoot = rawObject(safetyPrefs.all["safety_v1"])
        val checklistRows = safetyRoot?.optJSONArray("checklists") ?: JSONArray()
        val checklistItemsCount = (0 until checklistRows.length()).sumOf { checklistRows.optJSONObject(it)?.optJSONArray("items")?.length() ?: 0 }
        val safetyCount = (safetyRoot?.optJSONArray("plans")?.length() ?: 0) +
            (safetyRoot?.optJSONArray("contacts")?.length() ?: 0) + checklistRows.length() + checklistItemsCount
        addJson("data/safety.json", "SAFETY", safety, safetyCount)

        val communityPrefs = prefs("dikora_community")
        val community = JSONObject().put("schemaVersion", 1).put("stores", JSONObject()
            .put("dikora_community", takePrefs(communityPrefs, exact = setOf("community_v1"))))
        val communityRoot = rawObject(communityPrefs.all["community_v1"])
        val profile = communityRoot?.optJSONObject("profile")
        val communityPhotoNames = linkedSetOf<String>()
        profile?.let { profileRow ->
            profileRow.optString("avatarFileName").takeIf(String::isNotBlank)?.let { name ->
                communityPhotoNames += name
                val id = profileRow.optString("id").ifBlank { "local-community-profile" }
                addPhoto(sources, "COMMUNITY", "$id#avatar", id, name, safeChild(File(context.filesDir, "community_media"), name), null)
            }
        }
        val drafts = communityRoot?.optJSONArray("drafts") ?: JSONArray()
        for (i in 0 until drafts.length()) {
            val draft = drafts.optJSONObject(i) ?: throw JSONException("COMMUNITY draft #${i + 1} is invalid.")
            val id = requiredString(draft, "id")
            val names = draft.optJSONArray("photoFileNames") ?: JSONArray()
            for (n in 0 until names.length()) {
                val name = names.optString(n).takeIf(String::isNotBlank) ?: throw JSONException("COMMUNITY photo filename is invalid.")
                communityPhotoNames += name
                addPhoto(sources, "COMMUNITY", "$id#photo-$n", id, name, safeChild(File(context.filesDir, "community_media"), name), null)
            }
        }
        warnAboutUnreferencedMedia(warnings, "COMMUNITY", File(context.filesDir, "community_media"), communityPhotoNames)
        addJson("data/community.json", "COMMUNITY", community,
            drafts.length() + (if (profile == null) 0 else 1) + (if (communityRoot?.optJSONObject("settings") != null) 1 else 0))

        val aiPrefs = prefs("dikora_ai")
        // Never copy the raw AI preference value into a portable archive.
        // A Keystore-encrypted credential is device-bound; a legacy one may be reversible.
        val aiRoot = rawObject(aiPrefs.all["ai_snapshot_v1"])
        val portableAiPrefs = JSONObject()
        if (aiRoot != null) {
            val settings = requireNotNull(aiRoot.optJSONObject("preferences")) { "Настройки AI повреждены." }
            settings.remove("userCloudApiKey")
            settings.put("isCloudConsentGranted", false)
            portableAiPrefs.put("ai_snapshot_v1", typedValue(aiRoot.toString()))
        }
        val ai = JSONObject().put("schemaVersion", 1).put("stores", JSONObject()
            .put("dikora_ai", portableAiPrefs))
        val conversations = aiRoot?.optJSONArray("conversations") ?: JSONArray()
        var messageCount = 0
        for (i in 0 until conversations.length()) messageCount += conversations.optJSONObject(i)?.optJSONArray("messages")?.length() ?: 0
        addJson("data/intelligence.json", "INTELLIGENCE", ai,
            conversations.length() + messageCount + if (aiRoot?.optJSONObject("preferences") == null) 0 else 1)

        val visitLinks = placeVisitJson()
        val tripLinkPrefs = takePrefs(prefs("dikora_planner_trip_links"), exact = setOf("trip_links_v1"))
        val tripLinkRows = tripLinkPrefs.optJSONObject("trip_links_v1")?.optString("value")
            ?.takeIf { it.isNotBlank() && it != "null" }?.let { rawObject(it)?.optJSONArray("links") } ?: JSONArray()
        val relationship = JSONObject().put("schemaVersion", 1)
            .put("placeVisitLinks", visitLinks)
            .put("plannerTripLinks", tripLinkPrefs)
        addJson("data/relationships.json", "RELATIONSHIPS", relationship, visitLinks.length() + tripLinkRows.length())

        val settings = JSONObject().put("schemaVersion", 1).put("stores", JSONObject()
            .put("dikora_local", takePrefs(local, exact = setOf("dark_theme", "welcome_complete"))))
        addJson("data/settings.json", "SETTINGS", settings, settings.optJSONObject("stores")?.optJSONObject("dikora_local")?.length() ?: 0)

        val previewPayloads = sources.filter { it.path.startsWith("data/") && it.bytes != null }
            .associate { source -> source.module to JSONObject(requireNotNull(source.bytes).toString(Charsets.UTF_8)) }
        val portablePreview = PortableDataContractBuilder.build(previewPayloads, emptyList(), previewPayloads["RELATIONSHIPS"])
        val portableStatuses = portablePreview.modules.associateBy { it.module }
        val summaries = counts.map { (id, count) ->
            val portable = portableStatuses[id]
            BackupModuleSummary(id, count, portableRecordCount = portable?.recordCount ?: 0,
                exportStatus = portable?.status ?: PortableDataStatus.PARTIAL)
        }
        BackupPlan(UUID.randomUUID().toString(), java.time.Instant.now().toString(), sources.toList(), summaries, warnings.toList(),
            exportStatus = portablePreview.status, portableRecordCount = portablePreview.records.size, relationshipCount = portablePreview.relationships.size)
    }

    fun write(output: OutputStream, plan: BackupPlan, checkCancellation: () -> Unit = {}) {
        require(plan.sources.isNotEmpty()) { "Backup содержит пустой список файлов." }
        require(plan.sources.size + 2 <= MAX_ENTRIES) { "Backup contains too many entries." }
        require(plan.sources.map { it.path }.distinct().size == plan.sources.size) { "Backup source contains duplicate archive paths." }
        val digests = mutableListOf<BackupEntryDigest>()
        var totalWritten = 0L
        var totalJsonWritten = 0L
        val buffer = ByteArray(COPY_BUFFER_SIZE)
        ZipOutputStream(output, Charsets.UTF_8).use { zip ->
            plan.sources.forEach { source ->
                checkCancellation()
                require(isSafeArchivePath(source.path) && source.path != "manifest.json") { "Unsafe backup entry path." }
                zip.putNextEntry(ZipEntry(source.path))
                val digest = MessageDigest.getInstance("SHA-256")
                var copied = 0L
                val prefix = ByteArrayOutputStream(16)
                source.open().buffered().use { input ->
                    while (true) {
                        checkCancellation()
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (count == 0) throw IOException("Чтение источника архива остановилось: ${source.path}")
                        copied += count
                        totalWritten += count
                        if (source.path.startsWith("data/") && source.path.endsWith(".json")) totalJsonWritten += count
                        if (copied > MAX_ENTRY_BYTES || copied > source.expectedBytes || totalWritten > MAX_TOTAL_BYTES ||
                            totalJsonWritten > MAX_TOTAL_JSON_BYTES || (source.path.startsWith("data/") && copied > MAX_JSON_BYTES)) {
                            throw IOException("Backup source size changed or exceeds archive limits: ${source.path}")
                        }
                        digest.update(buffer, 0, count)
                        if (prefix.size() < 16) prefix.write(buffer, 0, minOf(count, 16 - prefix.size()))
                        zip.write(buffer, 0, count)
                    }
                }
                require(copied == source.expectedBytes) { "Backup source changed during export: ${source.path}" }
                val mime = if (source.mediaKind == "photo") {
                    val actual = detectImageMime(prefix.toByteArray()) ?: throw IOException("Unsupported or invalid image content: ${source.path}")
                    require(source.expectedMime == null || mimeCompatible(source.expectedMime, actual)) { "Image MIME does not match file content: ${source.path}" }
                    actual
                } else source.expectedMime
                val contentHash = digest.digest().toHex()
                require(source.expectedSha256 == null || source.expectedSha256.equals(contentHash, ignoreCase = true)) {
                    "Source checksum changed during export: ${source.path}"
                }
                zip.closeEntry()
                digests += BackupEntryDigest(source.path, source.module, copied, contentHash, mime, source.ownerRecordId, source.mediaId, source.mediaKind)
            }
            checkCancellation()
            val payloads = plan.sources.filter { it.path.startsWith("data/") && it.bytes != null }.associate { source ->
                source.module to JSONObject(requireNotNull(source.bytes).toString(Charsets.UTF_8))
            }
            val mediaByPath = plan.sources.associateBy { it.path }
            val mediaInputs = digests.mapNotNull { digest ->
                val source = mediaByPath[digest.path] ?: return@mapNotNull null
                if (source.mediaKind !in setOf("photo", "offline-map")) return@mapNotNull null
                val ownerId = source.ownerRecordId ?: return@mapNotNull null
                PortableMediaInput(
                    module = source.module, archivePath = digest.path, ownerRecordId = ownerId,
                    localReference = source.localReference, sourceMediaId = source.mediaId,
                    mimeType = digest.mimeType ?: MAP_MIME, byteSize = digest.size, sha256 = digest.sha256, verified = true
                )
            }
            val portable = PortableDataContractBuilder.build(payloads, mediaInputs, payloads["RELATIONSHIPS"])
            val portableBytes = PortableDataContractBuilder.toJson(portable).toString().toByteArray(Charsets.UTF_8)
            require(portableBytes.size <= MAX_JSON_BYTES && totalJsonWritten + portableBytes.size <= MAX_TOTAL_JSON_BYTES) { "Portable data contract exceeds JSON size limit." }
            require(totalWritten + portableBytes.size <= MAX_TOTAL_BYTES) { "Backup exceeds total uncompressed size limit." }
            totalWritten += portableBytes.size
            totalJsonWritten += portableBytes.size
            val portableDigest = MessageDigest.getInstance("SHA-256").digest(portableBytes).toHex()
            zip.putNextEntry(ZipEntry(PORTABLE_CONTRACT_PATH))
            zip.write(portableBytes)
            zip.closeEntry()
            digests += BackupEntryDigest(PORTABLE_CONTRACT_PATH, "CONTRACT", portableBytes.size.toLong(), portableDigest)
            val manifest = manifestJson(plan, digests, portable).toString().toByteArray(Charsets.UTF_8)
            require(manifest.size <= MAX_MANIFEST_BYTES && totalWritten + manifest.size <= MAX_TOTAL_BYTES) { "Backup manifest exceeds archive size limits." }
            zip.putNextEntry(ZipEntry("manifest.json"))
            zip.write(manifest)
            zip.closeEntry()
        }
    }

    suspend fun writeTo(uri: Uri, plan: BackupPlan) = withContext(Dispatchers.IO) {
        globalOperationLock.withLock {
            val operationJob = currentCoroutineContext()[Job]
            val output = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("Не удалось открыть выбранное SAF-хранилище для записи.")
            write(output, plan) { operationJob?.ensureActive(); Unit }
            operationJob?.ensureActive()
            // A successful stream close alone is not proof that the provider retained the archive.
            val input = context.contentResolver.openInputStream(uri)
                ?: throw IOException("Провайдер не предоставил архив для контрольного чтения.")
            val report = input.use { validate(it) { operationJob?.ensureActive(); Unit } }
            requireVerifiedBackupReadback(plan.backupId, report)
        }
    }

    suspend fun validate(uri: Uri): BackupValidationReport = withContext(Dispatchers.IO) {
        val operationJob = currentCoroutineContext()[Job]
        val input = context.contentResolver.openInputStream(uri)
            ?: return@withContext invalid("Выбранный архив больше недоступен через SAF.")
        input.use { validate(it) { operationJob?.ensureActive(); Unit } }
    }

    fun assessRestoreSafety(report: BackupValidationReport): PortableRestorePlan {
        val evidence = EvaluatedRestoreSafetyEvidence(
            dataContractValid = report.dataContract == BackupVerificationStatus.VALID,
            archiveComplete = report.archiveCompleteness == PortableDataStatus.COMPLETE && report.coverage == PortableDataStatus.COMPLETE,
            mediaValid = report.mediaValidation == BackupVerificationStatus.VALID,
            relationshipsValid = report.relationshipValidation == BackupVerificationStatus.VALID,
            relationshipIntegrityValid = report.relationshipIntegrity == BackupRelationshipIntegrity.VALID,
            consistencyConsistent = report.consistency == BackupConsistencyStatus.CONSISTENT,
            stagingCoordinator = null, // Staging isolation across 11 modules is not implemented
            rollbackCoordinator = null, // Cross-engine rollback across Room and 10 SharedPreferences is unproven
            exclusiveOperationCoordinator = null // App-wide writer barrier across all background operations is not implemented
        )
        return PortableRestoreGate.assess(evidence)
    }

    suspend fun restore(uri: Uri, mode: BackupRestoreMode): Result<BackupRestoreOutcome> = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openInputStream(uri)
            ?: return@withContext Result.failure(IOException("Не удалось открыть файл архива через SAF."))
        stream.use { restore(it, mode) }
    }

    suspend fun restore(input: InputStream, mode: BackupRestoreMode): Result<BackupRestoreOutcome> = withContext(Dispatchers.IO) {
        globalOperationLock.withLock {
            val operationJob = currentCoroutineContext()[Job]
            val stagingDir = File(context.cacheDir, "restore_staging").apply { mkdirs() }
            val stagingFile = File(stagingDir, "restore_staging_${UUID.randomUUID()}.dikora")
            try {
                try {
                    spoolBoundedStream(input, stagingFile, maxBytes = MAX_ARCHIVE_STREAM_BYTES) {
                        operationJob?.ensureActive()
                    }
                } catch (c: CancellationException) {
                    throw c
                } catch (e: Exception) {
                    return@withContext Result.failure(IOException("Не удалось прочитать архив: ${e.message}", e))
                }

                val report: BackupValidationReport = try {
                    FileInputStream(stagingFile).use { validate(it) { operationJob?.ensureActive() } }
                } catch (c: CancellationException) {
                    throw c
                } catch (e: Exception) {
                    return@withContext Result.failure(IllegalStateException("Сбой проверки архива: ${e.message}", e))
                }

                if (report.status == BackupValidationStatus.INVALID || report.status == BackupValidationStatus.UNSUPPORTED_VERSION) {
                    val err = report.errors.firstOrNull() ?: "Архив повреждён или имеет неподдерживаемую версию."
                    return@withContext Result.failure(IllegalStateException("Восстановление заблокировано: $err"))
                }

                val gatePlan = assessRestoreSafety(report)
                if (gatePlan.status != PortableDataStatus.COMPLETE) {
                    val reasons = gatePlan.reasons.joinToString("; ")
                    return@withContext Result.failure(
                        IllegalStateException("Восстановление временно заблокировано шлюзом безопасности: $reasons. Восстановление заблокировано для защиты данных пользователей до реализации доказуемой транзакционности.")
                    )
                }

                // Under Option 2, restoration is fail-closed blocked at domain/data layer
                return@withContext Result.failure(
                    IllegalStateException("Восстановление временно заблокировано: доказуемая транзакционность и изолированный откат для гетерогенных хранилищ (Room + SharedPreferences) не подтверждены. Все хранилища сохранены без изменений.")
                )
            } finally {
                stagingFile.delete()
            }
        }
    }

    internal fun extractArchiveEntries(
        input: InputStream,
        checkCancellation: () -> Unit = {}
    ): Pair<Map<String, String>, List<Pair<String, ByteArray>>> {
        val jsonEntries = mutableMapOf<String, String>()
        val mediaFiles = mutableListOf<Pair<String, ByteArray>>()
        val seen = hashSetOf<String>()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var totalBytes = 0L
        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                checkCancellation()
                val entry = zip.nextEntry ?: break
                val name = entry.name
                if (!isSafeArchivePath(name) || !seen.add(name) || seen.size > MAX_ENTRIES) {
                    throw IOException("Некорректная или повторяющаяся запись страховочного архива.")
                }
                val isJson = name.startsWith("data/") && name.endsWith(".json")
                val isMedia = name.startsWith("media/") && !entry.isDirectory
                val entryLimit = when {
                    name == "manifest.json" -> MAX_MANIFEST_BYTES
                    isJson -> MAX_JSON_BYTES
                    else -> MAX_ROLLBACK_MEMORY_BYTES
                }
                val output = if (isJson || isMedia) ByteArrayOutputStream() else null
                var entryBytes = 0L
                while (true) {
                    checkCancellation()
                    val count = zip.read(buffer)
                    if (count < 0) break
                    if (count == 0) throw IOException("Чтение страховочного архива остановилось.")
                    entryBytes += count
                    totalBytes += count
                    if (entryBytes > entryLimit || totalBytes > MAX_ROLLBACK_MEMORY_BYTES) {
                        throw IOException("Размер страховочного архива превышает лимит восстановления в памяти.")
                    }
                    output?.write(buffer, 0, count)
                }
                if (isJson) {
                    val decoder = Charsets.UTF_8.newDecoder()
                        .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                        .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                    jsonEntries[name] = decoder.decode(java.nio.ByteBuffer.wrap(checkNotNull(output).toByteArray())).toString()
                }
                if (isMedia) mediaFiles.add(name to checkNotNull(output).toByteArray())
                zip.closeEntry()
            }
        }
        return jsonEntries to mediaFiles
    }

    internal fun extractArchiveEntries(archiveBytes: ByteArray): Pair<Map<String, String>, List<Pair<String, ByteArray>>> =
        extractArchiveEntries(ByteArrayInputStream(archiveBytes))

    internal fun isRollbackSnapshotVerified(report: BackupValidationReport): Boolean =
        report.status in setOf(BackupValidationStatus.VALID, BackupValidationStatus.VALID_WITH_WARNINGS) &&
            report.formatCompatibility == BackupFormatCompatibility.SUPPORTED &&
            report.coverage == PortableDataStatus.COMPLETE &&
            report.archiveCompleteness == PortableDataStatus.COMPLETE &&
            report.archiveStructure == BackupVerificationStatus.VALID &&
            report.crcIntegrity == BackupVerificationStatus.VALID &&
            report.sha256Integrity == BackupVerificationStatus.VALID &&
            report.mediaValidation == BackupVerificationStatus.VALID &&
            report.dataContract == BackupVerificationStatus.VALID &&
            report.relationshipValidation == BackupVerificationStatus.VALID &&
            report.relationshipIntegrity == BackupRelationshipIntegrity.VALID &&
            report.resourceLimits == BackupVerificationStatus.VALID &&
            report.consistency in setOf(BackupConsistencyStatus.CONSISTENT, BackupConsistencyStatus.BEST_EFFORT)

    internal suspend fun applySafetyRollback(safetyFile: File) {
        if (!safetyFile.exists()) throw FileNotFoundException("Файл страховочной копии не найден: ${safetyFile.absolutePath}")
        val operationJob = currentCoroutineContext()[Job]
        val (jsonEntries, mediaFiles) = withContext(Dispatchers.IO) {
            // Validate and extract from the same bounded snapshot before any live writes.
            val snapshot = File.createTempFile("rollback-", ".dikora", context.cacheDir)
            try {
                FileInputStream(safetyFile).use { input ->
                    spoolBoundedStream(input, snapshot, maxBytes = MAX_ARCHIVE_STREAM_BYTES) {
                        operationJob?.ensureActive()
                    }
                }
                val report = FileInputStream(snapshot).use { input ->
                    validate(input) { operationJob?.ensureActive(); Unit }
                }
                // Internal rollback accepts a structurally complete best-effort snapshot.
                // This does not establish cross-store consistency or unlock public restore.
                if (!isRollbackSnapshotVerified(report)) {
                    throw IOException("Страховочный архив не прошёл полную проверку; откат не начат.")
                }
                FileInputStream(snapshot).use { extractArchiveEntries(it) { operationJob?.ensureActive() } }
            } finally {
                snapshot.delete()
            }
        }
        val outcome = applyPayload(jsonEntries, mediaFiles, BackupRestoreMode.FULL_REPLACE, safetyFile.absolutePath)
        if (outcome.status != BackupRestoreExecutionStatus.SUCCESS) {
            throw IOException("Откат завершился неудачей: ${outcome.errorMessage ?: outcome.warnings.joinToString("; ")}")
        }
    }

    internal suspend fun applyPayload(
        jsonEntries: Map<String, String>,
        mediaFiles: List<Pair<String, ByteArray>>,
        mode: BackupRestoreMode,
        safetyBackupPath: String?
    ): BackupRestoreOutcome {
        var placesCount = 0
        var gearItemsCount = 0
        var gearKitsCount = 0
        var plansCount = 0
        var outingsCount = 0
        var eventsCount = 0
        var photosCount = 0
        var weatherLocationsCount = 0
        var weatherObservationsCount = 0
        var safetyPlansCount = 0
        var safetyContactsCount = 0
        var communityDraftsCount = 0
        var aiConversationsCount = 0
        var knowledgeRecordsCount = 0
        val warnings = mutableListOf<String>()

        mediaFiles.forEach { (path, data) ->
            try {
                val targetFile: File? = when {
                    path.startsWith("media/photos/JOURNAL/") -> {
                        val fileName = path.substringAfterLast('/')
                        File(File(context.filesDir, "journal_photos").apply { mkdirs() }, fileName)
                    }
                    path.startsWith("media/photos/MAP/") -> {
                        val fileName = path.substringAfterLast('/')
                        File(File(context.filesDir, "places/photos").apply { mkdirs() }, fileName)
                    }
                    path.startsWith("media/photos/GEAR/") -> {
                        val fileName = path.substringAfterLast('/')
                        File(File(context.filesDir, "gear_photos").apply { mkdirs() }, fileName)
                    }
                    path.startsWith("media/photos/WEATHER/") -> {
                        val fileName = path.substringAfterLast('/')
                        File(File(context.filesDir, "weather/photos").apply { mkdirs() }, fileName)
                    }
                    path.startsWith("media/photos/COMMUNITY/") -> {
                        val fileName = path.substringAfterLast('/')
                        File(File(context.filesDir, "community_media").apply { mkdirs() }, fileName)
                    }
                    else -> null
                }
                if (targetFile != null) {
                    if (mode == BackupRestoreMode.FULL_REPLACE || !targetFile.exists()) {
                        targetFile.writeBytes(data)
                        photosCount++
                    }
                }
            } catch (e: Exception) {
                warnings.add("Не удалось восстановить медиафайл $path: ${e.message}")
            }
        }

        val mapJsonStr = jsonEntries["data/map.json"] ?: jsonEntries["data/places.json"]
        if (mapJsonStr != null) {
            try {
                val mapObj = JSONObject(mapJsonStr)
                val rawPlacesStr = mapObj.optJSONObject("stores")?.optJSONObject("dikora_local")
                    ?.optJSONObject("saved_places")?.optString("value")?.takeIf(String::isNotBlank)
                    ?: mapObj.optJSONObject("stores")?.optString("dikora_local")
                        ?.let { runCatching { JSONObject(it).optString("saved_places") }.getOrNull() }?.takeIf(String::isNotBlank)
                val rawPlaces = if (rawPlacesStr != null) {
                    JSONArray(rawPlacesStr)
                } else {
                    mapObj.optJSONArray("places") ?: JSONArray()
                }
                val incomingPlaces = mutableListOf<PlaceEntry>()
                for (i in 0 until rawPlaces.length()) {
                    val p = rawPlaces.optJSONObject(i) ?: continue
                    val id = p.optString("id").takeIf(String::isNotBlank) ?: continue
                    val name = p.optString("name")
                    val note = p.optString("note")
                    val createdAt = p.optLong("createdAt", System.currentTimeMillis())
                    val catStr = p.optString("category")
                    val category = PlaceCategory.fromStoredValue(catStr)
                    val lat = if (p.has("latitude") && !p.isNull("latitude")) p.optDouble("latitude") else null
                    val lon = if (p.has("longitude") && !p.isNull("longitude")) p.optDouble("longitude") else null
                    val photoNames = mutableListOf<String>()
                    val photoArr = p.optJSONArray("photoFileNames")
                    if (photoArr != null) {
                        for (pi in 0 until photoArr.length()) {
                            val fn = photoArr.optString(pi)
                            if (fn.isNotBlank()) photoNames.add(fn)
                        }
                    }
                    val isFav = p.optBoolean("isFavorite", false)
                    val isPriv = p.optBoolean("isPrivate", true)
                    incomingPlaces.add(PlaceEntry(id, name, note, createdAt, category, lat, lon, photoNames, isFav, isPriv))
                }

                val store = LocalStore(context)
                val finalPlaces = if (mode == BackupRestoreMode.FULL_REPLACE) {
                    incomingPlaces
                } else {
                    val existing = (store.loadPlaces() as? PlaceLoadResult.Success)?.places.orEmpty()
                    val existingIds = existing.map { it.id }.toSet()
                    val newPlaces = incomingPlaces.filter { it.id !in existingIds }
                    existing + newPlaces
                }
                store.updatePlaces { finalPlaces }
                placesCount = incomingPlaces.size

                val viewportObj = mapObj.optJSONObject("stores")?.optJSONObject("dikora_map_viewport_v1")
                if (viewportObj != null) {
                    val vpPrefs = context.applicationContext.getSharedPreferences("dikora_map_viewport_v1", Context.MODE_PRIVATE)
                    val vpEditor = vpPrefs.edit()
                    if (mode == BackupRestoreMode.FULL_REPLACE) {
                        vpEditor.clear()
                    }
                    viewportObj.keys().forEach { k ->
                        val vObj = viewportObj.optJSONObject(k)
                        val v = vObj?.optString("value") ?: viewportObj.optString(k)
                        if (v.isNotBlank() && v != "null") {
                            if (k.endsWith("zoom")) {
                                v.toIntOrNull()?.let { vpEditor.putInt(k, it) }
                            } else if (k.endsWith("rotation")) {
                                v.toFloatOrNull()?.let { vpEditor.putFloat(k, it) }
                            } else {
                                vpEditor.putString(k, v)
                            }
                        }
                    }
                    vpEditor.commitRestoreSetting(warnings, "режим карты")
                }
            } catch (e: Exception) {
                warnings.add("Ошибка восстановления мест: ${e.message}")
            }
        }

        // GEAR module restore: supports both SharedPreferences store export format and root snapshot fallback
        val gearJsonStr = jsonEntries["data/gear.json"]
        if (gearJsonStr != null) {
            try {
                val gearObj = JSONObject(gearJsonStr)
                val snapshotStr = gearObj.optJSONObject("stores")?.optJSONObject("dikora_gear")
                    ?.optJSONObject("snapshot_v1")?.optString("value")?.takeIf(String::isNotBlank)
                    ?: gearObj.optJSONObject("stores")?.optString("dikora_gear")
                        ?.let { runCatching { JSONObject(it).optString("snapshot_v1") }.getOrNull() }?.takeIf(String::isNotBlank)
                    ?: gearObj.optJSONObject("snapshot")?.toString()
                if (snapshotStr != null && snapshotStr.isNotBlank()) {
                    val snapObj = JSONObject(snapshotStr)
                    val itemsArr = snapObj.optJSONArray("items") ?: JSONArray()
                    val incomingItems = mutableListOf<GearItem>()
                    for (i in 0 until itemsArr.length()) {
                        val itm = itemsArr.optJSONObject(i) ?: continue
                        val id = itm.optString("id").takeIf(String::isNotBlank) ?: continue
                        val name = itm.optString("name")
                        val cat = runCatching { GearCategory.fromStored(itm.optString("category")) }.getOrDefault(GearCategory.OTHER)
                        val dir = runCatching { GearDirection.valueOf(itm.optString("direction")) }.getOrDefault(GearDirection.UNIVERSAL)
                        val pfn = itm.optString("photoFileName").takeIf(String::isNotBlank)
                        val brand = itm.optString("brand").takeIf(String::isNotBlank)
                        val modelName = itm.optString("model").takeIf(String::isNotBlank)
                        val purchasedAt = if (itm.has("purchasedAt") && !itm.isNull("purchasedAt")) itm.optLong("purchasedAt") else null
                        val cond = runCatching { GearCondition.fromStored(itm.optString("condition")) }.getOrDefault(GearCondition.GOOD)
                        val cost = if (itm.has("cost") && !itm.isNull("cost")) itm.optDouble("cost") else null
                        val qty = itm.optInt("quantity", 1)
                        val desc = itm.optString("description")
                        val notes = itm.optString("notes")
                        val createdAt = itm.optLong("createdAt", System.currentTimeMillis())
                        val updatedAt = itm.optLong("updatedAt", System.currentTimeMillis())
                        incomingItems.add(GearItem(id, name, cat, dir, pfn, brand, modelName, purchasedAt, cond, cost, qty, desc, notes, createdAt, updatedAt))
                    }

                    val kitsArr = snapObj.optJSONArray("kits") ?: JSONArray()
                    val incomingKits = mutableListOf<GearKit>()
                    for (k in 0 until kitsArr.length()) {
                        val ko = kitsArr.optJSONObject(k) ?: continue
                        val id = ko.optString("id").takeIf(String::isNotBlank) ?: continue
                        val name = ko.optString("name")
                        val isBuiltIn = ko.optBoolean("isBuiltIn", false)
                        val itemIds = mutableListOf<String>()
                        val itemIdsArr = ko.optJSONArray("itemIds")
                        if (itemIdsArr != null) {
                            for (ii in 0 until itemIdsArr.length()) {
                                itemIds.add(itemIdsArr.optString(ii))
                            }
                        }
                        incomingKits.add(GearKit(id, name, itemIds, isBuiltIn))
                    }

                    val gearStorage = SharedPreferencesGearStorage(context)
                    val finalSnapshot = if (mode == BackupRestoreMode.FULL_REPLACE) {
                        GearSnapshot(incomingItems, incomingKits)
                    } else {
                        val existing = (gearStorage.load() as? GearLoadResult.Success)?.snapshot ?: GearSnapshot()
                        val existingItemIds = existing.items.map { it.id }.toSet()
                        val existingKitIds = existing.kits.map { it.id }.toSet()
                        val mergedItems = existing.items + incomingItems.filter { it.id !in existingItemIds }
                        val mergedKits = existing.kits + incomingKits.filter { it.id !in existingKitIds }
                        GearSnapshot(mergedItems, mergedKits)
                    }
                    gearStorage.update { finalSnapshot }
                    gearItemsCount = incomingItems.size
                    gearKitsCount = incomingKits.size
                }

                val maintObj = gearObj.optJSONObject("stores")?.optJSONObject("dikora_gear_maintenance")
                if (maintObj != null) {
                    val mPrefs = context.applicationContext.getSharedPreferences("dikora_gear_maintenance", Context.MODE_PRIVATE)
                    val mEditor = mPrefs.edit()
                    val eventsVal = maintObj.optJSONObject("events_v1")?.optString("value") ?: maintObj.optString("events_v1")
                    if (eventsVal.isNotBlank() && eventsVal != "null") {
                        if (mode == BackupRestoreMode.FULL_REPLACE) {
                            mEditor.putString("events_v1", eventsVal)
                        } else {
                            val existing = runCatching { JSONArray(mPrefs.getString("events_v1", "[]")) }.getOrDefault(JSONArray())
                            val existingIds = (0 until existing.length()).mapNotNull { existing.optJSONObject(it)?.optString("id") }.toSet()
                            val incoming = runCatching { JSONArray(eventsVal) }.getOrDefault(JSONArray())
                            for (i in 0 until incoming.length()) {
                                val item = incoming.optJSONObject(i) ?: continue
                                if (item.optString("id") !in existingIds) existing.put(item)
                            }
                            mEditor.putString("events_v1", existing.toString())
                        }
                        mEditor.commitRestoreSetting(warnings, "история обслуживания")
                    }
                }

                val favVal = gearObj.optJSONObject("stores")?.optJSONObject("dikora_gear")?.optJSONObject("favorite_item_ids_v1")?.optString("value")
                if (favVal != null && favVal.isNotBlank() && favVal != "null") {
                    val gPrefs = context.applicationContext.getSharedPreferences("dikora_gear", Context.MODE_PRIVATE)
                    val gEditor = gPrefs.edit()
                    if (mode == BackupRestoreMode.FULL_REPLACE) {
                        gEditor.putString("favorite_item_ids_v1", favVal)
                    } else {
                        val existingFavs = runCatching { JSONArray(gPrefs.getString("favorite_item_ids_v1", "[]")) }.getOrDefault(JSONArray())
                        val existingSet = (0 until existingFavs.length()).map { existingFavs.optString(it) }.toMutableSet()
                        val incomingFavs = runCatching { JSONArray(favVal) }.getOrDefault(JSONArray())
                        for (i in 0 until incomingFavs.length()) existingSet.add(incomingFavs.optString(i))
                        gEditor.putString("favorite_item_ids_v1", JSONArray(existingSet.toList()).toString())
                    }
                    gEditor.commitRestoreSetting(warnings, "избранное снаряжение")
                }
            } catch (e: Exception) {
                warnings.add("Ошибка восстановления снаряжения: ${e.message}")
            }
        }

        val plannerJsonStr = jsonEntries["data/planner.json"]
        if (plannerJsonStr != null) {
            try {
                val planObj = JSONObject(plannerJsonStr)
                val rawPlansStr = planObj.optJSONObject("stores")?.optJSONObject("dikora_planner")
                    ?.optJSONObject("plans_v1")?.optString("value")?.takeIf(String::isNotBlank)
                    ?: planObj.optJSONObject("stores")?.optString("dikora_planner")
                        ?.let { runCatching { JSONObject(it).optString("plans_v1") }.getOrNull() }?.takeIf(String::isNotBlank)
                    ?: planObj.optJSONArray("plans")?.toString()
                if (rawPlansStr != null && rawPlansStr.isNotBlank()) {
                    val plansArr = JSONArray(rawPlansStr)
                    val incomingPlans = mutableListOf<PlannerPlan>()
                    for (i in 0 until plansArr.length()) {
                        val p = plansArr.optJSONObject(i) ?: continue
                        val id = p.optString("id").takeIf(String::isNotBlank) ?: continue
                        val title = p.optString("title")
                        val type = runCatching { PlannerTripType.valueOf(p.optString("type")) }.getOrDefault(PlannerTripType.FISHING)
                        val startsAt = p.optLong("startsAt", System.currentTimeMillis())
                        val duration = p.optInt("durationMinutes", 0)
                        val placeId = p.optString("placeId").takeIf(String::isNotBlank)
                        val notes = p.optString("notes")
                        val goals = p.optString("goals")
                        val status = runCatching { PlannerStatus.valueOf(p.optString("status")) }.getOrDefault(PlannerStatus.PLANNED)
                        val gearKitIds = mutableListOf<String>()
                        p.optJSONArray("gearKitIds")?.let { arr ->
                            for (g in 0 until arr.length()) gearKitIds.add(arr.optString(g))
                        }
                        val checklist = mutableListOf<PlannerChecklistEntry>()
                        p.optJSONArray("checklist")?.let { arr ->
                            for (c in 0 until arr.length()) {
                                val item = arr.optJSONObject(c) ?: continue
                                val cid = item.optString("id", UUID.randomUUID().toString())
                                val ctitle = item.optString("title")
                                val kind = runCatching { PlannerChecklistKind.valueOf(item.optString("kind")) }.getOrDefault(PlannerChecklistKind.TASK)
                                val comp = item.optBoolean("isCompleted", false)
                                checklist.add(PlannerChecklistEntry(cid, ctitle, kind, comp))
                            }
                        }
                        val linkedOutingIds = mutableListOf<String>()
                        p.optJSONArray("linkedOutingIds")?.let { arr ->
                            for (o in 0 until arr.length()) linkedOutingIds.add(arr.optString(o))
                        }
                        val createdAt = p.optLong("createdAt", System.currentTimeMillis())
                        val updatedAt = p.optLong("updatedAt", System.currentTimeMillis())
                        incomingPlans.add(PlannerPlan(id, title, type, startsAt, duration, placeId, notes, goals, status, gearKitIds, checklist, linkedOutingIds, createdAt, updatedAt))
                    }

                    val plannerStorage = SharedPreferencesPlannerStorage(context)
                    val finalPlans = if (mode == BackupRestoreMode.FULL_REPLACE) {
                        incomingPlans
                    } else {
                        val existing = (PlannerRepository(plannerStorage).load() as? PlannerLoadResult.Success)?.plans.orEmpty()
                        val existingIds = existing.map { it.id }.toSet()
                        existing + incomingPlans.filter { it.id !in existingIds }
                    }
                    plannerStorage.update { finalPlans }
                    plansCount = incomingPlans.size
                }

                val planFavsVal = planObj.optJSONObject("stores")?.optJSONObject("dikora_planner_favorites")?.optJSONObject("favorite_plan_ids_v1")?.optString("value")
                if (planFavsVal != null && planFavsVal.isNotBlank() && planFavsVal != "null") {
                    val pfPrefs = context.applicationContext.getSharedPreferences("dikora_planner_favorites", Context.MODE_PRIVATE)
                    val pfEditor = pfPrefs.edit()
                    if (mode == BackupRestoreMode.FULL_REPLACE) {
                        pfEditor.putString("favorite_plan_ids_v1", planFavsVal)
                    } else {
                        val existingFavs = runCatching { JSONArray(pfPrefs.getString("favorite_plan_ids_v1", "[]")) }.getOrDefault(JSONArray())
                        val existingSet = (0 until existingFavs.length()).map { existingFavs.optString(it) }.toMutableSet()
                        val incomingFavs = runCatching { JSONArray(planFavsVal) }.getOrDefault(JSONArray())
                        for (i in 0 until incomingFavs.length()) existingSet.add(incomingFavs.optString(i))
                        pfEditor.putString("favorite_plan_ids_v1", JSONArray(existingSet.toList()).toString())
                    }
                    pfEditor.commitRestoreSetting(warnings, "избранные планы")
                }

                val prepVal = planObj.optJSONObject("stores")?.optJSONObject("dikora_planner_gear_prep")?.optJSONObject("item_states_v1")?.optString("value")
                if (prepVal != null && prepVal.isNotBlank() && prepVal != "null") {
                    val prepPrefs = context.applicationContext.getSharedPreferences("dikora_planner_gear_prep", Context.MODE_PRIVATE)
                    val prepEditor = prepPrefs.edit()
                    if (mode == BackupRestoreMode.FULL_REPLACE) {
                        prepEditor.putString("item_states_v1", prepVal)
                    } else {
                        val existingPrep = runCatching { JSONArray(prepPrefs.getString("item_states_v1", "[]")) }.getOrDefault(JSONArray())
                        val existingKeys = (0 until existingPrep.length()).mapNotNull { existingPrep.optJSONObject(it)?.optString("planItemId") }.toSet()
                        val incomingPrep = runCatching { JSONArray(prepVal) }.getOrDefault(JSONArray())
                        for (i in 0 until incomingPrep.length()) {
                            val row = incomingPrep.optJSONObject(i) ?: continue
                            if (row.optString("planItemId") !in existingKeys) existingPrep.put(row)
                        }
                        prepEditor.putString("item_states_v1", existingPrep.toString())
                    }
                    prepEditor.commitRestoreSetting(warnings, "подготовка планов")
                }

                val tripLinksVal = planObj.optJSONObject("stores")?.optJSONObject("dikora_planner_trip_links")?.optJSONObject("trip_links_v1")?.optString("value")
                if (tripLinksVal != null && tripLinksVal.isNotBlank() && tripLinksVal != "null") {
                    val tlPrefs = context.applicationContext.getSharedPreferences("dikora_planner_trip_links", Context.MODE_PRIVATE)
                    val tlEditor = tlPrefs.edit()
                    if (mode == BackupRestoreMode.FULL_REPLACE) {
                        tlEditor.putString("trip_links_v1", tripLinksVal)
                    } else {
                        val existingObj = runCatching { JSONObject(tlPrefs.getString("trip_links_v1", null) ?: "{\"links\":[]}") }.getOrDefault(JSONObject().put("links", JSONArray()))
                        val existingArr = existingObj.optJSONArray("links") ?: JSONArray()
                        val existingOutingIds = (0 until existingArr.length()).mapNotNull { existingArr.optJSONObject(it)?.optString("outingId") }.toSet()
                        val incomingObj = runCatching { JSONObject(tripLinksVal) }.getOrDefault(JSONObject().put("links", JSONArray()))
                        val incomingArr = incomingObj.optJSONArray("links") ?: JSONArray()
                        for (i in 0 until incomingArr.length()) {
                            val row = incomingArr.optJSONObject(i) ?: continue
                            if (row.optString("outingId") !in existingOutingIds) existingArr.put(row)
                        }
                        existingObj.put("links", existingArr)
                        tlEditor.putString("trip_links_v1", existingObj.toString())
                    }
                    tlEditor.commitRestoreSetting(warnings, "связи планов")
                }
            } catch (e: Exception) {
                warnings.add("Ошибка восстановления планов: ${e.message}")
            }
        }

        val journalJsonStr = jsonEntries["data/journal.json"]
        if (journalJsonStr != null) {
            try {
                val jObj = JSONObject(journalJsonStr)
                val outingsArr = jObj.optJSONArray("outings") ?: JSONArray()
                val incomingOutings = mutableListOf<OutingEntity>()
                for (i in 0 until outingsArr.length()) {
                    val o = outingsArr.optJSONObject(i) ?: continue
                    val id = o.optString("id").takeIf(String::isNotBlank) ?: continue
                    val kind = runCatching { OutingKind.valueOf(o.optString("kind")) }.getOrDefault(OutingKind.FISHING)
                    val title = o.optString("title")
                    val startedAt = o.optLong("startedAt", System.currentTimeMillis())
                    val place = o.optString("place").takeIf { it.isNotBlank() && it != "null" }
                    val note = o.optString("note").takeIf { it.isNotBlank() && it != "null" }
                    val status = runCatching { OutingStatus.valueOf(o.optString("status")) }.getOrDefault(OutingStatus.COMPLETED)
                    val pausedAt = if (o.has("pausedAt") && !o.isNull("pausedAt")) o.optLong("pausedAt") else null
                    val completedAt = if (o.has("completedAt") && !o.isNull("completedAt")) o.optLong("completedAt") else null
                    val finalComment = o.optString("finalComment").takeIf { it.isNotBlank() && it != "null" }
                    val updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    val openSlot = o.optString("openSlot").takeIf { it.isNotBlank() && it != "null" }
                    incomingOutings.add(OutingEntity(id, kind, title, startedAt, place, note, status, pausedAt, completedAt, finalComment, updatedAt, openSlot))
                }

                val eventsArr = jObj.optJSONArray("events") ?: JSONArray()
                val incomingEvents = mutableListOf<JournalEventEntity>()
                for (i in 0 until eventsArr.length()) {
                    val e = eventsArr.optJSONObject(i) ?: continue
                    val id = e.optString("id").takeIf(String::isNotBlank) ?: continue
                    val outingId = e.optString("outingId")
                    val type = runCatching { JournalEventType.valueOf(e.optString("type")) }.getOrDefault(JournalEventType.NOTE)
                    val title = e.optString("title")
                    val occurredAt = e.optLong("occurredAt", System.currentTimeMillis())
                    val comment = e.optString("comment").takeIf { it.isNotBlank() && it != "null" }
                    val fishSpecies = e.optString("fishSpecies").takeIf { it.isNotBlank() && it != "null" }
                    val fishCount = if (e.has("fishCount") && !e.isNull("fishCount")) e.optInt("fishCount") else null
                    val fishWeight = if (e.has("fishWeight") && !e.isNull("fishWeight")) e.optDouble("fishWeight") else null
                    val fishLength = if (e.has("fishLength") && !e.isNull("fishLength")) e.optDouble("fishLength") else null
                    val lure = e.optString("lure").takeIf { it.isNotBlank() && it != "null" }
                    val tackle = e.optString("tackle").takeIf { it.isNotBlank() && it != "null" }
                    val animalSpecies = e.optString("animalSpecies").takeIf { it.isNotBlank() && it != "null" }
                    val huntOutcome = e.optString("huntOutcome").takeIf { it.isNotBlank() && it != "null" }?.let { runCatching { HuntOutcome.valueOf(it) }.getOrNull() }
                    val placeName = e.optString("placeName").takeIf { it.isNotBlank() && it != "null" }
                    incomingEvents.add(JournalEventEntity(id, outingId, type, title, occurredAt, comment, fishSpecies, fishCount, fishWeight, fishLength, lure, tackle, animalSpecies, huntOutcome, placeName))
                }

                val photosArr = jObj.optJSONArray("photos") ?: JSONArray()
                val incomingPhotos = mutableListOf<JournalPhotoEntity>()
                for (p in 0 until photosArr.length()) {
                    val po = photosArr.optJSONObject(p) ?: continue
                    val id = po.optString("id").takeIf(String::isNotBlank) ?: continue
                    val outingId = po.optString("outingId")
                    val eventId = po.optString("eventId").takeIf { it.isNotBlank() && it != "null" }
                    val archivePath = po.optString("archivePath")
                    val fileName = archivePath.substringAfterLast('/')
                    val mimeType = po.optString("mimeType", "image/jpeg")
                    val addedAt = po.optLong("addedAt", System.currentTimeMillis())
                    incomingPhotos.add(JournalPhotoEntity(id, outingId, eventId, fileName, mimeType, addedAt))
                }

                val jDb = JournalDatabase.get(context)
                val jRepo = JournalRepository(jDb, InternalJournalPhotoStore(context), PlaceVisitStore(context))
                jRepo.restoreJournal(incomingOutings, incomingEvents, incomingPhotos, replaceAll = (mode == BackupRestoreMode.FULL_REPLACE))
                outingsCount = incomingOutings.size
                eventsCount = incomingEvents.size

                val sidecars = jObj.optJSONObject("sidecars")
                val outingGearVal = sidecars?.optJSONObject("dikora_journal_gear")?.optJSONObject("outing_gear_v1")?.optString("value")
                if (outingGearVal != null && outingGearVal.isNotBlank() && outingGearVal != "null") {
                    val jgPrefs = context.applicationContext.getSharedPreferences("dikora_journal_gear", Context.MODE_PRIVATE)
                    val jgEditor = jgPrefs.edit()
                    if (mode == BackupRestoreMode.FULL_REPLACE) {
                        jgEditor.putString("outing_gear_v1", outingGearVal)
                    } else {
                        val existingObj = runCatching { JSONObject(jgPrefs.getString("outing_gear_v1", null) ?: "{\"version\":1,\"outings\":[]}") }.getOrDefault(JSONObject().put("version", 1).put("outings", JSONArray()))
                        val existingArr = existingObj.optJSONArray("outings") ?: JSONArray()
                        val existingOutingIds = (0 until existingArr.length()).mapNotNull { existingArr.optJSONObject(it)?.optString("outingId") }.toSet()
                        val incomingObj = runCatching { JSONObject(outingGearVal) }.getOrDefault(JSONObject().put("version", 1).put("outings", JSONArray()))
                        val incomingArr = incomingObj.optJSONArray("outings") ?: JSONArray()
                        for (i in 0 until incomingArr.length()) {
                            val row = incomingArr.optJSONObject(i) ?: continue
                            if (row.optString("outingId") !in existingOutingIds) existingArr.put(row)
                        }
                        existingObj.put("outings", existingArr)
                        jgEditor.putString("outing_gear_v1", existingObj.toString())
                    }
                    jgEditor.commitRestoreSetting(warnings, "снаряжение выездов")
                }

                val favOutingVal = sidecars?.optJSONObject("dikora_journal_preferences")?.optJSONObject("favorite_outing_ids_v1")?.optString("value")
                if (favOutingVal != null && favOutingVal.isNotBlank() && favOutingVal != "null") {
                    val jpPrefs = context.applicationContext.getSharedPreferences("dikora_journal_preferences", Context.MODE_PRIVATE)
                    val jpEditor = jpPrefs.edit()
                    if (mode == BackupRestoreMode.FULL_REPLACE) {
                        jpEditor.putString("favorite_outing_ids_v1", favOutingVal)
                    } else {
                        val existingFavs = runCatching { JSONArray(jpPrefs.getString("favorite_outing_ids_v1", "[]")) }.getOrDefault(JSONArray())
                        val existingSet = (0 until existingFavs.length()).map { existingFavs.optString(it) }.toMutableSet()
                        val incomingFavs = runCatching { JSONArray(favOutingVal) }.getOrDefault(JSONArray())
                        for (i in 0 until incomingFavs.length()) existingSet.add(incomingFavs.optString(i))
                        jpEditor.putString("favorite_outing_ids_v1", JSONArray(existingSet.toList()).toString())
                    }
                    jpEditor.commitRestoreSetting(warnings, "избранные выезды")
                }
            } catch (e: Exception) {
                warnings.add("Ошибка восстановления дневника: ${e.message}")
            }
        }

        val weatherJsonStr = jsonEntries["data/weather.json"]
        if (weatherJsonStr != null) {
            try {
                val wObj = JSONObject(weatherJsonStr)
                val rawWeatherStr = wObj.optJSONObject("stores")?.optJSONObject("dikora_weather")
                    ?.optJSONObject("weather_v1")?.optString("value")?.takeIf(String::isNotBlank)
                    ?: wObj.optJSONObject("stores")?.optString("dikora_weather")
                        ?.let { runCatching { JSONObject(it).optString("weather_v1") }.getOrNull() }?.takeIf(String::isNotBlank)
                if (rawWeatherStr != null && rawWeatherStr.isNotBlank()) {
                    val weatherStorage = SharedPreferencesWeatherStorage(context)
                    val incomingJson = JSONObject(rawWeatherStr)
                    val locationsArr = incomingJson.optJSONArray("locations") ?: JSONArray()
                    val observationsArr = incomingJson.optJSONArray("observations") ?: JSONArray()

                    val incomingLocations = mutableListOf<WeatherLocation>()
                    for (i in 0 until locationsArr.length()) {
                        val lo = locationsArr.optJSONObject(i) ?: continue
                        val id = lo.optString("id").takeIf(String::isNotBlank) ?: continue
                        val name = lo.optString("name")
                        val mapPlaceId = lo.optString("mapPlaceId").takeIf { it.isNotBlank() && it != "null" }
                        val lat = if (lo.has("latitude") && !lo.isNull("latitude")) lo.optDouble("latitude") else null
                        val lon = if (lo.has("longitude") && !lo.isNull("longitude")) lo.optDouble("longitude") else null
                        val isFav = lo.optBoolean("isFavorite", false)
                        val lastUsedAt = lo.optLong("lastUsedAt", System.currentTimeMillis())
                        incomingLocations.add(WeatherLocation(id, name, mapPlaceId, lat, lon, isFav, lastUsedAt))
                    }

                    val incomingObservations = mutableListOf<WeatherObservation>()
                    for (i in 0 until observationsArr.length()) {
                        val oo = observationsArr.optJSONObject(i) ?: continue
                        val id = oo.optString("id").takeIf(String::isNotBlank) ?: continue
                        val obsAt = oo.optLong("observedAt", System.currentTimeMillis())
                        val locName = oo.optString("locationName")
                        val mapPlaceId = oo.optString("mapPlaceId").takeIf { it.isNotBlank() && it != "null" }
                        val outingId = oo.optString("outingId").takeIf { it.isNotBlank() && it != "null" }
                        val kind = runCatching { WeatherObservationKind.valueOf(oo.optString("kind", "MANUAL")) }.getOrDefault(WeatherObservationKind.MANUAL)
                        val temp = if (oo.has("temperatureC") && !oo.isNull("temperatureC")) oo.optDouble("temperatureC") else null
                        val feels = if (oo.has("feelsLikeC") && !oo.isNull("feelsLikeC")) oo.optDouble("feelsLikeC") else null
                        val windSpeed = if (oo.has("windSpeedMps") && !oo.isNull("windSpeedMps")) oo.optDouble("windSpeedMps") else null
                        val windDir = if (oo.has("windDirectionDegrees") && !oo.isNull("windDirectionDegrees")) oo.optInt("windDirectionDegrees") else null
                        val precip = if (oo.has("precipitationMm") && !oo.isNull("precipitationMm")) oo.optDouble("precipitationMm") else null
                        val cloud = if (oo.has("cloudCoverPercent") && !oo.isNull("cloudCoverPercent")) oo.optInt("cloudCoverPercent") else null
                        val press = if (oo.has("pressureHpa") && !oo.isNull("pressureHpa")) oo.optDouble("pressureHpa") else null
                        val humid = if (oo.has("humidityPercent") && !oo.isNull("humidityPercent")) oo.optInt("humidityPercent") else null
                        val vis = if (oo.has("visibilityKm") && !oo.isNull("visibilityKm")) oo.optDouble("visibilityKm") else null
                        val comment = oo.optString("comment")
                        val pfn = oo.optString("photoFileName").takeIf { it.isNotBlank() && it != "null" }
                        val isFav = oo.optBoolean("isFavorite", false)
                        val createdAt = oo.optLong("createdAt", System.currentTimeMillis())
                        val updatedAt = oo.optLong("updatedAt", System.currentTimeMillis())
                        incomingObservations.add(WeatherObservation(id, obsAt, locName, mapPlaceId, outingId, kind, temp, feels, windSpeed, windDir, precip, cloud, press, humid, vis, comment, pfn, isFav, createdAt, updatedAt))
                    }

                    weatherStorage.update { existing ->
                        if (mode == BackupRestoreMode.FULL_REPLACE) {
                            WeatherSnapshot(incomingLocations, incomingObservations, emptyList())
                        } else {
                            val existingLocIds = existing.locations.map { it.id }.toSet()
                            val existingObsIds = existing.observations.map { it.id }.toSet()
                            val mergedLocs = existing.locations + incomingLocations.filter { it.id !in existingLocIds }
                            val mergedObs = existing.observations + incomingObservations.filter { it.id !in existingObsIds }
                            WeatherSnapshot(mergedLocs, mergedObs, existing.forecasts)
                        }
                    }
                    weatherLocationsCount = incomingLocations.size
                    weatherObservationsCount = incomingObservations.size
                }
            } catch (e: Exception) {
                warnings.add("Ошибка восстановления погоды: ${e.message}")
            }
        }

        val safetyJsonStr = jsonEntries["data/safety.json"]
        if (safetyJsonStr != null) {
            try {
                val sObj = JSONObject(safetyJsonStr)
                val rawSafetyStr = sObj.optJSONObject("stores")?.optJSONObject("dikora_safety")
                    ?.optJSONObject("safety_v1")?.optString("value")?.takeIf(String::isNotBlank)
                    ?: sObj.optJSONObject("stores")?.optString("dikora_safety")
                        ?.let { runCatching { JSONObject(it).optString("safety_v1") }.getOrNull() }?.takeIf(String::isNotBlank)
                if (rawSafetyStr != null && rawSafetyStr.isNotBlank()) {
                    val safetyStorage = SharedPreferencesSafetyStorage(context)
                    val incomingJson = JSONObject(rawSafetyStr)
                    val plansArr = incomingJson.optJSONArray("plans") ?: JSONArray()
                    val contactsArr = incomingJson.optJSONArray("contacts") ?: JSONArray()
                    val checklistsArr = incomingJson.optJSONArray("checklists") ?: JSONArray()

                    val incomingPlans = mutableListOf<SafetyPlan>()
                    for (i in 0 until plansArr.length()) {
                        val po = plansArr.optJSONObject(i) ?: continue
                        val id = po.optString("id").takeIf(String::isNotBlank) ?: continue
                        val title = po.optString("title")
                        val type = runCatching { SafetyTripType.valueOf(po.optString("type")) }.getOrDefault(SafetyTripType.FISHING)
                        val place = po.optString("place")
                        val returnAt = if (po.has("returnAt") && !po.isNull("returnAt")) po.optLong("returnAt") else null
                        val parts = po.optString("participants")
                        val contact = po.optString("trustedContact")
                        val notes = po.optString("notes")
                        val status = runCatching { SafetyPlanStatus.valueOf(po.optString("status")) }.getOrDefault(SafetyPlanStatus.ACTIVE)
                        val createdAt = po.optLong("createdAt", System.currentTimeMillis())
                        val updatedAt = po.optLong("updatedAt", System.currentTimeMillis())
                        incomingPlans.add(SafetyPlan(id, title, type, place, returnAt, parts, contact, notes, status, createdAt, updatedAt))
                    }

                    val incomingContacts = mutableListOf<SafetyContact>()
                    for (i in 0 until contactsArr.length()) {
                        val co = contactsArr.optJSONObject(i) ?: continue
                        val id = co.optString("id").takeIf(String::isNotBlank) ?: continue
                        val name = co.optString("name")
                        val phone = co.optString("phone")
                        val rel = co.optString("relationship")
                        incomingContacts.add(SafetyContact(id, name, phone, rel))
                    }

                    val incomingChecklists = mutableListOf<SafetyChecklistGroup>()
                    for (i in 0 until checklistsArr.length()) {
                        val cgo = checklistsArr.optJSONObject(i) ?: continue
                        val kind = runCatching { SafetyChecklistKind.valueOf(cgo.optString("kind")) }.getOrDefault(SafetyChecklistKind.BEFORE_DEPARTURE)
                        val itemsArr = cgo.optJSONArray("items") ?: JSONArray()
                        val items = mutableListOf<SafetyChecklistItem>()
                        for (j in 0 until itemsArr.length()) {
                            val io = itemsArr.optJSONObject(j) ?: continue
                            val id = io.optString("id").takeIf(String::isNotBlank) ?: continue
                            val title = io.optString("title")
                            val checked = io.optBoolean("checked", false)
                            items.add(SafetyChecklistItem(id, title, checked))
                        }
                        incomingChecklists.add(SafetyChecklistGroup(kind, items))
                    }

                    safetyStorage.update { existing ->
                        if (mode == BackupRestoreMode.FULL_REPLACE) {
                            SafetySnapshot(incomingPlans, incomingContacts, if (incomingChecklists.size == SafetyChecklistKind.entries.size) incomingChecklists else existing.checklists)
                        } else {
                            val existingPlanIds = existing.plans.map { it.id }.toSet()
                            val existingContactIds = existing.contacts.map { it.id }.toSet()
                            val mergedPlans = existing.plans + incomingPlans.filter { it.id !in existingPlanIds }
                            val mergedContacts = existing.contacts + incomingContacts.filter { it.id !in existingContactIds }
                            SafetySnapshot(mergedPlans, mergedContacts, existing.checklists)
                        }
                    }
                    safetyPlansCount = incomingPlans.size
                    safetyContactsCount = incomingContacts.size
                }
            } catch (e: Exception) {
                warnings.add("Ошибка восстановления безопасности: ${e.message}")
            }
        }

        val communityJsonStr = jsonEntries["data/community.json"]
        if (communityJsonStr != null) {
            try {
                val cObj = JSONObject(communityJsonStr)
                val rawCommunityStr = cObj.optJSONObject("stores")?.optJSONObject("dikora_community")
                    ?.optJSONObject("community_v1")?.optString("value")?.takeIf(String::isNotBlank)
                    ?: cObj.optJSONObject("stores")?.optString("dikora_community")
                        ?.let { runCatching { JSONObject(it).optString("community_v1") }.getOrNull() }?.takeIf(String::isNotBlank)
                if (rawCommunityStr != null && rawCommunityStr.isNotBlank()) {
                    val communityStorage = SharedPreferencesCommunityStorage(context)
                    val incomingJson = JSONObject(rawCommunityStr)
                    val draftsArr = incomingJson.optJSONArray("drafts") ?: JSONArray()
                    val incomingDrafts = mutableListOf<CommunityDraft>()
                    for (i in 0 until draftsArr.length()) {
                        val d = draftsArr.optJSONObject(i) ?: continue
                        val id = d.optString("id").takeIf(String::isNotBlank) ?: continue
                        val title = d.optString("title")
                        val body = d.optString("body")
                        val type = runCatching { CommunityPostType.valueOf(d.optString("type")) }.getOrDefault(CommunityPostType.USEFUL_NOTE)
                        val photoNames = mutableListOf<String>()
                        d.optJSONArray("photoFileNames")?.let { arr ->
                            for (pi in 0 until arr.length()) photoNames.add(arr.optString(pi))
                        }
                        val tags = mutableListOf<String>()
                        d.optJSONArray("tags")?.let { arr ->
                            for (ti in 0 until arr.length()) tags.add(arr.optString(ti))
                        }
                        val happenedAt = d.optLong("happenedAt", System.currentTimeMillis())
                        val outingId = d.optString("outingId").takeIf { it.isNotBlank() && it != "null" }
                        val mapPlaceId = d.optString("mapPlaceId").takeIf { it.isNotBlank() && it != "null" }
                        val gearItemId = d.optString("gearItemId").takeIf { it.isNotBlank() && it != "null" }
                        val gearKitId = d.optString("gearKitId").takeIf { it.isNotBlank() && it != "null" }
                        val knId = d.optString("knowledgeArticleId").takeIf { it.isNotBlank() && it != "null" }
                        val wObsId = d.optString("weatherObservationId").takeIf { it.isNotBlank() && it != "null" }
                        val region = d.optString("region")
                        val pDisc = runCatching { CommunityPlaceDisclosure.valueOf(d.optString("placeDisclosure")) }.getOrDefault(CommunityPlaceDisclosure.HIDDEN)
                        val vis = runCatching { CommunityVisibility.valueOf(d.optString("visibility")) }.getOrDefault(CommunityVisibility.PERSONAL)
                        val status = runCatching { CommunityDraftStatus.valueOf(d.optString("status")) }.getOrDefault(CommunityDraftStatus.DRAFT)
                        val photoConf = d.optBoolean("photoPrivacyConfirmed", true)
                        val coordConf = d.optBoolean("coordinateDisclosureConfirmed", true)
                        val sPostId = d.optString("serverPostId").takeIf { it.isNotBlank() && it != "null" }
                        val createdAt = d.optLong("createdAt", System.currentTimeMillis())
                        val updatedAt = d.optLong("updatedAt", System.currentTimeMillis())
                        incomingDrafts.add(CommunityDraft(id, title, body, type, photoNames, tags, happenedAt, outingId, mapPlaceId, gearItemId, gearKitId, knId, wObsId, region, pDisc, vis, status, photoConf, coordConf, sPostId, createdAt, updatedAt))
                    }

                    communityStorage.update { existing ->
                        if (mode == BackupRestoreMode.FULL_REPLACE) {
                            val incomingProfile = incomingJson.optJSONObject("profile")?.let { po ->
                                CommunityProfile(
                                    id = po.optString("id", existing.profile.id),
                                    displayName = po.optString("displayName", existing.profile.displayName),
                                    avatarFileName = po.optString("avatarFileName").takeIf { it.isNotBlank() && it != "null" },
                                    bio = po.optString("bio", existing.profile.bio),
                                    interests = existing.profile.interests,
                                    region = po.optString("region", existing.profile.region),
                                    createdAt = po.optLong("createdAt", existing.profile.createdAt),
                                    visibility = existing.profile.visibility
                                )
                            } ?: existing.profile
                            CommunitySnapshot(incomingProfile, incomingDrafts, existing.settings)
                        } else {
                            val existingDraftIds = existing.drafts.map { it.id }.toSet()
                            val mergedDrafts = existing.drafts + incomingDrafts.filter { it.id !in existingDraftIds }
                            CommunitySnapshot(existing.profile, mergedDrafts, existing.settings)
                        }
                    }
                    communityDraftsCount = incomingDrafts.size
                }
            } catch (e: Exception) {
                warnings.add("Ошибка восстановления сообщества: ${e.message}")
            }
        }

        val aiJsonStr = jsonEntries["data/intelligence.json"]
        if (aiJsonStr != null) {
            try {
                val aiObj = JSONObject(aiJsonStr)
                val rawAiStr = aiObj.optJSONObject("stores")?.optJSONObject("dikora_ai")
                    ?.optJSONObject("ai_snapshot_v1")?.optString("value")?.takeIf(String::isNotBlank)
                    ?: aiObj.optJSONObject("stores")?.optString("dikora_ai")
                        ?.let { runCatching { JSONObject(it).optString("ai_snapshot_v1") }.getOrNull() }?.takeIf(String::isNotBlank)
                if (rawAiStr != null && rawAiStr.isNotBlank()) {
                    val aiStorage = SharedPreferencesAiStorage(context)
                    val incomingJson = JSONObject(rawAiStr)
                    val convArr = incomingJson.optJSONArray("conversations") ?: JSONArray()
                    val incomingConversations = mutableListOf<AiConversation>()
                    for (i in 0 until convArr.length()) {
                        val co = convArr.optJSONObject(i) ?: continue
                        val id = co.optString("id").takeIf(String::isNotBlank) ?: continue
                        val title = co.optString("title")
                        val createdAt = co.optLong("createdAt", System.currentTimeMillis())
                        val updatedAt = co.optLong("updatedAt", System.currentTimeMillis())
                        val msgsArr = co.optJSONArray("messages") ?: JSONArray()
                        val messages = mutableListOf<AiMessage>()
                        for (j in 0 until msgsArr.length()) {
                            val mo = msgsArr.optJSONObject(j) ?: continue
                            val mid = mo.optString("id").takeIf(String::isNotBlank) ?: continue
                            val role = runCatching { AiMessageRole.valueOf(mo.optString("role")) }.getOrDefault(AiMessageRole.USER)
                            val text = mo.optString("text")
                            val sentAt = mo.optLong("createdAt", System.currentTimeMillis())
                            messages.add(AiMessage(mid, role, text, sentAt))
                        }
                        incomingConversations.add(AiConversation(id, title, createdAt, updatedAt, messages = messages))
                    }

                    aiStorage.update { existing ->
                        if (mode == BackupRestoreMode.FULL_REPLACE) {
                            AiSnapshot(incomingConversations, existing.preferences)
                        } else {
                            val existingIds = existing.conversations.map { it.id }.toSet()
                            val merged = existing.conversations + incomingConversations.filter { it.id !in existingIds }
                            AiSnapshot(merged, existing.preferences)
                        }
                    }
                    aiConversationsCount = incomingConversations.size
                }
            } catch (e: Exception) {
                warnings.add("Ошибка восстановления интеллекта: ${e.message}")
            }
        }

        val knowledgeJsonStr = jsonEntries["data/knowledge.json"]
        if (knowledgeJsonStr != null) {
            try {
                val kObj = JSONObject(knowledgeJsonStr)
                val rawPersonalStr = kObj.optJSONObject("stores")?.optJSONObject("dikora_knowledge_personal")
                    ?.optJSONObject("personal_v1")?.optString("value")?.takeIf(String::isNotBlank)
                    ?: kObj.optJSONObject("stores")?.optString("dikora_knowledge_personal")
                        ?.let { runCatching { JSONObject(it).optString("personal_v1") }.getOrNull() }?.takeIf(String::isNotBlank)
                if (rawPersonalStr != null && rawPersonalStr.isNotBlank()) {
                    val pArr = JSONArray(rawPersonalStr)
                    val incomingRecords = mutableListOf<KnowledgePersonalRecord>()
                    for (i in 0 until pArr.length()) {
                        val po = pArr.optJSONObject(i) ?: continue
                        val artId = po.optString("articleId").takeIf(String::isNotBlank) ?: continue
                        val isFav = po.optBoolean("isFavorite", false)
                        val note = po.optString("note", "")
                        val isSaved = po.optBoolean("isSavedOffline", false)
                        val lastViewed = if (po.has("lastViewedAt") && !po.isNull("lastViewedAt")) po.optLong("lastViewedAt") else null
                        incomingRecords.add(KnowledgePersonalRecord(artId, isFav, note, isSaved, lastViewed))
                    }
                    val personalStorage = SharedPreferencesKnowledgePersonalStorage(context)
                    personalStorage.update { existing ->
                        if (mode == BackupRestoreMode.FULL_REPLACE) incomingRecords
                        else {
                            val existingArtIds = existing.map { it.articleId }.toSet()
                            existing + incomingRecords.filter { it.articleId !in existingArtIds }
                        }
                    }
                    knowledgeRecordsCount = incomingRecords.size
                }

                val colVal = kObj.optJSONObject("stores")?.optJSONObject("dikora_knowledge_collections")?.optJSONObject("collections_v1")?.optString("value")
                if (colVal != null && colVal.isNotBlank() && colVal != "null") {
                    val colPrefs = context.applicationContext.getSharedPreferences("dikora_knowledge_collections", Context.MODE_PRIVATE)
                    colPrefs.edit().putString("collections_v1", colVal).commitRestoreSetting(warnings, "коллекции знаний")
                }

                val searchVal = kObj.optJSONObject("stores")?.optJSONObject("dikora_knowledge_search")?.optJSONObject("queries_v1")?.optString("value")
                if (searchVal != null && searchVal.isNotBlank() && searchVal != "null") {
                    val searchPrefs = context.applicationContext.getSharedPreferences("dikora_knowledge_search", Context.MODE_PRIVATE)
                    searchPrefs.edit().putString("queries_v1", searchVal).commitRestoreSetting(warnings, "история поиска знаний")
                }

                val readerScaleVal = kObj.optJSONObject("stores")?.optJSONObject("dikora_knowledge_preferences")?.optJSONObject("reader_text_scale_percent")?.optString("value")
                if (readerScaleVal != null && readerScaleVal.isNotBlank() && readerScaleVal != "null") {
                    val kpPrefs = context.applicationContext.getSharedPreferences("dikora_knowledge_preferences", Context.MODE_PRIVATE)
                    readerScaleVal.toIntOrNull()?.let { kpPrefs.edit().putInt("reader_text_scale_percent", it).commitRestoreSetting(warnings, "масштаб текста") }
                }
            } catch (e: Exception) {
                warnings.add("Ошибка восстановления знаний: ${e.message}")
            }
        }

        val relJsonStr = jsonEntries["data/relationships.json"]
        if (relJsonStr != null) {
            try {
                val relObj = JSONObject(relJsonStr)
                val visitLinksArr = relObj.optJSONArray("placeVisitLinks")
                if (visitLinksArr != null) {
                    val visitStore = PlaceVisitStore(context)
                    val existingLinks = (visitStore.load() as? PlaceVisitLoadResult.Success)?.links.orEmpty()
                    val existingOutingIds = existingLinks.map { it.outingId }.toSet()

                    val incomingLinks = mutableListOf<PlaceVisitLink>()
                    for (i in 0 until visitLinksArr.length()) {
                        val vo = visitLinksArr.optJSONObject(i) ?: continue
                        val oId = vo.optString("outingId").takeIf(String::isNotBlank) ?: continue
                        val pId = vo.optString("placeId").takeIf { it.isNotBlank() && it != "null" }
                        val pendingAt = if (vo.has("pendingUpdatedAt") && !vo.isNull("pendingUpdatedAt")) vo.optLong("pendingUpdatedAt") else null
                        incomingLinks.add(PlaceVisitLink(oId, pId, pendingAt))
                    }

                    val finalLinks = if (mode == BackupRestoreMode.FULL_REPLACE) {
                        incomingLinks
                    } else {
                        existingLinks + incomingLinks.filter { it.outingId !in existingOutingIds }
                    }
                    val prefs = context.applicationContext.getSharedPreferences(PlaceVisitStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
                    val editor = prefs.edit()
                    if (mode == BackupRestoreMode.FULL_REPLACE) {
                        prefs.all.keys.filter { it.startsWith("link_v1:") }.forEach { editor.remove(it) }
                    }
                    finalLinks.forEach { link ->
                        if (link.pendingUpdatedAt == null) {
                            if (link.placeId != null) {
                                editor.putString("link_v1:${link.outingId}:active", link.placeId)
                            }
                        } else {
                            editor.putLong("link_v1:${link.outingId}:pendingAt", link.pendingUpdatedAt)
                            link.placeId?.let { editor.putString("link_v1:${link.outingId}:pendingPlace", it) }
                        }
                    }
                    editor.commitRestoreSetting(warnings, "связи выездов и мест")
                }
            } catch (e: Exception) {
                warnings.add("Ошибка восстановления связей: ${e.message}")
            }
        }

        val settingsJsonStr = jsonEntries["data/settings.json"]
        if (settingsJsonStr != null) {
            try {
                val settingsObj = JSONObject(settingsJsonStr)
                val localStoreObj = settingsObj.optJSONObject("stores")?.optJSONObject("dikora_local")
                if (localStoreObj != null) {
                    val localStore = LocalStore(context)
                    if (localStoreObj.has("dark_theme")) {
                        val darkThemeVal = localStoreObj.optJSONObject("dark_theme")?.optString("value")
                            ?: localStoreObj.optString("dark_theme")
                        if (darkThemeVal.isNotBlank() && darkThemeVal != "null") {
                            localStore.isDarkTheme = darkThemeVal.toBoolean()
                        }
                    }
                    if (localStoreObj.has("welcome_complete")) {
                        val welcomeVal = localStoreObj.optJSONObject("welcome_complete")?.optString("value")
                            ?: localStoreObj.optString("welcome_complete")
                        if (welcomeVal.isNotBlank() && welcomeVal != "null") {
                            localStore.hasCompletedWelcome = welcomeVal.toBoolean()
                        }
                    }
                }
            } catch (e: Exception) {
                warnings.add("Ошибка восстановления настроек: ${e.message}")
            }
        }

        val totalRestored = placesCount + gearItemsCount + gearKitsCount + plansCount +
                            outingsCount + eventsCount + photosCount + weatherLocationsCount +
                            weatherObservationsCount + safetyPlansCount + safetyContactsCount +
                            communityDraftsCount + aiConversationsCount + knowledgeRecordsCount

        val executionStatus = when {
            warnings.isNotEmpty() -> BackupRestoreExecutionStatus.PARTIAL
            else -> BackupRestoreExecutionStatus.SUCCESS
        }

        return BackupRestoreOutcome(
            status = executionStatus,
            mode = mode,
            preRestoreBackupPath = safetyBackupPath,
            placesRestored = placesCount,
            gearItemsRestored = gearItemsCount,
            gearKitsRestored = gearKitsCount,
            plannerPlansRestored = plansCount,
            journalOutingsRestored = outingsCount,
            journalEventsRestored = eventsCount,
            photosRestored = photosCount,
            weatherLocationsRestored = weatherLocationsCount,
            weatherObservationsRestored = weatherObservationsCount,
            safetyPlansRestored = safetyPlansCount,
            safetyContactsRestored = safetyContactsCount,
            communityDraftsRestored = communityDraftsCount,
            aiConversationsRestored = aiConversationsCount,
            knowledgeRecordsRestored = knowledgeRecordsCount,
            warnings = warnings
        )
    }

    fun validate(input: InputStream, checkCancellation: () -> Unit = {}): BackupValidationReport {
        val audit = ZipSecurityAuditor.audit(input, checkCancellation)
        if (!audit.success) {
            return invalid(
                audit.errors.firstOrNull() ?: "Архив повреждён или не соответствует формату.",
                archiveStructure = audit.archiveStructureStatus,
                crcIntegrity = audit.crcStatus,
                resourceLimits = audit.limitsStatus,
                mediaValidation = audit.mediaStatus
            )
        }
        val actual = audit.entries
        val totalBytes = audit.totalCompressedBytes
        val photoCount = actual.values.count { it.name.startsWith("media/photos/") }
        val root = audit.manifestJson ?: return invalid("В архиве отсутствует manifest.json.", dataContract = BackupVerificationStatus.INVALID)
        if (root.optString("format") != FORMAT_ID) return invalid("Неизвестный формат DIKORA Backup.", dataContract = BackupVerificationStatus.INVALID)
        if (root.optString("backupId").isBlank() || root.optString("createdAt").isBlank() || root.optString("appVersion").isBlank()) {
            return invalid("Manifest misses archive identity, creation time, or app version.", dataContract = BackupVerificationStatus.INVALID)
        }
        val createdAt = root.optString("createdAt")
        if (!isValidIsoTimestamp(createdAt)) {
            return invalid("Manifest createdAt не соответствует стандарту ISO-8601 или выходит за диапазон 1970..2100: $createdAt", dataContract = BackupVerificationStatus.INVALID)
        }
        val minimumReader = ru.dikora.app.data.core.StoredNumbers.exactInt(root.opt("minimumReaderVersion"))
            ?: return invalid("Manifest reader compatibility version is invalid.", dataContract = BackupVerificationStatus.INVALID)
        if (minimumReader > MIN_READER_VERSION) return BackupValidationReport(
            BackupValidationStatus.UNSUPPORTED_VERSION,
            backupId = root.optString("backupId"), createdAt = root.optString("createdAt"),
            errors = listOf("Архиву требуется читатель версии $minimumReader."),
            archiveCompleteness = PortableDataStatus.UNSUPPORTED,
            dataContract = BackupVerificationStatus.INVALID,
            overallVerification = BackupVerificationStatus.INVALID,
            restoreReadiness = BackupRestoreReadiness.UNSUPPORTED
        )
        if (minimumReader < 1) return invalid("Manifest reader compatibility version is invalid.", dataContract = BackupVerificationStatus.INVALID)
        val version = ru.dikora.app.data.core.StoredNumbers.exactInt(root.opt("formatVersion"))
            ?: return invalid("Manifest format version is invalid.", dataContract = BackupVerificationStatus.INVALID)
        if (version > FORMAT_VERSION) return BackupValidationReport(
            BackupValidationStatus.UNSUPPORTED_VERSION,
            backupId = root.optString("backupId").takeIf(String::isNotBlank),
            errors = listOf("Версия архива $version новее поддерживаемой $FORMAT_VERSION."),
            archiveCompleteness = PortableDataStatus.UNSUPPORTED,
            dataContract = BackupVerificationStatus.INVALID,
            overallVerification = BackupVerificationStatus.INVALID,
            restoreReadiness = BackupRestoreReadiness.UNSUPPORTED
        )
        if (version !in setOf(1, FORMAT_VERSION)) return invalid("Версия архива не поддерживается.", dataContract = BackupVerificationStatus.INVALID)
        val listed: List<BackupEntryDigest> = try {
            val array = root.optJSONArray("files") ?: throw JSONException("Manifest lacks files list.")
            buildList<BackupEntryDigest> {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: throw JSONException("Malformed manifest file record #$i.")
                    val path = item.optString("path")
                    val size = ru.dikora.app.data.core.StoredNumbers.exactLong(item.opt("size"))
                        ?: throw JSONException("Invalid manifest file size.")
                    val hash = item.optString("sha256")
                    if (!isSafeArchivePath(path) || path == "manifest.json") throw JSONException("Unsafe manifest path.")
                    if (size < 0 || size > MAX_ENTRY_BYTES || !SHA256_REGEX.matches(hash) || item.optString("module").isBlank()) {
                        throw JSONException("Invalid manifest file metadata.")
                    }
                    if (any { it.path == path }) throw JSONException("Duplicate path in manifest.")
                    add(BackupEntryDigest(
                        path, item.optString("module"), size, hash,
                        item.optString("mimeType").takeIf { it != "null" && it.isNotBlank() },
                        item.optString("ownerRecordId").takeIf { it != "null" && it.isNotBlank() },
                        item.optString("mediaId").takeIf { it != "null" && it.isNotBlank() },
                        item.optString("mediaKind").takeIf { it != "null" && it.isNotBlank() }
                    ))
                }
            }
        } catch (error: Exception) { return invalid("Manifest files list is invalid: ${error.message}", dataContract = BackupVerificationStatus.INVALID) }

        // Check duplicate mediaId in manifest files
        val manifestMediaIds = mutableSetOf<String>()
        for (f in listed) {
            f.mediaId?.let { mId ->
                if (!manifestMediaIds.add(mId)) {
                    return invalid("Обнаружен дублирующийся mediaId в манифесте: $mId", dataContract = BackupVerificationStatus.INVALID)
                }
            }
        }

        val actualFiles = actual.filterKeys { it != "manifest.json" }
        if (listed.size != actualFiles.size || listed.any { declared ->
                val seen = actualFiles[declared.path]
                seen == null || seen.uncompressedSize != declared.size || !seen.sha256.equals(declared.sha256, ignoreCase = true) ||
                    !SHA256_REGEX.matches(declared.sha256) || (declared.mimeType != null && seen.mimeType != null && declared.mimeType != seen.mimeType)
            }) return invalid("Набор файлов, размеры или SHA-256 не совпадают с manifest.", sha256Integrity = BackupVerificationStatus.INVALID)
        val dataPaths = setOf("data/journal.json", "data/map.json", "data/gear.json", "data/planner.json", "data/knowledge.json", "data/weather.json", "data/safety.json", "data/community.json", "data/intelligence.json", "data/relationships.json", "data/settings.json")
        if (!dataPaths.all(actual::containsKey)) return invalid("В архиве отсутствуют обязательные данные одного или нескольких модулей.", dataContract = BackupVerificationStatus.INVALID)
        if (version >= 2 && actual[PORTABLE_CONTRACT_PATH]?.jsonBytes == null) return invalid("Manifest v2 requires the portable-data contract entry.", dataContract = BackupVerificationStatus.INVALID)
        val pathModules = mapOf(
            "data/journal.json" to "JOURNAL", "data/map.json" to "MAP", "data/gear.json" to "GEAR",
            "data/planner.json" to "PLANNER", "data/knowledge.json" to "KNOWLEDGE", "data/weather.json" to "WEATHER",
            "data/safety.json" to "SAFETY", "data/community.json" to "COMMUNITY", "data/intelligence.json" to "INTELLIGENCE",
            "data/relationships.json" to "RELATIONSHIPS", "data/settings.json" to "SETTINGS",
            PORTABLE_CONTRACT_PATH to "CONTRACT"
        )
        if (listed.any { entry -> pathModules[entry.path]?.let { entry.module != it } == true }) {
            return invalid("Manifest module does not match a required data path.", dataContract = BackupVerificationStatus.INVALID)
        }
        val parsedData = linkedMapOf<String, JSONObject>()
        var unsupportedPayloadSchema: String? = null
        try {
            dataPaths.forEach { path ->
                val bytes = actual[path]?.jsonBytes ?: throw JSONException("Missing JSON payload $path")
                require(bytes.size <= MAX_JSON_BYTES)
                val payload = JSONObject(bytes.toString(Charsets.UTF_8))
                validateJsonNesting(payload)
                val schemaVersion = ru.dikora.app.data.core.StoredNumbers.exactInt(payload.opt("schemaVersion"))
                    ?: throw JSONException("Invalid module payload schema in $path")
                if (schemaVersion > 1) unsupportedPayloadSchema = "$path:$schemaVersion"
                else if (schemaVersion != 1) throw JSONException("Invalid module payload schema in $path")
                parsedData[path] = payload
            }
        } catch (error: Exception) { return invalid("JSON данных повреждён: ${error.message}", dataContract = BackupVerificationStatus.INVALID) }
        unsupportedPayloadSchema?.let { return BackupValidationReport(BackupValidationStatus.UNSUPPORTED_VERSION,
            backupId = root.optString("backupId"), createdAt = root.optString("createdAt"), errors = listOf("Unsupported module schema: $it"),
            archiveCompleteness = PortableDataStatus.UNSUPPORTED, dataContract = BackupVerificationStatus.INVALID,
            overallVerification = BackupVerificationStatus.INVALID, restoreReadiness = BackupRestoreReadiness.UNSUPPORTED) }
        val modules = try { parseModules(root) } catch (error: Exception) {
            return invalid("Manifest module metadata is invalid: ${error.message}", dataContract = BackupVerificationStatus.INVALID)
        }
        val requiredModules = setOf("JOURNAL", "MAP", "GEAR", "PLANNER", "KNOWLEDGE", "WEATHER", "SAFETY", "COMMUNITY", "INTELLIGENCE", "RELATIONSHIPS", "SETTINGS")
        if (modules.any { it.schemaVersion > 1 }) return BackupValidationReport(BackupValidationStatus.UNSUPPORTED_VERSION,
            backupId = root.optString("backupId"), createdAt = root.optString("createdAt"), errors = listOf("A module schema is newer than this reader supports."),
            archiveCompleteness = PortableDataStatus.UNSUPPORTED, dataContract = BackupVerificationStatus.INVALID,
            overallVerification = BackupVerificationStatus.INVALID, restoreReadiness = BackupRestoreReadiness.UNSUPPORTED)
        if (modules.size != requiredModules.size || modules.map { it.id }.toSet() != requiredModules || modules.any { it.schemaVersion != 1 || it.recordCount < 0 }) {
            return invalid("Manifest module list or schema version is invalid/incomplete.", dataContract = BackupVerificationStatus.INVALID)
        }
        val badCounts = try { modules.any { module -> module.recordCount != countRecords(module.id, parsedData) } }
        catch (error: Exception) { return invalid("Module payload counts cannot be read: ${error.message}", dataContract = BackupVerificationStatus.INVALID) }
        if (badCounts) return invalid("Manifest record counts do not match the module payloads.", dataContract = BackupVerificationStatus.INVALID)
        val ownerIds = try {
            mapOf(
                "JOURNAL" to idsFromArray(parsedData.getValue("data/journal.json"), "outings"),
                "MAP" to idsFromStoredJson(parsedData.getValue("data/map.json"), "dikora_local", "saved_places", "id"),
                "GEAR" to idsFromStoredJson(parsedData.getValue("data/gear.json"), "dikora_gear", "snapshot_v1", "id", "items"),
                "WEATHER" to idsFromStoredJson(parsedData.getValue("data/weather.json"), "dikora_weather", "weather_v1", "id", "observations"),
                "COMMUNITY" to communityIds(parsedData.getValue("data/community.json")),
                "MAP_OFFLINE" to idsFromArray(parsedData.getValue("data/map.json"), "offlineMaps")
            )
        } catch (error: Exception) { return invalid("Media owners cannot be validated: ${error.message}", mediaValidation = BackupVerificationStatus.INVALID) }
        for (declared in listed) {
            if (declared.path.startsWith("media/photos/")) {
                val pathParts = declared.path.split('/')
                val imageExtension = pathParts.lastOrNull()?.substringAfterLast('.', "")?.lowercase()
                if (declared.mediaKind != "photo" || declared.ownerRecordId.isNullOrBlank() || declared.mediaId.isNullOrBlank() ||
                    declared.module !in setOf("JOURNAL", "MAP", "GEAR", "WEATHER", "COMMUNITY") ||
                    pathParts.size != 5 || pathParts.getOrNull(2)?.uppercase() != declared.module ||
                    pathParts.getOrNull(3) != declared.ownerRecordId?.let(::stableSegment) ||
                    pathParts.getOrNull(4)?.substringBeforeLast('.') != declared.mediaId?.let(::stableSegment) ||
                    imageExtension !in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "tif", "tiff", "heic", "heif", "avif") ||
                    declared.mimeType !in SUPPORTED_IMAGE_MIME_TYPES ||
                    ownerIds[declared.module]?.contains(declared.ownerRecordId) != true) {
                    return invalid("Фото не имеет корректного владельца, стабильного media ID или MIME metadata: ${declared.path}", mediaValidation = BackupVerificationStatus.INVALID)
                }
            } else if (declared.path.startsWith("media/offline-maps/")) {
                if (declared.mediaKind != "offline-map" || declared.module != "MAP_OFFLINE" ||
                    declared.path != "media/offline-maps/${declared.ownerRecordId}.map" ||
                    ownerIds["MAP_OFFLINE"]?.contains(declared.ownerRecordId) != true || declared.mimeType != MAP_MIME) {
                    return invalid("Offline map entry has no matching catalog owner: ${declared.path}", mediaValidation = BackupVerificationStatus.INVALID)
                }
            } else if (declared.path !in dataPaths && !(version >= 2 && declared.path == PORTABLE_CONTRACT_PATH && declared.module == "CONTRACT")) {
                return invalid("Unexpected path in backup: ${declared.path}", dataContract = BackupVerificationStatus.INVALID)
            }
        }
        var portableSnapshot: PortableDataSnapshot? = null
        if (version >= 2) {
            val contractRoot = try {
                val rootObj = JSONObject(requireNotNull(actual[PORTABLE_CONTRACT_PATH]?.jsonBytes).toString(Charsets.UTF_8))
                validateJsonNesting(rootObj)
                rootObj
            } catch (error: Exception) { return invalid("Portable contract JSON is invalid: ${error.message}", dataContract = BackupVerificationStatus.INVALID) }
            val contractSchema = ru.dikora.app.data.core.StoredNumbers.exactInt(contractRoot.opt("schemaVersion"))
                ?: return invalid("Portable contract schema is invalid.", dataContract = BackupVerificationStatus.INVALID)
            if (contractSchema > PortableDataContractBuilder.PORTABLE_CONTRACT_SCHEMA) return BackupValidationReport(
                BackupValidationStatus.UNSUPPORTED_VERSION, backupId = root.optString("backupId"), createdAt = root.optString("createdAt"),
                errors = listOf("Portable data contract schema $contractSchema is newer than this reader supports."),
                archiveCompleteness = PortableDataStatus.UNSUPPORTED,
                dataContract = BackupVerificationStatus.INVALID,
                overallVerification = BackupVerificationStatus.INVALID,
                restoreReadiness = BackupRestoreReadiness.UNSUPPORTED
            )
            portableSnapshot = try { PortableDataContractBuilder.parse(contractRoot) }
                catch (error: Exception) { return invalid("Portable contract schema is invalid: ${error.message}", dataContract = BackupVerificationStatus.INVALID) }
            if (portableSnapshot.modules.any { it.schemaVersion > 1 } || portableSnapshot.records.any { it.schemaVersion > 1 }) {
                return BackupValidationReport(BackupValidationStatus.UNSUPPORTED_VERSION, backupId = root.optString("backupId"),
                    createdAt = root.optString("createdAt"), errors = listOf("A portable module or record schema is newer than this reader supports."),
                    archiveCompleteness = PortableDataStatus.UNSUPPORTED,
                    dataContract = BackupVerificationStatus.INVALID,
                    overallVerification = BackupVerificationStatus.INVALID,
                    restoreReadiness = BackupRestoreReadiness.UNSUPPORTED)
            }
            val recordKeys = mutableSetOf<Pair<String, String>>()
            for (rec in portableSnapshot.records) {
                if (!recordKeys.add(rec.module to rec.stableId)) {
                    return invalid("Обнаружен дублирующийся stable ID в portable записях: ${rec.module}:${rec.stableId}", dataContract = BackupVerificationStatus.INVALID)
                }
            }
            val contractErrors = PortableDataContractValidator.validate(portableSnapshot, actual.keys)
            if (contractErrors.isNotEmpty()) return invalid("Portable contract failed validation: ${contractErrors.joinToString("; ")}", dataContract = BackupVerificationStatus.INVALID)
            val recalculatedRelationships = PortableRelationshipValidator.validate(portableSnapshot.records, portableSnapshot.relationships)
            if (recalculatedRelationships != portableSnapshot.relationships) return invalid("Relationship statuses do not match the portable record graph.", relationshipValidation = BackupVerificationStatus.INVALID)
            val expectedStatus = root.optString("exportStatus")
            if (expectedStatus != portableSnapshot.status.name) return invalid("Manifest export status disagrees with portable contract.", dataContract = BackupVerificationStatus.INVALID)
            val completeValue = root.opt("complete")
            if (completeValue !is Boolean || completeValue != (portableSnapshot.status == PortableDataStatus.COMPLETE)) {
                return invalid("Manifest COMPLETE flag is missing or contradicts module export statuses.", dataContract = BackupVerificationStatus.INVALID)
            }
            if (portableSnapshot.status == PortableDataStatus.INVALID) return invalid("Manifest marks the portable export INVALID.", dataContract = BackupVerificationStatus.INVALID)
            val manifestModules = root.optJSONArray("modules") ?: return invalid("Manifest v2 lacks module statuses.", dataContract = BackupVerificationStatus.INVALID)
            val manifestModuleRows = (0 until manifestModules.length()).mapNotNull { manifestModules.optJSONObject(it) }
            val manifestStatusByModule = manifestModuleRows.mapNotNull { row -> row.optString("id").takeIf(String::isNotBlank)?.let { it to row.optString("exportStatus") } }.toMap()
            if (manifestModuleRows.size != modules.size || manifestStatusByModule.size != manifestModuleRows.size ||
                manifestModuleRows.any { row -> runCatching { PortableDataStatus.valueOf(row.optString("exportStatus")) }.isFailure }) {
                return invalid("Manifest v2 module export status list is malformed.", dataContract = BackupVerificationStatus.INVALID)
            }
            if (root.optInt("portableRecordCount", -1) != portableSnapshot.records.size ||
                root.optInt("relationshipCount", -1) != portableSnapshot.relationships.size) {
                return invalid("Manifest portable record/relationship counts disagree with the contract.", dataContract = BackupVerificationStatus.INVALID)
            }
            if (root.optBoolean("complete", false) && manifestModuleRows.any { it.optString("exportStatus") != PortableDataStatus.COMPLETE.name }) {
                return invalid("Archive cannot be COMPLETE while any manifest module is incomplete.", dataContract = BackupVerificationStatus.INVALID)
            }
            if (portableSnapshot.modules.any { manifestStatusByModule[it.module] != it.status.name }) {
                return invalid("Per-module export statuses disagree with portable contract.", dataContract = BackupVerificationStatus.INVALID)
            }
            try {
                val manifestIds = manifestModuleRows.associate { module ->
                    val id = module.optString("id").takeIf(String::isNotBlank) ?: throw JSONException("Blank module ID.")
                    val stableIds = module.optJSONArray("stableIds") ?: throw JSONException("Missing stable-ID list for $id.")
                    val idSet = mutableSetOf<String>()
                    val values = (0 until stableIds.length()).map { index ->
                        val v = stableIds.optString(index).takeIf(String::isNotBlank) ?: throw JSONException("Blank stable ID in $id.")
                        if (!idSet.add(v)) throw JSONException("Duplicate stable ID in manifest module $id: $v")
                        v
                    }
                    if (module.optInt("portableRecordCount", -1) != values.size) throw JSONException("Invalid portable stable-ID count for $id.")
                    id to values
                }
                if (manifestIds.size != manifestModuleRows.size || portableSnapshot.modules.any { manifestIds[it.module] != it.stableIds }) {
                    return invalid("Manifest stable IDs do not match portable records for every module.", dataContract = BackupVerificationStatus.INVALID)
                }
            } catch (error: Exception) { return invalid("Manifest stable-ID summaries are invalid: ${error.message}", dataContract = BackupVerificationStatus.INVALID) }
            if (portableSnapshot.modules.any { it.status == PortableDataStatus.INVALID || it.status == PortableDataStatus.UNSUPPORTED }) {
                return BackupValidationReport(BackupValidationStatus.VALID_WITH_WARNINGS, backupId = root.optString("backupId"),
                    createdAt = root.optString("createdAt"), modules = modules, entryCount = actual.size, totalBytes = totalBytes,
                    photoCount = photoCount, warnings = listOf("One or more required modules are not fully supported."),
                    archiveCompleteness = PortableDataStatus.UNSUPPORTED, portableLimitations = portableSnapshot.limitations,
                    portableRecordCount = portableSnapshot.records.size, relationshipCount = portableSnapshot.relationships.size,
                    dataContract = BackupVerificationStatus.PARTIAL, overallVerification = BackupVerificationStatus.PARTIAL)
            }
            val mediaPaths: Map<String, BackupEntryDigest> = listed.filter { it.path.startsWith("media/") }.associateBy { it.path }
            val contractMediaPaths = portableSnapshot.media.flatMap { listOf(it.archivePath) + it.duplicatePaths }.toSet()
            if (contractMediaPaths != mediaPaths.keys) return invalid("Portable media manifest does not describe the exact archive media set.", mediaValidation = BackupVerificationStatus.INVALID)
            for (media in portableSnapshot.media) {
                val declared = mediaPaths[media.archivePath] ?: return invalid("Portable media manifest references an unlisted entry: ${media.archivePath}", mediaValidation = BackupVerificationStatus.INVALID)
                val seen = actual[media.archivePath] ?: return invalid("Portable media entry is missing: ${media.archivePath}", mediaValidation = BackupVerificationStatus.INVALID)
                if (declared.size != media.byteSize || declared.sha256 != media.sha256 || seen.sha256 != media.sha256 || declared.mimeType != media.mimeType) {
                    return invalid("Portable media metadata does not match archive bytes: ${media.archivePath}", mediaValidation = BackupVerificationStatus.INVALID)
                }
                for (duplicate in media.duplicatePaths) if (actual[duplicate]?.sha256 != media.sha256) return invalid("Duplicate media content differs: $duplicate", mediaValidation = BackupVerificationStatus.INVALID)
            }
            if (portableSnapshot.media.any { it.verificationStatus != PortableMediaVerificationStatus.VERIFIED }) return invalid("Portable media manifest includes unverified content.", mediaValidation = BackupVerificationStatus.INVALID)
        }
        val warnings = root.optJSONArray("warnings")?.let { array -> (0 until array.length()).mapNotNull { array.optString(it).takeIf(String::isNotBlank) } }.orEmpty()
        val completeness = portableSnapshot?.status ?: if (root.optBoolean("complete", false)) PortableDataStatus.COMPLETE else PortableDataStatus.PARTIAL
        val manifestConsistency = root.optString("consistency").takeIf(String::isNotBlank)?.let {
            when (it) {
                "independent-store-best-effort" -> BackupConsistencyStatus.BEST_EFFORT
                else -> runCatching { BackupConsistencyStatus.valueOf(it) }.getOrDefault(BackupConsistencyStatus.UNKNOWN)
            }
        } ?: BackupConsistencyStatus.BEST_EFFORT
        val manifestCoverage = root.optString("coverage").takeIf(String::isNotBlank)?.let {
            runCatching { PortableDataStatus.valueOf(it) }.getOrDefault(completeness)
        } ?: completeness
        val complete = completeness == PortableDataStatus.COMPLETE && manifestConsistency == BackupConsistencyStatus.CONSISTENT && root.optBoolean("complete", false)
        val status = if (complete && warnings.isEmpty()) BackupValidationStatus.VALID else BackupValidationStatus.VALID_WITH_WARNINGS
        val mediaFinalStatus = if (audit.mediaStatus == BackupVerificationStatus.NOT_VERIFIED) BackupVerificationStatus.NOT_VERIFIED else BackupVerificationStatus.VALID
        val overallStatus = if (complete && warnings.isEmpty() && mediaFinalStatus == BackupVerificationStatus.VALID) BackupVerificationStatus.VALID else BackupVerificationStatus.PARTIAL

        val computedReadiness = if (status == BackupValidationStatus.INVALID) {
            BackupRestoreReadiness.BLOCKED
        } else if (status == BackupValidationStatus.UNSUPPORTED_VERSION || version != FORMAT_VERSION) {
            BackupRestoreReadiness.UNSUPPORTED
        } else {
            // Option 2: restoration is fail-closed blocked at domain/data layer for user data safety
            BackupRestoreReadiness.BLOCKED
        }

        return BackupValidationReport(
            status = status,
            backupId = root.optString("backupId").takeIf(String::isNotBlank),
            createdAt = root.optString("createdAt").takeIf(String::isNotBlank),
            modules = modules,
            entryCount = actual.size,
            totalBytes = totalBytes,
            photoCount = photoCount,
            warnings = warnings + if (!complete) listOf("Архив помечен как PARTIAL/best-effort; полное восстановление недоступно.") else emptyList(),
            archiveCompleteness = completeness,
            portableLimitations = portableSnapshot?.limitations.orEmpty(),
            portableRecordCount = portableSnapshot?.records?.size,
            relationshipCount = portableSnapshot?.relationships?.size,
            coverage = manifestCoverage,
            consistency = manifestConsistency,
            integrity = BackupIntegrityStatus.VALID,
            formatCompatibility = if (version == FORMAT_VERSION) BackupFormatCompatibility.SUPPORTED else BackupFormatCompatibility.PARTIALLY_SUPPORTED,
            relationshipIntegrity = BackupRelationshipIntegrity.VALID,
            restoreReadiness = computedReadiness,
            archiveStructure = BackupVerificationStatus.VALID,
            crcIntegrity = BackupVerificationStatus.VALID,
            sha256Integrity = BackupVerificationStatus.VALID,
            mediaValidation = mediaFinalStatus,
            dataContract = BackupVerificationStatus.VALID,
            relationshipValidation = BackupVerificationStatus.VALID,
            resourceLimits = BackupVerificationStatus.VALID,
            overallVerification = overallStatus
        )
    }

    private fun manifestJson(plan: BackupPlan, files: List<BackupEntryDigest>, portable: PortableDataSnapshot): JSONObject = JSONObject()
        .put("format", FORMAT_ID)
        .put("formatVersion", FORMAT_VERSION)
        .put("minimumReaderVersion", MIN_READER_VERSION)
        .put("appVersion", APP_VERSION)
        .put("backupId", plan.backupId)
        .put("createdAt", plan.createdAt)
        .put("consistency", plan.consistency.name)
        .put("coverage", plan.coverage.name)
        .put("integrity", plan.integrity.name)
        .put("complete", portable.status == PortableDataStatus.COMPLETE && plan.consistency == BackupConsistencyStatus.CONSISTENT)
        .put("exportStatus", portable.status.name)
        .put("portableRecordCount", portable.records.size)
        .put("relationshipCount", portable.relationships.size)
        .put("portableContractPath", PORTABLE_CONTRACT_PATH)
        .put("restoreLimitations", JSONArray().apply { portable.limitations.forEach { put(it) } })
        .put("sourceFingerprints", JSONObject().apply { plan.sourceFingerprints.forEach { (k, v) -> put(k, v) } })
        .put("changedSources", JSONArray().apply { plan.changedSources.forEach { put(it) } })
        .put("modules", JSONArray().apply { plan.modules.forEach { module ->
            val normalized = portable.modules.singleOrNull { it.module == module.id }
            put(JSONObject().put("id", module.id).put("schemaVersion", module.schemaVersion).put("recordCount", module.recordCount)
                .put("exportStatus", normalized?.status?.name ?: PortableDataStatus.PARTIAL.name)
                .put("coverage", (normalized?.status ?: PortableDataStatus.PARTIAL).name)
                .put("consistency", plan.consistency.name)
                .put("portableRecordCount", normalized?.recordCount ?: 0)
                .put("stableIds", JSONArray(normalized?.stableIds.orEmpty()))
                .put("limitations", JSONArray(normalized?.limitations.orEmpty())))
        } })
        .put("files", JSONArray().apply { files.forEach { put(it.toJson()) } })
        .put("warnings", JSONArray().apply { (plan.warnings + portable.limitations).distinct().forEach { put(it) } })

    private suspend fun validateReadableStores() {
        when (val result = LocalStore(context).loadPlaces()) {
            is PlaceLoadResult.Success -> Unit
            is PlaceLoadResult.Failure -> error("MAP store is unreadable: ${result.message}")
        }
        when (val result = SharedPreferencesGearStorage(context).load()) {
            is GearLoadResult.Success -> Unit
            is GearLoadResult.Failure -> error("GEAR store is unreadable: ${result.message}")
        }
        GearFavoriteStore(context).load().getOrElse { throw IllegalStateException("GEAR favorites are unreadable.", it) }
        when (val result = GearMaintenanceStore(context).load()) {
            is GearMaintenanceLoadResult.Success -> Unit
            is GearMaintenanceLoadResult.Failure -> error("GEAR maintenance is unreadable: ${result.message}")
        }
        when (val result = JournalGearRepository(SharedPreferencesJournalGearStorage(context)).loadAll()) {
            is JournalGearListResult.Success -> Unit
            is JournalGearListResult.Failure -> error("JOURNAL gear sidecar is unreadable: ${result.message}")
        }
        JournalFavoriteStore(context).load().getOrElse { throw IllegalStateException("JOURNAL favorites are unreadable.", it) }
        when (val result = PlannerRepository(SharedPreferencesPlannerStorage(context)).load()) {
            is PlannerLoadResult.Success -> Unit
            is PlannerLoadResult.Failure -> error("PLANNER store is unreadable: ${result.message}")
        }
        PlannerFavoriteStore(context).load().getOrElse { throw IllegalStateException("PLANNER favorites are unreadable.", it) }
        when (val result = PlannerGearPreparationStore(context).load()) {
            is PlannerGearPreparationLoadResult.Success -> Unit
            is PlannerGearPreparationLoadResult.Failure -> error("PLANNER preparation sidecar is unreadable: ${result.message}")
        }
        when (val result = PlannerTripLinksStore(context).load()) {
            is PlannerTripLinksLoadResult.Success -> Unit
            is PlannerTripLinksLoadResult.Failure -> error("PLANNER relationship store is unreadable: ${result.message}")
        }
        when (val result = SharedPreferencesKnowledgeCatalogStorage(context).load()) {
            is KnowledgeCatalogLoadResult.Success -> Unit
            is KnowledgeCatalogLoadResult.Failure -> error("KNOWLEDGE local catalog is unreadable: ${result.message}")
        }
        when (val result = SharedPreferencesKnowledgePersonalStorage(context).load()) {
            is KnowledgePersonalLoadResult.Success -> Unit
            is KnowledgePersonalLoadResult.Failure -> error("KNOWLEDGE personal store is unreadable: ${result.message}")
        }
        when (val result = SharedPreferencesKnowledgeCollectionStorage(context).load()) {
            is CollectionLoadResult.Success -> Unit
            is CollectionLoadResult.Failure -> error("KNOWLEDGE collection store is unreadable: ${result.message}")
        }
        KnowledgeSearchHistoryStore(context).load().getOrElse { throw IllegalStateException("KNOWLEDGE search history is unreadable.", it) }
        when (val result = SharedPreferencesWeatherStorage(context).load()) {
            is WeatherLoadResult.Success -> Unit
            is WeatherLoadResult.Failure -> error("WEATHER store is unreadable: ${result.message}")
        }
        when (val result = SharedPreferencesSafetyStorage(context).load()) {
            is SafetyLoadResult.Success -> Unit
            is SafetyLoadResult.Failure -> error("SAFETY store is unreadable: ${result.message}")
        }
        when (val result = SharedPreferencesCommunityStorage(context).load()) {
            is CommunityLoadResult.Success -> Unit
            is CommunityLoadResult.Failure -> error("COMMUNITY store is unreadable: ${result.message}")
        }
        when (val result = SharedPreferencesAiStorage(context).load()) {
            is AiLoadResult.Success -> Unit
            is AiLoadResult.Failure -> error("INTELLIGENCE store is unreadable: ${result.message}")
        }
        val readerScale = prefs("dikora_knowledge_preferences").all["reader_text_scale_percent"]
        if (readerScale != null && readerScale !is Int) error("KNOWLEDGE reader preference has an unexpected type.")
    }

    private fun countRecords(module: String, data: Map<String, JSONObject>): Int {
        fun rows(path: String, key: String): JSONArray = data.getValue(path).optJSONArray(key) ?: JSONArray()
        fun storedJson(path: String, store: String, key: String): String? = data.getValue(path)
            .optJSONObject("stores")?.optJSONObject(store)?.optJSONObject(key)?.optString("value")?.takeIf(String::isNotBlank)
        return when (module) {
            "JOURNAL" -> {
                val journal = data.getValue("data/journal.json")
                val sidecars = journal.optJSONObject("sidecars")
                val gearRows = sidecars?.optJSONObject("dikora_journal_gear")?.optJSONObject("outing_gear_v1")?.optString("value")
                    ?.takeIf { it.isNotBlank() && it != "null" }?.let { rawObject(it)?.optJSONArray("outings")?.length() } ?: 0
                val favorites = sidecars?.optJSONObject("dikora_journal_preferences")?.optJSONObject("favorite_outing_ids_v1")?.optString("value")
                    ?.takeIf { it.isNotBlank() && it != "null" }?.let { rawArray(it)?.length() } ?: 0
                val legacy = journal.optJSONObject("legacyStores")?.optJSONObject("journal_entries")?.optString("value")
                    ?.takeIf { it.isNotBlank() && it != "null" }?.let { rawArray(it)?.length() } ?: 0
                rows("data/journal.json", "outings").length() + rows("data/journal.json", "events").length() +
                    rows("data/journal.json", "photos").length() + gearRows + favorites + legacy
            }
            "MAP" -> {
                val placesRaw = storedJson("data/map.json", "dikora_local", "saved_places")
                val places = placesRaw?.let(::JSONArray)?.length() ?: 0
                places + rows("data/map.json", "offlineMaps").length()
            }
            "GEAR" -> {
                val snapshot = storedJson("data/gear.json", "dikora_gear", "snapshot_v1")?.let(::JSONObject)
                val maintenance = storedJson("data/gear.json", "dikora_gear_maintenance", "events_v1")?.let(::JSONArray)
                val favorites = storedJson("data/gear.json", "dikora_gear", "favorite_item_ids_v1")?.let(::JSONArray)?.length() ?: 0
                (snapshot?.optJSONArray("items")?.length() ?: 0) + (snapshot?.optJSONArray("kits")?.length() ?: 0) +
                    (maintenance?.length() ?: 0) + favorites
            }
            "PLANNER" -> {
                val plans = storedJson("data/planner.json", "dikora_planner", "plans_v1")?.let(::JSONArray) ?: JSONArray()
                val checklistCount = (0 until plans.length()).sumOf { plans.optJSONObject(it)?.optJSONArray("checklist")?.length() ?: 0 }
                val favorites = storedJson("data/planner.json", "dikora_planner_favorites", "favorite_plan_ids_v1")?.let(::JSONArray)?.length() ?: 0
                val preparation = storedJson("data/planner.json", "dikora_planner_gear_prep", "item_states_v1")?.let(::JSONArray)?.length() ?: 0
                plans.length() + checklistCount + favorites + preparation
            }
            "KNOWLEDGE" -> {
                val personal = storedJson("data/knowledge.json", "dikora_knowledge_personal", "personal_v1")?.let(::JSONArray)?.length() ?: 0
                val collections = storedJson("data/knowledge.json", "dikora_knowledge_collections", "collections_v1")?.let(::JSONObject)?.optJSONArray("collections")?.length() ?: 0
                val searches = storedJson("data/knowledge.json", "dikora_knowledge_search", "queries_v1")?.let(::JSONArray)?.length() ?: 0
                val catalog = storedJson("data/knowledge.json", "dikora_knowledge_catalog", "catalog_v1")?.let(::JSONObject)
                val catalogCount = (catalog?.optJSONArray("articles")?.length() ?: 0) + if (catalog == null) 0 else 1
                val readerPreferenceCount = data.getValue("data/knowledge.json").optJSONObject("stores")?.optJSONObject("dikora_knowledge_preferences")?.length() ?: 0
                personal + collections + searches + catalogCount + readerPreferenceCount
            }
            "WEATHER" -> {
                val weather = storedJson("data/weather.json", "dikora_weather", "weather_v1")?.let(::JSONObject)
                (weather?.optJSONArray("locations")?.length() ?: 0) + (weather?.optJSONArray("observations")?.length() ?: 0) +
                    (weather?.optJSONArray("forecasts")?.length() ?: 0)
            }
            "SAFETY" -> {
                val safety = storedJson("data/safety.json", "dikora_safety", "safety_v1")?.let(::JSONObject)
                val groups = safety?.optJSONArray("checklists") ?: JSONArray()
                (safety?.optJSONArray("plans")?.length() ?: 0) + (safety?.optJSONArray("contacts")?.length() ?: 0) +
                    groups.length() + (0 until groups.length()).sumOf { groups.optJSONObject(it)?.optJSONArray("items")?.length() ?: 0 }
            }
            "COMMUNITY" -> {
                val community = storedJson("data/community.json", "dikora_community", "community_v1")?.let(::JSONObject)
                (community?.optJSONArray("drafts")?.length() ?: 0) + (if (community?.optJSONObject("profile") == null) 0 else 1) +
                    (if (community?.optJSONObject("settings") == null) 0 else 1)
            }
            "INTELLIGENCE" -> {
                val ai = storedJson("data/intelligence.json", "dikora_ai", "ai_snapshot_v1")?.let(::JSONObject)
                val conversations = ai?.optJSONArray("conversations") ?: JSONArray()
                conversations.length() + (0 until conversations.length()).sumOf { conversations.optJSONObject(it)?.optJSONArray("messages")?.length() ?: 0 } +
                    (if (ai?.optJSONObject("preferences") == null) 0 else 1)
            }
            "RELATIONSHIPS" -> {
                val relationships = data.getValue("data/relationships.json")
                val placeLinks = relationships.optJSONArray("placeVisitLinks")?.length() ?: 0
                val plannerLinks = relationships.optJSONObject("plannerTripLinks")?.optJSONObject("trip_links_v1")?.optString("value")
                    ?.takeIf { it.isNotBlank() && it != "null" }?.let { rawObject(it)?.optJSONArray("links")?.length() } ?: 0
                placeLinks + plannerLinks
            }
            "SETTINGS" -> data.getValue("data/settings.json").optJSONObject("stores")?.optJSONObject("dikora_local")?.length() ?: 0
            else -> -1
        }
    }

    private fun idsFromArray(root: JSONObject, key: String): Set<String> =
        root.optJSONArray(key)?.let { rows -> buildSet {
            for (i in 0 until rows.length()) rows.optJSONObject(i)?.optString("id")?.takeIf(String::isNotBlank)?.let(::add)
        } } ?: emptySet()

    private fun idsFromStoredJson(root: JSONObject, storeName: String, prefKey: String, idField: String, arrayField: String? = null): Set<String> {
        val store = root.optJSONObject("stores")?.optJSONObject(storeName) ?: return emptySet()
        val wrapper = store.optJSONObject(prefKey) ?: return emptySet()
        val raw = wrapper.optString("value").takeIf(String::isNotBlank) ?: return emptySet()
        val rows = if (raw.trimStart().startsWith("[")) JSONArray(raw) else {
            val parsed = JSONObject(raw)
            if (arrayField == null) parsed.optJSONArray(prefKey) else parsed.optJSONArray(arrayField)
        }
        return rows?.let { values -> buildSet {
            for (i in 0 until values.length()) values.optJSONObject(i)?.optString(idField)?.takeIf(String::isNotBlank)?.let(::add)
        } } ?: emptySet()
    }

    private fun communityIds(root: JSONObject): Set<String> {
        val store = root.optJSONObject("stores")?.optJSONObject("dikora_community") ?: return emptySet()
        val wrapper = store.optJSONObject("community_v1") ?: return emptySet()
        val raw = wrapper.optString("value").takeIf(String::isNotBlank) ?: return emptySet()
        val snapshot = JSONObject(raw)
        return buildSet {
            snapshot.optJSONObject("profile")?.optString("id")?.takeIf(String::isNotBlank)?.let(::add)
            val drafts = snapshot.optJSONArray("drafts") ?: JSONArray()
            for (i in 0 until drafts.length()) drafts.optJSONObject(i)?.optString("id")?.takeIf(String::isNotBlank)?.let(::add)
        }
    }

    private fun parseModules(root: JSONObject): List<BackupModuleSummary> {
        val array = root.optJSONArray("modules") ?: return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: throw JSONException("Invalid module row.")
                val id = item.opt("id") as? String ?: throw JSONException("Invalid module ID.")
                fun exact(key: String) = ru.dikora.app.data.core.StoredNumbers.exactInt(item.opt(key))
                    ?: throw JSONException("Invalid module field $key.")
                add(BackupModuleSummary(id, exact("recordCount"), exact("schemaVersion"),
                    if (item.has("portableRecordCount")) exact("portableRecordCount") else null,
                    item.optString("exportStatus").takeIf(String::isNotBlank)?.let { runCatching { PortableDataStatus.valueOf(it) }.getOrNull() }))
            }
        }
    }

    private fun prefs(name: String): SharedPreferences = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    private fun takePrefs(
        preferences: SharedPreferences,
        exact: Set<String> = emptySet(),
        prefixes: Set<String> = emptySet()
    ): JSONObject {
        val out = JSONObject()
        preferences.all.toSortedMap().forEach { (key, value) ->
            if (key !in exact && prefixes.none { prefix -> key.startsWith(prefix) }) return@forEach
            out.put(key, typedValue(value))
        }
        return out
    }

    private fun typedValue(value: Any?): JSONObject = when (value) {
        is String -> JSONObject().put("type", "string").put("value", value)
        is Boolean -> JSONObject().put("type", "boolean").put("value", value)
        is Int -> JSONObject().put("type", "int").put("value", value)
        is Long -> JSONObject().put("type", "long").put("value", value)
        is Float -> JSONObject().put("type", "float").put("value", value.toDouble())
        is Set<*> -> JSONObject().put("type", "string-set").put("value", JSONArray().apply { value.filterIsInstance<String>().sorted().forEach { put(it) } })
        null -> JSONObject().put("type", "null").put("value", JSONObject.NULL)
        else -> throw IllegalArgumentException("Unsupported SharedPreferences value type ${value.javaClass.name}.")
    }

    private fun placeVisitJson(): JSONArray {
        val loaded = PlaceVisitStore(context).load()
        if (loaded is PlaceVisitLoadResult.Failure) throw IllegalStateException(loaded.message)
        return JSONArray().apply {
            (loaded as PlaceVisitLoadResult.Success).links.forEach { link ->
                put(JSONObject().put("outingId", link.outingId).put("placeId", link.placeId ?: JSONObject.NULL)
                    .put("pendingUpdatedAt", link.pendingUpdatedAt ?: JSONObject.NULL))
            }
        }
    }

    private fun warnAboutUnreferencedMedia(warnings: MutableList<String>, module: String, directory: File, referencedNames: Set<String>) {
        if (!directory.exists()) return
        val files = directory.listFiles()?.filter(File::isFile)
        if (files == null) {
            warnings += "$module photo directory could not be enumerated; completeness is not verified."
            return
        }
        val temporary = files.filter { it.name.endsWith(".tmp") || it.name.endsWith(".part") }
        if (temporary.isNotEmpty()) warnings += "$module photo directory contains ${temporary.size} temporary artifact(s); they were not exported."
        val unreferenced = files.filter { it !in temporary && it.name !in referencedNames }
        if (unreferenced.isNotEmpty()) warnings += "$module photo directory contains ${unreferenced.size} unreferenced file(s); no stable owner could be proven, so they were not exported."
    }

    private fun addPhoto(
        sources: MutableList<BackupSource>, module: String, mediaId: String, ownerId: String,
        originalName: String, file: File, expectedMime: String?
    ) {
        require(file.isFile && file.canRead()) { "$module photo is missing or unreadable: $originalName" }
        require(file.length() in 1L..MAX_ENTRY_BYTES) { "$module photo size is invalid or above the archive limit." }
        val prefix = file.inputStream().use { input ->
            val buffer = ByteArray(16)
            val count = input.read(buffer)
            if (count <= 0) ByteArray(0) else buffer.copyOf(count)
        }
        val detectedMime = detectImageMime(prefix) ?: throw IOException("Unsupported or invalid image content: $originalName")
        require(expectedMime == null || mimeCompatible(expectedMime, detectedMime)) { "Image MIME does not match file content: $originalName" }
        val extension = when (detectedMime) {
            "image/jpeg" -> "jpg"
            "image/png" -> "png"
            "image/webp" -> "webp"
            "image/gif" -> "gif"
            "image/bmp" -> "bmp"
            "image/tiff" -> "tif"
            "image/heic" -> "heic"
            "image/heif" -> "heif"
            "image/avif" -> "avif"
            else -> throw IOException("Unsupported image MIME: $detectedMime")
        }
        val safeModule = module.lowercase()
        val safeOwner = stableSegment(ownerId)
        val safeId = stableSegment(mediaId)
        val path = "media/photos/$safeModule/$safeOwner/$safeId.$extension"
        require(sources.none { it.path == path }) { "Duplicate media archive path: $path" }
        sources += BackupSource(path, module, file.length(), file = file, expectedMime = detectedMime,
            ownerRecordId = ownerId, mediaId = mediaId, mediaKind = "photo", localReference = originalName)
    }

    private fun addOfflineMaps(sources: MutableList<BackupSource>, filesDir: File, checkCancellation: () -> Unit): List<JSONObject> {
        val root = File(filesDir, "offline-map-catalog")
        val index = File(root, "catalog.properties")
        if (!index.exists()) return emptyList()
        val props = Properties().apply { index.inputStream().use { input -> load(input) } }
        val count = props.getProperty("count")?.toIntOrNull() ?: throw JSONException("Offline map catalog count is invalid.")
        require(count in 0..MAX_MAP_COUNT) { "Offline map catalog contains too many entries." }
        val activeId = props.getProperty("activeMapId")
        val result = mutableListOf<JSONObject>()
        for (i in 0 until count) {
            val prefix = "entry.$i."
            val id = props.getProperty(prefix + "id") ?: throw JSONException("Offline map entry $i has no ID.")
            require(runCatching { UUID.fromString(id) }.isSuccess) { "Offline map ID is invalid." }
            val displayName = props.getProperty(prefix + "name")?.takeIf(String::isNotBlank) ?: throw JSONException("Offline map entry $i has no name.")
            val declared = props.getProperty(prefix + "bytes")?.toLongOrNull()?.takeIf { it > 0L } ?: throw JSONException("Offline map size is invalid.")
            val expectedHash = props.getProperty(prefix + "sha256")?.takeIf { it.matches(SHA256_REGEX) } ?: throw JSONException("Offline map hash is invalid.")
            val file = File(root, "$id.map")
            require(file.isFile && file.canRead() && file.length() == declared) { "Offline map file is missing or changed: $displayName" }
            val actualHash = hashFile(file, checkCancellation)
            require(actualHash == expectedHash) { "Offline map catalog hash does not match file: $displayName" }
            sources += BackupSource("media/offline-maps/$id.map", "MAP_OFFLINE", file.length(), file = file,
                expectedMime = MAP_MIME, expectedSha256 = expectedHash, ownerRecordId = id, mediaId = id, mediaKind = "offline-map")
            result += JSONObject().put("id", id).put("displayName", displayName).put("byteCount", declared)
                .put("sha256", expectedHash).put("importedAt", props.getProperty(prefix + "imported")?.toLongOrNull() ?: JSONObject.NULL)
                .put("state", props.getProperty(prefix + "state") ?: OfflineMapState.CANDIDATE.name)
                .put("active", id == activeId)
        }
        return result
    }

    private fun hashFile(file: File, checkCancellation: () -> Unit): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(COPY_BUFFER_SIZE)
            while (true) {
                checkCancellation()
                val count = input.read(buffer)
                if (count < 0) break
                if (count == 0) throw IOException("Чтение файла остановилось.")
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().toHex()
    }

    private fun safeChild(directory: File, name: String): File {
        require(name.isNotBlank() && File(name).name == name && '/' !in name && '\\' !in name && name != "." && name != "..") {
            "Unsafe local media filename."
        }
        val base = directory.canonicalFile
        val child = File(directory, name).canonicalFile
        require(child.parentFile == base) { "Local media resolves outside its owned directory." }
        return child
    }

    private fun rawString(value: Any?): String? = value as? String
    private fun rawObject(value: Any?): JSONObject? = (value as? String)?.let(::JSONObject)
    private fun rawArray(value: Any?): JSONArray? = (value as? String)?.let(::JSONArray)

    private fun requiredString(value: JSONObject, key: String): String =
        value.optString(key).takeIf(String::isNotBlank) ?: throw JSONException("Required field '$key' is missing.")

    companion object {
        val globalOperationLock = Mutex()
        const val FORMAT_ID = "DIKORA_BACKUP"
        const val FORMAT_VERSION = 2
        const val PORTABLE_CONTRACT_PATH = "contract/portable-data.json"
        const val MIN_READER_VERSION = 1
        const val APP_VERSION = "1.1.0"
        const val MAX_MANIFEST_BYTES = 1L * 1024 * 1024
        const val MAX_JSON_BYTES = 32L * 1024 * 1024
        const val MAX_TOTAL_JSON_BYTES = 256L * 1024 * 1024
        const val MAX_ENTRY_BYTES = 2L * 1024 * 1024 * 1024
        const val MAX_TOTAL_BYTES = 8L * 1024 * 1024 * 1024
        const val MAX_TOTAL_UNCOMPRESSED_BYTES = 8L * 1024 * 1024 * 1024
        const val MAX_ENTRIES = 100_000
        const val MAX_MAP_COUNT = 100_000
        const val MAX_PATH_LENGTH = 255
        const val MAX_PATH_DEPTH = 10
        const val MAX_COMPRESSION_RATIO = 100.0
        const val MAX_IMAGE_WIDTH = 16384
        const val MAX_IMAGE_HEIGHT = 16384
        const val MAX_IMAGE_PIXELS = 67_108_864L
        const val MAX_JSON_DEPTH = 32
        const val MAX_STRING_LENGTH = 10 * 1024 * 1024
        private const val MAX_ROLLBACK_MEMORY_BYTES = 64L * 1024 * 1024
        const val MAX_ARCHIVE_STREAM_BYTES = 512L * 1024 * 1024
        private const val COPY_BUFFER_SIZE = 32 * 1024
        private const val MAP_MIME = "application/vnd.mapsforge.map"
        val SHA256_REGEX = Regex("[0-9a-fA-F]{64}")
        val ISO_DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(?:\\.\\d+)?(?:Z|[+-]\\d{2}:?\\d{2})?$")
        val SUPPORTED_IMAGE_MIME_TYPES = setOf(
            "image/jpeg", "image/png", "image/webp", "image/gif", "image/bmp", "image/tiff", "image/heic", "image/heif", "image/avif"
        )

        internal fun spoolBoundedStream(
            input: InputStream,
            destinationFile: File,
            maxBytes: Long = MAX_ARCHIVE_STREAM_BYTES,
            checkCancellation: (() -> Unit)? = null
        ): Long {
            val parent = destinationFile.parentFile ?: File(".")
            parent.mkdirs()
            val buffer = ByteArray(COPY_BUFFER_SIZE)
            var totalBytes = 0L
            try {
                destinationFile.outputStream().buffered().use { out ->
                    while (true) {
                        checkCancellation?.invoke()
                        val read = input.read(buffer)
                        if (read == -1) break
                        if (read == 0) throw IOException("Чтение архива остановилось.")
                        totalBytes += read
                        if (totalBytes > maxBytes) {
                            throw IllegalStateException("Размер архива ($totalBytes байт) превышает допустимый лимит ($maxBytes байт).")
                        }
                        out.write(buffer, 0, read)
                    }
                    checkCancellation?.invoke()
                    out.flush()
                }
                return totalBytes
            } catch (e: Throwable) {
                destinationFile.delete()
                throw e
            }
        }

        fun isValidIsoTimestamp(timestamp: String): Boolean {
            if (!ISO_DATE_REGEX.matches(timestamp)) return false
            val year = timestamp.substring(0, 4).toIntOrNull() ?: return false
            if (year !in 1970..2100) return false
            return try {
                // Preserve legacy timestamps without an offset, but reject impossible dates.
                val normalized = timestamp.replace(Regex("([+-]\\d{2})(\\d{2})$"), "$1:$2")
                if (normalized.endsWith("Z") || Regex("[+-]\\d{2}:\\d{2}$").containsMatchIn(normalized)) {
                    java.time.OffsetDateTime.parse(normalized, java.time.format.DateTimeFormatter.ISO_OFFSET_DATE_TIME)
                } else {
                    java.time.LocalDateTime.parse(normalized, java.time.format.DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                }
                true
            } catch (_: java.time.DateTimeException) { false }
        }

        fun validateJsonNesting(value: Any?, currentDepth: Int = 0, maxDepth: Int = MAX_JSON_DEPTH) {
            if (currentDepth > maxDepth) throw JSONException("JSON превышает допустимую глубину вложенности ($maxDepth).")
            when (value) {
                is JSONObject -> {
                    val keys = value.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        if (key.length > 1024) throw JSONException("Слишком длинное имя поля JSON: ${key.take(30)}...")
                        val child = value.get(key)
                        if (child is String && child.length > MAX_STRING_LENGTH) throw JSONException("Значение поля $key превышает лимит длины строки.")
                        validateJsonNesting(child, currentDepth + 1, maxDepth)
                    }
                }
                is JSONArray -> {
                    for (i in 0 until value.length()) {
                        val child = value.get(i)
                        if (child is String && child.length > MAX_STRING_LENGTH) throw JSONException("Элемент массива превышает лимит длины строки.")
                        validateJsonNesting(child, currentDepth + 1, maxDepth)
                    }
                }
            }
        }

        fun mimeCompatible(expected: String, detected: String): Boolean = when {
            expected == detected -> true
            expected in setOf("image/jpg", "image/jpeg") && detected == "image/jpeg" -> true
            expected in setOf("image/heic", "image/heif") && detected in setOf("image/heic", "image/heif") -> true
            expected in setOf("image/x-bmp", "image/x-ms-bmp") && detected == "image/bmp" -> true
            expected in setOf("image/tif") && detected == "image/tiff" -> true
            else -> false
        }

        fun isSafeArchivePath(path: String): Boolean {
            if (path.isBlank() || path.length > MAX_PATH_LENGTH) return false
            if (path.startsWith('/') || path.startsWith('\\') || '\\' in path || '\u0000' in path) return false
            val parts = path.split('/')
            if (parts.size > MAX_PATH_DEPTH) return false
            return parts.all { part -> part.isNotBlank() && part != "." && part != ".." && part.matches(Regex("[A-Za-z0-9._-]+")) }
        }

        fun detectImageMime(prefix: ByteArray): String? = when {
            prefix.size >= 3 && prefix[0] == 0xFF.toByte() && prefix[1] == 0xD8.toByte() && prefix[2] == 0xFF.toByte() -> "image/jpeg"
            prefix.size >= 8 && prefix.copyOfRange(0, 8).contentEquals(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)) -> "image/png"
            prefix.size >= 12 && String(prefix, 0, 4, Charsets.US_ASCII) == "RIFF" && String(prefix, 8, 4, Charsets.US_ASCII) == "WEBP" -> "image/webp"
            prefix.size >= 6 && (String(prefix, 0, 6, Charsets.US_ASCII) == "GIF87a" || String(prefix, 0, 6, Charsets.US_ASCII) == "GIF89a") -> "image/gif"
            prefix.size >= 2 && String(prefix, 0, 2, Charsets.US_ASCII) == "BM" -> "image/bmp"
            prefix.size >= 4 && ((prefix[0] == 0x49.toByte() && prefix[1] == 0x49.toByte() && prefix[2] == 0x2A.toByte() && prefix[3] == 0x00.toByte()) ||
                (prefix[0] == 0x4D.toByte() && prefix[1] == 0x4D.toByte() && prefix[2] == 0x00.toByte() && prefix[3] == 0x2A.toByte())) -> "image/tiff"
            prefix.size >= 12 && String(prefix, 4, 4, Charsets.US_ASCII) == "ftyp" -> when (String(prefix, 8, 4, Charsets.US_ASCII)) {
                "avif", "avis" -> "image/avif"
                "heic", "heix", "hevc", "hevx", "heim", "heis" -> "image/heic"
                "mif1", "msf1" -> "image/heif"
                else -> null
            }
            else -> null
        }

        fun inspectImage(prefix: ByteArray, declaredPath: String): ImageInspectionResult {
            val detectedMime = detectImageMime(prefix) ?: return ImageInspectionResult(
                BackupVerificationStatus.INVALID,
                error = "Не удалось определить сигнатуру формата изображения: $declaredPath"
            )
            return when (detectedMime) {
                "image/png" -> {
                    if (prefix.size < 24) return ImageInspectionResult(BackupVerificationStatus.INVALID, error = "Усечённый заголовок PNG: $declaredPath")
                    val width = ((prefix[16].toInt() and 0xFF) shl 24) or ((prefix[17].toInt() and 0xFF) shl 16) or ((prefix[18].toInt() and 0xFF) shl 8) or (prefix[19].toInt() and 0xFF)
                    val height = ((prefix[20].toInt() and 0xFF) shl 24) or ((prefix[21].toInt() and 0xFF) shl 16) or ((prefix[22].toInt() and 0xFF) shl 8) or (prefix[23].toInt() and 0xFF)
                    if (width <= 0 || height <= 0) ImageInspectionResult(BackupVerificationStatus.INVALID, error = "Некорректные габариты PNG ($width x $height): $declaredPath")
                    else if (width > MAX_IMAGE_WIDTH || height > MAX_IMAGE_HEIGHT || (width.toLong() * height.toLong()) > MAX_IMAGE_PIXELS) {
                        ImageInspectionResult(BackupVerificationStatus.INVALID, width, height, detectedMime, "Разрешение PNG превышает безопасные лимиты ($width x $height, pixel flood): $declaredPath")
                    } else ImageInspectionResult(BackupVerificationStatus.VALID, width, height, detectedMime)
                }
                "image/gif" -> {
                    if (prefix.size < 10) return ImageInspectionResult(BackupVerificationStatus.INVALID, error = "Усечённый заголовок GIF: $declaredPath")
                    val width = (prefix[6].toInt() and 0xFF) or ((prefix[7].toInt() and 0xFF) shl 8)
                    val height = (prefix[8].toInt() and 0xFF) or ((prefix[9].toInt() and 0xFF) shl 8)
                    if (width <= 0 || height <= 0) ImageInspectionResult(BackupVerificationStatus.INVALID, error = "Некорректные габариты GIF ($width x $height): $declaredPath")
                    else if (width > MAX_IMAGE_WIDTH || height > MAX_IMAGE_HEIGHT || (width.toLong() * height.toLong()) > MAX_IMAGE_PIXELS) {
                        ImageInspectionResult(BackupVerificationStatus.INVALID, width, height, detectedMime, "Разрешение GIF превышает безопасные лимиты ($width x $height, pixel flood): $declaredPath")
                    } else ImageInspectionResult(BackupVerificationStatus.VALID, width, height, detectedMime)
                }
                "image/bmp" -> {
                    if (prefix.size < 26) return ImageInspectionResult(BackupVerificationStatus.INVALID, error = "Усечённый заголовок BMP: $declaredPath")
                    val rawW = (prefix[18].toInt() and 0xFF) or ((prefix[19].toInt() and 0xFF) shl 8) or ((prefix[20].toInt() and 0xFF) shl 16) or ((prefix[21].toInt() and 0xFF) shl 24)
                    val rawH = (prefix[22].toInt() and 0xFF) or ((prefix[23].toInt() and 0xFF) shl 8) or ((prefix[24].toInt() and 0xFF) shl 16) or ((prefix[25].toInt() and 0xFF) shl 24)
                    val width = Math.abs(rawW)
                    val height = Math.abs(rawH)
                    if (width <= 0 || height <= 0) ImageInspectionResult(BackupVerificationStatus.INVALID, error = "Некорректные габариты BMP ($width x $height): $declaredPath")
                    else if (width > MAX_IMAGE_WIDTH || height > MAX_IMAGE_HEIGHT || (width.toLong() * height.toLong()) > MAX_IMAGE_PIXELS) {
                        ImageInspectionResult(BackupVerificationStatus.INVALID, width, height, detectedMime, "Разрешение BMP превышает безопасные лимиты ($width x $height, pixel flood): $declaredPath")
                    } else ImageInspectionResult(BackupVerificationStatus.VALID, width, height, detectedMime)
                }
                "image/jpeg" -> {
                    var idx = 2
                    var foundW = 0
                    var foundH = 0
                    while (idx < prefix.size - 8) {
                        if ((prefix[idx].toInt() and 0xFF) == 0xFF) {
                            val m = prefix[idx + 1].toInt() and 0xFF
                            if (m in listOf(0xC0, 0xC1, 0xC2, 0xC3, 0xC5, 0xC6, 0xC7, 0xC9, 0xCA, 0xCB, 0xCD, 0xCE, 0xCF)) {
                                foundH = ((prefix[idx + 5].toInt() and 0xFF) shl 8) or (prefix[idx + 6].toInt() and 0xFF)
                                foundW = ((prefix[idx + 7].toInt() and 0xFF) shl 8) or (prefix[idx + 8].toInt() and 0xFF)
                                break
                            } else if (m == 0xD9 || m == 0xDA) {
                                break
                            } else {
                                if (idx + 3 >= prefix.size) break
                                val len = ((prefix[idx + 2].toInt() and 0xFF) shl 8) or (prefix[idx + 3].toInt() and 0xFF)
                                idx += 2 + len
                            }
                        } else {
                            idx++
                        }
                    }
                    if (foundW > 0 && foundH > 0) {
                        if (foundW > MAX_IMAGE_WIDTH || foundH > MAX_IMAGE_HEIGHT || (foundW.toLong() * foundH.toLong()) > MAX_IMAGE_PIXELS) {
                            ImageInspectionResult(BackupVerificationStatus.INVALID, foundW, foundH, detectedMime, "Разрешение JPEG превышает безопасные лимиты ($foundW x $foundH, pixel flood): $declaredPath")
                        } else {
                            ImageInspectionResult(BackupVerificationStatus.VALID, foundW, foundH, detectedMime)
                        }
                    } else if (prefix.size < 4) {
                        ImageInspectionResult(BackupVerificationStatus.INVALID, error = "Усечённый заголовок JPEG: $declaredPath")
                    } else {
                        ImageInspectionResult(BackupVerificationStatus.VALID, 0, 0, detectedMime)
                    }
                }
                "image/webp" -> {
                    if (prefix.size >= 30 && String(prefix, 12, 4, Charsets.US_ASCII) == "VP8 ") {
                        val w = ((prefix[26].toInt() and 0xFF) or ((prefix[27].toInt() and 0xFF) shl 8)) and 0x3FFF
                        val h = ((prefix[28].toInt() and 0xFF) or ((prefix[29].toInt() and 0xFF) shl 8)) and 0x3FFF
                        if (w > MAX_IMAGE_WIDTH || h > MAX_IMAGE_HEIGHT || (w.toLong() * h.toLong()) > MAX_IMAGE_PIXELS) {
                            ImageInspectionResult(BackupVerificationStatus.INVALID, w, h, detectedMime, "Разрешение WEBP VP8 превышает безопасные лимиты ($w x $h): $declaredPath")
                        } else ImageInspectionResult(BackupVerificationStatus.VALID, w, h, detectedMime)
                    } else if (prefix.size >= 30 && String(prefix, 12, 4, Charsets.US_ASCII) == "VP8X") {
                        val w = (prefix[24].toInt() and 0xFF) or ((prefix[25].toInt() and 0xFF) shl 8) or ((prefix[26].toInt() and 0xFF) shl 16) + 1
                        val h = (prefix[27].toInt() and 0xFF) or ((prefix[28].toInt() and 0xFF) shl 8) or ((prefix[29].toInt() and 0xFF) shl 16) + 1
                        if (w > MAX_IMAGE_WIDTH || h > MAX_IMAGE_HEIGHT || (w.toLong() * h.toLong()) > MAX_IMAGE_PIXELS) {
                            ImageInspectionResult(BackupVerificationStatus.INVALID, w, h, detectedMime, "Разрешение WEBP VP8X превышает безопасные лимиты ($w x $h): $declaredPath")
                        } else ImageInspectionResult(BackupVerificationStatus.VALID, w, h, detectedMime)
                    } else {
                        ImageInspectionResult(BackupVerificationStatus.VALID, 0, 0, detectedMime)
                    }
                }
                "image/heic", "image/heif", "image/avif" -> {
                    ImageInspectionResult(
                        BackupVerificationStatus.NOT_VERIFIED,
                        mimeType = detectedMime,
                        error = "Формат $detectedMime поддерживается контейнером, но аппаратное декодирование габаритов не гарантировано (NOT_VERIFIED): $declaredPath"
                    )
                }
                else -> {
                    ImageInspectionResult(BackupVerificationStatus.VALID, 0, 0, detectedMime)
                }
            }
        }

        fun invalid(
            message: String,
            archiveStructure: BackupVerificationStatus = BackupVerificationStatus.INVALID,
            crcIntegrity: BackupVerificationStatus = BackupVerificationStatus.INVALID,
            sha256Integrity: BackupVerificationStatus = BackupVerificationStatus.INVALID,
            mediaValidation: BackupVerificationStatus = BackupVerificationStatus.INVALID,
            dataContract: BackupVerificationStatus = BackupVerificationStatus.INVALID,
            relationshipValidation: BackupVerificationStatus = BackupVerificationStatus.INVALID,
            resourceLimits: BackupVerificationStatus = BackupVerificationStatus.INVALID
        ) = BackupValidationReport(
            status = BackupValidationStatus.INVALID,
            errors = listOf(message),
            integrity = BackupIntegrityStatus.INVALID,
            archiveStructure = archiveStructure,
            crcIntegrity = crcIntegrity,
            sha256Integrity = sha256Integrity,
            mediaValidation = mediaValidation,
            dataContract = dataContract,
            relationshipValidation = relationshipValidation,
            resourceLimits = resourceLimits,
            overallVerification = BackupVerificationStatus.INVALID,
            restoreReadiness = BackupRestoreReadiness.BLOCKED
        )
    }
}

data class ImageInspectionResult(
    val status: BackupVerificationStatus,
    val width: Int = 0,
    val height: Int = 0,
    val mimeType: String? = null,
    val error: String? = null
)

internal data class ZipLocalHeader(
    val name: String,
    val offset: Long,
    val headerSize: Int,
    val versionNeeded: Int,
    val flags: Int,
    val compressionMethod: Int,
    val crc32: Long,
    val compressedSize: Long,
    val uncompressedSize: Long,
    val extraField: ByteArray
)

internal data class ZipCentralDirectoryHeader(
    val name: String,
    val versionMadeBy: Int,
    val versionNeeded: Int,
    val flags: Int,
    val compressionMethod: Int,
    val crc32: Long,
    val compressedSize: Long,
    val uncompressedSize: Long,
    val externalAttributes: Long,
    val localHeaderOffset: Long,
    val extraField: ByteArray,
    val comment: String
)

internal data class ZipAuditEntry(
    val name: String,
    val localOffset: Long,
    val totalLocalSize: Long,
    val uncompressedSize: Long,
    val compressedSize: Long,
    val crc32: Long,
    val sha256: String,
    val mimeType: String?,
    val jsonBytes: ByteArray?,
    val imageInspection: ImageInspectionResult?
)

internal data class ZipAuditResult(
    val success: Boolean,
    val entries: Map<String, ZipAuditEntry> = emptyMap(),
    val manifestJson: JSONObject? = null,
    val totalUncompressedBytes: Long = 0L,
    val totalCompressedBytes: Long = 0L,
    val errors: List<String> = emptyList(),
    val warnings: List<String> = emptyList(),
    val archiveStructureStatus: BackupVerificationStatus = BackupVerificationStatus.VALID,
    val crcStatus: BackupVerificationStatus = BackupVerificationStatus.VALID,
    val limitsStatus: BackupVerificationStatus = BackupVerificationStatus.VALID,
    val mediaStatus: BackupVerificationStatus = BackupVerificationStatus.VALID
)

internal class ZipStreamReader(private val input: InputStream) {
    var position: Long = 0L
        private set
    private val pushback = ByteArray(131072)
    private var pushbackLen = 0

    fun read(): Int {
        if (pushbackLen > 0) {
            pushbackLen--
            position++
            return pushback[pushbackLen].toInt() and 0xFF
        }
        val b = input.read()
        if (b != -1) position++
        return b
    }

    fun read(b: ByteArray, off: Int, len: Int): Int {
        if (len <= 0) return 0
        var copied = 0
        while (pushbackLen > 0 && copied < len) {
            pushbackLen--
            b[off + copied] = pushback[pushbackLen]
            copied++
            position++
        }
        if (copied == len) return copied
        val n = input.read(b, off + copied, len - copied)
        if (n > 0) {
            position += n
            return copied + n
        }
        return if (copied > 0) copied else -1
    }

    fun readExact(b: ByteArray, off: Int = 0, len: Int = b.size): Boolean {
        var total = 0
        while (total < len) {
            val n = read(b, off + total, len - total)
            if (n < 0) return false
            total += n
        }
        return true
    }

    fun unread(bytes: ByteArray, off: Int, len: Int) {
        if (len <= 0) return
        require(pushbackLen + len <= pushback.size) { "Pushback buffer overflow ($pushbackLen + $len > ${pushback.size})" }
        for (i in len - 1 downTo 0) {
            pushback[pushbackLen++] = bytes[off + i]
        }
        position -= len
    }

    fun readU16(): Int {
        val b0 = read()
        val b1 = read()
        if (b0 < 0 || b1 < 0) throw IOException("Unexpected EOF while reading U16")
        return (b0 and 0xFF) or ((b1 and 0xFF) shl 8)
    }

    fun readU32(): Long {
        val b = ByteArray(4)
        if (!readExact(b)) throw IOException("Unexpected EOF while reading U32")
        return (b[0].toLong() and 0xFF) or
            ((b[1].toLong() and 0xFF) shl 8) or
            ((b[2].toLong() and 0xFF) shl 16) or
            ((b[3].toLong() and 0xFF) shl 24)
    }

    fun readU64(): Long {
        val b = ByteArray(8)
        if (!readExact(b)) throw IOException("Unexpected EOF while reading U64")
        var value = 0L
        for (i in 0 until 8) {
            value = value or ((b[i].toLong() and 0xFF) shl (i * 8))
        }
        return value
    }

    fun peekU32(): Long? {
        val b = ByteArray(4)
        if (!readExact(b)) return null
        unread(b, 0, 4)
        return (b[0].toLong() and 0xFF) or
            ((b[1].toLong() and 0xFF) shl 8) or
            ((b[2].toLong() and 0xFF) shl 16) or
            ((b[3].toLong() and 0xFF) shl 24)
    }
}

internal object ZipSecurityAuditor {
    fun audit(input: InputStream, checkCancellation: () -> Unit = {}): ZipAuditResult {
        val reader = ZipStreamReader(input.buffered())
        val localHeaders = mutableListOf<ZipLocalHeader>()
        val centralHeaders = mutableListOf<ZipCentralDirectoryHeader>()
        val entries = linkedMapOf<String, ZipAuditEntry>()
        var manifestJson: JSONObject? = null
        var totalUncompressedBytes = 0L
        var totalCompressedBytes = 0L
        var totalJsonBytes = 0L
        var entriesSeen = 0
        var hasNotVerifiedMedia = false
        var hasInvalidMedia = false
        var mediaErrorMessage: String? = null

        fun auditError(
            message: String,
            structureStatus: BackupVerificationStatus = BackupVerificationStatus.VALID,
            crcStatus: BackupVerificationStatus = BackupVerificationStatus.VALID,
            limitsStatus: BackupVerificationStatus = BackupVerificationStatus.VALID,
            mediaStatus: BackupVerificationStatus = BackupVerificationStatus.VALID
        ): ZipAuditResult = ZipAuditResult(
            success = false,
            errors = listOf(message),
            archiveStructureStatus = structureStatus,
            crcStatus = crcStatus,
            limitsStatus = limitsStatus,
            mediaStatus = mediaStatus
        )

        // 1. Parse Local File Headers
        try {
            while (true) {
                checkCancellation()
                val sig = reader.peekU32() ?: break
                if (sig != 0x04034b50L) break
                entriesSeen++
                if (entriesSeen > BackupArchiveManager.MAX_ENTRIES) {
                    return auditError("Архив содержит слишком много записей (лимит: ${BackupArchiveManager.MAX_ENTRIES})", limitsStatus = BackupVerificationStatus.INVALID)
                }
                val startOffset = reader.position
                reader.readU32() // consume 0x04034b50
                val versionNeeded = reader.readU16()
                val flags = reader.readU16()
                val compressionMethod = reader.readU16()
                val lastModTime = reader.readU16()
                val lastModDate = reader.readU16()
                val crc32Header = reader.readU32()
                val compressedSizeHeader = reader.readU32()
                val uncompressedSizeHeader = reader.readU32()
                val nameLen = reader.readU16()
                val extraLen = reader.readU16()

                if ((flags and 0x0001) != 0 || (flags and 0x0040) != 0 || compressionMethod == 99) {
                    return auditError("Архив зашифрован (шифрование не поддерживается)", structureStatus = BackupVerificationStatus.INVALID)
                }
                if (compressionMethod != 0 && compressionMethod != 8) {
                    return auditError("Неподдерживаемый метод сжатия ZIP ($compressionMethod)", structureStatus = BackupVerificationStatus.INVALID)
                }

                val nameBytes = ByteArray(nameLen)
                if (!reader.readExact(nameBytes)) return auditError("Неожиданный конец потока при чтении имени файла", structureStatus = BackupVerificationStatus.INVALID)
                val name = String(nameBytes, Charsets.UTF_8)

                val extraBytes = ByteArray(extraLen)
                if (!reader.readExact(extraBytes)) return auditError("Неожиданный конец потока при чтении extra field", structureStatus = BackupVerificationStatus.INVALID)

                if (!BackupArchiveManager.isSafeArchivePath(name)) {
                    return auditError("Недопустимый путь ZIP entry: $name", structureStatus = BackupVerificationStatus.INVALID)
                }
                if (entries.containsKey(name)) {
                    return auditError("В ZIP обнаружен дублирующийся путь: $name", structureStatus = BackupVerificationStatus.INVALID)
                }

                localHeaders.add(ZipLocalHeader(name, startOffset, 30 + nameLen + extraLen, versionNeeded, flags, compressionMethod, crc32Header, compressedSizeHeader, uncompressedSizeHeader, extraBytes))

                val bit3Set = (flags and 0x0008) != 0
                val perEntryLimit = if (name == "manifest.json") BackupArchiveManager.MAX_MANIFEST_BYTES else BackupArchiveManager.MAX_ENTRY_BYTES
                val crc = CRC32()
                val sha256 = MessageDigest.getInstance("SHA-256")
                val prefix = ByteArrayOutputStream(4096)
                val isJson = (name.startsWith("data/") || name == BackupArchiveManager.PORTABLE_CONTRACT_PATH || name == "manifest.json") && name.endsWith(".json")
                val jsonStream = if (isJson) ByteArrayOutputStream() else null
                var entryUncompressed = 0L

                val compStart = reader.position

                if (compressionMethod == 8) {
                    val inflater = Inflater(true)
                    val inBuf = ByteArray(32768)
                    val outBuf = ByteArray(32768)
                    try {
                        var lastRead = 0
                        while (!inflater.finished()) {
                            checkCancellation()
                            if (inflater.needsInput()) {
                                val toRead = if (bit3Set) {
                                    inBuf.size
                                } else {
                                    val remaining = compressedSizeHeader - (reader.position - compStart)
                                    if (remaining <= 0L) break
                                    minOf(inBuf.size.toLong(), remaining).toInt()
                                }
                                lastRead = reader.read(inBuf, 0, toRead)
                                if (lastRead < 0) {
                                    return auditError("Неожиданный конец потока при распаковке $name", structureStatus = BackupVerificationStatus.INVALID)
                                }
                                inflater.setInput(inBuf, 0, lastRead)
                            }
                            val inflated = try {
                                inflater.inflate(outBuf)
                            } catch (e: DataFormatException) {
                                return auditError("Повреждённый поток сжатых данных (DEFLATE): $name (${e.message})", structureStatus = BackupVerificationStatus.INVALID)
                            }
                            if (inflated > 0) {
                                entryUncompressed += inflated
                                if (entryUncompressed > perEntryLimit || totalUncompressedBytes + entryUncompressed > BackupArchiveManager.MAX_TOTAL_UNCOMPRESSED_BYTES || (jsonStream != null && (entryUncompressed > BackupArchiveManager.MAX_JSON_BYTES || totalJsonBytes + entryUncompressed > BackupArchiveManager.MAX_TOTAL_JSON_BYTES))) {
                                    return auditError("Размер записи $name превышает допустимые ограничения (ZIP-бомба)", limitsStatus = BackupVerificationStatus.INVALID)
                                }
                                if (entryUncompressed > 10 * 1024 * 1024) {
                                    val currentComp = reader.position - compStart - inflater.remaining
                                    if (currentComp > 1024 && (entryUncompressed.toDouble() / currentComp.toDouble()) > BackupArchiveManager.MAX_COMPRESSION_RATIO) {
                                        return auditError("Превышен лимит коэффициента сжатия ($name): подозрение на ZIP-бомбу", limitsStatus = BackupVerificationStatus.INVALID)
                                    }
                                }
                                crc.update(outBuf, 0, inflated)
                                sha256.update(outBuf, 0, inflated)
                                if (prefix.size() < 4096) prefix.write(outBuf, 0, minOf(inflated, 4096 - prefix.size()))
                                jsonStream?.write(outBuf, 0, inflated)
                            } else if (!inflater.finished() && (inflater.needsDictionary() || !inflater.needsInput() || lastRead <= 0)) {
                                return auditError("Распаковка DEFLATE не может продолжаться: $name", structureStatus = BackupVerificationStatus.INVALID)
                            }
                        }
                        if (!inflater.finished()) return auditError("Незавершённый поток DEFLATE: $name", structureStatus = BackupVerificationStatus.INVALID)
                        val unused = inflater.remaining
                        if (unused > 0) {
                            reader.unread(inBuf, lastRead - unused, unused)
                        }
                    } finally {
                        inflater.end()
                    }
                } else {
                    // Stored (0)
                    val buffer = ByteArray(minOf(32768L, compressedSizeHeader).toInt().coerceAtLeast(1))
                    var readSoFar = 0L
                    while (readSoFar < compressedSizeHeader) {
                        checkCancellation()
                        val toRead = minOf(buffer.size.toLong(), compressedSizeHeader - readSoFar).toInt()
                        val count = reader.read(buffer, 0, toRead)
                        if (count <= 0) return auditError("Неожиданный конец потока при чтении STORED записи $name", structureStatus = BackupVerificationStatus.INVALID)
                        readSoFar += count
                        entryUncompressed += count
                        if (entryUncompressed > perEntryLimit || totalUncompressedBytes + entryUncompressed > BackupArchiveManager.MAX_TOTAL_UNCOMPRESSED_BYTES || (jsonStream != null && (entryUncompressed > BackupArchiveManager.MAX_JSON_BYTES || totalJsonBytes + entryUncompressed > BackupArchiveManager.MAX_TOTAL_JSON_BYTES))) {
                            return auditError("Размер записи $name превышает допустимые ограничения", limitsStatus = BackupVerificationStatus.INVALID)
                        }
                        crc.update(buffer, 0, count)
                        sha256.update(buffer, 0, count)
                        if (prefix.size() < 4096) prefix.write(buffer, 0, minOf(count, 4096 - prefix.size()))
                        jsonStream?.write(buffer, 0, count)
                    }
                }

                if (isJson) totalJsonBytes += entryUncompressed
                val entryCompressed = reader.position - compStart

                if (bit3Set) {
                    val sigOrCrc = reader.readU32()
                    val descCrc: Long
                    val descCSize: Long
                    val descUSize: Long
                    if (sigOrCrc == 0x08074b50L) {
                        descCrc = reader.readU32()
                        descCSize = reader.readU32()
                        descUSize = reader.readU32()
                    } else {
                        descCrc = sigOrCrc
                        descCSize = reader.readU32()
                        descUSize = reader.readU32()
                    }
                    if (descCrc != crc.value) {
                        return auditError("Несовпадение CRC-32 в Data Descriptor для $name", crcStatus = BackupVerificationStatus.INVALID)
                    }
                    if (descUSize != entryUncompressed) {
                        return auditError("Несовпадение распакованного размера в Data Descriptor для $name", structureStatus = BackupVerificationStatus.INVALID)
                    }
                    if (descCSize != entryCompressed) {
                        return auditError("Несовпадение сжатого размера в Data Descriptor для $name", structureStatus = BackupVerificationStatus.INVALID)
                    }
                } else {
                    if (crc32Header != crc.value) {
                        return auditError("Несовпадение CRC-32 в локальном заголовке для $name", crcStatus = BackupVerificationStatus.INVALID)
                    }
                    if (uncompressedSizeHeader != entryUncompressed) {
                        return auditError("Несовпадение распакованного размера для $name", structureStatus = BackupVerificationStatus.INVALID)
                    }
                    if (compressedSizeHeader != entryCompressed) {
                        return auditError("Несовпадение сжатого размера для $name", structureStatus = BackupVerificationStatus.INVALID)
                    }
                }

                try {
                    totalUncompressedBytes = Math.addExact(totalUncompressedBytes, entryUncompressed)
                    totalCompressedBytes = Math.addExact(totalCompressedBytes, entryCompressed)
                } catch (e: ArithmeticException) {
                    return auditError("Переполнение при расчёте суммарного размера архива (integer overflow)", limitsStatus = BackupVerificationStatus.INVALID)
                }

                if (totalUncompressedBytes > BackupArchiveManager.MAX_TOTAL_UNCOMPRESSED_BYTES || totalCompressedBytes > BackupArchiveManager.MAX_TOTAL_BYTES) {
                    return auditError("Размеры ZIP entry превышают допустимые ограничения", limitsStatus = BackupVerificationStatus.INVALID)
                }

                if (name == "manifest.json") {
                    val content = jsonStream?.toString(Charsets.UTF_8.name()).orEmpty()
                    try {
                        val parsed = JSONObject(content)
                        BackupArchiveManager.validateJsonNesting(parsed)
                        manifestJson = parsed
                    } catch (e: Exception) {
                        return auditError("Manifest JSON повреждён или имеет недопустимую вложенность: ${e.message}", structureStatus = BackupVerificationStatus.INVALID)
                    }
                }

                var imageInspection: ImageInspectionResult? = null
                val mimeType = if (name.startsWith("media/photos/")) {
                    val inspection = BackupArchiveManager.inspectImage(prefix.toByteArray(), name)
                    imageInspection = inspection
                    if (inspection.status == BackupVerificationStatus.INVALID) {
                        hasInvalidMedia = true
                        mediaErrorMessage = inspection.error
                    } else if (inspection.status == BackupVerificationStatus.NOT_VERIFIED) {
                        hasNotVerifiedMedia = true
                    }
                    inspection.mimeType
                } else null

                val totalLocalSize = reader.position - startOffset
                entries[name] = ZipAuditEntry(
                    name = name,
                    localOffset = startOffset,
                    totalLocalSize = totalLocalSize,
                    uncompressedSize = entryUncompressed,
                    compressedSize = entryCompressed,
                    crc32 = crc.value,
                    sha256 = sha256.digest().toHex(),
                    mimeType = mimeType,
                    jsonBytes = jsonStream?.toByteArray(),
                    imageInspection = imageInspection
                )
            }

            // 2. Parse Central Directory Headers
            val cdStartOffset = reader.position
            val cdSig = reader.peekU32()
            if (cdSig != 0x02014b50L && entriesSeen > 0) {
                return auditError("Не найдена сигнатура Central Directory (0x02014b50) после локальных записей", structureStatus = BackupVerificationStatus.INVALID)
            }

            val centralNames = HashSet<String>()
            while (true) {
                checkCancellation()
                val sig = reader.peekU32() ?: break
                if (sig != 0x02014b50L) break
                if (centralHeaders.size >= localHeaders.size) return auditError("Лишние записи Central Directory", structureStatus = BackupVerificationStatus.INVALID)
                reader.readU32() // consume 0x02014b50
                val versionMadeBy = reader.readU16()
                val versionNeeded = reader.readU16()
                val cdFlags = reader.readU16()
                val cdMethod = reader.readU16()
                val cdTime = reader.readU16()
                val cdDate = reader.readU16()
                val cdCrc = reader.readU32()
                val cdCSize = reader.readU32()
                val cdUSize = reader.readU32()
                val nameLen = reader.readU16()
                val extraLen = reader.readU16()
                val commentLen = reader.readU16()
                val diskStart = reader.readU16()
                val intAttr = reader.readU16()
                val extAttr = reader.readU32()
                val localOffset = reader.readU32()

                val cdNameBytes = ByteArray(nameLen)
                if (!reader.readExact(cdNameBytes)) return auditError("Неожиданный конец потока при чтении имени файла в Central Directory", structureStatus = BackupVerificationStatus.INVALID)
                val cdName = String(cdNameBytes, Charsets.UTF_8)

                val cdExtraBytes = ByteArray(extraLen)
                if (!reader.readExact(cdExtraBytes)) return auditError("Неожиданный конец потока при чтении extra field в Central Directory", structureStatus = BackupVerificationStatus.INVALID)

                val cdCommentBytes = ByteArray(commentLen)
                if (!reader.readExact(cdCommentBytes)) return auditError("Неожиданный конец потока при чтении комментария в Central Directory", structureStatus = BackupVerificationStatus.INVALID)
                val cdComment = String(cdCommentBytes, Charsets.UTF_8)

                val hostOs = versionMadeBy ushr 8
                if (hostOs == 3) {
                    val unixMode = (extAttr ushr 16).toInt() and 0xFFFF
                    val fileType = unixMode and 0xF000
                    if (fileType == 0xA000) return auditError("Архив содержит символическую ссылку (symlink не поддерживается): $cdName", structureStatus = BackupVerificationStatus.INVALID)
                    if (fileType == 0x1000) return auditError("Архив содержит специальный файл FIFO: $cdName", structureStatus = BackupVerificationStatus.INVALID)
                    if (fileType == 0x2000 || fileType == 0x6000) return auditError("Архив содержит специальный файл устройства: $cdName", structureStatus = BackupVerificationStatus.INVALID)
                }

                if ((cdFlags and 0x0001) != 0 || (cdFlags and 0x0040) != 0 || cdMethod == 99) {
                    return auditError("Архив зашифрован (шифрование не поддерживается): $cdName", structureStatus = BackupVerificationStatus.INVALID)
                }

                if (diskStart != 0) return auditError("Запись ZIP находится на другом диске: $cdName", structureStatus = BackupVerificationStatus.INVALID)

                if (!centralNames.add(cdName)) {
                    return auditError("В ZIP обнаружен дублирующийся путь в Central Directory: $cdName", structureStatus = BackupVerificationStatus.INVALID)
                }

                centralHeaders.add(ZipCentralDirectoryHeader(cdName, versionMadeBy, versionNeeded, cdFlags, cdMethod, cdCrc, cdCSize, cdUSize, extAttr, localOffset, cdExtraBytes, cdComment))
            }

            val actualCdSize = reader.position - cdStartOffset
            // 3. Optional Zip64 EOCD Record and Locator
            if (reader.peekU32() == 0x06064b50L) {
                reader.readU32() // consume 0x06064b50
                val recordSize = reader.readU64()
                if (recordSize !in 44L..65536L) return auditError("Недопустимый размер Zip64 EOCD", limitsStatus = BackupVerificationStatus.INVALID)
                if (!reader.readExact(ByteArray(recordSize.toInt()))) return auditError("Неполная запись Zip64 EOCD", structureStatus = BackupVerificationStatus.INVALID)
            }
            if (reader.peekU32() == 0x07064b50L) {
                reader.readU32() // consume 0x07064b50
                val locatorBuf = ByteArray(16)
                if (!reader.readExact(locatorBuf)) return auditError("Неполный Zip64 locator", structureStatus = BackupVerificationStatus.INVALID)
            }

            // 4. End of Central Directory (EOCD)
            val eocdSig = reader.peekU32()
            if (eocdSig != 0x06054b50L) {
                return auditError("Отсутствует или повреждена запись End of Central Directory (EOCD)", structureStatus = BackupVerificationStatus.INVALID)
            }
            reader.readU32() // consume 0x06054b50
            val diskNumber = reader.readU16()
            val cdStartDisk = reader.readU16()
            val cdEntriesThisDisk = reader.readU16()
            val totalCdEntries = reader.readU16()
            val cdSize = reader.readU32()
            val cdOffsetDeclared = reader.readU32()
            val commentLen = reader.readU16()
            val commentBytes = ByteArray(commentLen)
            if (!reader.readExact(commentBytes)) return auditError("Неполный комментарий EOCD", structureStatus = BackupVerificationStatus.INVALID)
            if (diskNumber != 0 || cdStartDisk != 0 || cdEntriesThisDisk != totalCdEntries) return auditError("Многотомные ZIP архивы не поддерживаются", structureStatus = BackupVerificationStatus.INVALID)
            if (cdSize != actualCdSize && cdSize != 0xFFFFFFFFL) return auditError("Неверный размер Central Directory", structureStatus = BackupVerificationStatus.INVALID)

            // 5. Check for trailing garbage
            if (reader.read() != -1) {
                return auditError("Архив содержит несанкционированные данные после End of Central Directory (trailing garbage)", structureStatus = BackupVerificationStatus.INVALID)
            }

            // 6. Cross-Validation between local headers and Central Directory
            if (localHeaders.size != centralHeaders.size) {
                return auditError("Несовпадение количества записей: локальные заголовки (${localHeaders.size}) != Central Directory (${centralHeaders.size})", structureStatus = BackupVerificationStatus.INVALID)
            }
            if (totalCdEntries != centralHeaders.size && totalCdEntries != 0xFFFF) {
                return auditError("Несовпадение количества записей в EOCD ($totalCdEntries) и Central Directory (${centralHeaders.size})", structureStatus = BackupVerificationStatus.INVALID)
            }
            if (cdOffsetDeclared != cdStartOffset && cdOffsetDeclared != 0xFFFFFFFFL) {
                return auditError("Несовпадение смещения Central Directory: заявлено $cdOffsetDeclared, фактически $cdStartOffset", structureStatus = BackupVerificationStatus.INVALID)
            }

            val localByName = localHeaders.associateBy { it.name }
            for (central in centralHeaders) {
                val local = localByName[central.name]
                    ?: return auditError("Запись ${central.name} есть в Central Directory, но отсутствует в локальных заголовках (shadow entry / ZIP masking)", structureStatus = BackupVerificationStatus.INVALID)
                val auditEntry = entries[central.name]
                    ?: return auditError("Данные записи ${central.name} не были прочитаны", structureStatus = BackupVerificationStatus.INVALID)

                if (central.flags != local.flags || central.compressionMethod != local.compressionMethod) {
                    return auditError("Несовпадение флагов или метода сжатия ZIP для ${central.name}", structureStatus = BackupVerificationStatus.INVALID)
                }

                if (central.crc32 != auditEntry.crc32) {
                    return auditError("Несовпадение CRC-32 в Central Directory для ${central.name}", crcStatus = BackupVerificationStatus.INVALID)
                }
                if (central.uncompressedSize != auditEntry.uncompressedSize) {
                    return auditError("Несовпадение распакованного размера в Central Directory для ${central.name}", structureStatus = BackupVerificationStatus.INVALID)
                }
                if (central.compressedSize != auditEntry.compressedSize) {
                    return auditError("Несовпадение сжатого размера в Central Directory для ${central.name}", structureStatus = BackupVerificationStatus.INVALID)
                }
                if (central.localHeaderOffset != local.offset && central.localHeaderOffset != 0xFFFFFFFFL) {
                    return auditError("Несовпадение смещения локального заголовка в Central Directory для ${central.name}: заявлено ${central.localHeaderOffset}, фактически ${local.offset}", structureStatus = BackupVerificationStatus.INVALID)
                }
            }

            for (local in localHeaders) {
                if (local.name !in centralNames) {
                    return auditError("Локальный заголовок ${local.name} отсутствует в Central Directory (shadow entry)", structureStatus = BackupVerificationStatus.INVALID)
                }
            }

            // Check non-overlapping ranges
            for (i in 0 until localHeaders.size) {
                val cur = localHeaders[i]
                val curAudit = entries[cur.name] ?: continue
                val nextStart = if (i + 1 < localHeaders.size) localHeaders[i + 1].offset else cdStartOffset
                if (curAudit.localOffset + curAudit.totalLocalSize > nextStart) {
                    return auditError("Пересечение диапазонов данных ZIP для ${cur.name}", structureStatus = BackupVerificationStatus.INVALID)
                }
            }

            if (hasInvalidMedia) {
                return auditError(mediaErrorMessage ?: "Обнаружен повреждённый медиафайл или pixel flood", mediaStatus = BackupVerificationStatus.INVALID)
            }

            val finalMediaStatus = if (hasNotVerifiedMedia) BackupVerificationStatus.NOT_VERIFIED else BackupVerificationStatus.VALID

            return ZipAuditResult(
                success = true,
                entries = entries,
                manifestJson = manifestJson,
                totalUncompressedBytes = totalUncompressedBytes,
                totalCompressedBytes = totalCompressedBytes,
                archiveStructureStatus = BackupVerificationStatus.VALID,
                crcStatus = BackupVerificationStatus.VALID,
                limitsStatus = BackupVerificationStatus.VALID,
                mediaStatus = finalMediaStatus
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            return auditError("Архив повреждён или не читается: ${error.message ?: error.javaClass.simpleName}", structureStatus = BackupVerificationStatus.INVALID)
        }
    }
}

private data class ObservedEntry(val path: String, val size: Long, val sha256: String, val mimeType: String?, val jsonBytes: ByteArray?)
private fun stableSegment(value: String): String = java.util.Base64.getUrlEncoder().withoutPadding()
    .encodeToString(value.toByteArray(Charsets.UTF_8))
private fun ByteArray.toHex(): String {
    val digits = "0123456789abcdef"
    return buildString(size * 2) {
        for (byte in this@toHex) {
            val value = byte.toInt() and 0xff
            append(digits[value ushr 4])
            append(digits[value and 0x0f])
        }
    }
}


internal fun android.content.SharedPreferences.Editor.commitRestoreSetting(
    warnings: MutableList<String>,
    setting: String
) {
    if (!commit()) warnings += "Не удалось подтвердить восстановление: $setting."
}


/** Readback proves container integrity and identity, not completeness or transactional restore readiness. */
internal fun requireVerifiedBackupReadback(expectedId: String, report: BackupValidationReport) {
    if (report.backupId != expectedId ||
        report.status !in setOf(BackupValidationStatus.VALID, BackupValidationStatus.VALID_WITH_WARNINGS) ||
        report.archiveStructure != BackupVerificationStatus.VALID ||
        report.crcIntegrity != BackupVerificationStatus.VALID ||
        report.sha256Integrity != BackupVerificationStatus.VALID ||
        report.resourceLimits != BackupVerificationStatus.VALID) {
        throw IOException("Записанный архив не прошёл контрольное чтение. Не считай его подтверждённой резервной копией.")
    }
}
