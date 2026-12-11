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
class KnowledgeMammalSourceReviewTest {
    @Test fun reviewedMammalsRetainScopedEvidenceAndStableIds() {
        val catalog = AssetKnowledgeCatalogProvider(ApplicationProvider.getApplicationContext<Context>()).load().getOrThrow()
        assertTrue(catalog.revision >= 23)
        val ids = listOf("mammal-moose", "mammal-red-fox", "mammal-eurasian-lynx",
            "mammals-wolverine", "mammals-arctic-fox", "mammal-baikal-seal",
            "mammal-tiger", "mammal-leopard", "mammal-polar-bear")
        for (id in ids) {
            val a = catalog.articles.single { it.id == id }
            assertEquals(KnowledgeSourceStatus.PARTIALLY_VERIFIED, a.sourceStatus)
            assertNotNull(a.verifiedAt)
            assertFalse(a.scientificName.isNullOrBlank())
            assertEquals(KnowledgeEvidenceKind.TAXONOMY, a.evidence.single().kind)
            assertEquals(a.evidence.single().sourceUrl, a.sourceUrl)
            assertTrue(a.isOfflineAvailable)
        }
    }

    @Test fun newSpeciesAreSearchableByScientificName() {
        val catalog = AssetKnowledgeCatalogProvider(ApplicationProvider.getApplicationContext<Context>()).load().getOrThrow()
        val entries = catalog.articles.map { KnowledgeEntry(it, KnowledgePersonalRecord(it.id)) }
        assertTrue(searchKnowledge(entries, query = "Panthera tigris").any { it.article.id == "mammal-tiger" })
        assertTrue(searchKnowledge(entries, query = "Ursus maritimus").any { it.article.id == "mammal-polar-bear" })
    }
}
