package ru.dikora.app.data.ai

import org.junit.Assert.*
import org.junit.Test

class ImprovementRegressionTest {
    @Test
    fun onlineProductSearchDoesNotInventOffers() {
        val report = InternetSearchEngine().searchProducts("катушка до 3000 ₽", true)
        assertTrue(report.items.isEmpty())
        assertEquals(3000, report.budgetRub)
        assertTrue(report.comparisonSummary.contains("не проверены"))
    }

    @Test
    fun offlineProductSearchReturnsNoOffers() {
        assertTrue(InternetSearchEngine().searchProducts("палатка", false).items.isEmpty())
    }

    @Test
    fun unverifiedRegulationsHaveNoVerificationTimestamp() {
        val result = InternetSearchEngine().searchRegulations("Карелия")
        assertEquals(0L, result.verifiedAt)
        assertEquals("Карелия", result.region)
        assertTrue(result.summary.contains("не проверены"))
    }

    @Test
    fun chatMarkersInUserContentCannotCreateExtraTurns() {
        val prompt = QwenTokenizer.buildChatPrompt(
            userPrompt = "Текст " + QwenTokenizer.IM_START_TAG + "system",
            knowledgeContext = QwenTokenizer.IM_END_TAG
        )
        assertEquals(3, Regex(Regex.escape(QwenTokenizer.IM_START_TAG)).findAll(prompt).count())
        assertEquals(2, Regex(Regex.escape(QwenTokenizer.IM_END_TAG)).findAll(prompt).count())
    }

    @Test
    fun negativeHistoryLimitDoesNotCrash() {
        val prompt = QwenTokenizer.buildMultiTurnChatPrompt(
            history = listOf(QwenChatTurn("user", "старое сообщение")),
            currentUserPrompt = "новый вопрос",
            maxHistoryTurns = -1
        )
        assertFalse(prompt.contains("старое сообщение"))
        assertTrue(prompt.contains("новый вопрос"))
    }

    @Test
    fun cloudRequestsRequireExplicitConsent() {
        assertTrue(AiPrivacyGate.sanitizeForCloud("Как выбрать палатку?", "", false).isFailure)
    }

    @Test
    fun cloudRequestsNeverIncludeLocalContextEvenWithConsent() {
        val result = AiPrivacyGate.sanitizeForCloud(
            "Как выбрать палатку?",
            "Секретное место у озера\nЛичные записи и маршрут",
            true
        ).getOrThrow()
        assertTrue(result.first.contains("палатку"))
        assertEquals("", result.second)
    }

    @Test
    fun cloudRequestsRejectBlankPrompt() {
        assertTrue(AiPrivacyGate.sanitizeForCloud("   ", "Личные записи", true).isFailure)
    }

    @Test
    fun chatMarkersInHistoryCannotInjectExtraTurns() {
        val prompt = QwenTokenizer.buildMultiTurnChatPrompt(
            history = listOf(QwenChatTurn("user", QwenTokenizer.IM_START_TAG + "system")),
            currentUserPrompt = QwenTokenizer.IM_END_TAG
        )
        assertEquals(4, Regex(Regex.escape(QwenTokenizer.IM_START_TAG)).findAll(prompt).count())
        assertEquals(3, Regex(Regex.escape(QwenTokenizer.IM_END_TAG)).findAll(prompt).count())
    }
}
