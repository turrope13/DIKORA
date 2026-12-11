package ru.dikora.app.ui.screens

import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.DikoraExpeditionHeader
import ru.dikora.app.ui.theme.DikoraConfirmationDialog
import ru.dikora.app.ui.theme.DikoraInputField
import ru.dikora.app.ui.theme.DikoraLoadingState
import ru.dikora.app.ui.theme.DikoraErrorState
import ru.dikora.app.ui.theme.DikoraIllustratedEmptyState

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ru.dikora.app.data.safety.obsoleteSafetyReminderIds
import ru.dikora.app.data.safety.SafetyChecklistGroup
import ru.dikora.app.data.safety.SafetyChecklistItem
import ru.dikora.app.data.safety.SafetyChecklistKind
import ru.dikora.app.data.safety.SafetyContact
import ru.dikora.app.data.safety.SafetyLoadResult
import ru.dikora.app.data.safety.SafetyPlan
import ru.dikora.app.data.safety.SafetyPlanDraft
import ru.dikora.app.data.safety.SafetyPlanStatus
import ru.dikora.app.data.safety.SafetyReminderScheduler
import ru.dikora.app.data.safety.SafetyReminderState
import ru.dikora.app.data.safety.SafetyRepository
import ru.dikora.app.data.export.safetyPlanExportRecord
import ru.dikora.app.ui.components.LocalExportButton
import ru.dikora.app.data.safety.SafetySnapshot
import ru.dikora.app.data.safety.SafetyDeadlineStatus
import ru.dikora.app.data.safety.classifySafetyDeadline
import ru.dikora.app.data.safety.SafetyTripType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class SafetySection(val title: String) {
    PLANS("Планы"), CONTACTS("Контакты"), CHECKLISTS("Чек-листы"), GUIDES("Памятки")
}

@Composable
fun SafetyScreen(
    repository: SafetyRepository,
    reminderScheduler: SafetyReminderScheduler,
    initialPlanId: String? = null,
    onInitialPlanConsumed: () -> Unit = {},
    initialPlanDraft: SafetyPlanDraft? = null,
    onInitialPlanDraftConsumed: () -> Unit = {},
    initialOpenChecklists: Boolean = false,
    onInitialOpenChecklistsConsumed: () -> Unit = {},
    onSafetyPlanCreated: suspend (String) -> String? = { null },
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var snapshot by remember { mutableStateOf<SafetySnapshot?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var section by rememberSaveable { mutableStateOf(SafetySection.PLANS) }
    var planEditId by rememberSaveable { mutableStateOf<String?>(null) }
    val planToEdit = snapshot?.plans?.singleOrNull { it.id == planEditId }
    var planPrefill by rememberSaveable(stateSaver = ru.dikora.app.SafetyPlanDraftSaver) { mutableStateOf<SafetyPlanDraft?>(null) }
    var showPlanForm by rememberSaveable { mutableStateOf(false) }
    var contactEditId by rememberSaveable { mutableStateOf<String?>(null) }
    val contactToEdit = snapshot?.contacts?.singleOrNull { it.id == contactEditId }
    var showContactForm by rememberSaveable { mutableStateOf(false) }
    var checklistEditKind by rememberSaveable { mutableStateOf<SafetyChecklistKind?>(null) }
    var checklistEditId by rememberSaveable { mutableStateOf<String?>(null) }
    val checklistItemToEdit = checklistEditKind?.let { kind ->
        snapshot?.checklists?.singleOrNull { it.kind == kind }?.items
            ?.singleOrNull { it.id == checklistEditId }?.let { kind to it }
    }
    var checklistToAdd by rememberSaveable { mutableStateOf<SafetyChecklistKind?>(null) }
    var showRestoreConfirm by remember { mutableStateOf(false) }
    var showReminderExplanation by remember { mutableStateOf(false) }
    var reminderState by remember { mutableStateOf<SafetyReminderState?>(null) }
    var busy by remember { mutableStateOf(false) }

    val refreshMutex = remember(repository) { Mutex() }
    suspend fun refresh() = refreshMutex.withLock {
        when (val result = withContext(Dispatchers.IO) { repository.load() }) {
            is SafetyLoadResult.Success -> {
                val obsolete = obsoleteSafetyReminderIds(snapshot?.plans.orEmpty(), result.snapshot.plans)
                snapshot = result.snapshot
                loadError = null
                reminderState = withContext(Dispatchers.IO) {
                    var cancelledAll = true
                    obsolete.forEach { id ->
                        if (runCatching { reminderScheduler.cancel(id) }.isFailure) cancelledAll = false
                    }
                    val scheduled = reminderScheduler.scheduleAll(result.snapshot.plans)
                    if (cancelledAll) scheduled else SafetyReminderState.SYSTEM_UNAVAILABLE
                }
            }
            is SafetyLoadResult.Failure -> {
                loadError = result.message
                reminderState = SafetyReminderState.SYSTEM_UNAVAILABLE
            }
        }
    }
    suspend fun refreshSafely() {
        try {
            refresh()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            loadError = error.message ?: "Не удалось обновить данные безопасности."
            reminderState = SafetyReminderState.SYSTEM_UNAVAILABLE
        }
    }
    fun launchRefresh() { scope.launch { refreshSafely() } }
    val notificationSettingsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        launchRefresh()
    }
    fun openNotificationSettings() {
        try {
            notificationSettingsLauncher.launch(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            })
        } catch (_: Exception) {
            scope.launch { snackbar.showSnackbar("Открой настройки Android → Приложения → DALVETER → Уведомления.") }
        }
    }
    fun openPhone(phone: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", phone, null)))
        } catch (_: Exception) {
            scope.launch { snackbar.showSnackbar("Не удалось открыть системный телефон.") }
        }
    }
    fun mutate(action: () -> Result<*>, after: (suspend () -> Unit)? = null) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) { action() }
                result.getOrThrow()
                refresh()
                after?.invoke()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                snackbar.showSnackbar(error.message ?: "Не удалось сохранить данные. Исходные данные не изменены.")
            } finally { busy = false }
        }
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            launchRefresh()
        } else reminderState = SafetyReminderState.PERMISSION_REQUIRED
    }

    LaunchedEffect(repository) { refreshSafely() }
    LaunchedEffect(initialOpenChecklists) {
        if (initialOpenChecklists) {
            section = SafetySection.CHECKLISTS
            onInitialOpenChecklistsConsumed()
        }
    }
    LaunchedEffect(initialPlanId, initialPlanDraft, snapshot) {
        val loaded = snapshot ?: return@LaunchedEffect
        if (initialPlanId != null) {
            val target = loaded.plans.singleOrNull { it.id == initialPlanId }
            if (target == null) {
                scope.launch { snackbar.showSnackbar("Связанный план SAFETY не найден. Исходная связь не удалена.") }
            } else {
                planEditId = target.id
                planPrefill = null
                showPlanForm = true
            }
            onInitialPlanConsumed()
        } else if (initialPlanDraft != null) {
            planEditId = null
            planPrefill = initialPlanDraft
            showPlanForm = true
            onInitialPlanDraftConsumed()
        }
    }
    BackHandler(enabled = true) { onBack() }

    Column(Modifier.fillMaxSize()) {
        DikoraExpeditionHeader(
            title = "Безопасность",
            assetPath = "images/safety_hero.jpg",
            subtitle = "Личная безопасность · хранится на устройстве",
            icon = Icons.Rounded.Security,
            onBack = onBack
        )
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutterCompact), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SafetySection.entries.forEach { item -> FilterChip(selected = section == item, onClick = { section = item }, label = { Text(item.title) }) }
        }
        if (section == SafetySection.PLANS) {
            Column(Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutter, vertical = 4.dp)) {
                Text("Контроль возвращения", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("Локальные напоминания могут работать без интернета, но Android может задержать или заблокировать их. Приложение не отправляет сигналы спасателям или доверенным лицам автоматически.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { showReminderExplanation = true }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp, vertical = 2.dp)) {
                    Icon(Icons.Rounded.NotificationsActive, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Настроить напоминания")
                }
                reminderState?.let {
                    Text(it.label, style = MaterialTheme.typography.labelSmall,
                        color = if (it == SafetyReminderState.SYSTEM_UNAVAILABLE || it == SafetyReminderState.PERMISSION_REQUIRED)
                            MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (reminderState == SafetyReminderState.PERMISSION_REQUIRED) {
                    TextButton(onClick = ::openNotificationSettings) { Text("Открыть настройки уведомлений Android") }
                }
                TextButton(onClick = { openPhone("112") }) {
                    Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Экстренная связь 112 — открыть телефон")
                }
            }
        }
        when {
            snapshot == null -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (loadError == null) DikoraLoadingState(label = "Открываем планы безопасности")
                else DikoraErrorState(loadError.orEmpty(), onRetry = ::launchRefresh, modifier = Modifier.padding(DikoraTokens.pageGutter))
            }
            else -> when (section) {
                SafetySection.PLANS -> PlansSection(
                    plans = snapshot!!.plans, busy = busy, repository = repository,
                    onAdd = { planEditId = null; showPlanForm = true },
                    onEdit = { planEditId = it.id; showPlanForm = true },
                    onReturned = { plan -> mutate({ repository.setPlanStatus(plan.id, SafetyPlanStatus.RETURNED) }) },
                    onCancel = { plan -> mutate({ repository.setPlanStatus(plan.id, SafetyPlanStatus.CANCELLED) }) },
                    onDelete = { plan -> mutate({ repository.deletePlan(plan.id) }) },
                    onExtend = { plan -> planEditId = plan.id; showPlanForm = true }
                )
                SafetySection.CONTACTS -> ContactsSection(
                    contacts = snapshot!!.contacts, busy = busy,
                    onAdd = { contactEditId = null; showContactForm = true },
                    onEdit = { contactEditId = it.id; showContactForm = true },
                    onDelete = { mutate({ repository.deleteContact(it.id) }) },
                    onDial = ::openPhone
                )
                SafetySection.CHECKLISTS -> ChecklistsSection(
                    groups = snapshot!!.checklists, busy = busy,
                    onToggle = { kind, item -> mutate({ repository.setChecklistChecked(kind, item.id, !item.checked) }) },
                    onAdd = { checklistToAdd = it },
                    onEdit = { kind, item -> checklistEditKind = kind; checklistEditId = item.id },
                    onDelete = { kind, item -> mutate({ repository.deleteChecklistItem(kind, item.id) }) },
                    onRestore = { showRestoreConfirm = true }
                )
                SafetySection.GUIDES -> SafetyGuidesSection()
            }
        }
        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.CenterHorizontally))
    }

    if (showPlanForm && snapshot != null && (planEditId == null || planToEdit != null)) SafetyPlanDialog(planToEdit, prefill = planPrefill, onDismiss = { showPlanForm = false; planPrefill = null }) { draft ->
        val shouldLinkCreatedPlan = planPrefill != null
        var createdPlanId: String? = null
        mutate({
            repository.savePlan(draft).also { saved ->
                if (draft.id == null) createdPlanId = saved.getOrNull()?.id
            }
        }) {
            showPlanForm = false
            planPrefill = null
             if (shouldLinkCreatedPlan) createdPlanId?.let { id -> onSafetyPlanCreated(id)?.let { snackbar.showSnackbar(it) } }
        }
    }
    if (showContactForm && snapshot != null && (contactEditId == null || contactToEdit != null)) SafetyContactDialog(contactToEdit, onDismiss = { showContactForm = false }) { id, name, phone, relation ->
        mutate({ repository.saveContact(id, name, phone, relation) }) { showContactForm = false }
    }
    checklistToAdd?.let { kind -> SafetyChecklistTextDialog("Добавить пункт", "Название пункта", onDismiss = { checklistToAdd = null }) { text ->
        mutate({ repository.addChecklistItem(kind, text) }) { checklistToAdd = null }
    } }
    checklistItemToEdit?.let { (kind, item) -> SafetyChecklistTextDialog("Изменить пункт", "Название пункта", item.title, onDismiss = { checklistEditKind = null; checklistEditId = null }) { text ->
        mutate({ repository.updateChecklistItem(kind, item.id, text) }) { checklistEditKind = null; checklistEditId = null }
    } }
    if (showRestoreConfirm) AlertDialog(
        onDismissRequest = { showRestoreConfirm = false },
        title = { Text("Вернуть стандартные чек-листы?") },
        text = { Text("Текущие пункты чек-листов будут заменены исходным набором. Планы и контакты не изменятся.") },
        confirmButton = { TextButton(onClick = { mutate({ repository.restoreDefaultChecklists() }) { showRestoreConfirm = false } }) { Text("Восстановить") } },
        dismissButton = { TextButton(onClick = { showRestoreConfirm = false }) { Text("Отмена") } }
    )
    if (showReminderExplanation) AlertDialog(
        onDismissRequest = { showReminderExplanation = false },
        title = { Text("Локальные напоминания") },
        text = { Text("DALVETER использует неточные локальные напоминания о времени возвращения. На Android 13 и новее требуется разрешение на уведомления. Без него, при ограничениях энергосбережения, перезапуске или настройках устройства доставка может задержаться или не состояться. Точное время и постоянный GPS не используются.") },
        confirmButton = { TextButton(onClick = {
            showReminderExplanation = false
            if (android.os.Build.VERSION.SDK_INT >= 33 && !reminderScheduler.runtimeNotificationPermissionGranted()) {
                notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            } else if (runCatching { reminderScheduler.notificationsAllowed() }.getOrDefault(false)) {
                launchRefresh()
            } else {
                openNotificationSettings()
            }
        }) { Text(if (android.os.Build.VERSION.SDK_INT >= 33 && !reminderScheduler.runtimeNotificationPermissionGranted()) "Разрешить уведомления" else "Проверить настройки") } },
        dismissButton = { TextButton(onClick = { showReminderExplanation = false }) { Text("Позже") } }
    )
}

@Composable
private fun ColumnScope.PlansSection(
    plans: List<SafetyPlan>, busy: Boolean, repository: SafetyRepository,
    onAdd: () -> Unit, onEdit: (SafetyPlan) -> Unit, onReturned: (SafetyPlan) -> Unit,
    onCancel: (SafetyPlan) -> Unit, onDelete: (SafetyPlan) -> Unit, onExtend: (SafetyPlan) -> Unit
) {
    var deleteTarget by remember { mutableStateOf<SafetyPlan?>(null) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(15_000L)
        }
    }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
        Button(onClick = onAdd, enabled = !busy, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(DikoraTokens.controlHeight), shape = DikoraTokens.controlRadius) {
            Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(7.dp)); Text("Создать план безопасности")
        }
        Spacer(Modifier.height(12.dp))
        if (plans.isEmpty()) SafetyEmpty("Планов пока нет", "Сохрани место и контрольное время возвращения перед поездкой.")
        val dueCount = plans.count { classifySafetyDeadline(it, now) == SafetyDeadlineStatus.DUE_OR_OVERDUE }
        val approachingCount = plans.count { classifySafetyDeadline(it, now) == SafetyDeadlineStatus.APPROACHING }
        if (dueCount > 0 || approachingCount > 0) {
            Card(Modifier.fillMaxWidth().padding(bottom = 10.dp), colors = CardDefaults.cardColors(containerColor = if (dueCount > 0) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Контрольное время", fontWeight = FontWeight.Bold, color = if (dueCount > 0) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer)
                    Text("Наступило: $dueCount · приближается: $approachingCount", style = MaterialTheme.typography.bodyMedium, color = if (dueCount > 0) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
        }
        plans.sortedWith(compareBy<SafetyPlan> {
            when (classifySafetyDeadline(it, now)) {
                SafetyDeadlineStatus.DUE_OR_OVERDUE -> 0
                SafetyDeadlineStatus.APPROACHING -> 1
                else -> if (it.status == SafetyPlanStatus.ACTIVE) 2 else 3
            }
        }.thenBy { it.returnAt ?: Long.MAX_VALUE }).forEach { plan ->
            Card(Modifier.fillMaxWidth().padding(bottom = 10.dp), shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(15.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(plan.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${plan.type.label} · ${plan.status.label}", style = MaterialTheme.typography.labelMedium, color = if (plan.status == SafetyPlanStatus.ACTIVE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(enabled = !busy, onClick = { onEdit(plan) }) { Icon(Icons.Rounded.Edit, "Изменить план") }
                        IconButton(enabled = !busy, onClick = { deleteTarget = plan }) { Icon(Icons.Rounded.Delete, "Удалить план", tint = MaterialTheme.colorScheme.error) }
                    }
                    when (classifySafetyDeadline(plan, now)) {
                        SafetyDeadlineStatus.DUE_OR_OVERDUE -> Text("Контрольное время наступило. Проверь состояние плана.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                        SafetyDeadlineStatus.APPROACHING -> Text("До контрольного времени не более 30 минут.", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                        else -> Unit
                    }
                    if (plan.place.isNotBlank()) Text("Место: ${plan.place}", modifier = Modifier.padding(top = 7.dp), style = MaterialTheme.typography.bodyMedium)
                    Text(plan.returnAt?.let { "Контроль возвращения: ${formatSafetyDate(it)}" } ?: "Контрольное время не задано", modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium)
                    if (plan.participants.isNotBlank()) Text("Участники: ${plan.participants}", modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall)
                    if (plan.trustedContact.isNotBlank()) Text("Доверенное лицо: ${plan.trustedContact}", modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall)
                    if (plan.notes.isNotBlank()) Text(plan.notes, modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LocalExportButton(
                        request = ru.dikora.app.data.export.LocalExportRequest("SAFETY", "PLAN", plan.id, "SAFETY-${plan.title}")
                    )
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (plan.status == SafetyPlanStatus.ACTIVE) {
                            TextButton(enabled = !busy, onClick = { onReturned(plan) }) { Icon(Icons.Rounded.CheckCircle, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Я вернулся") }
                            TextButton(enabled = !busy, onClick = { onExtend(plan) }) { Text("Продлить / изменить время") }
                            TextButton(enabled = !busy, onClick = { onCancel(plan) }) { Text("Отменить") }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(DikoraTokens.pageGutter))
    }
    deleteTarget?.let { plan -> DikoraConfirmationDialog(
        title = "Удалить план?",
        message = "«${plan.title}» будет удалён с устройства.",
        confirmLabel = "Удалить",
        destructive = true,
        onConfirm = { onDelete(plan); deleteTarget = null },
        onDismiss = { deleteTarget = null }
    ) }
}

@Composable
private fun SafetyPlanDialog(plan: SafetyPlan?, prefill: SafetyPlanDraft? = null, onDismiss: () -> Unit, onSave: (SafetyPlanDraft) -> Unit) {
    val context = LocalContext.current
    var title by rememberSaveable(plan?.id, prefill) { mutableStateOf(plan?.title ?: prefill?.title.orEmpty()) }
    var type by rememberSaveable(plan?.id, prefill) { mutableStateOf(plan?.type ?: prefill?.type ?: SafetyTripType.FISHING) }
    var place by rememberSaveable(plan?.id, prefill) { mutableStateOf(plan?.place ?: prefill?.place.orEmpty()) }
    var returnAt by rememberSaveable(plan?.id, prefill) { mutableStateOf(plan?.returnAt ?: prefill?.returnAt) }
    var participants by rememberSaveable(plan?.id, prefill) { mutableStateOf(plan?.participants ?: prefill?.participants.orEmpty()) }
    var trusted by rememberSaveable(plan?.id, prefill) { mutableStateOf(plan?.trustedContact ?: prefill?.trustedContact.orEmpty()) }
    var notes by rememberSaveable(plan?.id, prefill) { mutableStateOf(plan?.notes ?: prefill?.notes.orEmpty()) }
    var error by rememberSaveable(plan?.id, prefill) { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (plan == null) "Новый план безопасности" else "Изменить план") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                DikoraInputField(title, { title = it; error = null }, label = "Название поездки *", singleLine = true)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    SafetyTripType.entries.forEach { item -> FilterChip(selected = type == item, onClick = { type = item }, label = { Text(item.label) }) }
                }
                DikoraInputField(place, { place = it }, label = "Место или район", singleLine = true)
                Text("Контрольное время возвращения", modifier = Modifier.padding(top = 11.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        val calendar = Calendar.getInstance().apply { timeInMillis = returnAt ?: (System.currentTimeMillis() + 2 * 60 * 60 * 1000L) }
                        DatePickerDialog(context, { _, year, month, day ->
                            val selected = Calendar.getInstance().apply { timeInMillis = returnAt ?: System.currentTimeMillis(); set(Calendar.YEAR, year); set(Calendar.MONTH, month); set(Calendar.DAY_OF_MONTH, day) }
                            TimePickerDialog(context, { _, hour, minute -> selected.set(Calendar.HOUR_OF_DAY, hour); selected.set(Calendar.MINUTE, minute); selected.set(Calendar.SECOND, 0); returnAt = selected.timeInMillis }, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), true).show()
                        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
                    }) { Text(returnAt?.let(::formatSafetyDate) ?: "Выбрать дату и время") }
                    if (returnAt != null) TextButton(onClick = { returnAt = null }) { Text("Очистить") }
                }
                DikoraInputField(participants, { participants = it }, label = "Участники", minLines = 1, maxLines = 3, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
                DikoraInputField(trusted, { trusted = it }, label = "Доверенное лицо / контакт", minLines = 1, maxLines = 2)
                DikoraInputField(notes, { notes = it }, label = "Дополнительная информация", minLines = 2, maxLines = 5)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                Text("Поля необязательны, кроме названия. Данные остаются в отдельном локальном хранилище.", modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = {
            if (title.isBlank()) error = "Укажи название поездки."
            else onSave(SafetyPlanDraft(plan?.id, title, type, place, returnAt, participants, trusted, notes))
        }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
private fun ColumnScope.ContactsSection(contacts: List<SafetyContact>, busy: Boolean, onAdd: () -> Unit, onEdit: (SafetyContact) -> Unit, onDelete: (SafetyContact) -> Unit, onDial: (String) -> Unit) {
    var deleteTarget by remember { mutableStateOf<SafetyContact?>(null) }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
        Button(onClick = onAdd, enabled = !busy, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(DikoraTokens.controlHeight), shape = DikoraTokens.controlRadius) { Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(7.dp)); Text("Добавить контакт") }
        Spacer(Modifier.height(12.dp))
        if (contacts.isEmpty()) SafetyEmpty("Контактов пока нет", "Добавь доверенного человека. Нажатие на телефон откроет системный набор номера.")
        contacts.forEach { contact ->
            Card(Modifier.fillMaxWidth().padding(bottom = 9.dp), shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(Modifier.padding(start = 15.dp, end = 5.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(contact.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        if (contact.relationship.isNotBlank()) Text(contact.relationship, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton(onClick = { onDial(contact.phone) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp, vertical = 2.dp)) {
                            Icon(Icons.Rounded.Call, null, Modifier.size(16.dp)); Spacer(Modifier.width(5.dp)); Text(contact.phone)
                        }
                    }
                    IconButton(enabled = !busy, onClick = { onEdit(contact) }) { Icon(Icons.Rounded.Edit, "Изменить") }
                    IconButton(enabled = !busy, onClick = { deleteTarget = contact }) { Icon(Icons.Rounded.Delete, "Удалить", tint = MaterialTheme.colorScheme.error) }
                }
            }
        }
        Text("Вызов не выполняется автоматически. DALVETER не отправляет SMS и не передаёт координаты.", modifier = Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    deleteTarget?.let { contact -> AlertDialog(onDismissRequest = { deleteTarget = null }, title = { Text("Удалить контакт?") }, text = { Text(contact.name) }, confirmButton = { TextButton(onClick = { onDelete(contact); deleteTarget = null }) { Text("Удалить") } }, dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Отмена") } }) }
}

@Composable
private fun SafetyContactDialog(contact: SafetyContact?, onDismiss: () -> Unit, onSave: (String?, String, String, String) -> Unit) {
    var name by rememberSaveable(contact?.id) { mutableStateOf(contact?.name.orEmpty()) }
    var phone by rememberSaveable(contact?.id) { mutableStateOf(contact?.phone.orEmpty()) }
    var relation by rememberSaveable(contact?.id) { mutableStateOf(contact?.relationship.orEmpty()) }
    var error by rememberSaveable(contact?.id) { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (contact == null) "Экстренный контакт" else "Изменить контакт") },
        text = { Column {
            DikoraInputField(name, { name = it; error = null }, label = "Имя *", singleLine = true)
            DikoraInputField(phone, { phone = it; error = null }, label = "Телефон *", singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
            DikoraInputField(relation, { relation = it }, label = "Кем приходится / комментарий", singleLine = true)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Text("Контакты сохраняются только на устройстве.", modifier = Modifier.padding(top = 5.dp), style = MaterialTheme.typography.bodySmall)
        } },
        confirmButton = { TextButton(onClick = { if (name.isBlank() || phone.isBlank()) error = "Заполни имя и телефон." else onSave(contact?.id, name, phone, relation) }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } })
}

@Composable
private fun ColumnScope.ChecklistsSection(groups: List<SafetyChecklistGroup>, busy: Boolean, onToggle: (SafetyChecklistKind, SafetyChecklistItem) -> Unit, onAdd: (SafetyChecklistKind) -> Unit, onEdit: (SafetyChecklistKind, SafetyChecklistItem) -> Unit, onDelete: (SafetyChecklistKind, SafetyChecklistItem) -> Unit, onRestore: () -> Unit) {
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
        TextButton(onClick = onRestore, modifier = Modifier.align(Alignment.End)) { Icon(Icons.Rounded.Restore, null, Modifier.size(17.dp)); Spacer(Modifier.width(4.dp)); Text("Восстановить стандартные") }
        groups.sortedBy { it.kind.ordinal }.forEach { group ->
            Card(Modifier.fillMaxWidth().padding(bottom = 10.dp), shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(13.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(group.kind.label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        TextButton(enabled = !busy, onClick = { onAdd(group.kind) }) { Icon(Icons.Rounded.Add, null, Modifier.size(16.dp)); Text("Добавить") }
                    }
                    group.items.forEach { item ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = item.checked, enabled = !busy, onCheckedChange = { onToggle(group.kind, item) })
                            Text(item.title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = if (item.checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                            IconButton(enabled = !busy, onClick = { onEdit(group.kind, item) }) { Icon(Icons.Rounded.Edit, "Изменить пункт", Modifier.size(18.dp)) }
                            IconButton(enabled = !busy, onClick = { onDelete(group.kind, item) }) { Icon(Icons.Rounded.Delete, "Удалить пункт", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SafetyChecklistTextDialog(title: String, label: String, initial: String = "", onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by rememberSaveable(title, initial) { mutableStateOf(initial) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = { DikoraInputField(text, { text = it }, label = label, singleLine = true) },
        confirmButton = { TextButton(onClick = { if (text.isNotBlank()) onSave(text) }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } })
}

@Composable
private fun ColumnScope.SafetyGuidesSection() {
    val guides = listOf(
        "Потерялся в лесу или незнакомой местности" to "Остановись в безопасном месте, оцени обстановку и постарайся связаться с доверенным лицом или местной экстренной службой. Не продолжай путь наугад. Береги заряд телефона и сообщи ориентиры, если можешь.",
        "Переохлаждение" to "Перейди в укрытие от ветра и влаги, попроси помощи и свяжись с экстренной службой при ухудшении состояния. Не оставляй человека одного; следуй указаниям диспетчера или медицинского специалиста.",
        "Перегрев" to "Прекрати нагрузку, перейди в более прохладное место и попроси помощи. При спутанности сознания, обмороке или быстром ухудшении немедленно обратись в экстренную службу и выполняй указания диспетчера.",
        "Гроза и ухудшение погоды" to "Прекрати деятельность на воде и открытых возвышенных местах, ищи безопасное укрытие. Держись подальше от воды и отдельных высоких объектов. Следуй местным предупреждениям и не выходи до улучшения условий.",
        "Травма" to "Обеспечь безопасность места, оцени необходимость срочной помощи и свяжись с местной экстренной службой при угрозе жизни или серьёзной травме. Не перемещай пострадавшего, если это может ухудшить состояние, кроме непосредственной опасности.",
        "Опасность на воде и льду" to "Не выходи на сомнительный лёд и не рискуй, пытаясь спасать человека самостоятельно. Позови помощь и вызови местную экстренную службу; следуй указаниям диспетчера. На воде используй подходящий спасательный жилет."
    )
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
        Text("Краткие общие ориентиры, не медицинская инструкция. При угрозе жизни, ухудшении состояния или сомнениях обращайся в местную экстренную службу и следуй указаниям специалистов.", modifier = Modifier.padding(top = 8.dp, bottom = 12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        guides.forEach { (title, body) ->
            Card(Modifier.fillMaxWidth().padding(bottom = 9.dp), shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(15.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(body, modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium, lineHeight = 23.sp)
                }
            }
        }
    }
}

@Composable
private fun SafetyEmpty(title: String, body: String) = DikoraIllustratedEmptyState(
    title = title,
    body = body,
    assetPath = "images/safety_hero.jpg",
    fallbackIcon = Icons.Rounded.Security
)

private fun formatSafetyDate(millis: Long): String = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("ru")).format(Date(millis))
