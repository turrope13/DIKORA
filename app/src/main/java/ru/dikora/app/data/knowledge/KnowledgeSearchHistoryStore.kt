package ru.dikora.app.data.knowledge

import android.content.Context
import org.json.JSONArray
import org.json.JSONException
import java.util.Locale

/** Search history is isolated from the catalog, article records, reader settings, and collections. */
internal class KnowledgeSearchHistoryStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun load(): Result<List<String>> = synchronized(STORE_LOCK) { loadUnsafe() }

    fun remember(query: String): Result<List<String>> = synchronized(STORE_LOCK) {
        val normalized = query.trim().replace(Regex("[\\s\\p{Z}]+"), " ")
        if (normalized.isBlank()) return@synchronized loadUnsafe()
        val existing = loadUnsafe().getOrElse { return@synchronized Result.failure(it) }
        val updated = (listOf(normalized) + existing.filterNot { it.lowercase(Locale.ROOT) == normalized.lowercase(Locale.ROOT) })
            .take(MAX_QUERIES)
        writeAndConfirm(updated)
    }

    fun clear(): Result<List<String>> = synchronized(STORE_LOCK) {
        loadUnsafe().getOrElse { return@synchronized Result.failure(it) }
        writeAndConfirm(emptyList())
    }

    private fun loadUnsafe(): Result<List<String>> {
        return try {
            val raw = preferences.getString(KEY_QUERIES, null) ?: return Result.success(emptyList())
            val array = JSONArray(raw)
            val values = buildList {
                for (index in 0 until array.length()) {
                    val value = array.opt(index) as? String
                        ?: throw JSONException("История поиска содержит запись неверного типа.")
                    if (value.isBlank() || value != value.trim() || value.length > MAX_QUERY_LENGTH) {
                        throw JSONException("Запись истории поиска имеет неверный формат.")
                    }
                    add(value)
                }
            }
            if (values.size > MAX_QUERIES || values.distinctBy { it.lowercase(Locale.ROOT) }.size != values.size) {
                throw JSONException("История поиска содержит повторы или превышает допустимый размер.")
            }
            Result.success(values)
        } catch (error: Exception) {
            Result.failure(IllegalStateException("Не удалось прочитать локальную историю поиска. Исходные данные не изменены. ${error.message ?: "Хранилище повреждено."}", error))
        }
    }

    private fun writeAndConfirm(values: List<String>): Result<List<String>> {
        if (values.any { it.length > MAX_QUERY_LENGTH } || values.size > MAX_QUERIES) {
            return Result.failure(IllegalArgumentException("Запрос слишком длинный для истории поиска."))
        }
        val encoded = JSONArray(values).toString()
        val committed = runCatching { preferences.edit().putString(KEY_QUERIES, encoded).commit() }.getOrDefault(false)
        val observed = loadUnsafe().getOrElse { return Result.failure(it) }
        return if (committed && observed == values) Result.success(observed)
        else Result.failure(IllegalStateException(if (committed) "Не удалось подтвердить сохранение истории поиска." else "Сохранение истории поиска не подтверждено."))
    }

    private companion object {
        const val PREFERENCES_NAME = "dikora_knowledge_search"
        const val KEY_QUERIES = "queries_v1"
        const val MAX_QUERIES = 8
        const val MAX_QUERY_LENGTH = 200
        val STORE_LOCK = Any()
    }
}
