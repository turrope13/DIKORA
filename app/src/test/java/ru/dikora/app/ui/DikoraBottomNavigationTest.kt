package ru.dikora.app.ui

import android.content.res.Configuration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.AppTab
import ru.dikora.app.ui.theme.DikoraBottomNavigation
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DikoraBottomNavigationTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun showsFiveDestinationsAndSelectsKnowledgeOverUnderlyingMap() {
        var plannerOpens = 0
        compose.mainClock.autoAdvance = false
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                DikoraBottomNavigation(
                    selectedTab = AppTab.PLACES,
                    onSelectTab = {},
                    onOpenKnowledge = {},
                    knowledgeSelected = true,
                    onOpenPlanner = { plannerOpens++ },
                    aiSelected = false
                )
            }
        }

        compose.mainClock.advanceTimeByFrame()
        listOf("Главная", "Карта", "Знания", "План", "Профиль").forEach {
            compose.onNodeWithText(it).assertExists()
        }
        compose.onNodeWithText("Знания").assertIsSelected()
        compose.onNodeWithText("Дневник").assertDoesNotExist()
        compose.onNodeWithText("ИИ").assertDoesNotExist()
        compose.onNodeWithText("План").performClick()
        assertEquals(1, plannerOpens)
    }

    @Test
    fun compactNavigationKeepsAccessibleTabNamesAndSelection() {
        var selected: AppTab? = null
        compose.setContent {
            val configuration = Configuration(LocalConfiguration.current).apply { screenWidthDp = 240 }
            val density = Density(LocalDensity.current.density, fontScale = 2f)
            CompositionLocalProvider(LocalConfiguration provides configuration, LocalDensity provides density) {
                DikoraTheme(darkTheme = true) {
                    DikoraBottomNavigation(
                        selectedTab = AppTab.HOME,
                        onSelectTab = { selected = it },
                        onOpenKnowledge = {},
                        knowledgeSelected = false,
                        onOpenPlanner = {},
                        aiSelected = false
                    )
                }
            }
        }
        compose.onNodeWithContentDescription("Главная").assertIsSelected()
        compose.onNodeWithContentDescription("Карта").performClick()
        assertEquals(AppTab.PLACES, selected)
    }

}
