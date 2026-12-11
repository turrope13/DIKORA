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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.LocalPlaceRepository
import ru.dikora.app.data.InternalPlacePhotoStorage
import ru.dikora.app.data.PlaceRepository
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.JournalPlaceVisitHistorySource
import ru.dikora.app.data.PlaceVisitHistorySource
import ru.dikora.app.data.gear.GearFavoriteStore
import ru.dikora.app.data.gear.GearMaintenanceStore
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.gear.InternalGearPhotoStorage
import ru.dikora.app.data.search.GlobalSearchCoordinator
import ru.dikora.app.data.search.GlobalSearchResult
import ru.dikora.app.data.search.GlobalSearchTarget
import ru.dikora.app.data.gear.SharedPreferencesGearStorage
import ru.dikora.app.data.planner.PlannerFavoriteStore
import ru.dikora.app.data.planner.PlannerGearPreparationStore
import ru.dikora.app.data.planner.PlannerTripLinkType
import ru.dikora.app.data.planner.PlannerTripLinksStore
import ru.dikora.app.data.planner.PlannerTripLinksWriteResult
import ru.dikora.app.data.planner.PlannerTripType
import ru.dikora.app.data.planner.PlannerJournalLaunch
import ru.dikora.app.ui.PlannerJournalLaunchSaver
import ru.dikora.app.ui.TabHistoryPolicy
import ru.dikora.app.data.planner.PlannerOutingSummary
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage
import ru.dikora.app.data.knowledge.AssetKnowledgeCatalogProvider
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.knowledge.KnowledgeCollectionRepository
import ru.dikora.app.data.knowledge.SharedPreferencesKnowledgeCollectionStorage
import ru.dikora.app.data.knowledge.SharedPreferencesKnowledgeCatalogStorage
import ru.dikora.app.data.knowledge.SharedPreferencesKnowledgePersonalStorage
import ru.dikora.app.ui.screens.KnowledgeCollectionCreateRetry
import ru.dikora.app.data.safety.SafetyPlanDraft
import ru.dikora.app.data.safety.SafetyTripType
import ru.dikora.app.data.safety.SafetyReminderScheduler
import ru.dikora.app.data.safety.SafetyRepository
import ru.dikora.app.data.safety.SharedPreferencesSafetyStorage
import ru.dikora.app.data.weather.SharedPreferencesWeatherStorage
import ru.dikora.app.data.weather.WeatherPhotoStore
import ru.dikora.app.data.weather.WeatherRepository
import ru.dikora.app.data.weather.WeatherLoadResult
import ru.dikora.app.data.community.CommunityPhotoStore
import ru.dikora.app.data.community.CommunityReference
import ru.dikora.app.data.community.CommunityReferenceKind
import ru.dikora.app.data.community.CommunityRepository
import ru.dikora.app.data.community.CommunityLoadResult
import ru.dikora.app.data.community.SharedPreferencesCommunityStorage
import ru.dikora.app.data.ai.AiContextGateway
import ru.dikora.app.data.ai.AiLaunchContext
import ru.dikora.app.data.ai.AiModule
import ru.dikora.app.data.ai.AiRepository
import ru.dikora.app.data.ai.AiSource
import ru.dikora.app.data.ai.sanitizeAiText
import ru.dikora.app.data.ai.SharedPreferencesAiStorage
import ru.dikora.app.data.journal.InternalJournalPhotoStore
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.journal.JournalGearRepository
import ru.dikora.app.data.journal.JournalFavoriteStore
import ru.dikora.app.data.journal.SharedPreferencesJournalGearStorage
import ru.dikora.app.data.journal.JournalRepository
import ru.dikora.app.ui.screens.GearScreen
import ru.dikora.app.ui.screens.FeatureCatalogScreen
import ru.dikora.app.ui.screens.JournalScreen
import ru.dikora.app.ui.screens.HomeScreen
import ru.dikora.app.ui.screens.PlacesScreen
import ru.dikora.app.ui.screens.ProfileScreen
import ru.dikora.app.ui.screens.PlannerScreen
import ru.dikora.app.ui.screens.PlannerWorkspaceSection
import ru.dikora.app.ui.screens.FieldModeScreen
import ru.dikora.app.ui.screens.GlobalSearchScreen
import ru.dikora.app.ui.screens.KnowledgeScreen
import ru.dikora.app.ui.screens.SafetyScreen
import ru.dikora.app.ui.screens.WeatherScreen
import ru.dikora.app.ui.screens.CommunityScreen
import ru.dikora.app.ui.screens.AiAssistantScreen
import ru.dikora.app.ui.screens.PersonalControlCenterScreen
import ru.dikora.app.ui.screens.ControlCenterModule
import ru.dikora.app.ui.screens.ControlCenterModuleInfo
import ru.dikora.app.ui.screens.ControlCenterStoreState
import ru.dikora.app.ui.screens.BackupCenterScreen
import ru.dikora.app.ui.screens.OfflineCenterScreen
import ru.dikora.app.ui.components.LocalExportCoordinatorHost
import ru.dikora.app.ui.theme.DikoraTheme
import ru.dikora.app.ui.theme.DikoraPalette
import ru.dikora.app.ui.theme.DikoraTokens

enum class AppTab(val title: String, val icon: ImageVector) {
    HOME("Главная", Icons.Rounded.Home),
    DIARY("Дневник", Icons.AutoMirrored.Rounded.MenuBook),
    PLACES("Карта", Icons.Rounded.Place),
    PROFILE("Профиль", Icons.Rounded.Person)
}

private val rootTabHistoryPolicy = TabHistoryPolicy(AppTab.entries.map { it.name }.toSet(), AppTab.HOME.name)

internal enum class FieldModeOrigin { SHELL, PLANNER, JOURNAL, PLACES }
internal data class FieldModeReturnContext(
    val origin: FieldModeOrigin,
    val planId: String?,
    val outingId: String?,
    val placeId: String?
)

internal val FieldModeContextSaver = listSaver<FieldModeReturnContext?, String>(
    save = { route -> route?.let { listOf(it.origin.name, it.planId.orEmpty(), it.outingId.orEmpty(), it.placeId.orEmpty()) }.orEmpty() },
    restore = { values ->
        if (values.size != 4) null else FieldModeOrigin.entries.firstOrNull { it.name == values[0] }?.let { origin ->
            FieldModeReturnContext(origin, values[1].ifEmpty { null }, values[2].ifEmpty { null }, values[3].ifEmpty { null })
        }
    }
)

internal val SafetyPlanDraftSaver = listSaver<SafetyPlanDraft?, String>(
    save = { draft -> draft?.let {
        listOf(it.id.orEmpty(), it.title, it.type.name, it.place,
            it.returnAt?.toString().orEmpty(), it.participants, it.trustedContact, it.notes)
    }.orEmpty() },
    restore = { values ->
        if (values.size != 8) null else SafetyTripType.entries.firstOrNull { it.name == values[2] }?.let { type ->
            SafetyPlanDraft(id = values[0].ifEmpty { null }, title = values[1], type = type,
                place = values[3], returnAt = values[4].toLongOrNull(), participants = values[5],
                trustedContact = values[6], notes = values[7])
        }
    }
)

internal val AiLaunchContextSaver = listSaver<AiLaunchContext, String>(
    save = { listOf(it.module?.name.orEmpty(), it.recordId.orEmpty(), it.title.orEmpty()) },
    restore = { values ->
        if (values.size != 3) null else {
            val name = values[0]
            val module = AiModule.entries.firstOrNull { it.name == name }
            if (name.isNotEmpty() && module == null) null
            else AiLaunchContext(module, values[1].ifEmpty { null }, values[2].ifEmpty { null })
        }
    }
)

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
    val journalFavoriteStore = remember { JournalFavoriteStore(context.applicationContext) }
    val placeVisitHistorySource = remember(journalRepository) { JournalPlaceVisitHistorySource(journalRepository) }
    val gearRepository = remember {
        GearRepository(SharedPreferencesGearStorage(context.applicationContext), InternalGearPhotoStorage(context.applicationContext))
    }
    val gearFavoriteStore = remember { GearFavoriteStore(context.applicationContext) }
    val gearMaintenanceStore = remember { GearMaintenanceStore(context.applicationContext) }
    val plannerGearPreparationStore = remember { PlannerGearPreparationStore(context.applicationContext) }
    val plannerTripLinksStore = remember { PlannerTripLinksStore(context.applicationContext) }
    val plannerFavoriteStore = remember { PlannerFavoriteStore(context.applicationContext) }
    val plannerRepository = remember { PlannerRepository(SharedPreferencesPlannerStorage(context.applicationContext)) }
    val knowledgeRepository = remember {
        KnowledgeRepository(
            SharedPreferencesKnowledgeCatalogStorage(context.applicationContext),
            SharedPreferencesKnowledgePersonalStorage(context.applicationContext),
            AssetKnowledgeCatalogProvider(context.applicationContext)
        )
    }
    val knowledgeCollectionRepository = remember {
        KnowledgeCollectionRepository(SharedPreferencesKnowledgeCollectionStorage(context.applicationContext))
    }
    val weatherRepository = remember {
        WeatherRepository(SharedPreferencesWeatherStorage(context.applicationContext), WeatherPhotoStore(context.applicationContext))
    }
    val communityRepository = remember {
        CommunityRepository(SharedPreferencesCommunityStorage(context.applicationContext), CommunityPhotoStore(context.applicationContext))
    }
    val safetyRepository = remember { SafetyRepository(SharedPreferencesSafetyStorage(context.applicationContext)) }
    val safetyReminderScheduler = remember { SafetyReminderScheduler(context.applicationContext) }
    var darkTheme by remember { mutableStateOf(store.isDarkTheme) }
    var showSplash by rememberSaveable { mutableStateOf(true) }
    var welcomeDone by remember { mutableStateOf(store.hasCompletedWelcome) }
    var selectedTab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    var tabHistory by rememberSaveable(stateSaver = listSaver<List<String>, String>(save = { it }, restore = { it.toList() })) { mutableStateOf(emptyList<String>()) }
    var collectionCreateRetry by remember { mutableStateOf<KnowledgeCollectionCreateRetry?>(null) }

    LaunchedEffect(showSplash) {
        if (showSplash) {
            delay(350)
            showSplash = false
        }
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
        SideEffect {
            activity?.window?.let { window ->
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !darkTheme && !showSplash
                    isAppearanceLightNavigationBars = !darkTheme && !showSplash
                }
            }
        }
        when {
            showSplash -> SplashScreen()
            !welcomeDone -> WelcomeScreen {
                store.hasCompletedWelcome = true
                welcomeDone = true
            }
            else -> {
                val globalSearchCoordinator = remember {
                    GlobalSearchCoordinator(
                        journalRepository, journalFavoriteStore, placeRepository, placeVisitStore,
                        gearRepository, gearFavoriteStore, plannerRepository, plannerFavoriteStore, plannerTripLinksStore,
                        knowledgeRepository, weatherRepository, safetyRepository, communityRepository
                    )
                }
                val aiRepository = remember {
                    val modelMgr = ru.dikora.app.data.ai.AiModelManager(context.applicationContext)
                    val localLlm = ru.dikora.app.data.ai.LocalLlmProvider(modelMgr)
                    AiRepository(
                        SharedPreferencesAiStorage(context.applicationContext),
                        AiContextGateway(journalRepository, placeRepository, placeVisitStore, gearRepository, gearMaintenanceStore, journalGearRepository,
                            plannerRepository, plannerGearPreparationStore, plannerTripLinksStore, knowledgeRepository, weatherRepository, safetyRepository, communityRepository),
                        localLlmProvider = localLlm
                    )
                }
                MainShell(
                selectedTab = selectedTab,
                onSelectTab = { next ->
                    tabHistory = rootTabHistoryPolicy.select(tabHistory, selectedTab.name, next.name)
                    selectedTab = next
                },
                onReturnToTab = { origin ->
                    tabHistory = rootTabHistoryPolicy.returnTo(tabHistory, selectedTab.name, origin.name)
                    selectedTab = origin
                },
                onBackTab = {
                    val step = rootTabHistoryPolicy.back(tabHistory, selectedTab.name)
                    tabHistory = step.remaining
                    selectedTab = AppTab.entries.firstOrNull { it.name == step.destination } ?: AppTab.HOME
                },
                hasTabHistory = rootTabHistoryPolicy.normalize(tabHistory, selectedTab.name).isNotEmpty(),
                placeRepository = placeRepository,
                journalRepository = journalRepository,
                journalGearRepository = journalGearRepository,
                journalFavoriteStore = journalFavoriteStore,
                placeVisitHistorySource = placeVisitHistorySource,
                placeVisitStore = placeVisitStore,
                gearRepository = gearRepository,
                gearFavoriteStore = gearFavoriteStore,
                gearMaintenanceStore = gearMaintenanceStore,
                plannerRepository = plannerRepository,
                plannerGearPreparationStore = plannerGearPreparationStore,
                plannerFavoriteStore = plannerFavoriteStore,
                plannerTripLinksStore = plannerTripLinksStore,
                globalSearchCoordinator = globalSearchCoordinator,
                knowledgeRepository = knowledgeRepository,
                knowledgeCollectionRepository = knowledgeCollectionRepository,
                collectionCreateRetry = collectionCreateRetry,
                onCollectionCreateRetryChange = { collectionCreateRetry = it },
                weatherRepository = weatherRepository,
                communityRepository = communityRepository,
                aiRepository = aiRepository,
                safetyRepository = safetyRepository,
                safetyReminderScheduler = safetyReminderScheduler,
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
            Text("DALVETER", color = DikoraPalette.WarmIvory, fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = 5.sp)
            Spacer(Modifier.height(DikoraTokens.spaceSmall))
            Text("Туда, где начинается свобода.", color = DikoraPalette.MistGreen, fontSize = 11.sp, letterSpacing = 1.4.sp)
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
                Text("DALVETER", modifier = Modifier.padding(start = 12.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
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
                        Text("DALVETER", color = Color.White, fontSize = 12.sp, letterSpacing = 2.4.sp, fontWeight = FontWeight.SemiBold)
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
                modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.controlHeight),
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
    onReturnToTab: (AppTab) -> Unit,
    onBackTab: () -> Unit,
    hasTabHistory: Boolean,
    placeRepository: PlaceRepository,
    journalRepository: JournalRepository,
    journalGearRepository: JournalGearRepository,
    journalFavoriteStore: JournalFavoriteStore,
    placeVisitHistorySource: PlaceVisitHistorySource,
    placeVisitStore: PlaceVisitStore,
    gearRepository: GearRepository,
    gearFavoriteStore: GearFavoriteStore,
    gearMaintenanceStore: GearMaintenanceStore,
    plannerRepository: PlannerRepository,
    plannerGearPreparationStore: PlannerGearPreparationStore,
    plannerFavoriteStore: PlannerFavoriteStore,
    plannerTripLinksStore: PlannerTripLinksStore,
    globalSearchCoordinator: GlobalSearchCoordinator,
    knowledgeRepository: KnowledgeRepository,
    knowledgeCollectionRepository: KnowledgeCollectionRepository,
    collectionCreateRetry: KnowledgeCollectionCreateRetry?,
    onCollectionCreateRetryChange: (KnowledgeCollectionCreateRetry?) -> Unit,
    weatherRepository: WeatherRepository,
    communityRepository: CommunityRepository,
    aiRepository: AiRepository,
    safetyRepository: SafetyRepository,
    safetyReminderScheduler: SafetyReminderScheduler,
    darkTheme: Boolean,
    onDarkThemeChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    var journalDestinationId by rememberSaveable { mutableStateOf<String?>(null) }
    var showGear by rememberSaveable { mutableStateOf(false) }
    var showPlanner by rememberSaveable { mutableStateOf(false) }
    val knowledgeTabState = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    var showKnowledge by rememberSaveable { mutableStateOf(false) }
    var showSafety by rememberSaveable { mutableStateOf(false) }
    var showWeather by rememberSaveable { mutableStateOf(false) }
    var showCommunity by rememberSaveable { mutableStateOf(false) }
    var showControlCenter by rememberSaveable { mutableStateOf(false) }
    var returnToControlCenter by rememberSaveable { mutableStateOf(false) }
    var controlCenterOriginTab by rememberSaveable { mutableStateOf(selectedTab) }
    var showOfflineCenter by rememberSaveable { mutableStateOf(false) }
    var showBackupCenter by rememberSaveable { mutableStateOf(false) }
    var returnToOfflineCenter by rememberSaveable { mutableStateOf(false) }
    var offlineCenterOriginTab by rememberSaveable { mutableStateOf(selectedTab) }
    var controlCenterModuleInfo by remember { mutableStateOf(ControlCenterModule.entries.map { ControlCenterModuleInfo(it, state = "Не проверено", detail = "Чтение выполняется при открытии центра управления.") }) }
    var controlCenterStoreStates by remember { mutableStateOf(listOf(ControlCenterStoreState("Локальные хранилища", "Не проверено", "Проверка выполняется при открытии центра управления."))) }
    var showAi by rememberSaveable { mutableStateOf(false) }
    var returnToKnowledgeAfterAiTab by rememberSaveable { mutableStateOf(false) }
    var aiLaunchContext by rememberSaveable(stateSaver = AiLaunchContextSaver) { mutableStateOf(AiLaunchContext()) }
    var pendingAiQuestion by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingAiKnowledgeArticleId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingSearchKnowledgeArticleId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingAiWeatherObservationId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCommunityOutingId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCommunityDraftId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCommunityProfile by rememberSaveable { mutableStateOf(false) }
    var pendingWeatherOutingId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingWeatherMapPlaceId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingWeatherPlanId by rememberSaveable { mutableStateOf<String?>(null) }
    var showFeatureCatalog by rememberSaveable { mutableStateOf(false) }
    var showGlobalSearch by rememberSaveable { mutableStateOf(false) }
    var globalSearchQuery by rememberSaveable { mutableStateOf("") }
    val globalSearchState = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    var globalSearchOriginTab by rememberSaveable { mutableStateOf(selectedTab) }
    var globalSearchReturnToCatalog by rememberSaveable { mutableStateOf(false) }
    var returnToGlobalSearchFromJournal by rememberSaveable { mutableStateOf(false) }
    var returnToGlobalSearchFromPlace by rememberSaveable { mutableStateOf(false) }
    var showFieldMode by rememberSaveable { mutableStateOf(false) }
    var returnToFieldAfterModule by rememberSaveable { mutableStateOf(false) }
    var fieldModeOrigin by rememberSaveable { mutableStateOf(FieldModeOrigin.SHELL) }
    var parentFieldModeContext by rememberSaveable(stateSaver = FieldModeContextSaver) { mutableStateOf<FieldModeReturnContext?>(null) }
    var fieldModePlanId by rememberSaveable { mutableStateOf<String?>(null) }
    var fieldModeOutingId by rememberSaveable { mutableStateOf<String?>(null) }
    var fieldModePlaceId by rememberSaveable { mutableStateOf<String?>(null) }
    var plannerLaunch by rememberSaveable(stateSaver = PlannerJournalLaunchSaver) { mutableStateOf<PlannerJournalLaunch?>(null) }
    var pendingPlaceId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingPlannerPlanId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingPlannerKitId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingPlannerSection by rememberSaveable { mutableStateOf<PlannerWorkspaceSection?>(null) }
    var pendingSafetyPlanId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingSafetyPlanDraft by rememberSaveable(stateSaver = SafetyPlanDraftSaver) { mutableStateOf<SafetyPlanDraft?>(null) }
    var pendingSafetyOpenChecklists by rememberSaveable { mutableStateOf(false) }
    var pendingPlannerSafetyLinkPlanId by rememberSaveable { mutableStateOf<String?>(null) }
    var returnToPlannerAfterSafety by rememberSaveable { mutableStateOf(false) }
    var returnToPlannerAfterKnowledge by rememberSaveable { mutableStateOf(false) }
    var returnToPlannerAfterGear by rememberSaveable { mutableStateOf(false) }
    var returnToPlannerAfterWeather by rememberSaveable { mutableStateOf(false) }
    var pendingGearItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingAiGearKitId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingWeatherForecastLocationId by rememberSaveable { mutableStateOf<String?>(null) }
    var journalStartRequest by rememberSaveable { mutableIntStateOf(0) }
    var placeLaunchForJournal by rememberSaveable { mutableStateOf<String?>(null) }
    var placeCreateRequest by rememberSaveable { mutableIntStateOf(0) }
    var gearCreateRequest by rememberSaveable { mutableIntStateOf(0) }
    var plannerCreateRequest by rememberSaveable { mutableIntStateOf(0) }
    var homeRefreshKey by remember { mutableIntStateOf(0) }
    fun openJournalOuting(id: String) {
        journalDestinationId = id
        onSelectTab(AppTab.DIARY)
    }
    var plannerWeatherLoad by remember(weatherRepository) { mutableStateOf<WeatherLoadResult?>(null) }
    LaunchedEffect(showPlanner, weatherRepository) {
        if (showPlanner) {
            plannerWeatherLoad = null
            plannerWeatherLoad = withContext(Dispatchers.IO) {
                runCatching { weatherRepository.load() }
                    .getOrElse { WeatherLoadResult.Failure(it.message ?: "Не удалось прочитать погодный дневник.") }
            }
        }
    }
    LaunchedEffect(showControlCenter) {
        if (showControlCenter) {
            val summary = withContext(Dispatchers.IO) {
                val places = runCatching { placeRepository.loadPlaces() }.getOrElse { ru.dikora.app.data.PlaceLoadResult.Failure(it.message ?: "Не удалось прочитать MAP.") }
                val gear = runCatching { gearRepository.load() }.getOrElse { ru.dikora.app.data.gear.GearLoadResult.Failure(it.message ?: "Не удалось прочитать GEAR.") }
                val plans = runCatching { plannerRepository.load() }.getOrElse { ru.dikora.app.data.planner.PlannerLoadResult.Failure(it.message ?: "Не удалось прочитать PLANNER.") }
                val knowledge = runCatching { knowledgeRepository.loadPersonalRecords().getOrThrow() }
                val weather = runCatching { weatherRepository.load() }.getOrElse { WeatherLoadResult.Failure(it.message ?: "Не удалось прочитать WEATHER.") }
                val safety = runCatching { safetyRepository.load() }.getOrElse { ru.dikora.app.data.safety.SafetyLoadResult.Failure(it.message ?: "Не удалось прочитать SAFETY.") }
                val community = runCatching { communityRepository.load() }.getOrElse { CommunityLoadResult.Failure(it.message ?: "Не удалось прочитать COMMUNITY.") }
                val intelligence = runCatching { aiRepository.load() }.getOrElse { ru.dikora.app.data.ai.AiLoadResult.Failure(it.message ?: "Не удалось прочитать локальную историю.") }
                val modules = listOf(
                    ControlCenterModuleInfo(ControlCenterModule.JOURNAL, state = "Не проверено", detail = "Журнал использует Room; число и целостность записей здесь отдельно не проверяются."),
                    when (places) {
                        is ru.dikora.app.data.PlaceLoadResult.Success -> ControlCenterModuleInfo(ControlCenterModule.MAP, "${places.places.size} мест", "Чтение успешно")
                        is ru.dikora.app.data.PlaceLoadResult.Failure -> ControlCenterModuleInfo(ControlCenterModule.MAP, state = "Ошибка чтения", detail = places.message)
                    },
                    when (gear) {
                        is ru.dikora.app.data.gear.GearLoadResult.Success -> ControlCenterModuleInfo(ControlCenterModule.GEAR, "${gear.snapshot.items.size} предметов", "Чтение успешно", "Комплектов: ${gear.snapshot.kits.size} (включая встроенные).")
                        is ru.dikora.app.data.gear.GearLoadResult.Failure -> ControlCenterModuleInfo(ControlCenterModule.GEAR, state = "Ошибка чтения", detail = gear.message)
                    },
                    when (plans) {
                        is ru.dikora.app.data.planner.PlannerLoadResult.Success -> ControlCenterModuleInfo(ControlCenterModule.PLANNER, "${plans.plans.size} планов", "Чтение успешно")
                        is ru.dikora.app.data.planner.PlannerLoadResult.Failure -> ControlCenterModuleInfo(ControlCenterModule.PLANNER, state = "Ошибка чтения", detail = plans.message)
                    },
                    if (knowledge.isSuccess) ControlCenterModuleInfo(ControlCenterModule.KNOWLEDGE, "${knowledge.getOrThrow().size} личных записей", "Чтение успешно", "Число касается только сохранённых личных записей, не встроенного каталога.")
                    else ControlCenterModuleInfo(ControlCenterModule.KNOWLEDGE, state = "Ошибка чтения", detail = knowledge.exceptionOrNull()?.message ?: "Не удалось прочитать личные записи."),
                    when (weather) {
                        is WeatherLoadResult.Success -> ControlCenterModuleInfo(ControlCenterModule.WEATHER, "${weather.observations.size} наблюдений", "Чтение успешно", "Сохранённых мест: ${weather.locations.size}; прогнозы: ${weather.forecasts.size} (кэш).")
                        is WeatherLoadResult.Failure -> ControlCenterModuleInfo(ControlCenterModule.WEATHER, state = "Ошибка чтения", detail = weather.message)
                    },
                    when (safety) {
                        is ru.dikora.app.data.safety.SafetyLoadResult.Success -> ControlCenterModuleInfo(ControlCenterModule.SAFETY, "${safety.snapshot.plans.size} планов · ${safety.snapshot.contacts.size} контактов", "Чтение успешно")
                        is ru.dikora.app.data.safety.SafetyLoadResult.Failure -> ControlCenterModuleInfo(ControlCenterModule.SAFETY, state = "Ошибка чтения", detail = safety.message)
                    },
                    when (community) {
                        is CommunityLoadResult.Success -> {
                            val drafts = community.snapshot.drafts.count { it.status != ru.dikora.app.data.community.CommunityDraftStatus.PUBLISHED }
                            ControlCenterModuleInfo(ControlCenterModule.COMMUNITY, "$drafts локальных черновиков", "Чтение успешно", "Опубликованные сервером записи в это число не входят.")
                        }
                        is CommunityLoadResult.Failure -> ControlCenterModuleInfo(ControlCenterModule.COMMUNITY, state = "Ошибка чтения", detail = community.message)
                    },
                    when (intelligence) {
                        is ru.dikora.app.data.ai.AiLoadResult.Success -> ControlCenterModuleInfo(ControlCenterModule.INTELLIGENCE, "${intelligence.snapshot.conversations.size} локальных диалогов", "История читается", "Доступность выполнения ответа этим обзором не проверяется; модуль использует только доступный локальный контекст.")
                        is ru.dikora.app.data.ai.AiLoadResult.Failure -> ControlCenterModuleInfo(ControlCenterModule.INTELLIGENCE, state = "Ошибка чтения", detail = intelligence.message)
                    }
                )
                val mapCatalogResult = runCatching { ru.dikora.app.data.map.OfflineMapCatalog(context).snapshot() }
                val mapCatalog = mapCatalogResult.getOrNull()
                val activeMap = mapCatalog?.activeMap
                val states = listOf(
                    ControlCenterStoreState("JOURNAL · Room", "Не проверено", "Целостность базы отдельно не проверялась."),
                    ControlCenterStoreState("MAP · локальные места", if (places is ru.dikora.app.data.PlaceLoadResult.Success) "Чтение успешно" else "Ошибка", (places as? ru.dikora.app.data.PlaceLoadResult.Failure)?.message),
                    ControlCenterStoreState("GEAR · хранилище", if (gear is ru.dikora.app.data.gear.GearLoadResult.Success) "Чтение успешно" else "Ошибка", (gear as? ru.dikora.app.data.gear.GearLoadResult.Failure)?.message),
                    ControlCenterStoreState("PLANNER · хранилище", if (plans is ru.dikora.app.data.planner.PlannerLoadResult.Success) "Чтение успешно" else "Ошибка", (plans as? ru.dikora.app.data.planner.PlannerLoadResult.Failure)?.message),
                    ControlCenterStoreState("KNOWLEDGE · личные записи", if (knowledge.isSuccess) "Чтение успешно" else "Ошибка", knowledge.exceptionOrNull()?.message),
                    ControlCenterStoreState("WEATHER · локальные записи", if (weather is WeatherLoadResult.Success) "Чтение успешно" else "Ошибка", (weather as? WeatherLoadResult.Failure)?.message),
                    ControlCenterStoreState("WEATHER · прогнозный провайдер", if (weatherRepository.forecastProvider is ru.dikora.app.data.weather.NotConfiguredWeatherProvider) "Не настроено" else "Настроен · не проверен", "Получение прогноза также зависит от доступности сети; сохранённый кэш читается локально."),
                    ControlCenterStoreState(
                        "MAP · офлайн-карта",
                        if (mapCatalogResult.isFailure) "Ошибка чтения" else if (activeMap != null) "Активна" else if ((mapCatalog?.entries?.size ?: 0) > 0) "Не выбрана" else "Каталог пуст",
                        if (mapCatalogResult.isFailure) "Не удалось прочитать каталог; данные не считаются отсутствующими."
                        else if (activeMap != null) "Активна карта: ${activeMap.displayName} (Mapsforge v${activeMap.formatVersion ?: "н/д"})."
                        else "Импортируйте и активируйте файл .map в каталоге карт."
                    ),
                    ControlCenterStoreState("SAFETY · хранилище", if (safety is ru.dikora.app.data.safety.SafetyLoadResult.Success) "Чтение успешно" else "Ошибка", (safety as? ru.dikora.app.data.safety.SafetyLoadResult.Failure)?.message),
                    ControlCenterStoreState("COMMUNITY · локальные данные", if (community is CommunityLoadResult.Success) "Чтение успешно" else "Ошибка", (community as? CommunityLoadResult.Failure)?.message),
                    ControlCenterStoreState("DALVETER INTELLIGENCE · история", if (intelligence is ru.dikora.app.data.ai.AiLoadResult.Success) "Читается локально" else "Ошибка", (intelligence as? ru.dikora.app.data.ai.AiLoadResult.Failure)?.message ?: if (intelligence is ru.dikora.app.data.ai.AiLoadResult.Success) "Выполнение ответа этим обзором не запускалось." else null)
                )
                modules to states
            }
            controlCenterModuleInfo = summary.first
            controlCenterStoreStates = summary.second
        }
    }
    fun openGlobalSearch(initialQuery: String = "", fromCatalog: Boolean = false) {
        globalSearchState.removeState("global-search")
        globalSearchQuery = initialQuery.take(ru.dikora.app.data.search.GLOBAL_SEARCH_QUERY_LIMIT)
        globalSearchOriginTab = selectedTab
        globalSearchReturnToCatalog = fromCatalog
        returnToGlobalSearchFromJournal = false
        returnToGlobalSearchFromPlace = false
        showFeatureCatalog = false
        showGlobalSearch = true
    }
    fun closeGlobalSearch() {
        globalSearchState.removeState("global-search")
        showGlobalSearch = false
        globalSearchCoordinator.invalidate()
        if (globalSearchReturnToCatalog) {
            globalSearchReturnToCatalog = false
            showFeatureCatalog = true
        } else homeRefreshKey++
    }
    fun returnToGlobalSearch() {
        returnToGlobalSearchFromJournal = false
        returnToGlobalSearchFromPlace = false
        journalDestinationId = null
        pendingPlaceId = null
        onReturnToTab(globalSearchOriginTab)
        showGlobalSearch = true
    }
    fun openGlobalSearchResult(result: GlobalSearchResult) {
        globalSearchCoordinator.invalidate()
        when (result.target) {
            GlobalSearchTarget.JOURNAL_OUTING -> {
                returnToGlobalSearchFromJournal = true
                showGlobalSearch = false
                journalDestinationId = result.recordId
                onSelectTab(AppTab.DIARY)
            }
            GlobalSearchTarget.MAP_PLACE -> {
                returnToGlobalSearchFromPlace = true
                showGlobalSearch = false
                pendingPlaceId = result.recordId
                onSelectTab(AppTab.PLACES)
            }
            GlobalSearchTarget.GEAR_ITEM -> { pendingGearItemId = result.recordId; showGear = true }
            GlobalSearchTarget.GEAR_KIT -> { pendingAiGearKitId = result.recordId; showGear = true }
            GlobalSearchTarget.PLANNER_PLAN -> { pendingPlannerPlanId = result.recordId; showPlanner = true }
            GlobalSearchTarget.KNOWLEDGE_ARTICLE -> { pendingSearchKnowledgeArticleId = result.recordId; showKnowledge = true }
            GlobalSearchTarget.WEATHER_OBSERVATION -> { pendingAiWeatherObservationId = result.recordId; showWeather = true }
            GlobalSearchTarget.SAFETY_PLAN -> { pendingSafetyPlanId = result.recordId; showSafety = true }
            GlobalSearchTarget.COMMUNITY_DRAFT -> { pendingCommunityDraftId = result.recordId; pendingCommunityProfile = false; showCommunity = true }
            GlobalSearchTarget.COMMUNITY_PROFILE -> { pendingCommunityDraftId = null; pendingCommunityProfile = true; showCommunity = true }
        }
    }
    val selectTabFromShell: (AppTab) -> Unit = { tab ->
        if (tab == AppTab.HOME) homeRefreshKey++
        if (tab != AppTab.PLACES && placeCreateRequest > 0) placeCreateRequest = 0
        if (tab != AppTab.DIARY) returnToGlobalSearchFromJournal = false
        if (tab != AppTab.PLACES) returnToGlobalSearchFromPlace = false
        if (returnToFieldAfterModule && tab != selectedTab) returnToFieldAfterModule = false
        onSelectTab(tab)
    }
    fun launchFieldMode(planId: String?, outingId: String?, placeId: String?, origin: FieldModeOrigin) {
        parentFieldModeContext = if (returnToFieldAfterModule) {
            FieldModeReturnContext(fieldModeOrigin, fieldModePlanId, fieldModeOutingId, fieldModePlaceId)
        } else null
        fieldModePlanId = planId
        fieldModeOutingId = outingId
        fieldModePlaceId = placeId
        fieldModeOrigin = origin
        returnToFieldAfterModule = false
        showFieldMode = true
        if (origin == FieldModeOrigin.PLANNER) showPlanner = false
        if (origin == FieldModeOrigin.JOURNAL) {
            onSelectTab(AppTab.DIARY)
            journalDestinationId = outingId
        }
        if (origin == FieldModeOrigin.PLACES) {
            onSelectTab(AppTab.PLACES)
            pendingPlaceId = placeId
        }
    }
    fun openGlobalSearchFieldMode(result: GlobalSearchResult) {
        globalSearchCoordinator.invalidate()
        launchFieldMode(result.fieldModePlanId, result.fieldModeOutingId, result.fieldModePlaceId, FieldModeOrigin.SHELL)
    }
    fun returnFromFieldMode() {
        val parent = parentFieldModeContext
        showFieldMode = false
        when (fieldModeOrigin) {
            FieldModeOrigin.SHELL -> Unit
            FieldModeOrigin.PLANNER -> { pendingPlannerPlanId = fieldModePlanId; showPlanner = true }
            FieldModeOrigin.JOURNAL -> { journalDestinationId = fieldModeOutingId; onReturnToTab(AppTab.DIARY) }
            FieldModeOrigin.PLACES -> { pendingPlaceId = fieldModePlaceId; onReturnToTab(AppTab.PLACES) }
        }
        if (parent != null) {
            fieldModeOrigin = parent.origin
            fieldModePlanId = parent.planId
            fieldModeOutingId = parent.outingId
            fieldModePlaceId = parent.placeId
            parentFieldModeContext = null
            returnToFieldAfterModule = true
        } else {
            returnToFieldAfterModule = false
        }
    }
    fun openFieldChild(action: () -> Unit) {
        returnToFieldAfterModule = true
        showFieldMode = false
        action()
    }
    fun returnFromFieldChild() {
        showAi = false
        returnToKnowledgeAfterAiTab = false
        pendingAiQuestion = null
        aiLaunchContext = AiLaunchContext()
        showGear = false
        showPlanner = false
        showKnowledge = false
        showSafety = false
        showWeather = false
        showCommunity = false
        showFeatureCatalog = false
        returnToPlannerAfterGear = false
        returnToPlannerAfterSafety = false
        returnToPlannerAfterKnowledge = false
        returnToPlannerAfterWeather = false
        pendingPlannerPlanId = null
        pendingPlannerKitId = null
        pendingPlannerSection = null
        pendingPlaceId = null
        pendingGearItemId = null
        pendingAiGearKitId = null
        gearCreateRequest = 0
        pendingSafetyPlanId = null
        pendingPlannerSafetyLinkPlanId = null
        pendingSafetyPlanDraft = null
        pendingSafetyOpenChecklists = false
        pendingCommunityDraftId = null
        pendingCommunityOutingId = null
        pendingCommunityProfile = false
        pendingAiWeatherObservationId = null
        pendingWeatherForecastLocationId = null
        pendingWeatherOutingId = null
        pendingWeatherMapPlaceId = null
        pendingWeatherPlanId = null
        pendingAiKnowledgeArticleId = null
        pendingSearchKnowledgeArticleId = null
        journalDestinationId = null
        journalStartRequest = 0
        placeLaunchForJournal = null
        plannerLaunch = null
        plannerCreateRequest = 0
        showFieldMode = true
        returnToFieldAfterModule = false
    }
    val liveOutingEntities by remember(journalRepository) { journalRepository.observeOutings() }.collectAsState(initial = emptyList())
    val liveOutings = remember(liveOutingEntities) {
        liveOutingEntities.map { outing ->
            PlannerOutingSummary(outing.id, outing.title, outing.startedAt, outing.status.label, outing.finalComment, outing.note, outing.completedAt)
        }
    }
    fun launchAiFromCurrentScreen() {
        val module = when {
            showCommunity -> AiModule.COMMUNITY
            showWeather -> AiModule.WEATHER
            showSafety -> AiModule.SAFETY
            showKnowledge -> AiModule.KNOWLEDGE
            showPlanner -> AiModule.PLANNER
            showGear -> AiModule.GEAR
            showFeatureCatalog -> null
            selectedTab == AppTab.DIARY -> AiModule.JOURNAL
            selectedTab == AppTab.PLACES -> AiModule.MAP
            else -> null
        }
        val recordId = when (module) {
            AiModule.MAP -> pendingPlaceId
            AiModule.GEAR -> pendingAiGearKitId ?: pendingGearItemId
            AiModule.PLANNER -> pendingPlannerPlanId
            AiModule.KNOWLEDGE -> pendingAiKnowledgeArticleId
            AiModule.WEATHER -> pendingAiWeatherObservationId ?: pendingWeatherForecastLocationId ?: pendingWeatherOutingId ?: pendingWeatherPlanId
            AiModule.JOURNAL -> journalDestinationId
            else -> null
        }
        aiLaunchContext = AiLaunchContext(module, recordId, module?.let { sanitizeAiText(it.label, 100) })
        pendingAiQuestion = when (module) {
            AiModule.JOURNAL -> "Кратко проанализируй выбранную запись JOURNAL только по разрешённым данным. Отдели факты от неизвестного."
            AiModule.MAP -> "Суммируй выбранную запись MAP без координат и не делай выводов о посещении без связанных фактических записей."
            AiModule.GEAR -> "Помоги разобраться с выбранной записью GEAR только по разрешённым данным. Не считай отметки подготовки фактическим использованием."
            AiModule.PLANNER -> "Суммируй выбранный план и укажи, чего не хватает для подготовки; не создавай факты."
            AiModule.KNOWLEDGE -> "Суммируй выбранный материал KNOWLEDGE и явно укажи его статус проверки и ограничения."
            AiModule.WEATHER -> "Суммируй только сохранённые записи WEATHER; не выдавай их за текущий прогноз."
            AiModule.SAFETY -> "Суммируй доступный план SAFETY и его ограничения. Не передавай контакты и не делай медицинских выводов."
            AiModule.COMMUNITY -> "Объясни доступные локальные данные COMMUNITY без предположений о публикациях или пользователях."
            null -> null
        }
        showAi = true
    }
    fun returnToControlCenterNow() {
        returnToKnowledgeAfterAiTab = false
        aiLaunchContext = AiLaunchContext()
        showAi = false
        showGear = false
        showPlanner = false
        showKnowledge = false
        showSafety = false
        showWeather = false
        showCommunity = false
        pendingAiQuestion = null
        journalDestinationId = null
        pendingPlaceId = null
        pendingAiKnowledgeArticleId = null
        pendingAiWeatherObservationId = null
        pendingSearchKnowledgeArticleId = null
        pendingGearItemId = null
        pendingAiGearKitId = null
        pendingPlannerPlanId = null
        pendingPlannerSection = null
        pendingSafetyPlanId = null
        pendingSafetyPlanDraft = null
        pendingSafetyOpenChecklists = false
        pendingPlannerSafetyLinkPlanId = null
        pendingWeatherOutingId = null
        pendingWeatherMapPlaceId = null
        pendingWeatherPlanId = null
        pendingWeatherForecastLocationId = null
        pendingCommunityOutingId = null
        pendingCommunityDraftId = null
        pendingCommunityProfile = false
        returnToPlannerAfterSafety = false
        returnToPlannerAfterKnowledge = false
        returnToPlannerAfterGear = false
        returnToPlannerAfterWeather = false
        returnToControlCenter = false
        if (returnToOfflineCenter) {
            returnToOfflineCenter = false
            onReturnToTab(offlineCenterOriginTab)
            showOfflineCenter = true
        } else {
            onReturnToTab(controlCenterOriginTab)
            showControlCenter = true
        }
    }
    fun openControlCenter() {
        controlCenterOriginTab = selectedTab
        returnToControlCenter = false
        showControlCenter = true
    }
    fun openOfflineCenter() {
        offlineCenterOriginTab = selectedTab
        returnToOfflineCenter = false
        showOfflineCenter = true
    }
    fun openOfflineCenterModule(module: ControlCenterModule, recordId: String?) {
        showOfflineCenter = false
        returnToOfflineCenter = true
        when (module) {
            ControlCenterModule.JOURNAL -> { journalDestinationId = recordId; onSelectTab(AppTab.DIARY) }
            ControlCenterModule.MAP -> { pendingPlaceId = recordId; onSelectTab(AppTab.PLACES) }
            ControlCenterModule.GEAR -> { pendingGearItemId = recordId; pendingAiGearKitId = null; showGear = true }
            ControlCenterModule.PLANNER -> { pendingPlannerPlanId = recordId; showPlanner = true }
            ControlCenterModule.KNOWLEDGE -> { pendingSearchKnowledgeArticleId = recordId; showKnowledge = true }
            ControlCenterModule.WEATHER -> { pendingAiWeatherObservationId = recordId; showWeather = true }
            ControlCenterModule.SAFETY -> { pendingSafetyPlanId = recordId; showSafety = true }
            ControlCenterModule.COMMUNITY -> { pendingCommunityDraftId = recordId; pendingCommunityProfile = false; showCommunity = true }
            ControlCenterModule.INTELLIGENCE -> { aiLaunchContext = AiLaunchContext(); pendingAiQuestion = null; showAi = true }
        }
    }
    fun openControlCenterModule(module: ControlCenterModule) {
        showControlCenter = false
        returnToControlCenter = true
        when (module) {
            ControlCenterModule.JOURNAL -> { journalDestinationId = null; onSelectTab(AppTab.DIARY) }
            ControlCenterModule.MAP -> { pendingPlaceId = null; onSelectTab(AppTab.PLACES) }
            ControlCenterModule.GEAR -> { pendingGearItemId = null; pendingAiGearKitId = null; showGear = true }
            ControlCenterModule.PLANNER -> { pendingPlannerPlanId = null; pendingPlannerSection = null; showPlanner = true }
            ControlCenterModule.KNOWLEDGE -> { pendingAiKnowledgeArticleId = null; pendingSearchKnowledgeArticleId = null; showKnowledge = true }
            ControlCenterModule.WEATHER -> { pendingWeatherOutingId = null; pendingWeatherMapPlaceId = null; pendingWeatherPlanId = null; pendingAiWeatherObservationId = null; pendingWeatherForecastLocationId = null; showWeather = true }
            ControlCenterModule.SAFETY -> { pendingSafetyPlanId = null; pendingSafetyPlanDraft = null; pendingSafetyOpenChecklists = false; showSafety = true }
            ControlCenterModule.COMMUNITY -> { pendingCommunityOutingId = null; pendingCommunityDraftId = null; pendingCommunityProfile = false; showCommunity = true }
            ControlCenterModule.INTELLIGENCE -> { aiLaunchContext = AiLaunchContext(); pendingAiQuestion = null; showAi = true }
        }
    }
    val hasOverlayOpen = showBackupCenter || showControlCenter || returnToControlCenter || showOfflineCenter || returnToOfflineCenter || showFieldMode || returnToFieldAfterModule || showAi || showGear || showPlanner || showKnowledge || showSafety || showWeather || showCommunity || showFeatureCatalog || showGlobalSearch || returnToGlobalSearchFromJournal || returnToGlobalSearchFromPlace
    BackHandler(enabled = hasOverlayOpen || hasTabHistory || selectedTab != AppTab.HOME) {
        if (showBackupCenter) {
            showBackupCenter = false
        } else if (showOfflineCenter) {
            showOfflineCenter = false
        } else if (returnToOfflineCenter) {
            returnToControlCenterNow()
        } else if (showControlCenter) {
            showControlCenter = false
        } else if (returnToControlCenter) {
            returnToControlCenterNow()
        } else if (showFieldMode) {
            returnFromFieldMode()
        } else if (returnToFieldAfterModule) {
            showGear = false
            showPlanner = false
            showKnowledge = false
            showSafety = false
            showWeather = false
            showCommunity = false
            showFeatureCatalog = false
            returnFromFieldChild()
        } else if (showAi) {
            showAi = false
            if (returnToKnowledgeAfterAiTab) showKnowledge = true
            returnToKnowledgeAfterAiTab = false
            aiLaunchContext = AiLaunchContext()
            pendingAiQuestion = null
            homeRefreshKey++
        } else if (showGear && returnToPlannerAfterGear) {
            showGear = false
            gearCreateRequest = 0
            pendingGearItemId = null
            pendingAiGearKitId = null
            returnToPlannerAfterGear = false
            showPlanner = true
        } else if (showKnowledge && returnToPlannerAfterKnowledge) {
            showKnowledge = false
            pendingAiKnowledgeArticleId = null
            pendingSearchKnowledgeArticleId = null
            returnToPlannerAfterKnowledge = false
            showPlanner = true
        } else if (showSafety && returnToPlannerAfterSafety) {
            showSafety = false
            returnToPlannerAfterSafety = false
            pendingSafetyPlanId = null
            pendingSafetyPlanDraft = null
            pendingSafetyOpenChecklists = false
            pendingPlannerSafetyLinkPlanId = null
            showPlanner = true
        } else if (showWeather && returnToPlannerAfterWeather) {
            showWeather = false
            returnToPlannerAfterWeather = false
            pendingAiWeatherObservationId = null
            pendingWeatherForecastLocationId = null
            pendingWeatherOutingId = null
            pendingWeatherMapPlaceId = null
            pendingWeatherPlanId = null
            showPlanner = true
        } else if (ru.dikora.app.ui.shouldReturnToSearchFromRoot(
                returnToGlobalSearchFromJournal || returnToGlobalSearchFromPlace,
                showGear || showPlanner || showKnowledge || showSafety || showWeather || showCommunity || showFeatureCatalog
            )) {
            returnToGlobalSearch()
        } else if (showGlobalSearch && !showGear && !showPlanner && !showKnowledge && !showSafety && !showWeather && !showCommunity && !showFeatureCatalog) {
            closeGlobalSearch()
        } else if (hasOverlayOpen) {
            showGear = false
            gearCreateRequest = 0
            showPlanner = false
            showKnowledge = false
            showSafety = false
            showWeather = false
            showCommunity = false
            pendingCommunityOutingId = null
            pendingCommunityDraftId = null
            pendingCommunityProfile = false
            pendingSearchKnowledgeArticleId = null
            pendingAiKnowledgeArticleId = null
            pendingGearItemId = null
            pendingAiGearKitId = null
            pendingPlannerPlanId = null
            pendingPlannerKitId = null
            pendingPlannerSection = null
            plannerCreateRequest = 0
            pendingSafetyPlanId = null
            pendingSafetyPlanDraft = null
            pendingSafetyOpenChecklists = false
            pendingPlannerSafetyLinkPlanId = null
            pendingAiWeatherObservationId = null
            pendingWeatherForecastLocationId = null
            pendingWeatherOutingId = null
            pendingWeatherMapPlaceId = null
            pendingWeatherPlanId = null
            showFeatureCatalog = false
            returnToPlannerAfterSafety = false
            returnToPlannerAfterKnowledge = false
            returnToPlannerAfterGear = false
            returnToPlannerAfterWeather = false
            homeRefreshKey++
        } else if (hasTabHistory || selectedTab != AppTab.HOME) {
            onBackTab()
        }
    }
    val contextualKnowledge = returnToPlannerAfterKnowledge || returnToFieldAfterModule ||
        returnToControlCenter || returnToOfflineCenter || showGlobalSearch ||
        returnToGlobalSearchFromJournal || returnToGlobalSearchFromPlace
    androidx.compose.runtime.LaunchedEffect(showKnowledge, contextualKnowledge) {
        if (!showKnowledge || !contextualKnowledge) {
            knowledgeTabState.removeState("knowledge-context")
        }
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (!showGear && !showPlanner && !showSafety && !showWeather && !showCommunity && !showFeatureCatalog && !showFieldMode && !showGlobalSearch && !showControlCenter && !showOfflineCenter && !showBackupCenter &&
                !returnToControlCenter && !returnToOfflineCenter && !returnToFieldAfterModule &&
                !returnToGlobalSearchFromJournal && !returnToGlobalSearchFromPlace &&
                (!showKnowledge || !contextualKnowledge)) {
                ru.dikora.app.ui.theme.DikoraBottomNavigation(
                    selectedTab = selectedTab,
                    knowledgeSelected = showKnowledge && !showAi,
                    aiSelected = showAi,
                    onOpenPlanner = {
                        returnToKnowledgeAfterAiTab = false
                        showAi = false
                        aiLaunchContext = AiLaunchContext()
                        pendingAiQuestion = null
                        showKnowledge = false
                        pendingSearchKnowledgeArticleId = null
                        pendingAiKnowledgeArticleId = null
                        returnToPlannerAfterKnowledge = false
                        pendingPlannerPlanId = null
                        pendingPlannerSection = PlannerWorkspaceSection.ALL
                        showPlanner = true
                    },
                    onSelectTab = { tab ->
                        returnToKnowledgeAfterAiTab = false
                        showAi = false
                        aiLaunchContext = AiLaunchContext()
                        pendingAiQuestion = null
                        if (showKnowledge) {
                            showKnowledge = false
                            pendingSearchKnowledgeArticleId = null
                            pendingAiKnowledgeArticleId = null
                        }
                        selectTabFromShell(tab)
                    },
                    onOpenKnowledge = {
                        returnToKnowledgeAfterAiTab = false
                        showAi = false
                        aiLaunchContext = AiLaunchContext()
                        pendingAiQuestion = null
                        if (!showKnowledge) {
                            returnToPlannerAfterKnowledge = false
                            pendingSearchKnowledgeArticleId = null
                            pendingAiKnowledgeArticleId = null
                            showKnowledge = true
                        }
                    }
                )
            }
        }
    ) { padding ->
        if (showBackupCenter) {
            Box(Modifier.fillMaxSize().padding(padding)) {
                BackupCenterScreen(onBack = { showBackupCenter = false })
            }
        } else if (showOfflineCenter) {
            Box(Modifier.fillMaxSize().padding(padding)) {
                OfflineCenterScreen(
                    journalRepository = journalRepository,
                    journalFavoriteStore = journalFavoriteStore,
                    placeRepository = placeRepository,
                    placeVisitStore = placeVisitStore,
                    gearRepository = gearRepository,
                    gearFavoriteStore = gearFavoriteStore,
                    gearMaintenanceStore = gearMaintenanceStore,
                    plannerRepository = plannerRepository,
                    plannerFavoriteStore = plannerFavoriteStore,
                    plannerGearPreparationStore = plannerGearPreparationStore,
                    knowledgeRepository = knowledgeRepository,
                    weatherRepository = weatherRepository,
                    safetyRepository = safetyRepository,
                    safetyReminderScheduler = safetyReminderScheduler,
                    communityRepository = communityRepository,
                    aiRepository = aiRepository,
                    onOpenModule = ::openOfflineCenterModule,
                    onBack = { showOfflineCenter = false; returnToOfflineCenter = false }
                )
            }
        } else if (showControlCenter) {
            Box(Modifier.fillMaxSize().padding(padding)) {
                PersonalControlCenterScreen(
                    darkTheme = darkTheme,
                    onDarkThemeChange = onDarkThemeChange,
                    version = BuildConfig.VERSION_NAME,
                    moduleInfo = controlCenterModuleInfo,
                    journalRepository = journalRepository,
                    storeStates = controlCenterStoreStates,
                    onOpenModule = ::openControlCenterModule,
                    onOpenCommunityPrivacy = {
                        pendingCommunityOutingId = null
                        pendingCommunityDraftId = null
                        pendingCommunityProfile = false
                        showControlCenter = false
                        returnToControlCenter = true
                        showCommunity = true
                    },
                    onBack = { showControlCenter = false }
                )
            }
        } else if (showFieldMode) {
            Box(Modifier.fillMaxSize().padding(padding)) {
                FieldModeScreen(
                    journalRepository = journalRepository,
                    placeRepository = placeRepository,
                    placeVisitStore = placeVisitStore,
                    gearRepository = gearRepository,
                    gearPreparationStore = plannerGearPreparationStore,
                    journalGearRepository = journalGearRepository,
                    plannerRepository = plannerRepository,
                    tripLinksStore = plannerTripLinksStore,
                    safetyRepository = safetyRepository,
                    knowledgeRepository = knowledgeRepository,
                    weatherRepository = weatherRepository,
                    initialPlanId = fieldModePlanId,
                    initialOutingId = fieldModeOutingId,
                    initialPlaceId = fieldModePlaceId,
                    onBack = ::returnFromFieldMode,
                    onOpenPlan = { id -> openFieldChild { pendingPlannerPlanId = id; showPlanner = true } },
                    onCreatePlan = { openFieldChild { pendingPlannerPlanId = null; plannerCreateRequest++; showPlanner = true } },
                    onStartOuting = { openFieldChild { journalStartRequest++; onSelectTab(AppTab.DIARY) } },
                    onOpenJournal = { id -> openFieldChild { journalDestinationId = id; onSelectTab(AppTab.DIARY) } },
                    onOpenPlace = { id -> openFieldChild { pendingPlaceId = id; onSelectTab(AppTab.PLACES) } },
                    onOpenGear = { id -> openFieldChild { pendingGearItemId = id; showGear = true } },
                    onOpenSafety = { id -> openFieldChild { pendingSafetyPlanId = id; pendingSafetyPlanDraft = null; pendingSafetyOpenChecklists = false; returnToPlannerAfterSafety = false; showSafety = true } },
                    onOpenSafetyChecklists = { openFieldChild { pendingSafetyPlanId = null; pendingSafetyPlanDraft = null; pendingSafetyOpenChecklists = true; returnToPlannerAfterSafety = false; showSafety = true } },
                    onOpenWeather = { outingId, placeId, planId -> openFieldChild {
                        pendingWeatherOutingId = outingId
                        pendingWeatherMapPlaceId = placeId
                        pendingWeatherPlanId = planId
                        returnToPlannerAfterWeather = false
                        showWeather = true
                    } },
                    onOpenKnowledge = { id -> openFieldChild { pendingAiKnowledgeArticleId = id; returnToPlannerAfterKnowledge = false; showKnowledge = true } }
                )
            }
        } else if (showAi) {
            Box(Modifier.fillMaxSize().padding(padding)) {
                AiAssistantScreen(
                    repository = aiRepository,
                    launchContext = aiLaunchContext,
                    initialQuestion = pendingAiQuestion,
                    onInitialQuestionConsumed = { pendingAiQuestion = null },
                    onBack = { showAi = false; if (returnToKnowledgeAfterAiTab) showKnowledge = true; returnToKnowledgeAfterAiTab = false; aiLaunchContext = AiLaunchContext(); pendingAiQuestion = null; if (returnToControlCenter || returnToOfflineCenter) returnToControlCenterNow() else homeRefreshKey++ },
                    onOpenSource = { source: AiSource ->
                        returnToKnowledgeAfterAiTab = false
                        showAi = false
                        pendingAiQuestion = null
                        showGear = false; showPlanner = false; showKnowledge = false; showSafety = false; showWeather = false; showCommunity = false; showFeatureCatalog = false
                        when (source.module) {
                            AiModule.JOURNAL -> { journalDestinationId = source.id; onSelectTab(AppTab.DIARY) }
                            AiModule.MAP -> { pendingPlaceId = source.id; onSelectTab(AppTab.PLACES) }
                            AiModule.GEAR -> {
                                returnToPlannerAfterGear = aiLaunchContext.module == AiModule.PLANNER
                                if (returnToPlannerAfterGear) pendingPlannerPlanId = aiLaunchContext.recordId
                                if (source.detail.contains("kit", ignoreCase = true)) { pendingAiGearKitId = source.id; showGear = true } else { pendingGearItemId = source.id; showGear = true }
                            }
                            AiModule.PLANNER -> { pendingPlannerPlanId = source.id; showPlanner = true }
                            AiModule.KNOWLEDGE -> {
                                returnToPlannerAfterKnowledge = aiLaunchContext.module == AiModule.PLANNER
                                if (returnToPlannerAfterKnowledge) pendingPlannerPlanId = aiLaunchContext.recordId
                                pendingAiKnowledgeArticleId = source.id
                                showKnowledge = true
                            }
                            AiModule.WEATHER -> {
                                returnToPlannerAfterWeather = aiLaunchContext.module == AiModule.PLANNER
                                if (returnToPlannerAfterWeather) pendingPlannerPlanId = aiLaunchContext.recordId
                                if (source.detail.contains("forecast", ignoreCase = true)) { pendingWeatherForecastLocationId = source.id; showWeather = true } else { pendingAiWeatherObservationId = source.id; showWeather = true }
                            }
                            AiModule.SAFETY -> {
                                returnToPlannerAfterSafety = aiLaunchContext.module == AiModule.PLANNER
                                if (returnToPlannerAfterSafety) pendingPlannerPlanId = aiLaunchContext.recordId
                                pendingSafetyPlanId = source.id
                                showSafety = true
                            }
                            AiModule.COMMUNITY -> showCommunity = true
                        }
                    }
                )
            }
        } else if (showCommunity) {
            val communityPlaceResult by produceState<ru.dikora.app.data.PlaceLoadResult?>(null, placeRepository) {
                value = withContext(Dispatchers.IO) { placeRepository.loadPlaces() }
            }
            val communityGearResult by produceState<ru.dikora.app.data.gear.GearLoadResult?>(null, gearRepository) {
                value = withContext(Dispatchers.IO) { gearRepository.load() }
            }
            val communityKnowledgeResult by produceState<ru.dikora.app.data.knowledge.KnowledgeLoadResult?>(null, knowledgeRepository) {
                value = withContext(Dispatchers.IO) { knowledgeRepository.load() }
            }
            val communityWeatherResult by produceState<WeatherLoadResult?>(null, weatherRepository) {
                value = withContext(Dispatchers.IO) { weatherRepository.load() }
            }
            val communityReferences = buildList<CommunityReference> {
                liveOutingEntities.forEach { outing ->
                    add(CommunityReference(CommunityReferenceKind.OUTING, outing.id, outing.title, outing.kind.label, canSelect = outing.status == ru.dikora.app.data.journal.OutingStatus.COMPLETED))
                }
                (communityPlaceResult as? ru.dikora.app.data.PlaceLoadResult.Success)?.places.orEmpty().forEach { place ->
                    add(CommunityReference(CommunityReferenceKind.MAP_PLACE, place.id, place.name, "Приватное место MAP · точные координаты не передаются"))
                }
                (communityGearResult as? ru.dikora.app.data.gear.GearLoadResult.Success)?.snapshot?.items.orEmpty().forEach { item ->
                    add(CommunityReference(CommunityReferenceKind.GEAR_ITEM, item.id, item.name, item.category.label))
                }
                (communityGearResult as? ru.dikora.app.data.gear.GearLoadResult.Success)?.snapshot?.kits.orEmpty().forEach { kit ->
                    add(CommunityReference(CommunityReferenceKind.GEAR_KIT, kit.id, kit.name, "Локальный комплект"))
                }
                (communityKnowledgeResult as? ru.dikora.app.data.knowledge.KnowledgeLoadResult.Success)?.entries.orEmpty()
                    .filterNot { it.article.sourceStatus == ru.dikora.app.data.knowledge.KnowledgeSourceStatus.WITHDRAWN || it.article.isArchived }
                    .forEach { entry -> add(CommunityReference(CommunityReferenceKind.KNOWLEDGE_ARTICLE, entry.article.id, entry.article.title, entry.article.sourceStatus.label)) }
                (communityWeatherResult as? WeatherLoadResult.Success)?.observations.orEmpty().forEach { row ->
                    add(CommunityReference(CommunityReferenceKind.WEATHER_OBSERVATION, row.id, row.locationName.ifBlank { "Погодное наблюдение · ${row.observedAt}" }, "Личная запись · не прогноз"))
                }
            }
            val communitySourceWarnings = buildList {
                (communityPlaceResult as? ru.dikora.app.data.PlaceLoadResult.Failure)?.let { add("MAP: ${it.message}") }
                (communityGearResult as? ru.dikora.app.data.gear.GearLoadResult.Failure)?.let { add("GEAR: ${it.message}") }
                (communityKnowledgeResult as? ru.dikora.app.data.knowledge.KnowledgeLoadResult.Failure)?.let { add("KNOWLEDGE: ${it.message}") }
                (communityWeatherResult as? WeatherLoadResult.Failure)?.let { add("WEATHER: ${it.message}") }
            }
            Box(Modifier.fillMaxSize().padding(padding)) {
                CommunityScreen(
                    repository = communityRepository,
                    references = communityReferences,
                    sourceWarnings = communitySourceWarnings,
                    initialOutingId = pendingCommunityOutingId,
                    onInitialOutingConsumed = { pendingCommunityOutingId = null },
                    initialDraftId = pendingCommunityDraftId,
                    onInitialDraftConsumed = { pendingCommunityDraftId = null },
                    initialProfile = pendingCommunityProfile,
                    onInitialProfileConsumed = { pendingCommunityProfile = false },
                    onBack = { showCommunity = false; pendingCommunityOutingId = null; pendingCommunityDraftId = null; pendingCommunityProfile = false; if (returnToControlCenter || returnToOfflineCenter) returnToControlCenterNow() else homeRefreshKey++ }
                )
            }
        } else if (showWeather) {
            val mapWeatherResult by produceState<ru.dikora.app.data.PlaceLoadResult?>(null, placeRepository) {
                value = withContext(Dispatchers.IO) { placeRepository.loadPlaces() }
            }
            val weatherPlannerResult by produceState<ru.dikora.app.data.planner.PlannerLoadResult?>(null, plannerRepository) {
                value = withContext(Dispatchers.IO) { plannerRepository.load() }
            }
            Box(Modifier.fillMaxSize().padding(padding)) {
                WeatherScreen(
                    repository = weatherRepository,
                    mapPlaces = (mapWeatherResult as? ru.dikora.app.data.PlaceLoadResult.Success)?.places.orEmpty(),
                    mapLoadError = (mapWeatherResult as? ru.dikora.app.data.PlaceLoadResult.Failure)?.message,
                    outings = liveOutingEntities,
                    plans = (weatherPlannerResult as? ru.dikora.app.data.planner.PlannerLoadResult.Success)?.plans.orEmpty(),
                    initialOutingId = pendingWeatherOutingId,
                    initialMapPlaceId = pendingWeatherMapPlaceId,
                    initialPlanId = pendingWeatherPlanId,
                    initialObservationId = pendingAiWeatherObservationId,
                    onInitialObservationConsumed = { pendingAiWeatherObservationId = null },
                    initialForecastLocationId = pendingWeatherForecastLocationId,
                    onInitialForecastConsumed = { pendingWeatherForecastLocationId = null },
                    onOpenMapPlace = { placeId ->
                        returnToPlannerAfterWeather = false
                        pendingPlaceId = placeId
                        showWeather = false
                        pendingWeatherOutingId = null
                        pendingWeatherMapPlaceId = null
                        pendingWeatherPlanId = null
                        onSelectTab(AppTab.PLACES)
                    },
                    onBack = {
                        showWeather = false
                        pendingAiWeatherObservationId = null
                        pendingWeatherForecastLocationId = null
                        pendingWeatherOutingId = null
                        pendingWeatherMapPlaceId = null
                        pendingWeatherPlanId = null
                        if (returnToControlCenter || returnToOfflineCenter) {
                            returnToControlCenterNow()
                        } else if (returnToFieldAfterModule) {
                            returnFromFieldChild()
                        } else if (returnToPlannerAfterWeather) {
                            returnToPlannerAfterWeather = false
                            showPlanner = true
                        } else homeRefreshKey++
                    }
                )
            }
        } else if (showFeatureCatalog) {
            Box(Modifier.fillMaxSize().padding(padding)) {
                FeatureCatalogScreen(
                    onBack = { showFeatureCatalog = false; homeRefreshKey++ },
                    onOpenGear = { showFeatureCatalog = false; showGear = true },
                    onOpenPlanner = { showFeatureCatalog = false; showPlanner = true },
                    onOpenKnowledge = { showFeatureCatalog = false; showKnowledge = true },
                    onOpenSafety = { showFeatureCatalog = false; showSafety = true },
                    onOpenWeather = { pendingWeatherOutingId = null; pendingWeatherMapPlaceId = null; pendingWeatherPlanId = null; showFeatureCatalog = false; showWeather = true },
                    onOpenCommunity = { pendingCommunityOutingId = null; showFeatureCatalog = false; showCommunity = true },
                    onOpenAi = { launchAiFromCurrentScreen() },
                    onOpenSearch = { openGlobalSearch(fromCatalog = true) },
                    onOpenJournal = { showFeatureCatalog = false; onSelectTab(AppTab.DIARY) },
                    onOpenFieldMode = { showFeatureCatalog = false; launchFieldMode(null, null, null, FieldModeOrigin.SHELL) },
                    onOpenPlaces = { showFeatureCatalog = false; onSelectTab(AppTab.PLACES) },
                    onOpenOfflineCenter = { showFeatureCatalog = false; openOfflineCenter() },
                    onOpenBackupCenter = { showBackupCenter = true },
                    onOpenControlCenter = { showFeatureCatalog = false; openControlCenter() },
                    onOpenProfile = { showFeatureCatalog = false; onSelectTab(AppTab.PROFILE) },
                    onSearchPersonalData = { query -> openGlobalSearch(initialQuery = query, fromCatalog = true) }
                )
            }
        } else if (showGear) {
            Box(Modifier.fillMaxSize().padding(padding)) {
                GearScreen(
                    repository = gearRepository,
                    favoriteStore = gearFavoriteStore,
                    maintenanceStore = gearMaintenanceStore,
                    plannerRepository = plannerRepository,
                    journalGearRepository = journalGearRepository,
                    initialItemId = pendingGearItemId,
                    onInitialItemConsumed = { pendingGearItemId = null },
                    initialKitId = pendingAiGearKitId,
                    onInitialKitConsumed = { pendingAiGearKitId = null },
                    initialCreateRequest = gearCreateRequest,
                    onInitialCreateConsumed = { gearCreateRequest = 0 },
                    onBack = {
                        showGear = false
                        gearCreateRequest = 0
                        pendingGearItemId = null
                        pendingAiGearKitId = null
                        if (returnToControlCenter || returnToOfflineCenter) {
                            returnToControlCenterNow()
                        } else if (returnToFieldAfterModule) {
                            returnFromFieldChild()
                        } else if (returnToPlannerAfterGear) {
                            returnToPlannerAfterGear = false
                            showPlanner = true
                        } else homeRefreshKey++
                    },
                    onOpenRelatedOuting = { outingId ->
                        returnToPlannerAfterGear = false
                        journalDestinationId = outingId
                        showGear = false
                        onSelectTab(AppTab.DIARY)
                    },
                    onOpenRelatedPlans = { kitId ->
                        returnToPlannerAfterGear = false
                        pendingPlannerKitId = kitId
                        showGear = false
                        showPlanner = true
                    }
                )
            }
        } else if (showPlanner) {
            Box(Modifier.fillMaxSize().padding(padding)) {
                PlannerScreen(
                    repository = plannerRepository,
                    placeRepository = placeRepository,
                    gearRepository = gearRepository,
                    gearPreparationStore = plannerGearPreparationStore,
                    tripLinksStore = plannerTripLinksStore,
                    safetyRepository = safetyRepository,
                    knowledgeRepository = knowledgeRepository,
                    favoriteStore = plannerFavoriteStore,
                    liveOutings = liveOutings,
                    weatherObservations = (plannerWeatherLoad as? WeatherLoadResult.Success)?.observations.orEmpty(),
                    weatherLoadError = (plannerWeatherLoad as? WeatherLoadResult.Failure)?.message,
                    weatherLoading = plannerWeatherLoad == null,
                    onOpenSafetyPlan = { planId, safetyPlanId ->
                        pendingPlannerPlanId = planId
                        pendingSafetyPlanId = safetyPlanId
                        pendingSafetyPlanDraft = null
                        returnToPlannerAfterSafety = true
                        showPlanner = false
                        showSafety = true
                    },
                    onCreateSafetyPlan = { plan, placeName ->
                        pendingPlannerPlanId = plan.id
                        pendingPlannerSafetyLinkPlanId = plan.id
                        pendingSafetyPlanId = null
                        pendingSafetyPlanDraft = SafetyPlanDraft(
                            title = plan.title,
                            type = when (plan.type) {
                                PlannerTripType.FISHING -> SafetyTripType.FISHING
                                PlannerTripType.HUNTING -> SafetyTripType.HUNTING
                                PlannerTripType.REST -> SafetyTripType.HIKE
                            },
                            place = placeName.orEmpty()
                        )
                        returnToPlannerAfterSafety = true
                        showPlanner = false
                        showSafety = true
                    },
                    onOpenSafety = { planId ->
                        pendingPlannerPlanId = planId
                        pendingSafetyPlanId = null
                        pendingSafetyPlanDraft = null
                        pendingPlannerSafetyLinkPlanId = null
                        returnToPlannerAfterSafety = true
                        showPlanner = false
                        showSafety = true
                    },
                    onOpenKnowledgeArticle = { planId, articleId ->
                        pendingPlannerPlanId = planId
                        pendingAiKnowledgeArticleId = articleId
                        returnToPlannerAfterKnowledge = true
                        showPlanner = false
                        showKnowledge = true
                    },
                    onAskAiAboutPlan = { plan ->
                        aiLaunchContext = AiLaunchContext(AiModule.PLANNER, plan.id, sanitizeAiText(plan.title, 100))
                        pendingAiQuestion = "Помоги подготовить поездку по плану «${sanitizeAiText(plan.title, 100)}». Используй только разрешённые записи, укажи неизвестное и не придумывай факты."
                        pendingPlannerPlanId = plan.id
                        showAi = true
                    },
                    onOpenWeather = { planId ->
                        pendingWeatherPlanId = planId
                        pendingPlannerPlanId = planId
                        returnToPlannerAfterWeather = true
                        pendingWeatherOutingId = null
                        pendingWeatherMapPlaceId = null
                        showPlanner = false
                        showWeather = true
                    },
                    onBack = {
                        showPlanner = false
                        pendingPlannerPlanId = null
                        if (returnToControlCenter || returnToOfflineCenter) returnToControlCenterNow() else if (returnToFieldAfterModule) returnFromFieldChild() else homeRefreshKey++
                    },
                    onOpenFieldMode = { planId -> launchFieldMode(planId, null, null, FieldModeOrigin.PLANNER) },
                    onOpenMapPlace = { placeId ->
                        pendingPlaceId = placeId
                        showPlanner = false
                        onSelectTab(AppTab.PLACES)
                    },
                    onOpenJournalOuting = { outingId ->
                        showPlanner = false
                        openJournalOuting(outingId)
                    },
                    onOpenGearItem = { itemId ->
                        pendingGearItemId = itemId
                        returnToPlannerAfterGear = true
                        showPlanner = false
                        showGear = true
                    },
                    onStartOuting = { launch ->
                        plannerLaunch = launch
                        showPlanner = false
                        onSelectTab(AppTab.DIARY)
                    },
                    initialPlanId = pendingPlannerPlanId,
                    onInitialPlanConsumed = { pendingPlannerPlanId = null },
                    initialCreateRequest = plannerCreateRequest,
                    onInitialCreateConsumed = { plannerCreateRequest = 0 },
                    initialGearKitId = pendingPlannerKitId,
                    onInitialGearKitConsumed = { pendingPlannerKitId = null },
                    initialWorkspaceSection = pendingPlannerSection,
                    onInitialWorkspaceSectionConsumed = { pendingPlannerSection = null }
                )
            }
        } else if (showKnowledge) {
            val standaloneKnowledge = !contextualKnowledge
            val knowledgeStateKey = if (standaloneKnowledge) "knowledge-tab" else "knowledge-context"
            knowledgeTabState.SaveableStateProvider(knowledgeStateKey) {
            Box(Modifier.fillMaxSize().padding(padding)) {
                KnowledgeScreen(
                    repository = knowledgeRepository,
                    collectionsRepository = knowledgeCollectionRepository,
                    pendingCreateRetry = collectionCreateRetry,
                    onPendingCreateRetryChange = onCollectionCreateRetryChange,
                    onBack = {
                        if (!standaloneKnowledge) knowledgeTabState.removeState(knowledgeStateKey)
                        showKnowledge = false
                        pendingSearchKnowledgeArticleId = null
                        pendingAiKnowledgeArticleId = null
                        if (returnToControlCenter || returnToOfflineCenter) {
                            returnToControlCenterNow()
                        } else if (returnToFieldAfterModule) {
                            returnFromFieldChild()
                        } else if (returnToPlannerAfterKnowledge) {
                            returnToPlannerAfterKnowledge = false
                            showPlanner = true
                        } else homeRefreshKey++
                    },
                    onOpenGear = { returnToPlannerAfterKnowledge = false; showKnowledge = false; showGear = true },
                    onOpenPlanner = { returnToPlannerAfterKnowledge = false; showKnowledge = false; pendingPlannerSection = PlannerWorkspaceSection.PREPARATION; showPlanner = true },
                    onOpenJournal = { returnToPlannerAfterKnowledge = false; showKnowledge = false; onSelectTab(AppTab.DIARY) },
                    onOpenSafety = {
                        returnToPlannerAfterSafety = returnToPlannerAfterKnowledge
                        returnToPlannerAfterKnowledge = false
                        showKnowledge = false
                        showSafety = true
                    },
                    initialArticleId = pendingSearchKnowledgeArticleId ?: pendingAiKnowledgeArticleId,
                    onInitialArticleConsumed = { pendingSearchKnowledgeArticleId = null; pendingAiKnowledgeArticleId = null },
                    onAskArticle = { article ->
                        pendingAiKnowledgeArticleId = article.id
                        aiLaunchContext = AiLaunchContext(AiModule.KNOWLEDGE, article.id, sanitizeAiText(article.title, 100))
                        pendingAiQuestion = "Что подтверждают источники этой статьи? Укажи, какие сведения требуют проверки."
                        showAi = true
                    },
                    recordInitialArticleView = pendingSearchKnowledgeArticleId == null
                )
            }
            }
        } else if (showSafety) {
            Box(Modifier.fillMaxSize().padding(padding)) {
                SafetyScreen(
                    repository = safetyRepository,
                    reminderScheduler = safetyReminderScheduler,
                    initialPlanId = pendingSafetyPlanId,
                    onInitialPlanConsumed = { pendingSafetyPlanId = null },
                    initialPlanDraft = pendingSafetyPlanDraft,
                    onInitialPlanDraftConsumed = { pendingSafetyPlanDraft = null },
                    initialOpenChecklists = pendingSafetyOpenChecklists,
                    onInitialOpenChecklistsConsumed = { pendingSafetyOpenChecklists = false },
                    onSafetyPlanCreated = { safetyPlanId ->
                        val plannerPlanId = pendingPlannerSafetyLinkPlanId
                        if (plannerPlanId == null) null else {
                            val result = withContext(Dispatchers.IO) {
                                plannerTripLinksStore.setLinked(plannerPlanId, PlannerTripLinkType.SAFETY_PLAN, safetyPlanId, true)
                            }
                            pendingPlannerSafetyLinkPlanId = null
                            when (result) {
                                is PlannerTripLinksWriteResult.Saved -> null
                                is PlannerTripLinksWriteResult.Failure -> "План SAFETY сохранён, но связь с PLANNER не записана: ${result.message}"
                            }
                        }
                    },
                    onBack = {
                        showSafety = false
                        pendingSafetyPlanId = null
                        pendingSafetyPlanDraft = null
                        pendingPlannerSafetyLinkPlanId = null
                        if (returnToControlCenter || returnToOfflineCenter) {
                            returnToControlCenterNow()
                        } else if (returnToFieldAfterModule) {
                            returnFromFieldChild()
                        } else if (returnToPlannerAfterSafety) {
                            returnToPlannerAfterSafety = false
                            showPlanner = true
                        } else homeRefreshKey++
                    }
                )
            }
        } else if (showGlobalSearch) {
            Box(Modifier.fillMaxSize().padding(padding)) {
                globalSearchState.SaveableStateProvider("global-search") {
                    GlobalSearchScreen(
                        coordinator = globalSearchCoordinator,
                        query = globalSearchQuery,
                        onQueryChange = { globalSearchQuery = it.take(ru.dikora.app.data.search.GLOBAL_SEARCH_QUERY_LIMIT) },
                        onBack = ::closeGlobalSearch,
                        onOpenResult = ::openGlobalSearchResult,
                        onOpenFieldMode = ::openGlobalSearchFieldMode
                    )
                }
            }
        } else AnimatedContent(
            targetState = selectedTab,
            modifier = Modifier.fillMaxSize().padding(padding),
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "tab_transition"
        ) { tab ->
            when (tab) {
                AppTab.HOME -> HomeScreen(
                    journalRepository = journalRepository,
                    placeRepository = placeRepository,
                    placeVisitStore = placeVisitStore,
                    gearRepository = gearRepository,
                    plannerRepository = plannerRepository,
                    gearPreparationStore = plannerGearPreparationStore,
                    safetyRepository = safetyRepository,
                    knowledgeRepository = knowledgeRepository,
                    weatherRepository = weatherRepository,
                    communityRepository = communityRepository,
                    aiRepository = aiRepository,
                    refreshKey = homeRefreshKey,
                    onNavigate = selectTabFromShell,
                    onOpenOuting = ::openJournalOuting,
                    onOpenPlace = { placeId -> pendingPlaceId = placeId; onSelectTab(AppTab.PLACES) },
                    onCreateOuting = { journalStartRequest++; onSelectTab(AppTab.DIARY) },
                    onOpenPlan = { planId -> pendingPlannerPlanId = planId; showPlanner = true },
                    onOpenPlannerSection = { section -> pendingPlannerSection = section; showPlanner = true },
                    onCreatePlan = { plannerCreateRequest++; showPlanner = true },
                    onCreatePlace = {
                        placeCreateRequest++
                        pendingPlaceId = null
                        onSelectTab(AppTab.PLACES)
                    },
                    onCreateGearItem = {
                        gearCreateRequest++
                        pendingGearItemId = null
                        pendingAiGearKitId = null
                        showGear = true
                    },
                    onOpenCatalog = { showFeatureCatalog = true },
                    onOpenGear = { returnToPlannerAfterGear = false; showGear = true },
                    onOpenGearKit = { kitId -> returnToPlannerAfterGear = false; pendingAiGearKitId = kitId; showGear = true },
                    onOpenKnowledge = { returnToPlannerAfterKnowledge = false; showKnowledge = true },
                    onOpenSafety = {
                        pendingSafetyPlanId = null
                        pendingSafetyPlanDraft = null
                        pendingPlannerSafetyLinkPlanId = null
                        returnToPlannerAfterSafety = false
                        showSafety = true
                    },
                    onOpenWeather = {
                        pendingWeatherOutingId = null
                        pendingWeatherMapPlaceId = null
                        pendingWeatherPlanId = null
                        returnToPlannerAfterWeather = false
                        showWeather = true
                    },
                    onOpenCommunity = { pendingCommunityOutingId = null; pendingCommunityDraftId = null; pendingCommunityProfile = false; showCommunity = true },
                    onOpenCommunityDraft = { draftId -> pendingCommunityOutingId = null; pendingCommunityDraftId = draftId; pendingCommunityProfile = false; showCommunity = true },
                    onOpenAi = { launchAiFromCurrentScreen() },
                    onOpenFieldMode = { planId, outingId -> launchFieldMode(planId, outingId, null, FieldModeOrigin.SHELL) },
                    onOpenSearch = { query -> openGlobalSearch(query) },
                    onOpenOfflineCenter = ::openOfflineCenter
                )
                AppTab.DIARY -> JournalScreen(
                    repository = journalRepository,
                    gearRepository = gearRepository,
                    journalGearRepository = journalGearRepository,
                    placeRepository = placeRepository,
                    placeVisitStore = placeVisitStore,
                    favoriteStore = journalFavoriteStore,
                    plannerRepository = plannerRepository,
                    onOpenPlan = { planId -> pendingPlannerPlanId = planId; showPlanner = true },
                    onOpenGearCatalog = { showGear = true },
                    initialOutingId = journalDestinationId,
                    onInitialOutingConsumed = { journalDestinationId = null },
                    plannerLaunch = plannerLaunch,
                    onPlannerLaunchConsumed = { plannerLaunch = null },
                    initialStartRequest = journalStartRequest,
                    initialStartPlaceId = placeLaunchForJournal,
                    onInitialStartConsumed = { journalStartRequest = 0; placeLaunchForJournal = null },
                    onOpenPlace = { placeId -> pendingPlaceId = placeId; onSelectTab(AppTab.PLACES) },
                    onPlannerOutingCreated = { planId, outingId -> plannerRepository.linkOuting(planId, outingId).map { Unit } },
                    knowledgeRepository = knowledgeRepository,
                    knowledgeCollectionsRepository = knowledgeCollectionRepository,
                    pendingCollectionCreateRetry = collectionCreateRetry,
                    onPendingCollectionCreateRetryChange = onCollectionCreateRetryChange,
                    weatherRepository = weatherRepository,
                    onOpenWeather = { outingId -> pendingWeatherOutingId = outingId; pendingWeatherMapPlaceId = null; pendingWeatherPlanId = null; showWeather = true },
                    onOpenCommunity = { outingId -> pendingCommunityOutingId = outingId; showCommunity = true },
                    onOpenFieldMode = { outingId -> launchFieldMode(null, outingId, null, FieldModeOrigin.JOURNAL) },
                    onInitialOutingBack = {
                        if (returnToGlobalSearchFromJournal) returnToGlobalSearch()
                    }
                )
                AppTab.PLACES -> PlacesScreen(
                    repository = placeRepository,
                    historySource = placeVisitHistorySource,
                    placeVisitStore = placeVisitStore,
                    onOpenOuting = ::openJournalOuting,
                    onCreateOutingAtPlace = { placeId ->
                        placeLaunchForJournal = placeId
                        journalStartRequest++
                        onSelectTab(AppTab.DIARY)
                    },
                    initialPlaceId = pendingPlaceId,
                    onInitialPlaceConsumed = { pendingPlaceId = null },
                    initialCreateRequest = placeCreateRequest,
                    onInitialCreateConsumed = { placeCreateRequest = 0 },
                    onOpenWeather = { placeId -> pendingWeatherMapPlaceId = placeId; pendingWeatherOutingId = null; pendingWeatherPlanId = null; showWeather = true },
                    onOpenFieldMode = { placeId, outingId -> launchFieldMode(null, outingId, placeId, FieldModeOrigin.PLACES) },
                    onInitialPlaceBack = {
                        pendingPlaceId = null
                        if (returnToGlobalSearchFromPlace) returnToGlobalSearch()
                    }
                )
                AppTab.PROFILE -> ProfileScreen(
                    darkTheme,
                    onDarkThemeChange,
                    onOpenCommunity = {
                        pendingCommunityOutingId = null
                        pendingCommunityDraftId = null
                        pendingCommunityProfile = true
                        showCommunity = true
                    },
                    onOpenControlCenter = ::openControlCenter,
                    onOpenOfflineCenter = ::openOfflineCenter,
                    onOpenBackupCenter = { showBackupCenter = true }
                )
            }
        }
    }
}

@Composable
fun LogoMark(size: androidx.compose.ui.unit.Dp, inverse: Boolean = false) =
    ru.dikora.app.ui.theme.LogoMark(size = size, inverse = inverse)
