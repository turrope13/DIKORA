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
class KnowledgeEditorialSourcesTest {
    @Test fun limitedSourceReviewNeverClaimsVerification() {
        val catalog = AssetKnowledgeCatalogProvider(ApplicationProvider.getApplicationContext<Context>()).load().getOrThrow()
        assertTrue(catalog.revision >= 22)
        val ids = listOf("safety-emergency-plan", "guide-first-outing", "guides-group-plan",
            "guides-packing-list", "guide-route-review", "safety-cold-water",
            "safety-thunderstorm-trip", "safety-autumn-fishing-weather", "gear-bright-forest-clothing")
        for (id in ids) {
            val a = catalog.articles.single { it.id == id }
            assertEquals(KnowledgeSourceStatus.NEEDS_VERIFICATION, a.sourceStatus)
            assertNull(a.verifiedAt)
            assertTrue(a.sourceUrl.orEmpty().startsWith("https://"))
            assertTrue(a.body.contains("Полный текст источника не проверен"))
            assertTrue(a.isOfflineAvailable)
        }
    }

    @Test fun newSafetyAndGearCardsAreSearchableOffline() {
        val catalog = AssetKnowledgeCatalogProvider(ApplicationProvider.getApplicationContext<Context>()).load().getOrThrow()
        val entries = catalog.articles.map { KnowledgeEntry(it, KnowledgePersonalRecord(it.id)) }
        assertTrue(searchKnowledge(entries, query = "гроза", category = KnowledgeCategory.SAFETY).any { it.article.id == "safety-thunderstorm-trip" })
        assertTrue(searchKnowledge(entries, query = "заметная одежда", category = KnowledgeCategory.GEAR).any { it.article.id == "gear-bright-forest-clothing" })
    }
}
