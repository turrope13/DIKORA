package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.core.*

@Composable
fun WorkspaceShortcutPanel(onOpen: (WorkspaceShortcut) -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { WorkspaceShortcutStore(context) }
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf(defaultWorkspaceShortcuts) }
    var draft by remember { mutableStateOf<List<WorkspaceShortcut>?>(null) }
    var ready by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    LaunchedEffect(store) {
        try { selected = withContext(Dispatchers.IO) { store.load() }; ready = true }
        catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { error = true }
    }
    val columns = if (androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.3f) 1 else 2
    selected.chunked(columns).forEach { group ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            group.forEach { shortcut ->
                OutlinedButton(onClick = { onOpen(shortcut) }, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) { Text(shortcut.label) }
            }
            if (columns == 2 && group.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    TextButton(onClick = { draft = selected; error = false }, enabled = ready && !saving) { Text("Настроить инструменты") }
    if (error) Text("Не удалось прочитать или сохранить настройки.", color = MaterialTheme.colorScheme.error)
    draft?.let { values ->
        AlertDialog(onDismissRequest = { if (!saving) draft = null }, title = { Text("Мои инструменты") },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    Text("Готовые профили", style = MaterialTheme.typography.titleSmall)
                    WorkspacePreset.entries.forEach { preset ->
                        TextButton(onClick = { draft = preset.shortcuts }, enabled = !saving, modifier = Modifier.fillMaxWidth()) {
                            Text(preset.label + if (values == preset.shortcuts) " ✓" else "")
                        }
                    }
                    HorizontalDivider()
                    if (error) Text("Не удалось сохранить настройки.", color = MaterialTheme.colorScheme.error)
                    Text("Выберите от 1 до 6 инструментов")
                    WorkspaceShortcut.entries.forEach { shortcut ->
                        Row {
                            Checkbox(checked = shortcut in values, enabled = !saving && (shortcut in values || values.size < 6), onCheckedChange = { checked ->
                                draft = if (checked) values + shortcut else values - shortcut
                            })
                            Text(shortcut.label, modifier = Modifier.padding(top = 12.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = values.isNotEmpty() && !saving, onClick = {
                    saving = true
                    scope.launch {
                        try {
                            if (withContext(Dispatchers.IO) { store.save(values) }) { selected = values; draft = null; error = false }
                            else error = true
                        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                        catch (e: Exception) { error = true }
                        finally { saving = false }
                    }
                }) { Text("Сохранить") }
            },
            dismissButton = { TextButton(enabled = !saving, onClick = { draft = null }) { Text("Отмена") } }
        )
    }
}
