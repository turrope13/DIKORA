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
class KnowledgeProtectedAreasExpansionTest {
    @Test fun newProtectedAreaCardsAreOfflineAndReflectSourceReviewLimits() {
        val catalog = AssetKnowledgeCatalogProvider(ApplicationProvider.getApplicationContext<Context>()).load().getOrThrow()
        assertTrue(catalog.revision >= 24)
        val reviewed = setOf("guide-park-pribaikalsky", "guide-reserve-baikalo-lensky", "guide-park-zabaikalsky",
            "guide-park-sochi", "guide-park-kislovodsky")
        val snippetOnly = setOf("guide-park-bashkiria", "guide-park-leopard-land")
        for (id in reviewed + snippetOnly) {
            val article = catalog.articles.single { it.id == id }
            assertEquals(KnowledgeCategory.GUIDES, article.category)
            assertTrue(article.isOfflineAvailable)
            assertFalse(article.isArchived)
            assertTrue(article.sourceUrl.orEmpty().startsWith("https://"))
            assertTrue(article.regions.isNotEmpty())
            assertNull(article.imageAssetPath)
            if (id in reviewed) {
                assertEquals(KnowledgeSourceStatus.PARTIALLY_VERIFIED, article.sourceStatus)
                assertNotNull(article.verifiedAt)
            } else {
                assertEquals(KnowledgeSourceStatus.NEEDS_VERIFICATION, article.sourceStatus)
                assertNull(article.verifiedAt)
            }
        }
        val entries = catalog.articles.map { KnowledgeEntry(it, KnowledgePersonalRecord(it.id)) }
        assertTrue(searchKnowledge(entries, query = "Земля леопарда").any { it.article.id == "guide-park-leopard-land" })
    }
}
