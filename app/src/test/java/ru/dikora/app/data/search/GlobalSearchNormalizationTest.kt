package ru.dikora.app.data.search

import org.junit.Assert.assertEquals
import org.junit.Test

class GlobalSearchNormalizationTest {
    @Test fun normalizesRussianCaseAndYo() {
        assertEquals("окунь и ерш", normalizeGlobalSearch("ОКУНЬ И ЁРШ"))
    }

    @Test fun collapsesWhitespace() {
        assertEquals("лесное озеро", normalizeGlobalSearch("  Лесное\t\n озеро  "))
        assertEquals("", normalizeGlobalSearch(" \t "))
    }
}
