package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.mapSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import ru.dikora.app.data.ai.ActionDraftStatus
import ru.dikora.app.data.ai.AiActionDraft
import ru.dikora.app.data.ai.AiAnswerRating
import ru.dikora.app.data.ai.AiConversation
import ru.dikora.app.data.ai.AiLaunchContext
import ru.dikora.app.data.ai.AiLoadResult
import ru.dikora.app.data.ai.AiMessage
import ru.dikora.app.data.ai.AiMessageRole
import ru.dikora.app.data.ai.AiMode
import ru.dikora.app.data.ai.AiModule
import ru.dikora.app.data.ai.AiRepository
import ru.dikora.app.data.ai.AiSource
import ru.dikora.app.data.ai.AiWriteResult
import ru.dikora.app.ui.theme.DikoraModuleHeader
import ru.dikora.app.ui.theme.DikoraTokens

private val AiDraftsSaver = mapSaver<Map<String, String>>(
    save = { it },
    restore = { saved -> saved.mapValues { (_, text) -> text as String } }
)

@Composable
fun AiAssistantScreen(
    repository: AiRepository,
    launchContext: AiLaunchContext,
    initialQuestion: String? = null,
    onInitialQuestionConsumed: () -> Unit = {},
    onBack: () -> Unit,
    onOpenSource: (AiSource) -> Unit
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val conversationListState = rememberLazyListState()
    var snapshot by remember { mutableStateOf<ru.dikora.app.data.ai.AiSnapshot?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var selectedConversationId by rememberSaveable(launchContext) { mutableStateOf<String?>(null) }
    var conversationSelectionInitialized by rememberSaveable(launchContext) { mutableStateOf(false) }
    var drafts by key("assistantConversationDrafts") {
        rememberSaveable(launchContext, stateSaver = AiDraftsSaver) {
            mutableStateOf(emptyMap<String, String>())
        }
    }
    var selectedMode by remember { mutableStateOf(AiMode.LOCAL) }
    var processing by remember { mutableStateOf(false) }
    var activeJob by remember { mutableStateOf<Job?>(null) }
    var streamingOutput by remember { mutableStateOf<String?>(null) }
    var showAiSettings by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<AiConversation?>(null) }
    var showClearHistory by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var showInsights by remember { mutableStateOf(false) }
    var insights by remember { mutableStateOf<List<ru.dikora.app.data.ai.AiAnswer>>(emptyList()) }
    var insightWarnings by remember { mutableStateOf<List<String>>(emptyList()) }
    var insightLoading by remember { mutableStateOf(false) }
    var insightUpdatedAt by remember { mutableStateOf<Long?>(null) }
    var mutationLoading by remember { mutableStateOf(false) }
    var actionNotice by remember { mutableStateOf<String?>(null) }

    val question = drafts[selectedConversationId.orEmpty()].orEmpty()
    fun updateDraft(conversationId: String?, text: String) {
        val key = conversationId.orEmpty()
        drafts = if (text.isEmpty()) drafts - key else drafts + (key to text)
    }
    fun selectCreatedConversation(createdId: String) {
        if (selectedConversationId == null) {
            updateDraft(createdId, drafts[""].orEmpty())
            updateDraft(null, "")
        }
        selectedConversationId = createdId
    }

    fun reloadSnapshot() {
        scope.launch {
            when (val res = withContext(Dispatchers.IO) { repository.load() }) {
                is AiLoadResult.Success -> snapshot = res.snapshot
                is AiLoadResult.Failure -> error = res.message
            }
        }
    }

    LaunchedEffect(launchContext, initialQuestion) {
        if (initialQuestion != null) {
            selectedConversationId = null
            conversationSelectionInitialized = true
            updateDraft(null, initialQuestion.take(AiRepository.MAX_USER_MESSAGE_LENGTH))
            showHistory = false
            onInitialQuestionConsumed()
        }
    }
    LaunchedEffect(repository, launchContext) {
        when (val result = withContext(Dispatchers.IO) { repository.load() }) {
            is AiLoadResult.Success -> {
                snapshot = result.snapshot
                selectedMode = result.snapshot.preferences.mode
                if (!conversationSelectionInitialized) {
                    if (launchContext.module == null && launchContext.recordId == null) {
                        selectedConversationId = result.snapshot.conversations.firstOrNull()?.id
                    }
                    conversationSelectionInitialized = true
                } else if (result.snapshot.conversations.none { it.id == selectedConversationId }) {
                    selectedConversationId = null
                }
                val insightResult = withContext(Dispatchers.IO) { repository.loadInsights() }
                insights = insightResult.first
                insightWarnings = insightResult.second
                insightUpdatedAt = System.currentTimeMillis()
            }
            is AiLoadResult.Failure -> error = result.message
        }
    }

    val current = snapshot
    LaunchedEffect(current?.conversations) {
        if (current != null) {
            val savedIds = current.conversations.mapTo(mutableSetOf()) { it.id }
            drafts = drafts.filterKeys { it.isEmpty() || it in savedIds }
        }
    }
    val conversation = current?.conversations?.singleOrNull { it.id == selectedConversationId }
    val messageCount = conversation?.messages?.size ?: 0
    LaunchedEffect(conversation?.id, messageCount, processing) {
        if (processing || messageCount > 0) {
            // The footer follows all messages and, while generating, the progress card.
            conversationListState.scrollToItem(messageCount + if (processing) 1 else 0)
        }
    }
    fun runWrite(action: () -> AiWriteResult, onDone: (() -> Unit)? = null) {
        if (mutationLoading) return
        mutationLoading = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { action() }
            when (result) {
                is AiWriteResult.Saved -> { snapshot = result.snapshot; error = null; onDone?.invoke() }
                is AiWriteResult.Failure -> error = result.message
            }
            mutationLoading = false
        }
    }
    fun newConversation(context: AiLaunchContext = launchContext) {
        runWrite({ repository.createConversation(context) }) {
            snapshot?.conversations?.firstOrNull()?.id?.let(::selectCreatedConversation)
            showHistory = false
        }
    }
    fun send(text: String = question, fromComposer: Boolean = false) {
        val value = text.trim()
        if (processing || mutationLoading || value.isBlank()) return
        val submittedDraft = question.takeIf { fromComposer }
        val mode = selectedMode
        var targetConversationId = selectedConversationId
        error = null
        processing = true
        streamingOutput = ""
        activeJob = scope.launch {
            val responseJob = coroutineContext[Job]
            try {
                if (targetConversationId == null) {
                    when (val created = withContext(Dispatchers.IO) { repository.createConversation(launchContext) }) {
                        is AiWriteResult.Failure -> { error = created.message; return@launch }
                        is AiWriteResult.Saved -> {
                            snapshot = created.snapshot
                            val createdId = created.snapshot.conversations.firstOrNull()?.id ?: return@launch
                            targetConversationId = createdId
                            selectCreatedConversation(createdId)
                        }
                    }
                }
                val id = targetConversationId ?: return@launch
                when (val result = withContext(Dispatchers.IO) {
                    repository.askStream(id, value, mode) { token ->
                        withContext(Dispatchers.Main) {
                            if (activeJob === responseJob && processing) {
                                streamingOutput = streamingOutput.orEmpty() + token
                            }
                        }
                    }
                }) {
                    is AiWriteResult.Saved -> {
                        snapshot = result.snapshot
                        if (submittedDraft != null && drafts[id] == submittedDraft) updateDraft(id, "")
                    }
                    is AiWriteResult.Failure -> error = result.message
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                error = exception.message ?: "Локальный анализ не выполнен."
            } finally {
                streamingOutput = null
                processing = false
                activeJob = null
            }
        }
    }
    fun loadInsights() {
        if (insightLoading) return
        insightLoading = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { repository.loadInsights() }
            insights = result.first
            insightWarnings = result.second
            insightUpdatedAt = System.currentTimeMillis()
            insightLoading = false
        }
    }

    Scaffold { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            DikoraModuleHeader("ИИ-помощник", "Ответы, источники и история диалогов", Icons.Rounded.AutoAwesome, onBack)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutterCompact), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = { newConversation() }, enabled = !mutationLoading && !processing) { Text("Новый диалог") }
                TextButton(onClick = { showHistory = true }, enabled = !processing && !mutationLoading) { Text("История (${current?.conversations?.size ?: 0})") }
                Box {
                    var menuExpanded by remember { mutableStateOf(false) }
                    TextButton(onClick = { menuExpanded = true }) { Text("Ещё") }
                    androidx.compose.material3.DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        androidx.compose.material3.DropdownMenuItem(text = { Text("Приватность") }, onClick = { menuExpanded = false; showPrivacy = true })
                        androidx.compose.material3.DropdownMenuItem(text = { Text("Сводка и связи") }, onClick = { menuExpanded = false; showInsights = true; loadInsights() })
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text("Сбросить контекст") },
                            enabled = conversation != null && !processing && !mutationLoading,
                            onClick = { menuExpanded = false; if (conversation != null) runWrite({ repository.clearConversationContext(conversation.id) }) }
                        )
                    }
                }
            }
            error?.let { AiNotice(it, isError = true) }
            if (current == null && error == null && !processing) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else {
                val pref = current?.preferences
            val privacySummary = if (pref?.usePersonalData == true) {
                val allowedNames = pref.enabledModules.joinToString { it.label }
                "Личные данные включены: ${allowedNames.ifBlank { "модули не выбраны" }}"
            } else {
                "Личные данные выключены · доступен справочник"
            }
            Surface(
                Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutterCompact, vertical = 2.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = DikoraTokens.cardRadius
            ) {
                Row(
                    Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        privacySummary,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val modeLabel = when (pref?.providerMode) {
                        ru.dikora.app.data.ai.AiProviderMode.ONLY_LOCAL -> "⚡ On-Device"
                        ru.dikora.app.data.ai.AiProviderMode.ONLY_CLOUD -> "☁️ Облако"
                        ru.dikora.app.data.ai.AiProviderMode.DISABLED -> "⛔ Отключён"
                        else -> "🧠 Авто (Core 3.0)"
                    }
                    TextButton(onClick = { showAiSettings = true }) {
                        Text(modeLabel, style = MaterialTheme.typography.labelSmall)
                    }
                    TextButton(onClick = { showPrivacy = true }) {
                        Text("Доступ", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            AiNotice("Доступ к личным источникам управляется в «Приватности». Облачные ответы и интернет-поиск зависят от настроек AI.")
                if (launchContext.module != null) AiNotice("Точка входа: ${launchContext.module.label}${launchContext.title?.let { " · $it" }.orEmpty()}. Контекст читается только при включённом доступе к этому модулю.")
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AiMode.entries.forEach { mode -> FilterChip(selected = selectedMode == mode, enabled = !processing, onClick = { selectedMode = mode; scope.launch { withContext(Dispatchers.IO) { repository.updatePreferences { it.copy(mode = mode) } }.also { if (it is AiWriteResult.Saved) snapshot = it.snapshot } } }, label = { Text(mode.label) }) }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "Как ловить щуку на спиннинг?" to AiMode.LOCAL,
                        "Найди катушку до 3000 рублей" to AiMode.GEAR,
                        "Собрать чеклист снаряжения" to AiMode.TRIP,
                        "Покажи мои последние выезды" to AiMode.DATA,
                        "Подбери бюджетный эхолот" to AiMode.GEAR,
                        "Что делать при встрече с медведем?" to AiMode.SAFETY,
                        "Проверь снаряжение к рыбалке" to AiMode.GEAR
                    ).forEach { (prompt, mode) -> TextButton(onClick = { selectedMode = mode; send(prompt) }, enabled = !processing && !mutationLoading) { Text(prompt, maxLines = 1, overflow = TextOverflow.Ellipsis) } }
                }
                actionNotice?.let { notice ->
                    Surface(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                        shape = DikoraTokens.cardRadius,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(notice, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { actionNotice = null }) { Text("✕") }
                        }
                    }
                }
                if (!processing && messageCount == 0) {
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(DikoraTokens.pageGutter)) {
                        Text("Привет!", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text("Задай конкретный вопрос. Я распознаю несколько тематик, ищу локальные записи и показываю источники. При недостатке данных скажу об этом.", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(14.dp))
                        Text("Полезные локальные действия", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Выбери режим выше или начни с энциклопедии, истории выездов, планов, инвентаря или SAFETY. Личные данные требуют отдельных разрешений.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (insights.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            Text("Последние выводы по разрешённым данным", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Снимок ${insightUpdatedAt?.let { DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(it)) } ?: ""}; может устареть — обнови перед использованием.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            insights.take(2).forEach { insight ->
                                AiNotice(insight.text + if (insight.insufficientData) "\nНебольшая выборка — вывод ограничен." else "")
                                if (insight.evidenceSummary.isNotBlank()) Text("Основание и период: ${insight.evidenceSummary}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                insight.sources.take(2).forEach { source -> TextButton(onClick = { onOpenSource(source) }) { Text("Открыть ${source.module.label}: ${source.title}") } }
                            }
                        } else if (current?.preferences?.usePersonalData != true) {
                            AiNotice("Личные данные по умолчанию выключены. Включи общий доступ и выбери модули в «Приватность», чтобы построить локальные выводы.")
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = DikoraTokens.pageGutterCompact),
                        state = conversationListState,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (conversation != null) items(conversation.messages, key = AiMessage::id) { message ->
                            AiMessageCard(
                                message = message,
                                onCopy = { clipboard.setText(AnnotatedString(message.text)) },
                                onRetry = { retryText -> send(retryText) },
                                onSource = onOpenSource,
                                onRate = { rating -> runWrite({ repository.rateAnswer(conversation.id, message.id, rating) }) },
                                onOpenPrivacy = { showPrivacy = true },
                                onApplyAction = { draft ->
                                    scope.launch {
                                        mutationLoading = true
                                        val res = withContext(Dispatchers.IO) { repository.applyActionDraft(conversation.id, message.id) }
                                        mutationLoading = false
                                        if (res.isSuccess) {
                                            actionNotice = res.getOrNull()
                                            reloadSnapshot()
                                        } else {
                                            error = res.exceptionOrNull()?.message ?: "Не удалось применить действие"
                                        }
                                    }
                                },
                                onDismissAction = { draft ->
                                    scope.launch {
                                        withContext(Dispatchers.IO) { repository.dismissActionDraft(conversation.id, message.id) }
                                        reloadSnapshot()
                                    }
                                }
                            )
                        }
                        if (processing) {
                            item {
                                Card(
                                    Modifier.fillMaxWidth(),
                                    shape = DikoraTokens.cardRadius,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(Modifier.padding(12.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                if (streamingOutput.isNullOrBlank()) "DALVETER AI · Локальный анализ…" else "DALVETER AI · Генерация ответа",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        if (!streamingOutput.isNullOrBlank()) {
                                            Spacer(Modifier.height(8.dp))
                                            Text(
                                                streamingOutput.orEmpty() + " ▌",
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        item { Spacer(Modifier.height(16.dp)) }
                    }
                }
                if (processing) LinearProgressIndicator(Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.Bottom) {
                    OutlinedTextField(value = question, onValueChange = { updateDraft(selectedConversationId, it.take(AiRepository.MAX_USER_MESSAGE_LENGTH)) }, modifier = Modifier.weight(1f), label = { Text("Вопрос · до ${AiRepository.MAX_USER_MESSAGE_LENGTH} символов") }, maxLines = 4, enabled = !processing)
                    IconButton(
                        onClick = { if (processing) activeJob?.cancel() else send(fromComposer = true) },
                        enabled = processing || (!mutationLoading && question.isNotBlank())
                    ) {
                        Icon(if (processing) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.Send, if (processing) "Остановить ответ" else "Отправить")
                    }
                }
            }
        }
    }

    if (showHistory) AlertDialog(onDismissRequest = { showHistory = false }, title = { Text("История диалогов · только устройство") },
        text = { Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
            Text("Не более ${current?.preferences?.maxConversations ?: 30} диалогов; удаление — только по твоему действию.", style = MaterialTheme.typography.bodySmall)
            current?.conversations.orEmpty().forEach { row -> Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { selectedConversationId = row.id; selectedMode = current?.preferences?.mode ?: selectedMode; showHistory = false }, modifier = Modifier.weight(1f)) { Text(row.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                IconButton(onClick = { deleteTarget = row }) { Icon(Icons.Rounded.DeleteOutline, "Удалить диалог") }
            } }
            TextButton(onClick = { showClearHistory = true }, enabled = current?.conversations?.isNotEmpty() == true) { Text("Удалить всю историю") }
        } }, confirmButton = { TextButton(onClick = { showHistory = false }) { Text("Готово") } })

    deleteTarget?.let { target -> AlertDialog(onDismissRequest = { deleteTarget = null }, title = { Text("Удалить диалог?") }, text = { Text("Будут удалены сообщения и локальные источники этого диалога. Данные модулей не изменятся.") },
        confirmButton = { TextButton(onClick = { runWrite({ repository.deleteConversation(target.id) }) { deleteTarget = null; if (selectedConversationId == target.id) selectedConversationId = null } }) { Text("Удалить") } },
        dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Отмена") } }) }

    if (showClearHistory) AlertDialog(onDismissRequest = { showClearHistory = false }, title = { Text("Очистить всю историю AI?") }, text = { Text("Удалятся все диалоги и локальные ответы. Профиль, настройки доступа и данные модулей останутся.") },
        confirmButton = { TextButton(onClick = { runWrite({ repository.clearHistory() }) { drafts = emptyMap(); selectedConversationId = null; showClearHistory = false; showHistory = false } }) { Text("Очистить историю") } },
        dismissButton = { TextButton(onClick = { showClearHistory = false }) { Text("Отмена") } })

    if (showPrivacy) AiPrivacyDialog(current?.preferences, onDismiss = { showPrivacy = false }) { changed ->
        runWrite({ repository.updatePreferences { changed } }) { loadInsights() }
    }
    if (showAiSettings) AiProviderSettingsDialog(current?.preferences, onDismiss = { showAiSettings = false }) { changed ->
        runWrite({ repository.updatePreferences { changed } })
    }
    if (showInsights) AlertDialog(onDismissRequest = { showInsights = false }, title = { Text("Аналитика DALVETER") },
        text = { Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Обновляются при открытии или по кнопке. Расчёт: ${insightUpdatedAt?.let { DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(it)) } ?: "не выполнялся"}. Это локальный снимок, который может устареть; проверь исходные записи. Основаны на разрешённых модулях; малую выборку отмечаю отдельно. Выводы отдельно не кэшируются.", style = MaterialTheme.typography.bodySmall)
            Text("Метки различают факты о сохранённых записях, пользовательские наблюдения, вычисленные метрики, проверки ссылок и осторожные рекомендации. Они не подтверждают события независимо; неполный или недоступный источник не считается нулём.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (insightLoading) CircularProgressIndicator()
            if (insights.isEmpty() && !insightLoading) Text("Пока нет выводов из доступных данных. Проверь разрешения модулей и наличие записей.")
            insights.forEach { insight ->
                Column {
                    AiNotice(insight.text + if (insight.insufficientData) "\nНебольшая выборка — вывод ограничен." else "")
                    if (insight.evidenceSummary.isNotBlank()) Text("Основание и период: ${insight.evidenceSummary}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (insight.nextActions.isNotEmpty()) Text("[РЕКОМЕНДАЦИЯ · только предложение] ${insight.nextActions.joinToString(" · ")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    insight.sources.forEach { source -> TextButton(onClick = { showInsights = false; onOpenSource(source) }) { Text("Открыть источник: ${source.module.label} · ${source.title}") } }
                    insight.insightKey?.let { key -> TextButton(onClick = { runWrite({ repository.hideInsight(key, true) }) { loadInsights() } }) { Text("Скрыть этот вывод") } }
                }
            }
            if (current?.preferences?.hiddenInsightKeys?.isNotEmpty() == true) TextButton(onClick = { runWrite({ repository.updatePreferences { it.copy(hiddenInsightKeys = emptySet()) } }) { loadInsights() } }) { Text("Показать скрытые выводы снова") }
            insightWarnings.forEach { AiNotice(it, isError = true) }
        } }, confirmButton = { TextButton(onClick = { showInsights = false }) { Text("Закрыть") } },
        dismissButton = { TextButton(onClick = { loadInsights() }) { Text("Обновить") } })
}

@Composable
private fun AiPrivacyDialog(preferences: ru.dikora.app.data.ai.AiPreferences?, onDismiss: () -> Unit, onChange: (ru.dikora.app.data.ai.AiPreferences) -> Unit) {
    if (preferences == null) return
    var local by remember(preferences) { mutableStateOf(preferences) }
    fun moduleDescription(module: AiModule): String = when (module) {
        AiModule.JOURNAL -> "История выездов, дневниковые записи, заметки и трофеи"
        AiModule.MAP -> "Сохранённые точки, места стоянок, избранные локации"
        AiModule.GEAR -> "Каталог снаряжения, спиннинги, приманки, комплекты и обслуживание"
        AiModule.PLANNER -> "Планы поездок, сборы снаряжения и чек-листы подготовки"
        AiModule.KNOWLEDGE -> "Встроенные статьи, определители рыбы и птиц, правила и безопасность"
        AiModule.WEATHER -> "Сохранённые погодные наблюдения и прогнозы"
        AiModule.SAFETY -> "Планы безопасности и контрольные чеклисты (без контактов доверия)"
        AiModule.COMMUNITY -> "Локальные черновики публикаций и гостевой профиль"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("AI · приватность и доступ") },
        text = {
            Column(Modifier.heightIn(max = 600.dp).verticalScroll(rememberScrollState())) {
                AiNotice("Обработка локальная. Никакие личные данные, координаты, фото или сообщения не отправляются во внешние сервисы. Выключение общего доступа запрещает чтение персональных данных модулей.")
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    shape = DikoraTokens.cardRadius,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(10.dp)
                    ) {
                        androidx.compose.material3.Switch(
                            checked = local.usePersonalData,
                            onCheckedChange = { local = local.copy(usePersonalData = it) }
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Разрешить анализ личных данных", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            Text("Главный переключатель доступа к локальным базам", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Text("Разрешённые разделы (только при включённом общем доступе):", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp, bottom = 4.dp))
                AiModule.entries.forEach { module ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        androidx.compose.material3.Checkbox(
                            checked = module in local.enabledModules,
                            enabled = local.usePersonalData,
                            onCheckedChange = { enabled ->
                                local = local.copy(enabledModules = if (enabled) local.enabledModules + module else local.enabledModules - module)
                            }
                        )
                        Column(Modifier.weight(1f).padding(start = 4.dp)) {
                            Text(module.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(moduleDescription(module), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Режимы и быстрые действия не обходят эти разрешения. SAFETY-контакты и точные координаты не включаются в общие ответы; если контекст не разрешён, помощник сообщит об этом.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { onChange(local); onDismiss() }) { Text("Сохранить локально") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun AiProviderSettingsDialog(
    preferences: ru.dikora.app.data.ai.AiPreferences?,
    onDismiss: () -> Unit,
    onChange: (ru.dikora.app.data.ai.AiPreferences) -> Unit
) {
    if (preferences == null) return
    var local by remember(preferences) { mutableStateOf(preferences) }
    var apiKeyText by remember(preferences.userCloudApiKey) { mutableStateOf(preferences.userCloudApiKey) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("AI · Провайдеры и модели") },
        text = {
            Column(Modifier.heightIn(max = 580.dp).verticalScroll(rememberScrollState())) {
                Text("Режим работы ассистента:", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                ru.dikora.app.data.ai.AiProviderMode.entries.forEach { pMode ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                    ) {
                        androidx.compose.material3.RadioButton(
                            selected = local.providerMode == pMode,
                            onClick = { local = local.copy(providerMode = pMode) }
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(pMode.label, style = MaterialTheme.typography.bodySmall)
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text("⚡ Локальная нейросеть (On-Device)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Модель: Qwen2.5-0.5B-Instruct (INT4 GGUF)\nРазмер: 491 МБ (469 МиБ) · Требуется RAM: ~850 МБ · Лицензия: Apache-2.0\n100% автономный инференс без интернета через llama.cpp runtime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val context = androidx.compose.ui.platform.LocalContext.current
                val scope = rememberCoroutineScope()
                var modelRefreshTrigger by remember { mutableIntStateOf(0) }
                val modelState = remember(modelRefreshTrigger) {
                    ru.dikora.app.data.ai.AiModelManager(context).getModelState(ru.dikora.app.data.ai.AiModelRegistry.QWEN_2_5_0_5B)
                }
                var importMessage by remember { mutableStateOf<String?>(null) }
                var showDeleteConfirmDialog by remember { mutableStateOf(false) }
                var showVisionReport by remember { mutableStateOf(false) }
                var isDownloading by remember { mutableStateOf(false) }
                var downloadPercent by remember { mutableIntStateOf(0) }
                var downloadBytesDownloaded by remember { mutableLongStateOf(0L) }
                var downloadSpeedBytesPerSec by remember { mutableLongStateOf(0L) }
                val downloadMgr = remember { ru.dikora.app.data.ai.AiModelDownloadManager(ru.dikora.app.data.ai.AiModelManager(context)) }
                var downloadJob by remember { mutableStateOf<Job?>(null) }
                var diagnosticReport by remember { mutableStateOf<ru.dikora.app.data.ai.QwenDiagnosticReport?>(null) }

                val storageBytes = remember(modelRefreshTrigger) { ru.dikora.app.data.ai.AiModelManager(context).checkAvailableStorageBytes() }

                val statusText = when (modelState) {
                    is ru.dikora.app.data.ai.AiModelState.Ready -> "Статус: ✓ Готова к локальному инференсу (GGUF верифицирован)"
                    is ru.dikora.app.data.ai.AiModelState.NotInstalled -> "Статус: Не установлена (файлы весов отсутствуют)"
                    is ru.dikora.app.data.ai.AiModelState.Error -> "Статус: ✗ Ошибка: ${modelState.message}"
                    is ru.dikora.app.data.ai.AiModelState.InsufficientStorage -> "Статус: ✗ Недостаточно места на накопителе"
                    is ru.dikora.app.data.ai.AiModelState.UnsupportedDevice -> "Статус: ✗ Неподдерживаемое устройство: ${modelState.reason}"
                    else -> "Статус: Проверка..."
                }

                Text(
                    statusText,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (modelState is ru.dikora.app.data.ai.AiModelState.Ready) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )

                Text(
                    "Свободно на накопителе: ${storageBytes / (1024 * 1024)} МБ",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 1.dp)
                )

                importMessage?.let { msg ->
                    Text(
                        msg,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                if (isDownloading) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        LinearProgressIndicator(
                            progress = { downloadPercent / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                        val speedMb = downloadSpeedBytesPerSec / (1024f * 1024f)
                        val currentMb = downloadBytesDownloaded / (1024f * 1024f)
                        val speedStr = if (speedMb >= 0.05f) "%.1f МБ/с".format(java.util.Locale.ROOT, speedMb) else "подключение..."
                        Row(
                            Modifier.fillMaxWidth().padding(top = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Загрузка: $downloadPercent% (%.1f / 468.6 МБ) · %s".format(java.util.Locale.ROOT, currentMb, speedStr),
                                style = MaterialTheme.typography.labelSmall
                            )
                            TextButton(
                                onClick = {
                                    downloadMgr.cancelDownload()
                                    downloadJob?.cancel()
                                    isDownloading = false
                                    importMessage = "Загрузка отменена пользователем."
                                }
                            ) {
                                Text("Отмена", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                ) {
                    androidx.compose.material3.Switch(
                        checked = local.downloadOverWifiOnly,
                        onCheckedChange = { local = local.copy(downloadOverWifiOnly = it) }
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Загружать модель только по Wi-Fi", style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    "При отсутствии скачанной модели или native-библиотеки ассистент использует экспертное ядро Core 3.0.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )

                val safLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                    contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        scope.launch {
                            importMessage = "Импорт и проверка целостности GGUF..."
                            val modelMgr = ru.dikora.app.data.ai.AiModelManager(context)
                            val res = modelMgr.importModelFromUri(
                                context.contentResolver,
                                uri,
                                ru.dikora.app.data.ai.AiModelRegistry.QWEN_2_5_0_5B
                            )
                            importMessage = if (res.isSuccess) {
                                "✓ Модель Qwen2.5 успешно импортирована и верифицирована!"
                            } else {
                                "Ошибка импорта: ${res.exceptionOrNull()?.message}"
                            }
                            modelRefreshTrigger++
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TextButton(
                            onClick = {
                                val modelMgr = ru.dikora.app.data.ai.AiModelManager(context)
                                val localLlm = ru.dikora.app.data.ai.LocalLlmProvider(modelMgr)
                                diagnosticReport = localLlm.runDiagnostics()
                            }
                        ) {
                            Text("Диагностика Qwen")
                        }
                        TextButton(
                            onClick = {
                                safLauncher.launch(arrayOf("*/*"))
                            }
                        ) {
                            Text("Импорт (SAF)")
                        }
                        TextButton(
                            onClick = { showVisionReport = true }
                        ) {
                            Text("Оценка Vision")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (modelState !is ru.dikora.app.data.ai.AiModelState.Ready && !isDownloading) {
                            Button(
                                onClick = {
                                    isDownloading = true
                                    downloadPercent = 0
                                    downloadBytesDownloaded = 0L
                                    downloadSpeedBytesPerSec = 0L
                                    downloadJob = scope.launch {
                                        val res = withContext(Dispatchers.IO) {
                                            downloadMgr.downloadModel(
                                                metadata = ru.dikora.app.data.ai.AiModelRegistry.QWEN_2_5_0_5B,
                                                isWifiConnected = true,
                                                allowCellular = !local.downloadOverWifiOnly
                                            ) { pct ->
                                                scope.launch(Dispatchers.Main) {
                                                    downloadPercent = pct
                                                    val st = downloadMgr.state
                                                    if (st is ru.dikora.app.data.ai.AiModelDownloadManager.DownloadState.InProgress) {
                                                        downloadBytesDownloaded = st.bytesDownloaded
                                                        downloadSpeedBytesPerSec = st.speedBytesPerSec
                                                    }
                                                }
                                            }
                                        }
                                        isDownloading = false
                                        importMessage = if (res.isSuccess) {
                                            "✓ Модель Qwen2.5 успешно загружена и верифицирована!"
                                        } else {
                                            "Ошибка загрузки: ${res.exceptionOrNull()?.message}"
                                        }
                                        modelRefreshTrigger++
                                    }
                                }
                            ) {
                                Text("Скачать модель (491 МБ)")
                            }
                        }
                        if (modelState is ru.dikora.app.data.ai.AiModelState.Ready) {
                            TextButton(
                                onClick = { showDeleteConfirmDialog = true }
                            ) {
                                Text("Удалить модель", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                if (showVisionReport) {
                    val visionEvaluations = ru.dikora.app.data.ai.MobileVisionEvaluator.ALL_EVALUATIONS
                    AlertDialog(
                        onDismissRequest = { showVisionReport = false },
                        title = { Text("AI Vision · Техническая оценка") },
                        text = {
                            Column(Modifier.verticalScroll(rememberScrollState())) {
                                Text("Исследованные мобильные vision-модели:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                Spacer(Modifier.height(6.dp))
                                visionEvaluations.forEach { eval ->
                                    Card(
                                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                    ) {
                                        Column(Modifier.padding(8.dp)) {
                                            Text(eval.modelName, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                                            Text("Архитектура: ${eval.architecture}", style = MaterialTheme.typography.labelSmall)
                                            Text("Размер: ${eval.modelSizeBytes / (1024 * 1024)} МБ · RAM: ${eval.requiredRamBytes / (1024 * 1024)} МБ", style = MaterialTheme.typography.labelSmall)
                                            Text("Лицензия: ${eval.license}", style = MaterialTheme.typography.labelSmall)
                                            eval.blockerReason?.let { blocker ->
                                                Text("⚠️ Блокер: $blocker", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "Текущий статус: Текстовая модель Qwen2.5-0.5B не содержит весов сверточного энкодера изображений. Подготовка отдельного NDK/CLIP runtime запланирована для будущих этапов.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { showVisionReport = false }) { Text("Понятно") }
                        }
                    )
                }

                if (showDeleteConfirmDialog) {
                    AlertDialog(
                        onDismissRequest = { showDeleteConfirmDialog = false },
                        title = { Text("Удалить модель?") },
                        text = { Text("Файл модели Qwen2.5 (491 МБ) будет безвозвратно удалён из приватного хранилища приложения. Вы всегда сможете скачать или импортировать его заново.") },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    downloadMgr.deleteModel(ru.dikora.app.data.ai.AiModelRegistry.QWEN_2_5_0_5B)
                                    showDeleteConfirmDialog = false
                                    importMessage = "Модель Qwen2.5 удалена."
                                    modelRefreshTrigger++
                                }
                            ) {
                                Text("Удалить", color = MaterialTheme.colorScheme.error)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showDeleteConfirmDialog = false }) { Text("Отмена") }
                        }
                    )
                }

                diagnosticReport?.let { report ->
                    AlertDialog(
                        onDismissRequest = { diagnosticReport = null },
                        title = { Text("Диагностика On-Device Qwen") },
                        text = {
                            Column(Modifier.verticalScroll(rememberScrollState())) {
                                Text("• Native runtime: ${if (report.runtimeLoaded) "✓ Загружен" else "✗ Не загружен"}")
                                Text("• Статус: ${report.runtimeStatus}", style = MaterialTheme.typography.bodySmall)
                                Text("• Модель: ${if (report.modelInstalled) "✓ Установлена" else "✗ Отсутствует"}")
                                Text("• Архитектура: ${report.modelArchitecture}")
                                Text("• Процессор / ABI: ${report.deviceAbi} (${if (report.isAbiSupported) "поддерживается" else "не поддерживается"})")
                                Text("• Доступная RAM: ${report.memoryStatus.availableBytes / (1024 * 1024)} МБ / ${report.memoryStatus.totalBytes / (1024 * 1024)} МБ")
                                Text("• Контекст: ${report.contextWindowTokens} токенов")
                                if (report.failureReason != null) {
                                    Spacer(Modifier.height(8.dp))
                                    Text("Причина отказа / блокер:", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                                    Text(report.failureReason, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                                } else {
                                    Spacer(Modifier.height(8.dp))
                                    Text("Тестовый запрос 1: «Объясни по-русски, какие преимущества у плетёного шнура при ловле щуки»", style = MaterialTheme.typography.labelSmall)
                                    Text("Тестовый запрос 2: «Какие три правила безопасности обязательны при выходе на осеннюю воду на лодке?»", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { diagnosticReport = null }) { Text("Закрыть") }
                        }
                    )
                }

                Spacer(Modifier.height(12.dp))
                Text("☁️ Облачные модели (BYOK · Опционально)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Используется прямой защищённый протокол HTTPS к OpenRouter (Llama 3.2 3B Free). DALVETER не имеет собственных серверов; ключ сохраняется на устройстве через Android Keystore.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                ) {
                    androidx.compose.material3.Checkbox(
                        checked = local.isCloudConsentGranted,
                        onCheckedChange = { local = local.copy(isCloudConsentGranted = it) }
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Я согласен на передачу текста вопросов в облако после фильтрации. Не вводи личные данные.", style = MaterialTheme.typography.bodySmall)
                }

                if (local.isCloudConsentGranted) {
                    OutlinedTextField(
                        value = apiKeyText,
                        onValueChange = {
                            apiKeyText = it
                            local = local.copy(userCloudApiKey = it.trim())
                        },
                        label = { Text("Личный API-ключ OpenRouter (sk-or-...)") },
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        singleLine = true,
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation()
                    )
                    Text(
                        "Ключ используется для авторизации OpenRouter, не включается в резервные копии. Устаревший ключ потребуется ввести повторно.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onChange(local)
                onDismiss()
            }) {
                Text("Сохранить")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}

@Composable
private fun AiMessageCard(
    message: AiMessage,
    onCopy: () -> Unit,
    onRetry: (String) -> Unit = {},
    onSource: (AiSource) -> Unit,
    onRate: (AiAnswerRating) -> Unit,
    onOpenPrivacy: () -> Unit = {},
    onApplyAction: (AiActionDraft) -> Unit = {},
    onDismissAction: (AiActionDraft) -> Unit = {}
) {
    val user = message.role == AiMessageRole.USER
    val hasPrivacySuggestion = !user && (message.text.contains("настройк", ignoreCase = true) && message.text.contains("приватн", ignoreCase = true))

    Card(Modifier.fillMaxWidth(), shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = if (user) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(12.dp)) {
            val headerTitle = when {
                user -> "Ты"
                message.evidenceSummary.contains("Qwen", ignoreCase = true) -> "DALVETER AI · Qwen2.5 (On-Device)"
                message.evidenceSummary.contains("Wikipedia", ignoreCase = true) || message.text.contains("wikipedia", ignoreCase = true) -> "DALVETER AI · Интернет-поиск (Wikipedia)"
                else -> "DALVETER AI · Локальный эксперт Core 3.0"
            }
            Text(headerTitle, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Text(if (user) AnnotatedString(message.text) else remember(message.text) { formatAssistantText(message.text) }, Modifier.padding(top = 5.dp), style = MaterialTheme.typography.bodyMedium)

            message.actionDraft?.let { draft ->
                ActionDraftCard(
                    draft = draft,
                    onApply = { onApplyAction(draft) },
                    onDismiss = { onDismissAction(draft) }
                )
            }

            if (user) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onCopy) { Icon(Icons.Rounded.ContentCopy, null); Text("Копировать") }
                    TextButton(onClick = { onRetry(message.text) }) { Icon(Icons.Rounded.Refresh, null); Text("Повторить") }
                }
            } else {
                if (hasPrivacySuggestion) {
                    TextButton(onClick = onOpenPrivacy, modifier = Modifier.padding(top = 4.dp)) {
                        Icon(Icons.Rounded.Tune, null)
                        Spacer(Modifier.width(4.dp))
                        Text("Перейти к настройкам приватности")
                    }
                }
                if (message.evidenceSummary.isNotBlank()) Text("Основание: ${message.evidenceSummary}", Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                message.sources.forEach { source -> TextButton(onClick = { onSource(source) }) { Text("${source.module.label}: ${source.title}${source.detail.takeIf(String::isNotBlank)?.let { " · $it" }.orEmpty()}", maxLines = 2, overflow = TextOverflow.Ellipsis) } }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onCopy) { Icon(Icons.Rounded.ContentCopy, null); Text("Копировать") }
                    TextButton(onClick = { onRetry(message.text) }) { Icon(Icons.Rounded.Refresh, null); Text("Повторить") }
                    TextButton(onClick = { onRate(AiAnswerRating.USEFUL) }) { Text(if (message.rating == AiAnswerRating.USEFUL) "✓ Полезно" else "Полезно") }
                    TextButton(onClick = { onRate(AiAnswerRating.NOT_USEFUL) }) { Text(if (message.rating == AiAnswerRating.NOT_USEFUL) "✓ Не помогло" else "Не помогло") }
                }
            }
        }
    }
}

@Composable
private fun ActionDraftCard(
    draft: AiActionDraft,
    onApply: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        shape = DikoraTokens.cardRadius,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
        tonalElevation = 2.dp
    ) {
        Column(Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Действие: ${draft.title}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                when (draft.status) {
                    ActionDraftStatus.PENDING -> {
                        Surface(
                            shape = DikoraTokens.cardRadius,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                        ) {
                            Text(
                                "Черновик",
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    ActionDraftStatus.APPLIED -> {
                        Surface(
                            shape = DikoraTokens.cardRadius,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                        ) {
                            Text(
                                "✓ Применено",
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    ActionDraftStatus.DISMISSED -> {
                        Text(
                            "Отклонено",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            when (draft) {
                is AiActionDraft.GearKit -> {
                    Text("Категория: ${draft.category}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    draft.items.take(6).forEach { item ->
                        Text("• $item", style = MaterialTheme.typography.labelSmall)
                    }
                    if (draft.items.size > 6) {
                        Text("… и ещё ${draft.items.size - 6} элементов", style = MaterialTheme.typography.labelSmall)
                    }
                }
                is AiActionDraft.Checklist -> {
                    Text("Чеклист для: ${draft.category}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    draft.items.take(6).forEach { item ->
                        Text("☐ $item", style = MaterialTheme.typography.labelSmall)
                    }
                    if (draft.items.size > 6) {
                        Text("… и ещё ${draft.items.size - 6} пунктов", style = MaterialTheme.typography.labelSmall)
                    }
                }
                is AiActionDraft.MapPlaceDraft -> {
                    Text("Категория места: ${draft.category}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    Text(draft.description, style = MaterialTheme.typography.labelSmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                is AiActionDraft.JournalDraft -> {
                    Text(draft.notes, style = MaterialTheme.typography.labelSmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                is AiActionDraft.TripPlanDraft -> {
                    Text("Тип поездки: ${draft.tripType}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    if (draft.goals.isNotBlank()) {
                        Text("Цель: ${draft.goals}", style = MaterialTheme.typography.labelSmall)
                    }
                    draft.checklistItems.take(6).forEach { item ->
                        Text("☐ $item", style = MaterialTheme.typography.labelSmall)
                    }
                    if (draft.checklistItems.size > 6) {
                        Text("… и ещё ${draft.checklistItems.size - 6} пунктов", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            if (draft.status == ActionDraftStatus.PENDING) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Отклонить", style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = onApply) {
                        Text("Применить в приложение", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun AiNotice(text: String, isError: Boolean = false) {
    Surface(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp), shape = DikoraTokens.cardRadius, color = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (isError) Icons.Rounded.DeleteOutline else Icons.Rounded.Lock, null, tint = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            Text(text, Modifier.padding(start = 8.dp), style = MaterialTheme.typography.bodySmall)
        }
    }
}


/** Presentation-only formatting for headings, bullets and paired bold markers. */
internal fun formatAssistantText(raw: String): AnnotatedString =
    androidx.compose.ui.text.buildAnnotatedString {
        raw.split('\n').forEachIndexed { index, original ->
            if (index > 0) append("\n")
            val heading = Regex("^#{1,6}\\s+").find(original)
            val line = if (heading != null) original.substring(heading.range.last + 1)
                else original.replaceFirst(Regex("^(\\s*)[-*]\\s+"), "$1• ")
            if (heading != null) pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold))
            val bold = Regex("\\*\\*([^*\\n]+)\\*\\*")
            var cursor = 0
            bold.findAll(line).forEach { match ->
                append(line.substring(cursor, match.range.first))
                pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold))
                append(match.groupValues[1])
                pop()
                cursor = match.range.last + 1
            }
            append(line.substring(cursor))
            if (heading != null) pop()
        }
    }
