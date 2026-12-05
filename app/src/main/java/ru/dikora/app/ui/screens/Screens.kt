package ru.dikora.app.ui.screens

import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.DikoraPalette
import ru.dikora.app.ui.theme.DikoraPrimaryButton
import ru.dikora.app.ui.theme.DikoraCard
import ru.dikora.app.ui.theme.DikoraClickableCard
import ru.dikora.app.ui.theme.DikoraSectionHeading
import ru.dikora.app.ui.theme.DikoraEmptyState
import ru.dikora.app.ui.theme.DikoraPageHeading

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Water
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dikora.app.AppTab
import ru.dikora.app.LogoMark
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.TripEntry
import ru.dikora.app.data.TripKind
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(onNavigate: (AppTab) -> Unit, onOpenGear: () -> Unit, onOpenPlanner: () -> Unit, onOpenKnowledge: () -> Unit, onOpenSafety: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
        Spacer(Modifier.height(DikoraTokens.spaceMedium))
        Row(verticalAlignment = Alignment.CenterVertically) {
            LogoMark(42.dp)
            Column(Modifier.padding(start = DikoraTokens.spaceSmall).weight(1f)) {
                Text("DIKORA", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
                Text("ЛИЧНОЕ ПРОСТРАНСТВО ДЛЯ ВЫЕЗДОВ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 0.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(DikoraTokens.spaceMedium))
        OutdoorHero(onStart = { onNavigate(AppTab.DIARY) })
        Spacer(Modifier.height(DikoraTokens.spaceLarge))
        SectionHeading("Инструменты", "Офлайн")
        Spacer(Modifier.height(DikoraTokens.spaceSmall))
        Row(horizontalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)) {
            ActionCard(Modifier.weight(1f), "JOURNAL", "Записи о выездах", Icons.Rounded.MenuBook) { onNavigate(AppTab.DIARY) }
            ActionCard(Modifier.weight(1f), "MAP", "Сохранённые места", Icons.Rounded.Place) { onNavigate(AppTab.PLACES) }
        }
        Spacer(Modifier.height(DikoraTokens.spaceSmall))
        Row(horizontalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)) {
            ActionCard(Modifier.weight(1f), "GEAR", "Снаряжение и комплекты", Icons.Rounded.Build, onOpenGear)
            ActionCard(Modifier.weight(1f), "PLANNER", "Подготовка поездок", Icons.Rounded.CalendarMonth, onOpenPlanner)
        }
        Spacer(Modifier.height(DikoraTokens.spaceSmall))
        Row(horizontalArrangement = Arrangement.spacedBy(DikoraTokens.spaceSmall)) {
            ActionCard(Modifier.weight(1f), "KNOWLEDGE", "Офлайн-справочник", Icons.Rounded.MenuBook, onOpenKnowledge)
            ActionCard(Modifier.weight(1f), "SAFETY", "План возвращения", Icons.Rounded.Security, onOpenSafety)
        }
        Spacer(Modifier.height(DikoraTokens.spaceLarge))
    }
}

@Composable
private fun OutdoorHero(onStart: () -> Unit) {
    Box(Modifier.fillMaxWidth().heightIn(min = DikoraTokens.heroMinimumHeight).clip(DikoraTokens.heroRadius)) {
        OutdoorLandscape(Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, DikoraPalette.OverlayInk.copy(alpha = 0.85f)))))
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(DikoraTokens.spaceMedium)) {
            Text("ПОДГОТОВКА К ВЫЕЗДУ", style = MaterialTheme.typography.labelMedium, color = DikoraPalette.LimeAccent, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
            Text("Новый выезд", style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = FontWeight.Bold)
            Text("Сохрани детали и вернись к ним позже.", style = MaterialTheme.typography.bodySmall, color = DikoraPalette.SoftIvory)
            Spacer(Modifier.height(DikoraTokens.spaceSmall))
            DikoraPrimaryButton(
                onClick = onStart,
                modifier = Modifier.fillMaxWidth(),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = DikoraPalette.WarmIvory,
                    contentColor = DikoraPalette.ForestGreen
                )
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(DikoraTokens.spaceSmall))
                Text("Начать выезд", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun OutdoorLandscape(modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(DikoraPalette.LandscapeSky, DikoraPalette.LandscapeHorizon, DikoraPalette.NatureGreen)))
        drawCircle(DikoraPalette.LandscapeSun.copy(alpha = 0.82f), radius = 25.dp.toPx(), center = androidx.compose.ui.geometry.Offset(w * 0.77f, h * 0.26f))
        val farRidge = androidx.compose.ui.graphics.Path().apply {
            moveTo(0f, h * 0.64f)
            cubicTo(w * 0.20f, h * 0.41f, w * 0.25f, h * 0.58f, w * 0.44f, h * 0.49f)
            cubicTo(w * 0.63f, h * 0.38f, w * 0.76f, h * 0.61f, w, h * 0.42f)
            lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(farRidge, Brush.linearGradient(listOf(DikoraPalette.LandscapeRidge, DikoraPalette.NatureGreen), start = androidx.compose.ui.geometry.Offset(0f, h * 0.42f), end = androidx.compose.ui.geometry.Offset(w, h)))
        val nearRidge = androidx.compose.ui.graphics.Path().apply {
            moveTo(0f, h * 0.73f)
            cubicTo(w * 0.28f, h * 0.56f, w * 0.43f, h * 0.81f, w * 0.64f, h * 0.65f)
            cubicTo(w * 0.80f, h * 0.54f, w * 0.90f, h * 0.67f, w, h * 0.58f)
            lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(nearRidge, Brush.linearGradient(listOf(DikoraPalette.LandscapeForest, DikoraPalette.ForestGreen), start = androidx.compose.ui.geometry.Offset(w * 0.2f, h * 0.55f), end = androidx.compose.ui.geometry.Offset(w * 0.8f, h)))
    }
}

@Composable
fun DiaryScreen(store: LocalStore) {
    var selectedKind by remember { mutableStateOf(TripKind.FISHING) }
    var entries by remember { mutableStateOf(store.trips()) }
    var showDialog by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
        ScreenHeading("Мои выезды", "Истории, которые хочется сохранить")
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            TripKind.entries.forEach { kind ->
                FilterChip(selected = selectedKind == kind, onClick = { selectedKind = kind }, label = { Text(kind.label) }, leadingIcon = if (selectedKind == kind) ({ Icon(if (kind == TripKind.FISHING) Icons.Rounded.Water else Icons.Rounded.Terrain, null, Modifier.size(18.dp)) }) else null)
            }
        }
        Spacer(Modifier.height(18.dp))
        Button(onClick = { showDialog = true }, modifier = Modifier.fillMaxWidth().height(DikoraTokens.controlHeight), shape = DikoraTokens.controlRadius) {
            Icon(Icons.Rounded.Add, null)
            Spacer(Modifier.width(8.dp))
            Text("Начать выезд", fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(DikoraTokens.pageGutter))
        val visibleEntries = entries.filter { it.kind == selectedKind }
        if (visibleEntries.isEmpty()) {
            EmptyState(
                icon = if (selectedKind == TripKind.FISHING) Icons.Rounded.Water else Icons.Rounded.Terrain,
                title = "Пока здесь тихо",
                body = "Добавь первый выезд — и сохрани его название в своём дневнике."
            )
        } else {
            Text("ЗАПИСИ · ${visibleEntries.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.2.sp)
            Spacer(Modifier.height(DikoraTokens.spaceSmall))
            visibleEntries.forEach { entry ->
                TripCard(entry)
                Spacer(Modifier.height(DikoraTokens.spaceSmall))
            }
        }
        Spacer(Modifier.height(18.dp))
    }
    if (showDialog) {
        AddTripDialog(
            selectedKind = selectedKind,
            onDismiss = { showDialog = false },
            onSave = { title, kind ->
                entries = store.addTrip(title, kind)
                selectedKind = kind
                showDialog = false
            }
        )
    }
}

@Composable
fun ProfileScreen(darkTheme: Boolean, onDarkThemeChange: (Boolean) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = DikoraTokens.pageGutter)) {
        ScreenHeading("Профиль", "Настрой DIKORA под себя")
        Card(shape = DikoraTokens.cardRadiusLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(54.dp).background(MaterialTheme.colorScheme.primary, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Person, null, tint = MaterialTheme.colorScheme.onPrimary)
                }
                Column(Modifier.padding(start = 14.dp).weight(1f)) {
                    Text("Гость DIKORA", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Локальный профиль · без регистрации", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        SectionHeading("Настройки", "")
        Spacer(Modifier.height(DikoraTokens.spaceSmall))
        Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (darkTheme) Icons.Rounded.DarkMode else Icons.Rounded.LightMode, null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.padding(start = 13.dp).weight(1f)) {
                    Text("Тёмная тема", fontWeight = FontWeight.SemiBold)
                    Text(if (darkTheme) "Комфортно в сумерках" else "Светлая природная палитра", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = darkTheme, onCheckedChange = onDarkThemeChange)
            }
        }
        Spacer(Modifier.height(24.dp))
        SectionHeading("Данные", "")
        Spacer(Modifier.height(DikoraTokens.spaceSmall))
        FutureFeatureCard(Icons.Rounded.CloudUpload, "Резервное копирование", "Скоро · перенос данных между устройствами")
        Spacer(Modifier.height(24.dp))
        SectionHeading("О приложении", "")
        Spacer(Modifier.height(DikoraTokens.spaceSmall))
        Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Info, null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.padding(start = 13.dp)) {
                    Text("DIKORA", fontWeight = FontWeight.Bold)
                    Text("Версия 1.0.0 · Premium Outdoor Tech", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(DikoraTokens.pageGutter))
    }
}

@Composable
private fun ScreenHeading(title: String, subtitle: String) {
    DikoraPageHeading(title, subtitle)
}

@Composable
private fun SectionHeading(title: String, caption: String) {
    DikoraSectionHeading(title = title, caption = caption)
}

@Composable
private fun ActionCard(modifier: Modifier, title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick, modifier = modifier.heightIn(min = 148.dp)) {
        Column(Modifier.fillMaxWidth().padding(DikoraTokens.spaceMedium)) {
            Box(Modifier.size(40.dp).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(15.dp))
            Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(3.dp))
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun FeatureRow(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    DikoraClickableCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(DikoraTokens.spaceMedium), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius), contentAlignment = Alignment.Center) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) }
            Column(Modifier.padding(start = 13.dp).weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Rounded.ArrowForward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun EmptyState(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String) {
    DikoraEmptyState(icon = icon, title = title, body = body)
}

@Composable
private fun TripCard(entry: TripEntry) {
    DikoraCard {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), DikoraTokens.controlRadius), contentAlignment = Alignment.Center) {
                Icon(if (entry.kind == TripKind.FISHING) Icons.Rounded.Water else Icons.Rounded.Terrain, null, tint = MaterialTheme.colorScheme.primary)
            }
            Column(Modifier.padding(start = 13.dp)) {
                Text(entry.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${entry.kind.label} · ${formatDate(entry.createdAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun FutureFeatureCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String) {
    Card(shape = DikoraTokens.cardRadius, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.padding(start = 13.dp).weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Surface(shape = DikoraTokens.subtleRadius, color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)) {
                Text("СКОРО", modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun AddTripDialog(selectedKind: TripKind, onDismiss: () -> Unit, onSave: (String, TripKind) -> Unit) {
    var title by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(selectedKind) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новый выезд", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text("Выбери направление и дай записи название.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TripKind.entries.forEach { option ->
                        FilterChip(selected = kind == option, onClick = { kind = option }, label = { Text(option.label) })
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Название выезда") }, placeholder = { Text("Например, выходные у озера") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = { if (title.isNotBlank()) onSave(title.trim(), kind) }, enabled = title.isNotBlank()) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

private fun formatDate(millis: Long): String = SimpleDateFormat("d MMM yyyy", Locale("ru")).format(Date(millis))
