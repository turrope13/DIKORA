package ru.dikora.app.data.journal

import android.content.Context
import ru.dikora.app.data.backup.withRestoreDocumentWrite
import org.json.JSONArray

/** Local favorite IDs kept separately so JOURNAL Room schema and existing rows stay untouched. */
class JournalFavoriteStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun load(): Result<Set<String>> = synchronized(STORE_LOCK) {
        runCatching {
            val raw = preferences.getString(KEY_FAVORITE_IDS, null) ?: return@runCatching emptySet()
            val array = JSONArray(raw)
            buildSet {
                for (index in 0 until array.length()) {
                    val id = array.optString(index).takeIf(String::isNotBlank)
                        ?: error("В избранном JOURNAL есть некорректный ID.")
                    add(id)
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
            if (saved) Result.success(updated)
            else Result.failure(IllegalStateException("Не удалось сохранить избранное JOURNAL. Исходные данные не изменены."))
        }
    }

    private companion object {
        const val PREFERENCES_NAME = "dikora_journal_preferences"
        const val KEY_FAVORITE_IDS = "favorite_outing_ids_v1"
        val STORE_LOCK = Any()
    }
}
