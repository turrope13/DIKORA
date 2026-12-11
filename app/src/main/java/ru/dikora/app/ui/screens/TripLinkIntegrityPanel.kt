package ru.dikora.app.ui.screens

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.dikora.app.data.core.TripLinkIntegrity
import ru.dikora.app.data.core.inspectLocalTripLinks

@Composable
internal fun TripLinkIntegrityPanel(context: Context, refresh: Int) {
    var report by remember(context) { mutableStateOf<Result<TripLinkIntegrity>?>(null) }
    LaunchedEffect(context, refresh) {
        report = null
        report = withContext(Dispatchers.IO) { inspectLocalTripLinks(context) }
    }
    Text("Межмодульные связи экспедиций", style = MaterialTheme.typography.titleSmall)
    val current = report
    val data = current?.getOrNull()
    when {
        current == null -> Text("Проверка…")
        data == null -> Text("Хранилище связей недоступно. Записи не изменены.", color = MaterialTheme.colorScheme.error)
        else -> {
            fun format(count: Int?) = count?.toString() ?: "Не проверено"
            Text("Связей: ${data.links}")
            Text("Без экспедиции: ${format(data.missingOwners)} · неоднозначные: ${format(data.ambiguousOwners)}")
            Text("Без плана безопасности: ${format(data.missingSafetyTargets)} · неоднозначные: ${format(data.ambiguousSafetyTargets)}")
            Text("Без статьи: ${format(data.missingKnowledgeTargets)} · неоднозначные: ${format(data.ambiguousKnowledgeTargets)}")
            Text("Архивные или снятые статьи: ${format(data.inactiveKnowledgeTargets)}")
            Text("Повторы связей: ${data.duplicateLinks} · несколько планов безопасности на экспедицию: ${data.conflictingSafetyOwners}")
            if (data.sharedSafetyTargets > 0) Text("Планы безопасности, связанные с несколькими экспедициями: ${data.sharedSafetyTargets}. Проверьте, намеренно ли созданы эти связи.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (data.invalidIdentityLinks > 0) Text("Связи с пустым ID: ${data.invalidIdentityLinks}", color = MaterialTheme.colorScheme.error)
            if (listOf(data.missingOwners, data.missingSafetyTargets, data.missingKnowledgeTargets,
                    data.inactiveKnowledgeTargets).any { it == null }) {
                Text("Проверка неполная: не все источники доступны.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("Только диагностика. Отсутствие источника не считается потерей записи; связи автоматически не удаляются.", style = MaterialTheme.typography.bodySmall)
        }
    }
}
