package ru.dikora.app.data.knowledge

import android.content.Context
import org.json.JSONArray
import org.json.JSONException
import java.util.Locale
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier

/** Search history is isolated from the catalog, article records, reader settings, and collections. */
internal class KnowledgeSearchHistoryStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun load(): Result<List<String>> = synchronized(STORE_LOCK) { loadUnsafe() }

    fun remember(query: String): Result<List<String>> = withWriter {
        synchronized(STORE_LOCK) {
            if (query.length > MAX_RAW_QUERY_LENGTH) return@synchronized Result.failure(IllegalArgumentException("Запрос слишком длинный для истории поиска."))
            val normalized = query.trim().replace(Regex("[\\s\\p{Z}]+"), " ")
            if (normalized.isBlank()) return@synchronized loadUnsafe()
            val existing = loadUnsafe().getOrElse { return@synchronized Result.failure(it) }
            val updated = (listOf(normalized) + existing.filterNot { it.lowercase(Locale.ROOT) == normalized.lowercase(Locale.ROOT) })
                .take(MAX_QUERIES)
            writeAndConfirm(updated)
        }
    }

    fun clear(): Result<List<String>> = withWriter {
        synchronized(STORE_LOCK) {
            loadUnsafe().getOrElse { return@synchronized Result.failure(it) }
            writeAndConfirm(emptyList())
        }
    }

    private fun withWriter(block: () -> Result<List<String>>): Result<List<String>> {
        val lease = LocalRestoreWriteBarrier.instance.tryWriter()
            ?: return Result.failure(IllegalStateException("Запись временно заблокирована."))
        return lease.use { block() }
    }

    private fun loadUnsafe(): Result<List<String>> {
        return try {
            val raw = preferences.getString(KEY_QUERIES, null) ?: return Result.success(emptyList())
            if (raw.length > MAX_ENCODED_LENGTH) throw JSONException("История поиска превышает допустимый размер.")
            val array = JSONArray(raw)
            if (array.length() > MAX_QUERIES) throw JSONException("История поиска содержит слишком много записей.")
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
        const val MAX_RAW_QUERY_LENGTH = 8_192
        // JSON can encode a single UTF-16 code unit using six characters.
        const val MAX_ENCODED_LENGTH = MAX_QUERIES * (MAX_QUERY_LENGTH * 6 + 3) + 2
        val STORE_LOCK = Any()
    }
}
