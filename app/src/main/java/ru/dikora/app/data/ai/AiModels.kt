package ru.dikora.app.data.ai

import java.util.UUID

enum class AiModule(val label: String) {
    JOURNAL("JOURNAL"), MAP("MAP"), GEAR("GEAR"), PLANNER("PLANNER"),
    KNOWLEDGE("KNOWLEDGE"), WEATHER("WEATHER"), SAFETY("SAFETY"), COMMUNITY("COMMUNITY")
}

enum class AiMode(val label: String, val module: AiModule?) {
    LOCAL("Локальный помощник", null), DATA("Анализ моих данных", null), KNOWLEDGE("Поиск по энциклопедии", AiModule.KNOWLEDGE),
    TRIP("Подготовка поездки", AiModule.PLANNER), GEAR("Снаряжение", AiModule.GEAR), SAFETY("Безопасность", AiModule.SAFETY)
}

data class AiLaunchContext(val module: AiModule? = null, val recordId: String? = null, val title: String? = null)

data class AiSource(val module: AiModule, val id: String, val title: String, val detail: String = "")

data class AiMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: AiMessageRole,
    val text: String,
    val createdAt: Long = System.currentTimeMillis(),
    val sources: List<AiSource> = emptyList(),
    val evidenceSummary: String = "",
    val rating: AiAnswerRating? = null,
    val actionDraft: AiActionDraft? = null
)

enum class AiMessageRole { USER, ASSISTANT }
enum class AiAnswerRating { USEFUL, NOT_USEFUL }

enum class AiActivityKind(val label: String) {
    FISHING("Рыбалка"),
    HUNTING("Охота"),
    HIKING("Походы"),
    CAMPING("Кемпинг / Стоянка"),
    BUSHCRAFT("Выживание / Бушкрафт"),
    WINTER_EXPEDITIONS("Зимние выезды")
}

enum class AiSeason(val label: String) {
    SPRING("Весна"),
    SUMMER("Лето"),
    AUTUMN("Осень"),
    WINTER("Зима")
}

enum class AiExperienceLevel(val label: String) {
    BEGINNER("Начинающий"),
    INTERMEDIATE("Любитель"),
    ADVANCED("Опытный"),
    EXPERT("Профессионал")
}

data class AiUserProfile(
    val isProfileEnabled: Boolean = true,
    val activities: Set<AiActivityKind> = emptySet(),
    val seasons: Set<AiSeason> = emptySet(),
    val favoriteSpecies: List<String> = emptyList(),
    val preferredGearCategories: List<String> = emptyList(),
    val preferredWaterTypes: List<String> = emptyList(),
    val experienceLevel: AiExperienceLevel = AiExperienceLevel.INTERMEDIATE,
    val generalizedLocations: List<String> = emptyList(),
    val customNotes: String = ""
)

data class AiFeedbackProfile(
    val helpfulTopics: Map<String, Int> = emptyMap(),
    val unhelpfulTopics: Map<String, Int> = emptyMap(),
    val appliedActionTypes: Map<String, Int> = emptyMap(),
    val dismissedActionTypes: Map<String, Int> = emptyMap()
) {
    fun topicMultiplier(topic: String): Float {
        val norm = topic.lowercase(java.util.Locale.ROOT).replace('ё', 'е').trim()
        val stem = AiRussianStemmer.stem(norm)
        val helpful = helpfulTopics.entries.filter { (k, _) ->
            val kn = k.lowercase(java.util.Locale.ROOT).replace('ё', 'е').trim()
            norm.contains(kn) || kn.contains(norm) || stem == AiRussianStemmer.stem(kn)
        }.sumOf { it.value }
        val unhelpful = unhelpfulTopics.entries.filter { (k, _) ->
            val kn = k.lowercase(java.util.Locale.ROOT).replace('ё', 'е').trim()
            norm.contains(kn) || kn.contains(norm) || stem == AiRussianStemmer.stem(kn)
        }.sumOf { it.value }
        val total = helpful + unhelpful
        if (total == 0) return 1.0f
        val ratio = (helpful - unhelpful).toFloat() / total.toFloat()
        return (1.0f + ratio * 0.4f).coerceIn(0.6f, 1.5f)
    }

    fun withRating(topic: String, rating: AiAnswerRating): AiFeedbackProfile {
        return if (rating == AiAnswerRating.USEFUL) {
            copy(helpfulTopics = helpfulTopics + (topic to (helpfulTopics[topic] ?: 0) + 1))
        } else {
            copy(unhelpfulTopics = unhelpfulTopics + (topic to (unhelpfulTopics[topic] ?: 0) + 1))
        }
    }

    fun withAction(actionType: String, applied: Boolean): AiFeedbackProfile {
        return if (applied) {
            copy(appliedActionTypes = appliedActionTypes + (actionType to (appliedActionTypes[actionType] ?: 0) + 1))
        } else {
            copy(dismissedActionTypes = dismissedActionTypes + (actionType to (dismissedActionTypes[actionType] ?: 0) + 1))
        }
    }
}

enum class EpistemicCategory(val label: String, val badge: String) {
    VERIFIED_KNOWLEDGE("Проверенные знания", "[✓ Проверенные знания]"),
    USER_RECORD("Данные пользователя", "[📓 Данные пользователя]"),
    PRACTICAL_HEURISTIC("Практическая эвристика", "[💡 Экспертная эвристика]"),
    STATISTICAL_HYPOTHESIS("Статистическая гипотеза", "[📊 Статистическая гипотеза]")
}

data class EpistemicStatement(
    val category: EpistemicCategory,
    val statement: String,
    val sourceReference: String? = null
)

data class AiConversation(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Новый диалог",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
    val contextResetAt: Long? = null,
    val context: AiLaunchContext = AiLaunchContext(),
    val messages: List<AiMessage> = emptyList()
)

data class AiPreferences(
    val usePersonalData: Boolean = false,
    val enabledModules: Set<AiModule> = emptySet(),
    val mode: AiMode = AiMode.LOCAL,
    val maxConversations: Int = 30,
    val hiddenInsightKeys: Set<String> = emptySet(),
    val userProfile: AiUserProfile = AiUserProfile(),
    val feedbackProfile: AiFeedbackProfile = AiFeedbackProfile(),
    val providerMode: AiProviderMode = AiProviderMode.AUTO,
    val selectedModelId: String = "qwen2.5-0.5b-instruct-q4",
    val isCloudConsentGranted: Boolean = false,
    val userCloudApiKey: String = "",
    val downloadOverWifiOnly: Boolean = true
)

data class AiSnapshot(val conversations: List<AiConversation> = emptyList(), val preferences: AiPreferences = AiPreferences())

sealed interface AiLoadResult {
    data class Success(val snapshot: AiSnapshot) : AiLoadResult
    data class Failure(val message: String) : AiLoadResult
}

sealed interface AiWriteResult {
    data class Saved(val snapshot: AiSnapshot) : AiWriteResult
    data class Failure(val message: String) : AiWriteResult
}

data class AiAnswer(
    val text: String,
    val sources: List<AiSource> = emptyList(),
    val evidenceSummary: String = "",
    val nextActions: List<String> = emptyList(),
    val mode: AiMode,
    val insufficientData: Boolean = false,
    val insightKey: String? = null,
    val actionDraft: AiActionDraft? = null,
    val epistemicBreakdown: List<EpistemicStatement> = emptyList(),
    val providerAttribution: AiProviderType = AiProviderType.DETERMINISTIC_CORE,
    val productReport: PriceComparisonReport? = null
)

/** No cloud implementation exists. Implementations must require a separate, explicit consent path. */
interface AiProvider {
    suspend fun answer(prompt: String, context: String): Result<String>
}

class NotConfiguredAiProvider : AiProvider {
    override suspend fun answer(prompt: String, context: String): Result<String> =
        Result.failure(IllegalStateException("Внешний AI-провайдер не подключён."))
}

/** Extension point only; no model, image transfer, or fabricated recognition is provided. */
interface AiImageRecognitionProvider {
    suspend fun recognize(localImageReference: String): Result<List<AiImageCandidate>>
}

data class AiImageCandidate(val label: String, val confidence: Float, val limitations: String)

class NotConfiguredAiImageRecognitionProvider : AiImageRecognitionProvider {
    override suspend fun recognize(localImageReference: String): Result<List<AiImageCandidate>> =
        Result.failure(IllegalStateException("Распознавание фотографий не подключено."))
}

internal fun sanitizeAiText(value: String, limit: Int = 1_500): String {
    val preciseCoordinates = Regex("(?<!\\d)-?\\d{1,3}[.,]\\d{4,}\\s*[,;/]\\s*-?\\d{1,3}[.,]\\d{4,}(?!\\d)")
    val decimalCoordinatePair = Regex("(?<![\\d.])[-+]?(?:[0-8]?\\d|90)[.,]\\d{2,}\\s*[,;/]\\s*[-+]?(?:\\d{1,2}|1[0-7]\\d|180)[.,]\\d{2,}(?![\\d.])")
    val hemisphericCoordinates = Regex("(?i)(?:\\d{1,3}[.,]\\d{2,}\\s*°?\\s*[NS]\\s*[,;/]\\s*\\d{1,3}[.,]\\d{2,}\\s*°?\\s*[EW]|\\d{1,3}°\\s*\\d{1,2}[′']\\s*\\d{1,2}(?:[.,]\\d+)?[″\\\"]?\\s*[NS]\\s*[,;/]\\s*\\d{1,3}°\\s*\\d{1,2}[′']\\s*\\d{1,2}(?:[.,]\\d+)?[″\\\"]?\\s*[EW])")
    val phones = Regex("(?<!\\w)(?:\\+?\\d[\\d ()-]{7,}\\d)(?!\\w)")
    val emails = Regex("(?i)\\b[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}\\b")
    val labelledSecrets = Regex("(?iu)(?<![\\p{L}\\p{N}_])(пароль|password|токен|token|api[ _-]?key|ключ(?:\\s+доступа)?)(?![\\p{L}\\p{N}_])\\s*[:=]?\\s*(?:\\[скрыто\\]|[^\\s,;]+)")
    return value.replace(labelledSecrets) { "${it.groupValues[1]}: [скрыто]" }
        .replace(hemisphericCoordinates, "[координаты скрыты]")
        .replace(decimalCoordinatePair, "[координаты скрыты]")
        .replace(preciseCoordinates, "[координаты скрыты]")
        .replace(emails, "[контакт скрыт]")
        .replace(phones, "[контакт скрыт]").take(limit)
}
