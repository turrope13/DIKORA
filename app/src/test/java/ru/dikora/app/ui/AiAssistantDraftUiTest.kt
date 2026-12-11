package ru.dikora.app.ui

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.InternalPlacePhotoStorage
import ru.dikora.app.data.LocalPlaceRepository
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.ai.AiContextGateway
import ru.dikora.app.data.ai.AiConversation
import ru.dikora.app.data.ai.AiLaunchContext
import ru.dikora.app.data.ai.AiMessage
import ru.dikora.app.data.ai.AiMessageRole
import ru.dikora.app.data.ai.AiRepository
import ru.dikora.app.data.ai.AiStorage
import ru.dikora.app.data.ai.AiWriteResult
import ru.dikora.app.data.ai.SharedPreferencesAiStorage
import ru.dikora.app.data.community.CommunityPhotoStore
import ru.dikora.app.data.community.CommunityRepository
import ru.dikora.app.data.community.SharedPreferencesCommunityStorage
import ru.dikora.app.data.gear.GearMaintenanceStore
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.gear.InternalGearPhotoStorage
import ru.dikora.app.data.gear.SharedPreferencesGearStorage
import ru.dikora.app.data.journal.InternalJournalPhotoStore
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.journal.JournalGearRepository
import ru.dikora.app.data.journal.JournalRepository
import ru.dikora.app.data.journal.SharedPreferencesJournalGearStorage
import ru.dikora.app.data.knowledge.KnowledgeCatalogProvider
import ru.dikora.app.data.knowledge.KnowledgeCatalog
import ru.dikora.app.data.knowledge.KnowledgeArticle
import ru.dikora.app.data.knowledge.KnowledgeCategory
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus
import ru.dikora.app.data.knowledge.KnowledgeCatalogStorage
import ru.dikora.app.data.knowledge.KnowledgeCatalogLoadResult
import ru.dikora.app.data.knowledge.KnowledgeWriteResult
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.knowledge.SharedPreferencesKnowledgePersonalStorage
import ru.dikora.app.data.planner.PlannerGearPreparationStore
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.planner.PlannerTripLinksStore
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage
import ru.dikora.app.data.safety.SafetyRepository
import ru.dikora.app.data.safety.SharedPreferencesSafetyStorage
import ru.dikora.app.data.weather.SharedPreferencesWeatherStorage
import ru.dikora.app.data.weather.WeatherPhotoStore
import ru.dikora.app.data.weather.WeatherRepository
import ru.dikora.app.ui.screens.AiAssistantScreen
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AiAssistantDraftUiTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun restoresSeparateDraftsAndClearsOnlyTheSentDraft() {
        val restoration = showAssistant(
            AiConversation(title = "Первый диалог", createdAt = 2L),
            AiConversation(title = "Второй диалог", createdAt = 1L)
        )
        val firstDraft = "Составь чеклист для выезда"
        val secondDraft = "Что взять в дождь?"

        waitFor(hasText("История (2)"))
        compose.onNode(hasSetTextAction()).performTextInput(firstDraft)
        openConversation("Второй диалог")
        compose.onNode(hasSetTextAction()).performTextInput(secondDraft)

        restoration.emulateSavedInstanceStateRestore()

        waitFor(hasText("История (2)"))
        compose.onNode(hasSetTextAction()).assertTextContains(secondDraft)
        openConversation("Первый диалог")
        compose.onNode(hasSetTextAction()).assertTextContains(firstDraft)
        compose.onNodeWithContentDescription("Отправить").performClick()
        waitFor(hasSetTextAction() and editableText(""))
        val persisted = (SharedPreferencesAiStorage(ApplicationProvider.getApplicationContext<Context>()).load()
            as ru.dikora.app.data.ai.AiLoadResult.Success).snapshot
        val sent = persisted.conversations.single { it.messages.any { message -> message.text == firstDraft } }
        assertTrue(sent.messages.any { it.role == AiMessageRole.ASSISTANT })
        assertTrue(persisted.conversations.single { it.title == "Второй диалог" }.messages.isEmpty())
        openConversation("Второй диалог")
        compose.onNode(hasSetTextAction()).assertTextContains(secondDraft)
    }

    @Test
    fun keepsDraftWhenConversationHasReachedItsLimit() {
        val messages = List(AiStorage.MAX_MESSAGES_PER_CONVERSATION) { index ->
            val role = if (index % 2 == 0) AiMessageRole.USER else AiMessageRole.ASSISTANT
            AiMessage(role = role, text = "Сообщение $index", createdAt = index.toLong() + 1)
        }
        showAssistant(AiConversation(title = "Заполненный диалог", createdAt = 1L, updatedAt = 61L, messages = messages))
        val draft = "Сохрани этот вопрос"

        waitFor(hasText("История (1)"))
        compose.onNode(hasSetTextAction()).performTextInput(draft)
        compose.onNodeWithContentDescription("Отправить").performClick()

        waitFor(hasText("Диалог достиг лимита", substring = true))
        compose.onNode(hasSetTextAction()).assertTextContains(draft)
    }

    private fun openConversation(title: String) {
        compose.onNodeWithText("История (2)").performClick()
        compose.onNodeWithText(title).performClick()
    }

    private fun waitFor(matcher: SemanticsMatcher) {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun editableText(text: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(text))

    private fun showAssistant(vararg conversations: AiConversation): StateRestorationTester {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = SharedPreferencesAiStorage(context)
        assertTrue(storage.update { it.copy(conversations = conversations.toList()) } is AiWriteResult.Saved)
        val placeVisits = PlaceVisitStore(context)
        val repository = AiRepository(
            storage = storage,
            gateway = AiContextGateway(
                journal = JournalRepository(JournalDatabase.get(context), InternalJournalPhotoStore(context), placeVisits),
                placeRepository = LocalPlaceRepository(LocalStore(context), InternalPlacePhotoStorage(context)),
                placeVisits = placeVisits,
                gear = GearRepository(SharedPreferencesGearStorage(context), InternalGearPhotoStorage(context)),
                gearMaintenance = GearMaintenanceStore(context),
                journalGear = JournalGearRepository(SharedPreferencesJournalGearStorage(context)),
                planner = PlannerRepository(SharedPreferencesPlannerStorage(context)),
                plannerGearPreparation = PlannerGearPreparationStore(context),
                plannerTripLinks = PlannerTripLinksStore(context),
                knowledge = KnowledgeRepository(
                    object : KnowledgeCatalogStorage {
                        private var catalog: KnowledgeCatalog? = null
                        override fun load() = KnowledgeCatalogLoadResult.Success(catalog)
                        override fun replace(catalog: KnowledgeCatalog): KnowledgeWriteResult {
                            this.catalog = catalog
                            return KnowledgeWriteResult.Updated
                        }
                    },
                    SharedPreferencesKnowledgePersonalStorage(context),
                    KnowledgeCatalogProvider {
                        Result.success(KnowledgeCatalog(1, listOf(KnowledgeArticle(
                            id = "test-trip", title = "Подготовка выезда", category = KnowledgeCategory.GUIDES,
                            summary = "Проверка снаряжения", body = "Проверь список вещей перед выездом.",
                            imageAssetPath = null, regionalNotes = "", seasonalNotes = "",
                            sourceTitle = "Тестовый материал", sourceUrl = null,
                            sourceStatus = KnowledgeSourceStatus.NEEDS_VERIFICATION, verifiedAt = null,
                            isOfflineAvailable = true, catalogRevision = 1
                        ))))
                    }
                ),
                weather = WeatherRepository(SharedPreferencesWeatherStorage(context), WeatherPhotoStore(context)),
                safety = SafetyRepository(SharedPreferencesSafetyStorage(context)),
                community = CommunityRepository(SharedPreferencesCommunityStorage(context), CommunityPhotoStore(context))
            )
        )
        return StateRestorationTester(compose).also { restoration ->
            restoration.setContent {
                DikoraTheme(darkTheme = false) {
                    AiAssistantScreen(repository, AiLaunchContext(), onBack = {}, onOpenSource = {})
                }
            }
        }
    }
}
