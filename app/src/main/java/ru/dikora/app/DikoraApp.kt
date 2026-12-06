package ru.dikora.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.core.view.WindowCompat
import androidx.compose.ui.graphics.toArgb
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.LocalPlaceRepository
import ru.dikora.app.data.InternalPlacePhotoStorage
import ru.dikora.app.data.PlaceRepository
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.JournalPlaceVisitHistorySource
import ru.dikora.app.data.PlaceVisitHistorySource
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.gear.InternalGearPhotoStorage
import ru.dikora.app.data.gear.SharedPreferencesGearStorage
import ru.dikora.app.data.planner.PlannerJournalLaunch
import ru.dikora.app.data.planner.PlannerOutingSummary
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage
import ru.dikora.app.data.knowledge.AssetKnowledgeCatalogProvider
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.knowledge.SharedPreferencesKnowledgeCatalogStorage
import ru.dikora.app.data.knowledge.SharedPreferencesKnowledgePersonalStorage
import ru.dikora.app.data.safety.SafetyReminderScheduler
import ru.dikora.app.data.safety.SafetyRepository
import ru.dikora.app.data.safety.SharedPreferencesSafetyStorage
import ru.dikora.app.data.journal.InternalJournalPhotoStore
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.journal.JournalGearRepository
import ru.dikora.app.data.journal.SharedPreferencesJournalGearStorage
import ru.dikora.app.data.journal.JournalRepository
import ru.dikora.app.ui.screens.GearScreen
import ru.dikora.app.ui.screens.JournalScreen
import ru.dikora.app.ui.screens.HomeScreen
import ru.dikora.app.ui.screens.PlacesScreen
import ru.dikora.app.ui.screens.ProfileScreen
import ru.dikora.app.ui.screens.PlannerScreen
import ru.dikora.app.ui.screens.KnowledgeScreen
import ru.dikora.app.ui.screens.SafetyScreen
import ru.dikora.app.ui.components.LocalExportCoordinatorHost
import ru.dikora.app.ui.theme.DikoraTheme
import ru.dikora.app.ui.theme.DikoraPalette
import ru.dikora.app.ui.theme.DikoraTokens

enum class AppTab(val title: String, val icon: ImageVector) {
    HOME("Главная", Icons.Rounded.Home),
    DIARY("Дневник", Icons.Rounded.MenuBook),
    PLACES("Места", Icons.Rounded.Place),
    PROFILE("Профиль", Icons.Rounded.Person)
}

@Composable
fun DikoraApp() {
    val context = LocalContext.current
    val store = remember { LocalStore(context.applicationContext) }
    val placeRepository = remember {
        LocalPlaceRepository(store, InternalPlacePhotoStorage(context.applicationContext))
    }
    val placeVisitStore = remember { PlaceVisitStore(context.applicationContext) }
    val journalRepository = remember {
        JournalRepository(JournalDatabase.get(context), InternalJournalPhotoStore(context), placeVisitStore)
    }
    val journalGearRepository = remember {
        JournalGearRepository(SharedPreferencesJournalGearStorage(context.applicationContext))
    }
    val placeVisitHistorySource = remember(journalRepository) { JournalPlaceVisitHistorySource(journalRepository) }
    val gearRepository = remember {
        GearRepository(SharedPreferencesGearStorage(context.applicationContext), InternalGearPhotoStorage(context.applicationContext))
    }
    val plannerRepository = remember { PlannerRepository(SharedPreferencesPlannerStorage(context.applicationContext)) }
    val knowledgeRepository = remember {
        KnowledgeRepository(
            SharedPreferencesKnowledgeCatalogStorage(context.applicationContext),
            SharedPreferencesKnowledgePersonalStorage(context.applicationContext),
            AssetKnowledgeCatalogProvider(context.applicationContext)
        )
    }
    val safetyRepository = remember { SafetyRepository(SharedPreferencesSafetyStorage(context.applicationContext)) }
    val safetyReminderScheduler = remember { SafetyReminderScheduler(context.applicationContext) }
    var darkTheme by remember { mutableStateOf(store.isDarkTheme) }
    var showSplash by remember { mutableStateOf(true) }
    var welcomeDone by remember { mutableStateOf(store.hasCompletedWelcome) }
    var selectedTab by remember { mutableStateOf(AppTab.HOME) }
    var journalDestinationId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        delay(1000)
        showSplash = false
    }

    LocalExportCoordinatorHost(
        prepare = { request ->
            when (request.module) {
                "JOURNAL" -> ru.dikora.app.data.export.resolveJournalExport(request, journalRepository, journalGearRepository)
                "MAP" -> ru.dikora.app.data.export.resolveMapExport(request, placeRepository)
                "GEAR" -> ru.dikora.app.data.export.resolveGearExport(request, gearRepository)
                "PLANNER" -> ru.dikora.app.data.export.resolvePlannerExport(request, plannerRepository)
                "KNOWLEDGE" -> ru.dikora.app.data.export.resolveKnowledgeExport(request, knowledgeRepository)
                "SAFETY" -> ru.dikora.app.data.export.resolveSafetyExport(request, safetyRepository)
                else -> error("Неизвестный модуль экспорта.")
            }
        }
    ) {
      DikoraTheme(darkTheme = darkTheme) {
        val activity = context as? Activity
        val colorScheme = MaterialTheme.colorScheme
        SideEffect {
            activity?.window?.let { window ->
                window.statusBarColor = colorScheme.background.toArgb()
                window.navigationBarColor = colorScheme.surface.toArgb()
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
        when {
            showSplash -> SplashScreen()
            !welcomeDone -> WelcomeScreen {
                store.hasCompletedWelcome = true
                welcomeDone = true
            }
            else -> MainShell(
                selectedTab = selectedTab,
                onSelectTab = { selectedTab = it },
                placeRepository = placeRepository,
                journalRepository = journalRepository,
                journalGearRepository = journalGearRepository,
                placeVisitHistorySource = placeVisitHistorySource,
                placeVisitStore = placeVisitStore,
                gearRepository = gearRepository,
                plannerRepository = plannerRepository,
                knowledgeRepository = knowledgeRepository,
                safetyRepository = safetyRepository,
                safetyReminderScheduler = safetyReminderScheduler,
                journalDestinationId = journalDestinationId,
                onJournalDestinationConsumed = { journalDestinationId = null },
                onOpenJournalOuting = { id ->
                    journalDestinationId = id
                    selectedTab = AppTab.DIARY
                },
                darkTheme = darkTheme,
                onDarkThemeChange = {
                    darkTheme = it
                    store.isDarkTheme = it
                }
            )
        }
      }
    }
}

@Composable
private fun SplashScreen() {
    Box(
        modifier = Modifier.fillMaxSize().background(
            Brush.linearGradient(listOf(DikoraPalette.ForestGreen, DikoraPalette.NatureGreen, DikoraPalette.ForestGreen))
        ).windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            LogoMark(size = 74.dp, inverse = true)
            Spacer(Modifier.height(DikoraTokens.pageGutter))
            Text("DIKORA", color = DikoraPalette.WarmIvory, fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = 5.sp)
            Spacer(Modifier.height(DikoraTokens.spaceSmall))
            Text("ЛИЧНЫЕ ИНСТРУМЕНТЫ ДЛЯ ВЫЕЗДОВ", color = DikoraPalette.MistGreen, fontSize = 11.sp, letterSpacing = 1.4.sp)
        }
    }
}

@Composable
private fun WelcomeScreen(onContinue: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().background(colors.background)) {
        Column(
            Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(WindowInsets.safeDrawing.asPaddingValues())
                .padding(horizontal = 26.dp, vertical = 24.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LogoMark(size = 42.dp)
                Text("DIKORA", modifier = Modifier.padding(start = 12.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            }
            Spacer(Modifier.height(30.dp))
            Surface(
                modifier = Modifier.fillMaxWidth().heightIn(min = 260.dp),
                shape = DikoraTokens.heroRadius,
                color = colors.primary
            ) {
                Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(DikoraPalette.ForestGreen, DikoraPalette.NatureGreen)))) {
                    Box(Modifier.align(Alignment.TopEnd).padding(24.dp).size(110.dp).background(DikoraPalette.LimeAccent.copy(alpha = 0.13f), CircleShape))
                    Box(Modifier.align(Alignment.BottomStart).padding(start = 34.dp, bottom = 30.dp).size(78.dp).background(DikoraPalette.WarmIvory.copy(alpha = 0.14f), CircleShape))
                    Column(Modifier.align(Alignment.Center).padding(30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        LogoMark(size = 62.dp, inverse = true)
                        Spacer(Modifier.height(16.dp))
                        Text("DIKORA", color = Color.White, fontSize = 12.sp, letterSpacing = 2.4.sp, fontWeight = FontWeight.SemiBold)
                        Text("Работает офлайн", color = DikoraPalette.SoftIvory, fontSize = 22.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
            Spacer(Modifier.height(30.dp))
            Text("Личные инструменты\nдля выездов на природу.", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, lineHeight = 35.sp)
            Spacer(Modifier.height(12.dp))
            Text(
                "Планируй выезды, сохраняй места и записи. Личные данные остаются на устройстве.",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurfaceVariant,
                lineHeight = 25.sp
            )
            Spacer(Modifier.height(28.dp))
            androidx.compose.material3.Button(
                onClick = onContinue,
                modifier = Modifier.fillMaxWidth().height(DikoraTokens.controlHeight),
                shape = DikoraTokens.controlRadius
            ) {
                Text("Продолжить как гость", fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(12.dp))
            Text("Без регистрации и подключения к интернету", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun MainShell(
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    placeRepository: PlaceRepository,
    journalRepository: JournalRepository,
    journalGearRepository: JournalGearRepository,
    placeVisitHistorySource: PlaceVisitHistorySource,
    placeVisitStore: PlaceVisitStore,
    gearRepository: GearRepository,
    plannerRepository: PlannerRepository,
    knowledgeRepository: KnowledgeRepository,
    safetyRepository: SafetyRepository,
    safetyReminderScheduler: SafetyReminderScheduler,
    journalDestinationId: String?,
    onJournalDestinationConsumed: () -> Unit,
    onOpenJournalOuting: (String) -> Unit,
    darkTheme: Boolean,
    onDarkThemeChange: (Boolean) -> Unit
) {
    var showGear by remember { mutableStateOf(false) }
    var showPlanner by remember { mutableStateOf(false) }
    var showKnowledge by remember { mutableStateOf(false) }
    var showSafety by remember { mutableStateOf(false) }
    var plannerLaunch by remember { mutableStateOf<PlannerJournalLaunch?>(null) }
    val liveOutingEntities by journalRepository.observeOutings().collectAsState(initial = emptyList())
    val liveOutings = remember(liveOutingEntities) {
        liveOutingEntities.map { outing -> PlannerOutingSummary(outing.id, outing.title, outing.startedAt, outing.status.label) }
    }
    BackHandler(enabled = showGear || showPlanner || showKnowledge || showSafety) {
        showGear = false
        showPlanner = false
        showKnowledge = false
        showSafety = false
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (!showGear && !showPlanner && !showKnowledge && !showSafety) {
                DikoraBottomNavigation(selectedTab, onSelectTab)
            }
        }
    ) { padding ->
        if (showGear) {
            Box(Modifier.fillMaxSize().padding(padding)) {
                GearScreen(repository = gearRepository, onBack = { showGear = false })
            }
        } else if (showPlanner) {
            Box(Modifier.fillMaxSize().padding(padding)) {
                PlannerScreen(
                    repository = plannerRepository,
                    placeRepository = placeRepository,
                    gearRepository = gearRepository,
                    liveOutings = liveOutings,
                    onBack = { showPlanner = false },
                    onStartOuting = { launch ->
                        plannerLaunch = launch
                        showPlanner = false
                        onSelectTab(AppTab.DIARY)
                    }
                )
            }
        } else if (showKnowledge) {
            Box(Modifier.fillMaxSize().padding(padding)) {
                KnowledgeScreen(repository = knowledgeRepository, onBack = { showKnowledge = false })
            }
        } else if (showSafety) {
            Box(Modifier.fillMaxSize().padding(padding)) {
                SafetyScreen(repository = safetyRepository, reminderScheduler = safetyReminderScheduler, onBack = { showSafety = false })
            }
        } else AnimatedContent(
            targetState = selectedTab,
            modifier = Modifier.fillMaxSize().padding(padding),
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "tab_transition"
        ) { tab ->
            when (tab) {
                AppTab.HOME -> HomeScreen(
                    onNavigate = onSelectTab,
                    onOpenGear = { showGear = true },
                    onOpenPlanner = { showPlanner = true },
                    onOpenKnowledge = { showKnowledge = true },
                    onOpenSafety = { showSafety = true }
                )
                AppTab.DIARY -> JournalScreen(
                    repository = journalRepository,
                    gearRepository = gearRepository,
                    journalGearRepository = journalGearRepository,
                    placeRepository = placeRepository,
                    placeVisitStore = placeVisitStore,
                    initialOutingId = journalDestinationId,
                    onInitialOutingConsumed = onJournalDestinationConsumed,
                    plannerLaunch = plannerLaunch,
                    onPlannerLaunchConsumed = { plannerLaunch = null },
                    onPlannerOutingCreated = { planId, outingId -> plannerRepository.linkOuting(planId, outingId).map { Unit } }
                )
                AppTab.PLACES -> PlacesScreen(
                    repository = placeRepository,
                    historySource = placeVisitHistorySource,
                    placeVisitStore = placeVisitStore,
                    onOpenOuting = onOpenJournalOuting
                )
                AppTab.PROFILE -> ProfileScreen(darkTheme, onDarkThemeChange)
            }
        }
    }
}

@Composable
private fun DikoraBottomNavigation(selectedTab: AppTab, onSelectTab: (AppTab) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
        AppTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = selectedTab == tab,
                onClick = { onSelectTab(tab) },
                icon = { Icon(tab.icon, contentDescription = tab.title) },
                label = { Text(tab.title) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f),
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}

@Composable
fun LogoMark(size: androidx.compose.ui.unit.Dp, inverse: Boolean = false) {
    val background = if (inverse) DikoraPalette.WarmIvory else DikoraPalette.ForestGreen
    val foreground = if (inverse) DikoraPalette.ForestGreen else DikoraPalette.WarmIvory
    Box(
        modifier = Modifier.size(size).background(background, RoundedCornerShape(size * 0.29f)),
        contentAlignment = Alignment.Center
    ) {
        Text("D", color = foreground, fontSize = (size.value * 0.62f).sp, fontWeight = FontWeight.Black, lineHeight = (size.value * 0.72f).sp)
        Box(Modifier.align(Alignment.BottomEnd).padding(end = size * 0.16f, bottom = size * 0.14f).size(size * 0.12f).background(DikoraPalette.LimeAccent, CircleShape))
    }
}
