package ru.dikora.app.ui.theme

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Error
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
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
    val icon = when (tone) {
        DikoraStatusTone.POSITIVE -> Icons.Filled.CheckCircle
        DikoraStatusTone.ATTENTION -> Icons.Filled.Warning
        DikoraStatusTone.NEUTRAL -> Icons.Filled.Info
        DikoraStatusTone.ERROR -> Icons.Filled.Error
    }
    val statusLabel = when (tone) {
        DikoraStatusTone.POSITIVE -> "Готово"
        DikoraStatusTone.ATTENTION -> "Требует внимания"
        DikoraStatusTone.NEUTRAL -> "Информация"
        DikoraStatusTone.ERROR -> "Ошибка"
    }
    val fontScale = LocalDensity.current.fontScale
    val statusModifier = if (tone == DikoraStatusTone.ERROR || tone == DikoraStatusTone.ATTENTION)
        modifier.semantics { liveRegion = LiveRegionMode.Polite } else modifier
    Surface(modifier = statusModifier.fillMaxWidth(), shape = DikoraTokens.cardRadius, color = background, contentColor = foreground) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(14.dp)) {
            if (preferStackedStatusPanel(maxWidth.value, fontScale)) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
                    StatusPanelText(title, statusLabel, subtitle, Modifier.fillMaxWidth())
                }
            } else {
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
                    StatusPanelText(title, statusLabel, subtitle, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun StatusPanelText(title: String, statusLabel: String, subtitle: String, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(statusLabel, style = MaterialTheme.typography.labelMedium)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium)
    }
}
