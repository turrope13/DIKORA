package ru.dikora.app.ui.theme

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object DikoraPalette {
    val ForestGreen = Color(0xFF123D2B)
    val NatureGreen = Color(0xFF367B35)
    val LimeAccent = Color(0xFFA3CC35)
    val WarmIvory = Color(0xFFF1EEDD)
    val DeepInk = Color(0xFF141F18)
    val DarkBackground = Color(0xFF0E1712)
    val DarkSurface = Color(0xFF16231B)
    val DarkElevatedSurface = Color(0xFF1E2F25)
    val DarkSurfaceVariant = Color(0xFF273C30)
    val LightSurface = Color(0xFFFAF9F4)
    val LightElevatedSurface = Color(0xFFFFFFFF)
    val LightBorder = Color(0xFFC4CDC0)
    val MutedGreen = Color(0xFF4A5A4D)
    val LandscapeSky = Color(0xFF567B76)
    val LandscapeHorizon = Color(0xFFB5B998)
    val LandscapeSun = Color(0xFFE6D49A)
    val LandscapeRidge = Color(0xFF6B816B)
    val LandscapeForest = Color(0xFF294F3C)
    val OverlayInk = Color(0xFF001B12)
    val SoftIvory = Color(0xFFE8EFE5)
    val MistGreen = Color(0xFFB5C9A8)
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

// ==========================================
// UNIFIED DESIGN SYSTEM (STAGE 38)
// ==========================================

@Composable
fun AppHeader(title: String, subtitle: String, icon: ImageVector, onBack: () -> Unit, modifier: Modifier = Modifier) =
    DikoraModuleHeader(title, subtitle, icon, onBack, modifier)

@Composable
fun PageHeader(title: String, subtitle: String, modifier: Modifier = Modifier) =
    DikoraPageHeading(title, subtitle, modifier)

@Composable
fun SectionHeader(title: String, caption: String = "", modifier: Modifier = Modifier) =
    DikoraSectionHeading(title, caption, modifier)

@Composable
fun PrimaryButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) =
    DikoraPrimaryButton(onClick, modifier, enabled, content = content)

@Composable
fun SecondaryButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) =
    DikoraSecondaryButton(onClick, modifier, enabled, content = content)

@Composable
fun SearchField(value: String, onValueChange: (String) -> Unit, label: String = "Поиск", modifier: Modifier = Modifier) =
    DikoraSearchField(value, onValueChange, label, modifier)

@Composable
fun EmptyState(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier) =
    DikoraEmptyState(icon, title, body, modifier)

@Composable
fun LoadingState(label: String = "Загружаем…", modifier: Modifier = Modifier) =
    DikoraLoadingState(label, modifier)

@Composable
fun ErrorState(message: String, retryLabel: String = "Повторить", onRetry: (() -> Unit)? = null, modifier: Modifier = Modifier) =
    DikoraErrorState(message, retryLabel, onRetry, modifier)

@Composable
fun ConfirmationDialog(title: String, message: String, confirmLabel: String, destructive: Boolean = false, onConfirm: () -> Unit, onDismiss: () -> Unit) =
    DikoraConfirmationDialog(title, message, confirmLabel, destructive, onConfirm, onDismiss)

@Composable
fun ModuleCard(
    title: String,
    subtitle: String,
    moduleTag: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    DikoraClickableCard(onClick = onClick, modifier = modifier) {
        Row(Modifier.fillMaxWidth().padding(DikoraTokens.spaceMedium), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            }
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.width(8.dp))
                    Surface(shape = RoundedCornerShape(4.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)) {
                        Text(moduleTag, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun DetailCard(
    title: String,
    subtitle: String = "",
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    DikoraCard(modifier = modifier) {
        Column(Modifier.fillMaxWidth().padding(DikoraTokens.spaceMedium)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (subtitle.isNotBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
            }
            content()
        }
    }
}

object DikoraAssetBitmapCache {
    private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    fun get(path: String): Bitmap? = synchronized(cache) { cache.get(path) }
    fun put(path: String, bitmap: Bitmap) { synchronized(cache) { cache.put(path, bitmap) } }
    fun clear() { synchronized(cache) { cache.evictAll() } }
}

@Composable
fun DikoraAssetImage(
    assetPath: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    shape: androidx.compose.ui.graphics.Shape = DikoraTokens.cardRadius,
    fallbackIcon: ImageVector? = null
) {
    val context = LocalContext.current
    val cachedBitmap = remember(assetPath) { DikoraAssetBitmapCache.get(assetPath) }
    val bitmap by produceState<Bitmap?>(initialValue = cachedBitmap, key1 = assetPath) {
        if (cachedBitmap != null) {
            value = cachedBitmap
            return@produceState
        }
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open(assetPath).use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }.getOrNull()
        }
        if (loaded != null) {
            DikoraAssetBitmapCache.put(assetPath, loaded)
        }
        value = loaded
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap!!.asImageBitmap(),
            contentDescription = contentDescription,
            modifier = modifier.clip(shape),
            contentScale = contentScale
        )
    } else if (fallbackIcon != null) {
        Box(
            modifier = modifier
                .clip(shape)
                .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                fallbackIcon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(DikoraTokens.iconMedium)
            )
        }
    } else {
        Box(
            modifier = modifier
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
        )
    }
}

// ==========================================
// UNIFIED EXTENDED SYSTEM (STAGE 43)
// ==========================================

enum class StatusBadgeTone {
    ACTIVE,
    PAUSED,
    COMPLETED,
    WARNING,
    ERROR
}

@Composable
fun StatusBadge(
    text: String,
    tone: StatusBadgeTone,
    modifier: Modifier = Modifier
) {
    val (containerColor, contentColor) = when (tone) {
        StatusBadgeTone.ACTIVE -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        StatusBadgeTone.PAUSED -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        StatusBadgeTone.COMPLETED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        StatusBadgeTone.WARNING -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.22f) to MaterialTheme.colorScheme.onBackground
        StatusBadgeTone.ERROR -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    StatusBadge(text = text, modifier = modifier, containerColor = containerColor, contentColor = contentColor)
}

@Composable
fun StatusBadge(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
    contentColor: Color = MaterialTheme.colorScheme.primary
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = containerColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun SectionDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = DikoraTokens.spaceSmall)
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
    )
}

@Composable
fun FormField(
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
) = DikoraInputField(
    value = value,
    onValueChange = onValueChange,
    label = label,
    modifier = modifier,
    enabled = enabled,
    singleLine = singleLine,
    minLines = minLines,
    maxLines = maxLines,
    keyboardOptions = keyboardOptions,
    leadingIcon = leadingIcon
)

@Composable
fun ActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Boolean = false
) {
    DikoraClickableCard(
        onClick = onClick,
        modifier = modifier
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(DikoraTokens.spaceMedium),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(44.dp)
                    .background(
                        if (accent) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                        else MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f),
                        DikoraTokens.controlRadius
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(
                Modifier
                    .padding(start = 12.dp)
                    .weight(1f)
            ) {
                Text(
                    title,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        subtitle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                Icons.Rounded.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun ActionCard(
    modifier: Modifier,
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    ActionCard(title = title, subtitle = subtitle, icon = icon, onClick = onClick, modifier = modifier)
}

@Composable
fun PhotoCard(
    photoFile: File? = null,
    assetPath: String? = null,
    title: String? = null,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        shape = DikoraTokens.cardRadius,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
    ) {
        Column {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            ) {
                if (assetPath != null) {
                    DikoraAssetImage(
                        assetPath = assetPath,
                        contentDescription = title,
                        modifier = Modifier.matchParentSize(),
                        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                    )
                } else if (photoFile != null && photoFile.exists()) {
                    val bitmap = remember(photoFile.absolutePath) {
                        runCatching { BitmapFactory.decodeFile(photoFile.absolutePath) }.getOrNull()
                    }
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = title,
                            modifier = Modifier.matchParentSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                } else {
                    Box(
                        Modifier
                            .matchParentSize()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.PhotoCamera,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }
            if (!title.isNullOrBlank() || !subtitle.isNullOrBlank()) {
                Column(Modifier.padding(DikoraTokens.spaceMedium)) {
                    if (!title.isNullOrBlank()) {
                        Text(
                            title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!subtitle.isNullOrBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DikoraFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = label,
        modifier = modifier,
        enabled = enabled,
        leadingIcon = leadingIcon,
        shape = DikoraTokens.controlRadius,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
            containerColor = MaterialTheme.colorScheme.surface,
            labelColor = MaterialTheme.colorScheme.onSurface,
            iconColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    )
}


