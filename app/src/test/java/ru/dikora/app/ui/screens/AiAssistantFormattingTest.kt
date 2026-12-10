package ru.dikora.app.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class AiAssistantFormattingTest {
    @Test fun headingsAndBold() {
        assertEquals("Заголовок\nВажно: текст", formatAssistantText("## Заголовок\n**Важно:** текст").text)
    }

    @Test fun bulletLists() {
        assertEquals("• Удочка\n  • Приманка", formatAssistantText("- Удочка\n  * Приманка").text)
    }

    @Test fun plainTextPreserved() {
        val raw = "Температура: -5 °C\n\n[скрыто]"
        assertEquals(raw, formatAssistantText(raw).text)
    }

    @Test fun unmatchedMarkersPreserved() {
        assertEquals("Текст **без пары", formatAssistantText("Текст **без пары").text)
    }

    @Test fun emptyText() {
        assertEquals("", formatAssistantText("").text)
    }
}
