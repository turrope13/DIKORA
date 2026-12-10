package ru.dikora.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.community.*

@Composable
internal fun CommunityTextShareDialog(draft: CommunityDraft, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var text by remember(draft) { mutableStateOf(communityTextShare(draft).orEmpty()) }
    var reviewed by remember(draft) { mutableStateOf(false) }
    var error by remember(draft) { mutableStateOf(false) }
    val warnings = remember(text) { communityShareWarnings(text) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Проверить текст для обмена") },
        text = {
            Column(Modifier.heightIn(max = 500.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Будет передан только текст ниже. Фотографии, профиль, регион, теги и связи записей автоматически не добавляются. Текст может содержать личные сведения. Изменения здесь не сохраняются в черновик.", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(text, { text = it; reviewed = false; error = false },
                    modifier = Modifier.fillMaxWidth(), label = { Text("Текст для передачи") }, minLines = 4)
                warnings.forEach { warning ->
                    Text(when (warning) {
                        ShareTextWarning.COORDINATES -> "Возможные координаты в тексте"
                        ShareTextWarning.CONTACT -> "Возможные контактные данные"
                        ShareTextWarning.LINK -> "В тексте присутствует ссылка"
                    }, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Text("Автоматическая проверка может пропустить чувствительные сведения. Дальнейшая обработка текста зависит от выбранного приложения.", style = MaterialTheme.typography.bodySmall)
                Row {
                    Checkbox(checked = reviewed, onCheckedChange = { reviewed = it })
                    Text("Я проверил именно этот текст и согласен передать его.", modifier = Modifier.weight(1f).padding(top = 12.dp))
                }
                if (error) Text("Не удалось открыть меню обмена.", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(enabled = reviewed && text.isNotBlank() && text.length <= 50_000, onClick = {
                try {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                    context.startActivity(Intent.createChooser(send, "Поделиться текстом"))
                    onDismiss()
                } catch (_: Exception) { error = true }
            }) { Text("Выбрать приложение") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } })
}
