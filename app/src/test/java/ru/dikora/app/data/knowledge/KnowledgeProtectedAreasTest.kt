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
class KnowledgeProtectedAreasTest {
    @Test fun newReferenceCardsKeepStableIdsSourcesAndRegionScope() {
        val catalog = AssetKnowledgeCatalogProvider(ApplicationProvider.getApplicationContext<Context>()).load().getOrThrow()
        assertTrue(catalog.revision >= 19)
        val expected = mapOf(
            "guide-park-kivach" to KnowledgeRegion.NORTHWEST,
            "guide-park-kurshskaya-kosa" to KnowledgeRegion.NORTHWEST,
            "guide-park-taganay" to KnowledgeRegion.URALS,
            "guide-park-zuratkul" to KnowledgeRegion.URALS,
            "guide-park-krasnoyarsk-stolby" to KnowledgeRegion.EAST_SIBERIA,
            "guide-park-losinyi-ostrov" to KnowledgeRegion.CENTRAL,
            "guide-park-valday" to KnowledgeRegion.NORTHWEST,
            "guide-park-samarskaya-luka" to KnowledgeRegion.VOLGA,
            "guide-park-kenozero" to KnowledgeRegion.EUROPEAN_NORTH,
            "guide-park-kronotsky" to KnowledgeRegion.KAMCHATKA,
            "safety-mchs-route-notification" to null,
            "guide-weather-warning-bulletin" to null
        )
        for ((id, region) in expected) {
            val item = catalog.articles.single { it.id == id }
            assertEquals(KnowledgeSourceStatus.PARTIALLY_VERIFIED, item.sourceStatus)
            assertTrue(item.sourceUrl.orEmpty().startsWith("https://"))
            assertNotNull(item.verifiedAt)
            assertTrue(item.isOfflineAvailable)
            assertFalse(item.isArchived)
            assertEquals(region?.let { setOf(it) }.orEmpty(), item.regions)
            assertNull(item.imageAssetPath)
        }
    }
}
