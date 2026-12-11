package ru.dikora.app.data.knowledge

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KnowledgePhotoMetadataTest {
    private val digest = "a".repeat(64)
    private fun row(hash: String = digest) = JSONObject()
        .put("assetPath", "knowledge/photos/$hash.webp")
        .put("sha256", hash)
        .put("identityReviewed", true)
        .put("author", "Test author")
        .put("license", "CC-BY-SA-4.0")
        .put("licenseUrl", "https://creativecommons.org/licenses/by-sa/4.0")
        .put("sourceUrl", "https://commons.wikimedia.org/?curid=123")
        .put("originalUrl", "https://upload.wikimedia.org/test.webp")
        .put("description", "Reviewed description")
        .put("transformations", "WebP conversion")

    @Test fun coverMustBelongToRequestedArticleAndMatchItsDigest() {
        val cover = row()
        val root = JSONObject().put("one", cover)
        assertTrue(readKnowledgePhotoGallery(root, "two", cover.getString("assetPath")).photos.isEmpty())
        assertTrue(readKnowledgePhotoGallery(root, "one", "knowledge/photos/other.webp").photos.isEmpty())
        cover.put("sha256", "b".repeat(64))
        assertTrue(readKnowledgePhotoGallery(root, "one", cover.getString("assetPath")).photos.isEmpty())
    }

    @Test fun invalidGalleryRowsCannotHideValidAttributedCover() {
        val cover = row()
        val good = row("b".repeat(64))
        val bad = row("c".repeat(64)).put("licenseUrl", "https://example.org/licenses/by-sa/4.0")
        cover.put("gallery", JSONArray().put(bad).put(good).put(row()))
        val gallery = readKnowledgePhotoGallery(JSONObject().put("one", cover), "one", cover.getString("assetPath"))
        assertEquals(2, gallery.photos.size)
        assertEquals(2, gallery.omittedCount)
        assertEquals("WebP conversion", gallery.photos.first().transformations)
    }

    @Test fun galleryCapPreservesOrderAndCountsEveryOmittedRow() {
        val cover = row()
        val additional = JSONArray().put(JSONObject())
        val hashes = (1..40).map { it.toString(16).padStart(64, '0') }
        hashes.forEach { additional.put(row(it)) }
        additional.put(row()).put(JSONObject())
        cover.put("gallery", additional)
        val gallery = readKnowledgePhotoGallery(JSONObject().put("one", cover), "one", cover.getString("assetPath"))
        assertEquals(32, gallery.photos.size)
        assertEquals(12, gallery.omittedCount)
        assertEquals(listOf(cover.getString("assetPath")) +
            hashes.take(31).map { "knowledge/photos/$it.webp" }, gallery.photos.map { it.path })
    }

    @Test fun sharedBundledCreditsDoNotReuseCoverAcrossDifferentArticleIdentities() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val article = AssetKnowledgeCatalogProvider(context).load().getOrThrow().articles
            .first { it.imageAssetPath?.startsWith("knowledge/photos/") == true }
        val path = requireNotNull(article.imageAssetPath)
        assertTrue(BundledKnowledgePhotoCredits.gallery(context, article.id, path).photos.isNotEmpty())
        assertTrue(BundledKnowledgePhotoCredits.gallery(context, "nonexistent-article", path).photos.isEmpty())
        assertTrue(BundledKnowledgePhotoCredits.gallery(context, article.id, "knowledge/photos/invalid.webp").photos.isEmpty())
        assertTrue(BundledKnowledgePhotoCredits.gallery(context, article.id, path).photos.isNotEmpty())
    }

    @Test fun allBundledPhotosHaveMatchingReviewedAttribution() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val root = context.assets.open("knowledge/photo-credits.json").bufferedReader().use { JSONObject(it.readText()) }
        val catalog = AssetKnowledgeCatalogProvider(context).load().getOrThrow()
        for (article in catalog.articles.filter { it.imageAssetPath?.startsWith("knowledge/photos/") == true }) {
            val gallery = readKnowledgePhotoGallery(root, article.id, requireNotNull(article.imageAssetPath))
            assertTrue(article.id, gallery.photos.isNotEmpty())
            assertEquals(article.id, 0, gallery.omittedCount)
            val row = root.getJSONObject(article.id)
            assertEquals(1 + (row.optJSONArray("gallery")?.length() ?: 0), gallery.photos.size)
        }
    }
}
