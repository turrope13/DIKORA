package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.unit.dp
import ru.dikora.app.ui.theme.DikoraTokens
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Modifier
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextDecoration
import ru.dikora.app.data.planner.PlannerChecklistEntry

@Composable
internal fun PlannerChecklistRow(
    entry: PlannerChecklistEntry,
    disabled: Boolean,
    onToggle: (PlannerChecklistEntry, Boolean) -> Unit,
    onEdit: (PlannerChecklistEntry) -> Unit,
    onDelete: (PlannerChecklistEntry) -> Unit
) {
    Surface(shape = DikoraTokens.controlRadius, color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
    Row(Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = entry.isCompleted, enabled = !disabled, onCheckedChange = { onToggle(entry, it) })
        Column(Modifier.weight(1f)) {
            Text(entry.title, style = MaterialTheme.typography.bodyMedium, textDecoration = if (entry.isCompleted) TextDecoration.LineThrough else null)
            Text(if (entry.isCompleted) "Выполнено" else "Нужно выполнить", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = { onEdit(entry) }, enabled = !disabled) { Icon(Icons.Rounded.Edit, "Изменить пункт") }
        IconButton(onClick = { onDelete(entry) }, enabled = !disabled) { Icon(Icons.Rounded.DeleteOutline, "Удалить пункт", tint = MaterialTheme.colorScheme.error) }
    }
    }
}
