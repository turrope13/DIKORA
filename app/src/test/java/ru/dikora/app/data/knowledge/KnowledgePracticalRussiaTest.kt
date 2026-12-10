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
class KnowledgePracticalRussiaTest {
    @Test fun practicalCardsHaveStableIdsAndExplicitSourceLimits() {
        val catalog = AssetKnowledgeCatalogProvider(ApplicationProvider.getApplicationContext<Context>()).load().getOrThrow()
        assertTrue(catalog.revision >= 20)
        val ids = listOf("safety-lost-forest-stop", "guide-rescue-location-report", "safety-ice-thaw", "safety-ice-current-risk", "gear-tick-protective-clothing", "safety-tick-attached", "guide-mountain-route-weather", "guide-mchs-return-confirmation", "guide-weather-warning-timezone", "guide-autumn-forest-visibility")
        for (id in ids) {
            val article = catalog.articles.single { it.id == id }
            assertEquals(KnowledgeSourceStatus.PARTIALLY_VERIFIED, article.sourceStatus)
            assertNotNull(article.verifiedAt)
            assertTrue(article.sourceUrl.orEmpty().startsWith("https://"))
            assertTrue(article.isOfflineAvailable)
            assertFalse(article.isArchived)
            assertNull(article.imageAssetPath)
        }
    }

    @Test fun newMaterialsAreSearchableOffline() {
        val catalog = AssetKnowledgeCatalogProvider(ApplicationProvider.getApplicationContext<Context>()).load().getOrThrow()
        val entries = catalog.articles.map { KnowledgeEntry(it, KnowledgePersonalRecord(it.id)) }
        assertTrue(searchKnowledge(entries, query = "присосавшийся клещ").any { it.article.id == "safety-tick-attached" })
        assertTrue(searchKnowledge(entries, query = "часовой пояс", category = KnowledgeCategory.GUIDES)
            .any { it.article.id == "guide-weather-warning-timezone" })
    }
}
