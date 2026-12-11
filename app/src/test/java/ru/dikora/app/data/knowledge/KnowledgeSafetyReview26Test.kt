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
class KnowledgeSafetyReview26Test {
    @Test fun reviewedSafetyAndFishingCardsRetainScopedSourceClaims() {
        val catalog = AssetKnowledgeCatalogProvider(ApplicationProvider.getApplicationContext<Context>()).load().getOrThrow()
        assertTrue(catalog.revision >= 26)
        val ids = listOf("safety-emergency-plan", "safety-thunderstorm-trip", "rules-fishing-official-check",
            "rules-fishing-basin-azov-black-sea",
            "rules-fishing-basin-baikal",
            "rules-fishing-basin-volga-caspian",
            "rules-fishing-basin-west-siberia",
            "rules-fishing-basin-northern",
            "rules-fishing-basin-east-siberia",
            "rules-fishing-basin-far-east",
            "rules-fishing-basin-western")
        for (id in ids) {
            val a = catalog.articles.single { it.id == id }
            assertEquals(KnowledgeSourceStatus.PARTIALLY_VERIFIED, a.sourceStatus)
            assertNotNull(a.verifiedAt)
            assertTrue(a.isOfflineAvailable)
            assertFalse(a.isArchived)
            assertTrue(a.sourceUrl.orEmpty().startsWith("https://"))
            assertTrue(a.body.contains("Редакционная отметка"))
        }
        val basins = catalog.articles.filter { it.id.startsWith("rules-fishing-basin-") }
        assertEquals(8, basins.size)
        assertTrue(basins.all { it.category == KnowledgeCategory.REGULATIONS && it.regions.isEmpty() &&
            it.body.contains("Сам текст нормативного акта не проверялся") })
        val entries = catalog.articles.map { KnowledgeEntry(it, KnowledgePersonalRecord(it.id)) }
        assertTrue(searchKnowledge(entries, query = "Байкальский", category = KnowledgeCategory.REGULATIONS)
            .any { it.article.id == "rules-fishing-basin-baikal" })
        assertTrue(catalog.articles.single { it.id == "safety-mchs-route-notification" }.body.contains("DALVETER"))
    }
}
