package ru.dikora.app.data.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class AiTextPrivacyRegressionTest {
    @Test fun ordinaryRussianWordsPreserved() {
        val text = "Исключение из правил. Ключевой фактор. Токенизация текста."
        assertEquals(text, sanitizeAiText(text))
    }

    @Test fun explicitSecretsRedacted() {
        assertEquals("пароль: [скрыто]", sanitizeAiText("пароль: exampleSecret"))
        assertEquals("token: [скрыто]", sanitizeAiText("token=exampleSecret"))
        assertEquals("api key: [скрыто]", sanitizeAiText("api key: exampleSecret"))
    }

    @Test fun unlabelledSeparatorStillProtected() {
        assertEquals("пароль: [скрыто]", sanitizeAiText("пароль exampleSecret"))
    }

    @Test fun redactionIsIdempotent() {
        val once = sanitizeAiText("пароль: exampleSecret")
        assertEquals(once, sanitizeAiText(once))
    }

    @Test fun contactsAndCoordinatesRemainProtected() {
        val raw = "test@example.com; +372 5555 1234; 59.12345, 24.12345"
        val safe = sanitizeAiText(raw)
        assertFalse(safe.contains("test@example.com"))
        assertFalse(safe.contains("5555 1234"))
        assertFalse(safe.contains("59.12345"))
    }
}
