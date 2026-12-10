package ru.dikora.app.ui

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.AppTab
import ru.dikora.app.ui.theme.DikoraBottomNavigation
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DikoraBottomNavigationTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun showsFiveDestinationsAndSelectsKnowledgeOverUnderlyingMap() {
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                DikoraBottomNavigation(
                    selectedTab = AppTab.PLACES,
                    onSelectTab = {},
                    onOpenKnowledge = {},
                    knowledgeSelected = true,
                    onOpenAi = {},
                    aiSelected = false
                )
            }
        }

        listOf("Главная", "Знания", "Карты", "ИИ", "Профиль").forEach {
            compose.onNodeWithText(it).assertExists()
        }
        compose.onNodeWithText("Знания").assertIsSelected()
        compose.onNodeWithText("Дневник").assertDoesNotExist()
    }
}
