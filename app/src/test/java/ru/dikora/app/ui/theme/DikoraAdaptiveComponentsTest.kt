package ru.dikora.app.ui.theme

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w320dp-h640dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DikoraAdaptiveComponentsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun informationalBannerIsNotAFalseButtonAndHeaderRetainsAction() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                Column {
                    InformationBanner(title = "Информация", subtitle = "Локальные данные")
                    SectionHeader(title = "Подготовка к выезду", caption = "Сохранённые планы",
                        actionText = "Открыть все", onActionClick = {})
                }
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("Информация").assertHasNoClickAction()
        compose.onNodeWithText("Локальные данные").assertExists()
        compose.onNodeWithText("Подготовка к выезду").assertExists()
        compose.onNodeWithText("Сохранённые планы").assertExists()
        compose.onNodeWithText("Открыть все").assertHasClickAction()
    }
}
