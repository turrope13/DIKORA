package ru.dikora.app.data.backup

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.security.MessageDigest

/** Portable identity is always scoped by module and entity type; source IDs are preserved verbatim. */
data class PortableEntityKey(val module: String, val entityType: String, val stableId: String)

data class PortableReference(
    val relationshipType: String,
    val targetModule: String,
    val targetEntityType: String,
    val targetStableId: String,
    val required: Boolean = false,
    val externalTargetAllowed: Boolean = false,
    val cycleForbidden: Boolean = false,
    val exclusive: Boolean = false
)

data class PortableMediaReference(val role: String, val mediaId: String, val position: Int? = null)

data class PortableRecord(
    val module: String,
    val entityType: String,
    val stableId: String,
    val schemaVersion: Int,
    val payload: JSONObject,
    val references: List<PortableReference> = emptyList(),
    val mediaReferences: List<PortableMediaReference> = emptyList()
) {
    val key: PortableEntityKey get() = PortableEntityKey(module, entityType, stableId)
}

enum class PortableDataStatus { COMPLETE, PARTIAL, INVALID, UNSUPPORTED }

enum class PortableRelationshipStatus { VALID, DUPLICATE, SOURCE_MISSING, TARGET_MISSING, OPTIONAL_TARGET_MISSING, EXTERNAL_UNVERIFIED, UNKNOWN, CYCLE }
enum class PortableRelationshipAuditClass { VALID, ORPHAN, DUPLICATE, INVALID, UNKNOWN }

fun PortableRelationshipStatus.auditClass(): PortableRelationshipAuditClass = when (this) {
    PortableRelationshipStatus.VALID -> PortableRelationshipAuditClass.VALID
    PortableRelationshipStatus.SOURCE_MISSING, PortableRelationshipStatus.TARGET_MISSING, PortableRelationshipStatus.OPTIONAL_TARGET_MISSING -> PortableRelationshipAuditClass.ORPHAN
    PortableRelationshipStatus.DUPLICATE -> PortableRelationshipAuditClass.DUPLICATE
    PortableRelationshipStatus.CYCLE -> PortableRelationshipAuditClass.INVALID
    PortableRelationshipStatus.EXTERNAL_UNVERIFIED, PortableRelationshipStatus.UNKNOWN -> PortableRelationshipAuditClass.UNKNOWN
}
enum class PortableMediaVerificationStatus { VERIFIED, INVALID, UNSUPPORTED }

data class PortableModuleStatus(
    val module: String,
    val status: PortableDataStatus,
    val schemaVersion: Int,
    val recordCount: Int,
    val stableIds: List<String>,
    val limitations: List<String> = emptyList()
)

data class PortableRelationship(
    val relationshipId: String,
    val sourceModule: String,
    val sourceEntityType: String,
    val sourceStableId: String,
    val relationshipType: String,
    val targetModule: String,
    val targetEntityType: String,
    val targetStableId: String,
    val required: Boolean,
    val status: PortableRelationshipStatus,
    val cycleForbidden: Boolean = false,
    val exclusive: Boolean = false,
    val externalTargetAllowed: Boolean = false
)

data class PortableMediaOwner(val module: String, val entityType: String, val stableId: String)

data class PortableMediaManifestEntry(
    val mediaId: String,
    val owner: PortableMediaOwner,
    val additionalOwners: List<PortableMediaOwner>,
    val archivePath: String,
    val duplicatePaths: List<String>,
    val mimeType: String,
    val byteSize: Long,
    val sha256: String,
    val format: String,
    val verificationStatus: PortableMediaVerificationStatus
)

data class PortableDataSnapshot(
    val status: PortableDataStatus,
    val modules: List<PortableModuleStatus>,
    val records: List<PortableRecord>,
    val media: List<PortableMediaManifestEntry>,
    val relationships: List<PortableRelationship>,
    val limitations: List<String>
)

/** Internal metadata joining a read-only store reference to a streamed archive file. */
internal data class PortableMediaInput(
    val module: String,
    val archivePath: String,
    val ownerRecordId: String,
    val localReference: String?,
    val sourceMediaId: String?,
    val mimeType: String,
    val byteSize: Long,
    val sha256: String,
    val verified: Boolean
)

/** Module adapters normalize an already-read snapshot; they never mutate or reopen app stores. */
interface PortableModuleAdapter {
    val moduleId: String
    fun export(payload: JSONObject): PortableModuleResult
}

data class PortableModuleResult(
    val moduleId: String,
    val status: PortableDataStatus,
    val records: List<PortableRecord>,
    val limitations: List<String> = emptyList()
)

/** Default v1 adapter registry for the real read-only snapshots collected by BackupArchiveManager. */
object PortableModuleAdapters {
    val all: List<PortableModuleAdapter> = listOf(
        JournalPortableAdapter(), MapPortableAdapter(), GearPortableAdapter(), PlannerPortableAdapter(),
        KnowledgePortableAdapter(), WeatherPortableAdapter(), SafetyPortableAdapter(), CommunityPortableAdapter(),
        IntelligencePortableAdapter()
    )

    fun forModule(moduleId: String): PortableModuleAdapter? = all.singleOrNull { it.moduleId == moduleId }
}

private abstract class SnapshotPortableAdapter(final override val moduleId: String) : PortableModuleAdapter {
    protected fun partial(records: List<PortableRecord>, vararg limitations: String) = PortableModuleResult(
        moduleId, PortableDataStatus.PARTIAL, records, limitations.toList()
    )

    protected fun addRows(
        collector: RecordCollector,
        entityType: String,
        rows: JSONArray?,
        idField: String = "id",
        references: (JSONObject) -> List<PortableReference> = { emptyList() }
    ) {
        if (rows == null) return
        for (index in 0 until rows.length()) {
            val row = rows.optJSONObject(index)
            if (row == null) {
                collector.limitations += "$entityType row ${index + 1} is not an object"
                continue
            }
            val stableId = row.optString(idField).takeIf { it.isNotBlank() && it != "null" }
            if (stableId == null) {
                collector.limitations += "$entityType row ${index + 1} has no stable ID"
                continue
            }
            collector.add(entityType, stableId, portableCopy(row), references(row))
        }
    }

    protected fun storeString(payload: JSONObject, storeName: String, key: String): String? = payload
        .optJSONObject("stores")?.optJSONObject(storeName)?.optJSONObject(key)?.let { wrapper ->
            if (wrapper.optString("type") == "string") wrapper.optString("value").takeIf { it != "null" } else null
        }

    protected fun prefArray(payload: JSONObject, storeName: String, key: String): JSONArray? =
        storeString(payload, storeName, key)?.let(::JSONArray)

    protected fun prefObject(payload: JSONObject, storeName: String, key: String): JSONObject? =
        storeString(payload, storeName, key)?.let(::JSONObject)

    protected fun externalArticle(id: String) = PortableReference(
        "USES_KNOWLEDGE_ARTICLE", "KNOWLEDGE", "KNOWLEDGE_ARTICLE", id,
        required = false, externalTargetAllowed = true
    )

    protected fun ref(type: String, module: String, entity: String, id: String?, required: Boolean = false, exclusive: Boolean = false): PortableReference? =
        id?.takeIf { it.isNotBlank() && it != "null" }?.let { PortableReference(type, module, entity, it, required, exclusive = exclusive) }
}

private class RecordCollector(private val module: String) {
    private val records = mutableListOf<PortableRecord>()
    val limitations = mutableListOf<String>()
    private val keys = mutableSetOf<PortableEntityKey>()

    fun add(entityType: String, stableId: String, payload: JSONObject, references: List<PortableReference> = emptyList()) {
        val key = PortableEntityKey(module, entityType, stableId)
        if (!keys.add(key)) {
            limitations += "Duplicate stable ID $entityType/$stableId"
            return
        }
        records += PortableRecord(module, entityType, stableId, 1, payload, references)
    }

    fun result(): List<PortableRecord> = records.toList()
}

private class JournalPortableAdapter : SnapshotPortableAdapter("JOURNAL") {
    override fun export(payload: JSONObject): PortableModuleResult {
        val collector = RecordCollector(moduleId)
        addRows(collector, "JOURNAL_OUTING", payload.optJSONArray("outings"))
        addRows(collector, "JOURNAL_EVENT", payload.optJSONArray("events")) { row ->
            listOfNotNull(ref("EVENT_OF_OUTING", "JOURNAL", "JOURNAL_OUTING", row.optString("outingId"), required = true))
        }
        addRows(collector, "JOURNAL_PHOTO", payload.optJSONArray("photos")) { row ->
            listOfNotNull(
                ref("PHOTO_OF_OUTING", "JOURNAL", "JOURNAL_OUTING", row.optString("outingId"), required = true),
                ref("PHOTO_OF_EVENT", "JOURNAL", "JOURNAL_EVENT", row.optString("eventId"))
            )
        }
        val sidecars = payload.optJSONObject("sidecars")
        val gearRaw = sidecars?.optJSONObject("dikora_journal_gear")?.optJSONObject("outing_gear_v1")?.optString("value")
        if (!gearRaw.isNullOrBlank() && gearRaw != "null") {
            val gearRows = JSONObject(gearRaw).optJSONArray("outings") ?: JSONArray()
            addRows(collector, "JOURNAL_GEAR_SELECTION", gearRows, idField = "outingId") { row ->
                buildList {
                    ref("GEAR_SELECTION_FOR_OUTING", "JOURNAL", "JOURNAL_OUTING", row.optString("outingId"), required = true)?.let(::add)
                    val items = row.optJSONArray("items") ?: JSONArray()
                    for (index in 0 until items.length()) {
                        val item = items.optJSONObject(index) ?: continue
                        ref("SELECTED_GEAR_ITEM", "GEAR", "GEAR_ITEM", item.optString("id"))?.let(::add)
                    }
                    val kit = row.optJSONObject("kit")
                    ref("SELECTED_GEAR_KIT", "GEAR", "GEAR_KIT", kit?.optString("id"))?.let(::add)
                    kit?.optJSONArray("items")?.let { kitItems ->
                        for (index in 0 until kitItems.length()) {
                            val item = kitItems.optJSONObject(index) ?: continue
                            ref("SELECTED_KIT_GEAR_ITEM", "GEAR", "GEAR_ITEM", item.optString("id"))?.let(::add)
                        }
                    }
                }
            }
        }
        val favoritesRaw = sidecars?.optJSONObject("dikora_journal_preferences")?.optJSONObject("favorite_outing_ids_v1")?.optString("value")
        val favoriteIds = favoritesRaw?.takeIf { it != "null" }?.let(::JSONArray)
        addFavoriteRows(collector, "JOURNAL_FAVORITE", "JOURNAL_OUTING", favoriteIds)
        val legacy = payload.optJSONObject("legacyStores")?.optJSONObject("journal_entries")?.optString("value")
        if (!legacy.isNullOrBlank() && legacy != "[]") collector.limitations += "Legacy JOURNAL preference is preserved in source payload but not normalized into duplicate portable records"
        return partial(collector.result(), "Room/preferences are read from separate generations; only Room rows share a transaction", *collector.limitations.toTypedArray())
    }
}

private class MapPortableAdapter : SnapshotPortableAdapter("MAP") {
    override fun export(payload: JSONObject): PortableModuleResult {
        val collector = RecordCollector(moduleId)
        val places = prefArray(payload, "dikora_local", "saved_places")
        addRows(collector, "MAP_PLACE", places)
        val maps = payload.optJSONArray("offlineMaps")
        addRows(collector, "MAP_OFFLINE_MAP", maps)
        if ((payload.optJSONObject("stores")?.optJSONObject("dikora_map_viewport_v1")?.length() ?: 0) > 0) {
            collector.limitations += "Viewport preference is preserved only in the legacy source payload"
        }
        return partial(collector.result(), "Offline map parser/content compatibility is not verified", *collector.limitations.toTypedArray())
    }
}

private class GearPortableAdapter : SnapshotPortableAdapter("GEAR") {
    override fun export(payload: JSONObject): PortableModuleResult {
        val collector = RecordCollector(moduleId)
        val snapshot = prefObject(payload, "dikora_gear", "snapshot_v1")
        val items = snapshot?.optJSONArray("items")
        val itemIds = items?.let { rows -> (0 until rows.length()).mapNotNull { rows.optJSONObject(it)?.optString("id") }.toSet() }.orEmpty()
        addRows(collector, "GEAR_ITEM", items)
        addRows(collector, "GEAR_KIT", snapshot?.optJSONArray("kits")) { row ->
            val ids = row.optJSONArray("itemIds") ?: JSONArray()
            (0 until ids.length()).mapNotNull { index -> ref("KIT_CONTAINS_ITEM", "GEAR", "GEAR_ITEM", ids.optString(index), required = true) }
        }
        val maintenance = prefArray(payload, "dikora_gear_maintenance", "events_v1")
        addRows(collector, "GEAR_MAINTENANCE_EVENT", maintenance) { row ->
            listOfNotNull(ref("MAINTENANCE_FOR_ITEM", "GEAR", "GEAR_ITEM", row.optString("gearItemId"), required = true))
        }
        val favorites = prefArray(payload, "dikora_gear", "favorite_item_ids_v1")
        addFavoriteRows(collector, "GEAR_FAVORITE", "GEAR_ITEM", favorites)
        if (items != null && itemIds.size != items.length()) collector.limitations += "Some inventory rows lack stable IDs"
        return partial(collector.result(), "JOURNAL snapshots and PLANNER references are not rewritten", *collector.limitations.toTypedArray())
    }
}

private class PlannerPortableAdapter : SnapshotPortableAdapter("PLANNER") {
    override fun export(payload: JSONObject): PortableModuleResult {
        val collector = RecordCollector(moduleId)
        val plans = prefArray(payload, "dikora_planner", "plans_v1")
        addRows(collector, "PLANNER_PLAN", plans) { row ->
            buildList {
                ref("PLAN_USES_PLACE", "MAP", "MAP_PLACE", row.optString("placeId"))?.let(::add)
                val kitIds = row.optJSONArray("gearKitIds") ?: JSONArray()
                for (i in 0 until kitIds.length()) ref("PLAN_USES_GEAR_KIT", "GEAR", "GEAR_KIT", kitIds.optString(i))?.let(::add)
                val outingIds = row.optJSONArray("linkedOutingIds") ?: JSONArray()
                for (i in 0 until outingIds.length()) ref("PLAN_LINKS_OUTING", "JOURNAL", "JOURNAL_OUTING", outingIds.optString(i))?.let(::add)
            }
        }
        if (plans != null) for (i in 0 until plans.length()) {
            val plan = plans.optJSONObject(i)
            if (plan == null) {
                collector.limitations += "Planner row ${i + 1} is invalid"
                continue
            }
            val planId = plan.optString("id").takeIf { it.isNotBlank() && it != "null" }
            if (planId == null) {
                collector.limitations += "Planner row ${i + 1} lacks a stable ID"
                continue
            }
            val checklist = plan.optJSONArray("checklist") ?: JSONArray()
            for (j in 0 until checklist.length()) {
                val item = checklist.optJSONObject(j)
                val itemId = item?.optString("id")?.takeIf { it.isNotBlank() && it != "null" }
                if (item == null || itemId == null) {
                    collector.limitations += "Planner checklist item ${i + 1}.${j + 1} lacks a stable ID"
                    continue
                }
                collector.add("PLANNER_CHECKLIST_ITEM", compositeStableId(planId, itemId), portableCopy(item),
                    listOf(PortableReference("CHECKLIST_ITEM_OF_PLAN", "PLANNER", "PLANNER_PLAN", planId, required = true)))
            }
        }
        addFavoriteRows(collector, "PLANNER_FAVORITE", "PLANNER_PLAN", prefArray(payload, "dikora_planner_favorites", "favorite_plan_ids_v1"))
        val states = prefArray(payload, "dikora_planner_gear_prep", "item_states_v1")
        if (states != null) for (i in 0 until states.length()) {
            val row = states.optJSONObject(i)
            if (row == null) {
                collector.limitations += "Planner preparation row ${i + 1} is invalid"
                continue
            }
            val planId = row.optString("planId").takeIf { it.isNotBlank() && it != "null" }
            val itemId = row.optString("gearItemId").takeIf { it.isNotBlank() && it != "null" }
            if (planId == null || itemId == null) {
                collector.limitations += "Planner preparation row ${i + 1} lacks stable linked IDs"
                continue
            }
            collector.add("PLANNER_GEAR_PREPARATION", compositeStableId(planId, itemId), portableCopy(row), listOf(
                PortableReference("PREPARATION_FOR_PLAN", "PLANNER", "PLANNER_PLAN", planId, required = true),
                PortableReference("PREPARATION_FOR_ITEM", "GEAR", "GEAR_ITEM", itemId, required = true)
            ))
        }
        val links = prefObject(payload, "dikora_planner_trip_links", "trip_links_v1")?.optJSONArray("links")
        if (links != null && links.length() > 0) collector.limitations += "Explicit trip links are represented in Relationship Manifest; source sidecar remains in legacy payload"
        return partial(collector.result(), "Some planner sidecar layouts/one-to-many semantics remain raw and require adapter-specific migration review", *collector.limitations.toTypedArray())
    }
}

private class KnowledgePortableAdapter : SnapshotPortableAdapter("KNOWLEDGE") {
    override fun export(payload: JSONObject): PortableModuleResult {
        val collector = RecordCollector(moduleId)
        addRows(collector, "KNOWLEDGE_PERSONAL", prefArray(payload, "dikora_knowledge_personal", "personal_v1"), idField = "articleId") { row ->
            listOf(externalArticle(row.optString("articleId")))
        }
        val collectionDoc = prefObject(payload, "dikora_knowledge_collections", "collections_v1")
        addRows(collector, "KNOWLEDGE_COLLECTION", collectionDoc?.optJSONArray("collections")) { row ->
            val ids = row.optJSONArray("articleIds") ?: JSONArray()
            (0 until ids.length()).map { index -> externalArticle(ids.optString(index)) }
        }
        val catalog = prefObject(payload, "dikora_knowledge_catalog", "catalog_v1")
        if (catalog != null) {
            val catalogHeader = portableCopy(catalog).also { it.remove("articles") }
            collector.add("KNOWLEDGE_CATALOG", "catalog-v1", catalogHeader)
            addRows(collector, "KNOWLEDGE_ARTICLE", catalog.optJSONArray("articles")) { row ->
                listOf(PortableReference("ARTICLE_IN_CATALOG", "KNOWLEDGE", "KNOWLEDGE_CATALOG", "catalog-v1", required = true))
            }
        }
        val searchWrapper = payload.optJSONObject("stores")?.optJSONObject("dikora_knowledge_search")?.optJSONObject("queries_v1")
        val searches = prefArray(payload, "dikora_knowledge_search", "queries_v1")
        if (searchWrapper != null && searches != null) {
            collector.add("KNOWLEDGE_SEARCH_HISTORY", "queries-v1", JSONObject().put("queries", JSONArray(searches.toString())))
            if (searches.length() > 0) collector.limitations += "Search history remains a single ordered dataset because individual query rows have no stable IDs"
        }
        payload.optJSONObject("stores")?.optJSONObject("dikora_knowledge_preferences")?.optJSONObject("reader_text_scale_percent")?.let { scale ->
            collector.add("KNOWLEDGE_PREFERENCES", "reader-preferences-v1", JSONObject().put("reader_text_scale_percent", portableCopy(scale)))
        }
        return partial(collector.result(), "Bundled image assets are references to app assets and are not embedded as user media", *collector.limitations.toTypedArray())
    }
}

private class WeatherPortableAdapter : SnapshotPortableAdapter("WEATHER") {
    override fun export(payload: JSONObject): PortableModuleResult {
        val collector = RecordCollector(moduleId)
        val weather = prefObject(payload, "dikora_weather", "weather_v1")
        addRows(collector, "WEATHER_LOCATION", weather?.optJSONArray("locations")) { row ->
            listOfNotNull(ref("LOCATION_USES_PLACE", "MAP", "MAP_PLACE", row.optString("mapPlaceId")))
        }
        addRows(collector, "WEATHER_FORECAST", weather?.optJSONArray("forecasts"), idField = "locationId") { row ->
            listOf(PortableReference("FORECAST_FOR_LOCATION", "WEATHER", "WEATHER_LOCATION", row.optString("locationId"), required = true))
        }
        addRows(collector, "WEATHER_OBSERVATION", weather?.optJSONArray("observations")) { row ->
            listOfNotNull(
                ref("OBSERVATION_AT_PLACE", "MAP", "MAP_PLACE", row.optString("mapPlaceId")),
                ref("OBSERVATION_DURING_OUTING", "JOURNAL", "JOURNAL_OUTING", row.optString("outingId"))
            )
        }
        return partial(collector.result(), "Saved forecast/cache rows are included, but provider freshness and a shared snapshot generation are not portable", *collector.limitations.toTypedArray())
    }
}

private class SafetyPortableAdapter : SnapshotPortableAdapter("SAFETY") {
    override fun export(payload: JSONObject): PortableModuleResult {
        val collector = RecordCollector(moduleId)
        val safety = prefObject(payload, "dikora_safety", "safety_v1")
        addRows(collector, "SAFETY_PLAN", safety?.optJSONArray("plans"))
        addRows(collector, "SAFETY_CONTACT", safety?.optJSONArray("contacts"))
        val groups = safety?.optJSONArray("checklists")
        if (groups != null) for (i in 0 until groups.length()) {
            val group = groups.optJSONObject(i)
            if (group == null) {
                collector.limitations += "SAFETY checklist group ${i + 1} is invalid"
                continue
            }
            val kind = group.optString("kind").takeIf { it.isNotBlank() && it != "null" }
            if (kind == null) {
                collector.limitations += "SAFETY checklist group ${i + 1} has no stable kind"
                continue
            }
            collector.add("SAFETY_CHECKLIST_GROUP", kind, portableCopy(group).also { it.remove("items") })
            val items = group.optJSONArray("items")
            if (items == null) {
                collector.limitations += "SAFETY checklist group $kind has no item list"
                continue
            }
            for (j in 0 until items.length()) {
                val item = items.optJSONObject(j)
                val itemId = item?.optString("id")?.takeIf { it.isNotBlank() && it != "null" }
                if (item == null || itemId == null) {
                    collector.limitations += "SAFETY checklist item $kind.${j + 1} has no stable ID"
                    continue
                }
                collector.add("SAFETY_CHECKLIST_ITEM", compositeStableId(kind, itemId), portableCopy(item), listOf(
                    PortableReference("CHECKLIST_ITEM_OF_GROUP", "SAFETY", "SAFETY_CHECKLIST_GROUP", kind, required = true)
                ))
            }
        }
        return partial(collector.result(), "Android notification permission/scheduled reminder state is OS-owned and not exported; contact privacy and external planner links still need workflow review", *collector.limitations.toTypedArray())
    }
}

private class CommunityPortableAdapter : SnapshotPortableAdapter("COMMUNITY") {
    override fun export(payload: JSONObject): PortableModuleResult {
        val collector = RecordCollector(moduleId)
        val community = prefObject(payload, "dikora_community", "community_v1")
        community?.optJSONObject("profile")?.let { profile ->
            val id = profile.optString("id").takeIf { it.isNotBlank() && it != "null" }
            if (id == null) collector.limitations += "Community profile has no stable ID"
            else collector.add("COMMUNITY_PROFILE", id, portableCopy(profile))
        }
        addRows(collector, "COMMUNITY_DRAFT", community?.optJSONArray("drafts")) { row ->
            buildList {
                ref("DRAFT_REFERENCES_OUTING", "JOURNAL", "JOURNAL_OUTING", row.optString("outingId"))?.let(::add)
                ref("DRAFT_REFERENCES_PLACE", "MAP", "MAP_PLACE", row.optString("mapPlaceId"))?.let(::add)
                ref("DRAFT_REFERENCES_GEAR_ITEM", "GEAR", "GEAR_ITEM", row.optString("gearItemId"))?.let(::add)
                ref("DRAFT_REFERENCES_GEAR_KIT", "GEAR", "GEAR_KIT", row.optString("gearKitId"))?.let(::add)
                row.optString("knowledgeArticleId").takeIf { it.isNotBlank() && it != "null" }?.let { add(externalArticle(it)) }
                ref("DRAFT_REFERENCES_WEATHER", "WEATHER", "WEATHER_OBSERVATION", row.optString("weatherObservationId"))?.let(::add)
            }
        }
        community?.optJSONObject("settings")?.let { settings ->
            collector.add("COMMUNITY_SETTINGS", "settings-v1", portableCopy(settings))
        }
        return partial(collector.result(), "Publication/server state is not portable in this local-only contract", *collector.limitations.toTypedArray())
    }
}

private class IntelligencePortableAdapter : SnapshotPortableAdapter("INTELLIGENCE") {
    override fun export(payload: JSONObject): PortableModuleResult {
        val collector = RecordCollector(moduleId)
        val snapshot = prefObject(payload, "dikora_ai", "ai_snapshot_v1")
        val conversations = snapshot?.optJSONArray("conversations")
        if (conversations != null) for (i in 0 until conversations.length()) {
            val conversation = conversations.optJSONObject(i)
            val conversationId = conversation?.optString("id")?.takeIf { it.isNotBlank() && it != "null" }
            if (conversation == null || conversationId == null) {
                collector.limitations += "INTELLIGENCE conversation ${i + 1} has no stable ID"
                continue
            }
            val context = conversation.optJSONObject("context")
            val conversationPayload = portableCopy(conversation).also { it.remove("messages") }
            val contextRefs = listOfNotNull(aiReference(context?.optString("module"), context?.optString("recordId"), "CONVERSATION_CONTEXT"))
            collector.add("INTELLIGENCE_CONVERSATION", conversationId, conversationPayload, contextRefs)
            val messages = conversation.optJSONArray("messages") ?: JSONArray()
            for (j in 0 until messages.length()) {
                val message = messages.optJSONObject(j)
                val messageId = message?.optString("id")?.takeIf { it.isNotBlank() && it != "null" }
                if (message == null || messageId == null) {
                    collector.limitations += "INTELLIGENCE message ${i + 1}.${j + 1} has no stable ID"
                    continue
                }
                val messageRefs = mutableListOf(PortableReference("MESSAGE_OF_CONVERSATION", "INTELLIGENCE", "INTELLIGENCE_CONVERSATION", conversationId, required = true))
                messageRefs += aiReferences(message.optJSONArray("sources"))
                collector.add("INTELLIGENCE_MESSAGE", compositeStableId(conversationId, messageId), portableCopy(message), messageRefs)
            }
        }
        snapshot?.optJSONObject("preferences")?.let { collector.add("INTELLIGENCE_PREFERENCES", "preferences-v1", portableCopy(it)) }
        return partial(collector.result(), "Sensitive conversation text and source references need privacy and retention review", *collector.limitations.toTypedArray())
    }

    private fun aiReferences(sources: JSONArray?): List<PortableReference> = buildList {
        if (sources == null) return@buildList
        for (i in 0 until sources.length()) {
            val source = sources.optJSONObject(i) ?: continue
            aiReference(source.optString("module"), source.optString("id"), "AI_MESSAGE_SOURCE")?.let(::add)
        }
    }

    private fun aiReference(moduleRaw: String?, idRaw: String?, relation: String): PortableReference? {
        val module = moduleRaw?.takeIf { it in setOf("JOURNAL", "MAP", "GEAR", "PLANNER", "KNOWLEDGE", "WEATHER", "SAFETY", "COMMUNITY") } ?: return null
        val id = idRaw?.takeIf { it.isNotBlank() && it != "null" } ?: return null
        // AiSource persists module + ID but not entity type; don't guess the target's domain type.
        return PortableReference(relation, module, "UNRESOLVED_ENTITY_TYPE", id, externalTargetAllowed = true)
    }
}

/** Converts real v1 snapshot shapes without regenerating or rewriting stable source IDs. */
object PortableDataContractBuilder {
    const val PORTABLE_CONTRACT_SCHEMA = 1
    val requiredModules = listOf("JOURNAL", "MAP", "GEAR", "PLANNER", "KNOWLEDGE", "WEATHER", "SAFETY", "COMMUNITY", "INTELLIGENCE")

    internal fun build(
        payloads: Map<String, JSONObject>,
        mediaInputs: List<PortableMediaInput>,
        relationshipPayload: JSONObject?
    ): PortableDataSnapshot {
        val moduleResults = requiredModules.map { module ->
            val payload = payloads[module]
            val adapter = PortableModuleAdapters.forModule(module)
            when {
                payload == null -> PortableModuleResult(module, PortableDataStatus.UNSUPPORTED, emptyList(), listOf("Required module snapshot is missing"))
                adapter == null -> PortableModuleResult(module, PortableDataStatus.UNSUPPORTED, emptyList(), listOf("No adapter registered"))
                else -> runCatching { adapter.export(payload) }.getOrElse { error ->
                    PortableModuleResult(module, PortableDataStatus.PARTIAL, emptyList(), listOf("Adapter failed: ${error.message ?: error.javaClass.simpleName}"))
                }
            }
        }
        val initialRecords = attachSidecarReferences(moduleResults.flatMap { it.records }, relationshipPayload)
        val mediaByRecord = attachMediaReferences(initialRecords, mediaInputs)
        val records = initialRecords.map { record -> record.copy(mediaReferences = mediaByRecord[record.key].orEmpty()) }
        val media = buildMediaManifest(records, mediaInputs)
        val relationships = buildRelationships(records, relationshipPayload)
        val relationshipCheck = PortableRelationshipValidator.validate(records, relationships)
        val moduleStatuses = moduleResults.map { result ->
            val relationshipIssues = relationships.filter { it.sourceModule == result.moduleId && it.status != PortableRelationshipStatus.VALID }
            val extra = relationshipIssues.map { "Relationship ${it.relationshipId}: ${it.status}" }
            PortableModuleStatus(
                result.moduleId,
                if (result.status == PortableDataStatus.UNSUPPORTED) PortableDataStatus.UNSUPPORTED else PortableDataStatus.PARTIAL,
                1,
                result.records.size,
                result.records.map { it.stableId },
                (result.limitations + extra).distinct()
            )
        }
        val globalLimits = buildList {
            add("This contract is normalized from Stage 27 allowlisted snapshots; not every store field has a proven portable serializer")
            add("No restore/merge apply adapter or cross-store rollback exists")
            if (relationshipCheck.any { it.status != PortableRelationshipStatus.VALID }) {
                add("Relationship graph contains missing, duplicate, cyclic, or externally unverified edges")
            }
            addAll(moduleStatuses.flatMap { it.limitations }.distinct())
        }
        val status = when {
            moduleStatuses.any { it.status == PortableDataStatus.INVALID } -> PortableDataStatus.INVALID
            moduleStatuses.any { it.status == PortableDataStatus.UNSUPPORTED } -> PortableDataStatus.UNSUPPORTED
            moduleStatuses.any { it.status != PortableDataStatus.COMPLETE } || relationshipCheck.any { it.status != PortableRelationshipStatus.VALID } -> PortableDataStatus.PARTIAL
            else -> PortableDataStatus.COMPLETE
        }
        return PortableDataSnapshot(status, moduleStatuses, records, media, relationshipCheck, globalLimits)
    }

    fun toJson(snapshot: PortableDataSnapshot): JSONObject = JSONObject()
        .put("schemaVersion", PORTABLE_CONTRACT_SCHEMA)
        .put("status", snapshot.status.name)
        .put("modules", JSONArray().apply { snapshot.modules.forEach { put(moduleStatusJson(it)) } })
        .put("records", JSONArray().apply { snapshot.records.forEach { put(recordJson(it)) } })
        .put("mediaManifest", JSONArray().apply { snapshot.media.forEach { put(mediaJson(it)) } })
        .put("relationshipManifest", JSONArray().apply { snapshot.relationships.forEach { put(relationshipJson(it)) } })
        .put("limitations", JSONArray().apply { snapshot.limitations.forEach(::put) })

    fun parse(json: JSONObject): PortableDataSnapshot {
        val version = json.optInt("schemaVersion", -1)
        require(version == PORTABLE_CONTRACT_SCHEMA) { "Unsupported portable contract schema $version" }
        val status = PortableDataStatus.valueOf(json.optString("status"))
        val modules = json.optJSONArray("modules") ?: throw JSONException("portable modules missing")
        val records = json.optJSONArray("records") ?: throw JSONException("portable records missing")
        val media = json.optJSONArray("mediaManifest") ?: throw JSONException("portable media manifest missing")
        val relationships = json.optJSONArray("relationshipManifest") ?: throw JSONException("portable relationship manifest missing")
        return PortableDataSnapshot(
            status,
            (0 until modules.length()).map { parseModuleStatus(modules.getJSONObject(it)) },
            (0 until records.length()).map { parseRecord(records.getJSONObject(it)) },
            (0 until media.length()).map { parseMedia(media.getJSONObject(it)) },
            (0 until relationships.length()).map { parseRelationship(relationships.getJSONObject(it)) },
            json.optJSONArray("limitations")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
        )
    }

    private fun attachMediaReferences(records: List<PortableRecord>, inputs: List<PortableMediaInput>): Map<PortableEntityKey, List<PortableMediaReference>> = records.associate { record ->
        val refs = inputs.filter { input ->
            when (record.entityType) {
                "JOURNAL_PHOTO" -> input.module == "JOURNAL" && input.sourceMediaId == record.stableId
                "MAP_PLACE" -> input.module == "MAP" && input.ownerRecordId == record.stableId && input.localReference != null
                "GEAR_ITEM" -> input.module == "GEAR" && input.ownerRecordId == record.stableId && input.localReference != null
                "WEATHER_OBSERVATION" -> input.module == "WEATHER" && input.ownerRecordId == record.stableId && input.localReference != null
                "COMMUNITY_PROFILE" -> input.module == "COMMUNITY" && input.ownerRecordId == record.stableId && input.localReference != null
                "COMMUNITY_DRAFT" -> input.module == "COMMUNITY" && input.ownerRecordId == record.stableId && input.localReference != null
                "MAP_OFFLINE_MAP" -> input.module == "MAP_OFFLINE" && input.ownerRecordId == record.stableId && input.localReference == null
                else -> false
            }
        }.map { it.mediaId() }
        record.key to refs.mapIndexed { position, id -> PortableMediaReference(mediaRole(record.entityType), id, position) }
    }

    private fun buildMediaManifest(records: List<PortableRecord>, inputs: List<PortableMediaInput>): List<PortableMediaManifestEntry> {
        val ownersByMedia = records.flatMap { record -> record.mediaReferences.map { it.mediaId to PortableMediaOwner(record.module, record.entityType, record.stableId) } }
            .groupBy({ it.first }, { it.second })
        return inputs.groupBy { it.mediaId() }.toSortedMap().mapNotNull { (mediaId, duplicates) ->
            val first = duplicates.first()
            val owners = ownersByMedia[mediaId].orEmpty().distinct()
            val owner = owners.firstOrNull() ?: PortableMediaOwner(first.module, "UNKNOWN_MEDIA_OWNER", first.ownerRecordId)
            PortableMediaManifestEntry(
                mediaId, owner, owners.drop(1), first.archivePath, duplicates.drop(1).map { it.archivePath },
                first.mimeType, first.byteSize, first.sha256, first.mimeType.substringAfter('/', first.mimeType),
                if (duplicates.all { it.verified && it.sha256 == first.sha256 && it.mimeType == first.mimeType }) PortableMediaVerificationStatus.VERIFIED else PortableMediaVerificationStatus.INVALID
            )
        }
    }

    private fun sidecarReferences(payload: JSONObject?): List<Pair<PortableEntityKey, PortableReference>> = buildList {
        payload?.optJSONArray("placeVisitLinks")?.let { rows ->
            for (i in 0 until rows.length()) {
                val row = rows.optJSONObject(i) ?: continue
                val outingId = row.optString("outingId").takeIf { it.isNotBlank() && it != "null" } ?: continue
                val placeId = row.optString("placeId").takeIf { it.isNotBlank() && it != "null" }
                val pending = !row.isNull("pendingUpdatedAt") && row.has("pendingUpdatedAt")
                add(PortableEntityKey("JOURNAL", "JOURNAL_OUTING", outingId) to PortableReference(
                    if (pending || placeId == null) "OUTING_VISITED_PLACE_PENDING" else "OUTING_VISITED_PLACE",
                    "MAP", "MAP_PLACE", placeId.orEmpty(), required = !pending && placeId != null
                ))
            }
        }
        payload?.optJSONObject("plannerTripLinks")?.optJSONObject("trip_links_v1")?.optString("value")?.takeIf { it.isNotBlank() && it != "null" }?.let { raw ->
            runCatching { JSONObject(raw).optJSONArray("links") }.getOrNull()?.let { rows ->
                for (i in 0 until rows.length()) {
                    val row = rows.optJSONObject(i) ?: continue
                    val type = row.optString("type")
                    val targetModule = when (type) { "SAFETY_PLAN" -> "SAFETY"; "KNOWLEDGE_ARTICLE" -> "KNOWLEDGE"; else -> continue }
                    val planId = row.optString("planId").takeIf { it.isNotBlank() && it != "null" } ?: continue
                    val targetId = row.optString("targetId").takeIf { it.isNotBlank() && it != "null" } ?: continue
                    val targetType = if (targetModule == "SAFETY") "SAFETY_PLAN" else "KNOWLEDGE_ARTICLE"
                    add(PortableEntityKey("PLANNER", "PLANNER_PLAN", planId) to PortableReference(
                        "PLANNER_EXPLICIT_$type", targetModule, targetType, targetId, externalTargetAllowed = targetModule == "KNOWLEDGE"
                    ))
                }
            }
        }
    }

    private fun attachSidecarReferences(records: List<PortableRecord>, payload: JSONObject?): List<PortableRecord> {
        val bySource = sidecarReferences(payload).groupBy({ it.first }, { it.second })
        return records.map { record -> record.copy(references = record.references + bySource[record.key].orEmpty()) }
    }

    private fun buildRelationships(records: List<PortableRecord>, relationshipPayload: JSONObject?): List<PortableRelationship> {
        val refs = records.flatMap { record -> record.references.map { record.key to it } }.toMutableList()
        val existingSources = records.mapTo(mutableSetOf()) { it.key }
        // Preserve sidecar edges whose source row is absent so the graph can explicitly report an orphan.
        refs += sidecarReferences(relationshipPayload).filter { it.first !in existingSources }
        return refs.map { (source, reference) ->
            val idText = listOf(source.module, source.entityType, source.stableId, reference.relationshipType, reference.targetModule, reference.targetEntityType, reference.targetStableId).joinToString("\u0000")
            PortableRelationship(
                "rel:" + sha256(idText.toByteArray(Charsets.UTF_8)).take(32), source.module, source.entityType, source.stableId,
                reference.relationshipType, reference.targetModule, reference.targetEntityType, reference.targetStableId,
                reference.required,
                if (reference.relationshipType.endsWith("_PENDING") || reference.targetStableId.isBlank()) PortableRelationshipStatus.UNKNOWN else PortableRelationshipStatus.VALID,
                reference.cycleForbidden, reference.exclusive, reference.externalTargetAllowed
            )
        }
    }

    private fun mediaRole(entityType: String): String = when (entityType) {
        "JOURNAL_PHOTO" -> "photo"
        "COMMUNITY_PROFILE" -> "avatar"
        "MAP_OFFLINE_MAP" -> "offline-map"
        else -> "photo"
    }

    private fun moduleStatusJson(value: PortableModuleStatus) = JSONObject()
        .put("module", value.module).put("status", value.status.name).put("schemaVersion", value.schemaVersion)
        .put("recordCount", value.recordCount).put("stableIds", JSONArray(value.stableIds))
        .put("limitations", JSONArray(value.limitations))

    private fun recordJson(value: PortableRecord) = JSONObject()
        .put("module", value.module).put("entityType", value.entityType).put("stableId", value.stableId)
        .put("schemaVersion", value.schemaVersion).put("payload", value.payload)
        .put("references", JSONArray().apply { value.references.forEach { put(referenceJson(it)) } })
        .put("mediaReferences", JSONArray().apply { value.mediaReferences.forEach { put(JSONObject().put("role", it.role).put("mediaId", it.mediaId).put("position", it.position ?: JSONObject.NULL)) } })

    private fun referenceJson(value: PortableReference) = JSONObject()
        .put("relationshipType", value.relationshipType).put("targetModule", value.targetModule).put("targetEntityType", value.targetEntityType)
        .put("targetStableId", value.targetStableId).put("required", value.required).put("externalTargetAllowed", value.externalTargetAllowed)
        .put("cycleForbidden", value.cycleForbidden).put("exclusive", value.exclusive)

    private fun relationshipJson(value: PortableRelationship) = JSONObject()
        .put("relationshipId", value.relationshipId).put("sourceModule", value.sourceModule).put("sourceEntityType", value.sourceEntityType)
        .put("sourceStableId", value.sourceStableId).put("relationshipType", value.relationshipType)
        .put("targetModule", value.targetModule).put("targetEntityType", value.targetEntityType).put("targetStableId", value.targetStableId)
        .put("required", value.required).put("status", value.status.name).put("cycleForbidden", value.cycleForbidden).put("exclusive", value.exclusive)
        .put("externalTargetAllowed", value.externalTargetAllowed)

    private fun mediaJson(value: PortableMediaManifestEntry) = JSONObject()
        .put("mediaId", value.mediaId)
        .put("owner", JSONObject().put("module", value.owner.module).put("entityType", value.owner.entityType).put("stableId", value.owner.stableId))
        .put("additionalOwners", JSONArray().apply { value.additionalOwners.forEach { put(JSONObject().put("module", it.module).put("entityType", it.entityType).put("stableId", it.stableId)) } })
        .put("archivePath", value.archivePath).put("duplicatePaths", JSONArray(value.duplicatePaths))
        .put("mimeType", value.mimeType).put("byteSize", value.byteSize).put("sha256", value.sha256)
        .put("format", value.format).put("verificationStatus", value.verificationStatus.name)

    private fun parseModuleStatus(o: JSONObject) = PortableModuleStatus(
        o.getString("module"), PortableDataStatus.valueOf(o.getString("status")), o.getInt("schemaVersion"), o.getInt("recordCount"),
        o.optJSONArray("stableIds")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty(),
        o.optJSONArray("limitations")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
    )

    private fun parseRecord(o: JSONObject): PortableRecord {
        val refs = o.optJSONArray("references") ?: JSONArray()
        val mediaRefs = o.optJSONArray("mediaReferences") ?: JSONArray()
        return PortableRecord(o.getString("module"), o.getString("entityType"), o.getString("stableId"), o.getInt("schemaVersion"), o.getJSONObject("payload"),
            (0 until refs.length()).map { i -> refs.getJSONObject(i).let { PortableReference(it.getString("relationshipType"), it.getString("targetModule"), it.getString("targetEntityType"), it.getString("targetStableId"), it.optBoolean("required"), it.optBoolean("externalTargetAllowed"), it.optBoolean("cycleForbidden"), it.optBoolean("exclusive")) } },
            (0 until mediaRefs.length()).map { i -> mediaRefs.getJSONObject(i).let { entry ->
                PortableMediaReference(entry.getString("role"), entry.getString("mediaId"), if (entry.isNull("position")) null else entry.getInt("position"))
            } })
    }

    private fun parseMedia(o: JSONObject): PortableMediaManifestEntry {
        fun owner(v: JSONObject) = PortableMediaOwner(v.getString("module"), v.getString("entityType"), v.getString("stableId"))
        val extras = o.optJSONArray("additionalOwners") ?: JSONArray()
        val duplicates = o.optJSONArray("duplicatePaths") ?: JSONArray()
        return PortableMediaManifestEntry(o.getString("mediaId"), owner(o.getJSONObject("owner")),
            (0 until extras.length()).map { owner(extras.getJSONObject(it)) }, o.getString("archivePath"),
            (0 until duplicates.length()).map { duplicates.getString(it) }, o.getString("mimeType"), o.getLong("byteSize"),
            o.getString("sha256"), o.getString("format"), PortableMediaVerificationStatus.valueOf(o.getString("verificationStatus")))
    }

    private fun parseRelationship(o: JSONObject) = PortableRelationship(
        o.getString("relationshipId"), o.getString("sourceModule"), o.getString("sourceEntityType"), o.getString("sourceStableId"),
        o.getString("relationshipType"), o.getString("targetModule"), o.getString("targetEntityType"), o.getString("targetStableId"),
        o.optBoolean("required"), PortableRelationshipStatus.valueOf(o.getString("status")), o.optBoolean("cycleForbidden"), o.optBoolean("exclusive"),
        o.optBoolean("externalTargetAllowed")
    )
}

object PortableRelationshipValidator {
    fun validate(records: List<PortableRecord>, relationships: List<PortableRelationship>): List<PortableRelationship> {
        val keys = records.map { it.key }.toSet()
        val duplicateKeys = records.groupBy { it.key }.filterValues { it.size > 1 }.keys
        val duplicateRelationshipIds = relationships.groupBy { it.relationshipId }.filterValues { it.size > 1 }.keys
        val duplicateEdges = relationships.groupBy { listOf(it.sourceModule, it.sourceEntityType, it.sourceStableId, it.relationshipType, it.targetModule, it.targetEntityType, it.targetStableId) }
            .filterValues { it.size > 1 }.values.flatten().map { it.relationshipId }.toSet()
        val statuses = relationships.map { relation ->
            val source = PortableEntityKey(relation.sourceModule, relation.sourceEntityType, relation.sourceStableId)
            val target = PortableEntityKey(relation.targetModule, relation.targetEntityType, relation.targetStableId)
            val status = when {
                relation.relationshipId in duplicateRelationshipIds || relation.relationshipId in duplicateEdges -> PortableRelationshipStatus.DUPLICATE
                relation.status == PortableRelationshipStatus.UNKNOWN || relation.targetStableId.isBlank() -> PortableRelationshipStatus.UNKNOWN
                source in duplicateKeys || source !in keys -> PortableRelationshipStatus.SOURCE_MISSING
                target in duplicateKeys -> PortableRelationshipStatus.TARGET_MISSING
                target !in keys && relation.externalTargetAllowed -> PortableRelationshipStatus.EXTERNAL_UNVERIFIED
                target !in keys && relation.required -> PortableRelationshipStatus.TARGET_MISSING
                target !in keys -> PortableRelationshipStatus.OPTIONAL_TARGET_MISSING
                else -> PortableRelationshipStatus.VALID
            }
            relation.copy(status = status)
        }.toMutableList()
        val forbidden = statuses.filter { it.cycleForbidden && it.status in setOf(PortableRelationshipStatus.VALID, PortableRelationshipStatus.DUPLICATE) }
        val graph = forbidden.groupBy({ it.relationshipType }, { it })
        graph.values.flatten().forEach { edge ->
            if (hasPath(edge.targetModule + ":" + edge.targetEntityType + ":" + edge.targetStableId,
                    edge.sourceModule + ":" + edge.sourceEntityType + ":" + edge.sourceStableId,
                    graph[edge.relationshipType].orEmpty())) {
                val index = statuses.indexOfFirst { it.relationshipId == edge.relationshipId }
                if (index >= 0 && statuses[index].status == PortableRelationshipStatus.VALID) statuses[index] = edge.copy(status = PortableRelationshipStatus.CYCLE)
            }
        }
        return statuses
    }

    private fun hasPath(start: String, target: String, edges: List<PortableRelationship>): Boolean {
        val visited = mutableSetOf<String>()
        fun visit(node: String): Boolean {
            if (node == target) return true
            if (!visited.add(node)) return false
            return edges.any { key(it.sourceModule, it.sourceEntityType, it.sourceStableId) == node && visit(key(it.targetModule, it.targetEntityType, it.targetStableId)) }
        }
        return visit(start)
    }

    private fun key(module: String, entity: String, id: String) = "$module:$entity:$id"
}

object PortableDataContractValidator {
    fun validate(snapshot: PortableDataSnapshot, archivePaths: Set<String>? = null): List<String> = buildList {
        if (snapshot.modules.map { it.module }.toSet() != PortableDataContractBuilder.requiredModules.toSet() || snapshot.modules.size != PortableDataContractBuilder.requiredModules.size) {
            add("Required portable module status list is incomplete or duplicated")
        }
        snapshot.modules.forEach { module ->
            val moduleRecords = snapshot.records.filter { it.module == module.module }
            if (module.recordCount != moduleRecords.size || module.stableIds != moduleRecords.map { it.stableId }) {
                add("Module record count/stable ID index does not match records for ${module.module}")
            }
        }
        if (snapshot.status == PortableDataStatus.COMPLETE && snapshot.modules.any { it.status != PortableDataStatus.COMPLETE }) {
            add("Archive cannot be COMPLETE while a required module is not COMPLETE")
        }
        if (snapshot.status == PortableDataStatus.COMPLETE && snapshot.relationships.any { it.status != PortableRelationshipStatus.VALID }) {
            add("Archive cannot be COMPLETE while any relationship is unresolved")
        }
        val edgeKeys = snapshot.relationships.map { listOf(it.sourceModule, it.sourceEntityType, it.sourceStableId, it.relationshipType,
            it.targetModule, it.targetEntityType, it.targetStableId, it.required, it.externalTargetAllowed, it.cycleForbidden, it.exclusive) }.toSet()
        snapshot.records.forEach { record -> record.references.forEach { reference ->
            val expected = listOf(record.module, record.entityType, record.stableId, reference.relationshipType,
                reference.targetModule, reference.targetEntityType, reference.targetStableId, reference.required,
                reference.externalTargetAllowed, reference.cycleForbidden, reference.exclusive)
            if (expected !in edgeKeys) add("Relationship manifest omits or changes ${reference.relationshipType} from ${record.module}/${record.stableId}")
        } }
        val keys = snapshot.records.map { it.key }
        if (keys.size != keys.toSet().size) add("Duplicate portable stable record identity")
        if (snapshot.records.any { it.stableId.isBlank() || it.schemaVersion < 1 }) add("Portable record has an invalid stable ID or schema")
        val mediaById = snapshot.media.groupBy { it.mediaId }
        val recordKeys = snapshot.records.map { it.key }.toSet()
        val allMediaPaths = snapshot.media.flatMap { listOf(it.archivePath) + it.duplicatePaths }
        if (allMediaPaths.size != allMediaPaths.toSet().size) add("Media manifest contains duplicate archive paths")
        fun ownerKey(owner: PortableMediaOwner) = PortableEntityKey(owner.module, owner.entityType, owner.stableId)
        snapshot.media.forEach { media ->
            if (ownerKey(media.owner) !in recordKeys || media.additionalOwners.any { ownerKey(it) !in recordKeys }) add("Media manifest has a missing owner record: ${media.mediaId}")
            if (media.mediaId.isBlank() || media.owner.stableId.isBlank() || media.archivePath.isBlank() || media.byteSize < 1 || !media.sha256.matches(Regex("[0-9a-f]{64}"))) add("Invalid media manifest metadata for ${media.archivePath}")
            if (archivePaths != null && (media.archivePath !in archivePaths || media.duplicatePaths.any { it !in archivePaths })) add("Media manifest points to a missing archive entry: ${media.archivePath}")
            if (media.verificationStatus != PortableMediaVerificationStatus.VERIFIED) add("Media verification failed for ${media.mediaId}")
        }
        mediaById.filterValues { entries -> entries.map { it.sha256 }.distinct().size > 1 }.keys.forEach { add("Duplicate mediaId has conflicting checksums: $it") }
        val manifestMediaIds = mediaById.keys
        snapshot.records.forEach { record ->
            record.mediaReferences.filter { it.mediaId !in manifestMediaIds }.forEach { add("Record ${record.module}/${record.stableId} references missing media ${it.mediaId}") }
            record.mediaReferences.groupBy { it.role }.forEach { (role, refs) ->
                val positions = refs.mapNotNull { it.position }
                if (refs.any { it.position != null && it.position < 0 } || positions.distinct().size != positions.size ||
                    (refs.size > 1 && positions.size != refs.size) ||
                    (positions.isNotEmpty() && positions.sorted() != refs.indices.toList())) {
                    add("Record ${record.module}/${record.stableId} has ambiguous media positions for role $role")
                }
            }
        }
    }
}

/** Operation lifecycle state for failure recovery and transactional audit. */
enum class RestoreOperationState {
    PREPARING,
    VALIDATING,
    STAGED,
    SWITCHING,
    VERIFYING,
    COMMITTED,
    ROLLING_BACK,
    ROLLED_BACK,
    FAILED_RECOVERABLE,
    FAILED_MANUAL_RECOVERY
}

/** Journal entry representing an active or completed restore/merge lifecycle step. */
data class RestoreJournalEntry(
    val operationId: String,
    val mode: String, // "FULL_RESTORE" or "MERGE"
    val state: RestoreOperationState,
    val timestamp: Long,
    val stagedGenerationId: String? = null,
    val backupId: String? = null,
    val details: String? = null
)

/** Readiness interface only. No implementation can pass the gate in this release. */
interface PortableRestoreSafetyEvidence {
    val stagingAvailable: Boolean
    val allModulesVerified: Boolean
    val allMediaVerified: Boolean
    val allRelationshipsVerified: Boolean
    val rollbackProven: Boolean
    val exclusiveOperationGuardAvailable: Boolean
}

interface RestoreStagingCoordinator {
    fun isStagingAvailable(): Boolean
}

interface RestoreRollbackCoordinator {
    fun isRollbackProven(): Boolean
}

interface RestoreOperationGuard {
    fun isExclusiveGuardActive(): Boolean
}

class EvaluatedRestoreSafetyEvidence(
    val dataContractValid: Boolean,
    val archiveComplete: Boolean,
    val mediaValid: Boolean,
    val relationshipsValid: Boolean,
    val relationshipIntegrityValid: Boolean,
    val consistencyConsistent: Boolean,
    private val stagingCoordinator: RestoreStagingCoordinator? = null,
    private val rollbackCoordinator: RestoreRollbackCoordinator? = null,
    private val exclusiveOperationCoordinator: RestoreOperationGuard? = null
) : PortableRestoreSafetyEvidence {
    override val stagingAvailable: Boolean
        get() = stagingCoordinator?.isStagingAvailable() ?: false

    override val allModulesVerified: Boolean
        get() = dataContractValid && archiveComplete && consistencyConsistent

    override val allMediaVerified: Boolean
        get() = mediaValid

    override val allRelationshipsVerified: Boolean
        get() = relationshipsValid && relationshipIntegrityValid

    override val rollbackProven: Boolean
        get() = rollbackCoordinator?.isRollbackProven() ?: false

    override val exclusiveOperationGuardAvailable: Boolean
        get() = exclusiveOperationCoordinator?.isExclusiveGuardActive() ?: false
}

data class PortableRestorePlan(val status: PortableDataStatus, val reasons: List<String>)

object PortableRestoreGate {
    fun assess(evidence: PortableRestoreSafetyEvidence?): PortableRestorePlan {
        val reasons = buildList {
            if (evidence == null) add("No restore transaction coordinator is implemented")
            else {
                if (!evidence.stagingAvailable) add("Staging is unavailable")
                if (!evidence.allModulesVerified) add("Not all modules are verified")
                if (!evidence.allMediaVerified) add("Media verification is incomplete")
                if (!evidence.allRelationshipsVerified) add("Relationship verification is incomplete")
                if (!evidence.rollbackProven) add("Rollback is not proven")
                if (!evidence.exclusiveOperationGuardAvailable) add("Concurrent operation guard is unavailable")
            }
        }
        return PortableRestorePlan(if (reasons.isEmpty()) PortableDataStatus.COMPLETE else PortableDataStatus.UNSUPPORTED, reasons)
    }
}

private fun addFavoriteRows(collector: RecordCollector, entityType: String, targetEntity: String, ids: JSONArray?) {
    if (ids == null) return
    for (i in 0 until ids.length()) {
        val id = ids.optString(i).takeIf { it.isNotBlank() && it != "null" } ?: continue
        collector.add(entityType, id, JSONObject().put("targetStableId", id), listOf(PortableReference("FAVORITES", entityType.removeSuffix("_FAVORITE"), targetEntity, id)))
    }
}

private fun portableCopy(value: JSONObject): JSONObject = portableValue(value) as JSONObject
private fun portableValue(value: Any?): Any? = when (value) {
    is JSONObject -> JSONObject().also { out ->
        value.keys().forEach { key ->
            if (key !in setOf("photoFileName", "photoFileNames", "localFileName", "avatarFileName", "archivePath")) out.put(key, portableValue(value.opt(key)))
        }
    }
    is JSONArray -> JSONArray().also { out -> for (i in 0 until value.length()) out.put(portableValue(value.opt(i))) }
    JSONObject.NULL -> JSONObject.NULL
    else -> value
}

private fun stringArray(array: JSONArray?): List<String> = array?.let { (0 until it.length()).mapNotNull { i -> it.optString(i).takeIf(String::isNotBlank) } }.orEmpty()
private fun compositeStableId(vararg ids: String): String = ids.joinToString(separator = "") { "${it.length}:$it" }
private fun sha256(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 0xff) }
private fun PortableMediaInput.mediaId(): String = if (module == "JOURNAL" && !sourceMediaId.isNullOrBlank()) "id:JOURNAL:$sourceMediaId" else "sha256:$sha256"
