package ru.dikora.app.data.ai

import java.util.Locale

enum class AiIntent {
    FISHING_ADVICE,
    HUNTING_ADVICE,
    TRIP_PLANNING,
    GEAR_HELP,
    JOURNAL_ANALYTICS,
    WEATHER_ANALYSIS,
    SAFETY_ADVICE,
    SEARCH_KNOWLEDGE,
    ACTION_PROPOSAL,
    GENERAL_DIALOGUE
}

data class ExtractedEntities(
    val species: List<String> = emptyList(),
    val gearTypes: List<String> = emptyList(),
    val season: String? = null,
    val wantsAction: Boolean = false,
    val targetLocation: String? = null
)

object AiEntityExtractor {
    private val FISH_SPECIES = listOf("щука", "щук", "судак", "окунь", "окун", "карась", "карп", "сазан", "сом", "лещ", "форель", "хариус", "налим", "язь", "голавль", "жерех")
    private val GAME_SPECIES = listOf("утка", "утк", "гусь", "гус", "лось", "лос", "кабан", "заяц", "зайц", "глухарь", "тетерев", "вальдшнеп", "медведь", "медвед")
    private val GEAR_TERMS = listOf("спиннинг", "катушка", "удочка", "воблер", "блесна", "джиг", "леска", "шнур", "палатка", "спальник", "спальный", "горелка", "лодка", "эхолот", "рюкзак", "вейдерсы")

    fun extract(text: String): ExtractedEntities {
        val lower = text.lowercase(Locale.ROOT).replace('ё', 'е')
        val words = lower.split(Regex("[^\\p{L}\\p{N}]+"))

        val foundSpecies = mutableListOf<String>()
        for (f in FISH_SPECIES) {
            if (words.any { it.startsWith(f) }) foundSpecies += f
        }
        for (g in GAME_SPECIES) {
            if (words.any { it.startsWith(g) }) foundSpecies += g
        }

        val foundGear = mutableListOf<String>()
        for (gear in GEAR_TERMS) {
            val stem = AiRussianStemmer.stem(gear)
            if (words.any { AiRussianStemmer.stem(it) == stem || it.startsWith(gear) }) {
                foundGear += gear
            }
        }

        val season = when {
            words.any { it.startsWith("зим") || it.startsWith("мороз") || it.startsWith("лед") } -> "зима"
            words.any { it.startsWith("лет") || it.startsWith("жар") } -> "лето"
            words.any { it.startsWith("осен") } -> "осень"
            words.any { it.startsWith("весен") || it.startsWith("весн") } -> "весна"
            else -> null
        }

        val wantsAction = words.any {
            it in setOf("собери", "собрать", "чеклист", "список", "комплект", "создай", "подготовь", "добавь", "спланируй")
        }

        return ExtractedEntities(
            species = foundSpecies.distinct(),
            gearTypes = foundGear.distinct(),
            season = season,
            wantsAction = wantsAction
        )
    }
}

object AiIntentRecognizer {
    fun recognize(query: String, history: List<AiMessage>): Pair<AiIntent, Float> {
        val lower = query.lowercase(Locale.ROOT).replace('ё', 'е')
        val words = lower.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotBlank() }
        val stems = words.map { AiRussianStemmer.stem(it) }

        // 1. Safety (highest priority)
        val safetyKeywords = setOf("опасн", "выживан", "медвед", "звер", "укус", "зме", "гадюк", "клещ", "лед", "утонул", "помощ", "sos", "чс", "аптечк", "переохлажд")
        if (stems.any { stem -> safetyKeywords.any { stem.startsWith(it) } }) {
            return AiIntent.SAFETY_ADVICE to 0.95f
        }

        // 2. Weather
        val weatherKeywords = setOf("погод", "давлен", "ветер", "дожд", "гроз", "шторм", "метео", "температур", "прогноз", "мороз", "туман")
        if (stems.any { stem -> weatherKeywords.any { stem.startsWith(it) } }) {
            return AiIntent.WEATHER_ANALYSIS to 0.90f
        }

        // 3. Journal Analytics
        val journalKeywords = setOf("дневник", "выезд", "улов", "статистик", "скольк", "пойман", "трофе", "истори")
        if (stems.any { stem -> journalKeywords.any { stem.startsWith(it) } } && words.any { it in setOf("мой", "моих", "моем", "я", "всего") }) {
            return AiIntent.JOURNAL_ANALYTICS to 0.90f
        }

        // 4. Trip Planning & Checklists
        val tripKeywords = setOf("поездк", "поход", "маршрут", "лагер", "стоян", "план", "ночевк", "автоном", "бивуак")
        if (stems.any { stem -> tripKeywords.any { stem.startsWith(it) } } || (words.contains("чеклист") && !words.contains("рыб"))) {
            return AiIntent.TRIP_PLANNING to 0.88f
        }

        // 5. Gear help & Maintenance
        val gearKeywords = setOf("снаряжен", "экипировк", "катушк", "удилищ", "палатк", "спальник", "горелк", "смазк", "ремкомплект", "чистк", "мембран", "шнур")
        if (stems.any { stem -> gearKeywords.any { stem.startsWith(it) } } && !words.contains("ловить") && !words.contains("рыбалка")) {
            return AiIntent.GEAR_HELP to 0.85f
        }

        // 6. Fishing
        val fishingKeywords = setOf("рыб", "рыбалк", "щук", "судак", "окун", "снаст", "клев", "воблер", "блесн", "джиг", "приманк", "крючок", "спиннинг")
        if (stems.any { stem -> fishingKeywords.any { stem.startsWith(it) } }) {
            return AiIntent.FISHING_ADVICE to 0.92f
        }

        // 7. Hunting
        val huntingKeywords = setOf("охот", "дичь", "утк", "гус", "ружь", "патрон", "дроб", "кабан", "лос", "заяц", "загон", "скрадок")
        if (stems.any { stem -> huntingKeywords.any { stem.startsWith(it) } }) {
            return AiIntent.HUNTING_ADVICE to 0.92f
        }

        // Ellipsis fallback from dialogue history
        val lastUserMessage = history.lastOrNull { it.role == AiMessageRole.USER }?.text?.lowercase(Locale.ROOT)
        if (lastUserMessage != null && words.size <= 4) {
            if (lastUserMessage.contains("рыб") || lastUserMessage.contains("щук") || lastUserMessage.contains("судак")) {
                return AiIntent.FISHING_ADVICE to 0.70f
            }
            if (lastUserMessage.contains("охот") || lastUserMessage.contains("утк")) {
                return AiIntent.HUNTING_ADVICE to 0.70f
            }
            if (lastUserMessage.contains("поход") || lastUserMessage.contains("поездк")) {
                return AiIntent.TRIP_PLANNING to 0.70f
            }
        }

        return AiIntent.GENERAL_DIALOGUE to 0.50f
    }
}

/**
 * Dialogue Context Manager: tracks conversation topics, previous entities, and resolves pronouns.
 */
class DialogueContextManager {
    fun enrichQueryWithContext(query: String, recentMessages: List<AiMessage>): String {
        val lower = query.lowercase(Locale.ROOT).replace('ё', 'е').trim()
        val words = lower.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotBlank() }
        val followUp = words.any { it in setOf("нее", "него", "них", "туда", "этом", "там", "тогда",
            "ее", "его", "их", "ней", "нем", "такой", "такая", "такие") } ||
            (words.size <= 3 && words.firstOrNull() in setOf("а", "и", "еще", "почему", "дальше"))
        if (!followUp) return query

        val current = AiEntityExtractor.extract(query)
        // User messages are the source of dialogue topics; generated assistant text is not evidence.
        val prior = recentMessages.asReversed().asSequence().filter { it.role == AiMessageRole.USER }
            .take(6).filter { it.text.trim() != query.trim() }.map { AiEntityExtractor.extract(it.text) }.toList()
        val topic = prior.firstOrNull { it.species.isNotEmpty() || it.gearTypes.isNotEmpty() }
        val resolved = StringBuilder(query)
        if (current.species.isEmpty() && current.gearTypes.isEmpty()) {
            if (topic != null && topic.species.isNotEmpty()) {
                resolved.append(" [тема: ").append(topic.species.first()).append("]")
            } else if (topic != null && topic.gearTypes.isNotEmpty()) {
                resolved.append(" [снаряжение: ").append(topic.gearTypes.first()).append("]")
            }
        }
        val season = topic?.season
        if (current.season == null && current.species.isEmpty() && season != null) {
            resolved.append(" [сезон: ").append(season).append("]")
        }

        return resolved.toString()
    }
}

/**
 * Formats and composes final structured AI response with source attribution and safety notices.
 */
object ResponseComposer {
    fun compose(
        specialistEvaluation: SpecialistEvaluation,
        searchResults: List<ScoredRecord>,
        activeMode: AiMode
    ): AiAnswer {
        val sources = mutableListOf<AiSource>()
        val topSearchResults = searchResults.take(4)
        for (res in topSearchResults) {
            sources += res.record.citation()
        }

        val sb = StringBuilder()
        sb.append(specialistEvaluation.summary).append("\n\n")

        if (specialistEvaluation.recommendations.isNotEmpty()) {
            sb.append("📋 **Рекомендации:**\n")
            specialistEvaluation.recommendations.forEach {
                sb.append("• ").append(it).append("\n")
            }
            sb.append("\n")
        }

        val allWarnings = specialistEvaluation.warnings.toMutableList()

        val hasUnverified = topSearchResults.any {
            it.record.module == AiModule.KNOWLEDGE &&
                (it.record.fields["status"] != ru.dikora.app.data.knowledge.KnowledgeSourceStatus.VERIFIED.label ||
                    (it.record.verifiedAt ?: 0L) <= 0L)
        }
        if (hasUnverified) {
            allWarnings += "Внимание: среди найденных статей есть материалы без подтверждённой проверки. Не используйте их как нормативные правила."
        }

        if (allWarnings.isNotEmpty()) {
            sb.append("⚠️ **Внимание и безопасность:**\n")
            allWarnings.forEach {
                sb.append("• ").append(it).append("\n")
            }
            sb.append("\n")
        }

        if (specialistEvaluation.epistemicBreakdown.isNotEmpty()) {
            sb.append("🏷️ **Категории источников и достоверность:**\n")
            specialistEvaluation.epistemicBreakdown.forEach { stmt ->
                val ref = stmt.sourceReference?.let { " ($it)" } ?: ""
                sb.append("• ${stmt.category.badge} ${stmt.statement}$ref\n")
            }
            sb.append("\n")
        }

        if (topSearchResults.isNotEmpty()) {
            sb.append("📚 **Связанные материалы и записи:**\n")
            topSearchResults.forEach { res ->
                val record = res.record
                val statusInfo = record.fields["status"]?.let { " [$it]" } ?: ""
                sb.append("• [${record.module.label}] ${record.title}$statusInfo\n")
            }
            sb.append("\n")
        }

        val evidenceSummary = if (topSearchResults.isNotEmpty()) {
            "Найдено записей: ${topSearchResults.size} (${topSearchResults.joinToString { it.record.module.label }})"
        } else {
            "Связанные локальные источники не найдены"
        }

        val nextActions = specialistEvaluation.suggestedPrompts.ifEmpty {
            listOf("Собрать чеклист подготовки", "Оценить влияние погоды", "Техника безопасности")
        }

        return AiAnswer(
            text = sb.toString().trim(),
            sources = sources.distinctBy { it.module to it.id },
            evidenceSummary = evidenceSummary,
            nextActions = nextActions,
            mode = activeMode,
            insufficientData = hasUnverified || specialistEvaluation.confidence < 0.7f,
            insightKey = null,
            actionDraft = specialistEvaluation.actionDraft,
            epistemicBreakdown = specialistEvaluation.epistemicBreakdown
        )
    }
}

/**
 * Central Intelligence 3.0 Dialogue Engine.
 */
class AiDialogueEngine(
    private val searchEngine: MultiDomainSearchEngine = MultiDomainSearchEngine(),
    private val contextManager: DialogueContextManager = DialogueContextManager(),
    private val responseComposer: ResponseComposer = ResponseComposer
) {

    fun processQuery(
        rawQuery: String,
        recentMessages: List<AiMessage>,
        contextRecords: List<AiLocalRecord>,
        isPersonalDataEnabled: Boolean,
        activeMode: AiMode,
        userProfile: AiUserProfile? = null,
        feedbackProfile: AiFeedbackProfile? = null
    ): AiAnswer {
        val enrichedQuery = contextManager.enrichQueryWithContext(rawQuery, recentMessages)
        val (intent, _) = AiIntentRecognizer.recognize(enrichedQuery, recentMessages)
        val entities = AiEntityExtractor.extract(enrichedQuery)

        // 1. Multi-domain search with profile and feedback weighting
        val searchResults = searchEngine.search(
            query = enrichedQuery,
            records = contextRecords,
            seasonConstraint = entities.season,
            userProfile = userProfile,
            feedbackProfile = feedbackProfile
        )

        // 2. Delegate to Domain Specialist based on intent
        var specialistEvaluation = when (intent) {
            AiIntent.FISHING_ADVICE -> AiDomainSpecialists.evaluateFishing(enrichedQuery, contextRecords, isPersonalDataEnabled)
            AiIntent.HUNTING_ADVICE -> AiDomainSpecialists.evaluateHunting(enrichedQuery, contextRecords)
            AiIntent.TRIP_PLANNING -> AiDomainSpecialists.evaluateTripPlanning(enrichedQuery, contextRecords)
            AiIntent.GEAR_HELP -> AiDomainSpecialists.evaluateGear(enrichedQuery, contextRecords)
            AiIntent.JOURNAL_ANALYTICS -> AiDomainSpecialists.evaluateJournalAnalytics(enrichedQuery, contextRecords, isPersonalDataEnabled)
            AiIntent.WEATHER_ANALYSIS -> AiDomainSpecialists.evaluateWeather(enrichedQuery, contextRecords)
            AiIntent.SAFETY_ADVICE -> AiDomainSpecialists.evaluateSafety(enrichedQuery)
            else -> {
                if (entities.species.isNotEmpty()) {
                    AiDomainSpecialists.evaluateFishing(enrichedQuery, contextRecords, isPersonalDataEnabled)
                } else if (entities.gearTypes.isNotEmpty()) {
                    AiDomainSpecialists.evaluateGear(enrichedQuery, contextRecords)
                } else {
                    SpecialistEvaluation(
                        domain = AiExpertDomain.FISHING,
                        summary = "Локальный интеллектуальный ассистент Dikora 3.0 готов к консультации.",
                        recommendations = listOf(
                            "Спросите о тактике ловли (щука, судак, окунь), подготовке к охоте, погоде или выживании в лесу.",
                            "Вы можете запросить формирование плана поездки, чеклиста или комплекта снаряжения для быстрого сохранения."
                        ),
                        suggestedPrompts = listOf("Как подготовиться к рыбалке на щуку?", "Чеклист лагеря на 2 дня", "Что делать при падении давления?"),
                        epistemicBreakdown = listOf(
                            EpistemicStatement(EpistemicCategory.VERIFIED_KNOWLEDGE, "Все данные обрабатываются исключительно локально на устройстве.", "Dikora Core")
                        )
                    )
                }
            }
        }

        // Cross-domain enrichment: if query asks for trip/planning along with species/gear
        val isTripWithSpecies = (entities.species.isNotEmpty() || entities.gearTypes.isNotEmpty()) &&
            (enrichedQuery.contains("поездк") || enrichedQuery.contains("план") || enrichedQuery.contains("спланируй"))
        if (isTripWithSpecies && specialistEvaluation.actionDraft == null) {
            val primarySpecies = entities.species.firstOrNull() ?: "рыбалку"
            val tripPlan = AiActionDraft.TripPlanDraft(
                title = "Выезд: ловля $primarySpecies",
                tripType = if (intent == AiIntent.HUNTING_ADVICE) "HUNTING" else "FISHING",
                durationMinutes = 1440,
                goals = "Выезд на целевой водоем/угодья за $primarySpecies",
                notes = "Сформировано на основе диалога",
                checklistItems = listOf("Проверить снасти на $primarySpecies", "Собрать экипировку по сезону", "Зарядить навигатор", "Уведомить доверенное лицо")
            )
            specialistEvaluation = specialistEvaluation.copy(actionDraft = tripPlan)
        }

        // 3. Compose response using ResponseComposer
        return responseComposer.compose(specialistEvaluation, searchResults, activeMode)
    }
}
