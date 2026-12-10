package ru.dikora.app.data.knowledge

import org.junit.Assert.*
import org.junit.Test

class KnowledgeSearchRankingTest {
    private fun entry(id: String, title: String, scientific: String? = null,
                      summary: String = "", subjects: Set<String> = emptySet()) =
        KnowledgeEntry(KnowledgeArticle(id, title, KnowledgeCategory.FISH, summary, "", null,
            "", "", "Источник", null, KnowledgeSourceStatus.REFERENCE, null, true, 1,
            scientificName = scientific, subjects = subjects), KnowledgePersonalRecord(id))

    @Test fun exactScientificNameBeatsIncidentalMention() {
        val mention = entry("a", "Обзор рыб", summary = "Perca fluviatilis")
        val species = entry("z", "Речной окунь", scientific = "Perca fluviatilis")
        assertEquals(listOf(species, mention), searchKnowledge(listOf(mention, species), "PERCA FLUVIATILIS"))
    }

    @Test fun wholeTitleWordBeatsSubstringWithoutLosingRecall() {
        val incidental = entry("a", "Сомнение")
        val species = entry("z", "Сом обыкновенный")
        assertEquals(listOf(species, incidental), searchKnowledge(listOf(incidental, species), "сом"))
        assertEquals(listOf(species), searchKnowledge(listOf(species), "сом обык"))
    }

    @Test fun structuredSubjectBeatsBodyMention() {
        val mention = entry("a", "А", summary = "Камчатка")
        val subject = entry("z", "Б", subjects = setOf("Камчатка"))
        assertEquals(listOf(subject, mention), searchKnowledge(listOf(mention, subject), "камчатка"))
    }

    @Test fun reorderedTermsAndUnicodeStillMatchAcrossFields() {
        val item = entry("a", "Речной окунь", scientific = "Perca fluviatilis",
            subjects = setOf("Тёмные полосы"))
        assertEquals(listOf(item), searchKnowledge(listOf(item), "полосы\u00a0PERCA темные"))
        assertTrue(searchKnowledge(listOf(item), "perca неизвестное").isEmpty())
    }

    @Test fun identicalRelevanceUsesStableExistingOrdering() {
        val a = entry("a", "Окунь")
        val z = entry("z", "Окунь")
        assertEquals(listOf(a, z), searchKnowledge(listOf(z, a), "окунь"))
    }
}
