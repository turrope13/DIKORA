package ru.dikora.app.ui.components

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.export.DikoraExportFormat
import ru.dikora.app.data.export.DikoraExportRecord
import ru.dikora.app.data.export.ExportSourceReadException
import ru.dikora.app.data.export.LocalExportRequest
import ru.dikora.app.data.export.MissingExportFileException
import ru.dikora.app.data.export.PreparedDikoraExport
import ru.dikora.app.data.export.SafExportOutcome
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean

internal const val EXPORT_PRIVACY_WARNING =
    "Этот ZIP не зашифрован. В нём могут быть личные записи, фотографии и другие приватные данные, а также точные координаты, если они входят в эту запись. После сохранения в выбранное место файл контролируется уже не только приложением DIKORA."
internal const val EXPORT_CONFIRM_BUTTON = "Продолжить экспорт"
internal const val EXPORT_CANCEL_BUTTON = "Отмена"

/** One gate owned by the application-root coordinator, not by a screen or list row. */
class ExportRequestGate(
    restoredToken: String?,
    private val persistPickerToken: (String?) -> Unit
) {
    private val lock = Any()
    private var activeToken: String? = restoredToken
    private var confirmationAccepted = restoredToken != null
    private var pickerLaunched = restoredToken != null
    private var resultReceived = false
    private var claimedResultUri: String? = null
    private val activeState = mutableStateOf(restoredToken != null)

    val isActive: Boolean get() = activeState.value

    fun begin(request: LocalExportRequest): String? = synchronized(lock) {
        if (activeToken != null) return@synchronized null
        val token = request.encode()
        activeToken = token
        confirmationAccepted = false
        pickerLaunched = false
        resultReceived = false
        claimedResultUri = null
        activeState.value = true
        token
    }

    fun currentToken(): String? = synchronized(lock) { activeToken }

    fun acceptConfirmation(token: String): Boolean = synchronized(lock) {
        if (activeToken != token || confirmationAccepted || pickerLaunched) return@synchronized false
        confirmationAccepted = true
        true
    }

    fun cancelConfirmation(token: String): Boolean = synchronized(lock) {
        if (activeToken != token || pickerLaunched || confirmationAccepted) return@synchronized false
        clearActiveLocked(token)
        true
    }

    /** Called immediately before the only SAF launch site; cannot succeed before explicit consent. */
    fun markPickerLaunched(token: String): Boolean = synchronized(lock) {
        if (activeToken != token || !confirmationAccepted || pickerLaunched) return@synchronized false
        pickerLaunched = true
        persistPickerToken(token)
        true
    }

    /** Claims the single result exactly once; duplicate/stale result callbacks cannot complete an active job. */
    fun markResultReceived(token: String, resultUri: String? = null): Boolean = synchronized(lock) {
        if (activeToken != token || !pickerLaunched || resultReceived) return@synchronized false
        resultReceived = true
        claimedResultUri = resultUri
        persistPickerToken(null)
        true
    }

    fun isClaimedResult(token: String, resultUri: String): Boolean = synchronized(lock) {
        activeToken == token && resultReceived && claimedResultUri == resultUri
    }

    /** A stale completion cannot release a newer request. */
    fun complete(token: String?) = synchronized(lock) {
        if (token != null) clearActiveLocked(token)
    }

    private fun clearActiveLocked(token: String) {
        if (activeToken != token) return
        activeToken = null
        confirmationAccepted = false
        pickerLaunched = false
        resultReceived = false
        claimedResultUri = null
        activeState.value = false
        persistPickerToken(null)
    }
}

internal fun launchSafAfterConfirmation(gate: ExportRequestGate, token: String, launch: () -> Unit): Boolean {
    if (!gate.markPickerLaunched(token)) return false
    launch()
    return true
}

private data class PendingPrivacyConfirmation(
    val token: String,
    val request: LocalExportRequest,
    val record: DikoraExportRecord,
    val summaryLines: List<String>
)

private data class ConfirmedExport(val token: String, val prepared: PreparedDikoraExport)

/** Must be composed once above navigation/tabs so screen changes never unregister the SAF launcher. */
@Composable
fun LocalExportCoordinatorHost(
    prepare: suspend (LocalExportRequest) -> DikoraExportRecord,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current.applicationContext
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var pickerToken by rememberSaveable { mutableStateOf<String?>(null) }
    val gate = remember { ExportRequestGate(pickerToken) { pickerToken = it } }
    // Record and photo-file references stay in ordinary in-memory Compose state, never SavedState/Bundle.
    var pendingConfirmation by remember { mutableStateOf<PendingPrivacyConfirmation?>(null) }
    var confirmedExport by remember { mutableStateOf<ConfirmedExport?>(null) }

    val createDocument = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(DikoraExportFormat.MIME_TYPE)
    ) { uri ->
        val token = gate.currentToken()
        val request = token?.let { LocalExportRequest.decode(it) }
        val confirmed = token?.let { active -> confirmedExport?.takeIf { it.token == active } }
        when {
            uri == null -> {
                if (token != null && gate.markResultReceived(token)) {
                    confirmedExport = null
                    gate.complete(token)
                    if (DikoraExportFormat.safOutcome(false) == SafExportOutcome.CANCELLED) {
                        Toast.makeText(context, "Экспорт отменён.", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            token == null || !gate.markResultReceived(token, uri.toString()) -> {
                // A duplicate callback for the same claimed URI must not delete the active export target.
                if (token == null || !gate.isClaimedResult(token, uri.toString())) {
                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                        val deleted = withContext(NonCancellable + Dispatchers.IO) { deleteCurrentDocument(context, uri) }
                        Toast.makeText(context, if (deleted) {
                            "Получен несвязанный документ; он удалён."
                        } else {
                            "Получен несвязанный документ; он мог остаться и требует ручного удаления."
                        }, Toast.LENGTH_LONG).show()
                    }
                }
            }
            request == null || confirmed == null -> {
                val claimedToken = requireNotNull(token)
                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    try {
                        val deleted = withContext(NonCancellable + Dispatchers.IO) { deleteCurrentDocument(context, uri) }
                        Toast.makeText(context, if (deleted) {
                            "Подтверждение экспорта не восстановлено; документ удалён. Повтори экспорт."
                        } else {
                            "Подтверждение экспорта не восстановлено; документ мог остаться и требует ручного удаления. Повтори экспорт."
                        }, Toast.LENGTH_LONG).show()
                    } finally {
                        confirmedExport = null
                        gate.complete(claimedToken)
                    }
                }
            }
            else -> {
                val claimedToken = requireNotNull(token)
                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    val exportCompleted = AtomicBoolean(false)
                    try {
                        val exportJob = currentCoroutineContext()[Job] ?: error("Не удалось получить задачу экспорта.")
                        withContext(Dispatchers.IO) {
                            val record = confirmed.prepared.record
                            require(record.module == request.module && record.recordType == request.recordType && record.recordId == request.recordId) {
                                "Подтверждённая запись не совпадает с locator; экспорт остановлен."
                            }
                            exportJob.ensureActive()
                            val output = context.contentResolver.openOutputStream(uri)
                                ?: throw IOException("Провайдер SAF не открыл документ для записи.")
                            DikoraExportFormat.writePrepared(output, confirmed.prepared, checkCancellation = { exportJob.ensureActive() })
                            exportCompleted.set(true)
                        }
                        Toast.makeText(context, "Экспорт завершён.", Toast.LENGTH_SHORT).show()
                    } catch (cancelled: CancellationException) {
                        if (exportCompleted.get()) {
                            Toast.makeText(context, "Экспорт завершён.", Toast.LENGTH_SHORT).show()
                        } else {
                            val deleted = withContext(NonCancellable + Dispatchers.IO) { deleteCurrentDocument(context, uri) }
                            Toast.makeText(context, if (deleted) "Экспорт прерван; созданный документ удалён."
                            else "Экспорт прерван; частичный документ не удалось удалить, удали его вручную.", Toast.LENGTH_LONG).show()
                        }
                        throw cancelled
                    } catch (error: Exception) {
                        if (exportCompleted.get()) {
                            Toast.makeText(context, "Экспорт завершён.", Toast.LENGTH_SHORT).show()
                        } else {
                            val deleted = withContext(NonCancellable + Dispatchers.IO) { deleteCurrentDocument(context, uri) }
                            val message = when (error) {
                                is MissingExportFileException -> "Отсутствует фотография или файл: ${error.message}"
                                is ExportSourceReadException -> "Не удалось прочитать фотографию или файл."
                                else -> error.message?.takeIf(String::isNotBlank) ?: "Не удалось создать архив экспорта."
                            }
                            Toast.makeText(context, if (deleted) "$message Созданный документ удалён."
                            else "$message Частичный документ не удалось удалить; удали его вручную.", Toast.LENGTH_LONG).show()
                        }
                    } finally {
                        confirmedExport = null
                        gate.complete(claimedToken)
                    }
                }
            }
        }
    }

    val handle = LocalExportActions(
        isBusy = gate.isActive,
        submit = { request ->
            val token = gate.begin(request)
            if (token == null) {
                false
            } else {
                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    try {
                        val record = withContext(Dispatchers.IO) { prepare(request) }
                        require(record.module == request.module && record.recordType == request.recordType && record.recordId == request.recordId) {
                            "Подготовлена не та запись; экспорт остановлен."
                        }
                        pendingConfirmation = PendingPrivacyConfirmation(
                            token = token,
                            request = request,
                            record = record,
                            summaryLines = privacySummaryLines(record)
                        )
                    } catch (cancelled: CancellationException) {
                        gate.complete(token)
                        throw cancelled
                    } catch (error: Exception) {
                        gate.complete(token)
                        Toast.makeText(context, error.message?.takeIf(String::isNotBlank) ?: "Не удалось подготовить экспорт.", Toast.LENGTH_LONG).show()
                    }
                }
                true
            }
        }
    )

    val cancelConfirmation: (PendingPrivacyConfirmation) -> Unit = { confirmation ->
        if (gate.cancelConfirmation(confirmation.token)) pendingConfirmation = null
    }
    val continueExport: (PendingPrivacyConfirmation) -> Unit = { confirmation ->
        if (gate.acceptConfirmation(confirmation.token)) {
            pendingConfirmation = null
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                var pickerLaunched = false
                try {
                    val prepared = withContext(Dispatchers.IO) { DikoraExportFormat.prepare(confirmation.record) }
                    currentCoroutineContext().ensureActive()
                    confirmedExport = ConfirmedExport(confirmation.token, prepared)
                    val launched = launchSafAfterConfirmation(gate, confirmation.token) {
                        createDocument.launch("${DikoraExportFormat.safeFileName(confirmation.request.suggestedFileName)}.dikora.zip")
                    }
                    check(launched) { "Запрос экспорта больше не активен." }
                    pickerLaunched = true
                } catch (cancelled: CancellationException) {
                    confirmedExport = null
                    gate.complete(confirmation.token)
                    throw cancelled
                } catch (error: Exception) {
                    confirmedExport = null
                    gate.complete(confirmation.token)
                    Toast.makeText(context, error.message?.takeIf(String::isNotBlank) ?: "Не удалось открыть выбор места сохранения.", Toast.LENGTH_LONG).show()
                } finally {
                    if (!pickerLaunched) {
                        confirmedExport = null
                        gate.complete(confirmation.token)
                    }
                }
            }
        }
    }

    CompositionLocalProvider(LocalExportActionsLocal provides handle) {
        content()
        pendingConfirmation?.let { confirmation ->
            AlertDialog(
                onDismissRequest = { cancelConfirmation(confirmation) },
                title = { Text("Перед экспортом") },
                text = {
                    Text(
                        EXPORT_PRIVACY_WARNING + "\n\nСостав выбранного экспорта:\n" +
                            confirmation.summaryLines.joinToString("\n") { "• $it" }
                    )
                },
                confirmButton = {
                    TextButton(onClick = { continueExport(confirmation) }) { Text(EXPORT_CONFIRM_BUTTON) }
                },
                dismissButton = {
                    TextButton(onClick = { cancelConfirmation(confirmation) }) { Text(EXPORT_CANCEL_BUTTON) }
                }
            )
        }
    }
}

internal fun privacySummaryLines(record: DikoraExportRecord): List<String> {
    val root = JSONObject(record.json)
    fun hasText(key: String): Boolean = root.optString(key).isNotBlank()
    fun hasValue(key: String): Boolean {
        val value = root.opt(key)
        return value != null && value != JSONObject.NULL && (value !is String || value.isNotBlank())
    }
    val photos = "Фотографии: ${record.attachments.size}"
    return when (record.module) {
        "JOURNAL" -> {
            val outing = root.getJSONObject("outing")
            val events = root.getJSONArray("events")
            val gear = root.opt("gearSnapshot")
            listOf(
                "Выезд: ${outing.optString("title")}",
                "События: ${events.length()}",
                photos,
                "Исторический снимок снаряжения: ${if (gear != null && gear != JSONObject.NULL) "есть" else "нет"}"
            )
        }
        "MAP" -> listOf(
            "Место: ${root.optString("name")}",
            "Точные координаты: ${if (hasValue("latitude") || hasValue("longitude")) "будут включены" else "не сохранены в этой записи"}",
            "Заметки: ${if (hasText("description")) "есть" else "нет"}",
            photos
        )
        "GEAR" -> listOf(
            "Комплект: ${root.optString("name")}",
            "Связанные предметы: ${root.getJSONArray("items").length()}",
            photos
        )
        "PLANNER" -> {
            val checklist = root.getJSONArray("checklist")
            val kits = root.getJSONArray("gearKitIds")
            val outings = root.getJSONArray("linkedOutingIds")
            val tasks = (0 until checklist.length()).count { checklist.optJSONObject(it)?.optString("kind") == "TASK" }
            val requiredItems = (0 until checklist.length()).count { checklist.optJSONObject(it)?.optString("kind") == "REQUIRED_ITEM" }
            listOf(
                "План: ${root.optString("title")}",
                "Задачи: $tasks",
                "Пункты чек-листа/обязательные вещи: $requiredItems",
                "Связанные ID: место ${if (hasValue("placeId")) "1" else "0"}, комплектов ${kits.length()}, выездов ${outings.length()}"
            )
        }
        "KNOWLEDGE" -> listOf(
            "Личная заметка: ${if (hasText("note")) "есть" else "нет"}",
            "Избранное: ${if (root.optBoolean("isFavorite")) "да" else "нет"}",
            "Пользовательские данные статьи: офлайн-сохранение ${if (root.optBoolean("isSavedOffline")) "включено" else "выключено"}, " +
                "история просмотра ${if (hasValue("lastViewedAt")) "есть" else "отсутствует"}"
        )
        "SAFETY" -> {
            val participants = hasText("participants")
            val trustedContact = hasText("trustedContact")
            listOf(
                "План безопасности: ${root.optString("title")}",
                "Контактные данные в выбранном плане: участники ${if (participants) "указаны" else "не указаны"}, " +
                    "доверенный контакт ${if (trustedContact) "указан" else "не указан"}",
                "Заметки плана: ${if (hasText("notes")) "есть" else "нет"}"
            )
        }
        else -> error("Состав экспорта для модуля ${record.module} не описан.")
    }
}

internal fun deleteCurrentDocument(context: Context, uri: Uri): Boolean = try {
    DocumentsContract.deleteDocument(context.contentResolver, uri)
} catch (_: Exception) {
    false
}
