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

    @Test fun identifierKeepsBestMatchesAcrossLargeInput() {
        val ordinary = (0..199).map { entry("ordinary-${it.toString().padStart(3, '0')}", "полосы") }
        val preferred = (0..39).map {
            val item = entry("preferred-${it.toString().padStart(2, '0')}", "полосы красный хвост")
            item.copy(article = item.article.copy(regions = setOf(KnowledgeRegion.NORTHWEST)))
        }
        val results = identifyKnowledgeCandidates(ordinary + preferred.reversed(),
            "полосы; красный хвост", null, KnowledgeRegion.NORTHWEST)
        assertEquals(preferred.take(30).map { it.article.id }, results.map { it.entry.article.id })
        assertTrue(results.all { it.regionRecorded && it.matchedTraits.size == 2 })
    }

    @Test fun identifierPreservesEncounterOrderForExactRankingTies() {
        val entries = (0..39).map { entry("same", "полосы", "Запись $it") }
        assertEquals(entries.take(30), identifyKnowledgeCandidates(entries, "полосы", null, null).map { it.entry })
    }

    @Test fun identifierNormalizesCanonicalUnicodeAndChecksCancellation() {
        val item = entry("bird", "сойка")
        assertEquals(listOf(item), identifyKnowledgeCandidates(listOf(item), "сои\u0306ка", null, null).map { it.entry })
        var checks = 0
        assertThrows(java.util.concurrent.CancellationException::class.java) {
            identifyKnowledgeCandidates(List(100) { item }, "сойка", null, null) {
                if (++checks > 15) throw java.util.concurrent.CancellationException()
            }
        }
    }

    @Test fun identifierKeepsStableLimitAndIgnoresWithdrawnEntries() {
        val withdrawn = entry("withdrawn", "полосы").let { it.copy(article = it.article.copy(sourceStatus = KnowledgeSourceStatus.WITHDRAWN)) }
        val items = (0..39).map { entry("id-" + it.toString().padStart(2, '0'), "полосы") }
        val results = identifyKnowledgeCandidates(items.reversed() + withdrawn, "полосы", null, null)
        assertEquals(items.take(30).map { it.article.id }, results.map { it.entry.article.id })
    }
}
