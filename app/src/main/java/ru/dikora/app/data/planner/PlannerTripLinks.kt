package ru.dikora.app.data.planner

import android.content.Context
import ru.dikora.app.data.backup.withRestoreDocumentWrite
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Explicit links from a real PLANNER ID to an existing SAFETY plan or KNOWLEDGE article ID. */
enum class PlannerTripLinkType { SAFETY_PLAN, KNOWLEDGE_ARTICLE }

data class PlannerTripLink(val planId: String, val type: PlannerTripLinkType, val targetId: String)

sealed interface PlannerTripLinksLoadResult {
    data class Success(val links: List<PlannerTripLink>) : PlannerTripLinksLoadResult
    data class Failure(val message: String) : PlannerTripLinksLoadResult
}

sealed interface PlannerTripLinksWriteResult {
    data class Saved(val links: List<PlannerTripLink>) : PlannerTripLinksWriteResult
    data class Failure(val message: String) : PlannerTripLinksWriteResult
}

/** Isolated, explicit ID-only associations. It never copies or mutates linked module records. */
class PlannerTripLinksStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun load(): PlannerTripLinksLoadResult = synchronized(STORE_LOCK) { readUnsafe() }

    fun setLinked(planId: String, type: PlannerTripLinkType, targetId: String, linked: Boolean): PlannerTripLinksWriteResult = withRestoreDocumentWrite({ PlannerTripLinksWriteResult.Failure("Запись временно заблокирована.") }) {
        synchronized(STORE_LOCK) {
            if (planId.isBlank() || planId.length > 120 || targetId.isBlank() || targetId.length > 120) {
                return@synchronized PlannerTripLinksWriteResult.Failure("ID связи поездки указан неверно.")
            }
            val before = when (val read = readUnsafe()) {
                is PlannerTripLinksLoadResult.Success -> read.links
                is PlannerTripLinksLoadResult.Failure -> return@synchronized PlannerTripLinksWriteResult.Failure(read.message)
            }
            val same = before.filterNot { it.planId == planId && it.type == type && it.targetId == targetId }
            val next = if (linked) {
                val retained = if (type == PlannerTripLinkType.SAFETY_PLAN) same.filterNot { it.planId == planId && it.type == type } else same
                retained + PlannerTripLink(planId, type, targetId)
            } else same
            val normalized = next.distinct().sortedWith(compareBy(PlannerTripLink::planId, { it.type.name }, PlannerTripLink::targetId))
            if (normalized.size > MAX_LINKS) return@synchronized PlannerTripLinksWriteResult.Failure("Достигнут лимит явных связей поездок ($MAX_LINKS).")
            val encoded = JSONObject().put("schemaVersion", SCHEMA_VERSION).put("links", JSONArray().apply {
                normalized.forEach { link -> put(JSONObject().put("planId", link.planId).put("type", link.type.name).put("targetId", link.targetId)) }
            }).toString()
            val committed = runCatching { preferences.edit().putString(KEY_LINKS, encoded).commit() }.getOrDefault(false)
            val observed = readUnsafe()
            if (committed && observed == PlannerTripLinksLoadResult.Success(normalized)) PlannerTripLinksWriteResult.Saved(normalized)
            else PlannerTripLinksWriteResult.Failure("Не удалось подтвердить сохранение связи поездки. Перечитай список перед повтором.")
        }
    }

    private fun readUnsafe(): PlannerTripLinksLoadResult {
        return try {
            val raw = preferences.getString(KEY_LINKS, null) ?: return PlannerTripLinksLoadResult.Success(emptyList())
            val root = JSONObject(raw)
            if (ru.dikora.app.data.core.StoredNumbers.exactInt(root.opt("schemaVersion")) != SCHEMA_VERSION) throw JSONException("Неизвестная версия связей поездок.")
            val array = root.optJSONArray("links") ?: throw JSONException("Список связей поездок повреждён.")
            if (array.length() > MAX_LINKS) throw JSONException("Список связей поездок превышает лимит.")
            val links = buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: throw JSONException("Связь №${index + 1} имеет неверный формат.")
                    val planId = item.requiredString("planId")
                    val targetId = item.requiredString("targetId")
                    if (planId.length > 120 || targetId.length > 120) throw JSONException("ID связи поездки превышает лимит.")
                    val type = PlannerTripLinkType.entries.singleOrNull { it.name == item.requiredString("type") }
                        ?: throw JSONException("Неизвестный тип связи поездки.")
                    add(PlannerTripLink(planId, type, targetId))
                }
            }
            if (links.distinct().size != links.size) throw JSONException("Список связей поездок содержит повторы.")
            if (links.filter { it.type == PlannerTripLinkType.SAFETY_PLAN }.groupBy(PlannerTripLink::planId).any { it.value.size > 1 }) {
                throw JSONException("Для поездки указано несколько SAFETY-планов; требуется ручная проверка.")
            }
            PlannerTripLinksLoadResult.Success(links)
        } catch (error: Exception) {
            PlannerTripLinksLoadResult.Failure("Не удалось прочитать связи PLANNER. Исходные записи не изменены. ${error.message ?: "Хранилище повреждено."}")
        }
    }

    private fun JSONObject.requiredString(key: String): String {
        val value = opt(key) as? String ?: throw JSONException("Поле $key имеет неверный формат.")
        if (value.isBlank()) throw JSONException("Поле $key не может быть пустым.")
        return value
    }

    companion object {
        const val PREFERENCES_NAME = "dikora_planner_trip_links"
        const val KEY_LINKS = "trip_links_v1"
        private const val SCHEMA_VERSION = 1
        private const val MAX_LINKS = 3_000
        private val STORE_LOCK = Any()
    }
}
