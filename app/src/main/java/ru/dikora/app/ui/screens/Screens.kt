package ru.dikora.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dikora.app.AppTab
import ru.dikora.app.LogoMark
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.TripEntry
import ru.dikora.app.data.TripKind
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(onNavigate: (AppTab) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(22.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("ДОБРО ПОЖАЛОВАТЬ", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant, letterSpacing = 1.3.sp)
                Spacer(Modifier.height(4.dp))
                Text("DIKORA", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
            }
            LogoMark(42.dp)
        }
        Spacer(Modifier.height(22.dp))
        Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = colors.primary)) {
            Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF123D2B), Color(0xFF367B35)))).padding(22.dp)) {
                Column {
                    Text("ТВОЯ ПРИРОДА.\nТВОИ ПРАВИЛА.", color = Color(0xFFA3CC35), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp, lineHeight = 18.sp)
                    Spacer(Modifier.height(10.dp))
                    Text("Каждый выезд —\nсвоя история.", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, lineHeight = 31.sp)
                    Spacer(Modifier.height(10.dp))
                    Text("Сохраняй впечатления и находи новые места.", color = Color(0xFFDCE8D7), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(18.dp))
                    Surface(shape = RoundedCornerShape(14.dp), color = Color(0x24FFFFFF), onClick = { onNavigate(AppTab.DIARY) }) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Открыть дневник", color = Color.White, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.width(8.dp))
                            Icon(Icons.Rounded.ArrowForward, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(26.dp))
        SectionHeading("Быстрый доступ", "Твои инструменты")
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActionCard(Modifier.weight(1f), "Новый выезд", "Записать историю", Icons.Rounded.MenuBook) { onNavigate(AppTab.DIARY) }
            ActionCard(Modifier.weight(1f), "Моё место", "Сохранить точку", Icons.Rounded.Place) { onNavigate(AppTab.PLACES) }
        }
        Spacer(Modifier.height(24.dp))
        SectionHeading("Пространство DIKORA", "Всё важное — под рукой")
        Spacer(Modifier.height(12.dp))
        FeatureRow("Личный дневник", "Рыбалка и охота — в одном месте", Icons.Rounded.CalendarMonth) { onNavigate(AppTab.DIARY) }
        Spacer(Modifier.height(10.dp))
        FeatureRow("Избранные места", "Сохраняй то, куда хочется вернуться", Icons.Rounded.Explore) { onNavigate(AppTab.PLACES) }
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
fun DiaryScreen(store: LocalStore) {
    var selectedKind by remember { mutableStateOf(TripKind.FISHING) }
    var entries by remember { mutableStateOf(store.trips()) }
    var showDialog by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        ScreenHeading("Мои выезды", "Истории, которые хочется сохранить")
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            TripKind.entries.forEach { kind ->
                FilterChip(selected = selectedKind == kind, onClick = { selectedKind = kind }, label = { Text(kind.label) }, leadingIcon = if (selectedKind == kind) ({ Icon(if (kind == TripKind.FISHING) Icons.Rounded.Water else Icons.Rounded.Terrain, null, Modifier.size(18.dp)) }) else null)
            }
        }
        Spacer(Modifier.height(18.dp))
        Button(onClick = { showDialog = true }, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(17.dp)) {
            Icon(Icons.Rounded.Add, null)
            Spacer(Modifier.width(8.dp))
            Text("Начать выезд", fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(20.dp))
        val visibleEntries = entries.filter { it.kind == selectedKind }
        if (visibleEntries.isEmpty()) {
            EmptyState(
                icon = if (selectedKind == TripKind.FISHING) Icons.Rounded.Water else Icons.Rounded.Terrain,
                title = "Пока здесь тихо",
                body = "Добавь первый выезд — и сохрани его название в своём дневнике."
            )
        } else {
            Text("ЗАПИСИ · ${visibleEntries.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.2.sp)
            Spacer(Modifier.height(10.dp))
            visibleEntries.forEach { entry ->
                TripCard(entry)
                Spacer(Modifier.height(10.dp))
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
fun PlacesScreen(store: LocalStore) {
    var places by remember { mutableStateOf(store.places()) }
    var showDialog by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        ScreenHeading("Мои места", "Точки, к которым хочется вернуться")
        Button(onClick = { showDialog = true }, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(17.dp)) {
            Icon(Icons.Rounded.Add, null)
            Spacer(Modifier.width(8.dp))
            Text("Добавить место", fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(20.dp))
        if (places.isEmpty()) {
            EmptyState(Icons.Rounded.Place, "Здесь появятся твои места", "Сохраняй названия мест и заметки о них. Данные остаются на этом устройстве.")
        } else {
            Text("СОХРАНЕНО · ${places.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.2.sp)
            Spacer(Modifier.height(10.dp))
            places.forEach { place ->
                PlaceCard(place)
                Spacer(Modifier.height(10.dp))
            }
        }
        Spacer(Modifier.height(18.dp))
    }
    if (showDialog) {
        AddPlaceDialog(
            onDismiss = { showDialog = false },
            onSave = { name, note ->
                places = store.addPlace(name, note)
                showDialog = false
            }
        )
    }
}

@Composable
fun ProfileScreen(darkTheme: Boolean, onDarkThemeChange: (Boolean) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        ScreenHeading("Профиль", "Настрой DIKORA под себя")
        Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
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
        Spacer(Modifier.height(10.dp))
        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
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
        Spacer(Modifier.height(10.dp))
        FutureFeatureCard(Icons.Rounded.CloudUpload, "Резервное копирование", "Скоро · перенос данных между устройствами")
        Spacer(Modifier.height(24.dp))
        SectionHeading("О приложении", "")
        Spacer(Modifier.height(10.dp))
        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Info, null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.padding(start = 13.dp)) {
                    Text("DIKORA", fontWeight = FontWeight.Bold)
                    Text("Версия 1.0.0 · Premium Outdoor Tech", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun ScreenHeading(title: String, subtitle: String) {
    Column(Modifier.padding(top = 24.dp, bottom = 18.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(5.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SectionHeading(title: String, caption: String) {
    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (caption.isNotEmpty()) Text(caption, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ActionCard(modifier: Modifier, title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp)) {
            Box(Modifier.size(40.dp).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), RoundedCornerShape(13.dp)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(15.dp))
            Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(3.dp))
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun FeatureRow(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Card(onClick = onClick, shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) }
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
    Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 27.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(58.dp).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.height(15.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center, lineHeight = 22.sp)
        }
    }
}

@Composable
private fun TripCard(entry: TripEntry) {
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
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
private fun PlaceCard(place: PlaceEntry) {
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Place, null, tint = MaterialTheme.colorScheme.primary) }
            Column(Modifier.padding(start = 13.dp)) {
                Text(place.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(place.note.ifBlank { formatDate(place.createdAt) }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun FutureFeatureCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String) {
    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.padding(start = 13.dp).weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)) {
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

@Composable
private fun AddPlaceDialog(onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новое место", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text("Сохрани название и заметку — координаты пока не требуются.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Название места") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(7.dp))
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Заметка (необязательно)") }, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 3)
            }
        },
        confirmButton = { TextButton(onClick = { if (name.isNotBlank()) onSave(name.trim(), note.trim()) }, enabled = name.isNotBlank()) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

private fun formatDate(millis: Long): String = SimpleDateFormat("d MMM yyyy", Locale("ru")).format(Date(millis))
