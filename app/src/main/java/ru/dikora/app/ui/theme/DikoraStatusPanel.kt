package ru.dikora.app.ui.theme

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

enum class DikoraStatusTone { POSITIVE, ATTENTION, NEUTRAL, ERROR }

@Composable
fun DikoraStatusPanel(title: String, subtitle: String, tone: DikoraStatusTone, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val (background, foreground) = when (tone) {
        DikoraStatusTone.POSITIVE -> colors.primaryContainer to colors.onPrimaryContainer
        DikoraStatusTone.ATTENTION -> colors.tertiaryContainer to colors.onTertiaryContainer
        DikoraStatusTone.NEUTRAL -> colors.surfaceVariant to colors.onSurfaceVariant
        DikoraStatusTone.ERROR -> colors.errorContainer to colors.onErrorContainer
    }
    Surface(modifier = modifier.fillMaxWidth(), shape = DikoraTokens.cardRadius, color = background, contentColor = foreground) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
