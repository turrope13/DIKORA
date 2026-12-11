package ru.dikora.app.data.ai

import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Job

/** AI Core: coordinates permission-aware context reads, deterministic local analysis and history writes. */
class AiRepository(
    private val storage: AiStorage,
    private val gateway: AiContextGateway,
    private val engine: AiLocalEngine = AiLocalEngine(),
    private val actionEngine: AiActionEngine = gateway.createActionEngine(),
    val internetSearchEngine: InternetSearchEngine = InternetSearchEngine(),
    val cloudProvider: CloudAiProvider = CloudAiProvider(),
    val localLlmProvider: LocalLlmProvider? = null
) {
    fun load(): AiLoadResult = storage.load()

    fun updatePreferences(transform: (AiPreferences) -> AiPreferences): AiWriteResult = storage.update { snapshot ->
        val next = transform(snapshot.preferences)
        require(next.maxConversations in 5..AiStorage.MAX_CONVERSATIONS) { "Лимит истории должен быть от 5 до ${AiStorage.MAX_CONVERSATIONS} диалогов." }
        require(snapshot.conversations.size <= next.maxConversations) { "Сначала удали диалоги вручную или установи лимит выше; история не очищается автоматически." }
        snapshot.copy(preferences = next)
    }

    fun updateProviderMode(mode: AiProviderMode): AiWriteResult = storage.update { snapshot ->
        snapshot.copy(preferences = snapshot.preferences.copy(providerMode = mode))
    }

    fun updateCloudSettings(apiKey: String, consentGranted: Boolean): AiWriteResult = storage.update { snapshot ->
        snapshot.copy(preferences = snapshot.preferences.copy(userCloudApiKey = apiKey.trim(), isCloudConsentGranted = consentGranted))
    }

    fun updateModelSettings(modelId: String, wifiOnly: Boolean): AiWriteResult = storage.update { snapshot ->
        snapshot.copy(preferences = snapshot.preferences.copy(selectedModelId = modelId, downloadOverWifiOnly = wifiOnly))
    }

    suspend fun searchInternetGear(query: String, isOnline: Boolean = true): PriceComparisonReport {
        val snapshot = (storage.load() as? AiLoadResult.Success)?.snapshot ?: AiSnapshot()
        val context = gateway.read(snapshot.preferences, AiLaunchContext(), requested = AiModule.GEAR)
        return internetSearchEngine.searchProducts(query, isOnline, context.records)
    }

    fun createConversation(context: AiLaunchContext = AiLaunchContext()): AiWriteResult = storage.update { snapshot ->
        val now = System.currentTimeMillis()
        val fresh = AiConversation(context = context, title = context.title?.take(100)?.ifBlank { null } ?: "Новый диалог", createdAt = now, updatedAt = now)
        require(snapshot.conversations.size < snapshot.preferences.maxConversations) { "Достигнут лимит диалогов. Удали ненужный диалог вручную перед созданием нового." }
        snapshot.copy(conversations = listOf(fresh) + snapshot.conversations)
    }

    fun deleteConversation(id: String): AiWriteResult = storage.update { snapshot ->
        require(snapshot.conversations.count { it.id == id } == 1) { "Диалог не найден или его ID неоднозначен." }
        snapshot.copy(conversations = snapshot.conversations.filterNot { it.id == id })
    }

    fun clearConversationContext(id: String): AiWriteResult = storage.update { snapshot ->
        val conversation = snapshot.conversations.singleOrNull { it.id == id } ?: error("Диалог не найден.")
        val now = System.currentTimeMillis()
        val lastVersion = maxOf(conversation.updatedAt, conversation.contextResetAt ?: 0L,
            conversation.messages.maxOfOrNull { it.createdAt } ?: 0L)
        require(lastVersion < Long.MAX_VALUE) { "Временная версия диалога исчерпана." }
        val resetAt = maxOf(now, lastVersion + 1L)
        val changed = conversation.copy(context = AiLaunchContext(), contextResetAt = resetAt, updatedAt = resetAt)
        snapshot.copy(conversations = snapshot.conversations.map { if (it.id == id) changed else it })
    }

    fun clearHistory(): AiWriteResult = storage.clearHistory()

    fun hideInsight(key: String, hidden: Boolean): AiWriteResult = storage.update { snapshot ->
        require(key.length in 1..80) { "ID вывода AI некорректен." }
        val changed = if (hidden) snapshot.preferences.hiddenInsightKeys + key else snapshot.preferences.hiddenInsightKeys - key
        snapshot.copy(preferences = snapshot.preferences.copy(hiddenInsightKeys = changed))
    }

    fun updateUserProfile(transform: (AiUserProfile) -> AiUserProfile): AiWriteResult = storage.update { snapshot ->
        val updatedProfile = transform(snapshot.preferences.userProfile)
        snapshot.copy(preferences = snapshot.preferences.copy(userProfile = updatedProfile))
    }

    fun resetUserProfile(): AiWriteResult = storage.update { snapshot ->
        snapshot.copy(preferences = snapshot.preferences.copy(userProfile = AiUserProfile()))
    }

    fun rateAnswer(conversationId: String, messageId: String, rating: AiAnswerRating, topic: String? = null): AiWriteResult = storage.update { snapshot ->
        val conversation = snapshot.conversations.singleOrNull { it.id == conversationId } ?: error("Диалог не найден.")
        require(conversation.messages.count { it.id == messageId && it.role == AiMessageRole.ASSISTANT } == 1) { "Ответ AI не найден." }
        val changed = conversation.copy(messages = conversation.messages.map { if (it.id == messageId) it.copy(rating = rating) else it }, updatedAt = System.currentTimeMillis())
        val updatedFeedback = if (topic != null) {
            snapshot.preferences.feedbackProfile.withRating(topic, rating)
        } else {
            snapshot.preferences.feedbackProfile
        }
        snapshot.copy(
            preferences = snapshot.preferences.copy(feedbackProfile = updatedFeedback),
            conversations = snapshot.conversations.map { if (it.id == conversationId) changed else it }
        )
    }

    suspend fun applyActionDraft(conversationId: String, messageId: String): Result<String> {
        val before = (storage.load() as? AiLoadResult.Success)?.snapshot
            ?: return Result.failure(IllegalStateException("Не удалось прочитать историю AI."))
        val conversation = before.conversations.singleOrNull { it.id == conversationId }
            ?: return Result.failure(IllegalStateException("Диалог не найден."))
        val message = conversation.messages.singleOrNull { it.id == messageId }
            ?: return Result.failure(IllegalStateException("Сообщение не найдено."))
        val draft = message.actionDraft
            ?: return Result.failure(IllegalStateException("В сообщении нет черновика действия."))

        if (draft.status == ActionDraftStatus.APPLIED) {
            return Result.failure(IllegalStateException("Это действие уже было применено."))
        }
        if (draft.status == ActionDraftStatus.DISMISSED) {
            return Result.failure(IllegalStateException("Отклонённое действие нельзя применить."))
        }

        val result = actionEngine.applyDraft(draft)
        if (result.isSuccess) {
            val updatedDraft = when (draft) {
                is AiActionDraft.GearKit -> draft.copy(status = ActionDraftStatus.APPLIED)
                is AiActionDraft.Checklist -> draft.copy(status = ActionDraftStatus.APPLIED)
                is AiActionDraft.MapPlaceDraft -> draft.copy(status = ActionDraftStatus.APPLIED)
                is AiActionDraft.JournalDraft -> draft.copy(status = ActionDraftStatus.APPLIED)
                is AiActionDraft.TripPlanDraft -> draft.copy(status = ActionDraftStatus.APPLIED)
            }
            storage.update { latest ->
                val current = latest.conversations.singleOrNull { it.id == conversationId } ?: return@update latest
                val updatedMessages = current.messages.map {
                    if (it.id == messageId) it.copy(actionDraft = updatedDraft) else it
                }
                val updatedFp = latest.preferences.feedbackProfile.withAction(draft.type, applied = true)
                latest.copy(
                    preferences = latest.preferences.copy(feedbackProfile = updatedFp),
                    conversations = latest.conversations.map {
                        if (it.id == conversationId) current.copy(messages = updatedMessages) else it
                    }
                )
            }
        }
        return result
    }

    suspend fun dismissActionDraft(conversationId: String, messageId: String): Result<Unit> {
        val before = (storage.load() as? AiLoadResult.Success)?.snapshot
            ?: return Result.failure(IllegalStateException("Не удалось прочитать историю AI."))
        val conversation = before.conversations.singleOrNull { it.id == conversationId }
            ?: return Result.failure(IllegalStateException("Диалог не найден."))
        val message = conversation.messages.singleOrNull { it.id == messageId }
            ?: return Result.failure(IllegalStateException("Сообщение не найдено."))
        val draft = message.actionDraft
            ?: return Result.failure(IllegalStateException("В сообщении нет черновика действия."))

        if (draft.status == ActionDraftStatus.APPLIED) {
            return Result.failure(IllegalStateException("Уже применённое действие нельзя отклонить."))
        }

        storage.update { latest ->
            val current = latest.conversations.singleOrNull { it.id == conversationId } ?: return@update latest
            val updatedMessages = current.messages.map { msg ->
                val d = msg.actionDraft
                if (msg.id == messageId && d != null) {
                    val dismissedDraft = when (d) {
                        is AiActionDraft.GearKit -> d.copy(status = ActionDraftStatus.DISMISSED)
                        is AiActionDraft.Checklist -> d.copy(status = ActionDraftStatus.DISMISSED)
                        is AiActionDraft.MapPlaceDraft -> d.copy(status = ActionDraftStatus.DISMISSED)
                        is AiActionDraft.JournalDraft -> d.copy(status = ActionDraftStatus.DISMISSED)
                        is AiActionDraft.TripPlanDraft -> d.copy(status = ActionDraftStatus.DISMISSED)
                    }
                    msg.copy(actionDraft = dismissedDraft)
                } else msg
            }
            val updatedFp = latest.preferences.feedbackProfile.withAction(draft.type, applied = false)
            latest.copy(
                preferences = latest.preferences.copy(feedbackProfile = updatedFp),
                conversations = latest.conversations.map {
                    if (it.id == conversationId) current.copy(messages = updatedMessages) else it
                }
            )
        }
        return Result.success(Unit)
    }

    suspend fun ask(conversationId: String, prompt: String, mode: AiMode): AiWriteResult {
        val question = sanitizeAiText(prompt).trim()
        require(question.isNotBlank()) { "Напиши вопрос." }
        val before = (storage.load() as? AiLoadResult.Success)?.snapshot ?: return AiWriteResult.Failure((storage.load() as? AiLoadResult.Failure)?.message ?: "Не удалось прочитать историю AI.")
        val conversation = before.conversations.singleOrNull { it.id == conversationId }
            ?: return AiWriteResult.Failure("Диалог AI больше не найден. Создай новый диалог.")
        if (conversation.messages.size + 2 > AiStorage.MAX_MESSAGES_PER_CONVERSATION) return AiWriteResult.Failure("Диалог достиг лимита ${AiStorage.MAX_MESSAGES_PER_CONVERSATION} сообщений. Создай новый диалог; история не удалена.")
        val preferences = before.preferences.copy(mode = mode)
        if (preferences.providerMode == AiProviderMode.DISABLED) return AiWriteResult.Failure("Интеллектуальный ассистент отключён в настройках.")
        val requested = engine.requestedModule(question, mode, conversation.context)
        val context = try { gateway.read(preferences, conversation.context, requested, analyzeAll = mode == AiMode.DATA, relatedModules = relatedModulesFor(requested ?: conversation.context.module)) }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (error: Exception) { AiContextRead(emptyList(), listOf(error.message ?: "Не удалось прочитать разрешённые источники."), emptySet()) }
        val previous = conversation.messages.filter { it.role == AiMessageRole.USER && it.createdAt >= (conversation.contextResetAt ?: 0L) }.takeLast(5).map { it.text }
        val chatTurns = conversation.messages
            .filter { it.createdAt >= (conversation.contextResetAt ?: 0L) }
            .takeLast(6)
            .map { QwenChatTurn(role = if (it.role == AiMessageRole.USER) "user" else "assistant", text = it.text) }

        // 1. Internet Product & Gear Search detection
        val isGearPriceSearch = listOf("найди", "купить", "цена", "цены", "дешевле", "эхолот", "катушк", "палатк", "комплект").any { question.contains(it, true) } &&
            (question.contains("руб", true) || question.contains("купить", true) || question.contains("дешев", true) || question.contains("эхолот", true) || question.contains("катушк", true))
        val productReport = if (isGearPriceSearch) {
            internetSearchEngine.searchProducts(question, isOnline = true, context.records)
        } else null

        val productTextPrefix = if (productReport != null && productReport.items.isNotEmpty()) {
            buildString {
                append("🛒 **Результаты поиска снаряжения в интернет-магазинах:**\n")
                append(productReport.comparisonSummary).append("\n\n")
                productReport.items.forEach { item ->
                    append("• **${item.title}** — ${item.formattedPrice()}\n")
                    append("  Магазин: ${item.storeName}\n")
                    if (item.specifications.isNotEmpty()) {
                        append("  Характеристики: ${item.specifications.entries.joinToString { "${it.key}: ${it.value}" }}\n")
                    }
                }
                if (productReport.existingGearMatches.isNotEmpty()) {
                    append("\n🎒 **Совпадения с вашим каталогом DALVETER GEAR:**\n")
                    productReport.existingGearMatches.forEach { append("• $it\n") }
                }
                append("\nℹ️ ").append(productReport.disclaimers.joinToString(" ")).append("\n\n---\n\n")
            }
        } else ""

        // 2. Provider resolution: Local Neural (Qwen) -> Cloud (BYOK) -> Local Core 3.0 Fallback
        var answer = if (localLlmProvider != null) {
            val fallbackController = AiFallbackController(localLlmProvider, cloudProvider, engine)
            val (resolvedAnswer, providerType) = fallbackController.resolveAnswer(
                question = question,
                selectedMode = mode,
                launch = conversation.context,
                context = context,
                previousTurns = previous,
                preferences = preferences,
                userApiKey = preferences.userCloudApiKey,
                conversationTurns = chatTurns
            )
            resolvedAnswer.copy(providerAttribution = providerType, productReport = productReport)
        } else if (preferences.providerMode == AiProviderMode.ONLY_CLOUD ||
            (preferences.providerMode == AiProviderMode.AUTO && preferences.userCloudApiKey.isNotBlank() && preferences.isCloudConsentGranted)) {
            val cloudKnowledgeContext = context.records
                .filter { it.module == AiModule.KNOWLEDGE }
                .take(4)
                .joinToString("\n") { "${it.title}: ${it.body.take(200)}" }
            val cloudRes = cloudProvider.answerWithKey(
                prompt = question,
                context = cloudKnowledgeContext,
                userApiKey = preferences.userCloudApiKey,
                isConsentGranted = preferences.isCloudConsentGranted
            )
            if (cloudRes.isSuccess) {
                AiAnswer(
                    text = cloudRes.getOrThrow(),
                    sources = emptyList(),
                    evidenceSummary = "Ответ облачной модели (OpenRouter BYOK). Локальные записи не передавались; факты не проверены.",
                    nextActions = listOf("Сохранить в заметки", "Собрать план"),
                    mode = mode,
                    providerAttribution = AiProviderType.CLOUD_LLM,
                    productReport = productReport
                )
            } else {
                val fallbackCore = engine.answer(
                    question = question,
                    selectedMode = mode,
                    launch = conversation.context,
                    context = context,
                    previousUserTurns = previous,
                    userProfile = preferences.userProfile,
                    feedbackProfile = preferences.feedbackProfile
                )
                fallbackCore.copy(
                    evidenceSummary = "Облачный сервис недоступен (${cloudRes.exceptionOrNull()?.message ?: "ошибка сети"}). Автоматический возврат к локальному эксперту Core 3.0.",
                    providerAttribution = AiProviderType.DETERMINISTIC_CORE,
                    productReport = productReport
                )
            }
        } else {
            val localCore = engine.answer(
                question = question,
                selectedMode = mode,
                launch = conversation.context,
                context = context,
                previousUserTurns = previous,
                userProfile = preferences.userProfile,
                feedbackProfile = preferences.feedbackProfile
            )
            localCore.copy(
                providerAttribution = AiProviderType.DETERMINISTIC_CORE,
                productReport = productReport
            )
        }

        val fullAnswerText = productTextPrefix + answer.text
        val now = maxOf(System.currentTimeMillis(), conversation.contextResetAt ?: 0L)
        val user = AiMessage(role = AiMessageRole.USER, text = question, createdAt = now)
        val answerTextWithLimit = fullAnswerText + if (answer.insufficientData) "\n\nОграничение: данных мало или результат неполный; не делай уверенный вывод." else ""
        val response = AiMessage(
            role = AiMessageRole.ASSISTANT,
            text = sanitizeAiText(answerTextWithLimit, AiStorage.MAX_MESSAGE_LENGTH),
            createdAt = now + 1,
            sources = answer.sources.take(AiStorage.MAX_SOURCES),
            evidenceSummary = sanitizeAiText(answer.evidenceSummary, 500),
            actionDraft = answer.actionDraft
        )
        val requestJob = currentCoroutineContext()[Job]
        requestJob?.ensureActive()
        return storage.update { latest ->
            requestJob?.ensureActive()
            val current = latest.conversations.singleOrNull { it.id == conversationId } ?: error("Диалог удалён до сохранения ответа.")
            requireAiRequestUnchanged(before, conversation, latest, current)
            val title = if (current.messages.isEmpty()) question.take(72).ifBlank { "Диалог AI" } else current.title
            val updated = current.copy(title = title, updatedAt = maxOf(now + 1, current.updatedAt + 1L), context = current.context, messages = current.messages + user + response)
            latest.copy(preferences = latest.preferences.copy(mode = mode), conversations = (latest.conversations.map { if (it.id == conversationId) updated else it }).sortedByDescending { it.updatedAt })
        }
    }

    suspend fun askStream(
        conversationId: String,
        prompt: String,
        mode: AiMode,
        onToken: suspend (String) -> Unit
    ): AiWriteResult {
        val question = sanitizeAiText(prompt).trim()
        require(question.isNotBlank()) { "Напиши вопрос." }
        val before = (storage.load() as? AiLoadResult.Success)?.snapshot
            ?: return AiWriteResult.Failure((storage.load() as? AiLoadResult.Failure)?.message ?: "Не удалось прочитать историю AI.")
        val conversation = before.conversations.singleOrNull { it.id == conversationId }
            ?: return AiWriteResult.Failure("Диалог AI больше не найден. Создай новый диалог.")
        if (conversation.messages.size + 2 > AiStorage.MAX_MESSAGES_PER_CONVERSATION) {
            return AiWriteResult.Failure("Диалог достиг лимита ${AiStorage.MAX_MESSAGES_PER_CONVERSATION} сообщений. Создай новый диалог; история не удалена.")
        }
        val preferences = before.preferences.copy(mode = mode)
        if (preferences.providerMode == AiProviderMode.DISABLED) return AiWriteResult.Failure("Интеллектуальный ассистент отключён в настройках.")
        val isLocalLlmReady = localLlmProvider != null &&
            (preferences.providerMode == AiProviderMode.AUTO || preferences.providerMode == AiProviderMode.ONLY_LOCAL) &&
            localLlmProvider.isReady()
        // The non-streaming path already loads and validates the context in ask().
        // Avoid building the full catalog twice when no native model is ready.
        if (!isLocalLlmReady) {
            val askResult = ask(conversationId, prompt, mode)
            if (askResult is AiWriteResult.Saved) {
                val lastAssistantMsg = askResult.snapshot.conversations.singleOrNull { it.id == conversationId }?.messages?.lastOrNull()
                lastAssistantMsg?.text?.let { onToken(it) }
            }
            return askResult
        }
        val requested = engine.requestedModule(question, mode, conversation.context)
        val context = try {
            gateway.read(
                preferences,
                conversation.context,
                requested,
                analyzeAll = mode == AiMode.DATA,
                relatedModules = relatedModulesFor(requested ?: conversation.context.module)
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            AiContextRead(emptyList(), listOf(error.message ?: "Не удалось прочитать разрешённые источники."), emptySet())
        }

        val chatTurns = conversation.messages
            .filter { it.createdAt >= (conversation.contextResetAt ?: 0L) }
            .takeLast(6)
            .map { QwenChatTurn(role = if (it.role == AiMessageRole.USER) "user" else "assistant", text = it.text) }

        run {
            val streamBuilder = StringBuilder()
            // Direct structured delivery: every callback completes before native inference advances.
            // No detached collector, replay truncation, or shared mutable buffer across threads.
            val responseStream = AiResponseStream { token ->
                val accepted = token.take((AiStorage.MAX_MESSAGE_LENGTH - streamBuilder.length).coerceAtLeast(0))
                if (accepted.isNotEmpty()) {
                    streamBuilder.append(accepted)
                    onToken(accepted)
                }
            }
            val inference = localLlmProvider!!.answerStream(
                prompt = question,
                context = context.records.take(5).joinToString("; ") { it.title + ": " + it.body.take(160) },
                responseStream = responseStream,
                conversationTurns = chatTurns
            )
            currentCoroutineContext().ensureActive()
            if (inference.isFailure) {
                return AiWriteResult.Failure("Локальная генерация не завершена. Ответ не сохранён. ${inference.exceptionOrNull()?.message.orEmpty()}")
            }
            val answerText = streamBuilder.toString().trim()
            if (answerText.isNotBlank()) {
                val now = maxOf(System.currentTimeMillis(), conversation.contextResetAt ?: 0L)
                val user = AiMessage(role = AiMessageRole.USER, text = question, createdAt = now)
                val response = AiMessage(
                    role = AiMessageRole.ASSISTANT,
                    text = sanitizeAiText(answerText, AiStorage.MAX_MESSAGE_LENGTH),
                    createdAt = now + 1,
                    sources = context.records.take(AiStorage.MAX_SOURCES).map(AiLocalRecord::citation),
                    evidenceSummary = "Ответ сгенерирован локальной нейросетью Qwen2.5 на устройстве (Streaming)."
                )
                val requestJob = currentCoroutineContext()[Job]
                requestJob?.ensureActive()
                return storage.update { latest ->
                    requestJob?.ensureActive()
                    val current = latest.conversations.singleOrNull { it.id == conversationId } ?: error("Диалог удалён.")
                    requireAiRequestUnchanged(before, conversation, latest, current)
                    val title = if (current.messages.isEmpty()) question.take(72).ifBlank { "Диалог AI" } else current.title
                    val updated = current.copy(
                        title = title,
                        updatedAt = maxOf(now + 1, current.updatedAt + 1L),
                        context = current.context,
                        messages = current.messages + user + response
                    )
                    latest.copy(
                        preferences = latest.preferences.copy(mode = mode),
                        conversations = (latest.conversations.map { if (it.id == conversationId) updated else it }).sortedByDescending { it.updatedAt }
                    )
                }
            }
            return AiWriteResult.Failure("Нейросеть вернула пустой ответ. История не изменена.")
        }

    }

    suspend fun runCrossAnalytics(): CrossAnalyticsReport {
        val snapshot = (storage.load() as? AiLoadResult.Success)?.snapshot ?: AiSnapshot()
        val context = gateway.read(snapshot.preferences, AiLaunchContext(), requested = null, analyzeAll = true)
        val analytics = CrossDomainAnalyticsEngine()
        return analytics.generateReport(context.records, snapshot.preferences.userProfile)
    }

    suspend fun loadInsights(): Pair<List<AiAnswer>, List<String>> {
        val snapshot = (storage.load() as? AiLoadResult.Success)?.snapshot ?: return emptyList<AiAnswer>() to listOf("Не удалось прочитать настройки AI.")
        val context = gateway.read(snapshot.preferences, AiLaunchContext(), requested = null, analyzeAll = true)
        return engine.insights(context).filterNot { answer -> answer.insightKey?.let { it in snapshot.preferences.hiddenInsightKeys } == true } to context.warnings
    }

    private fun relatedModulesFor(module: AiModule?): Set<AiModule> = when (module) {
        AiModule.MAP -> setOf(AiModule.JOURNAL)
        AiModule.JOURNAL -> setOf(AiModule.MAP, AiModule.GEAR, AiModule.WEATHER)
        AiModule.GEAR -> setOf(AiModule.PLANNER, AiModule.JOURNAL)
        AiModule.PLANNER -> setOf(AiModule.GEAR, AiModule.MAP, AiModule.JOURNAL, AiModule.WEATHER)
        AiModule.WEATHER -> setOf(AiModule.MAP, AiModule.JOURNAL)
        else -> emptySet()
    }

    companion object {
        const val MAX_USER_MESSAGE_LENGTH = AiStorage.MAX_MESSAGE_LENGTH
        fun newId(): String = UUID.randomUUID().toString()
    }
}


/** Reject results produced from a previous conversation or privacy/provider configuration. */
internal fun requireAiRequestUnchanged(
    before: AiSnapshot,
    original: AiConversation,
    latest: AiSnapshot,
    current: AiConversation
) {
    require(current.messages == original.messages &&
        current.context == original.context &&
        current.contextResetAt == original.contextResetAt) {
        "Диалог или его контекст изменился во время генерации. Ответ не сохранён."
    }
    // A changed global selected display mode alone is harmless; permissions, provider, key and
    // user profile changes must invalidate an answer generated under the former configuration.
    require(latest.preferences.copy(mode = before.preferences.mode) == before.preferences) {
        "Настройки AI изменились во время генерации. Ответ не сохранён."
    }
}
