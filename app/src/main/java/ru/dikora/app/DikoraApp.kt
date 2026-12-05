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
import androidx.core.view.WindowCompat
import androidx.compose.ui.graphics.toArgb
import androidx.compose.runtime.Composable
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
import ru.dikora.app.data.journal.InternalJournalPhotoStore
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.journal.JournalRepository
import ru.dikora.app.ui.screens.JournalScreen
import ru.dikora.app.ui.screens.HomeScreen
import ru.dikora.app.ui.screens.PlacesScreen
import ru.dikora.app.ui.screens.ProfileScreen
import ru.dikora.app.ui.theme.DikoraTheme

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
    val journalRepository = remember {
        JournalRepository(JournalDatabase.get(context), InternalJournalPhotoStore(context))
    }
    var darkTheme by remember { mutableStateOf(store.isDarkTheme) }
    var showSplash by remember { mutableStateOf(true) }
    var welcomeDone by remember { mutableStateOf(store.hasCompletedWelcome) }
    var selectedTab by remember { mutableStateOf(AppTab.HOME) }

    LaunchedEffect(Unit) {
        delay(1000)
        showSplash = false
    }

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
                store = store,
                journalRepository = journalRepository,
                darkTheme = darkTheme,
                onDarkThemeChange = {
                    darkTheme = it
                    store.isDarkTheme = it
                }
            )
        }
    }
}

@Composable
private fun SplashScreen() {
    Box(
        modifier = Modifier.fillMaxSize().background(
            Brush.linearGradient(listOf(Color(0xFF123D2B), Color(0xFF1D5737), Color(0xFF123D2B)))
        ).windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            LogoMark(size = 74.dp, inverse = true)
            Spacer(Modifier.height(20.dp))
            Text("DIKORA", color = Color(0xFFF1EEDD), fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = 5.sp)
            Spacer(Modifier.height(7.dp))
            Text("БЛИЖЕ К ПРИРОДЕ", color = Color(0xFFB9CCAA), fontSize = 11.sp, letterSpacing = 2.2.sp)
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
                modifier = Modifier.fillMaxWidth().height(260.dp),
                shape = RoundedCornerShape(34.dp),
                color = colors.primary
            ) {
                Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF123D2B), Color(0xFF367B35))))) {
                    Box(Modifier.align(Alignment.TopEnd).padding(24.dp).size(110.dp).background(Color(0x22A3CC35), CircleShape))
                    Box(Modifier.align(Alignment.BottomStart).padding(start = 34.dp, bottom = 30.dp).size(78.dp).background(Color(0x24F1EEDD), CircleShape))
                    Column(Modifier.align(Alignment.Center).padding(30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        LogoMark(size = 62.dp, inverse = true)
                        Spacer(Modifier.height(16.dp))
                        Text("ОТКРЫВАЙ СВОЁ", color = Color.White, fontSize = 12.sp, letterSpacing = 2.4.sp, fontWeight = FontWeight.SemiBold)
                        Text("дикое рядом", color = Color(0xFFDCE8C9), fontSize = 26.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
            Spacer(Modifier.height(30.dp))
            Text("Твои маршруты.\nТвои истории.", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, lineHeight = 35.sp)
            Spacer(Modifier.height(12.dp))
            Text(
                "DIKORA — личное пространство для выездов на природу. Сохраняй заметки и любимые места прямо на устройстве.",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurfaceVariant,
                lineHeight = 25.sp
            )
            Spacer(Modifier.height(28.dp))
            androidx.compose.material3.Button(
                onClick = onContinue,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(18.dp)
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
    store: LocalStore,
    journalRepository: JournalRepository,
    darkTheme: Boolean,
    onDarkThemeChange: (Boolean) -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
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
    ) { padding ->
        AnimatedContent(
            targetState = selectedTab,
            modifier = Modifier.fillMaxSize().padding(padding),
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "tab_transition"
        ) { tab ->
            when (tab) {
                AppTab.HOME -> HomeScreen(onNavigate = onSelectTab)
                AppTab.DIARY -> JournalScreen(journalRepository)
                AppTab.PLACES -> PlacesScreen(store)
                AppTab.PROFILE -> ProfileScreen(darkTheme, onDarkThemeChange)
            }
        }
    }
}

@Composable
fun LogoMark(size: androidx.compose.ui.unit.Dp, inverse: Boolean = false) {
    val background = if (inverse) Color(0xFFF1EEDD) else Color(0xFF123D2B)
    val foreground = if (inverse) Color(0xFF123D2B) else Color(0xFFF1EEDD)
    Box(
        modifier = Modifier.size(size).background(background, RoundedCornerShape(size * 0.29f)),
        contentAlignment = Alignment.Center
    ) {
        Text("D", color = foreground, fontSize = (size.value * 0.62f).sp, fontWeight = FontWeight.Black, lineHeight = (size.value * 0.72f).sp)
        Box(Modifier.align(Alignment.BottomEnd).padding(end = size * 0.16f, bottom = size * 0.14f).size(size * 0.12f).background(Color(0xFFA3CC35), CircleShape))
    }
}
