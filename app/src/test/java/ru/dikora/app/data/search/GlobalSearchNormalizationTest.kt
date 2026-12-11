package ru.dikora.app.data.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GlobalSearchNormalizationTest {
    @Test fun normalizesRussianCaseAndYo() {
        assertEquals("окунь и ерш", normalizeGlobalSearch("ОКУНЬ И ЁРШ"))
    }

    @Test fun phrasePriorityAndCrossFieldTerms() {
        val fields = listOf("окунь речной", "Камчатка", "зимняя рыбалка")
        assertEquals(0, globalSearchRelevance("окунь", "Окунь", fields))
        assertEquals(1, globalSearchRelevance("окунь", "Окунь речной", fields))
        assertEquals(2, globalSearchRelevance("речной", "Рыбы", fields))
        assertEquals(3, globalSearchRelevance("камчатка окунь", "Рыбы", fields))
        assertNull(globalSearchRelevance("камчатка щука", "Рыбы", fields))
    }

    @Test fun crossFieldSearchNeverUsesRawRedactedValues() {
        val fields = listOf("Телефон +7 999 123-45-67", "55.7558, 37.6173", "лес")
        assertNull(globalSearchRelevance("лес 123-45-67", "Запись", fields))
        assertNull(globalSearchRelevance("лес 55.7558", "Запись", fields))
        assertNull(globalSearchRelevance("", "Запись", fields))
        assertEquals(3, globalSearchRelevance("лес телефон", "Запись", fields))
    }

    @Test fun collapsesWhitespace() {
        assertEquals("лесное озеро", normalizeGlobalSearch("  Лесное\t\n озеро  "))
        assertEquals("", normalizeGlobalSearch(" \t "))
    }
}
