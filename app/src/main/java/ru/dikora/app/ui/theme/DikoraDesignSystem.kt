package ru.dikora.app.ui.theme

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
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
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object DikoraPalette {
    val ForestGreen = Color(0xFF1F3D2E) // Reference primary deep pine green (#1E3A2B / #243927)
    val NatureGreen = Color(0xFF3B7057)
    val LimeAccent = Color(0xFFB8D3C0)
    val LakeBlue = Color(0xFF144B6B)
    val Sand = Color(0xFFD9C9B0)
    val Copper = Color(0xFFB86A3E)
    val WarmIvory = Color(0xFFF7F5EF) // Reference screen background (#F4F0E8)
    val PaleSage = Color(0xFFE2ECE0) // Reference module quick access background (#E2ECE0)
    val SageBadge = Color(0xFFCFDFBD) // Reference days status badge (#CFDFBD)
    val DarkQuickAction = Color(0xFF28462D) // Reference quick action tile (#28462D)
    val DeepInk = Color(0xFF17261F) // Reference headline text (#1E201F)
    val DarkBackground = Color(0xFF0E1712)
    val DarkSurface = Color(0xFF16231B)
    val DarkElevatedSurface = Color(0xFF1E2F25)
    val DarkSurfaceVariant = Color(0xFF273C30)
    val LightSurface = Color(0xFFFFFFFF)
    val LightElevatedSurface = Color(0xFFFFFFFF)
    val LightBorder = Color(0xFFE0D9CD)
    val MutedGreen = Color(0xFF4E6254)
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
    val pageGutter = 16.dp
    val pageGutterCompact = 12.dp
    val headerGutter = 16.dp
    val spaceTight = 4.dp
    val spaceSmall = 8.dp
    val spaceMedium = 16.dp
    val spaceLarge = 24.dp
    val spaceXLarge = 32.dp
    val controlHeight = 56.dp
    val heroMinimumHeight = 192.dp
    val touchTarget = 48.dp
    val iconSmall = 18.dp
    val iconMedium = 24.dp
    val iconLarge = 28.dp
    val cardRadius = RoundedCornerShape(16.dp)
    val cardRadiusLarge = RoundedCornerShape(24.dp)
    val tileRadius = RoundedCornerShape(16.dp)
    val controlRadius = RoundedCornerShape(12.dp)
    val subtleRadius = RoundedCornerShape(12.dp)
    val heroRadius = RoundedCornerShape(24.dp)
    val pillRadius = CircleShape
}

@Composable
fun DikoraModuleHeader(title: String, subtitle: String, icon: ImageVector, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = DikoraTokens.headerGutter, vertical = DikoraTokens.spaceSmall),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(DikoraTokens.touchTarget)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад")
        }
        Column(Modifier.weight(1f).padding(start = DikoraTokens.spaceTight)) {
            Text(title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, letterSpacing = 0.sp)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (showDikoraDecorativeHeader(androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp, androidx.compose.ui.platform.LocalDensity.current.fontScale)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(DikoraTokens.iconMedium))
        }
    }
}

/** Compact photographic module header; controls remain outside the image. */
@Composable
fun DikoraExpeditionHeader(title: String, subtitle: String, icon: ImageVector, assetPath: String, onBack: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        DikoraModuleHeader(title, subtitle, icon, onBack)
        val configuration = androidx.compose.ui.platform.LocalConfiguration.current
        if (configuration.screenHeightDp >= 480 && showDikoraDecorativeHeader(configuration.screenWidthDp, androidx.compose.ui.platform.LocalDensity.current.fontScale)) {
        Box(Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutter, vertical = 6.dp).clip(RoundedCornerShape(20.dp))) {
            DikoraAssetImage(assetPath = assetPath, contentDescription = null,
                modifier = Modifier.fillMaxWidth().height(104.dp), shape = RoundedCornerShape(20.dp))
            Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(Color(0xF0173B2A), Color(0xB3173B2A)))))
            Row(Modifier.align(Alignment.CenterStart).padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DikoraNatureMark(Modifier.size(44.dp), Color.White)
                Text("DALVETER", style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 2.sp), fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
        }
    }
}

@Composable
fun DikoraScenicHeading(title: String, subtitle: String, assetPath: String, modifier: Modifier = Modifier) {
    val widthDp = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    if (!showDikoraDecorativeHeader(widthDp, fontScale)) {
        Column(modifier.fillMaxWidth().padding(vertical = DikoraTokens.spaceSmall),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    Box(modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).heightIn(min = 132.dp)) {
        DikoraAssetImage(assetPath, null, Modifier.matchParentSize(), shape = RoundedCornerShape(22.dp))
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(Color(0xF5102B1C), Color(0x99102B1C)))))
        Column(Modifier.align(Alignment.BottomStart).padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Color.White)
        }
    }
}

@Composable
fun DikoraPageHeading(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(top = DikoraTokens.spaceLarge, bottom = DikoraTokens.spaceMedium)) {
        Text(title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun DikoraSectionHeading(title: String, caption: String = "", modifier: Modifier = Modifier) {
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    BoxWithConstraints(modifier.fillMaxWidth()) {
        if (stackDikoraSection(maxWidth.value, fontScale)) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (caption.isNotBlank()) {
                    Text(caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(title, modifier = Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (caption.isNotBlank()) {
                    Spacer(Modifier.size(DikoraTokens.spaceSmall))
                    Text(caption, modifier = Modifier.weight(0.65f, fill = false), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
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
        modifier = modifier.fillMaxWidth().heightIn(min = adaptiveControlHeight()),
        enabled = enabled,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        keyboardOptions = keyboardOptions,
        leadingIcon = leadingIcon,
        label = { Text(label) },
        shape = DikoraTokens.controlRadius,
        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface
        )
    )
}

@Composable
fun DikoraSearchField(value: String, onValueChange: (String) -> Unit, label: String, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().heightIn(min = adaptiveControlHeight()),
        singleLine = true,
        label = { Text(label) },
        shape = DikoraTokens.controlRadius,
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        trailingIcon = if (value.isNotEmpty()) {
            { IconButton(onClick = { onValueChange("") }) {
                Icon(Icons.Rounded.Close, contentDescription = "Очистить поиск")
            } }
        } else null,
        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface
        )
    )
}

/** Keep shared controls comfortable when Android accessibility text is enlarged. */
@Composable
private fun adaptiveControlHeight(): Dp {
    val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    return dikoraControlHeightDp(scale).dp
}

@Composable
fun DikoraPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    content: @Composable RowScope.() -> Unit
) {
    Button(onClick, modifier.heightIn(min = adaptiveControlHeight()), enabled = enabled, colors = colors, shape = DikoraTokens.controlRadius, content = content)
}

@Composable
fun DikoraSecondaryButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    OutlinedButton(onClick, modifier.heightIn(min = adaptiveControlHeight()), enabled = enabled, shape = DikoraTokens.controlRadius, content = content)
}

@Composable
fun DikoraDestructiveButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    Button(
        onClick,
        modifier.heightIn(min = adaptiveControlHeight()),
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
        title = { Text(title, modifier = Modifier.semantics { heading() }) },
        text = { Text(message) },
        confirmButton = {
            if (destructive) DikoraDestructiveButton(onClick = onConfirm) { Text(confirmLabel) }
            else TextButton(onClick = onConfirm, modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)) { Text("Отмена") } }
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
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(body, modifier = Modifier.padding(top = DikoraTokens.spaceTight), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

/** Empty state with a decorative photograph and an optional next step. */
@Composable
fun DikoraIllustratedEmptyState(
    title: String,
    body: String,
    assetPath: String,
    fallbackIcon: ImageVector,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    DikoraCard(modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(DikoraTokens.spaceMedium),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val configuration = androidx.compose.ui.platform.LocalConfiguration.current
            if (configuration.screenHeightDp >= 480 && showDikoraDecorativeHeader(configuration.screenWidthDp, androidx.compose.ui.platform.LocalDensity.current.fontScale)) {
                DikoraAssetImage(assetPath = assetPath, contentDescription = null,
                    modifier = Modifier.fillMaxWidth().height(110.dp), shape = DikoraTokens.subtleRadius, fallbackIcon = fallbackIcon)
            } else {
                Icon(fallbackIcon, contentDescription = null, modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.size(DikoraTokens.spaceSmall))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(
                body,
                modifier = Modifier.padding(top = DikoraTokens.spaceTight),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (action != null) {
                Spacer(Modifier.size(DikoraTokens.spaceSmall))
                action()
            }
        }
    }
}

@Composable
fun DikoraLoadingState(modifier: Modifier = Modifier, label: String = "Загружаем…") {
    Column(modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }.padding(DikoraTokens.spaceLarge), horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(modifier = Modifier.size(DikoraTokens.iconMedium), strokeWidth = 2.dp)
        Spacer(Modifier.size(DikoraTokens.spaceSmall))
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
fun DikoraErrorState(message: String, modifier: Modifier = Modifier, retryLabel: String = "Повторить", onRetry: (() -> Unit)? = null) {
    Card(modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, shape = DikoraTokens.cardRadius,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Column(Modifier.fillMaxWidth().padding(DikoraTokens.spaceMedium), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Не удалось выполнить действие", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
            if (onRetry != null) OutlinedButton(onClick = onRetry, modifier = Modifier.heightIn(min = adaptiveControlHeight()), shape = DikoraTokens.controlRadius, border = BorderStroke(1.dp, MaterialTheme.colorScheme.onErrorContainer)) { Text(retryLabel, color = MaterialTheme.colorScheme.onErrorContainer) }
        }
    }
}

@Composable
fun DikoraCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = modifier, shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), content = content)
}

@Composable
fun DikoraClickableCard(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(onClick = onClick, modifier = modifier.heightIn(min = DikoraTokens.touchTarget), shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), content = content)
}

// ==========================================
// UNIFIED DESIGN SYSTEM (STAGE 38 / 45)
// ==========================================

@Composable
fun LogoMark(size: Dp, inverse: Boolean = false, modifier: Modifier = Modifier) {
    val background = if (inverse) DikoraPalette.WarmIvory else DikoraPalette.ForestGreen
    val foreground = if (inverse) DikoraPalette.ForestGreen else DikoraPalette.WarmIvory
    Box(
        modifier = modifier
            .size(size)
            .background(background, RoundedCornerShape(size * 0.29f)),
        contentAlignment = Alignment.Center
    ) {
        DikoraNatureMark(Modifier.size(size * 0.78f), foreground)

    }
}

/** Scalable brand artwork, independent of bitmap density. */
@Composable
fun DikoraNatureMark(modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.primary) {
    Icon(
        painter = androidx.compose.ui.res.painterResource(ru.dikora.app.R.drawable.ic_dalveter_mark),
        contentDescription = null,
        modifier = modifier,
        tint = tint
    )
}

@Composable
fun PineTreeIcon(modifier: Modifier = Modifier, tint: Color = Color.White) {
    Canvas(modifier = modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.5f, h * 0.08f)
            lineTo(w * 0.76f, h * 0.36f)
            lineTo(w * 0.65f, h * 0.36f)
            lineTo(w * 0.86f, h * 0.62f)
            lineTo(w * 0.73f, h * 0.62f)
            lineTo(w * 0.94f, h * 0.86f)
            lineTo(w * 0.56f, h * 0.86f)
            lineTo(w * 0.56f, h * 0.98f)
            lineTo(w * 0.44f, h * 0.98f)
            lineTo(w * 0.44f, h * 0.86f)
            lineTo(w * 0.06f, h * 0.86f)
            lineTo(w * 0.27f, h * 0.62f)
            lineTo(w * 0.14f, h * 0.62f)
            lineTo(w * 0.35f, h * 0.36f)
            lineTo(w * 0.24f, h * 0.36f)
            close()
        }
        drawPath(path, color = tint)
    }
}

@Composable
fun LeafIcon(modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.primary) {
    Canvas(modifier = modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.8f, h * 0.12f)
            cubicTo(w * 0.7f, h * 0.12f, w * 0.32f, h * 0.22f, w * 0.18f, h * 0.5f)
            cubicTo(w * 0.08f, h * 0.7f, w * 0.14f, h * 0.86f, w * 0.32f, h * 0.94f)
            cubicTo(w * 0.52f, h * 1.0f, w * 0.78f, h * 0.92f, w * 0.9f, h * 0.7f)
            cubicTo(w * 1.02f, h * 0.48f, w * 0.96f, h * 0.22f, w * 0.8f, h * 0.12f)
            close()
        }
        drawPath(path, color = tint, style = Stroke(width = 2.dp.toPx()))
        val vein = Path().apply {
            moveTo(w * 0.22f, h * 0.88f)
            quadraticTo(w * 0.48f, h * 0.58f, w * 0.78f, h * 0.22f)
        }
        drawPath(vein, color = tint, style = Stroke(width = 1.8.dp.toPx()))
    }
}

@Composable
fun AppHeader(title: String, subtitle: String, icon: ImageVector, onBack: () -> Unit, modifier: Modifier = Modifier) =
    DikoraModuleHeader(title, subtitle, icon, onBack, modifier)

@Composable
fun AppHeader(
    modifier: Modifier = Modifier,
    onNotificationClick: (() -> Unit)? = null,
    hasUnreadNotifications: Boolean = false,
    actionIcon: ImageVector = Icons.Rounded.Notifications,
    actionDescription: String = "Уведомления"
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = DikoraTokens.pageGutter, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LogoMark(size = 36.dp)
        Spacer(Modifier.width(10.dp))
        Text(
            "DALVETER",
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp, letterSpacing = 1.2.sp),
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.weight(1f))
        Box {
            IconButton(
                onClick = { onNotificationClick?.invoke() },
                enabled = onNotificationClick != null,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    actionIcon,
                    contentDescription = actionDescription,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(24.dp)
                )
            }
            if (hasUnreadNotifications) Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 10.dp)
                    .size(8.dp)
                    .background(DikoraPalette.NatureGreen, CircleShape)
            )
        }
    }
}

@Composable
fun PageHeader(title: String, subtitle: String, modifier: Modifier = Modifier) =
    DikoraPageHeading(title, subtitle, modifier)

@Composable
fun SectionHeader(
    title: String,
    caption: String = "",
    actionText: String = "",
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    val headingContent: @Composable () -> Unit = {
        Text(title, modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (caption.isNotBlank()) Text(caption, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    val action: @Composable () -> Unit = {
        if (actionText.isNotBlank()) {
            if (onActionClick != null) {
                TextButton(onClick = onActionClick, modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)) {
                    Text(actionText, style = MaterialTheme.typography.labelLarge)
                }
            } else {
                Text(actionText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        if (stackDikoraSection(maxWidth.value, fontScale)) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceTight)) {
                Column { headingContent() }
                action()
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(DikoraTokens.spaceTight)) { headingContent() }
                if (actionText.isNotBlank()) Box(Modifier.weight(0.65f, fill = false), contentAlignment = Alignment.CenterEnd) { action() }
            }
        }
    }
}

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
fun LoadingState(modifier: Modifier = Modifier, label: String = "Загружаем…") =
    DikoraLoadingState(modifier = modifier, label = label)

@Composable
fun ErrorState(message: String, modifier: Modifier = Modifier, retryLabel: String = "Повторить", onRetry: (() -> Unit)? = null) =
    DikoraErrorState(message = message, modifier = modifier, retryLabel = retryLabel, onRetry = onRetry)

@Composable
fun ConfirmationDialog(title: String, message: String, confirmLabel: String, destructive: Boolean = false, onConfirm: () -> Unit, onDismiss: () -> Unit) =
    DikoraConfirmationDialog(title, message, confirmLabel, destructive, onConfirm, onDismiss)

@Composable
fun ModuleCard(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val largeText = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.3f
    Card(
        onClick = onClick,
        shape = DikoraTokens.cardRadius,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        modifier = modifier.heightIn(min = adaptiveControlHeight())
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(DikoraTokens.iconLarge)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                title,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                maxLines = if (largeText) Int.MAX_VALUE else 2,
                overflow = if (largeText) TextOverflow.Clip else TextOverflow.Ellipsis
            )
        }
    }
}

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
                Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyLarge)
                if (moduleTag.isNotBlank()) {
                    Spacer(Modifier.height(DikoraTokens.spaceTight))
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
            Text(title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (subtitle.isNotBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
            }
            content()
        }
    }
}

object DikoraAssetBitmapCache {
    private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }
    fun get(path: String): Bitmap? = synchronized(cache) { cache.get(path) }
    fun put(path: String, bitmap: Bitmap) {
        synchronized(cache) {
            // An oversized bitmap would evict the entire useful cache before evicting itself.
            if (bitmap.allocationByteCount <= cache.maxSize()) cache.put(path, bitmap)
        }
    }
    fun clear() { synchronized(cache) { cache.evictAll() } }
    private val decodeLocks = Array(16) { kotlinx.coroutines.sync.Mutex() }
    suspend fun getOrDecode(path: String, decode: () -> Bitmap?): Bitmap? {
        get(path)?.let { return it }
        val lock = decodeLocks[(path.hashCode() and Int.MAX_VALUE) % decodeLocks.size]
        lock.lock()
        try {
            get(path)?.let { return it }
            return dikoraImageDecodeLimiter.run {
                ru.dikora.app.data.core.PerformanceMonitor.session.measure("Декодирование изображения") {
                    decode()?.also { put(path, it) }
                }
            }
        } finally {
            lock.unlock()
        }
    }
}

@Composable
fun DikoraAssetImage(
    assetPath: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    shape: androidx.compose.ui.graphics.Shape = DikoraTokens.cardRadius,
    fallbackIcon: ImageVector? = null,
    maxEdge: Int = 1600
) {
    val decodeEdge = boundedDikoraImageEdge(maxEdge)
    val cacheKey = "$decodeEdge:$assetPath"
    androidx.compose.runtime.key(cacheKey) {
    val context = LocalContext.current
    val cachedBitmap = remember(cacheKey) { DikoraAssetBitmapCache.get(cacheKey) }
    val bitmap by produceState<Bitmap?>(initialValue = cachedBitmap, key1 = cacheKey) {
        if (cachedBitmap != null) {
            value = cachedBitmap
            return@produceState
        }
        val loaded = withContext(Dispatchers.IO) {
            DikoraAssetBitmapCache.getOrDecode(cacheKey) { try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, bounds) }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) null
                else {
                    val options = BitmapFactory.Options().apply {
                        inSampleSize = dikoraImageSampleSize(bounds.outWidth, bounds.outHeight, decodeEdge)
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    context.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, options) }?.let { decoded ->
                        if (dikoraDecodedImageFits(decoded.width, decoded.height, decoded.allocationByteCount, decodeEdge)) decoded
                        else {
                            // This bitmap has not been published or cached.
                            decoded.recycle()
                            null
                        }
                    }
                }
            } catch (_: OutOfMemoryError) {
                // Optional illustration: release cached references and retain the text UI.
                // Do not recycle bitmaps that may still be displayed by another composable.
                DikoraAssetBitmapCache.clear()
                null
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            } }
        }
        value = loaded
    }

    val image = bitmap
    if (image != null) {
        Image(
            bitmap = remember(image) { image.asImageBitmap() },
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
}

// ==========================================
// UNIFIED EXTENDED SYSTEM (STAGE 43)
// ==========================================

enum class StatusBadgeTone {
    ACTIVE,
    PAUSED,
    COMPLETED,
    WARNING,
    ERROR,
    SAGE
}

@Composable
fun StatusBadge(
    text: String,
    tone: StatusBadgeTone,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape
) {
    val (containerColor, contentColor) = when (tone) {
        StatusBadgeTone.ACTIVE -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        StatusBadgeTone.PAUSED -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        StatusBadgeTone.COMPLETED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        StatusBadgeTone.WARNING -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        StatusBadgeTone.ERROR -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        StatusBadgeTone.SAGE -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    }
    StatusBadge(text = text, modifier = modifier, containerColor = containerColor, contentColor = contentColor, shape = shape)
}

@Composable
fun StatusBadge(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
    contentColor: Color = MaterialTheme.colorScheme.primary,
    shape: Shape = CircleShape
) {
    Surface(
        modifier = modifier,
        shape = shape,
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
    icon: ImageVector? = null,
    iconContent: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val largeText = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.3f
    Card(
        onClick = onClick,
        shape = DikoraTokens.tileRadius,
        colors = CardDefaults.cardColors(
            containerColor = DikoraPalette.DarkQuickAction
        ),
        modifier = modifier.heightIn(min = adaptiveControlHeight())
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (iconContent != null) {
                iconContent()
            } else if (icon != null) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(DikoraTokens.iconMedium)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                title,
                color = Color.White,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 14.sp,
                textAlign = TextAlign.Center,
                maxLines = if (largeText) Int.MAX_VALUE else 2,
                overflow = if (largeText) TextOverflow.Clip else TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun InformationBanner(
    title: String = "ЛИЧНАЯ ЭКОСИСТЕМА",
    subtitle: String = "ДИКОЙ ПРИРОДЫ",
    assetPath: String = "images/knowledge_hero.jpg",
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    val bannerModifier = modifier.fillMaxWidth().heightIn(min = 68.dp)
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    val content: @Composable ColumnScope.() -> Unit = {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutter, vertical = DikoraTokens.spaceSmall)) {
            val stacked = stackDikoraSection(maxWidth.value, fontScale)
            val illustration = showDikoraContainerIllustration(maxWidth.value, fontScale)
            if (stacked) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary)
                    if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (onClick != null) Icon(Icons.Rounded.ChevronRight, contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                }
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)) {
                    Box(Modifier.size(38.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), CircleShape),
                        contentAlignment = Alignment.Center) {
                        LeafIcon(tint = MaterialTheme.colorScheme.primary)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary)
                        if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (illustration) {
                        DikoraAssetImage(assetPath = assetPath, contentDescription = null,
                            modifier = Modifier.size(width = 72.dp, height = 52.dp), shape = DikoraTokens.controlRadius)
                    }
                    if (onClick != null) Icon(Icons.Rounded.ChevronRight, contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
    if (onClick != null) Card(onClick = onClick, modifier = bannerModifier,
        shape = DikoraTokens.cardRadius, colors = colors, content = content)
    else Card(modifier = bannerModifier, shape = DikoraTokens.cardRadius, colors = colors, content = content)
}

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
                    style = MaterialTheme.typography.titleSmall
                )
                if (subtitle.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        subtitle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            Icon(
                Icons.AutoMirrored.Rounded.ArrowForward,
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
                } else {
                    val bitmap by androidx.compose.runtime.key(photoFile?.absolutePath) {
                        produceState<Bitmap?>(initialValue = null, photoFile) {
                            value = withContext(Dispatchers.IO) {
                                photoFile?.let { file ->
                                    dikoraImageDecodeLimiter.run {
                                    try {
                                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                        BitmapFactory.decodeFile(file.absolutePath, bounds)
                                        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) null
                                        else {
                                            val sample = dikoraImageSampleSize(bounds.outWidth, bounds.outHeight)
                                            BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply {
                                                inSampleSize = sample
                                                inPreferredConfig = Bitmap.Config.ARGB_8888
                                            })?.let { decoded ->
                                                if (dikoraDecodedImageFits(decoded.width, decoded.height, decoded.allocationByteCount, DIKORA_IMAGE_MAX_EDGE)) decoded
                                                else { decoded.recycle(); null }
                                            }
                                        }
                                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                        throw cancelled
                                    } catch (_: Exception) {
                                        null
                                    }
                                    }
                                }
                            }
                        }
                    }
                    val decoded = bitmap
                    if (decoded != null) {
                        Image(
                            bitmap = decoded.asImageBitmap(),
                            contentDescription = title,
                            modifier = Modifier.matchParentSize(),
                            contentScale = ContentScale.Crop
                        )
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
            }
            if (!title.isNullOrBlank() || !subtitle.isNullOrBlank()) {
                Column(Modifier.padding(DikoraTokens.spaceMedium)) {
                    if (!title.isNullOrBlank()) {
                        Text(
                            title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (!subtitle.isNullOrBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun DikoraBottomNavigation(
    selectedTab: ru.dikora.app.AppTab,
    onSelectTab: (ru.dikora.app.AppTab) -> Unit,
    onOpenKnowledge: () -> Unit,
    knowledgeSelected: Boolean,
    onOpenPlanner: () -> Unit,
    aiSelected: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val bar = colors.background
    val active = colors.primary
    val inactive = colors.onSurfaceVariant
    val widthDp = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    val compactLabels = preferStackedDikoraContent(widthDp, fontScale)
    val iconsOnly = useIconOnlyDikoraNavigation(widthDp, fontScale)
    val labelStyle = if (compactLabels) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium
    val rootSelected = !knowledgeSelected && !aiSelected
    val items = listOf(
        NavigationDestination("Главная", if (rootSelected && selectedTab == ru.dikora.app.AppTab.HOME) Icons.Rounded.Home else Icons.Outlined.Home,
            rootSelected && selectedTab == ru.dikora.app.AppTab.HOME) { onSelectTab(ru.dikora.app.AppTab.HOME) },
        NavigationDestination("Карта", Icons.Outlined.Place,
            rootSelected && selectedTab == ru.dikora.app.AppTab.PLACES) { onSelectTab(ru.dikora.app.AppTab.PLACES) },
        NavigationDestination("Знания", Icons.AutoMirrored.Outlined.MenuBook, knowledgeSelected, onOpenKnowledge),
        NavigationDestination("План", Icons.Outlined.CalendarMonth, false, onOpenPlanner),
        NavigationDestination("Профиль", Icons.Outlined.Person,
            rootSelected && selectedTab == ru.dikora.app.AppTab.PROFILE) { onSelectTab(ru.dikora.app.AppTab.PROFILE) }
    )
    Surface(color = bar, tonalElevation = 0.dp, shadowElevation = 2.dp, modifier = modifier,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        border = BorderStroke(1.dp, colors.outlineVariant)) {
        Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).selectableGroup(),
            verticalAlignment = Alignment.CenterVertically) {
            items.forEach { item ->
                Column(
                    Modifier.weight(1f).heightIn(min = if (iconsOnly) 48.dp else 56.dp)
                        .selectable(selected = item.selected, onClick = item.open, role = Role.Tab)
                        .then(if (iconsOnly) Modifier.semantics { contentDescription = item.title } else Modifier)
                        .padding(horizontal = 2.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(item.icon, contentDescription = null,
                        tint = if (item.selected) active else inactive, modifier = Modifier.size(22.dp))
                    if (!iconsOnly) Text(item.title, style = labelStyle.copy(fontSize = if (fontScale <= 1.15f) 11.sp else labelStyle.fontSize),
                        color = if (item.selected) active else inactive,
                        fontWeight = if (item.selected) FontWeight.Bold else FontWeight.Medium,
                        textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private data class NavigationDestination(
    val title: String,
    val icon: ImageVector,
    val selected: Boolean,
    val open: () -> Unit
)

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
        modifier = modifier.heightIn(min = DikoraTokens.touchTarget),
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


