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
    val ForestGreen = Color(0xFF1E3A2B) // Reference primary deep pine green (#1E3A2B / #243927)
    val NatureGreen = Color(0xFF367B35)
    val LimeAccent = Color(0xFFA3CC35)
    val WarmIvory = Color(0xFFF7F5EF) // Reference screen background (#F4F0E8)
    val PaleSage = Color(0xFFE2ECE0) // Reference module quick access background (#E2ECE0)
    val SageBadge = Color(0xFFCFDFBD) // Reference days status badge (#CFDFBD)
    val DarkQuickAction = Color(0xFF28462D) // Reference quick action tile (#28462D)
    val DeepInk = Color(0xFF1E201F) // Reference headline text (#1E201F)
    val DarkBackground = Color(0xFF0E1712)
    val DarkSurface = Color(0xFF16231B)
    val DarkElevatedSurface = Color(0xFF1E2F25)
    val DarkSurfaceVariant = Color(0xFF273C30)
    val LightSurface = Color(0xFFFFFFFF)
    val LightElevatedSurface = Color(0xFFFFFFFF)
    val LightBorder = Color(0xFFDCE3D9)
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
        if (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 360 && androidx.compose.ui.platform.LocalDensity.current.fontScale < 1.3f) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(DikoraTokens.iconMedium))
        }
    }
}

/** Compact photographic module header; controls remain outside the image. */
@Composable
fun DikoraExpeditionHeader(title: String, subtitle: String, icon: ImageVector, assetPath: String, onBack: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        DikoraModuleHeader(title, subtitle, icon, onBack)
        Box(Modifier.fillMaxWidth().padding(horizontal = DikoraTokens.pageGutter, vertical = 6.dp).clip(RoundedCornerShape(20.dp))) {
            DikoraAssetImage(assetPath = assetPath, contentDescription = null,
                modifier = Modifier.fillMaxWidth().height(104.dp), shape = RoundedCornerShape(20.dp))
            Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(Color(0xD9173B2A), Color(0x33173B2A)))))
            Row(Modifier.align(Alignment.CenterStart).padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DikoraNatureMark(Modifier.size(44.dp), Color.White)
                Text("DIKORA", style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 2.sp), fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

@Composable
fun DikoraScenicHeading(title: String, subtitle: String, assetPath: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).heightIn(min = 132.dp)) {
        DikoraAssetImage(assetPath, null, Modifier.matchParentSize(), shape = RoundedCornerShape(22.dp))
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(Color(0xF5102B1C), Color(0x99102B1C)))))
        Column(Modifier.align(Alignment.BottomStart).padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White)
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
    val largeText = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.3f
    if (largeText) {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (caption.isNotBlank()) {
                Text(caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    } else {
        Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, modifier = Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (caption.isNotBlank()) {
                Spacer(Modifier.size(DikoraTokens.spaceSmall))
                Text(caption, modifier = Modifier.weight(0.65f, fill = false), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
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
        modifier = modifier.fillMaxWidth().heightIn(min = DikoraTokens.controlHeight),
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
    return when {
        scale >= 2f -> 80.dp
        scale >= 1.3f -> 64.dp
        else -> DikoraTokens.controlHeight
    }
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
            DikoraAssetImage(
                assetPath = assetPath,
                contentDescription = null,
                modifier = Modifier.fillMaxWidth().height(110.dp),
                shape = DikoraTokens.subtleRadius,
                fallbackIcon = fallbackIcon
            )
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
    Column(modifier.fillMaxWidth().padding(DikoraTokens.spaceLarge), horizontalAlignment = Alignment.CenterHorizontally) {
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
            if (onRetry != null) OutlinedButton(onClick = onRetry, modifier = Modifier.heightIn(min = DikoraTokens.touchTarget)) { Text(retryLabel, color = MaterialTheme.colorScheme.onErrorContainer) }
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
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val ridge = Path().apply {
            moveTo(w * .04f, h * .55f)
            lineTo(w * .29f, h * .25f)
            lineTo(w * .40f, h * .36f)
            lineTo(w * .57f, h * .08f)
            lineTo(w * .96f, h * .55f)
        }
        drawPath(ridge, tint, style = Stroke(width = w * .045f, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        for (center in listOf(.24f, .50f, .76f)) {
            val x = w * center
            val tree = Path().apply {
                moveTo(x, h * .43f)
                lineTo(x + w * .085f, h * .65f)
                lineTo(x + w * .045f, h * .65f)
                lineTo(x + w * .115f, h * .84f)
                lineTo(x + w * .025f, h * .84f)
                lineTo(x + w * .025f, h * .96f)
                lineTo(x - w * .025f, h * .96f)
                lineTo(x - w * .025f, h * .84f)
                lineTo(x - w * .115f, h * .84f)
                lineTo(x - w * .045f, h * .65f)
                lineTo(x - w * .085f, h * .65f)
                close()
            }
            drawPath(tree, tint)
        }
    }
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
            "DIKORA",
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
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            modifier = Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (actionText.isNotBlank()) {
            Text(
                actionText,
                modifier = Modifier
                    .clickable(enabled = onActionClick != null) { onActionClick?.invoke() }
                    .heightIn(min = 48.dp)
                    .padding(vertical = 12.dp),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        } else if (caption.isNotBlank()) {
            Text(
                caption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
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
    val cacheKey = "$maxEdge:$assetPath"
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
                        inSampleSize = dikoraImageSampleSize(bounds.outWidth, bounds.outHeight, maxEdge.coerceAtLeast(1))
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    context.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, options) }
                }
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
        StatusBadgeTone.WARNING -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.22f) to MaterialTheme.colorScheme.onBackground
        StatusBadgeTone.ERROR -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        StatusBadgeTone.SAGE -> DikoraPalette.SageBadge to DikoraPalette.ForestGreen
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
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
    Card(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        shape = DikoraTokens.cardRadius,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        modifier = modifier
            .fillMaxWidth()
            .height((68f * fontScale).dp)
    ) {
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.55f)
                    .align(Alignment.CenterEnd)
                    .clip(RoundedCornerShape(topEnd = 20.dp, bottomEnd = 20.dp))
            ) {
                DikoraAssetImage(
                    assetPath = assetPath,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(0.dp)
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.surfaceVariant,
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    Color.Transparent
                                )
                            )
                        )
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .background(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    LeafIcon(tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = if (fontScale >= 1.3f) 2 else 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subtitle.isNotBlank()) {
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = if (fontScale >= 1.3f) 2 else 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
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
                                            BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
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
fun DikoraBottomNavigation(
    selectedTab: ru.dikora.app.AppTab,
    onSelectTab: (ru.dikora.app.AppTab) -> Unit,
    modifier: Modifier = Modifier,
    onOpenKnowledge: (() -> Unit)? = null,
    knowledgeSelected: Boolean = false,
    onOpenAi: (() -> Unit)? = null,
    aiSelected: Boolean = false
) {
    val forest = DikoraPalette.ForestGreen
    val active = Color(0xFFE1EED7)
    val inactive = Color(0xFFC0D2C2)
    val largeText = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.3f
    val narrowScreen = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 360
    val compactLabels = largeText || narrowScreen
    Surface(
        color = forest,
        tonalElevation = 0.dp,
        shadowElevation = 2.dp,
        modifier = modifier
    ) {
        NavigationBar(
            containerColor = forest,
            tonalElevation = 0.dp
        ) {
            val tabs = if (onOpenAi != null) listOf(ru.dikora.app.AppTab.HOME, ru.dikora.app.AppTab.PLACES, ru.dikora.app.AppTab.PROFILE) else listOf(ru.dikora.app.AppTab.HOME, ru.dikora.app.AppTab.PLACES, ru.dikora.app.AppTab.DIARY, ru.dikora.app.AppTab.PROFILE)
            tabs.forEach { tab ->
                val selected = !knowledgeSelected && !aiSelected && (selectedTab == tab || (onOpenAi != null && selectedTab == ru.dikora.app.AppTab.DIARY && tab == ru.dikora.app.AppTab.HOME))
                NavigationBarItem(
                    selected = selected,
                    alwaysShowLabel = true,
                    onClick = { onSelectTab(tab) },
                    icon = { Icon(tab.icon, contentDescription = if (compactLabels && !selected) when (tab) {
                        ru.dikora.app.AppTab.PLACES -> "Карты"
                        ru.dikora.app.AppTab.PROFILE -> "Профиль"
                        else -> tab.title
                    } else null) },
                    label = {
                        Text(
                            when (tab) {
                                ru.dikora.app.AppTab.PLACES -> "Карты"
                                ru.dikora.app.AppTab.PROFILE -> "Профиль"
                                else -> tab.title
                            },
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            style = if (compactLabels) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = forest,
                        selectedTextColor = active,
                        indicatorColor = active,
                        unselectedIconColor = inactive,
                        unselectedTextColor = inactive
                    )
                )
                if (tab == ru.dikora.app.AppTab.PLACES && onOpenAi != null) {
                    NavigationBarItem(
                        selected = aiSelected,
                        alwaysShowLabel = true,
                        onClick = onOpenAi,
                        icon = { Icon(androidx.compose.material.icons.Icons.Rounded.AutoAwesome, contentDescription = "ИИ") },
                        label = { Text("ИИ", style = if (compactLabels) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = forest, selectedTextColor = active, indicatorColor = active,
                            unselectedIconColor = inactive, unselectedTextColor = inactive
                        )
                    )
                }
                if (tab == ru.dikora.app.AppTab.HOME && onOpenKnowledge != null) {
                    NavigationBarItem(
                        selected = knowledgeSelected,
                        alwaysShowLabel = true,
                        onClick = onOpenKnowledge,
                        icon = { Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = if (compactLabels && !knowledgeSelected) "Знания" else null) },
                        label = { Text("Знания", style = if (compactLabels) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium, fontWeight = if (knowledgeSelected) FontWeight.Bold else FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = forest, selectedTextColor = active, indicatorColor = active,
                            unselectedIconColor = inactive, unselectedTextColor = inactive
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun BottomNavigation(
    selectedTab: ru.dikora.app.AppTab,
    onSelectTab: (ru.dikora.app.AppTab) -> Unit,
    modifier: Modifier = Modifier
) = DikoraBottomNavigation(selectedTab = selectedTab, onSelectTab = onSelectTab, modifier = modifier)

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


