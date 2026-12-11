package ru.dikora.app.data.ai

import android.content.Context
import android.content.SharedPreferences
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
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
object ApiKeyStorageSecurity {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "dikora_ai_byok_key_v1"
    private const val AES_GCM = "AES/GCM/NoPadding"
    private const val GCM_TAG_LENGTH = 128
    private const val GCM_IV_LENGTH = 12

    /** Never persist a credential unless Android Keystore encryption succeeds. */
    fun protectKey(plain: String): String {
        if (plain.isBlank()) return ""
        return protectWithKeyStore(plain)
    }

    /** Legacy obfuscated/plaintext values and invalid ciphertext are not usable credentials. */
    fun unprotectKey(protected: String): String {
        if (!protected.startsWith("ks:")) return ""
        return try {
            unprotectWithKeyStore(protected.removePrefix("ks:"))
        } catch (_: Exception) {
            ""
        }
    }

    private fun protectWithKeyStore(plain: String): String {
        val keyStore = java.security.KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val secretKey = if (!keyStore.containsAlias(KEY_ALIAS)) {
            val keyGen = javax.crypto.KeyGenerator.getInstance(
                android.security.keystore.KeyProperties.KEY_ALGORITHM_AES,
                ANDROID_KEYSTORE
            )
            keyGen.init(
                android.security.keystore.KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or android.security.keystore.KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            keyGen.generateKey()
        } else {
            (keyStore.getEntry(KEY_ALIAS, null) as java.security.KeyStore.SecretKeyEntry).secretKey
        }

        val cipher = javax.crypto.Cipher.getInstance(AES_GCM)
        cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + ciphertext.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)
        return "ks:" + java.util.Base64.getEncoder().encodeToString(combined)
    }

    private fun unprotectWithKeyStore(b64: String): String {
        val combined = java.util.Base64.getDecoder().decode(b64)
        if (combined.size <= GCM_IV_LENGTH) return ""
        val iv = ByteArray(GCM_IV_LENGTH)
        val ciphertext = ByteArray(combined.size - GCM_IV_LENGTH)
        System.arraycopy(combined, 0, iv, 0, GCM_IV_LENGTH)
        System.arraycopy(combined, GCM_IV_LENGTH, ciphertext, 0, ciphertext.size)

        val keyStore = java.security.KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val secretKey = (keyStore.getEntry(KEY_ALIAS, null) as java.security.KeyStore.SecretKeyEntry).secretKey
        val cipher = javax.crypto.Cipher.getInstance(AES_GCM)
        val spec = javax.crypto.spec.GCMParameterSpec(GCM_TAG_LENGTH, iv)
        cipher.init(javax.crypto.Cipher.DECRYPT_MODE, secretKey, spec)
        val decrypted = cipher.doFinal(ciphertext)
        return String(decrypted, Charsets.UTF_8)
    }


}

class SharedPreferencesAiStorage internal constructor(private val prefs: SharedPreferences) : AiStorage {
    constructor(context: Context) : this(context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE))

    override fun load(): AiLoadResult = synchronized(STORE_LOCK) { readUnsafe() }

    override fun update(transform: (AiSnapshot) -> AiSnapshot): AiWriteResult {
        val lease = LocalRestoreWriteBarrier.instance.tryWriter()
            ?: return AiWriteResult.Failure("Запись временно заблокирована операцией восстановления.")
        return lease.use {
            synchronized(STORE_LOCK) {
                val before = when (val result = readUnsafe()) {
                    is AiLoadResult.Success -> result.snapshot
                    is AiLoadResult.Failure -> return@synchronized AiWriteResult.Failure(result.message)
                }
                val next = try { transform(before).sanitized().withoutInactiveCloudKey().also(::validate) } catch (error: Exception) {
                    return@synchronized AiWriteResult.Failure(error.message ?: "Изменение AI отклонено.")
                }
                val encoded = try {
                    next.toJson().toString()
                } catch (_: Exception) {
                    return@synchronized AiWriteResult.Failure("Не удалось защитить API-ключ в Android Keystore. Настройки не изменены; повтори попытку или отключи облачный режим.")
                }
                val committed = runCatching { prefs.edit().putString(SNAPSHOT_KEY, encoded).commit() }.getOrDefault(false)
                val observed = readUnsafe()
                if (committed && observed is AiLoadResult.Success && observed.snapshot == next) AiWriteResult.Saved(next)
                else AiWriteResult.Failure(if (committed) "Не удалось подтвердить запись AI повторным чтением; перечитай данные перед повтором." else "Запись AI могла сохраниться; перечитай данные перед повтором.")
            }
        }
    }

    override fun clearHistory(): AiWriteResult = update { it.copy(conversations = emptyList()) }

    private fun readUnsafe(): AiLoadResult = try {
        val raw = prefs.getString(SNAPSHOT_KEY, null)
        val document = raw?.let(::JSONObject)
        val snapshot = document?.toSnapshot() ?: AiSnapshot()
        validate(snapshot)
        // Retire old reversible credentials only after the remaining snapshot validates.
        // Do not attempt to decode them, and preserve all other fields byte-for-field semantically.
        val settings = document?.optJSONObject("preferences")
        val storedKey = settings?.optString("userCloudApiKey").orEmpty()
        if (storedKey.isNotBlank() && !storedKey.startsWith("ks:")) {
            requireNotNull(settings).put("userCloudApiKey", "").put("isCloudConsentGranted", false)
            val cleaned = requireNotNull(document).toString()
            // Reading legacy credentials may mutate the document. Admission is nonblocking.
            val lease = LocalRestoreWriteBarrier.instance.tryWriter()
                ?: error("Очистка устаревшего ключа временно заблокирована.")
            lease.use {
                check(prefs.edit().putString(SNAPSHOT_KEY, cleaned).commit() &&
                    prefs.getString(SNAPSHOT_KEY, null) == cleaned) { "Не удалось удалить устаревший небезопасный API-ключ." }
            }
        }
        AiLoadResult.Success(snapshot)
    } catch (error: Exception) {
        AiLoadResult.Failure("Не удалось прочитать локальные данные AI. Исходные данные не изменены. ${error.message ?: "Хранилище повреждено."}")
    }

    private fun AiSnapshot.withoutInactiveCloudKey(): AiSnapshot =
        if (!preferences.isCloudConsentGranted ||
            preferences.providerMode == AiProviderMode.ONLY_LOCAL ||
            preferences.providerMode == AiProviderMode.DISABLED) {
            copy(preferences = preferences.copy(userCloudApiKey = ""))
        } else this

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
            .put("hiddenInsightKeys", JSONArray().apply { preferences.hiddenInsightKeys.sorted().forEach { put(it) } })
            .put("providerMode", preferences.providerMode.name)
            .put("selectedModelId", preferences.selectedModelId)
            .put("isCloudConsentGranted", preferences.isCloudConsentGranted)
            .put("userCloudApiKey", if (preferences.isCloudConsentGranted && preferences.providerMode != AiProviderMode.ONLY_LOCAL && preferences.providerMode != AiProviderMode.DISABLED) ApiKeyStorageSecurity.protectKey(preferences.userCloudApiKey) else "")
            .put("downloadOverWifiOnly", preferences.downloadOverWifiOnly)
            .put("userProfile", JSONObject()
                .put("isProfileEnabled", preferences.userProfile.isProfileEnabled)
                .put("activities", JSONArray().apply { preferences.userProfile.activities.sortedBy { it.ordinal }.forEach { put(it.name) } })
                .put("seasons", JSONArray().apply { preferences.userProfile.seasons.sortedBy { it.ordinal }.forEach { put(it.name) } })
                .put("favoriteSpecies", JSONArray().apply { preferences.userProfile.favoriteSpecies.forEach { put(it) } })
                .put("preferredGearCategories", JSONArray().apply { preferences.userProfile.preferredGearCategories.forEach { put(it) } })
                .put("preferredWaterTypes", JSONArray().apply { preferences.userProfile.preferredWaterTypes.forEach { put(it) } })
                .put("experienceLevel", preferences.userProfile.experienceLevel.name)
                .put("generalizedLocations", JSONArray().apply { preferences.userProfile.generalizedLocations.forEach { put(it) } })
                .put("customNotes", sanitizeAiText(preferences.userProfile.customNotes, 500)))
            .put("feedbackProfile", JSONObject()
                .put("helpfulTopics", JSONObject().apply { preferences.feedbackProfile.helpfulTopics.forEach { (k, v) -> put(k, v) } })
                .put("unhelpfulTopics", JSONObject().apply { preferences.feedbackProfile.unhelpfulTopics.forEach { (k, v) -> put(k, v) } })
                .put("appliedActionTypes", JSONObject().apply { preferences.feedbackProfile.appliedActionTypes.forEach { (k, v) -> put(k, v) } })
                .put("dismissedActionTypes", JSONObject().apply { preferences.feedbackProfile.dismissedActionTypes.forEach { (k, v) -> put(k, v) } })))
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
        if (requiredInt("schemaVersion") != SCHEMA_VERSION) throw JSONException("Неизвестная версия локального хранилища AI.")
        val p = optJSONObject("preferences") ?: throw JSONException("Настройки AI повреждены.")
        val rows = optJSONArray("conversations") ?: throw JSONException("История диалогов AI повреждена.")
        val modules = p.stringArray("enabledModules").map { enumValue<AiModule>(it) }.toSet()

        val upJson = p.optJSONObject("userProfile")
        val userProfile = if (upJson == null) {
            AiUserProfile()
        } else {
            val activities = upJson.optJSONArray("activities")?.let { arr ->
                (0 until arr.length()).mapNotNull { idx ->
                    runCatching { enumValue<AiActivityKind>(arr.getString(idx)) }.getOrNull()
                }.toSet()
            } ?: emptySet()
            val seasons = upJson.optJSONArray("seasons")?.let { arr ->
                (0 until arr.length()).mapNotNull { idx ->
                    runCatching { enumValue<AiSeason>(arr.getString(idx)) }.getOrNull()
                }.toSet()
            } ?: emptySet()
            val favSpecies = upJson.optJSONArray("favoriteSpecies")?.let { arr ->
                (0 until arr.length()).mapNotNull { idx -> arr.optString(idx).takeIf { it.isNotBlank() } }
            } ?: emptyList()
            val gearCats = upJson.optJSONArray("preferredGearCategories")?.let { arr ->
                (0 until arr.length()).mapNotNull { idx -> arr.optString(idx).takeIf { it.isNotBlank() } }
            } ?: emptyList()
            val waterTypes = upJson.optJSONArray("preferredWaterTypes")?.let { arr ->
                (0 until arr.length()).mapNotNull { idx -> arr.optString(idx).takeIf { it.isNotBlank() } }
            } ?: emptyList()
            val expLevelStr = upJson.optString("experienceLevel", AiExperienceLevel.INTERMEDIATE.name)
            val expLevel = runCatching { enumValue<AiExperienceLevel>(expLevelStr) }.getOrDefault(AiExperienceLevel.INTERMEDIATE)
            val locations = upJson.optJSONArray("generalizedLocations")?.let { arr ->
                (0 until arr.length()).mapNotNull { idx -> arr.optString(idx).takeIf { it.isNotBlank() } }
            } ?: emptyList()
            val notes = upJson.optString("customNotes", "")
            AiUserProfile(
                isProfileEnabled = upJson.optBoolean("isProfileEnabled", true),
                activities = activities,
                seasons = seasons,
                favoriteSpecies = favSpecies,
                preferredGearCategories = gearCats,
                preferredWaterTypes = waterTypes,
                experienceLevel = expLevel,
                generalizedLocations = locations,
                customNotes = notes
            )
        }

        val fpJson = p.optJSONObject("feedbackProfile")
        val feedbackProfile = if (fpJson == null) {
            AiFeedbackProfile()
        } else {
            fun parseMap(obj: JSONObject?): Map<String, Int> {
                if (obj == null) return emptyMap()
                val map = mutableMapOf<String, Int>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    map[k] = obj.optInt(k, 0)
                }
                return map
            }
            AiFeedbackProfile(
                helpfulTopics = parseMap(fpJson.optJSONObject("helpfulTopics")),
                unhelpfulTopics = parseMap(fpJson.optJSONObject("unhelpfulTopics")),
                appliedActionTypes = parseMap(fpJson.optJSONObject("appliedActionTypes")),
                dismissedActionTypes = parseMap(fpJson.optJSONObject("dismissedActionTypes"))
            )
        }

        val providerMode = if (!p.has("providerMode")) AiProviderMode.AUTO else enumValue<AiProviderMode>(p.requiredString("providerMode"))
        val selectedModelId = if (!p.has("selectedModelId")) "qwen2.5-0.5b-instruct-q4" else p.requiredString("selectedModelId")
        val rawCloudApiKey = if (!p.has("userCloudApiKey")) "" else p.requiredString("userCloudApiKey", allowBlank = true)
        val userCloudApiKey = ApiKeyStorageSecurity.unprotectKey(rawCloudApiKey)
        val isCloudConsentGranted = (if (!p.has("isCloudConsentGranted")) false else p.requiredBoolean("isCloudConsentGranted")) &&
            (rawCloudApiKey.isBlank() || userCloudApiKey.isNotBlank())
        val downloadOverWifiOnly = if (!p.has("downloadOverWifiOnly")) true else p.requiredBoolean("downloadOverWifiOnly")

        return AiSnapshot(
            preferences = AiPreferences(
                usePersonalData = p.requiredBoolean("usePersonalData"), enabledModules = modules,
                mode = enumValue(p.requiredString("mode")), maxConversations = p.requiredInt("maxConversations"), hiddenInsightKeys = p.stringArray("hiddenInsightKeys").toSet(),
                userProfile = userProfile, feedbackProfile = feedbackProfile,
                providerMode = providerMode, selectedModelId = selectedModelId,
                isCloudConsentGranted = isCloudConsentGranted, userCloudApiKey = userCloudApiKey,
                downloadOverWifiOnly = downloadOverWifiOnly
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
        val draftJson = if (!has("actionDraft") || isNull("actionDraft")) null else optJSONObject("actionDraft")
            ?: throw JSONException("Черновик действия повреждён.")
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
        require(snapshot.preferences.userProfile.customNotes.length <= 1_000) { "Заметки профиля AI превышают допустимый размер." }
        require(snapshot.preferences.userProfile.favoriteSpecies.size <= 50) { "Список избранных видов рыб/дичи превышает лимит." }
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
    private fun JSONObject.requiredLong(key: String): Long = ru.dikora.app.data.core.StoredNumbers.exactLong(opt(key)) ?: throw JSONException("Поле $key имеет неверный формат.")
    private fun JSONObject.optionalLong(key: String): Long? = if (!has(key) || isNull(key)) null else ru.dikora.app.data.core.StoredNumbers.exactLong(opt(key)) ?: throw JSONException("Поле $key имеет неверный формат.")
    private fun JSONObject.requiredInt(key: String): Int = ru.dikora.app.data.core.StoredNumbers.exactInt(opt(key)) ?: throw JSONException("Поле $key имеет неверный формат.")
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
