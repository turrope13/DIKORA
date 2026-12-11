package ru.dikora.app.ui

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
}
