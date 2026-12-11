package ru.dikora.app.data.knowledge

import org.junit.Assert.*
import org.junit.Test

class KnowledgeBrowseScopeTest {
    private fun entry(id: String, available: Boolean = true, saved: Boolean = false,
                      category: KnowledgeCategory = KnowledgeCategory.GUIDES,
                      archived: Boolean = false,
                      status: KnowledgeSourceStatus = KnowledgeSourceStatus.REFERENCE) =
        KnowledgeEntry(KnowledgeArticle(id, id, category, "", "", null, "", "",
            "Источник", null, status, null, available, 1, isArchived = archived),
            KnowledgePersonalRecord(id, isSavedOffline = saved))

    @Test fun fieldAvailabilityIncludesUnsavedBundledArticle() {
        val bundled = entry("a")
        val saved = entry("b", saved = true)
        val notAvailable = entry("c", available = false, saved = true)
        val entries = listOf(bundled, saved, notAvailable)
        val scope = knowledgeBrowseScope(entries, availableOfflineOnly = true)
        assertEquals(listOf(bundled, saved), scope)
        assertEquals(listOf(saved), searchKnowledge(scope, offlineOnly = true))
        assertEquals(listOf(saved, notAvailable), searchKnowledge(entries, offlineOnly = true))
    }

    @Test fun preparationScopeMatchesAdvertisedCategoryCount() {
        val guide = entry("guide")
        val gear = entry("gear", category = KnowledgeCategory.GEAR)
        val fish = entry("fish", category = KnowledgeCategory.FISH)
        val withdrawn = entry("withdrawn", status = KnowledgeSourceStatus.WITHDRAWN)
        val retired = entry("retired", archived = true)
        val missing = entry("missing", available = false)
        val scope = knowledgeBrowseScope(listOf(guide, gear, fish, withdrawn, retired, missing),
            setOf(KnowledgeCategory.GUIDES, KnowledgeCategory.GEAR), availableOfflineOnly = true)
        assertEquals(listOf(guide, gear), scope)
        assertEquals(scope.toSet(), searchKnowledge(scope).toSet())
    }

    @Test fun scopesRejectConflictsAndDeduplicateExactRecords() {
        val valid = entry("valid")
        val archived = entry("archive", archived = true)
        val conflict = valid.copy(article = valid.article.copy(title = "Other"))
        val mismatch = entry("mismatch").copy(personal = KnowledgePersonalRecord("other"))
        val blank = entry("")
        val rows = listOf(valid, conflict, archived, archived, mismatch, blank)
        assertTrue(knowledgeBrowseScope(rows).isEmpty())
        assertEquals(listOf(archived), knowledgeBrowseScope(rows, archiveOnly = true))
        assertEquals(listOf(archived), knowledgeBrowseScope(rows, includePersonalHistory = true))
        assertEquals(listOf(valid), knowledgeBrowseScope(listOf(valid, valid), availableOfflineOnly = true))
    }

    @Test fun archiveAndPersonalHistoryRemainExplicitlyAccessible() {
        val active = entry("active")
        val archived = entry("archive", archived = true)
        val withdrawn = entry("withdrawn", status = KnowledgeSourceStatus.WITHDRAWN)
        val entries = listOf(active, archived, withdrawn)
        assertEquals(listOf(active), knowledgeBrowseScope(entries))
        assertEquals(listOf(archived, withdrawn), knowledgeBrowseScope(entries, archiveOnly = true))
        assertEquals(entries, knowledgeBrowseScope(entries, includePersonalHistory = true))
    }
}
