package ru.dikora.app.data.planner

import android.content.Context
import android.content.SharedPreferences
import ru.dikora.app.data.backup.withRestoreDocumentWrite
import org.json.JSONArray

/** Local sidecar for user-curated plan IDs; the persisted plans_v1 document stays unchanged. */
class PlannerFavoriteStore internal constructor(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE))

    fun load(): Result<Set<String>> = synchronized(STORE_LOCK) {
        runCatching {
            val raw = preferences.getString(KEY_PLAN_IDS, null) ?: return@runCatching emptySet()
            val array = JSONArray(raw)
            buildSet {
                for (index in 0 until array.length()) {
                    val id = (array.opt(index) as? String)?.takeIf(String::isNotBlank)
                        ?: error("В избранном Planner найден некорректный ID.")
                    add(id)
                }
            }.also { ids -> require(ids.size == array.length()) { "В избранном Planner повторяются ID." } }
        }
    }

    fun setFavorite(planId: String, favorite: Boolean): Result<Set<String>> = withRestoreDocumentWrite({ Result.failure(IllegalStateException("Запись временно заблокирована.")) }) {
        synchronized(STORE_LOCK) {
            if (planId.isBlank()) return@synchronized Result.failure(IllegalArgumentException("ID плана указан неверно."))
            val current = load().getOrElse { return@synchronized Result.failure(it) }
            val updated = if (favorite) current + planId else current - planId
            val encoded = JSONArray().apply { updated.sorted().forEach { put(it) } }.toString()
            val committed = runCatching { preferences.edit().putString(KEY_PLAN_IDS, encoded).commit() }.getOrDefault(false)
            val observed = load().getOrNull()
            if (committed && observed == updated) Result.success(updated)
            else Result.failure(IllegalStateException("Запись избранного на диск не подтверждена. Проверь данные перед повтором."))
        }
    }

    private companion object {
        const val PREFERENCES_NAME = "dikora_planner_favorites"
        const val KEY_PLAN_IDS = "favorite_plan_ids_v1"
        val STORE_LOCK = Any()
    }
}
