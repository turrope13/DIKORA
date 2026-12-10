package ru.dikora.app.data.community

import android.content.Context
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.Locale

interface CommunityStorage {
    fun load(): CommunityLoadResult
    fun update(transform: (CommunitySnapshot) -> CommunitySnapshot): CommunityWriteResult
}

/** Isolated, local-only namespace. A damaged snapshot is never replaced with defaults. */
class SharedPreferencesCommunityStorage(context: Context) : CommunityStorage {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun load(): CommunityLoadResult = synchronized(STORE_LOCK) { loadUnsafe() }

    override fun update(transform: (CommunitySnapshot) -> CommunitySnapshot): CommunityWriteResult {
        val lease = LocalRestoreWriteBarrier.instance.tryWriter()
            ?: return CommunityWriteResult.Failure("Запись временно заблокирована операцией восстановления.")
        return lease.use {
            synchronized(STORE_LOCK) {
                val before = when (val result = loadUnsafe()) {
                    is CommunityLoadResult.Success -> result.snapshot
                    is CommunityLoadResult.Failure -> return@synchronized CommunityWriteResult.Failure(result.message)
                }
                val updated = try { transform(before).also(::validate) } catch (error: Exception) {
                    return@synchronized CommunityWriteResult.Failure(error.message ?: "Изменение COMMUNITY отклонено.")
                }
                val encoded = runCatching { updated.toJson().toString() }.getOrElse {
                    return@synchronized CommunityWriteResult.Failure(it.message ?: "Не удалось подготовить локальную запись COMMUNITY.")
                }
                val committed = runCatching { preferences.edit().putString(SNAPSHOT_KEY, encoded).commit() }.getOrDefault(false)
                val after = loadUnsafe()
                if (committed && after is CommunityLoadResult.Success && after.snapshot == updated) {
                    CommunityWriteResult.Saved(updated)
                } else {
                    CommunityWriteResult.Failure(
                        if (committed) "Сохранение COMMUNITY не подтверждено повторным чтением. Исходные данные могли сохраниться; перечитай их перед повтором."
                        else "Не удалось подтвердить сохранение COMMUNITY. Исходные данные могли сохраниться; перечитай их перед повтором.",
                        uncertain = true
                    )
                }
            }
        }
    }

    private fun loadUnsafe(): CommunityLoadResult = try {
        val raw = preferences.getString(SNAPSHOT_KEY, null)
        val snapshot = if (raw == null) CommunitySnapshot() else JSONObject(raw).toSnapshot()
        validate(snapshot)
        CommunityLoadResult.Success(snapshot)
    } catch (error: Exception) {
        CommunityLoadResult.Failure("Не удалось прочитать локальные данные COMMUNITY. Исходные данные не изменены. ${error.message ?: "Хранилище повреждено."}")
    }

    private fun JSONObject.toSnapshot(): CommunitySnapshot {
        if (optInt("schemaVersion", -1) != SCHEMA_VERSION) throw JSONException("Неизвестная версия хранилища COMMUNITY.")
        val profile = optJSONObject("profile") ?: throw JSONException("Локальный профиль отсутствует или повреждён.")
        val drafts = optJSONArray("drafts") ?: throw JSONException("Список черновиков отсутствует или повреждён.")
        val settings = optJSONObject("settings") ?: throw JSONException("Настройки COMMUNITY отсутствуют или повреждены.")
        return CommunitySnapshot(
            profile = profile.toProfile(),
            drafts = buildList { for (i in 0 until drafts.length()) add(drafts.optJSONObject(i)?.toDraft() ?: throw JSONException("Черновик №${i + 1} имеет неверный формат.")) },
            settings = settings.toSettings()
        )
    }

    private fun JSONObject.toProfile() = CommunityProfile(
        id = requiredString("id"), displayName = requiredString("displayName", allowBlank = true),
        avatarFileName = optionalString("avatarFileName"), bio = requiredString("bio", allowBlank = true),
        interests = enumArray("interests", CommunityInterest.entries), region = requiredString("region", allowBlank = true),
        createdAt = requiredLong("createdAt"), visibility = requiredEnum("visibility", CommunityProfileVisibility.entries)
    )

    private fun JSONObject.toDraft() = CommunityDraft(
        id = requiredString("id"), title = requiredString("title", allowBlank = true), body = requiredString("body", allowBlank = true),
        type = requiredEnum("type", CommunityPostType.entries), photoFileNames = stringArray("photoFileNames"),
        tags = stringArray("tags"), happenedAt = requiredLong("happenedAt"), outingId = optionalString("outingId"),
        mapPlaceId = optionalString("mapPlaceId"), gearItemId = optionalString("gearItemId"), gearKitId = optionalString("gearKitId"),
        knowledgeArticleId = optionalString("knowledgeArticleId"), weatherObservationId = optionalString("weatherObservationId"),
        region = requiredString("region", allowBlank = true), placeDisclosure = requiredEnum("placeDisclosure", CommunityPlaceDisclosure.entries),
        visibility = requiredEnum("visibility", CommunityVisibility.entries), status = requiredEnum("status", CommunityDraftStatus.entries),
        photoPrivacyConfirmed = requiredBoolean("photoPrivacyConfirmed"), coordinateDisclosureConfirmed = requiredBoolean("coordinateDisclosureConfirmed"),
        serverPostId = optionalString("serverPostId"), createdAt = requiredLong("createdAt"), updatedAt = requiredLong("updatedAt")
    )

    private fun JSONObject.toSettings() = CommunitySettings(
        selectedThemes = enumArray("selectedThemes", CommunityTheme.entries),
        blockedTopics = stringArray("blockedTopics")
    )

    private fun CommunitySnapshot.toJson() = JSONObject()
        .put("schemaVersion", SCHEMA_VERSION)
        .put("profile", profile.toJson())
        .put("drafts", JSONArray().apply { drafts.forEach { put(it.toJson()) } })
        .put("settings", settings.toJson())

    private fun CommunityProfile.toJson() = JSONObject()
        .put("id", id).put("displayName", displayName).put("avatarFileName", avatarFileName ?: JSONObject.NULL)
        .put("bio", bio).put("interests", enumNames(interests)).put("region", region).put("createdAt", createdAt).put("visibility", visibility.name)

    private fun CommunityDraft.toJson() = JSONObject()
        .put("id", id).put("title", title).put("body", body).put("type", type.name)
        .put("photoFileNames", JSONArray(photoFileNames)).put("tags", JSONArray(tags)).put("happenedAt", happenedAt)
        .put("outingId", outingId ?: JSONObject.NULL).put("mapPlaceId", mapPlaceId ?: JSONObject.NULL)
        .put("gearItemId", gearItemId ?: JSONObject.NULL).put("gearKitId", gearKitId ?: JSONObject.NULL)
        .put("knowledgeArticleId", knowledgeArticleId ?: JSONObject.NULL).put("weatherObservationId", weatherObservationId ?: JSONObject.NULL)
        .put("region", region).put("placeDisclosure", placeDisclosure.name).put("visibility", visibility.name).put("status", status.name)
        .put("photoPrivacyConfirmed", photoPrivacyConfirmed).put("coordinateDisclosureConfirmed", coordinateDisclosureConfirmed)
        .put("serverPostId", serverPostId ?: JSONObject.NULL).put("createdAt", createdAt).put("updatedAt", updatedAt)

    private fun CommunitySettings.toJson() = JSONObject()
        .put("selectedThemes", enumNames(selectedThemes)).put("blockedTopics", JSONArray(blockedTopics))

    private fun enumNames(values: List<Enum<*>>) = JSONArray().apply { values.forEach { put(it.name) } }

    private fun validate(snapshot: CommunitySnapshot) {
        val profile = snapshot.profile
        require(profile.id == CommunityProfile.LOCAL_PROFILE_ID) { "ID локального гостевого профиля недопустим." }
        require(profile.displayName.length <= MAX_NAME && profile.bio.length <= MAX_BIO && profile.region.length <= MAX_REGION) { "Данные профиля превышают допустимый размер." }
        require(profile.createdAt > 0L && profile.avatarFileName?.let(::isSafePhotoName) != false) { "Профиль содержит неверную дату или имя фото." }
        require(profile.interests.distinct().size == profile.interests.size) { "В интересах профиля повторяются категории." }
        require(snapshot.drafts.size <= MAX_DRAFTS) { "Достигнут предел локальных черновиков ($MAX_DRAFTS). Удали ненужные черновики вручную." }
        require(snapshot.drafts.map { it.id }.distinct().size == snapshot.drafts.size) { "У черновиков COMMUNITY повторяются ID." }
        require(snapshot.drafts.sumOf { it.title.length + it.body.length + it.tags.sumOf(String::length) } <= MAX_TOTAL_TEXT) { "Общий объём текстов черновиков превышает локальный лимит." }
        snapshot.drafts.forEach { draft ->
            require(draft.id.isNotBlank() && draft.title.length <= MAX_TITLE && draft.body.length <= MAX_BODY) { "Заголовок или текст черновика превышает допустимый размер." }
            require(draft.tags.size <= MAX_TAGS && draft.tags.all { it.length in 1..MAX_TAG_LENGTH } && draft.tags.distinctBy { it.lowercase(Locale.ROOT) }.size == draft.tags.size) { "Теги черновика указаны неверно." }
            require(draft.photoFileNames.size <= MAX_PHOTOS_PER_DRAFT && draft.photoFileNames.distinct().size == draft.photoFileNames.size && draft.photoFileNames.all(::isSafePhotoName)) { "Список фотографий черновика указан неверно." }
            require(draft.happenedAt > 0L && draft.createdAt > 0L && draft.updatedAt >= draft.createdAt) { "Даты черновика указаны неверно." }
            require(draft.region.length <= MAX_REGION) { "Регион черновика слишком длинный." }
            require(draft.visibility != CommunityVisibility.PUBLIC || (draft.status == CommunityDraftStatus.PUBLISHED && !draft.serverPostId.isNullOrBlank())) { "Публичный статус допустим только после подтверждения сервера." }
            require(draft.status != CommunityDraftStatus.PUBLISHED || (draft.visibility == CommunityVisibility.PUBLIC && !draft.serverPostId.isNullOrBlank())) { "Состояние «Опубликовано» требует подтверждения сервера и его ID." }
            require(draft.status != CommunityDraftStatus.READY_FOR_PUBLICATION || draft.visibility == CommunityVisibility.PREPARED) { "Подготовленный черновик должен иметь соответствующий режим приватности." }
            require(draft.status !in setOf(CommunityDraftStatus.READY_FOR_PUBLICATION, CommunityDraftStatus.PUBLISHED) || draft.photoFileNames.isEmpty() || draft.photoPrivacyConfirmed) { "Для подготовки нужно подтвердить ручную проверку фото и возможных EXIF-геометок." }
            require(draft.status !in setOf(CommunityDraftStatus.READY_FOR_PUBLICATION, CommunityDraftStatus.PUBLISHED) || !containsCoordinatePair(draft) || draft.coordinateDisclosureConfirmed) { "Подготовленный текст содержит возможные координаты без отдельного подтверждения." }
            require(draft.status != CommunityDraftStatus.DRAFT || draft.visibility == CommunityVisibility.PERSONAL) { "Черновик по умолчанию остаётся личным." }
            require(draft.serverPostId == null || draft.serverPostId.length <= 200) { "ID серверной публикации превышает допустимую длину." }
        }
        require(snapshot.settings.selectedThemes.distinct().size == snapshot.settings.selectedThemes.size) { "В выбранных тематиках есть повторы." }
        require(snapshot.settings.blockedTopics.size <= MAX_BLOCKED_TOPICS && snapshot.settings.blockedTopics.all { it.length in 1..MAX_BLOCKED_TOPIC_LENGTH } && snapshot.settings.blockedTopics.distinctBy { it.lowercase(Locale.ROOT) }.size == snapshot.settings.blockedTopics.size) { "Локальный список нежелательных тем указан неверно." }
    }

    private fun JSONObject.requiredString(key: String, allowBlank: Boolean = false): String {
        val value = opt(key) as? String ?: throw JSONException("Поле $key имеет неверный формат.")
        if (!allowBlank && value.isBlank()) throw JSONException("Поле $key не может быть пустым.")
        return value
    }
    private fun JSONObject.requiredLong(key: String): Long = ru.dikora.app.data.core.StoredNumbers.exactLong(opt(key)) ?: throw JSONException("Поле $key имеет неверный формат.")
    private fun JSONObject.requiredBoolean(key: String): Boolean = opt(key) as? Boolean ?: throw JSONException("Поле $key имеет неверный формат.")
    private fun JSONObject.optionalString(key: String): String? = if (!has(key) || isNull(key)) null else (opt(key) as? String)?.takeIf(String::isNotBlank) ?: throw JSONException("Поле $key имеет неверный формат.")
    private fun JSONObject.stringArray(key: String): List<String> {
        val array = optJSONArray(key) ?: throw JSONException("Поле $key должно быть списком.")
        return buildList { for (i in 0 until array.length()) add(array.optString(i).takeIf { array.opt(i) is String } ?: throw JSONException("Элемент $key имеет неверный формат.")) }
    }
    private fun <T : Enum<T>> JSONObject.requiredEnum(key: String, values: List<T>): T {
        val value = requiredString(key)
        return values.firstOrNull { it.name == value } ?: throw JSONException("Неизвестное значение поля $key.")
    }
    private fun <T : Enum<T>> JSONObject.enumArray(key: String, values: List<T>): List<T> = stringArray(key).map { name ->
        values.firstOrNull { it.name == name } ?: throw JSONException("Неизвестная категория в поле $key.")
    }
    private fun containsCoordinatePair(draft: CommunityDraft): Boolean {
        val pattern = Regex("(?<!\\d)-?\\d{1,3}[.,]\\d{4,}\\s*[,;/]\\s*-?\\d{1,3}[.,]\\d{4,}(?!\\d)")
        return pattern.containsMatchIn(listOf(draft.title, draft.body, draft.tags.joinToString(" "), draft.region).joinToString(" "))
    }

    private fun isSafePhotoName(value: String): Boolean = value.matches(Regex("[0-9a-fA-F-]{36}\\.img"))

    companion object {
        const val PREFERENCES_NAME = "dikora_community"
        const val SNAPSHOT_KEY = "community_v1"
        private const val SCHEMA_VERSION = 1
        private const val MAX_DRAFTS = 100
        private const val MAX_TITLE = 120
        private const val MAX_BODY = 12_000
        private const val MAX_BIO = 500
        private const val MAX_NAME = 80
        private const val MAX_REGION = 100
        private const val MAX_TAGS = 20
        private const val MAX_TAG_LENGTH = 40
        private const val MAX_TOTAL_TEXT = 1_500_000
        private const val MAX_PHOTOS_PER_DRAFT = 5
        private const val MAX_BLOCKED_TOPICS = 50
        private const val MAX_BLOCKED_TOPIC_LENGTH = 60
        private val STORE_LOCK = Any()
    }
}
