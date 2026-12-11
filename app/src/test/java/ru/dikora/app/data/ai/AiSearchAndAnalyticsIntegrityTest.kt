package ru.dikora.app.data.ai

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus

class AiSearchAndAnalyticsIntegrityTest {
    @Test fun journalContextRejectsWrongKindAndOrphanEvents() {
        val fishing = ru.dikora.app.data.journal.OutingKind.FISHING
        val hunting = ru.dikora.app.data.journal.OutingKind.HUNTING
        val rest = ru.dikora.app.data.journal.OutingKind.REST
        val catchType = ru.dikora.app.data.journal.JournalEventType.FISHING_RESULT
        val observation = ru.dikora.app.data.journal.JournalEventType.HUNT_OBSERVATION
        val note = ru.dikora.app.data.journal.JournalEventType.NOTE
        assertTrue(isAiJournalEventCompatible(fishing, catchType))
        assertTrue(isAiJournalEventCompatible(hunting, observation))
        assertFalse(isAiJournalEventCompatible(rest, catchType))
        assertFalse(isAiJournalEventCompatible(fishing, observation))
        assertFalse(isAiJournalEventCompatible(null, note))
        assertTrue(isAiJournalEventCompatible(rest, note))
    }

    @Test fun scientificNameFieldSupportsOfflineSearch() {
        val record = AiLocalRecord(AiModule.KNOWLEDGE, "sable", "Соболь", "",
            fields = mapOf("scientificName" to "Martes zibellina"))
        assertEquals("sable", MultiDomainSearchEngine().search("Martes zibellina", listOf(record)).single().record.id)
    }

    @Test fun regionHintOnlyBoostsExistingMatches() {
        val a = AiLocalRecord(AiModule.KNOWLEDGE, "a", "Окунь", "", fields = mapOf("regional" to "Сибирь"))
        val b = a.copy(id = "b", fields = emptyMap())
        val unrelated = a.copy(id = "c", title = "Палатка")
        val results = MultiDomainSearchEngine().search("окунь", listOf(b, unrelated, a), regionConstraint = "СИБИРЬ")
        assertEquals(listOf("a", "b"), results.map { it.record.id })
        assertTrue(results.first().score > results.last().score)
    }

    @Test fun shortSearchDoesNotMatchUnrelatedSubstring() {
        val record = AiLocalRecord(AiModule.KNOWLEDGE, "a", "Сомнение", "", fields = mapOf("note" to "Сомнение"))
        assertTrue(MultiDomainSearchEngine().search("сом", listOf(record)).isEmpty())
    }

    @Test fun archivedAndWithdrawnKnowledgeAreNotSearchResults() {
        val base = AiLocalRecord(AiModule.KNOWLEDGE, "a", "Окунь", "Окунь")
        val archived = base.copy(id = "b", fields = mapOf("archived" to "true"))
        val withdrawn = base.copy(id = "c", fields = mapOf("status" to KnowledgeSourceStatus.WITHDRAWN.label))
        assertEquals(listOf("a"), MultiDomainSearchEngine().search("окунь", listOf(archived, withdrawn, base)).map { it.record.id })
    }

    @Test fun timestampAloneDoesNotMakeKnowledgeVerified() {
        val base = AiLocalRecord(AiModule.KNOWLEDGE, "a", "Статья", "", verifiedAt = 123L)
        val engine = CrossDomainAnalyticsEngine()
        assertFalse(engine.generateReport(listOf(base)).epistemicStatements.any { it.category == EpistemicCategory.VERIFIED_KNOWLEDGE })
        val verified = base.copy(fields = mapOf("status" to KnowledgeSourceStatus.VERIFIED.label))
        assertTrue(engine.generateReport(listOf(verified)).epistemicStatements.any { it.category == EpistemicCategory.VERIFIED_KNOWLEDGE })
    }

    @Test fun conflictingEventCopiesAreNotCountedAsFacts() {
        val outing = AiLocalRecord(AiModule.JOURNAL, "o", "Выезд", "", "outing")
        val event = AiLocalRecord(AiModule.JOURNAL, "o", "Улов", "", "event",
            fields = mapOf("eventId" to "e", "outingId" to "o", "eventType" to "FISHING_RESULT", "fishCount" to "3"))
        val conflicting = event.copy(fields = event.fields + ("fishCount" to "9"))
        val engine = CrossDomainAnalyticsEngine()
        assertEquals(3, engine.generateReport(listOf(outing, event, event)).totalCatches)
        assertFalse(engine.extractOutingSummaries(listOf(outing, event, conflicting)).single().hasRecordedCatch)
        assertEquals(0, engine.generateReport(listOf(outing, event, conflicting)).totalCatches)
    }

    @Test fun weatherSelectionIsIndependentOfInputOrder() {
        val outing = AiLocalRecord(AiModule.JOURNAL, "o", "Выезд", "", "outing")
        val old = AiLocalRecord(AiModule.WEATHER, "w1", "Погода", "", "observation", 100L,
            mapOf("outingId" to "o", "temperatureC" to "10"))
        val recent = old.copy(id = "w2", date = 200L, fields = old.fields + ("temperatureC" to "15"))
        val invalid = recent.copy(id = "w3", date = 300L, fields = mapOf("outingId" to "o", "temperatureC" to "NaN"))
        val engine = CrossDomainAnalyticsEngine()
        assertEquals(15f, engine.extractOutingSummaries(listOf(outing, old, invalid, recent)).single().weatherTemp!!, 0f)
        assertEquals(15f, engine.extractOutingSummaries(listOf(recent, old, outing)).single().weatherTemp!!, 0f)
    }
}
