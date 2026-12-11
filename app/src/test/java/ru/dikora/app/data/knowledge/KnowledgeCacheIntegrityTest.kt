package ru.dikora.app.data.knowledge

import android.content.Context
import android.content.SharedPreferences
import java.util.UUID
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KnowledgeCacheIntegrityTest {
    @Test fun personalCacheObservesExternalChangesAndCorruption() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences(SharedPreferencesKnowledgePersonalStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val first = SharedPreferencesKnowledgePersonalStorage(context)
        val second = SharedPreferencesKnowledgePersonalStorage(context)
        try {
            val a = KnowledgePersonalRecord("a", isFavorite = true)
            assertEquals(KnowledgeWriteResult.Updated, first.update { listOf(a) })
            val initial = (first.load() as KnowledgePersonalLoadResult.Success).records
            assertSame(initial, (first.load() as KnowledgePersonalLoadResult.Success).records)
            assertEquals(KnowledgeWriteResult.Updated, second.update { listOf(a.copy(note = "new")) })
            assertEquals("new", (first.load() as KnowledgePersonalLoadResult.Success).records.single().note)
            prefs.edit().putString("personal_v1", "{broken").commit()
            assertTrue(first.load() is KnowledgePersonalLoadResult.Failure)
            prefs.edit().clear().commit()
            assertTrue((first.load() as KnowledgePersonalLoadResult.Success).records.isEmpty())
        } finally { prefs.edit().clear().commit() }
    }

    @Test fun failedPersonalCommitWithMatchingMemoryIsNotSuccess() {
        val backing = isolatedPreferences()
        val store = SharedPreferencesKnowledgePersonalStorage(simulateCommit(backing, write = true, success = false))
        val row = KnowledgePersonalRecord("a", isFavorite = true)
        assertTrue(store.update { listOf(row) } is KnowledgeWriteResult.Failure)
        assertEquals(listOf(row), (store.load() as KnowledgePersonalLoadResult.Success).records)
        assertTrue(store.update { it } is KnowledgeWriteResult.Failure)
        assertEquals(KnowledgeWriteResult.Updated, SharedPreferencesKnowledgePersonalStorage(backing).update { it })
    }

    @Test fun successfulPersonalCommitWithoutMatchingReadbackIsRejected() {
        val backing = isolatedPreferences()
        val store = SharedPreferencesKnowledgePersonalStorage(simulateCommit(backing, write = false, success = true))
        assertTrue(store.update { listOf(KnowledgePersonalRecord("a", note = "note")) } is KnowledgeWriteResult.Failure)
        assertTrue((store.load() as KnowledgePersonalLoadResult.Success).records.isEmpty())
    }

    @Test fun failedCatalogCommitWithMatchingMemoryIsNotSuccess() {
        val backing = isolatedPreferences()
        val catalog = sampleCatalog()
        val store = SharedPreferencesKnowledgeCatalogStorage(simulateCommit(backing, write = true, success = false))
        assertTrue(store.replace(catalog) is KnowledgeWriteResult.Failure)
        assertEquals(catalog, (store.load() as KnowledgeCatalogLoadResult.Success).catalog)
        assertTrue(store.replace(catalog) is KnowledgeWriteResult.Failure)
        assertEquals(KnowledgeWriteResult.Updated, SharedPreferencesKnowledgeCatalogStorage(backing).replace(catalog))
    }

    @Test fun successfulCatalogCommitWithoutMatchingReadbackIsRejected() {
        val store = SharedPreferencesKnowledgeCatalogStorage(simulateCommit(isolatedPreferences(), write = false, success = true))
        assertTrue(store.replace(sampleCatalog()) is KnowledgeWriteResult.Failure)
        assertNull((store.load() as KnowledgeCatalogLoadResult.Success).catalog)
    }

    @Test fun ambiguousEntriesNeverReachUiOrDirectLinks() {
        val article = sampleCatalog().articles.single()
        val entry = KnowledgeEntry(article, KnowledgePersonalRecord(article.id))
        val conflicting = entry.copy(article = article.copy(title = "Different"))
        val unrelated = entry.copy(article = article.copy(id = "other"))
        val blank = KnowledgeEntry(article.copy(id = ""), KnowledgePersonalRecord(""))
        assertTrue(unambiguousKnowledgeEntries(listOf(entry, conflicting, unrelated, blank)).isEmpty())
        assertEquals(listOf(entry), unambiguousKnowledgeEntries(listOf(entry, entry)))
    }

    private fun sampleCatalog() = KnowledgeCatalog(1, listOf(
        KnowledgeArticle("sample", "Sample", KnowledgeCategory.FISH, "summary", "body", null,
            "", "", "source", null, KnowledgeSourceStatus.REFERENCE, null, true, 1)
    ))

    private fun isolatedPreferences(): SharedPreferences =
        ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("knowledge_test_" + UUID.randomUUID(), Context.MODE_PRIVATE)

    private fun simulateCommit(backing: SharedPreferences, write: Boolean, success: Boolean): SharedPreferences =
        object : SharedPreferences by backing {
            override fun edit(): SharedPreferences.Editor {
                val delegate = backing.edit()
                return object : SharedPreferences.Editor by delegate {
                    override fun putString(key: String?, value: String?): SharedPreferences.Editor {
                        if (write) delegate.putString(key, value)
                        return this
                    }
                    override fun commit(): Boolean {
                        if (write) delegate.commit()
                        return success
                    }
                }
            }
        }

    @Test fun orderCacheUsesCatalogIdentityNotRevisionAlone() {
        fun article(id: String) = KnowledgeArticle(id, id, KnowledgeCategory.FISH, "summary", "body", null,
            "", "", "source", null, KnowledgeSourceStatus.REFERENCE, null, true, 1)
        val catalog = KnowledgeCatalog(1, listOf(article("b"), article("a")))
        val cache = KnowledgeArticleOrder()
        val initial = cache.sorted(catalog)
        assertEquals(listOf("a", "b"), initial.map { it.id })
        assertSame(initial, cache.sorted(catalog))
        assertEquals(listOf("c"), cache.sorted(KnowledgeCatalog(1, listOf(article("c")))).map { it.id })
    }
}
