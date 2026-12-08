package ru.dikora.app.data.ai

import android.content.Context
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

interface AiStorage {
    fun load(): AiLoadResult
    fun update(transform: (AiSnapshot) -> AiSnapshot): AiWriteResult
    fun clearHistory(): AiWriteResult

    companion object {
        const val MAX_CONVERSATIONS = 30
        const val MAX_MESSAGES_PER_CONVERSATION = 60
        const val MAX_MESSAGE_LENGTH = 1_500
        const val MAX_SOURCES = 20
        const val MAX_TOTAL_HISTORY_CHARS = 450_000
    }
}

/** Dedicated AI namespace. Invalid JSON is reported and never replaced by defaults. */
class SharedPreferencesAiStorage(context: Context) : AiStorage {
    private val prefs = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun load(): AiLoadResult = synchronized(STORE_LOCK) { readUnsafe() }

    override fun update(transform: (AiSnapshot) -> AiSnapshot): AiWriteResult = synchronized(STORE_LOCK) {
        val before = when (val result = readUnsafe()) {
            is AiLoadResult.Success -> result.snapshot
            is AiLoadResult.Failure -> return@synchronized AiWriteResult.Failure(result.message)
        }
        val next = try { transform(before).sanitized().also(::validate) } catch (error: Exception) {
            return@synchronized AiWriteResult.Failure(error.message ?: "Изменение AI отклонено.")
        }
        val committed = runCatching { prefs.edit().putString(SNAPSHOT_KEY, next.toJson().toString()).commit() }.getOrDefault(false)
        val observed = readUnsafe()
        if (observed is AiLoadResult.Success && observed.snapshot == next) AiWriteResult.Saved(next)
        else AiWriteResult.Failure(if (committed) "Не удалось подтвердить запись AI повторным чтением; перечитай данные перед повтором." else "Запись AI могла сохраниться; перечитай данные перед повтором.")
    }

    override fun clearHistory(): AiWriteResult = update { it.copy(conversations = emptyList()) }

    private fun readUnsafe(): AiLoadResult = try {
        val raw = prefs.getString(SNAPSHOT_KEY, null)
        val snapshot = if (raw == null) AiSnapshot() else JSONObject(raw).toSnapshot()
        validate(snapshot)
        AiLoadResult.Success(snapshot)
    } catch (error: Exception) {
        AiLoadResult.Failure("Не удалось прочитать локальные данные AI. Исходные данные не изменены. ${error.message ?: "Хранилище повреждено."}")
    }

    private fun AiSnapshot.sanitized() = copy(conversations = conversations.map { conversation ->
        conversation.copy(title = sanitizeAiText(conversation.title, 100), context = conversation.context.copy(title = conversation.context.title?.let { sanitizeAiText(it, 120) }), messages = conversation.messages.map { message ->
            message.copy(text = sanitizeAiText(message.text), evidenceSummary = sanitizeAiText(message.evidenceSummary, 500), sources = message.sources.map { source -> source.copy(title = sanitizeAiText(source.title, 120), detail = sanitizeAiText(source.detail, 240)) })
        })
    })

    private fun AiSnapshot.toJson() = JSONObject()
        .put("schemaVersion", SCHEMA_VERSION)
        .put("preferences", JSONObject()
            .put("usePersonalData", preferences.usePersonalData)
            .put("enabledModules", JSONArray().apply { preferences.enabledModules.sortedBy { it.ordinal }.forEach { put(it.name) } })
            .put("mode", preferences.mode.name)
            .put("maxConversations", preferences.maxConversations)
            .put("hiddenInsightKeys", JSONArray().apply { preferences.hiddenInsightKeys.sorted().forEach { put(it) } }))
        .put("conversations", JSONArray().apply { conversations.forEach { put(it.toJson()) } })

    private fun AiConversation.toJson() = JSONObject()
        .put("id", id).put("title", sanitizeAiText(title, 100)).put("createdAt", createdAt).put("updatedAt", updatedAt).put("contextResetAt", contextResetAt ?: JSONObject.NULL)
        .put("context", JSONObject().put("module", context.module?.name ?: JSONObject.NULL)
            .put("recordId", context.recordId ?: JSONObject.NULL).put("title", context.title?.let { sanitizeAiText(it, 120) } ?: JSONObject.NULL))
        .put("messages", JSONArray().apply { messages.forEach { put(it.toJson()) } })

    private fun AiMessage.toJson() = JSONObject()
        .put("id", id).put("role", role.name).put("text", sanitizeAiText(text, MAX_MESSAGE_LENGTH))
        .put("createdAt", createdAt).put("evidenceSummary", sanitizeAiText(evidenceSummary, 500))
        .put("rating", rating?.name ?: JSONObject.NULL)
        .put("actionDraft", actionDraft?.toJson() ?: JSONObject.NULL)
        .put("sources", JSONArray().apply { sources.forEach { source ->
            put(JSONObject().put("module", source.module.name).put("id", source.id).put("title", sanitizeAiText(source.title, 120)).put("detail", sanitizeAiText(source.detail, 240)))
        } })

    private fun JSONObject.toSnapshot(): AiSnapshot {
        if (optInt("schemaVersion", -1) != SCHEMA_VERSION) throw JSONException("Неизвестная версия локального хранилища AI.")
        val p = optJSONObject("preferences") ?: throw JSONException("Настройки AI повреждены.")
        val rows = optJSONArray("conversations") ?: throw JSONException("История диалогов AI повреждена.")
        val modules = p.stringArray("enabledModules").map { enumValue<AiModule>(it) }.toSet()
        return AiSnapshot(
            preferences = AiPreferences(
                usePersonalData = p.requiredBoolean("usePersonalData"), enabledModules = modules,
                mode = enumValue(p.requiredString("mode")), maxConversations = p.requiredInt("maxConversations"), hiddenInsightKeys = p.stringArray("hiddenInsightKeys").toSet()
            ),
            conversations = buildList { for (i in 0 until rows.length()) add(rows.optJSONObject(i)?.toConversation() ?: throw JSONException("Диалог AI №${i + 1} повреждён.")) }
        )
    }

    private fun JSONObject.toConversation(): AiConversation {
        val c = optJSONObject("context") ?: throw JSONException("Контекст диалога повреждён.")
        val rows = optJSONArray("messages") ?: throw JSONException("Сообщения диалога повреждены.")
        val moduleName = c.optionalString("module")
        return AiConversation(
            id = requiredString("id"), title = requiredString("title"), createdAt = requiredLong("createdAt"), updatedAt = requiredLong("updatedAt"), contextResetAt = optionalLong("contextResetAt"),
            context = AiLaunchContext(moduleName?.let { enumValue<AiModule>(it) }, c.optionalString("recordId"), c.optionalString("title")),
            messages = buildList { for (i in 0 until rows.length()) add(rows.optJSONObject(i)?.toMessage() ?: throw JSONException("Сообщение №${i + 1} повреждено.")) }
        )
    }

    private fun JSONObject.toMessage(): AiMessage {
        val sourceRows = optJSONArray("sources") ?: throw JSONException("Источники сообщения повреждены.")
        val draftJson = optJSONObject("actionDraft")
        val draft = draftJson?.let { AiActionDraft.fromJson(it) }
        return AiMessage(
            id = requiredString("id"), role = enumValue(requiredString("role")), text = requiredString("text", allowBlank = true),
            createdAt = requiredLong("createdAt"), evidenceSummary = requiredString("evidenceSummary", allowBlank = true),
            rating = optionalString("rating")?.let { enumValue<AiAnswerRating>(it) },
            sources = buildList { for (i in 0 until sourceRows.length()) {
                val s = sourceRows.optJSONObject(i) ?: throw JSONException("Источник №${i + 1} повреждён.")
                add(AiSource(enumValue(s.requiredString("module")), s.requiredString("id"), s.requiredString("title"), s.requiredString("detail", allowBlank = true)))
            } },
            actionDraft = draft
        )
    }

    private fun validate(snapshot: AiSnapshot) {
        require(snapshot.preferences.maxConversations in 5..MAX_CONVERSATIONS) { "Лимит истории должен быть от 5 до $MAX_CONVERSATIONS диалогов." }
        require(snapshot.preferences.hiddenInsightKeys.size <= MAX_HIDDEN_INSIGHTS && snapshot.preferences.hiddenInsightKeys.all { it.length in 1..80 }) { "Список скрытых выводов AI повреждён или превышает лимит." }
        require(snapshot.conversations.size <= snapshot.preferences.maxConversations) { "Локальная история превышает установленный лимит." }
        require(snapshot.conversations.map { it.id }.distinct().size == snapshot.conversations.size) { "В истории AI повторяются ID диалогов." }
        var totalChars = 0L
        snapshot.conversations.forEach { conversation ->
            require(conversation.id.isNotBlank() && conversation.title.length <= 100) { "Заголовок или ID диалога AI некорректен." }
            require(conversation.createdAt > 0L && conversation.updatedAt >= conversation.createdAt && (conversation.contextResetAt == null || conversation.contextResetAt > 0L)) { "Время диалога AI некорректно." }
            require(conversation.messages.size <= MAX_MESSAGES_PER_CONVERSATION) { "Диалог превышает лимит сообщений." }
            require(conversation.messages.map { it.id }.distinct().size == conversation.messages.size) { "В диалоге AI повторяются ID сообщений." }
            conversation.messages.forEach { message ->
                require(message.id.isNotBlank() && message.text.length <= MAX_MESSAGE_LENGTH && message.evidenceSummary.length <= 500) { "Сообщение AI превышает допустимый размер." }
                require(message.createdAt > 0L && message.sources.size <= MAX_SOURCES) { "Источники или дата сообщения AI некорректны." }
                require(message.sources.all { it.id.isNotBlank() && it.title.length <= 120 && it.detail.length <= 240 }) { "Источник AI некорректен." }
                totalChars += message.text.length + message.evidenceSummary.length
            }
        }
        require(totalChars <= MAX_TOTAL_HISTORY_CHARS) { "Общий размер истории AI превышает локальный лимит." }
    }

    private fun JSONObject.requiredString(key: String, allowBlank: Boolean = false): String {
        val value = opt(key) as? String ?: throw JSONException("Поле $key имеет неверный формат.")
        if (!allowBlank && value.isBlank()) throw JSONException("Поле $key не может быть пустым.")
        return value
    }
    private fun JSONObject.optionalString(key: String): String? = if (!has(key) || isNull(key)) null else (opt(key) as? String)?.takeIf(String::isNotBlank) ?: throw JSONException("Поле $key имеет неверный формат.")
    private fun JSONObject.requiredLong(key: String): Long = (opt(key) as? Number)?.toLong() ?: throw JSONException("Поле $key имеет неверный формат.")
    private fun JSONObject.optionalLong(key: String): Long? = if (!has(key) || isNull(key)) null else (opt(key) as? Number)?.toLong() ?: throw JSONException("Поле $key имеет неверный формат.")
    private fun JSONObject.requiredInt(key: String): Int = (opt(key) as? Number)?.toInt() ?: throw JSONException("Поле $key имеет неверный формат.")
    private fun JSONObject.requiredBoolean(key: String): Boolean = opt(key) as? Boolean ?: throw JSONException("Поле $key имеет неверный формат.")
    private fun JSONObject.stringArray(key: String): List<String> {
        val array = optJSONArray(key) ?: throw JSONException("Поле $key должно быть списком.")
        return buildList { for (i in 0 until array.length()) add(array.opt(i) as? String ?: throw JSONException("Элемент $key имеет неверный формат.")) }
    }
    private inline fun <reified T : Enum<T>> enumValue(name: String): T = enumValues<T>().firstOrNull { it.name == name } ?: throw JSONException("Неизвестное значение '$name'.")

    companion object {
        const val PREFERENCES_NAME = "dikora_ai"
        const val SNAPSHOT_KEY = "ai_snapshot_v1"
        const val MAX_CONVERSATIONS = 30
        const val MAX_MESSAGES_PER_CONVERSATION = 60
        const val MAX_MESSAGE_LENGTH = 1_500
        const val MAX_SOURCES = 20
        const val MAX_TOTAL_HISTORY_CHARS = 450_000
        private const val MAX_HIDDEN_INSIGHTS = 50
        private const val SCHEMA_VERSION = 1
        private val STORE_LOCK = Any()
    }
}
