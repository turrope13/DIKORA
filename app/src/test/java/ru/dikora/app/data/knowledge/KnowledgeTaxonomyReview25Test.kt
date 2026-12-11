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
class KnowledgeTaxonomyReview25Test {
    @Test fun reviewedTaxaKeepStableIdsAndExplicitEvidenceScope() {
        val catalog = AssetKnowledgeCatalogProvider(ApplicationProvider.getApplicationContext<Context>()).load().getOrThrow()
        assertTrue(catalog.revision >= 25)
        val reviewed = mapOf(
            "fish-perch-eu" to "Perca fluviatilis",
            "fish-zander" to "Sander lucioperca",
            "bird-mallard" to "Anas platyrhynchos",
            "bird-capercaillie" to "Tetrao urogallus",
            "bird-whooper-swan" to "Cygnus cygnus",
            "bird-common-crane" to "Grus grus",
            "mammal-brown-bear" to "Ursus arctos",
            "mammal-eurasian-beaver" to "Castor fiber"
        )
        val snippetOnly = mapOf(
            "fish-pike" to "Esox lucius",
            "bird-great-spotted-woodpecker" to "Dendrocopos major"
        )
        val entries = catalog.articles.map { KnowledgeEntry(it, KnowledgePersonalRecord(it.id)) }
        for ((id, name) in reviewed + snippetOnly) {
            val a = catalog.articles.single { it.id == id }
            assertEquals(name, a.scientificName)
            assertTrue(a.isOfflineAvailable)
            assertFalse(a.isArchived)
            assertTrue(a.sourceUrl.orEmpty().startsWith("https://"))
            if (id in reviewed) {
                assertEquals(KnowledgeSourceStatus.PARTIALLY_VERIFIED, a.sourceStatus)
                assertNotNull(a.verifiedAt)
                assertEquals(KnowledgeEvidenceKind.TAXONOMY, a.evidence.single().kind)
                assertEquals(a.sourceUrl, a.evidence.single().sourceUrl)
            } else {
                assertEquals(KnowledgeSourceStatus.NEEDS_VERIFICATION, a.sourceStatus)
                assertNull(a.verifiedAt)
                assertTrue(a.evidence.isEmpty())
            }
            assertTrue(searchKnowledge(entries, query = name).any { it.article.id == id })
        }
    }
}
