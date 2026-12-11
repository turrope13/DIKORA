package ru.dikora.app.ui.screens

import androidx.compose.material.icons.rounded.Settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.dikora.app.data.core.IntegrityLevel
import ru.dikora.app.data.core.IntegritySummary
import ru.dikora.app.data.core.integrityLevel
import ru.dikora.app.data.map.RouteStore
import ru.dikora.app.data.map.SavedRoute
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.automirrored.rounded.MenuBook

internal enum class ControlCenterModule(val title: String, val description: String, val icon: ImageVector) {
    JOURNAL("JOURNAL", "Личный дневник выездов и событий", Icons.AutoMirrored.Rounded.EventNote),
    MAP("MAP", "Сохранённые места и их личные заметки", Icons.Rounded.Place),
    GEAR("GEAR", "Снаряжение и комплекты", Icons.Rounded.Inventory2),
    PLANNER("PLANNER", "Планы поездок и подготовка", Icons.Rounded.Timeline),
    KNOWLEDGE("KNOWLEDGE", "Материалы и личные отметки", Icons.AutoMirrored.Rounded.MenuBook),
    WEATHER("WEATHER", "Личные наблюдения и прогнозы", Icons.Rounded.WbSunny),
    SAFETY("SAFETY", "Планы безопасности и чек-листы", Icons.Rounded.Shield),
    COMMUNITY("COMMUNITY", "Локальные черновики и подготовка публикаций", Icons.Rounded.Favorite),
    INTELLIGENCE("DIKORA INTELLIGENCE", "Локальные ответы и история", Icons.Rounded.AutoAwesome)
}

internal data class ControlCenterModuleInfo(
    val module: ControlCenterModule,
    val countLabel: String? = null,
    val state: String,
    val detail: String? = null
)

internal data class ControlCenterStoreState(val title: String, val state: String, val detail: String? = null)

@Composable
internal fun PersonalControlCenterScreen(
    darkTheme: Boolean,
    onDarkThemeChange: (Boolean) -> Unit,
    version: String?,
    moduleInfo: List<ControlCenterModuleInfo>,
    storeStates: List<ControlCenterStoreState>,
    onOpenModule: (ControlCenterModule) -> Unit,
    onOpenCommunityPrivacy: () -> Unit,
    onBack: () -> Unit,
    journalRepository: ru.dikora.app.data.journal.JournalRepository? = null
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(8.dp))
            ru.dikora.app.ui.theme.DikoraModuleHeader(
                title = "Центр управления",
                subtitle = "Настройки, данные и состояние функций",
                icon = androidx.compose.material.icons.Icons.Rounded.Settings,
                onBack = onBack
            )
        Spacer(Modifier.height(20.dp))
        CenterSection("Личный обзор") {
            if (journalRepository != null) {
                val outingFlow = remember(journalRepository) { journalRepository.observeOutings() }
                val outings by outingFlow.collectAsState(initial = null)
                val snapshot = outings
                if (snapshot == null) CenterRow("Выезды", "Загрузка", null)
                else {
                    val stats = remember(snapshot) { ru.dikora.app.data.journal.calculateJournalStatistics(snapshot, emptyList(), java.time.ZoneId.systemDefault()) }
                    CenterRow("Всего выездов", stats.totalOutings.toString(), null)
                    CenterRow("Завершённые выезды", stats.completedOutings.toString(), null)
                    if (stats.totalOutings > 0) {
                        val fraction = (stats.completedOutings.toFloat() / stats.totalOutings).coerceIn(0f, 1f)
                        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Доля завершённых выездов: ${(fraction * 100).toInt()}%", style = MaterialTheme.typography.titleSmall)
                            androidx.compose.material3.LinearProgressIndicator(
                                progress = { fraction }, modifier = Modifier.fillMaxWidth()
                            )
                            Text("Показатель истории, не оценка успешности или безопасности", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (stats.totalOutings > 0) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Виды активности", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            stats.outingsByKind.entries.sortedWith(compareByDescending<Map.Entry<ru.dikora.app.data.journal.OutingKind, Int>> { it.value }.thenBy { it.key.name }).forEach { (kind, count) ->
                                val share = (count.toFloat() / stats.totalOutings).coerceIn(0f, 1f)
                                Text("${kind.label} · $count (${(share * 100).toInt()}%)", style = MaterialTheme.typography.bodyMedium)
                                androidx.compose.material3.LinearProgressIndicator(
                                    progress = { share }, modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                    CenterRow("Месяцев с выездами", stats.outingsByMonth.size.toString(), "По локальному календарю")
                    if (stats.outingsByMonth.isNotEmpty()) {
                        val currentMonth = java.time.YearMonth.now()
                        val months = (5 downTo 0).map { currentMonth.minusMonths(it.toLong()) }
                        val maximum = months.maxOf { stats.outingsByMonth[it] ?: 0 }.coerceAtLeast(1)
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Активность за последние 6 месяцев", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            months.forEach { month ->
                                val count = stats.outingsByMonth[month] ?: 0
                                Text("${month.format(java.time.format.DateTimeFormatter.ofPattern("LLLL yyyy", java.util.Locale.forLanguageTag("ru")))} · $count", style = MaterialTheme.typography.bodyMedium)
                                androidx.compose.material3.LinearProgressIndicator(
                                    progress = { count.toFloat() / maximum }, modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Text("По датам начала выездов; шкала относительно самого активного месяца периода.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (stats.totalOutings > 0) {
                        val seasons = listOf("Зима" to setOf(12, 1, 2), "Весна" to setOf(3, 4, 5), "Лето" to setOf(6, 7, 8), "Осень" to setOf(9, 10, 11))
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Сезонная активность", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            seasons.forEach { (label, months) ->
                                val count = stats.outingsByMonth.entries.filter { it.key.monthValue in months }.sumOf { it.value }
                                Text("$label · $count", style = MaterialTheme.typography.bodyMedium)
                                androidx.compose.material3.LinearProgressIndicator(
                                    progress = { (count.toFloat() / stats.totalOutings).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Text("Все годы истории, календарные сезоны Северного полушария.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    val today = java.time.LocalDate.now()
                    val activity = remember(snapshot, today) {
                        ru.dikora.app.data.journal.personalActivitySummary(snapshot, today, java.time.ZoneId.systemDefault())
                    }
                    val activityDays = activity.dailyCounts
                    CenterRow("Выезды за 28 дней", activity.currentOutings.toString(), "Предыдущие 28 дней: ${activity.previousOutings}")
                    CenterRow("Активных дней", "${activity.activeDays} из 28", "Начало хотя бы одного выезда")
                    CenterRow("Завершённые выезды периода", activity.currentCompleted.toString(), "По выездам, начатым в этом периоде")
                    if (activity.excludedIdentities > 0) CenterParagraph("Неоднозначные или пустые ID исключены: ${activity.excludedIdentities}.")
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Календарь активности · 28 дней", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        val days = (27 downTo 0).map { today.minusDays(it.toLong()) }
                        days.chunked(7).forEach { week ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                week.forEach { day ->
                                    val count = activityDays[day] ?: 0
                                    androidx.compose.material3.Surface(
                                        modifier = Modifier.weight(1f),
                                        shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                                        color = if (count > 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Column(Modifier.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(day.dayOfMonth.toString(), style = MaterialTheme.typography.labelMedium)
                                            Text(count.toString(), style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                        Text("С ${days.first()} по $today · верхнее число — день месяца, нижнее — число начатых выездов.", style = MaterialTheme.typography.bodySmall)
                    }
                    val milestones = remember(stats) { ru.dikora.app.data.journal.journalMilestones(stats) }
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Личные достижения · ${milestones.count { it.achieved }} из ${milestones.size}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        milestones.forEach { entry ->
                            Text("${entry.milestone.label} · ${entry.count.coerceAtMost(entry.milestone.target)}/${entry.milestone.target}", style = MaterialTheme.typography.bodyMedium)
                            androidx.compose.material3.LinearProgressIndicator(progress = { entry.fraction }, modifier = Modifier.fillMaxWidth())
                        }
                        Text("По текущей истории дневника; удаление записей меняет показатели.", style = MaterialTheme.typography.bodySmall)
                    }
                    val unfinished = snapshot.count { it.status == ru.dikora.app.data.journal.OutingStatus.ACTIVE || it.status == ru.dikora.app.data.journal.OutingStatus.PAUSED }
                    if (unfinished > 0) {
                        CenterRow("Незавершённые выезды", unfinished.toString(), "Проверь журнал перед началом новой поездки")
                        OutlinedButton(onClick = { onOpenModule(ControlCenterModule.JOURNAL) }, modifier = Modifier.fillMaxWidth()) { Text("Проверить выезды") }
                    }
                    var events by remember(snapshot) { mutableStateOf<Result<List<ru.dikora.app.data.journal.JournalEventEntity>>?>(null) }
                    LaunchedEffect(journalRepository, snapshot) {
                        events = try {
                            Result.success(withContext(Dispatchers.IO) { journalRepository.loadAllEventsForAnalytics() })
                        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                        catch (e: Exception) { Result.failure(e) }
                    }
                    val eventSnapshot = events?.getOrNull()
                    val zone = java.time.ZoneId.systemDefault()
                    val years = remember(snapshot, zone) { ru.dikora.app.data.journal.availableReviewYears(snapshot, zone) }
                    var selectedYear by remember { mutableStateOf<Int?>(null) }
                    val year = selectedYear?.takeIf { it in years } ?: years.firstOrNull()
                    if (year != null) {
                        val review = remember(year, snapshot, eventSnapshot, zone) {
                            ru.dikora.app.data.journal.calculateYearReview(year, snapshot, eventSnapshot.orEmpty(), zone)
                        }
                        val index = years.indexOf(year)
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Мой год с DIKORA", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                OutlinedButton(onClick = { selectedYear = years[index + 1] }, enabled = index + 1 < years.size) { Text("Ранее") }
                                Text(year.toString(), style = MaterialTheme.typography.titleLarge)
                                OutlinedButton(onClick = { selectedYear = years[index - 1] }, enabled = index > 0) { Text("Позже") }
                            }
                            Text("Выезды: ${review.statistics.totalOutings} · Завершено: ${review.statistics.completedOutings}")
                            val maximum = review.monthlyCounts.maxOrNull()?.coerceAtLeast(1) ?: 1
                            review.monthlyCounts.forEachIndexed { monthIndex, count ->
                                val label = java.time.Month.of(monthIndex + 1).getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, java.util.Locale.forLanguageTag("ru"))
                                Text("$label · $count", style = MaterialTheme.typography.bodySmall)
                                androidx.compose.material3.LinearProgressIndicator(progress = { count.toFloat() / maximum }, modifier = Modifier.fillMaxWidth())
                            }
                            if (eventSnapshot != null) Text("Записанный улов: ${review.statistics.recordedFishCount}")
                            else Text("Данные улова пока недоступны")
                            YearReviewExportButton(review, eventSnapshot != null)

                        }
                    }
                    if (eventSnapshot != null) {
                        val fishing = remember(snapshot, eventSnapshot) { ru.dikora.app.data.journal.calculateJournalStatistics(snapshot, eventSnapshot, java.time.ZoneId.systemDefault()) }
                        CenterRow("Записанный улов", fishing.recordedFishCount.toString(), "Сумма указанных количеств")
                        if (fishing.fishingResultsWithoutValidCount > 0) CenterRow("Записи без корректного количества", fishing.fishingResultsWithoutValidCount.toString(), "Не считаются подтверждённым нулевым уловом")
                    } else CenterRow("Статистика улова", if (events == null) "Загрузка" else "Недоступно", null)
                }
            }
            val context = LocalContext.current
            var routes by remember { mutableStateOf<Result<List<SavedRoute>>?>(null) }
            LaunchedEffect(context) { routes = withContext(Dispatchers.IO) { RouteStore(context).load() } }
            val result = routes
            val saved = result?.getOrNull()
            CenterRow("Маршруты", when {
                result == null -> "Загрузка"
                saved == null -> "Недоступно"
                else -> saved.size.toString()
            }, "Сохранённые локальные маршруты")
            if (saved != null) {
                val stats = remember(saved) { ru.dikora.app.data.map.personalRouteStatistics(saved) }
                CenterRow("Остановки", stats.stops.toString(), "Сумма остановок учтённых маршрутов")
                CenterRow("Неполная геометрия", stats.incompleteRoutes.toString(), "Для этих маршрутов полное расстояние неизвестно")
                if (stats.excludedRouteCount > 0) {
                    CenterRow("Исключено записей", stats.excludedRouteCount.toString(), "Некорректные или неоднозначные маршруты не включены в статистику")
                }
                CenterRow("Маршруты с полной геометрией", stats.completeRoutes.toString(), "Расстояния по прямой, не фактически пройденный путь")
                CenterRow("Запланировано по прямой", String.format(java.util.Locale.ROOT, "%.1f км", stats.plannedDirectMeters / 1000), "Только маршруты с полной геометрией")
                Text("Личные отметки", modifier = Modifier.padding(14.dp), fontWeight = FontWeight.Bold)
                ru.dikora.app.data.map.RouteMilestone.entries.forEach { milestone ->
                    val label = when (milestone) {
                        ru.dikora.app.data.map.RouteMilestone.FIRST_ROUTE -> "Первый маршрут"
                        ru.dikora.app.data.map.RouteMilestone.FIVE_ROUTES -> "Пять маршрутов"
                        ru.dikora.app.data.map.RouteMilestone.FIRST_COMPLETE_ROUTE -> "Полная геометрия"
                        ru.dikora.app.data.map.RouteMilestone.FIRST_COMPLETE_LOOP -> "Первый кольцевой маршрут"
                    }
                    CenterRow(label, if (milestone in stats.milestones) "Выполнено" else "Не выполнено", null)
                }
                CenterParagraph("Отметки отражают текущую библиотеку, а не фактически пройденные маршруты.")
            }
            OutlinedButton(onClick = { onOpenModule(ControlCenterModule.MAP) }, modifier = Modifier.fillMaxWidth()) { Text("Мои места и маршруты") }
            OutlinedButton(onClick = { onOpenModule(ControlCenterModule.JOURNAL) }, modifier = Modifier.fillMaxWidth()) { Text("История выездов") }
            OutlinedButton(onClick = { onOpenModule(ControlCenterModule.PLANNER) }, modifier = Modifier.fillMaxWidth()) { Text("Мои планы") }
        }
        Spacer(Modifier.height(18.dp))
        CenterSection("Производительность") {
            val monitor = ru.dikora.app.data.core.PerformanceMonitor.session
            var samples by remember { mutableStateOf(monitor.snapshot()) }
            val runtime = Runtime.getRuntime()
            CenterRow("Память JVM", "${(runtime.totalMemory() - runtime.freeMemory()) / 1048576} МБ", "Приблизительно, без нативной памяти")
            CenterRow("Лимит JVM", "${runtime.maxMemory() / 1048576} МБ", null)
            if (samples.isEmpty()) CenterParagraph("Пока нет замеров операций.")
            samples.groupBy { it.operation }.forEach { (operation, rows) ->
                CenterRow(operation, "${rows.last().elapsedMillis} мс", "Последний замер · всего ${rows.size}")
            }
            TextButton(onClick = { samples = monitor.snapshot() }) { Text("Обновить замеры") }
            TextButton(onClick = { monitor.clear(); samples = emptyList() }) { Text("Очистить замеры") }
            CenterParagraph("Замеры хранятся только в памяти текущего процесса.")
        }
        CenterSection("Диагностика данных") {
            val context = LocalContext.current
            var refresh by remember { mutableStateOf(0) }
            var report by remember { mutableStateOf<Result<ru.dikora.app.data.map.RouteIntegrityReport>?>(null) }
            LaunchedEffect(context, refresh) {
                report = null
                report = withContext(Dispatchers.IO) {
                    val plans = ru.dikora.app.data.planner.SharedPreferencesPlannerStorage(context).load()
                    val ids = (plans as? ru.dikora.app.data.planner.PlannerLoadResult.Success)?.plans?.mapTo(hashSetOf()) { it.id }
                    RouteStore(context).inspectIntegrity(ids)
                }
            }
            val current = report
            val data = current?.getOrNull()
            CenterRow("Хранилище маршрутов", if (current == null) "Проверка" else if (data == null) "Ошибка чтения" else "Чтение успешно", null)
            if (data != null) {
                CenterRow("Маршруты", data.routes.toString(), null)
                CenterRow("Неполная геометрия", data.incompleteRoutes.toString(), "Не обязательно повреждение: могут отсутствовать координаты")
                CenterRow("Связи с планами", data.links.toString(), null)
                CenterRow("Связи без маршрута", data.danglingRouteLinks.toString(), null)
                CenterRow("Связи без экспедиции", data.missingPlanLinks?.toString() ?: "Не проверено", "При ошибке чтения PLANNER результат неизвестен")
            }
            var gearReport by remember { mutableStateOf<Result<ru.dikora.app.data.core.GearPlanIntegrity>?>(null) }
            LaunchedEffect(context, refresh) {
                gearReport = null
                gearReport = withContext(Dispatchers.IO) {
                    val gear = ru.dikora.app.data.gear.SharedPreferencesGearStorage(context).load()
                    val plans = ru.dikora.app.data.planner.SharedPreferencesPlannerStorage(context).load()
                    if (gear is ru.dikora.app.data.gear.GearLoadResult.Success) {
                        Result.success(ru.dikora.app.data.core.inspectGearPlanIntegrity(
                            gear.snapshot.items.mapTo(hashSetOf()) { it.id },
                            gear.snapshot.kits.associate { it.id to it.itemIds.toSet() },
                            (plans as? ru.dikora.app.data.planner.PlannerLoadResult.Success)?.plans?.associate { it.id to it.gearKitIds.toSet() }
                        ))
                    } else Result.failure(IllegalStateException("GEAR недоступен"))
                }
            }
            val gearData = gearReport?.getOrNull()
            CenterRow("Хранилище снаряжения", if (gearReport == null) "Проверка" else if (gearData == null) "Ошибка чтения" else "Чтение успешно", null)
            if (gearData != null) {
                CenterRow("Отсутствующие предметы в комплектах", gearData.missingItemReferences.toString(), "Количество ссылок")
                CenterRow("Пустые комплекты", gearData.emptyKits.toString(), null)
                CenterRow("Отсутствующие комплекты в планах", gearData.missingKitReferences?.toString() ?: "Не проверено", null)
                CenterRow("Затронутые планы", gearData.affectedPlans?.toString() ?: "Не проверено", null)
            }
            var journalReport by remember { mutableStateOf<Result<ru.dikora.app.data.journal.JournalIntegrityReport>?>(null) }
            LaunchedEffect(context, refresh) {
                journalReport = null
                journalReport = withContext(Dispatchers.IO) {
                    try {
                        Result.success(ru.dikora.app.data.journal.inspectJournalIntegrity(context))
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (e: Exception) { Result.failure(e) }
                }
            }
            val journalData = journalReport?.getOrNull()
            CenterRow("Журнал", if (journalReport == null) "Проверка" else if (journalData == null) "Ошибка чтения" else "Чтение успешно", null)
            if (journalData != null) {
                CenterRow("События без выезда", journalData.orphanEvents.toString(), null)
                CenterRow("Неверные связи фотографий", journalData.invalidPhotoLinks.toString(), null)
                CenterRow("Недоступные или пустые фотофайлы", journalData.missingPhotoFiles.toString(), null)
                CenterRow("Фотографии в журнале", journalData.photos.toString(), null)
            }
            var safetyReport by remember { mutableStateOf<Result<ru.dikora.app.data.safety.SafetyIntegrityReport>?>(null) }
            LaunchedEffect(context, refresh) {
                safetyReport = null
                safetyReport = withContext(Dispatchers.IO) {
                    when (val loaded = ru.dikora.app.data.safety.SharedPreferencesSafetyStorage(context).load()) {
                        is ru.dikora.app.data.safety.SafetyLoadResult.Success -> Result.success(
                            ru.dikora.app.data.safety.inspectSafetyIntegrity(loaded.snapshot, System.currentTimeMillis()))
                        is ru.dikora.app.data.safety.SafetyLoadResult.Failure -> Result.failure(IllegalStateException(loaded.message))
                    }
                }
            }
            val safetyData = safetyReport?.getOrNull()
            CenterRow("Безопасность", if (safetyReport == null) "Проверка" else if (safetyData == null) "Ошибка чтения" else "Чтение успешно", null)
            if (safetyData != null) {
                CenterRow("Активные планы безопасности", safetyData.activePlans.toString(), null)
                CenterRow("Без контрольного времени", safetyData.missingDeadlines.toString(), null)
                CenterRow("Срок приближается", safetyData.approachingDeadlines.toString(), null)
                CenterRow("Срок наступил", safetyData.dueDeadlines.toString(), null)
                CenterRow("Неотмеченные пункты", safetyData.uncheckedItems.toString(), null)
                CenterParagraph("Состояние на момент проверки. Не подтверждает безопасность людей или доставку напоминаний.")
            }
            var knowledgeReport by remember { mutableStateOf<Result<ru.dikora.app.data.knowledge.KnowledgeIntegrityReport>?>(null) }
            LaunchedEffect(context, refresh) {
                knowledgeReport = null
                knowledgeReport = withContext(Dispatchers.IO) { ru.dikora.app.data.knowledge.inspectKnowledgeIntegrity(context) }
            }
            val knowledgeData = knowledgeReport?.getOrNull()
            CenterRow("Энциклопедия", if (knowledgeReport == null) "Проверка" else if (knowledgeData == null) "Ошибка чтения" else if (knowledgeData.catalogFromBundle) "Встроенный каталог" else "Локальный каталог", null)
            if (knowledgeData != null) {
                CenterRow("Материалы", knowledgeData.articles.toString(), null)
                CenterRow("Личные записи без материала", knowledgeData.personalRecordsWithoutArticle?.toString() ?: "Не проверено", "Возможны записи прежних версий каталога")
                CenterRow("Ссылки подборок без материала", knowledgeData.collectionReferencesWithoutArticle?.toString() ?: "Не проверено", null)
                CenterParagraph("Сверка с доступным каталогом без его обновления. Отсутствие материала не означает потерю личной записи.")
            }
            TripLinkIntegrityPanel(context, refresh)
            var backupReport by remember { mutableStateOf<ru.dikora.app.data.backup.BackupValidationReport?>(null) }
            var backupBusy by remember { mutableStateOf(false) }
            var backupError by remember { mutableStateOf<String?>(null) }
            val backupScope = rememberCoroutineScope()
            val backupPicker = androidx.activity.compose.rememberLauncherForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    backupBusy = true
                    backupReport = null
                    backupError = null
                    backupScope.launch {
                        try {
                            backupReport = ru.dikora.app.data.backup.BackupArchiveManager(context).validate(uri)
                        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                        catch (e: Exception) { backupError = "Не удалось проверить архив" }
                        finally { backupBusy = false }
                    }
                }
            }
            CenterRow("Резервный архив", if (backupBusy) "Проверка" else backupReport?.status?.name ?: if (backupError != null) "Ошибка чтения" else "Не выбран", null)
            backupReport?.let { archive ->
                CenterRow("Структура ZIP", archive.archiveStructure.name, null)
                CenterRow("Контроль CRC", archive.crcIntegrity.name, null)
                CenterRow("Контроль SHA-256", archive.sha256Integrity.name, null)
                CenterRow("Связи записей", archive.relationshipValidation.name, null)
                CenterRow("Медиафайлы", archive.mediaValidation.name, null)
                CenterRow("Готовность восстановления", archive.restoreReadiness.name, null)
                CenterRow("Предупреждения", archive.warnings.size.toString(), null)
                CenterRow("Ошибки", archive.errors.size.toString(), null)
            }
            OutlinedButton(onClick = { backupPicker.launch(arrayOf("application/zip", "application/octet-stream")) }, enabled = !backupBusy, modifier = Modifier.fillMaxWidth()) { Text("Проверить резервный архив") }
            CenterParagraph("Проверяется только выбранный файл. Восстановление не запускается.")
            val levels = listOf(
                ControlCenterModule.MAP to integrityLevel(current != null, current?.isFailure == true, data?.missingPlanLinks == null, data?.let { it.danglingRouteLinks > 0 || (it.missingPlanLinks ?: 0) > 0 || it.incompleteRoutes > 0 } == true),
                ControlCenterModule.GEAR to integrityLevel(gearReport != null, gearReport?.isFailure == true, gearData?.missingKitReferences == null, gearData?.let { it.missingItemReferences > 0 || (it.missingKitReferences ?: 0) > 0 || it.emptyKits > 0 } == true),
                ControlCenterModule.JOURNAL to integrityLevel(journalReport != null, journalReport?.isFailure == true, false, journalData?.let { it.orphanEvents > 0 || it.invalidPhotoLinks > 0 || it.missingPhotoFiles > 0 } == true),
                ControlCenterModule.SAFETY to integrityLevel(safetyReport != null, safetyReport?.isFailure == true, false, safetyData?.let { it.missingDeadlines > 0 || it.approachingDeadlines > 0 } == true, (safetyData?.dueDeadlines ?: 0) > 0),
                ControlCenterModule.KNOWLEDGE to integrityLevel(knowledgeReport != null, knowledgeReport?.isFailure == true, knowledgeData?.let { it.catalogFromBundle || it.personalRecordsWithoutArticle == null || it.collectionReferencesWithoutArticle == null } == true, knowledgeData?.let { (it.personalRecordsWithoutArticle ?: 0) > 0 || (it.collectionReferencesWithoutArticle ?: 0) > 0 } == true)
            )
            val summary = IntegritySummary(levels.map { it.second })
            CenterRow("Сводка локальных проверок", "${summary.clearCount} из ${levels.size} без замечаний", "Требуют внимания: ${summary.attentionCount}; неизвестно или проверяется: ${summary.unknownCount}")
            levels.sortedBy { when (it.second) {
                IntegrityLevel.URGENT -> 0
                IntegrityLevel.UNAVAILABLE -> 1
                IntegrityLevel.ATTENTION -> 2
                IntegrityLevel.PARTIAL -> 3
                IntegrityLevel.CHECKING -> 4
                IntegrityLevel.CLEAR -> 5
            } }.forEach { (module, level) ->
                TextButton(onClick = { onOpenModule(module) }, modifier = Modifier.fillMaxWidth()) {
                    Text(module.title + " · " + when (level) {
                        IntegrityLevel.URGENT -> "Проверить срок"
                        IntegrityLevel.UNAVAILABLE -> "Недоступно"
                        IntegrityLevel.ATTENTION -> "Требует внимания"
                        IntegrityLevel.PARTIAL -> "Неполная проверка"
                        IntegrityLevel.CHECKING -> "Проверяется"
                        IntegrityLevel.CLEAR -> "Без замечаний"
                    })
                }
            }
            CenterParagraph("Сводка не включает выбранный архив и не является гарантией целостности всех данных.")
            CenterParagraph("Проверка только для чтения. Планы и маршруты читаются последовательно.")
            OutlinedButton(onClick = { refresh++ }, enabled = current != null, modifier = Modifier.fillMaxWidth()) { Text("Повторить диагностику") }
        }
        Spacer(Modifier.height(18.dp))
        CenterSection("Настройки приложения") {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Тема оформления", fontWeight = FontWeight.SemiBold)
                    Text(if (darkTheme) "Тёмная" else "Светлая", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = darkTheme, onCheckedChange = onDarkThemeChange)
            }
            CenterRow("Версия приложения", version ?: "Не удалось определить", null)
        }
        Spacer(Modifier.height(18.dp))
        CenterSection("Приватность") {
            CenterParagraph("MAP хранит созданные пользователем места и координаты локально в хранилище приложения. WEATHER может сохранять выбранное место и координаты в личных погодных записях; GPS используется только в отдельных действиях по запросу пользователя.")
            CenterParagraph("JOURNAL и прикреплённые к записям фотографии хранятся в локальной базе/файлах приложения. COMMUNITY содержит личный профиль и черновики на устройстве. В этой версии черновик можно подготовить только локально; серверная публикация не подключена. Перед локальной подготовкой отдельно проверь текст, фотографии и координаты.")
            CenterParagraph("Сетевой обмен личными записями и публикация COMMUNITY на сервер здесь не настроены. Подтверждённой облачной синхронизации или резервной копии нет. Отдельных настроек приватности для MAP и WEATHER в интерфейсе не найдено: кнопки ниже открывают сами модули, а не выдуманные переключатели.")
            OutlinedButton(onClick = onOpenCommunityPrivacy, modifier = Modifier.fillMaxWidth()) { Text("Открыть COMMUNITY и проверить публикации") }
            OutlinedButton(onClick = { onOpenModule(ControlCenterModule.MAP) }, modifier = Modifier.fillMaxWidth()) { Text("Перейти к приватным местам MAP") }
            OutlinedButton(onClick = { onOpenModule(ControlCenterModule.WEATHER) }, modifier = Modifier.fillMaxWidth()) { Text("Открыть WEATHER и его места") }
        }
        Spacer(Modifier.height(18.dp))
        CenterSection("Мои данные") {
            CenterParagraph("Количество указано только там, где экран получил успешный результат чтения локального хранилища. Неуспешное чтение не считается нулём; журнальный список не подсчитывается в этом обзоре, пока его загрузка не подтверждена отдельно.")
            moduleInfo.forEach { info ->
                Card(
                    onClick = { onOpenModule(info.module) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(info.module.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(info.module.title, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text(info.state, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(info.module.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp))
                        if (info.countLabel != null) Text(info.countLabel, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
                        if (info.detail != null) Text(info.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                        Text("Открыть модуль →", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        CenterSection("Состояние приложения") {
            CenterParagraph("Состояние отражает чтение при открытии этого экрана; постоянного мониторинга или фоновых проверок нет.")
            storeStates.forEach { CenterRow(it.title, it.state, it.detail) }
            CenterRow("Офлайн", "Локальные записи доступны на устройстве", "Встроенные материалы KNOWLEDGE доступны из каталога приложения; карты и прогнозы зависят от подключённых источников и локального кэша.")
            CenterRow("DIKORA INTELLIGENCE", "Локальный модуль", "Ответы могут строиться по доступным локальным данным. Это не облачная синхронизация и не гарантия полноты.")
        }
        Spacer(Modifier.height(18.dp))
        CenterSection("Помощь и информация") {
            CenterParagraph("DIKORA можно использовать как гостевой локальный профиль: регистрация не требуется. Данные модулей и фотографии находятся в хранилище приложения; удаление приложения или потеря устройства могут привести к потере данных. Подтверждённой облачной копии нет.")
            CenterParagraph("Координаты добавляются для отдельных мест MAP/действий GPS. Перед локальной подготовкой COMMUNITY-материала приложение показывает проверку фотографий, текста и координат; серверная публикация в этой версии не подключена.")
            Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Назад в профиль") }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun CenterSection(title: String, content: @Composable () -> Unit) {
    Column {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
        Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(4.dp)) { content() }
        }
    }
}

@Composable
private fun CenterParagraph(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
}

@Composable
private fun CenterRow(title: String, value: String, detail: String?) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun YearReviewExportButton(review: ru.dikora.app.data.journal.YearReview, catchAvailable: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        val report = pending
        pending = null
        if (uri != null && report != null) {
            busy = true
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val stream = context.contentResolver.openOutputStream(uri, "wt")
                            ?: error("Output unavailable")
                        stream.use { it.write(report.toByteArray(Charsets.UTF_8)) }
                    }
                    message = "Отчёт сохранён"
                } catch (e: kotlinx.coroutines.CancellationException) {
                    withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) {
                        ru.dikora.app.ui.components.deleteCurrentDocument(context, uri)
                    }
                    throw e
                } catch (e: Exception) {
                    val deleted = withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) {
                        ru.dikora.app.ui.components.deleteCurrentDocument(context, uri)
                    }
                    message = if (deleted) "Не удалось сохранить отчёт; неполный файл удалён"
                    else "Не удалось сохранить отчёт; проверь и удали неполный файл вручную"
                }
                finally { busy = false }
            }
        }
    }
    OutlinedButton(enabled = !busy && pending == null, modifier = Modifier.fillMaxWidth(), onClick = {
        pending = ru.dikora.app.data.journal.formatYearReviewReport(review, catchAvailable)
        message = null
        try { launcher.launch("DIKORA-${review.year}.txt") }
        catch (e: Exception) { pending = null; message = "Не удалось открыть выбор файла" }
    }) { Text("Сохранить отчёт TXT") }
    Text("Файл содержит сводную личную статистику без координат и заметок.", style = MaterialTheme.typography.bodySmall)
    message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
}
