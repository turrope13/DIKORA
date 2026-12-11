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

    @Test fun wholeBodyWordOutranksSubstringAndUnmatchedArticle() {
        val substring = entry("a", "А", summary = "сомнение")
        val exact = entry("z", "Я", summary = "речной сом")
        val absent = entry("b", "Б", summary = "окунь")
        assertEquals(listOf(exact, substring), searchKnowledge(listOf(substring, absent, exact), "сом"))
    }

    @Test fun bodyTermsCanMatchDifferentFieldsAndMissingTermRejects() {
        val item = entry("a", "Рыбы", summary = "речной сом", subjects = setOf("Камчатка"))
        assertEquals(listOf(item), searchKnowledge(listOf(item), "сом камчатка"))
        assertTrue(searchKnowledge(listOf(item), "сом камчатка отсутствует").isEmpty())
    }

    @Test fun bodyScanningHonorsCancellation() {
        val item = entry("a", "Рыбы", summary = "речной сом")
        var checks = 0
        assertThrows(java.util.concurrent.CancellationException::class.java) {
            rankKnowledgeText(item, "рыбы", "сом", listOf("сом"), { it }) {
                if (++checks >= 5) throw java.util.concurrent.CancellationException()
            }
        }
    }

    @Test fun punctuationAndCanonicalUnicodeMatchScientificAndRussianNames() {
        val species = entry("species", "Речной окунь", scientific = "Perca fluviatilis")
        val mention = entry("mention", "Обзор рыб", summary = "Perca fluviatilis")
        assertEquals(listOf(species, mention),
            searchKnowledge(listOf(mention, species), "PERCA—FLUVIATILIS,"))
        val bird = entry("bird", "Сойка")
        assertEquals(listOf(bird), searchKnowledge(listOf(bird), "сои\u0306ка"))
    }

    @Test fun punctuationOnlyQueryDoesNotShowEveryArticle() {
        val item = entry("a", "Окунь")
        assertTrue(searchKnowledge(listOf(item), "... — ,").isEmpty())
        assertEquals(listOf(item), searchKnowledge(listOf(item), "  "))
    }

    @Test fun stableIdSearchAcceptsHyphenAndSpaceVariants() {
        val item = entry("mammal-tiger", "Тигр")
        assertEquals(listOf(item), searchKnowledge(listOf(item), "mammal-tiger"))
        assertEquals(listOf(item), searchKnowledge(listOf(item), "mammal tiger"))
    }

    @Test fun identicalRelevanceUsesStableExistingOrdering() {
        val a = entry("a", "Окунь")
        val z = entry("z", "Окунь")
        assertEquals(listOf(a, z), searchKnowledge(listOf(z, a), "окунь"))
    }
}
