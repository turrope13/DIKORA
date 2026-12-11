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
class KnowledgeMammalsRussiaTest {
    @Test fun addedMammalsHaveNamesAndScopedTaxonomyEvidence() {
        val catalog = AssetKnowledgeCatalogProvider(ApplicationProvider.getApplicationContext<Context>()).load().getOrThrow()
        assertTrue(catalog.revision >= 21)
        val expected = mapOf(
            "mammal-sable" to "Martes zibellina",
            "mammal-siberian-chipmunk" to "Eutamias sibiricus",
            "mammal-russian-desman" to "Desmana moschata",
            "mammal-bobak" to "Marmota bobak",
            "mammal-siberian-weasel" to "Mustela sibirica",
            "mammal-gray-marmot" to "Marmota baibacina",
            "mammal-tarbagan" to "Marmota sibirica",
            "mammal-common-hamster" to "Cricetus cricetus",
            "mammal-roborovski-hamster" to "Phodopus roborovskii",
            "mammal-long-tailed-hamster" to "Cricetulus longicaudatus",
            "mammal-radde-hamster" to "Mesocricetus raddei",
            "mammal-rat-like-hamster" to "Tscherskia triton"
        )
        for ((id, name) in expected) {
            val item = catalog.articles.single { it.id == id }
            assertEquals(KnowledgeCategory.MAMMALS, item.category)
            assertEquals(name, item.scientificName)
            assertEquals(KnowledgeSourceStatus.PARTIALLY_VERIFIED, item.sourceStatus)
            assertEquals(setOf(KnowledgeEvidenceKind.TAXONOMY), item.evidence.map { it.kind }.toSet())
            assertTrue(item.sourceUrl.orEmpty().startsWith("https://"))
            assertTrue(item.isOfflineAvailable)
            assertTrue(item.regions.isEmpty())
            assertNull(item.imageAssetPath)
            assertEquals(item.sourceUrl, item.evidence.single().sourceUrl)
            assertFalse(item.isArchived)
            assertTrue(item.catalogRevision >= 21)
        }
    }

    @Test fun revision21MammalsAreSearchableWithoutInventingRegionOrPhotoEvidence() {
        val catalog = AssetKnowledgeCatalogProvider(ApplicationProvider.getApplicationContext<Context>()).load().getOrThrow()
        val added = catalog.articles.filter { it.category == KnowledgeCategory.MAMMALS && it.catalogRevision == 21 }
        assertEquals(12, added.size)
        val entries = catalog.articles.map { KnowledgeEntry(it, KnowledgePersonalRecord(it.id)) }
        val addedIds = added.map { it.id }.toSet()
        for (article in added) {
            assertTrue(searchKnowledge(entries, query = requireNotNull(article.scientificName),
                category = KnowledgeCategory.MAMMALS, sourceStatus = KnowledgeSourceStatus.PARTIALLY_VERIFIED)
                .any { it.article.id == article.id })
        }
        assertTrue(searchKnowledge(entries, category = KnowledgeCategory.MAMMALS, withPhoto = true)
            .none { it.article.id in addedIds })
        for (region in KnowledgeRegion.entries) {
            assertTrue(searchKnowledge(entries, category = KnowledgeCategory.MAMMALS, region = region)
                .none { it.article.id in addedIds })
        }
    }

    @Test fun scientificNamesAreDiscoverableOffline() {
        val catalog = AssetKnowledgeCatalogProvider(ApplicationProvider.getApplicationContext<Context>()).load().getOrThrow()
        val entries = catalog.articles.map { KnowledgeEntry(it, KnowledgePersonalRecord(it.id)) }
        assertTrue(searchKnowledge(entries, query = "Martes zibellina", category = KnowledgeCategory.MAMMALS)
            .any { it.article.id == "mammal-sable" })
        assertTrue(searchKnowledge(entries, query = "Desmana moschata").any { it.article.id == "mammal-russian-desman" })
    }
}
