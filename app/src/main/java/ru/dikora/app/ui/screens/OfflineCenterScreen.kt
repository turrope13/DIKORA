package ru.dikora.app.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import ru.dikora.app.data.gear.GearItem
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.PlaceLoadResult
import ru.dikora.app.data.PlaceRepository
import ru.dikora.app.data.PlaceVisitLoadResult
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.ai.AiLoadResult
import ru.dikora.app.data.ai.AiMessageRole
import ru.dikora.app.data.ai.AiRepository
import ru.dikora.app.data.community.CommunityDraftStatus
import ru.dikora.app.data.community.CommunityLoadResult
import ru.dikora.app.data.community.CommunityPhotoStore
import ru.dikora.app.data.community.CommunityRepository
import ru.dikora.app.data.gear.GearFavoriteStore
import ru.dikora.app.data.gear.GearLoadResult
import ru.dikora.app.data.gear.GearMaintenanceLoadResult
import ru.dikora.app.data.gear.GearMaintenanceStore
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.journal.JournalFavoriteStore
import ru.dikora.app.data.journal.JournalRepository
import ru.dikora.app.data.journal.OutingEntity
import ru.dikora.app.data.journal.OutingStatus
import ru.dikora.app.data.knowledge.AssetKnowledgeCatalogProvider
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.knowledge.KnowledgePersonalRecord
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus
import ru.dikora.app.data.planner.PlannerFavoriteStore
import ru.dikora.app.data.planner.PlannerGearPreparationLoadResult
import ru.dikora.app.data.planner.PlannerGearPreparationStore
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.data.safety.SafetyLoadResult
import ru.dikora.app.data.safety.SafetyPlanStatus
import ru.dikora.app.data.safety.SafetyReminderScheduler
import ru.dikora.app.data.safety.SafetyRepository
import ru.dikora.app.data.weather.NotConfiguredWeatherProvider
import ru.dikora.app.data.weather.WeatherLoadResult
import ru.dikora.app.data.weather.WeatherRepository
import ru.dikora.app.data.map.OfflineMapCatalog
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal enum class OfflineAvailability(val label: String) {
    AVAILABLE("Доступно офлайн"),
    PARTIAL("Доступно частично"),
    REQUIRES_CONNECTION("Требует подключения"),
    NOT_CONFIGURED("Не настроено"),
    ERROR("Ошибка чтения"),
    NOT_CHECKED("Не проверено")
}

internal data class OfflineModuleState(
    val module: ControlCenterModule,
    val availability: OfflineAvailability,
    val summary: String,
    val detail: String
)

internal data class OfflineCenterEntry(
    val id: String,
    val title: String,
    val detail: String,
    val module: ControlCenterModule,
    val occurredAt: Long,
    val favorite: Boolean = false
)

internal data class OfflineSavedPlace(
    val id: String,
    val title: String,
    val coordinates: String?,
    val detail: String,
    val favorite: Boolean
)

internal data class OfflinePhotoReference(
    val title: String,
    val module: ControlCenterModule,
    val recordId: String,
    val fileAvailable: Boolean,
    val thumbnail: ImageBitmap?
)

private data class OfflineCenterData(
    val modules: List<OfflineModuleState>,
    val recent: List<OfflineCenterEntry>,
    val favorites: List<OfflineCenterEntry>,
    val savedPlaces: List<OfflineSavedPlace>,
    val photos: List<OfflinePhotoReference>,
    val activeOutingId: String?,
    val localInsight: String?,
    val insightEvidence: String?,
    val insightSources: List<String>,
    val generatedAt: Long
)

@Composable
internal fun OfflineCenterScreen(
    journalRepository: JournalRepository,
    journalFavoriteStore: JournalFavoriteStore,
    placeRepository: PlaceRepository,
    placeVisitStore: PlaceVisitStore,
    gearRepository: GearRepository,
    gearFavoriteStore: GearFavoriteStore,
    gearMaintenanceStore: GearMaintenanceStore,
    plannerRepository: PlannerRepository,
    plannerFavoriteStore: PlannerFavoriteStore,
    plannerGearPreparationStore: PlannerGearPreparationStore,
    knowledgeRepository: KnowledgeRepository,
    weatherRepository: WeatherRepository,
    safetyRepository: SafetyRepository,
    safetyReminderScheduler: SafetyReminderScheduler,
    communityRepository: CommunityRepository,
    aiRepository: AiRepository,
    onOpenModule: (ControlCenterModule, String?) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current.applicationContext
    val catalogProvider = remember(context) { AssetKnowledgeCatalogProvider(context) }
    val offlineMapCatalog = remember(context) { OfflineMapCatalog(context) }
    val communityPhotoStore = remember(context) { CommunityPhotoStore(context) }
    var report by remember { mutableStateOf<OfflineCenterData?>(null) }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(
        journalRepository, journalFavoriteStore, placeRepository, placeVisitStore,
        gearRepository, gearFavoriteStore, gearMaintenanceStore, plannerRepository,
        plannerFavoriteStore, plannerGearPreparationStore, knowledgeRepository,
        offlineMapCatalog, weatherRepository, safetyRepository, safetyReminderScheduler,
        communityRepository, aiRepository
    ) {
        loading = true
        loadError = null
        try {
            report = withContext(Dispatchers.IO) {
                loadOfflineCenterData(
                    journalRepository, journalFavoriteStore, placeRepository, placeVisitStore,
                    gearRepository, gearFavoriteStore, gearMaintenanceStore, plannerRepository,
                    plannerFavoriteStore, plannerGearPreparationStore, knowledgeRepository,
                    catalogProvider, offlineMapCatalog, weatherRepository, safetyRepository, safetyReminderScheduler,
                    communityRepository, communityPhotoStore, aiRepository
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            report = null
            loadError = error.message ?: "Не удалось подготовить обзор локальных данных."
        } finally {
            loading = false
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 24.dp)
    ) {
        item {
            ru.dikora.app.ui.theme.DikoraModuleHeader(
                title = "Офлайн-центр",
                subtitle = "Данные на устройстве и доступность модулей",
                icon = androidx.compose.material.icons.Icons.Rounded.CloudOff,
                onBack = onBack
            )
            Spacer(Modifier.height(8.dp))
            when {
                loading -> OfflineOverallCard("Проверяем локальные хранилища…", "Чтение выполняется при открытии; постоянной проверки нет.", OfflineAvailability.NOT_CHECKED)
                report != null -> {
                    val errors = report!!.modules.count { it.availability == OfflineAvailability.ERROR }
                    val partial = report!!.modules.count { it.availability == OfflineAvailability.PARTIAL || it.availability == OfflineAvailability.NOT_CONFIGURED || it.availability == OfflineAvailability.REQUIRES_CONNECTION }
                    val available = report!!.modules.count { it.availability == OfflineAvailability.AVAILABLE }
                    val unchecked = report!!.modules.count { it.availability == OfflineAvailability.NOT_CHECKED }
                    val overall = when {
                        errors > 0 -> OfflineAvailability.ERROR
                        unchecked > 0 || report!!.modules.isEmpty() -> OfflineAvailability.NOT_CHECKED
                        partial > 0 || available != report!!.modules.size -> OfflineAvailability.PARTIAL
                        else -> OfflineAvailability.AVAILABLE
                    }
                    OfflineOverallCard(
                        when (overall) {
                            OfflineAvailability.AVAILABLE -> "Локальные данные доступны офлайн"
                            OfflineAvailability.ERROR -> "Есть ошибки чтения локальных данных"
                            OfflineAvailability.NOT_CHECKED -> "Не все данные проверены"
                            else -> "Часть функций ограничена"
                        },
                        "$available модулей офлайн · $partial с ограничениями · $errors ошибок чтения · $unchecked не проверено. Проверено ${formatOfflineDate(report!!.generatedAt)}.",
                        overall
                    )
                }
            }
        }
        item(key = "offline-storage-usage") { OfflineStorageUsagePanel(context) }
        if (report == null && !loading) {
            item { OfflineNotice("${loadError ?: "Не удалось подготовить обзор локальных данных."} Повтори открытие раздела.", error = true) }
        }
        report?.let { data ->
            item { OfflineSectionTitle("Доступность модулей", "Статус локального чтения, не интернет-мониторинг") }
            items(data.modules, key = { "offline-module-${it.module.name}" }) { state ->
                OfflineModuleCard(state) { onOpenModule(state.module, null) }
            }
            item { OfflineSectionTitle("Последние локальные записи", "Только записи, успешно прочитанные из локальных хранилищ") }
            if (data.recent.isEmpty()) {
                item { OfflineNotice("Локальных записей для показа не найдено. Если чтение модуля завершилось ошибкой, причина указана в его статусе.") }
            } else {
                items(data.recent, key = { "offline-recent-${it.module.name}-${it.id}" }) { entry ->
                    OfflineEntryCard(entry) { onOpenModule(entry.module, entry.id) }
                }
            }
            item { OfflineSectionTitle("Избранное", "Список строится только по успешно прочитанным отметкам") }
            if (data.favorites.isEmpty()) {
                item { OfflineNotice("Избранных записей нет или хранилище избранного не прочитано; смотри ошибки модулей выше.") }
            } else {
                items(data.favorites.take(12), key = { "offline-favorite-${it.module.name}-${it.id}" }) { entry ->
                    OfflineEntryCard(entry) { onOpenModule(entry.module, entry.id) }
                }
            }
            item { OfflineSectionTitle("Сохранённые места", "Координаты показаны только для уже сохранённых точек") }
            if (data.savedPlaces.isEmpty()) {
                item { OfflineNotice("Сохранённых мест для показа нет или хранилище MAP не прочитано.") }
            } else {
                items(data.savedPlaces, key = { "offline-place-${it.id}" }) { place ->
                    Card(
                        onClick = { onOpenModule(ControlCenterModule.MAP, place.id) },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Place, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(place.title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = 8.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (place.favorite) Icon(Icons.Rounded.Favorite, contentDescription = "Избранное", tint = MaterialTheme.colorScheme.primary)
                            }
                            Text(place.coordinates ?: "Координаты не сохранены", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 5.dp))
                            Text(place.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp))
                        }
                    }
                }
            }
            item { OfflineSectionTitle("Локальные фотографии", "Проверены только файлы из недавних/избранных записей") }
            if (data.photos.isEmpty()) {
                item { OfflineNotice("В выбранных недавних и избранных записях фотографий нет.") }
            } else {
                items(data.photos, key = { "offline-photo-${it.module.name}-${it.recordId}-${it.title}" }) { photo ->
                    Card(
                        onClick = { onOpenModule(photo.module, photo.recordId) },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (photo.thumbnail != null) {
                                Image(
                                    bitmap = photo.thumbnail,
                                    contentDescription = photo.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp))
                                )
                            } else {
                                Icon(if (photo.fileAvailable) Icons.Rounded.CloudOff else Icons.Rounded.ErrorOutline, contentDescription = null, tint = if (photo.fileAvailable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                            }
                            Column(Modifier.padding(start = 10.dp).weight(1f)) {
                                Text(photo.title, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${photo.module.title} · ${if (photo.fileAvailable) "локальный файл доступен" else "файл не найден"}", style = MaterialTheme.typography.bodySmall, color = if (photo.fileAvailable) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
            data.localInsight?.let { insight ->
                item { OfflineSectionTitle("Последний сохранённый вывод", "DALVETER INTELLIGENCE · источники и пояснение берутся из локальной истории") }
                item {
                    OfflineInsightCard(insight, data.insightEvidence, data.insightSources) { onOpenModule(ControlCenterModule.INTELLIGENCE, null) }
                }
            }
            item {
                Spacer(Modifier.height(4.dp))
                Button(onClick = { onOpenModule(ControlCenterModule.JOURNAL, data.activeOutingId) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null)
                    Text(if (data.activeOutingId != null) "  Продолжить сохранённый выезд" else "  Открыть JOURNAL")
                }
                OutlinedButton(onClick = { onOpenModule(ControlCenterModule.KNOWLEDGE, null) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null)
                    Text("  Открыть офлайн-библиотеку")
                }
            }
        }
        item { BackupCenterSection() }
    }
}

@Composable
private fun OfflineOverallCard(title: String, detail: String, status: OfflineAvailability) {
    val color = offlineStatusColor(status)
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.10f))) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = color)
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 9.dp))
            }
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 7.dp))
        }
    }
}

@Composable
private fun OfflineModuleCard(state: OfflineModuleState, onClick: () -> Unit) {
    val color = offlineStatusColor(state.availability)
    Card(onClick = onClick, shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(state.module.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(state.module.title, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            }
            Surface(modifier = Modifier.padding(top = 6.dp), shape = RoundedCornerShape(12.dp), color = color.copy(alpha = 0.12f)) {
                Text(state.availability.label, color = color, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
            }
            Text(state.summary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 7.dp))
            Text(state.detail, style = MaterialTheme.typography.bodySmall, color = if (state.availability == OfflineAvailability.ERROR) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp))
            Text("Открыть →", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 7.dp))
        }
    }
}

@Composable
private fun OfflineEntryCard(entry: OfflineCenterEntry, onClick: () -> Unit) {
    Card(onClick = onClick, shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(entry.module.title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.weight(1f))
                if (entry.favorite) Icon(Icons.Rounded.Favorite, contentDescription = "Избранное", tint = MaterialTheme.colorScheme.primary)
                Text(formatOfflineDate(entry.occurredAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp))
            }
            Text(entry.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 3.dp))
            if (entry.detail.isNotBlank()) Text(entry.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp))
        }
    }
}

@Composable
private fun OfflineInsightCard(text: String, evidence: String?, sources: List<String>, onClick: () -> Unit) {
    Card(onClick = onClick, shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Text(text, style = MaterialTheme.typography.bodyMedium)
            if (!evidence.isNullOrBlank()) Text("Основание: $evidence", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 7.dp))
            if (sources.isNotEmpty()) Text("Источники: ${sources.distinct().joinToString(" · ")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 7.dp))
            Text("Сохранённый вывод может быть неполным; открой INTELLIGENCE для ограничений и полного контекста →", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 7.dp))
        }
    }
}

@Composable
private fun OfflineSectionTitle(title: String, caption: String) {
    Column(Modifier.padding(top = 8.dp, bottom = 2.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (caption.isNotBlank()) Text(caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun OfflineNotice(text: String, error: Boolean = false) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
}

private fun offlineStatusColor(status: OfflineAvailability): Color = when (status) {
    OfflineAvailability.AVAILABLE -> Color(0xFF287A48)
    OfflineAvailability.PARTIAL -> Color(0xFF9A6900)
    OfflineAvailability.REQUIRES_CONNECTION -> Color(0xFF6356A6)
    OfflineAvailability.NOT_CONFIGURED, OfflineAvailability.NOT_CHECKED -> Color(0xFF65717A)
    OfflineAvailability.ERROR -> Color(0xFFB3261E)
}

private fun formatOfflineDate(time: Long): String =
    SimpleDateFormat("d MMM yyyy", Locale("ru")).format(Date(time))

private fun formatOfflineBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> String.format(Locale.ROOT, "%.2f ГиБ", bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L -> String.format(Locale.ROOT, "%.1f МиБ", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> String.format(Locale.ROOT, "%.1f КиБ", bytes / 1024.0)
    else -> "$bytes Б"
}

private fun decodeOfflineThumbnail(file: File): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sampleSize = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sampleSize > 256) sampleSize *= 2
    val options = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
    }
    return BitmapFactory.decodeFile(file.absolutePath, options)?.asImageBitmap()
}

private suspend fun loadOfflineCenterData(
    journalRepository: JournalRepository,
    journalFavoriteStore: JournalFavoriteStore,
    placeRepository: PlaceRepository,
    placeVisitStore: PlaceVisitStore,
    gearRepository: GearRepository,
    gearFavoriteStore: GearFavoriteStore,
    gearMaintenanceStore: GearMaintenanceStore,
    plannerRepository: PlannerRepository,
    plannerFavoriteStore: PlannerFavoriteStore,
    plannerGearPreparationStore: PlannerGearPreparationStore,
    knowledgeRepository: KnowledgeRepository,
    catalogProvider: AssetKnowledgeCatalogProvider,
    offlineMapCatalog: OfflineMapCatalog,
    weatherRepository: WeatherRepository,
    safetyRepository: SafetyRepository,
    safetyReminderScheduler: SafetyReminderScheduler,
    communityRepository: CommunityRepository,
    communityPhotoStore: CommunityPhotoStore,
    aiRepository: AiRepository
): OfflineCenterData {
    val now = System.currentTimeMillis()
    val journalRead = captureOfflineSuspend { journalRepository.observeOutings().first() }
    val journalFavorites = journalFavoriteStore.load()
    val placesRead = captureOfflineRead { placeRepository.loadPlaces() }
    val visitsRead = captureOfflineRead { placeVisitStore.load() }
    val gearRead = captureOfflineRead { gearRepository.load() }
    val gearFavorites = gearFavoriteStore.load()
    val maintenanceRead = captureOfflineRead { gearMaintenanceStore.load() }
    val plansRead = captureOfflineRead { plannerRepository.load() }
    val planFavorites = plannerFavoriteStore.load()
    val preparationRead = captureOfflineRead { plannerGearPreparationStore.load() }
    val personalKnowledgeRead = knowledgeRepository.loadPersonalRecords()
    val catalogRead = catalogProvider.load()
    val mapCatalogRead = captureOfflineSuspend { offlineMapCatalog.snapshot() }
    val weatherRead = captureOfflineRead { weatherRepository.load() }
    val safetyRead = captureOfflineRead { safetyRepository.load() }
    val reminderPermissionRead = captureOfflineRead { safetyReminderScheduler.notificationsAllowed() }
    val communityRead = captureOfflineRead { communityRepository.load() }
    val insightRead = captureOfflineRead { aiRepository.load() }

    val outings = journalRead.getOrNull().orEmpty().sortedByDescending(OutingEntity::startedAt)
    val placesResult = placesRead.getOrNull()
    val places = (placesResult as? PlaceLoadResult.Success)?.places.orEmpty()
    val visits = visitsRead.getOrNull()
    val visitLinks = (visits as? PlaceVisitLoadResult.Success)?.links.orEmpty()
    val gearResult = gearRead.getOrNull()
    val gearSnapshot = (gearResult as? GearLoadResult.Success)?.snapshot
    val plansResult = plansRead.getOrNull()
    val plans = (plansResult as? PlannerLoadResult.Success)?.plans.orEmpty()
    val weatherResult = weatherRead.getOrNull()
    val weather = weatherResult as? WeatherLoadResult.Success
    val safetyResult = safetyRead.getOrNull()
    val safety = (safetyResult as? SafetyLoadResult.Success)?.snapshot
    val communityResult = communityRead.getOrNull()
    val community = (communityResult as? CommunityLoadResult.Success)?.snapshot
    val personalKnowledgeRecords = personalKnowledgeRead.getOrNull()
    val knowledge = personalKnowledgeRecords.orEmpty()
    val catalog = catalogRead.getOrNull()
    val aiResult = insightRead.getOrNull()
    val aiSnapshot = (aiResult as? AiLoadResult.Success)?.snapshot
    val lastAssistantMessage = aiSnapshot?.conversations.orEmpty()
        .flatMap { it.messages }
        .filter { it.role == AiMessageRole.ASSISTANT }
        .maxByOrNull { it.createdAt }

    val modules = buildList {
        add(OfflineModuleState(
            ControlCenterModule.JOURNAL,
            when { journalRead.isFailure -> OfflineAvailability.ERROR; journalFavorites.isFailure -> OfflineAvailability.PARTIAL; else -> OfflineAvailability.AVAILABLE },
            if (journalRead.isSuccess) "${outings.size} выездов · ${outings.count { it.status != OutingStatus.COMPLETED }} активных/на паузе" else "Локальное чтение JOURNAL не подтверждено",
            journalRead.exceptionOrNull()?.message ?: journalFavorites.exceptionOrNull()?.message ?: "Room и избранное доступны локально; запись и продолжение выезда не требуют сети."
        ))
        val mapCatalog = mapCatalogRead.getOrNull()
        val mapStatus = when {
            placesRead.isFailure || placesResult is PlaceLoadResult.Failure -> OfflineAvailability.ERROR
            visitsRead.isFailure || visits is PlaceVisitLoadResult.Failure || mapCatalogRead.isFailure -> OfflineAvailability.PARTIAL
            else -> OfflineAvailability.PARTIAL // coverage and a successful on-device render are not established by catalog metadata
        }
        val activeMap = mapCatalog?.activeMap
        val mapSummary = buildString {
            if (placesResult is PlaceLoadResult.Success) append("${placesResult.places.size} личных мест · ${placesResult.places.count(PlaceEntry::isFavorite)} избранных")
            else append("Места не прочитаны")
            if (mapCatalog != null) {
                append(" · ${mapCatalog.entries.size} локальных карт · ${formatOfflineBytes(mapCatalog.totalBytes)}")
                append(if (activeMap == null) " · базовая карта не выбрана" else " · активна: ${activeMap.displayName}")
            }
        }
        val mapDetail = placesRead.exceptionOrNull()?.message ?: (placesResult as? PlaceLoadResult.Failure)?.message
            ?: visitsRead.exceptionOrNull()?.message ?: (visits as? PlaceVisitLoadResult.Failure)?.message
            ?: mapCatalogRead.exceptionOrNull()?.message
            ?: if (activeMap == null) {
                "Места и координаты локальны. Офлайн-базовая карта не выбрана; сетевые тайлы не используются."
            } else {
                "Mapsforge открыл заголовок ${activeMap.displayName}; это не подтверждает полный рендер или покрытие выбранных мест. Проверяй область карты в MAP."
            }
        add(OfflineModuleState(ControlCenterModule.MAP, mapStatus, mapSummary, mapDetail))
        val gearRepositoryError = gearRead.exceptionOrNull()?.message ?: (gearResult as? GearLoadResult.Failure)?.message
        val gearSidecarError = gearFavorites.exceptionOrNull()?.message ?: maintenanceRead.exceptionOrNull()?.message
            ?: (maintenanceRead.getOrNull() as? GearMaintenanceLoadResult.Failure)?.message
        add(OfflineModuleState(
            ControlCenterModule.GEAR,
            when { gearRepositoryError != null -> OfflineAvailability.ERROR; gearSidecarError != null -> OfflineAvailability.PARTIAL; gearSnapshot != null -> OfflineAvailability.AVAILABLE; else -> OfflineAvailability.ERROR },
            gearSnapshot?.let { "${it.items.size} предметов · ${it.kits.size} комплектов" } ?: "Инвентарь не прочитан",
            gearRepositoryError ?: gearSidecarError ?: "Инвентарь, избранное, состояние и обслуживание хранятся локально. Подготовка в плане не считается фактическим использованием."
        ))
        val plannerRepositoryError = plansRead.exceptionOrNull()?.message ?: (plansResult as? PlannerLoadResult.Failure)?.message
        val plannerSidecarError = preparationRead.exceptionOrNull()?.message ?: (preparationRead.getOrNull() as? PlannerGearPreparationLoadResult.Failure)?.message
            ?: planFavorites.exceptionOrNull()?.message
        add(OfflineModuleState(
            ControlCenterModule.PLANNER,
            when { plannerRepositoryError != null -> OfflineAvailability.ERROR; plannerSidecarError != null -> OfflineAvailability.PARTIAL; plansResult is PlannerLoadResult.Success -> OfflineAvailability.AVAILABLE; else -> OfflineAvailability.ERROR },
            if (plansResult is PlannerLoadResult.Success) "${plans.size} локальных планов" else "Планы не прочитаны",
            plannerRepositoryError ?: plannerSidecarError ?: "Планы и чек-листы доступны офлайн; начало JOURNAL-выезда требует отдельного подтверждения пользователя."
        ))
        val knowledgeError = personalKnowledgeRead.exceptionOrNull()?.message
        val articleCount = catalog?.articles?.size
        val offlineArticles = catalog?.articles?.count { it.isOfflineAvailable }
        val needsVerification = catalog?.articles?.count { it.sourceStatus == KnowledgeSourceStatus.NEEDS_VERIFICATION }
        add(OfflineModuleState(
            ControlCenterModule.KNOWLEDGE,
            when {
                catalogRead.isFailure -> OfflineAvailability.ERROR
                knowledgeError != null -> OfflineAvailability.PARTIAL
                offlineArticles != null && articleCount != null && offlineArticles < articleCount -> OfflineAvailability.PARTIAL
                else -> OfflineAvailability.AVAILABLE
            },
            if (articleCount != null) "$offlineArticles из $articleCount статей встроены офлайн · ${personalKnowledgeRecords?.size?.let { "$it личных записей, ${knowledge.count(KnowledgePersonalRecord::isSavedOffline)} отмечено офлайн" } ?: "личные записи не прочитаны"}" else "Каталог не прочитан",
            catalogRead.exceptionOrNull()?.message ?: knowledgeError
                ?: "Каталог читается из включённого в приложение набора; $needsVerification статей имеют статус «требует проверки» и не изменяются. Личные заметки и сохранения читаются отдельно."
        ))
        val weatherError = weatherRead.exceptionOrNull()?.message ?: (weatherResult as? WeatherLoadResult.Failure)?.message
        val weatherProviderStatus = if (weatherRepository.forecastProvider is NotConfiguredWeatherProvider) "Не настроено: живой прогноз недоступен; для него потребуется источник и подключение" else "Провайдер задан, сетевой доступ и доступность не проверялись; живой прогноз требует подключения"
        add(OfflineModuleState(
            ControlCenterModule.WEATHER,
            when { weatherError != null -> OfflineAvailability.ERROR; weather != null -> OfflineAvailability.PARTIAL; else -> OfflineAvailability.ERROR },
            weather?.let { "${it.observations.size} наблюдений · ${it.forecasts.size} сохранённых прогнозов" } ?: "Погодные данные не прочитаны",
            weatherError ?: "$weatherProviderStatus. Наблюдения и кэш доступны офлайн; кэш помечается как актуальный только до validUntil."
        ))
        val safetyError = safetyRead.exceptionOrNull()?.message ?: (safetyResult as? SafetyLoadResult.Failure)?.message
        add(OfflineModuleState(
            ControlCenterModule.SAFETY,
            when { safetyError != null -> OfflineAvailability.ERROR; reminderPermissionRead.isFailure -> OfflineAvailability.PARTIAL; reminderPermissionRead.getOrNull() == false -> OfflineAvailability.PARTIAL; safety != null -> OfflineAvailability.AVAILABLE; else -> OfflineAvailability.ERROR },
            safety?.let { "${it.plans.count { plan -> plan.status == SafetyPlanStatus.ACTIVE }} активных планов · ${it.contacts.size} контактов" } ?: "План безопасности не прочитан",
            safetyError ?: reminderPermissionRead.exceptionOrNull()?.message ?: "Планы, контакты и чек-листы локальны. Разрешение уведомлений: ${if (reminderPermissionRead.getOrNull() == true) "доступно" else "не разрешено"}; фактическое расписание/доставка не проверяются."
        ))
        val communityError = communityRead.exceptionOrNull()?.message ?: (communityResult as? CommunityLoadResult.Failure)?.message
        add(OfflineModuleState(
            ControlCenterModule.COMMUNITY,
            when { communityError != null -> OfflineAvailability.ERROR; community != null -> OfflineAvailability.PARTIAL; else -> OfflineAvailability.ERROR },
            community?.let { "${it.drafts.count { draft -> draft.status != CommunityDraftStatus.PUBLISHED }} локальных черновиков" } ?: "Локальные материалы не прочитаны",
            communityError ?: "Профиль, черновики и выбранные фото локальны. Серверная публикация не реализована и не обещается."
        ))
        add(OfflineModuleState(
            ControlCenterModule.INTELLIGENCE,
            if (aiResult is AiLoadResult.Success) OfflineAvailability.AVAILABLE else OfflineAvailability.ERROR,
            if (lastAssistantMessage != null) "Сохранённый ответ доступен офлайн" else if (aiResult is AiLoadResult.Success) "Локальная история прочитана" else "История не прочитана",
            (aiResult as? AiLoadResult.Failure)?.message ?: "Показана только ранее сохранённая история; этот экран не запускает анализ или генерацию."
        ))
    }

    val recent = mutableListOf<OfflineCenterEntry>()
    outings.take(6).forEach { outing ->
        recent += OfflineCenterEntry(outing.id, outing.title, "${outing.kind.label} · ${outing.status.label}", ControlCenterModule.JOURNAL, outing.startedAt, outing.id in journalFavorites.getOrNull().orEmpty())
    }
    placesResultOrNull(placesRead.getOrNull()).orEmpty().sortedByDescending(PlaceEntry::createdAt).take(4).forEach { place ->
        recent += OfflineCenterEntry(place.id, place.name, if (place.latitude != null && place.longitude != null) "Координаты сохранены · ${place.photoFileNames.size} фото" else "Без координат · ${place.photoFileNames.size} фото", ControlCenterModule.MAP, place.createdAt, place.isFavorite)
    }
    gearSnapshot?.items.orEmpty().sortedByDescending { it.updatedAt }.take(3).forEach { item ->
        recent += OfflineCenterEntry(item.id, item.name, "${item.condition.label} · количество ${item.quantity}", ControlCenterModule.GEAR, item.updatedAt, item.id in gearFavorites.getOrNull().orEmpty())
    }
    plans.filter { it.status !in setOf(PlannerStatus.COMPLETED, PlannerStatus.CANCELLED) }.sortedBy(ru.dikora.app.data.planner.PlannerPlan::startsAt).take(2).forEach { plan ->
        recent += OfflineCenterEntry(plan.id, plan.title, "План · ${plan.status.label} · чек-лист ${plan.checklist.count { it.isCompleted }}/${plan.checklist.size}", ControlCenterModule.PLANNER, plan.updatedAt, plan.id in planFavorites.getOrNull().orEmpty())
    }
    catalog?.articles.orEmpty().associateBy { it.id }.let { articlesById ->
        knowledge.sortedByDescending { it.lastViewedAt ?: 0L }.take(3).forEach { personal ->
            val article = articlesById[personal.articleId]
            if (article != null && personal.lastViewedAt != null) {
                recent += OfflineCenterEntry(personal.articleId, article.title, "Недавно открыто · ${article.sourceStatus.label}", ControlCenterModule.KNOWLEDGE, personal.lastViewedAt, personal.isFavorite)
            }
        }
    }
    weather?.observations.orEmpty().sortedByDescending { it.observedAt }.take(3).forEach { observation ->
        recent += OfflineCenterEntry(observation.id, observation.locationName.ifBlank { "Погодное наблюдение" }, "Фактическая запись пользователя · не прогноз", ControlCenterModule.WEATHER, observation.observedAt, observation.isFavorite)
    }
    community?.drafts.orEmpty().filter { it.status != CommunityDraftStatus.PUBLISHED }.sortedByDescending { it.updatedAt }.take(3).forEach { draft ->
        recent += OfflineCenterEntry(draft.id, draft.title.ifBlank { "Черновик COMMUNITY" }, "Локальный черновик · ${draft.status.label}", ControlCenterModule.COMMUNITY, draft.updatedAt)
    }
    safety?.plans.orEmpty().filter { it.status == SafetyPlanStatus.ACTIVE }.sortedBy { it.returnAt ?: Long.MAX_VALUE }.take(2).forEach { plan ->
        recent += OfflineCenterEntry(plan.id, plan.title, "SAFETY · ${plan.returnAt?.let(::formatOfflineDate) ?: "контрольное время не задано"}", ControlCenterModule.SAFETY, plan.updatedAt)
    }

    val favorites = buildList {
        outings.filter { it.id in journalFavorites.getOrNull().orEmpty() }.take(3).forEach { add(OfflineCenterEntry(it.id, it.title, "Избранный выезд · ${it.status.label}", ControlCenterModule.JOURNAL, it.startedAt, true)) }
        places.filter(PlaceEntry::isFavorite).take(4).forEach { add(OfflineCenterEntry(it.id, it.name, "Избранное место · ${if (it.latitude != null) "координаты сохранены" else "без координат"}", ControlCenterModule.MAP, it.createdAt, true)) }
        gearSnapshot?.items.orEmpty().filter { it.id in gearFavorites.getOrNull().orEmpty() }.take(3).forEach { add(OfflineCenterEntry(it.id, it.name, "Избранный предмет · ${it.condition.label}", ControlCenterModule.GEAR, it.updatedAt, true)) }
        plans.filter { it.id in planFavorites.getOrNull().orEmpty() }.take(3).forEach { add(OfflineCenterEntry(it.id, it.title, "Избранный план · ${it.status.label}", ControlCenterModule.PLANNER, it.updatedAt, true)) }
        catalog?.articles.orEmpty().associateBy { it.id }.let { byId ->
            knowledge.filter(KnowledgePersonalRecord::isFavorite).take(3).forEach { row -> byId[row.articleId]?.let { article -> add(OfflineCenterEntry(article.id, article.title, "Избранная офлайн-статья · ${article.sourceStatus.label}", ControlCenterModule.KNOWLEDGE, row.lastViewedAt ?: 0L, true)) } }
        }
        weather?.observations.orEmpty().filter { it.isFavorite }.take(2).forEach { add(OfflineCenterEntry(it.id, it.locationName.ifBlank { "Погодное наблюдение" }, "Избранная локальная запись · не прогноз", ControlCenterModule.WEATHER, it.observedAt, true)) }
    }

    val placeById = places.associateBy(PlaceEntry::id)
    val visitsByPlace = mutableMapOf<String, OutingEntity>()
    if (visits is PlaceVisitLoadResult.Success) {
        outings.filter { it.status == OutingStatus.COMPLETED }.sortedByDescending(OutingEntity::startedAt).forEach { outing ->
            val id = placeVisitStore.effectivePlaceId(visitLinks, outing.id, outing.updatedAt)
            if (id != null && id in placeById && id !in visitsByPlace) visitsByPlace[id] = outing
        }
    }
    val savedPlaces = places.sortedWith(
        compareByDescending<PlaceEntry> { it.isFavorite }
            .thenByDescending { visitsByPlace[it.id]?.startedAt ?: 0L }
            .thenByDescending(PlaceEntry::createdAt)
    ).take(8).map { place ->
        val visit = visitsByPlace[place.id]
        OfflineSavedPlace(
            place.id,
            place.name,
            if (place.latitude != null && place.longitude != null) String.format(Locale.ROOT, "%.5f, %.5f", place.latitude, place.longitude) else null,
            buildString {
                if (place.isFavorite) append("Избранное")
                if (visit != null) { if (isNotEmpty()) append(" · "); append("Посещение: ${formatOfflineDate(visit.startedAt)}") }
                if (isEmpty()) append("Личное место MAP")
                append(" · ${place.photoFileNames.size} фото").append(if (place.isPrivate) " · приватное" else "")
            },
            place.isFavorite
        )
    }

    val photos = mutableListOf<OfflinePhotoReference>()
    val photoReadIssues = mutableListOf<String>()
    fun addPhoto(title: String, module: ControlCenterModule, recordId: String, file: File?) {
        if (photos.size >= 16) return
        val available = file?.let { runCatching { it.isFile }.getOrDefault(false) } == true
        val thumbnail = if (available && photos.count { it.thumbnail != null } < 8) runCatching { decodeOfflineThumbnail(requireNotNull(file)) }.getOrNull() else null
        photos += OfflinePhotoReference(title, module, recordId, available, thumbnail)
    }
    if (journalRead.isSuccess) {
        outings.take(4).forEach { outing ->
            val photoRead = captureOfflineSuspend { journalRepository.loadOutingPhotosForExport(outing.id) }
            if (photoRead.isFailure) photoReadIssues += "JOURNAL ${outing.title}: ${photoRead.exceptionOrNull()?.message ?: "не удалось прочитать фотографии"}"
            photoRead.getOrNull()?.take(3)?.forEachIndexed { index, photo ->
                addPhoto("${outing.title} · фото ${index + 1}", ControlCenterModule.JOURNAL, outing.id, runCatching { journalRepository.photoFile(photo.localFileName) }.getOrNull())
            }
        }
    }
    places.sortedWith(compareByDescending<PlaceEntry> { it.isFavorite }.thenByDescending(PlaceEntry::createdAt)).take(4).forEach { place ->
        place.photoFileNames.take(2).forEachIndexed { index, fileName -> addPhoto("${place.name} · фото ${index + 1}", ControlCenterModule.MAP, place.id, runCatching { placeRepository.photoFile(fileName) }.getOrNull()) }
    }
    gearSnapshot?.items.orEmpty().sortedWith(compareByDescending<GearItem> { it.id in gearFavorites.getOrNull().orEmpty() }.thenByDescending { it.updatedAt }).take(4).forEach { item ->
        item.photoFileName?.let { fileName -> addPhoto("${item.name} · фото", ControlCenterModule.GEAR, item.id, runCatching { gearRepository.photoFile(fileName) }.getOrNull()) }
    }
    weather?.observations.orEmpty().sortedByDescending { it.observedAt }.take(3).forEach { observation ->
        observation.photoFileName?.let { fileName -> addPhoto("${observation.locationName.ifBlank { "Погодная запись" }} · фото", ControlCenterModule.WEATHER, observation.id, runCatching { weatherRepository.photoFile(fileName) }.getOrNull()) }
    }
    community?.drafts.orEmpty().filter { it.status != CommunityDraftStatus.PUBLISHED }.sortedByDescending { it.updatedAt }.take(2).forEach { draft ->
        draft.photoFileNames.take(2).forEachIndexed { index, fileName ->
            val file = runCatching { communityPhotoStore.file(fileName) }.getOrNull()
            addPhoto("${draft.title.ifBlank { "Черновик COMMUNITY" }} · фото ${index + 1}", ControlCenterModule.COMMUNITY, draft.id, file)
        }
    }

    val finalModules = if (photoReadIssues.isEmpty()) modules else modules.map { state ->
        if (state.module == ControlCenterModule.JOURNAL) state.copy(
            availability = if (state.availability == OfflineAvailability.AVAILABLE) OfflineAvailability.PARTIAL else state.availability,
            detail = state.detail + " Ошибка чтения фото: ${photoReadIssues.take(2).joinToString("; ")}."
        ) else state
    }
    return OfflineCenterData(
        modules = finalModules,
        recent = recent.sortedByDescending(OfflineCenterEntry::occurredAt).take(10),
        favorites = favorites.sortedByDescending(OfflineCenterEntry::occurredAt),
        savedPlaces = savedPlaces,
        photos = photos,
        activeOutingId = outings.firstOrNull { it.status == OutingStatus.ACTIVE || it.status == OutingStatus.PAUSED }?.id,
        localInsight = lastAssistantMessage?.text,
        insightEvidence = lastAssistantMessage?.evidenceSummary,
        insightSources = lastAssistantMessage?.sources.orEmpty().map { "${it.module.label}: ${it.title}" },
        generatedAt = now
    )
}

private inline fun <T> captureOfflineRead(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (error: Exception) {
    Result.failure(error)
}

private suspend fun <T> captureOfflineSuspend(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (error: Exception) {
    Result.failure(error)
}

private fun placesResultOrNull(result: PlaceLoadResult?): List<PlaceEntry>? = (result as? PlaceLoadResult.Success)?.places
