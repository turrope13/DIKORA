package ru.dikora.app.data.knowledge

import android.content.Context
import android.content.SharedPreferences
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

interface KnowledgeCatalogStorage {
    fun load(): KnowledgeCatalogLoadResult
    fun replace(catalog: KnowledgeCatalog): KnowledgeWriteResult
}

interface KnowledgePersonalStorage {
    fun load(): KnowledgePersonalLoadResult
    fun update(transform: (List<KnowledgePersonalRecord>) -> List<KnowledgePersonalRecord>): KnowledgeWriteResult
}

fun interface KnowledgeCatalogProvider {
    fun load(): Result<KnowledgeCatalog>
}

/** Reads only the app-bundled, versioned catalogue; no web requests or runtime account are used. */
class AssetKnowledgeCatalogProvider(context: Context) : KnowledgeCatalogProvider {
    private val appContext = context.applicationContext

    private val bundledCatalog by lazy {
        runCatching {
            val json = appContext.assets.open(CATALOG_ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() }
            json.toCatalog()
        }
    }

    override fun load(): Result<KnowledgeCatalog> = bundledCatalog

    companion object {
        const val CATALOG_ASSET = "knowledge/catalog-v1.json"
    }
}

class SharedPreferencesKnowledgeCatalogStorage internal constructor(private val preferences: SharedPreferences) : KnowledgeCatalogStorage {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    )

    // Cache one successfully parsed immutable catalogue, keyed by the exact stored document.
    // Always read the current preference first, including changes by other repository instances.
    private var cachedDocument: String? = null
    private var cachedCatalog: KnowledgeCatalog? = null

    override fun load(): KnowledgeCatalogLoadResult = synchronized(CATALOG_LOCK) {
        try {
            val raw = preferences.getString(CATALOG_KEY, null)
            if (raw == null) {
                cachedDocument = null
                cachedCatalog = null
                return@synchronized KnowledgeCatalogLoadResult.Success(null)
            }
            if (raw == cachedDocument) {
                cachedCatalog?.let { return@synchronized KnowledgeCatalogLoadResult.Success(it) }
            }
            cachedDocument = null
            cachedCatalog = null
            val parsed = raw.toCatalog()
            cachedDocument = raw
            cachedCatalog = parsed
            KnowledgeCatalogLoadResult.Success(parsed)
        } catch (error: Exception) {
            cachedDocument = null
            cachedCatalog = null
            KnowledgeCatalogLoadResult.Failure("Не удалось прочитать локальную библиотеку. Исходные материалы не изменены. ${error.message ?: "Повреждён каталог."}")
        }
    }

    override fun replace(catalog: KnowledgeCatalog): KnowledgeWriteResult {
        val lease = LocalRestoreWriteBarrier.instance.tryWriter()
            ?: return KnowledgeWriteResult.Failure("Запись временно заблокирована операцией восстановления.")
        return lease.use {
            synchronized(CATALOG_LOCK) {
                try {
                    validateCatalog(catalog)
                    val encoded = catalog.toJson().toString()
                    // A failed commit may already have changed SharedPreferences' in-memory value.
                    cachedDocument = null
                    cachedCatalog = null
                    val committed = preferences.edit().putString(CATALOG_KEY, encoded).commit()
                    val observed = load()
                    if (committed && observed is KnowledgeCatalogLoadResult.Success && observed.catalog == catalog) KnowledgeWriteResult.Updated
                    else KnowledgeWriteResult.Failure("Не удалось подтвердить обновление каталога знаний. Проверь данные перед повтором.")
                } catch (error: Exception) {
                    KnowledgeWriteResult.Failure(error.message ?: "Не удалось сохранить каталог знаний.")
                }
            }
        }
    }

    companion object {
        const val PREFERENCES_NAME = "dikora_knowledge_catalog"
        private const val CATALOG_KEY = "catalog_v1"
        private val CATALOG_LOCK = Any()
    }
}

class SharedPreferencesKnowledgePersonalStorage internal constructor(private val preferences: SharedPreferences) : KnowledgePersonalStorage {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    )

    // The exact current persisted document is checked on every read, including external writes.
    private var cachedPersonalDocument: String? = null
    private var cachedPersonalRecords: List<KnowledgePersonalRecord>? = null

    override fun load(): KnowledgePersonalLoadResult = synchronized(PERSONAL_LOCK) {
        try {
            val raw = preferences.getString(PERSONAL_KEY, null)
            if (raw == cachedPersonalDocument) {
                cachedPersonalRecords?.let { return@synchronized KnowledgePersonalLoadResult.Success(it) }
            }
            cachedPersonalDocument = null
            cachedPersonalRecords = null
            val records = if (raw == null) emptyList() else {
                val array = JSONArray(raw)
                buildList {
                    for (index in 0 until array.length()) {
                        val item = array.optJSONObject(index) ?: throw JSONException("Личная запись №${index + 1} имеет неверный формат.")
                        add(item.toPersonalRecord())
                    }
                }
            }
            validatePersonalRecords(records)
            cachedPersonalDocument = raw
            cachedPersonalRecords = records
            KnowledgePersonalLoadResult.Success(records)
        } catch (error: Exception) {
            cachedPersonalDocument = null
            cachedPersonalRecords = null
            KnowledgePersonalLoadResult.Failure("Не удалось прочитать избранное, заметки и недавние материалы. Исходные данные не изменены. ${error.message ?: "Повреждено личное хранилище."}")
        }
    }

    override fun update(transform: (List<KnowledgePersonalRecord>) -> List<KnowledgePersonalRecord>): KnowledgeWriteResult {
        val lease = LocalRestoreWriteBarrier.instance.tryWriter()
            ?: return KnowledgeWriteResult.Failure("Запись временно заблокирована операцией восстановления.")
        return lease.use {
            synchronized(PERSONAL_LOCK) {
                val before = when (val result = load()) {
                    is KnowledgePersonalLoadResult.Success -> result.records
                    is KnowledgePersonalLoadResult.Failure -> return@synchronized KnowledgeWriteResult.Failure(result.message)
                }
                val updated = try {
                    transform(before).also(::validatePersonalRecords)
                } catch (error: Exception) {
                    return@synchronized KnowledgeWriteResult.Failure(error.message ?: "Изменение личной библиотеки отклонено.")
                }
                try {
                    val encoded = JSONArray().apply { updated.forEach { put(it.toJson()) } }.toString()
                    cachedPersonalDocument = null
                    cachedPersonalRecords = null
                    val committed = preferences.edit().putString(PERSONAL_KEY, encoded).commit()
                    val observed = load()
                    if (committed && observed is KnowledgePersonalLoadResult.Success && observed.records == updated) KnowledgeWriteResult.Updated
                    else KnowledgeWriteResult.Failure("Не удалось подтвердить сохранение личной библиотеки. Проверь данные перед повтором.")
                } catch (error: Exception) {
                    KnowledgeWriteResult.Failure(error.message ?: "Не удалось сохранить личные данные.")
                }
            }
        }
    }

    companion object {
        const val PREFERENCES_NAME = "dikora_knowledge_personal"
        private const val PERSONAL_KEY = "personal_v1"
        private val PERSONAL_LOCK = Any()
    }
}

private fun String.toCatalog(): KnowledgeCatalog {
    val root = JSONObject(this)
    val revision = root.requiredInt("revision")
    val array = root.optJSONArray("articles") ?: throw JSONException("В каталоге отсутствует список статей.")
    val articles = buildList {
        for (index in 0 until array.length()) {
            add(array.optJSONObject(index)?.toArticle() ?: throw JSONException("Статья №${index + 1} имеет неверный формат."))
        }
    }
    return KnowledgeCatalog(revision, articles).also(::validateCatalog)
}

private fun JSONObject.toArticle(): KnowledgeArticle {
    if (!has("isOfflineAvailable") || opt("isOfflineAvailable") !is Boolean) throw JSONException("Флаг офлайн-доступности повреждён.")
    if (!has("isArchived") || opt("isArchived") !is Boolean) throw JSONException("Флаг архива повреждён.")
    return KnowledgeArticle(
        id = requiredString("id"),
        title = requiredString("title"),
        category = enumValue("category"),
        summary = requiredString("summary"),
        body = requiredString("body"),
        imageAssetPath = optionalString("imageAssetPath"),
        regionalNotes = requiredString("regionalNotes", allowBlank = true),
        seasonalNotes = requiredString("seasonalNotes", allowBlank = true),
        sourceTitle = requiredString("sourceTitle"),
        sourceUrl = optionalString("sourceUrl"),
        sourceStatus = enumValue("sourceStatus"),
        verifiedAt = optionalLong("verifiedAt"),
        isOfflineAvailable = getBoolean("isOfflineAvailable"),
        catalogRevision = requiredInt("catalogRevision"),
        isArchived = getBoolean("isArchived"),
        scientificName = optionalString("scientificName"),
        subjects = if (!has("subjects")) emptySet() else {
            val values = optJSONArray("subjects") ?: throw JSONException("Повреждён список субъектов.")
            buildSet {
                for (i in 0 until values.length()) {
                    val subject = values.opt(i) as? String ?: throw JSONException("Повреждено название субъекта.")
                    if (subject.isBlank() || !add(subject)) throw JSONException("Пустое или повторяющееся название субъекта.")
                }
            }
        },
        evidence = if (!has("evidence")) emptyList() else {
            val values = optJSONArray("evidence") ?: throw JSONException("Повреждён перечень проверок.")
            List(values.length()) { index ->
                val row = values.optJSONObject(index) ?: throw JSONException("Повреждена запись о проверке.")
                KnowledgeEvidence(row.enumValue("kind"), row.requiredString("checkedOn"), row.requiredString("sourceUrl"))
            }
        },
        regions = if (!has("regions")) emptySet() else {
            val values = optJSONArray("regions") ?: throw JSONException("Повреждён список регионов.")
            buildSet {
                for (i in 0 until values.length()) {
                    val raw = values.opt(i) as? String ?: throw JSONException("Повреждён код региона.")
                    val region = KnowledgeRegion.entries.firstOrNull { it.name == raw }
                        ?: throw JSONException("Неизвестный регион каталога.")
                    if (!add(region)) throw JSONException("Повторяющийся регион каталога.")
                }
            }
        }
    )
}

private fun JSONObject.toPersonalRecord(): KnowledgePersonalRecord {
    if (!has("isFavorite") || opt("isFavorite") !is Boolean || !has("isSavedOffline") || opt("isSavedOffline") !is Boolean) {
        throw JSONException("Флаги личной библиотеки повреждены.")
    }
    return KnowledgePersonalRecord(
        articleId = requiredString("articleId"),
        isFavorite = getBoolean("isFavorite"),
        note = requiredString("note", allowBlank = true),
        isSavedOffline = getBoolean("isSavedOffline"),
        lastViewedAt = optionalLong("lastViewedAt")
    )
}

private inline fun <reified T : Enum<T>> JSONObject.enumValue(key: String): T = try {
    enumValueOf(requiredString(key))
} catch (error: IllegalArgumentException) {
    throw JSONException("Неизвестное значение поля $key.")
}

private fun JSONObject.requiredString(key: String, allowBlank: Boolean = false): String {
    val value = opt(key) as? String ?: throw JSONException("Поле $key имеет неверный формат.")
    if (!allowBlank && value.isBlank()) throw JSONException("Поле $key не может быть пустым.")
    return value
}

private fun JSONObject.optionalString(key: String): String? {
    if (!has(key) || isNull(key)) return null
    return (opt(key) as? String)?.takeIf(String::isNotBlank) ?: throw JSONException("Поле $key имеет неверный формат.")
}

private fun JSONObject.requiredLong(key: String): Long = ru.dikora.app.data.core.StoredNumbers.exactLong(opt(key))
    ?: throw JSONException("Поле $key имеет неверный формат.")

private fun JSONObject.optionalLong(key: String): Long? {
    if (!has(key) || isNull(key)) return null
    return requiredLong(key)
}

private fun JSONObject.requiredInt(key: String): Int {
    val value = requiredLong(key)
    if (value !in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) throw JSONException("Поле $key вне диапазона.")
    return value.toInt()
}

private fun KnowledgeCatalog.toJson() = JSONObject()
    .put("revision", revision)
    .put("articles", JSONArray().apply { articles.forEach { put(it.toJson()) } })

private fun KnowledgeArticle.toJson() = JSONObject()
    .put("id", id).put("title", title).put("category", category.name)
    .put("summary", summary).put("body", body).put("imageAssetPath", imageAssetPath ?: JSONObject.NULL)
    .put("regionalNotes", regionalNotes).put("seasonalNotes", seasonalNotes)
    .put("sourceTitle", sourceTitle).put("sourceUrl", sourceUrl ?: JSONObject.NULL)
    .put("sourceStatus", sourceStatus.name).put("verifiedAt", verifiedAt ?: JSONObject.NULL)
    .put("scientificName", scientificName ?: JSONObject.NULL)
    .put("evidence", JSONArray().apply {
        evidence.forEach { row ->
            put(JSONObject().put("kind", row.kind.name).put("checkedOn", row.checkedOn).put("sourceUrl", row.sourceUrl))
        }
    })
    .put("subjects", JSONArray().apply { subjects.forEach { put(it) } })
    .put("regions", JSONArray().apply { regions.forEach { put(it.name) } })
    .put("isOfflineAvailable", isOfflineAvailable).put("catalogRevision", catalogRevision).put("isArchived", isArchived)

private fun KnowledgePersonalRecord.toJson() = JSONObject()
    .put("articleId", articleId).put("isFavorite", isFavorite).put("note", note)
    .put("isSavedOffline", isSavedOffline).put("lastViewedAt", lastViewedAt ?: JSONObject.NULL)

private fun validateCatalog(catalog: KnowledgeCatalog) {
    require(catalog.revision > 0) { "Версия каталога должна быть положительной." }
    require(catalog.articles.isNotEmpty()) { "Каталог должен содержать материалы." }
    require(catalog.articles.map { it.id }.distinct().size == catalog.articles.size) { "В каталоге повторяются ID статей." }
    catalog.articles.forEach { article ->
        require(article.id.isNotBlank() && article.title.isNotBlank() && article.summary.isNotBlank() && article.body.isNotBlank()) { "В статье отсутствуют ID или содержание." }
        require(article.sourceTitle.isNotBlank()) { "У каждой статьи должен быть указан источник." }
        require(article.sourceUrl == null || article.sourceUrl.startsWith("https://")) { "Ссылка источника должна использовать HTTPS." }
        require(article.catalogRevision in 1..catalog.revision) { "Версия статьи не соответствует каталогу." }
        require(article.verifiedAt == null || article.verifiedAt > 0L) { "Дата проверки источника указана неверно." }
        require(article.evidence.map { it.kind }.distinct().size == article.evidence.size) { "Повторяются проверки материала." }
        for (row in article.evidence) {
            require(runCatching { java.time.LocalDate.parse(row.checkedOn) }.isSuccess) { "Неверная дата предметной проверки." }
            require(row.sourceUrl.startsWith("https://")) { "Ссылка проверки должна использовать HTTPS." }
        }
        if (article.sourceStatus == KnowledgeSourceStatus.VERIFIED) {
            require(article.sourceUrl != null && article.verifiedAt != null) { "Проверенный материал должен иметь ссылку на источник и дату проверки." }
        }
    }
}

private fun validatePersonalRecords(records: List<KnowledgePersonalRecord>) {
    require(records.map { it.articleId }.distinct().size == records.size) { "В личном хранилище повторяются ID статей." }
    require(records.all { it.articleId.isNotBlank() && (it.lastViewedAt == null || it.lastViewedAt > 0L) }) { "Личная запись имеет неверный формат." }
}
