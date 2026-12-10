package ru.dikora.app.ui.components

import android.widget.Toast
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import ru.dikora.app.data.export.LocalExportRequest

/** A row submits only a locator; SAF launch/result handling belongs to the application-root coordinator. */
@Composable
fun LocalExportButton(request: LocalExportRequest) {
    val coordinator = LocalExportActionsLocal.current
    val context = LocalContext.current
    OutlinedButton(
        enabled = !coordinator.isBusy,
        onClick = {
            if (!coordinator.submit(request)) {
                Toast.makeText(context, "Другой экспорт уже выполняется.", Toast.LENGTH_SHORT).show()
            }
        }
    ) { Text(if (coordinator.isBusy) "Экспорт выполняется…" else "Экспортировать") }
}

internal data class LocalExportActions(
    val isBusy: Boolean,
    val submit: (LocalExportRequest) -> Boolean
)

internal val LocalExportActionsLocal = staticCompositionLocalOf<LocalExportActions> {
    LocalExportActions(
        isBusy = false,
        submit = { false }
    )
}
