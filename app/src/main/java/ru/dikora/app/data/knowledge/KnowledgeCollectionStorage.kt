package ru.dikora.app.data.knowledge

import android.content.Context
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

interface KnowledgeCollectionStorage {
    fun load(): CollectionLoadResult

    /** Applies a validated, serialized document update. Implementations must serialize concurrent mutations. */
    fun update(transform: (CollectionDocument) -> CollectionDocument): CollectionWriteResult
}

/** Narrow adapter so storage failure cases can be exercised without pretending a fake is Android storage. */
internal interface CollectionPreferences {
    fun getString(key: String): String?
    fun commitString(key: String, value: String): Boolean
}

private class AndroidCollectionPreferences(context: Context) : CollectionPreferences {
    private val preferences = context.applicationContext.getSharedPreferences(
        SharedPreferencesKnowledgeCollectionStorage.PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )

    override fun getString(key: String): String? = preferences.getString(key, null)
    override fun commitString(key: String, value: String): Boolean =
        preferences.edit().putString(key, value).commit()
}

class SharedPreferencesKnowledgeCollectionStorage internal constructor(
    private val preferences: CollectionPreferences
) : KnowledgeCollectionStorage {
    constructor(context: Context) : this(AndroidCollectionPreferences(context))

    override fun load(): CollectionLoadResult = synchronized(COLLECTIONS_LOCK) {
        readDocument()
    }

    override fun update(transform: (CollectionDocument) -> CollectionDocument): CollectionWriteResult {
        val lease = LocalRestoreWriteBarrier.instance.tryWriter()
            ?: return CollectionWriteResult.NotWritten("Запись временно заблокирована операцией восстановления.")
        return lease.use {
            synchronized(COLLECTIONS_LOCK) {
                val before = when (val loaded = readDocument()) {
                    is CollectionLoadResult.Success -> loaded.document
                    is CollectionLoadResult.Failure -> return@synchronized CollectionWriteResult.NotWritten(loaded.message)
                }
                val after = try {
                    transform(before).also(::validateCollectionDocument)
                } catch (error: Exception) {
                    return@synchronized CollectionWriteResult.NotWritten(
                        error.message ?: "Изменение подборок отклонено.",
                        observedDocument = before
                    )
                }
                // A previous failed commit can leave an identical document in memory.
                // Confirm even an idempotent retry; do not infer durability from equality.

                val encoded = try {
                    after.toJson().toString()
                } catch (error: Exception) {
                    return@synchronized CollectionWriteResult.NotWritten(
                        error.message ?: "Не удалось подготовить данные подборок к записи.",
                        observedDocument = before
                    )
                }

                var commitFailureMessage: String? = null
                val committed = try {
                    preferences.commitString(COLLECTIONS_KEY, encoded).also { succeeded ->
                        if (!succeeded) commitFailureMessage = "commit() вернул false."
                    }
                } catch (error: Exception) {
                    commitFailureMessage = error.message ?: "commit() завершился исключением."
                    false
                }

                if (committed) {
                    when (val observed = readAfterWrite(expectedDocument = after)) {
                        is CollectionLoadResult.Success -> if (observed.document == after) {
                            CollectionWriteResult.Updated(after)
                        } else {
                            CollectionWriteResult.Uncertain(
                                "Запись была принята, но повторное чтение вернуло другое состояние.",
                                observedDocument = observed.document
                            )
                        }
                        is CollectionLoadResult.Failure -> CollectionWriteResult.Uncertain(
                            "Запись была принята, но подтвердить её повторным чтением не удалось. ${observed.message}"
                        )
                    }
                } else {
                    val commitMessage = commitFailureMessage
                    when (val observed = readAfterWrite()) {
                        is CollectionLoadResult.Success -> when (observed.document) {
                            before -> if (before == after) CollectionWriteResult.Uncertain(
                                "Не удалось подтвердить сохранность неизменённого документа.",
                                observedDocument = observed.document
                            ) else CollectionWriteResult.NotWritten(
                                commitMessage?.let { "Commit не подтвердил запись: $it" }
                                    ?: "Commit не подтвердил запись; повторное чтение показывает прежнее состояние.",
                                observedDocument = observed.document
                            )
                            after -> CollectionWriteResult.Uncertain(
                                commitMessage?.let { "Commit не подтвердил запись, хотя новое состояние доступно при чтении: $it" }
                                    ?: "Новое состояние доступно при чтении, но commit не подтвердил его сохранность.",
                                observedDocument = observed.document
                            )
                            else -> CollectionWriteResult.Uncertain(
                                commitMessage?.let { "Commit не подтвердил запись, а повторное чтение обнаружило другое состояние: $it" }
                                    ?: "Commit не подтвердил запись, а повторное чтение обнаружило другое состояние.",
                                observedDocument = observed.document
                            )
                        }
                        is CollectionLoadResult.Failure -> CollectionWriteResult.Uncertain(
                            commitMessage?.let { "Commit не подтвердил запись; повторно проверить состояние не удалось: $it. ${observed.message}" }
                                ?: "Commit не подтвердил запись; повторно проверить состояние не удалось. ${observed.message}"
                        )
                    }
                }
            }
        }
    }

    /** A transient read-back failure gets one bounded recheck; persistent failure remains explicitly uncertain. */
    private fun readAfterWrite(expectedDocument: CollectionDocument? = null): CollectionLoadResult = when (val first = readDocument()) {
        is CollectionLoadResult.Success -> if (expectedDocument == null || first.document == expectedDocument) first else readDocument()
        is CollectionLoadResult.Failure -> readDocument()
    }

    private fun readDocument(): CollectionLoadResult = try {
        val raw = preferences.getString(COLLECTIONS_KEY)
        val document = if (raw == null) CollectionDocument() else raw.toCollectionDocument()
        validateCollectionDocument(document)
        CollectionLoadResult.Success(document)
    } catch (error: Exception) {
        CollectionLoadResult.Failure("Не удалось прочитать локальные подборки. ${error.message ?: "Хранилище повреждено."}")
    }

    companion object {
        const val PREFERENCES_NAME = "dikora_knowledge_collections"
        const val COLLECTIONS_KEY = "collections_v1"
        private val COLLECTIONS_LOCK = Any()
    }
}

private fun String.toCollectionDocument(): CollectionDocument {
    val root = JSONObject(this)
    root.requireKeys(setOf("schemaVersion", "collections"))
    val schemaVersion = root.requiredInt("schemaVersion")
    val array = root.optJSONArray("collections") ?: throw JSONException("В документе подборок отсутствует список коллекций.")
    val collections = buildList {
        for (index in 0 until array.length()) {
            add(array.optJSONObject(index)?.toKnowledgeCollection() ?: throw JSONException("Подборка №${index + 1} имеет неверный формат."))
        }
    }
    return CollectionDocument(schemaVersion, collections).also(::validateCollectionDocument)
}

private fun JSONObject.toKnowledgeCollection(): KnowledgeCollection {
    requireKeys(setOf("id", "name", "description", "createdAt", "updatedAt", "articleIds"))
    val description = when (val value = opt("description")) {
        null, JSONObject.NULL -> null
        is String -> value
        else -> throw JSONException("Описание подборки имеет неверный формат.")
    }
    val articleArray = optJSONArray("articleIds") ?: throw JSONException("В подборке отсутствует список ID статей.")
    val articleIds = buildList {
        for (index in 0 until articleArray.length()) {
            add(articleArray.opt(index) as? String ?: throw JSONException("ID статьи в подборке имеет неверный формат."))
        }
    }
    return KnowledgeCollection(
        id = requiredString("id"),
        name = requiredString("name", allowBlank = true),
        description = description,
        createdAt = requiredLong("createdAt"),
        updatedAt = requiredLong("updatedAt"),
        articleIds = articleIds
    )
}

private fun JSONObject.requiredString(key: String, allowBlank: Boolean = false): String {
    val value = opt(key) as? String ?: throw JSONException("Поле $key имеет неверный формат.")
    if (!allowBlank && value.isBlank()) throw JSONException("Поле $key не может быть пустым.")
    return value
}

private fun JSONObject.requiredInt(key: String): Int {
    val number = (opt(key) as? Number)?.toString()?.toLongOrNull()
        ?: throw JSONException("Поле $key должно быть целым числом.")
    if (number !in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) throw JSONException("Поле $key вне допустимого диапазона.")
    return number.toInt()
}

private fun JSONObject.requiredLong(key: String): Long {
    val number = (opt(key) as? Number)?.toString()?.toLongOrNull()
        ?: throw JSONException("Поле $key должно быть целым числом.")
    if (number < 0L) throw JSONException("Поле $key должно быть неотрицательным.")
    return number
}

private fun JSONObject.requireKeys(expected: Set<String>) {
    val keys = keys().asSequence().toSet()
    if (keys != expected) throw JSONException("Структура документа подборок не соответствует схеме.")
}

private fun CollectionDocument.toJson() = JSONObject()
    .put("schemaVersion", schemaVersion)
    .put("collections", JSONArray().apply { collections.forEach { put(it.toJson()) } })

private fun KnowledgeCollection.toJson() = JSONObject()
    .put("id", id)
    .put("name", name)
    .put("description", description ?: JSONObject.NULL)
    .put("createdAt", createdAt)
    .put("updatedAt", updatedAt)
    .put("articleIds", JSONArray(articleIds))
