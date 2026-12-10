package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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
    var draftNames by rememberSaveable { mutableStateOf<String?>(null) }
    val draft = draftNames?.let { raw -> raw.split(",").mapNotNull { name -> WorkspaceShortcut.entries.firstOrNull { it.name == name } }.distinct().take(6) }
    fun updateDraft(values: List<WorkspaceShortcut>?) { draftNames = values?.joinToString(",") { it.name } }
    var density by remember { mutableStateOf(WorkspaceDensity.STANDARD) }
    var draftDensityName by rememberSaveable { mutableStateOf(WorkspaceDensity.STANDARD.name) }
    val draftDensity = decodeWorkspaceDensity(draftDensityName)
    var ready by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    LaunchedEffect(store) {
        try { val loaded = withContext(Dispatchers.IO) { store.loadSettings() }; selected = loaded.first; density = loaded.second; ready = true }
        catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { error = true }
    }
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
      val columns = workspaceShortcutColumns(maxWidth.value, fontScale, density)
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        selected.chunked(columns).forEach { group ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            group.forEach { shortcut ->
                OutlinedButton(onClick = { onOpen(shortcut) }, modifier = Modifier.weight(1f).heightIn(min = density.minimumHeight.dp)) { Text(shortcut.label) }
            }
            repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
          }
        }
      }
    }
    TextButton(onClick = { updateDraft(selected); draftDensityName = density.name; error = false }, enabled = ready && !saving) { Text("Настроить инструменты") }
    if (error) Text("Не удалось прочитать или сохранить настройки.", color = MaterialTheme.colorScheme.error)
    draft?.let { values ->
        AlertDialog(onDismissRequest = { if (!saving) updateDraft(null) }, title = { Text("Мои инструменты") },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    Text("Размер кнопок", style = MaterialTheme.typography.titleSmall)
                    WorkspaceDensity.entries.forEach { option ->
                        Row {
                            RadioButton(selected = draftDensity == option, onClick = { draftDensityName = option.name }, enabled = !saving)
                            Text(option.label, modifier = Modifier.padding(top = 12.dp))
                        }
                    }
                    HorizontalDivider()
                    Text("Готовые профили", style = MaterialTheme.typography.titleSmall)
                    WorkspacePreset.entries.forEach { preset ->
                        TextButton(onClick = { updateDraft(preset.shortcuts) }, enabled = !saving, modifier = Modifier.fillMaxWidth()) {
                            Text(preset.label + if (values == preset.shortcuts) " ✓" else "")
                        }
                    }
                    HorizontalDivider()
                    if (error) Text("Не удалось сохранить настройки.", color = MaterialTheme.colorScheme.error)
                    Text("Порядок на главной", style = MaterialTheme.typography.titleSmall)
                    values.forEachIndexed { index, shortcut ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Text("${index + 1}. ${shortcut.label}", modifier = Modifier.weight(1f))
                            TextButton(onClick = { updateDraft(moveWorkspaceShortcut(values, index, -1)) }, enabled = !saving && index > 0) { Text("Выше") }
                            TextButton(onClick = { updateDraft(moveWorkspaceShortcut(values, index, 1)) }, enabled = !saving && index < values.lastIndex) { Text("Ниже") }
                        }
                    }
                    HorizontalDivider()
                    Text("Выберите от 1 до 6 инструментов")
                    WorkspaceShortcut.entries.forEach { shortcut ->
                        Row {
                            Checkbox(checked = shortcut in values, enabled = !saving && (shortcut in values || values.size < 6), onCheckedChange = { checked ->
                                updateDraft(if (checked) values + shortcut else values - shortcut)
                            })
                            Text(shortcut.label, modifier = Modifier.padding(top = 12.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = ready && values.isNotEmpty() && !saving, onClick = {
                    val densityToSave = draftDensity
                    saving = true
                    scope.launch {
                        try {
                            if (withContext(Dispatchers.IO) { store.save(values, densityToSave) }) { selected = values; density = densityToSave; updateDraft(null); error = false }
                            else error = true
                        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                        catch (e: Exception) { error = true }
                        finally { saving = false }
                    }
                }) { Text("Сохранить") }
            },
            dismissButton = { TextButton(enabled = !saving, onClick = { updateDraft(null) }) { Text("Отмена") } }
        )
    }
}
