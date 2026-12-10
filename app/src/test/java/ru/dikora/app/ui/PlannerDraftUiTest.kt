package ru.dikora.app.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.planner.PlannerPlanDraft
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.ui.screens.PlannerPlanEditorDialog
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlannerDraftUiTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun editorRestoresDraftAndSubmitsOnce() {
        val restoration = StateRestorationTester(compose)
        val submitted = mutableListOf<PlannerPlanDraft>()
        restoration.setContent {
            DikoraTheme(darkTheme = false) {
                PlannerPlanEditorDialog(
                    initial = null, places = emptyList(), kits = emptyList(),
                    initialStatus = PlannerStatus.DRAFT, saving = false,
                    onDismiss = {}, onSave = { submitted += it }
                )
            }
        }
        val title = compose.onNode(hasSetTextAction() and hasText("Название *"))
        title.performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString("Ночной маршрут")) }

        restoration.emulateSavedInstanceStateRestore()

        title.assertTextContains("Ночной маршрут")
        compose.onNodeWithText("Сохранить").performClick()
        compose.runOnIdle { assertEquals(listOf("Ночной маршрут"), submitted.map { it.title }) }
    }
}
