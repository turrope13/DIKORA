package ru.dikora.app.data.knowledge

import org.json.JSONObject
import java.net.URI
import java.util.Locale

internal data class KnowledgePhoto(
    val path: String, val author: String, val license: String,
    val source: String, val licenseUrl: String, val description: String,
    val transformations: String
)

internal data class KnowledgePhotoGallery(val photos: List<KnowledgePhoto>, val omittedCount: Int = 0)

/** Bundled credits are immutable for the running app version. Parse once, off the UI thread.
 * Access to the private JSONObject is serialized; callers receive only immutable photo records.
 */
internal object BundledKnowledgePhotoCredits {
    private var cached: JSONObject? = null

    @Synchronized
    fun gallery(context: android.content.Context, articleId: String, primary: String): KnowledgePhotoGallery {
        val root = cached ?: context.applicationContext.assets.open("knowledge/photo-credits.json")
            .bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }.also { cached = it }
        return readKnowledgePhotoGallery(root, articleId, primary)
    }
}

/** Resolve only reviewed, attributed images belonging to the requested article and cover. */
internal fun readKnowledgePhotoGallery(root: JSONObject, articleId: String, primary: String): KnowledgePhotoGallery {
    val row = root.optJSONObject(articleId) ?: return KnowledgePhotoGallery(emptyList())
    val cover = parseKnowledgePhoto(row)?.takeIf { it.path == primary } ?: return KnowledgePhotoGallery(emptyList())
    val photos = mutableListOf(cover)
    val seen = mutableSetOf(cover.path)
    val additional = row.optJSONArray("gallery")
    var omitted = 0
    for (index in 0 until (additional?.length() ?: 0)) {
        // Once the display cap is reached, count the remaining rows without parsing metadata.
        if (photos.size >= 32) {
            omitted += requireNotNull(additional).length() - index
            break
        }
        val photo = additional?.optJSONObject(index)?.let(::parseKnowledgePhoto)
        if (photo == null || !seen.add(photo.path)) omitted++
        else photos.add(photo)
    }
    return KnowledgePhotoGallery(photos.toList(), omitted)
}

private fun parseKnowledgePhoto(row: JSONObject): KnowledgePhoto? {
    fun required(key: String) = (row.opt(key) as? String)?.takeIf { it.isNotBlank() }
    val path = required("assetPath") ?: return null
    val digest = required("sha256") ?: return null
    if (!digest.matches(Regex("[a-f0-9]{64}")) || path != "knowledge/photos/$digest.webp" ||
        row.opt("identityReviewed") != true) return null
    val author = required("author") ?: return null
    val license = required("license") ?: return null
    val source = required("sourceUrl") ?: return null
    val licenseUrl = required("licenseUrl") ?: return null
    val description = required("description") ?: return null
    val transformations = required("transformations") ?: return null
    if (safePhotoUri(source) == null || safePhotoUri(required("originalUrl") ?: return null) == null) return null
    val uri = safePhotoUri(licenseUrl) ?: return null
    val expected = when (license) {
        "CC0-1.0" -> "/publicdomain/zero/1.0"
        "CC-BY-3.0", "CC-BY-4.0", "CC-BY-SA-3.0", "CC-BY-SA-4.0" ->
            "/licenses/" + license.removePrefix("CC-").substringBeforeLast('-').lowercase(Locale.ROOT) + "/" + license.substringAfterLast('-')
        else -> return null
    }
    if (uri.host != "creativecommons.org" ||
        !uri.path.matches(Regex(Regex.escape(expected) + "(?:/deed\\.[a-zA-Z-]+)?/?")) ||
        uri.query != null || uri.fragment != null) return null
    return KnowledgePhoto(path, author, license, source, licenseUrl, description, transformations)
}

private fun safePhotoUri(value: String): URI? = runCatching { URI(value) }.getOrNull()?.takeIf {
    it.scheme == "https" && !it.host.isNullOrBlank() && it.userInfo == null && (it.port == -1 || it.port == 443)
}
