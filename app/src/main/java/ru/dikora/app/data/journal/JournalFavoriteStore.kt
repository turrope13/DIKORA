package ru.dikora.app.data.journal

import android.content.Context
import android.content.SharedPreferences
import ru.dikora.app.data.backup.withRestoreDocumentWrite
import org.json.JSONArray

/** Local favorite IDs kept separately so JOURNAL Room schema and existing rows stay untouched. */
class JournalFavoriteStore internal constructor(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE))

    fun load(): Result<Set<String>> = synchronized(STORE_LOCK) {
        runCatching {
            val raw = preferences.getString(KEY_FAVORITE_IDS, null) ?: return@runCatching emptySet()
            val array = JSONArray(raw)
            buildSet {
                for (index in 0 until array.length()) {
                    val id = (array.opt(index) as? String)?.takeIf(String::isNotBlank)
                        ?: error("В избранном JOURNAL есть некорректный ID.")
                    require(add(id)) { "В избранном повторяются ID." }
                }
            }
        }
    }

    fun setFavorite(outingId: String, favorite: Boolean): Result<Set<String>> = withRestoreDocumentWrite({ Result.failure(IllegalStateException("Запись временно заблокирована.")) }) {
        synchronized(STORE_LOCK) {
            if (outingId.isBlank()) return@synchronized Result.failure(IllegalArgumentException("ID выезда указан неверно."))
            val current = load().getOrElse { return@synchronized Result.failure(it) }
            val updated = if (favorite) current + outingId else current - outingId
            val encoded = JSONArray().apply { updated.sorted().forEach { put(it) } }.toString()
            val saved = runCatching { preferences.edit().putString(KEY_FAVORITE_IDS, encoded).commit() }.getOrDefault(false)
            val observed = load().getOrNull()
            if (saved && observed == updated) Result.success(updated)
            else Result.failure(IllegalStateException("Запись избранного на диск не подтверждена. Проверь данные перед повтором."))
        }
    }

    private companion object {
        const val PREFERENCES_NAME = "dikora_journal_preferences"
        const val KEY_FAVORITE_IDS = "favorite_outing_ids_v1"
        val STORE_LOCK = Any()
    }
}
