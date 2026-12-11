package ru.dikora.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.ui.screens.BackupCenterScreen
import ru.dikora.app.ui.screens.ProfileScreen
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProfileScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun themeRowIsAToggleAndProfileShortcutsHaveDistinctDestinations() {
        val opened = mutableListOf<String>()
        compose.setContent {
            var darkTheme by remember { mutableStateOf(false) }
            DikoraTheme(darkTheme = darkTheme) {
                ProfileScreen(
                    darkTheme = darkTheme,
                    onDarkThemeChange = { darkTheme = it },
                    onOpenCommunity = { opened.add("profile") },
                    onOpenControlCenter = { opened.add("settings") },
                    onOpenOfflineCenter = { opened.add("offline") },
                    onOpenBackupCenter = { opened.add("backup") }
                )
            }
        }

        val theme = compose.onNodeWithText("Тёмная тема")
        theme.performScrollTo().assertIsOff().performClick()
        theme.assertIsOn()
        listOf("Мой профиль", "Центр управления", "Офлайн-центр", "Резервное копирование").forEach { label ->
            compose.onNodeWithText(label).performScrollTo().performClick()
        }
        compose.runOnIdle {
            assertEquals(listOf("profile", "settings", "offline", "backup"), opened)
        }
    }

    @Test
    fun backupCenterOpensWithArchiveActionsAndBack() {
        var backCount = 0
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                BackupCenterScreen(onBack = { backCount++ })
            }
        }

        compose.onNodeWithText("Создать копию").assertExists()
        compose.onNodeWithText("Проверить архив").assertExists()
        compose.onNodeWithContentDescription("Назад").performClick()
        compose.runOnIdle { assertEquals(1, backCount) }
    }
}
