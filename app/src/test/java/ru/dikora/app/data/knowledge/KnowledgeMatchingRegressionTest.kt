package ru.dikora.app.data.knowledge

import org.junit.Assert.*
import org.junit.Test

class KnowledgeMatchingRegressionTest {
    private fun entry(id: String, summary: String, body: String = "") = KnowledgeEntry(
        KnowledgeArticle(id, "Тестовый вид", KnowledgeCategory.FISH, summary, body, null,
            "", "", "Тест", null, KnowledgeSourceStatus.REFERENCE, null, true, 1),
        KnowledgePersonalRecord(id)
    )

    @Test fun identifierDoesNotMatchInsideAnotherWord() {
        assertTrue(identifyKnowledgeCandidates(listOf(entry("a", "Сомнение")), "сом", null, null).isEmpty())
    }

    @Test fun identifierNormalizesSeparatorsAndDuplicateTraits() {
        val result = identifyKnowledgeCandidates(listOf(entry("a", "Тёмные\nполосы, красный хвост")),
            "темные полосы; ТЁМНЫЕ\u00a0ПОЛОСЫ\nкрасный хвост", null, null).single()
        assertEquals(listOf("темные полосы", "красный хвост"), result.matchedTraits)
        assertTrue(result.unconfirmedTraits.isEmpty())
    }

    @Test fun identifierDoesNotJoinIndependentFields() {
        assertTrue(identifyKnowledgeCandidates(listOf(entry("a", "Красный", "хвост")),
            "красный хвост", null, null).isEmpty())
    }

    @Test fun searchNormalizesNonbreakingSpaces() {
        val item = entry("a", "Тёмные полосы")
        assertEquals(listOf(item), searchKnowledge(listOf(item), query = "темные\u00a0полосы"))
    }

    @Test fun identifierRejectsConflictsAndDeduplicatesIdenticalRecords() {
        val valid = entry("a", "полосы")
        val conflict = valid.copy(article = valid.article.copy(title = "Другой вид"))
        val outdated = entry("b", "полосы").let {
            it.copy(article = it.article.copy(sourceStatus = KnowledgeSourceStatus.OUTDATED))
        }
        val mismatch = entry("c", "полосы").copy(personal = KnowledgePersonalRecord("other"))
        val blank = entry("", "полосы")
        assertTrue(identifyKnowledgeCandidates(listOf(valid, conflict, outdated, mismatch, blank),
            "полосы", null, null).isEmpty())
        assertEquals(listOf(valid), identifyKnowledgeCandidates(listOf(valid, valid),
            "полосы", null, null).map { it.entry })
    }

    @Test fun identifierKeepsStableLimitAndIgnoresWithdrawnEntries() {
        val withdrawn = entry("withdrawn", "полосы").let { it.copy(article = it.article.copy(sourceStatus = KnowledgeSourceStatus.WITHDRAWN)) }
        val items = (0..39).map { entry("id-" + it.toString().padStart(2, '0'), "полосы") }
        val results = identifyKnowledgeCandidates(items.reversed() + withdrawn, "полосы", null, null)
        assertEquals(items.take(30).map { it.article.id }, results.map { it.entry.article.id })
    }
}
