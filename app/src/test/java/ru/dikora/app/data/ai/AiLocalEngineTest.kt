package ru.dikora.app.data.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiLocalEngineTest {
    private val engine = AiLocalEngine()

    @Test
    fun fishingPreparationReturnsKnowledgeAndGearRecommendationsWhenEnabled() {
        val gearItem = AiLocalRecord(
            module = AiModule.GEAR,
            id = "gear-1",
            title = "Спиннинг ультралайт",
            body = "Тест 1-7г",
            kind = "item",
            fields = mapOf("direction" to "FISHING")
        )
        val knowledgeArticle = AiLocalRecord(
            module = AiModule.KNOWLEDGE,
            id = "gear-day-pack",
            title = "Проверка дневного рюкзака",
            body = "Аптечка, фонарь, навигация, вода",
            kind = "article"
        )
        val context = AiContextRead(
            records = listOf(gearItem, knowledgeArticle),
            warnings = emptyList(),
            usedModules = setOf(AiModule.GEAR, AiModule.KNOWLEDGE),
            isPersonalDataEnabled = true
        )

        val answer = engine.answer(
            question = "что взять на рыбалку",
            selectedMode = AiMode.GEAR,
            launch = AiLaunchContext(),
            context = context
        )

        assertTrue(answer.text.contains("Спиннинг ультралайт"))
        assertTrue(answer.text.contains("Проверка дневного рюкзака"))
        assertTrue(answer.sources.any { it.id == "gear-1" })
        assertTrue(answer.sources.any { it.id == "gear-day-pack" })
        assertFalse(answer.insufficientData)
    }

    @Test
    fun fishingPreparationExplainsPrivacyWhenPersonalDataIsDisabled() {
        val knowledgeArticle = AiLocalRecord(
            module = AiModule.KNOWLEDGE,
            id = "gear-day-pack",
            title = "Проверка дневного рюкзака",
            body = "Аптечка, фонарь, навигация, вода",
            kind = "article"
        )
        val context = AiContextRead(
            records = listOf(knowledgeArticle),
            warnings = emptyList(),
            usedModules = setOf(AiModule.KNOWLEDGE),
            isPersonalDataEnabled = false
        )

        val answer = engine.answer(
            question = "что взять на рыбалку",
            selectedMode = AiMode.GEAR,
            launch = AiLaunchContext(),
            context = context
        )

        assertTrue(answer.text.contains("настройках приватности"))
        assertTrue(answer.text.contains("Проверка дневного рюкзака"))
        assertTrue(answer.insufficientData)
        assertTrue(answer.nextActions.contains("Открыть настройки приватности"))
    }

    @Test
    fun moduleRefusalExplainsDisabledPermissionAndPointsToSettings() {
        val context = AiContextRead(
            records = emptyList(),
            warnings = emptyList(),
            usedModules = setOf(AiModule.KNOWLEDGE),
            isPersonalDataEnabled = false
        )

        val answer = engine.answer(
            question = "сколько у меня выездов",
            selectedMode = AiMode.DATA,
            launch = AiLaunchContext(),
            context = context
        )

        assertTrue(answer.text.contains("настройках приватности"))
        assertTrue(answer.insufficientData)
        assertTrue(answer.nextActions.contains("Открыть настройки приватности"))
    }
}
