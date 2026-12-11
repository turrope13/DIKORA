package ru.dikora.app.data.gear

import ru.dikora.app.data.backup.withRestoreDocumentWrite
import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.UUID

/** A user-entered maintenance event; it is never synthesized from the free-form item notes. */
data class GearMaintenanceEntry(
    val id: String,
    val gearItemId: String,
    val performedAt: Long,
    val summary: String,
    val notes: String
)

sealed interface GearMaintenanceLoadResult {
    data class Success(val entries: List<GearMaintenanceEntry>) : GearMaintenanceLoadResult
    data class Failure(val message: String) : GearMaintenanceLoadResult
}

/** Append-only local sidecar keyed by stable GEAR item IDs; existing GearSnapshot JSON is untouched. */
class GearMaintenanceStore internal constructor(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE))

    fun load(): GearMaintenanceLoadResult = synchronized(STORE_LOCK) { loadUnsafe() }

    fun add(gearItemId: String, performedAt: Long, summary: String, notes: String): Result<GearMaintenanceEntry> = withRestoreDocumentWrite({ Result.failure(IllegalStateException("Запись временно заблокирована.")) }) {
        synchronized(STORE_LOCK) {
            if (gearItemId.isBlank()) return@synchronized Result.failure(IllegalArgumentException("ID предмета указан неверно."))
            val cleanSummary = summary.trim()
            if (cleanSummary.isBlank()) return@synchronized Result.failure(IllegalArgumentException("Укажи выполненное обслуживание."))
            if (performedAt <= 0L || performedAt > System.currentTimeMillis()) {
                return@synchronized Result.failure(IllegalArgumentException("Дата обслуживания должна быть в прошлом или сегодня."))
            }
            val existing = when (val loaded = loadUnsafe()) {
                is GearMaintenanceLoadResult.Success -> loaded.entries
                is GearMaintenanceLoadResult.Failure -> return@synchronized Result.failure(IllegalStateException(loaded.message))
            }
            val entry = GearMaintenanceEntry(UUID.randomUUID().toString(), gearItemId, performedAt, cleanSummary, notes.trim())
            val updated = listOf(entry) + existing
            val encoded = JSONArray().apply { updated.forEach { put(it.toJson()) } }.toString()
            val committed = runCatching { preferences.edit().putString(KEY_EVENTS, encoded).commit() }.getOrDefault(false)
            val observed = (loadUnsafe() as? GearMaintenanceLoadResult.Success)?.entries
            if (committed && observed == updated.sortedByDescending(GearMaintenanceEntry::performedAt)) Result.success(entry)
            else Result.failure(IllegalStateException("Запись обслуживания на диск не подтверждена. Проверь историю перед повтором."))
        }

    }

    private fun loadUnsafe(): GearMaintenanceLoadResult {
        return try {
            val raw = preferences.getString(KEY_EVENTS, null) ?: return GearMaintenanceLoadResult.Success(emptyList())
            val array = JSONArray(raw)
            val entries = buildList {
                for (index in 0 until array.length()) {
                    val value = array.optJSONObject(index) ?: throw JSONException("Событие №${index + 1} имеет неверный формат.")
                    add(
                        GearMaintenanceEntry(
                            id = value.requiredString("id"),
                            gearItemId = value.requiredString("gearItemId"),
                            performedAt = value.requiredLong("performedAt"),
                            summary = value.requiredString("summary"),
                            notes = value.requiredString("notes", allowBlank = true)
                        )
                    )
                }
            }
            require(entries.map(GearMaintenanceEntry::id).distinct().size == entries.size) { "У событий обслуживания повторяется ID." }
            require(entries.all { it.performedAt > 0L }) { "Дата события обслуживания указана неверно." }
            GearMaintenanceLoadResult.Success(entries.sortedByDescending(GearMaintenanceEntry::performedAt))
        } catch (error: Exception) {
            GearMaintenanceLoadResult.Failure(
                "Не удалось прочитать историю обслуживания. Исходные данные не изменены. " +
                    (error.message ?: "Проверь локальное хранилище.")
            )
        }
    }

    private fun GearMaintenanceEntry.toJson() = JSONObject()
        .put("id", id)
        .put("gearItemId", gearItemId)
        .put("performedAt", performedAt)
        .put("summary", summary)
        .put("notes", notes)

    private fun JSONObject.requiredString(key: String, allowBlank: Boolean = false): String {
        val value = opt(key) as? String ?: throw JSONException("Поле $key имеет неверный формат.")
        if (!allowBlank && value.isBlank()) throw JSONException("Поле $key не может быть пустым.")
        return value
    }

    private fun JSONObject.requiredLong(key: String): Long = ru.dikora.app.data.core.StoredNumbers.exactLong(opt(key))
        ?: throw JSONException("Поле $key имеет неверный формат.")

    private companion object {
        const val PREFERENCES_NAME = "dikora_gear_maintenance"
        const val KEY_EVENTS = "events_v1"
        val STORE_LOCK = Any()
    }
}
