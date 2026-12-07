package ru.dikora.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object DikoraPalette {
    val ForestGreen = Color(0xFF123D2B)
    val NatureGreen = Color(0xFF367B35)
    val LimeAccent = Color(0xFFA3CC35)
    val WarmIvory = Color(0xFFF1EEDD)
    val DeepInk = Color(0xFF18221C)
    val DarkBackground = Color(0xFF101813)
    val DarkSurface = Color(0xFF17251E)
    val LightSurface = Color(0xFFFAF9F3)
    val LightBorder = Color(0xFFBBC3B8)
    val MutedGreen = Color(0xFF586258)
    val LandscapeSky = Color(0xFF567B76)
    val LandscapeHorizon = Color(0xFFB5B998)
    val LandscapeSun = Color(0xFFE6D49A)
    val LandscapeRidge = Color(0xFF6B816B)
    val LandscapeForest = Color(0xFF294F3C)
    val OverlayInk = Color(0xFF001B12)
    val SoftIvory = Color(0xFFE7EEE5)
    val MistGreen = Color(0xFFB9CCAA)
}

object DikoraTokens {
    val pageGutter = 20.dp
    val pageGutterCompact = 16.dp
    val headerGutter = 12.dp
    val spaceTight = 4.dp
    val spaceSmall = 8.dp
    val spaceMedium = 16.dp
    val spaceLarge = 24.dp
    val spaceXLarge = 32.dp
    val controlHeight = 52.dp
    val heroMinimumHeight = 250.dp
    val touchTarget = 48.dp
    val iconSmall = 18.dp
    val iconMedium = 24.dp
    val cardRadius = RoundedCornerShape(20.dp)
    val cardRadiusLarge = RoundedCornerShape(26.dp)
    val controlRadius = RoundedCornerShape(14.dp)
    val subtleRadius = RoundedCornerShape(12.dp)
    val heroRadius = RoundedCornerShape(30.dp)
    val pillRadius = CircleShape
}

@Composable
fun DikoraModuleHeader(title: String, subtitle: String, icon: ImageVector, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = DikoraTokens.headerGutter, vertical = DikoraTokens.spaceSmall),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(DikoraTokens.touchTarget)) {
            Icon(Icons.Rounded.ArrowBack, contentDescription = "Назад")
        }
        Column(Modifier.weight(1f).padding(start = DikoraTokens.spaceTight)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.7.sp)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(DikoraTokens.iconMedium))
    }
}

@Composable
fun DikoraPageHeading(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(top = DikoraTokens.spaceLarge, bottom = DikoraTokens.spaceMedium)) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun DikoraSectionHeading(title: String, caption: String = "", modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (caption.isNotBlank()) {
            Spacer(Modifier.size(DikoraTokens.spaceSmall))
            Text(caption, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun DikoraInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    singleLine: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 5,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        keyboardOptions = keyboardOptions,
        leadingIcon = leadingIcon,
        label = { Text(label) },
        shape = DikoraTokens.controlRadius
    )
}

@Composable
fun DikoraSearchField(value: String, onValueChange: (String) -> Unit, label: String, modifier: Modifier = Modifier) {
    DikoraInputField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        modifier = modifier,
        singleLine = true,
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Поиск") }
    )
}

@Composable
fun DikoraPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    content: @Composable RowScope.() -> Unit
) {
    Button(onClick, modifier.heightIn(min = DikoraTokens.controlHeight), enabled = enabled, colors = colors, shape = DikoraTokens.controlRadius, content = content)
}

@Composable
fun DikoraSecondaryButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    OutlinedButton(onClick, modifier.heightIn(min = DikoraTokens.controlHeight), enabled = enabled, shape = DikoraTokens.controlRadius, content = content)
}

@Composable
fun DikoraDestructiveButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    Button(
        onClick,
        modifier.heightIn(min = DikoraTokens.controlHeight),
        enabled = enabled,
        shape = DikoraTokens.controlRadius,
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
        content = content
    )
}

@Composable
fun DikoraConfirmationDialog(title: String, message: String, confirmLabel: String, destructive: Boolean = false, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            if (destructive) DikoraDestructiveButton(onClick = onConfirm) { Text(confirmLabel) }
            else TextButton(onClick = onConfirm) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
fun DikoraEmptyState(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier) {
    DikoraCard(modifier) {
        Column(Modifier.fillMaxWidth().padding(DikoraTokens.spaceLarge), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(56.dp).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.pillRadius), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.size(DikoraTokens.spaceSmall))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(body, modifier = Modifier.padding(top = DikoraTokens.spaceTight), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun DikoraLoadingState(label: String = "Загружаем…", modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(DikoraTokens.spaceLarge), horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(modifier = Modifier.size(DikoraTokens.iconMedium), strokeWidth = 2.dp)
        Spacer(Modifier.size(DikoraTokens.spaceSmall))
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun DikoraErrorState(message: String, retryLabel: String = "Повторить", onRetry: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    DikoraCard(modifier) {
        Column(Modifier.fillMaxWidth().padding(DikoraTokens.spaceMedium)) {
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            if (onRetry != null) TextButton(onClick = onRetry) { Text(retryLabel) }
        }
    }
}

@Composable
fun DikoraCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = modifier, shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), content = content)
}

@Composable
fun DikoraClickableCard(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(onClick = onClick, modifier = modifier.heightIn(min = DikoraTokens.touchTarget), shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), content = content)
}
