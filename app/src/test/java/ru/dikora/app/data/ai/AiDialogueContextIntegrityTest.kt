package ru.dikora.app.data.ai

import org.junit.Assert.*
import org.junit.Test

class AiDialogueContextIntegrityTest {
    private val manager = DialogueContextManager()
    private fun user(text: String) = AiMessage(role = AiMessageRole.USER, text = text)
    private fun assistant(text: String) = AiMessage(role = AiMessageRole.ASSISTANT, text = text)

    @Test fun ordinaryWordsDoNotTriggerOldContext() {
        val query = "Какие характеристики палатки важны летом?"
        assertEquals(query, manager.enrichQueryWithContext(query, listOf(user("Как ловить щуку осенью?"))))
    }

    @Test fun explicitNewSpeciesDoesNotInheritOldTopic() {
        val query = "А судака как ловить?"
        assertEquals(query, manager.enrichQueryWithContext(query, listOf(user("Как ловить щуку осенью?"))))
    }

    @Test fun pronounUsesMostRecentUserTopicNotAssistantSuggestion() {
        val result = manager.enrichQueryWithContext("На что его ловить?", listOf(
            user("Щука осенью"), user("Судак зимой"), assistant("Можно ловить окуня")))
        assertTrue(result.contains("тема: судак"))
        assertTrue(result.contains("сезон: зима"))
        assertFalse(result.contains("окун"))
    }

    @Test fun assistantOnlyHistoryCannotSupplyTopic() {
        val query = "А на что его ловить?"
        assertEquals(query, manager.enrichQueryWithContext(query, listOf(assistant("Судак зимой"))))
    }

    @Test fun noLocalSourcesDoesNotClaimExpertDatabaseEvidence() {
        val answer = ResponseComposer.compose(SpecialistEvaluation(domain = AiExpertDomain.FISHING, summary = "Ответ", recommendations = emptyList()),
            emptyList(), AiMode.LOCAL)
        assertTrue(answer.evidenceSummary?.contains("не найдены") == true)
    }
}
