package ru.dikora.app.data.knowledge

import android.content.Context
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
