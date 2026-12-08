package ru.dikora.app.data.knowledge.v2

import java.net.URI
import java.time.LocalDate
import java.security.MessageDigest
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.text.Normalizer
import java.util.Locale
import java.util.IllformedLocaleException
import java.util.BitSet

object KnowledgeV2Limits {
    const val MAX_VALIDATION_DIAGNOSTICS = 2_000
    const val MAX_CATALOG_BYTES = 50 * 1024 * 1024
    const val MAX_ARTICLE_BYTES = 1024 * 1024
    const val MAX_CATALOG_ARTICLES = 10_000
    const val MAX_TAXONOMY = 100
    const val MAX_TAGS = 2_000
    const val MAX_ENTITIES = 20_000
    const val MAX_SYNONYMS = 100_000
    const val MAX_SOURCES = 10_000
    const val MAX_MEDIA_CATALOG = 10_000
    const val MAX_ARTICLE_BLOCKS = 500
    const val MAX_ARTICLE_TAGS = 100
    const val MAX_ARTICLE_REGIONS = 100
    const val MAX_ARTICLE_SEASONS = 100
    const val MAX_ARTICLE_LINKS = 200
    const val MAX_ARTICLE_SOURCE_LINKS = 500
    const val MAX_ARTICLE_MEDIA = 100
    const val MAX_TITLE = 160
    const val MAX_SUMMARY = 500
    const val MAX_BLOCK_TEXT = 8_000
    const val MAX_ARTICLE_TEXT = 100_000
    const val MAX_TABLE_CELL = 2_000
    const val MAX_ID = 160
    const val MAX_SLUG = 64
    const val MAX_LABEL = 2_000
    const val MAX_URL = 2_048
}

data class KnowledgeV2ValidationContext(
    val evaluationDate: LocalDate = LocalDate.now(),
    /** Null means the project has not supplied the corresponding approved registry. */
    val approvedAdminRegionIds: Set<String>? = null,
    val approvedTerritoryIds: Set<String>? = null,
    /** Null means packaged asset paths cannot be checked in this standalone preparation stage. */
    val assetPathExists: ((String) -> Boolean)? = null,
    /** Optional byte provider enables byteSize and SHA-256 verification of packaged media. */
    val assetBytes: ((String) -> ByteArray?)? = null,
    /** External checks may veto persisted evidence; they can never establish it alone. */
    val confirmsUnknownCountry: ((Article, RegionScope) -> Boolean)? = null,
    val confirmsCompetentSafetyReview: ((Article) -> Boolean)? = null
)

/**
 * Counts exactly the bytes emitted by the UTF-8 encoder without materializing a byte array
 * proportional to [value]. The encoder uses the same default replacement policy as
 * String.toByteArray(UTF_8) for malformed UTF-16 input.
 */
internal fun utf8ByteLengthForWorkBudget(value: String): Long {
    val encoder = StandardCharsets.UTF_8.newEncoder()
        .onMalformedInput(CodingErrorAction.REPLACE)
        .onUnmappableCharacter(CodingErrorAction.REPLACE)
    val input = CharBuffer.wrap(value)
    val output = ByteBuffer.allocate(8) // UTF-8 emits at most four bytes for one code point.
    var byteCount = 0L

    fun countWrittenBytes() {
        val written = output.position().toLong()
        byteCount = if (byteCount > Long.MAX_VALUE - written) Long.MAX_VALUE else byteCount + written
    }

    while (true) {
        output.clear()
        val result = encoder.encode(input, output, true)
        countWrittenBytes()
        if (result.isError) throw IllegalStateException("UTF-8 encoder returned an error with replacement enabled.")
        if (result.isUnderflow) break
    }
    while (true) {
        output.clear()
        val result = encoder.flush(output)
        countWrittenBytes()
        if (result.isError) throw IllegalStateException("UTF-8 encoder failed while flushing.")
        if (result.isUnderflow) break
    }
    return byteCount
}

private const val MAX_VERIFICATION_WORK = 1_000_000L

private class VerificationWorkBudget(private val limit: Long) {
    var operations: Long = 0
        private set
    var exceeded: Boolean = false
        private set

    fun consume(units: Long = 1): Boolean {
        if (units < 0 || units > limit - operations) {
            exceeded = true
            return false
        }
        operations += units
        return true
    }
}


private data class ArticleReviewFingerprints(
    val claimsSha256: String,
    val scopesSha256: String,
    val safetySha256: String,
    val regionSha256: Map<String, String>,
    val sourceLinkSha256: Map<Pair<String, String>, String>
)

private class BoundedValidationIssues(private val limit: Int) : AbstractMutableList<ValidationIssue>() {
    private val values = ArrayList<ValidationIssue>(minOf(limit, 256))
    var droppedCount: Long = 0
        private set
    override val size: Int get() = values.size
    override fun get(index: Int): ValidationIssue = values[index]
    override fun add(index: Int, element: ValidationIssue) {
        if (values.size < limit) values.add(index, element) else droppedCount++
    }
    override fun removeAt(index: Int): ValidationIssue = values.removeAt(index)
    override fun set(index: Int, element: ValidationIssue): ValidationIssue = values.set(index, element)
}

object KnowledgeV2Validator {
    private val articleIdPattern = Regex("^[a-z0-9]+(?:-[a-z0-9]+)*$")
    private val directionIdPattern = Regex("^direction:[a-z0-9]+(?:-[a-z0-9]+)*$")
    private val subcategoryIdPattern = Regex("^subcategory:([a-z0-9]+(?:-[a-z0-9]+)*)\\.([a-z0-9]+(?:-[a-z0-9]+)*)$")
    private val tagIdPattern = Regex("^tag:[a-z0-9]+(?:-[a-z0-9]+)*$")
    private val sourceIdPattern = Regex("^source:[a-z0-9]+(?:-[a-z0-9]+)*$")
    private val mediaIdPattern = Regex("^media:[a-z0-9]+(?:-[a-z0-9]+)*$")
    private val entityIdPattern = Regex("^(taxon|sign|gear|place-type|concept):[a-z0-9]+(?:-[a-z0-9]+)*$")
    private val blockIdPattern = Regex("^b-[a-z0-9]+(?:-[a-z0-9]+)*$")
    private val regionIdPattern = Regex("^region:[a-z0-9]+(?:-[a-z0-9]+)*$")
    private val seasonIdPattern = Regex("^season:[a-z0-9]+(?:-[a-z0-9]+)*$")
    private val datePattern = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val sha256Pattern = Regex("^[0-9a-fA-F]{64}$")
    private val approvedTaxonomy = mapOf(
        "direction:fish" to (setOf("freshwater", "coastal", "identification", "habitat") to setOf(ArticleType.SPECIES_PROFILE, ArticleType.IDENTIFICATION_GUIDE, ArticleType.COMPARISON)),
        "direction:fauna" to (setOf("birds", "mammals", "other-groups", "identification", "behaviour") to setOf(ArticleType.SPECIES_PROFILE, ArticleType.IDENTIFICATION_GUIDE, ArticleType.COMPARISON)),
        "direction:flora" to (setOf("trees", "herbs", "berries", "habitats", "identification") to setOf(ArticleType.SPECIES_PROFILE, ArticleType.IDENTIFICATION_GUIDE, ArticleType.COMPARISON)),
        "direction:tracks" to (setOf("footprints", "trails", "other-signs", "comparison") to setOf(ArticleType.IDENTIFICATION_GUIDE, ArticleType.COMPARISON)),
        "direction:fishing-practice" to (setOf("preparation", "methods", "catch-handling", "conditions") to setOf(ArticleType.PRACTICAL_GUIDE, ArticleType.CHECKLIST)),
        "direction:hunting-practice" to (setOf("preparation", "methods", "observation", "safe-practice") to setOf(ArticleType.PRACTICAL_GUIDE, ArticleType.CHECKLIST)),
        "direction:gear" to (setOf("clothing", "packs", "navigation-communication", "use-care") to setOf(ArticleType.GEAR_GUIDE, ArticleType.CHECKLIST, ArticleType.COMPARISON)),
        "direction:methods" to (setOf("route-planning", "nature-observation", "field-methods", "checklists") to setOf(ArticleType.PRACTICAL_GUIDE, ArticleType.IDENTIFICATION_GUIDE, ArticleType.CHECKLIST)),
        "direction:safety" to (setOf("prevention", "water-cold", "emergency-communication", "first-aid") to setOf(ArticleType.SAFETY_GUIDE, ArticleType.CHECKLIST)),
        "direction:regulations" to (setOf("fishing", "hunting", "permits-access", "protected-areas") to setOf(ArticleType.REGULATORY_GUIDE, ArticleType.CHECKLIST)),
        "direction:seasonal" to (setOf("phenology", "environmental-conditions", "regional-calendar") to setOf(ArticleType.SEASONAL_OVERVIEW, ArticleType.CHECKLIST))
    )

    fun validate(
        catalog: KnowledgeV2Catalog,
        context: KnowledgeV2ValidationContext = KnowledgeV2ValidationContext()
    ): KnowledgeV2ValidationReport {
        fun failClosed(code: String, message: String): KnowledgeV2ValidationReport = KnowledgeV2ValidationReport(
            issues = listOf(ValidationIssue(code, message, "root", ValidationSeverity.FATAL_CATALOG)),
            effectiveVerificationStatuses = emptyMap()
        )

        if (catalog.taxonomy.size > KnowledgeV2Limits.MAX_TAXONOMY ||
            catalog.tags.size > KnowledgeV2Limits.MAX_TAGS || catalog.entities.size > KnowledgeV2Limits.MAX_ENTITIES ||
            catalog.synonyms.size > KnowledgeV2Limits.MAX_SYNONYMS || catalog.sources.size > KnowledgeV2Limits.MAX_SOURCES ||
            catalog.articles.size > KnowledgeV2Limits.MAX_CATALOG_ARTICLES
        ) {
            val (field, max) = when {
                catalog.taxonomy.size > KnowledgeV2Limits.MAX_TAXONOMY -> "taxonomy" to KnowledgeV2Limits.MAX_TAXONOMY
                catalog.tags.size > KnowledgeV2Limits.MAX_TAGS -> "tags" to KnowledgeV2Limits.MAX_TAGS
                catalog.entities.size > KnowledgeV2Limits.MAX_ENTITIES -> "entities" to KnowledgeV2Limits.MAX_ENTITIES
                catalog.synonyms.size > KnowledgeV2Limits.MAX_SYNONYMS -> "synonyms" to KnowledgeV2Limits.MAX_SYNONYMS
                catalog.sources.size > KnowledgeV2Limits.MAX_SOURCES -> "sources" to KnowledgeV2Limits.MAX_SOURCES
                else -> "articles" to KnowledgeV2Limits.MAX_CATALOG_ARTICLES
            }
            return KnowledgeV2ValidationReport(
                issues = listOf(ValidationIssue("catalog.array_limit", "$field превышает лимит $max.", field, ValidationSeverity.FATAL_CATALOG)),
                effectiveVerificationStatuses = emptyMap()
            )
        }

        // Reserve one catalog-wide upper-bound before expensive traversals. The estimate counts
        // text code units, nested elements, source-scope matching and the block×region×season matrix.
        val sourceScopesByIdForBudget = mutableMapOf<String, Int>()
        catalog.sources.forEach { source -> if (source.id.length <= KnowledgeV2Limits.MAX_ID) {
            sourceScopesByIdForBudget[source.id] = source.regionScopes.size
        } }
        var mediaCountForBudget = 0L
        var estimatedWork = 0L
        fun addWork(value: Long) {
            estimatedWork = if (value < 0 || estimatedWork > MAX_VERIFICATION_WORK - value) MAX_VERIFICATION_WORK + 1 else estimatedWork + value
        }
        fun addTextWork(value: String?) { if (value != null) addWork(value.length.toLong()) }
        fun addProduct(a: Long, b: Long, c: Long = 1) {
            if (a == 0L || b == 0L || c == 0L) return
            if (a > MAX_VERIFICATION_WORK / b || a * b > MAX_VERIFICATION_WORK / c) {
                estimatedWork = MAX_VERIFICATION_WORK + 1
            } else addWork(a * b * c)
        }
        addWork((catalog.taxonomy.size + catalog.tags.size + catalog.entities.size + catalog.synonyms.size + catalog.sources.size + catalog.articles.size).toLong())
        catalog.taxonomy.forEach { taxonomy ->
            if (taxonomy.subcategories.size > 100 || taxonomy.allowedArticleTypes.size > ArticleType.values().size) {
                return failClosed("validation.collection_limit", "Taxonomy nested collections exceed contract limits.")
            }
            addWork(taxonomy.subcategories.size.toLong() + taxonomy.allowedArticleTypes.size)
            addTextWork(taxonomy.id); addTextWork(taxonomy.label)
            taxonomy.subcategories.forEach { addTextWork(it.id); addTextWork(it.label) }
        }
        catalog.sources.forEach { source ->
            if (source.regionScopes.size > KnowledgeV2Limits.MAX_ARTICLE_REGIONS) {
                return failClosed("validation.collection_limit", "Source RegionScope count exceeds contract limits.")
            }
            addWork(source.regionScopes.size.toLong())
            addTextWork(source.id); addTextWork(source.title); addTextWork(source.url)
            addTextWork(source.organizationOrAuthor); addTextWork(source.limitations)
            addTextWork(source.accessedAt); addTextWork(source.checkedAt)
            source.regionScopes.forEach { scope ->
                addTextWork(scope.id); addTextWork(scope.countryCode); addTextWork(scope.adminRegionId)
                addTextWork(scope.territoryId); addTextWork(scope.label); addTextWork(scope.applicabilityNote)
                addTextWork(scope.validFrom); addTextWork(scope.validTo)
            }
        }
        catalog.tags.forEach { addTextWork(it.id); addTextWork(it.label) }
        catalog.entities.forEach { addTextWork(it.id); addTextWork(it.canonicalName); addTextWork(it.scientificName) }
        for ((articleIndex, article) in catalog.articles.withIndex()) {
            val review = article.editorialScopeReview
            val hasCollectionLimit = article.contentBlocks.size > KnowledgeV2Limits.MAX_ARTICLE_BLOCKS ||
                article.tagIds.size > KnowledgeV2Limits.MAX_ARTICLE_TAGS ||
                article.regionScopes.size > KnowledgeV2Limits.MAX_ARTICLE_REGIONS ||
                article.seasonality.size > KnowledgeV2Limits.MAX_ARTICLE_SEASONS ||
                article.relatedArticles.size > KnowledgeV2Limits.MAX_ARTICLE_LINKS ||
                article.sourceRefs.size > KnowledgeV2Limits.MAX_ARTICLE_SOURCE_LINKS ||
                article.media.size > KnowledgeV2Limits.MAX_ARTICLE_MEDIA ||
                article.offlineAvailability.requiredAssetIds.size > KnowledgeV2Limits.MAX_ARTICLE_MEDIA ||
                (review?.noEndDateEvidence?.size ?: 0) > 100 ||
                (review?.unknownCountryEvidence?.size ?: 0) > KnowledgeV2Limits.MAX_ARTICLE_REGIONS ||
                (review?.competentSafetyReview?.reviewedBlockIds?.size ?: 0) > KnowledgeV2Limits.MAX_ARTICLE_BLOCKS
            if (hasCollectionLimit) {
                val issues = mutableListOf(
                    ValidationIssue("validation.collection_limit", "An Article Kotlin model collection exceeds contract limits; validation stopped before traversal.", "root", ValidationSeverity.FATAL_CATALOG)
                )
                if (article.contentBlocks.size > KnowledgeV2Limits.MAX_ARTICLE_BLOCKS) {
                    issues += ValidationIssue("article.block_count", "contentBlocks должен содержать от 1 до ${KnowledgeV2Limits.MAX_ARTICLE_BLOCKS} блоков.", "articles[$articleIndex].contentBlocks", ValidationSeverity.FATAL_CATALOG, article.id)
                }
                return KnowledgeV2ValidationReport(issues = issues, effectiveVerificationStatuses = emptyMap())
            }
            mediaCountForBudget += article.media.size
            if (mediaCountForBudget > KnowledgeV2Limits.MAX_MEDIA_CATALOG) {
                return failClosed("validation.collection_limit", "Catalog media count exceeds contract limits.")
            }
            val regionCount = maxOf(1, article.regionScopes.size).toLong()
            val seasonCount = maxOf(1, article.seasonality.size).toLong()
            val blockCount = article.contentBlocks.size.toLong()
            addWork((article.tagIds.size + article.regionScopes.size + article.seasonality.size + article.relatedArticles.size +
                article.sourceRefs.size + article.media.size + article.offlineAvailability.requiredAssetIds.size).toLong())
            addTextWork(article.id); addTextWork(article.title); addTextWork(article.summary)
            addTextWork(article.primaryCategoryId); addTextWork(article.subcategoryId); addTextWork(article.canonicalEntityId)
            addTextWork(article.verifiedAt)
            article.tagIds.forEach { addTextWork(it) }
            article.regionScopes.forEach { scope ->
                addTextWork(scope.id); addTextWork(scope.countryCode); addTextWork(scope.adminRegionId)
                addTextWork(scope.territoryId); addTextWork(scope.label); addTextWork(scope.applicabilityNote)
                addTextWork(scope.validFrom); addTextWork(scope.validTo)
            }
            article.seasonality.forEach { season ->
                addTextWork(season.id); addTextWork(season.regionScopeId); addTextWork(season.note)
            }
            addProduct(blockCount, regionCount, seasonCount) // coverage, official matrix and per-cell checks
            addProduct(article.sourceRefs.size.toLong(), regionCount) // source-region eligibility scans
            if (article.primaryCategoryId == "direction:regulations") addProduct(blockCount, regionCount, seasonCount)
            article.contentBlocks.forEach { block ->
                addWork(1)
                when (block) {
                    is HeadingBlock -> { addTextWork(block.id); addTextWork(block.text) }
                    is ParagraphBlock -> { addTextWork(block.id); addTextWork(block.text) }
                    is RecommendationBlock -> { addTextWork(block.id); addTextWork(block.text); addTextWork(block.appliesWhen) }
                    is WarningBlock -> { addTextWork(block.id); addTextWork(block.text) }
                    is ListBlock -> {
                        if (block.items.size > 100) return failClosed("validation.collection_limit", "ListBlock items exceed contract limits.")
                        addWork(block.items.size.toLong()); addTextWork(block.id); block.items.forEach { addTextWork(it) }
                    }
                    is StepsBlock -> {
                        if (block.steps.size > 100) return failClosed("validation.collection_limit", "StepsBlock steps exceed contract limits.")
                        addWork(block.steps.size.toLong()); addTextWork(block.id); block.steps.forEach { addTextWork(it.text) }
                    }
                    is TableBlock -> {
                        if (block.columns.size > 20 || block.rows.size > 500 || block.rows.any { it.size > 20 }) {
                            return failClosed("validation.collection_limit", "TableBlock rows/cells exceed contract limits.")
                        }
                        addWork(block.columns.size.toLong() + block.rows.size); addTextWork(block.id)
                        block.columns.forEach { addTextWork(it) }
                        block.rows.forEach { row -> addWork(row.size.toLong()); row.forEach { addTextWork(it) } }
                    }
                    else -> Unit
                }
            }
            article.sourceRefs.forEach { link ->
                if (link.supportsBlockIds.size > KnowledgeV2Limits.MAX_ARTICLE_BLOCKS ||
                    link.supportsRegionScopeIds.size > KnowledgeV2Limits.MAX_ARTICLE_REGIONS ||
                    link.supportsSeasonScopeIds.size > KnowledgeV2Limits.MAX_ARTICLE_SEASONS
                ) return failClosed("validation.collection_limit", "ArticleSourceLink scope collections exceed contract limits.")
                addWork((link.supportsBlockIds.size + link.supportsRegionScopeIds.size + link.supportsSeasonScopeIds.size).toLong())
                val sourceScopes = sourceScopesByIdForBudget[link.sourceId] ?: 0
                addProduct(maxOf(1, article.regionScopes.size).toLong(), sourceScopes.toLong())
                addTextWork(link.sourceId); addTextWork(link.limitations)
                link.supportsBlockIds.forEach { addTextWork(it) }
                link.supportsRegionScopeIds.forEach { addTextWork(it) }
                link.supportsSeasonScopeIds.forEach { addTextWork(it) }
                if (link.relation == ArticleSourceRelation.SUPPORTS) {
                    addProduct(link.supportsBlockIds.size.toLong(), maxOf(1, article.regionScopes.size).toLong(), seasonCount)
                }
            }
            val noEndCount = review?.noEndDateEvidence?.size ?: 0
            val unknownCountryCount = review?.unknownCountryEvidence?.size ?: 0
            addWork((noEndCount + unknownCountryCount + (review?.competentSafetyReview?.reviewedBlockIds?.size ?: 0) * 3L).toLong())
            val maxSupportedRegions = maxOf(1, article.sourceRefs.maxOfOrNull { it.supportsRegionScopeIds.size } ?: 0)
            addProduct(noEndCount.toLong(), article.sourceRefs.size.toLong(), maxSupportedRegions.toLong()) // fingerprint matching source links and region IDs
            addProduct(article.regionScopes.size.toLong(), unknownCountryCount.toLong()) // evidence-region matching
            addTextWork(article.verificationNote)
            article.verificationNote?.let { note ->
                addWork(note.length.toLong()) // reserve the UTF-16 scan used by the allocation-free UTF-8 byte counter
                val digestBytes = utf8ByteLengthForWorkBudget(note)
                addWork(maxOf(1L, digestBytes)) // reserve exactly one SHA-256 scan per Article in UTF-8 bytes
            }
            article.relatedArticles.forEach { addTextWork(it.articleId) }
            article.offlineAvailability.requiredAssetIds.forEach { addTextWork(it) }
            article.media.forEach { media ->
                addWork(maxOf(0L, media.byteSize)) // reserve SHA-256 scanning of the declared asset bytes
                addTextWork(media.id); addTextWork(media.assetPath); addTextWork(media.caption); addTextWork(media.altText)
                addTextWork(media.mimeType); addTextWork(media.credit); addTextWork(media.license); addTextWork(media.sha256)
            }
        }
        catalog.synonyms.forEach {
            addWork((it.term.length + it.language.length).toLong())
            addTextWork(it.targetId)
        }
        val globalWorkBudget = VerificationWorkBudget(MAX_VERIFICATION_WORK)
        if (!globalWorkBudget.consume(estimatedWork)) {
            return failClosed("validation.complexity_limit", "Catalog-wide validation work exceeds the single-call budget of $MAX_VERIFICATION_WORK operations; no safe view was produced.")
        }

        val issues = BoundedValidationIssues(KnowledgeV2Limits.MAX_VALIDATION_DIAGNOSTICS)
        val sourceErrors = mutableSetOf<String>()
        val tagErrors = mutableSetOf<String>()
        val entityErrors = mutableSetOf<String>()

        fun issue(
            code: String,
            message: String,
            path: String,
            severity: ValidationSeverity,
            articleId: String? = null
        ) {
            issues += ValidationIssue(code, message, path, severity, articleId)
        }

        fun articleIssue(article: Article, code: String, message: String, suffix: String = "") =
            issue(code, message, "articles[${article.id}]$suffix", ValidationSeverity.ARTICLE_ERROR, article.id)

        fun recordIssue(path: String, code: String, message: String) =
            issue(code, message, path, ValidationSeverity.RECORD_ERROR)

        fun warning(path: String, code: String, message: String, articleId: String? = null) =
            issue(code, message, path, ValidationSeverity.WARNING, articleId)

        if (catalog.schemaVersion != 2) {
            issue("catalog.schema_version", "Поддерживается только schemaVersion 2.", "schemaVersion", ValidationSeverity.FATAL_CATALOG)
        }
        if (catalog.revision < 1) {
            issue("catalog.revision", "revision должен быть положительным целым числом.", "revision", ValidationSeverity.FATAL_CATALOG)
        }
        checkRootLimit(catalog.taxonomy.size, KnowledgeV2Limits.MAX_TAXONOMY, "taxonomy", issues)
        checkRootLimit(catalog.tags.size, KnowledgeV2Limits.MAX_TAGS, "tags", issues)
        checkRootLimit(catalog.entities.size, KnowledgeV2Limits.MAX_ENTITIES, "entities", issues)
        checkRootLimit(catalog.synonyms.size, KnowledgeV2Limits.MAX_SYNONYMS, "synonyms", issues)
        checkRootLimit(catalog.sources.size, KnowledgeV2Limits.MAX_SOURCES, "sources", issues)
        checkRootLimit(catalog.articles.size, KnowledgeV2Limits.MAX_CATALOG_ARTICLES, "articles", issues)

        val globalTaxonomyIds = mutableSetOf<String>()
        val directionById = linkedMapOf<String, Taxonomy>()
        val subcategoryParents = linkedMapOf<String, String>()
        catalog.taxonomy.forEachIndexed { index, taxonomy ->
            val path = "taxonomy[$index]"
            if (!directionIdPattern.matches(taxonomy.id) || taxonomy.id.length > KnowledgeV2Limits.MAX_ID || !validKebabSlug(taxonomy.id.removePrefix("direction:"))) {
                issue("taxonomy.id", "ID направления имеет неверный формат.", "$path.id", ValidationSeverity.FATAL_CATALOG)
            } else if (taxonomy.id !in approvedTaxonomy) {
                issue("taxonomy.unknown_direction", "ID направления отсутствует в утверждённой taxonomy контракта.", "$path.id", ValidationSeverity.FATAL_CATALOG)
            }
            val approvedDefinition = approvedTaxonomy[taxonomy.id]
            if (!globalTaxonomyIds.add(taxonomy.id)) {
                issue("taxonomy.duplicate_id", "Повтор ID в глобальной taxonomy.", "$path.id", ValidationSeverity.FATAL_CATALOG)
            }
            directionById[taxonomy.id] = taxonomy
            validateText(taxonomy.label, "taxonomy.label", "$path.label", issues, required = true, max = KnowledgeV2Limits.MAX_LABEL, severity = ValidationSeverity.FATAL_CATALOG)
            if (taxonomy.subcategories.size > 100) {
                issue("taxonomy.subcategory_limit", "Более 100 подкатегорий в одном направлении.", "$path.subcategories", ValidationSeverity.FATAL_CATALOG)
            }
            if (taxonomy.allowedArticleTypes.isEmpty() || taxonomy.allowedArticleTypes.size > ArticleType.values().size) {
                issue("taxonomy.article_type_count", "Список allowedArticleTypes пуст или превышает допустимый размер.", "$path.allowedArticleTypes", ValidationSeverity.FATAL_CATALOG)
            }
            if (taxonomy.allowedArticleTypes.distinct().size != taxonomy.allowedArticleTypes.size) {
                issue("taxonomy.duplicate_article_type", "allowedArticleTypes содержит повтор.", "$path.allowedArticleTypes", ValidationSeverity.FATAL_CATALOG)
            }
            if (approvedDefinition != null && !approvedDefinition.second.containsAll(taxonomy.allowedArticleTypes)) {
                issue("taxonomy.disallowed_article_type", "allowedArticleTypes содержит тип, запрещённый для этого направления контрактом.", "$path.allowedArticleTypes", ValidationSeverity.FATAL_CATALOG)
            }
            val expectedParent = taxonomy.id.removePrefix("direction:")
            taxonomy.subcategories.forEachIndexed { subIndex, subcategory ->
                val subPath = "$path.subcategories[$subIndex]"
                val match = subcategoryIdPattern.matchEntire(subcategory.id)
                if (match == null || subcategory.id.length > KnowledgeV2Limits.MAX_ID ||
                    (match != null && (!validKebabSlug(match.groupValues[1]) || !validKebabSlug(match.groupValues[2])))) {
                    issue("subcategory.id", "ID подкатегории имеет неверный формат.", "$subPath.id", ValidationSeverity.FATAL_CATALOG)
                } else if (match.groupValues[1] != expectedParent) {
                    issue("subcategory.parent", "ID подкатегории не соответствует родительскому направлению.", "$subPath.id", ValidationSeverity.FATAL_CATALOG)
                } else if (approvedDefinition == null || match.groupValues[2] !in approvedDefinition.first) {
                    issue("subcategory.unknown", "ID подкатегории отсутствует в утверждённой taxonomy контракта.", "$subPath.id", ValidationSeverity.FATAL_CATALOG)
                }
                if (!globalTaxonomyIds.add(subcategory.id)) {
                    issue("taxonomy.duplicate_id", "Повтор ID в глобальной taxonomy.", "$subPath.id", ValidationSeverity.FATAL_CATALOG)
                }
                subcategoryParents[subcategory.id] = taxonomy.id
                validateText(subcategory.label, "subcategory.label", "$subPath.label", issues, true, KnowledgeV2Limits.MAX_LABEL, ValidationSeverity.FATAL_CATALOG)
            }
        }

        checkGlobalDuplicates(catalog.tags.map { it.id }, "tags", "tag.duplicate_id", issues)
        val knownTags = mutableSetOf<String>()
        catalog.tags.forEachIndexed { index, tag ->
            val path = "tags[$index]"
            val issueStart = issues.size
            if (!tagIdPattern.matches(tag.id) || tag.id.length > KnowledgeV2Limits.MAX_ID || !validKebabSlug(tag.id.removePrefix("tag:"))) {
                recordIssue("$path.id", "tag.id", "ID tag имеет неверный формат.")
            }
            validateText(tag.label, "tag.label", "$path.label", issues, true, 100)
            val invalid = issues.drop(issueStart).any { it.severity == ValidationSeverity.RECORD_ERROR }
            if (invalid) tagErrors += tag.id else knownTags += tag.id
        }

        checkGlobalDuplicates(catalog.entities.map { it.id }, "entities", "entity.duplicate_id", issues)
        val knownEntities = mutableSetOf<String>()
        catalog.entities.forEachIndexed { index, entity ->
            val path = "entities[$index]"
            val issueStart = issues.size
            var invalid = false
            if (!entityIdPattern.matches(entity.id) || entity.id.length > KnowledgeV2Limits.MAX_ID ||
                (entityIdPattern.matches(entity.id) && !validKebabSlug(entity.id.substringAfter(':'))) ) {
                recordIssue("$path.id", "entity.id", "ID Entity имеет неверный формат.")
                invalid = true
            }
            validateText(entity.canonicalName, "entity.canonicalName", "$path.canonicalName", issues, true, 200)
            validateText(entity.scientificName, "entity.scientificName", "$path.scientificName", issues, false, 200)
            if (invalid || issues.drop(issueStart).any { it.severity == ValidationSeverity.RECORD_ERROR }) entityErrors += entity.id
            else knownEntities += entity.id
        }

        checkGlobalDuplicates(catalog.sources.map { it.id }, "sources", "source.duplicate_id", issues)
        val knownSources = mutableMapOf<String, Source>()
        catalog.sources.forEachIndexed { index, source ->
            val path = "sources[$index]"
            val issueStart = issues.size
            var invalid = false
            if (!sourceIdPattern.matches(source.id) || source.id.length > KnowledgeV2Limits.MAX_ID || !validKebabSlug(source.id.removePrefix("source:"))) {
                recordIssue("$path.id", "source.id", "ID Source имеет неверный формат.")
                invalid = true
            }
            validateText(source.title, "source.title", "$path.title", issues, true, 300)
            if (source.url != null && !isHttpsUrl(source.url)) {
                recordIssue("$path.url", "source.url", "URL должен быть корректным HTTPS URL без userinfo.")
                invalid = true
            }
            validateText(source.organizationOrAuthor, "source.organizationOrAuthor", "$path.organizationOrAuthor", issues, false, KnowledgeV2Limits.MAX_LABEL)
                if (source.accessedAt != null) {
                    val accessedDate = parseDate(source.accessedAt)
                    if (accessedDate == null) {
                        recordIssue("$path.accessedAt", "source.accessed_at", "accessedAt должен быть реальной ISO date YYYY-MM-DD.")
                        invalid = true
                    } else if (accessedDate.isAfter(context.evaluationDate)) {
                        recordIssue("$path.accessedAt", "source.accessed_at_future", "accessedAt не может быть в будущем.")
                        invalid = true
                    }
                }
            if (source.checkedAt != null) {
                val checkedDate = parseDate(source.checkedAt)
                if (checkedDate == null) {
                    recordIssue("$path.checkedAt", "source.checked_at", "checkedAt должен быть реальной ISO date YYYY-MM-DD.")
                    invalid = true
                } else if (checkedDate.isAfter(context.evaluationDate)) {
                    recordIssue("$path.checkedAt", "source.checked_at_future", "checkedAt не может быть в будущем.")
                    invalid = true
                }
            }
            if (source.sourceStatus == SourceStatus.CONTENT_REVIEWED && source.checkedAt == null) {
                warning("$path.checkedAt", "source.review_without_date", "CONTENT_REVIEWED без checkedAt нельзя использовать для VERIFIED.")
            }
            validateText(source.limitations, "source.limitations", "$path.limitations", issues, true, 2_000)
            if (source.regionScopes.size > KnowledgeV2Limits.MAX_ARTICLE_REGIONS) {
                recordIssue("$path.regionScopes", "source.region_limit", "Слишком много RegionScope у Source.")
                invalid = true
            }
            validateRegionScopes(source.regionScopes, path, issues, null, context)
            invalid = invalid || issues.drop(issueStart).any { it.severity == ValidationSeverity.RECORD_ERROR }
            if (!invalid) knownSources[source.id] = source else sourceErrors += source.id
        }

        val rawArticleIds = catalog.articles.map { it.id }
        checkGlobalDuplicates(rawArticleIds, "articles", "article.duplicate_id", issues)
        var totalMediaCount = 0
        val effectiveStatuses = linkedMapOf<String, EffectiveVerificationStatus>()
        val usableArticleIds = mutableSetOf<String>()
        val invalidMediaAssetIds = mutableSetOf<String>()
        val offlineCompleteness = linkedMapOf<String, OfflineCompleteness>()
        val mediaIdCounts = catalog.articles.asSequence().flatMap { it.media.asSequence() }
            .groupingBy { it.id }.eachCount()
        val allSubcategoryIds = subcategoryParents.keys

        catalog.articles.forEachIndexed { articleIndex, article ->
            val articleId = article.id
            val path = "articles[$articleIndex]"
            val reviewFingerprints = article.editorialScopeReview?.let { buildReviewFingerprints(article, it) }
            val verificationNoteSha256 = article.verificationNote?.let(::sha256)
            val errorCountBefore = issues.count { it.articleId == articleId && it.severity == ValidationSeverity.ARTICLE_ERROR }
            if (!articleIdPattern.matches(articleId) || articleId.length > KnowledgeV2Limits.MAX_ID || !validKebabSlug(articleId)) {
                articleIssue(article, "article.id", "Article ID должен быть lowercase ASCII kebab-case.", ".id")
            }
            validateText(article.title, "article.title", "$path.title", issues, true, KnowledgeV2Limits.MAX_TITLE, ValidationSeverity.ARTICLE_ERROR, articleId)
            validateText(article.summary, "article.summary", "$path.summary", issues, true, KnowledgeV2Limits.MAX_SUMMARY, ValidationSeverity.ARTICLE_ERROR, articleId)
            if (article.revision < 1) articleIssue(article, "article.revision", "revision должен быть положительным целым числом.", ".revision")
            if (article.contentBlocks.isEmpty() || article.contentBlocks.size > KnowledgeV2Limits.MAX_ARTICLE_BLOCKS) {
                articleIssue(article, "article.block_count", "contentBlocks должен содержать от 1 до ${KnowledgeV2Limits.MAX_ARTICLE_BLOCKS} блоков.", ".contentBlocks")
            }
            val blockIds = mutableSetOf<String>()
            var totalText = codePoints(article.title) + codePoints(article.summary)
            article.contentBlocks.forEachIndexed { blockIndex, block ->
                val blockPath = "$path.contentBlocks[$blockIndex]"
                if (!blockIdPattern.matches(block.id) || block.id.length !in 3..80 || !validKebabSlug(block.id.removePrefix("b-"))) {
                    articleIssue(article, "block.id", "Block ID должен соответствовать b-<stable-kebab-id> длиной 3..80.", ".contentBlocks[$blockIndex].id")
                }
                if (!blockIds.add(block.id)) articleIssue(article, "block.duplicate_id", "Повтор block ID внутри Article.", ".contentBlocks[$blockIndex].id")
                val texts = validateBlock(block, blockPath, articleId, issues)
                totalText += texts.sumOf(::codePoints)
            }
            if (totalText > KnowledgeV2Limits.MAX_ARTICLE_TEXT) articleIssue(article, "article.text_limit", "Суммарный текст Article превышает лимит.", ".contentBlocks")

            val taxonomy = directionById[article.primaryCategoryId]
            if (taxonomy == null) {
                articleIssue(article, "article.unknown_category", "primaryCategoryId не разрешается в taxonomy.", ".primaryCategoryId")
            } else if (article.type !in taxonomy.allowedArticleTypes) {
                articleIssue(article, "article.type_not_allowed", "ArticleType не разрешён для направления.", ".type")
            }
            if (article.subcategoryId != null) {
                if (article.subcategoryId !in allSubcategoryIds) {
                    articleIssue(article, "article.unknown_subcategory", "Неизвестная подкатегория; подменять её нельзя.", ".subcategoryId")
                } else if (subcategoryParents[article.subcategoryId] != article.primaryCategoryId) {
                    articleIssue(article, "article.subcategory_parent", "Подкатегория принадлежит другому направлению.", ".subcategoryId")
                }
            }
            if (article.tagIds.size > KnowledgeV2Limits.MAX_ARTICLE_TAGS) articleIssue(article, "article.tag_limit", "Слишком много tagIds.", ".tagIds")
            if (article.tagIds.distinct().size != article.tagIds.size) articleIssue(article, "article.duplicate_tag", "tagIds содержит повтор.", ".tagIds")
            article.tagIds.forEachIndexed { tagIndex, id ->
                if (!tagIdPattern.matches(id)) articleIssue(article, "article.tag_format", "tagId имеет неверный формат.", ".tagIds[$tagIndex]")
                else if (id !in knownTags || id in tagErrors) warning("$path.tagIds[$tagIndex]", "article.unknown_tag", "Неизвестный tag ID сохранён, но исключается из поиска и отображения.", articleId)
            }
            if (article.canonicalEntityId != null) {
                if (!entityIdPattern.matches(article.canonicalEntityId)) articleIssue(article, "article.entity_format", "canonicalEntityId имеет неверный формат.", ".canonicalEntityId")
                else if (article.canonicalEntityId !in knownEntities || article.canonicalEntityId in entityErrors) warning("$path.canonicalEntityId", "article.unknown_entity", "Entity link unresolved; похожая сущность не подставляется.", articleId)
            }

            if (article.regionScopes.size > KnowledgeV2Limits.MAX_ARTICLE_REGIONS) articleIssue(article, "article.region_limit", "Слишком много regionScopes.", ".regionScopes")
            validateRegionScopes(article.regionScopes, path, issues, articleId, context)
            if (article.seasonality.size > KnowledgeV2Limits.MAX_ARTICLE_SEASONS) articleIssue(article, "article.season_limit", "Слишком много seasonality entries.", ".seasonality")
            val regionIds = article.regionScopes.mapTo(mutableSetOf()) { it.id }
            val seasonIds = mutableSetOf<String>()
            article.seasonality.forEachIndexed { seasonIndex, season ->
                val seasonPath = "$path.seasonality[$seasonIndex]"
                if (!seasonIdPattern.matches(season.id) || season.id.length > KnowledgeV2Limits.MAX_ID || !validKebabSlug(season.id.removePrefix("season:"))) articleIssue(article, "season.id", "SeasonScope ID имеет неверный формат.", ".seasonality[$seasonIndex].id")
                if (!seasonIds.add(season.id)) articleIssue(article, "season.duplicate_id", "Повтор SeasonScope ID в Article.", ".seasonality[$seasonIndex].id")
                validateText(season.note, "season.note", "$seasonPath.note", issues, true, 2_000, ValidationSeverity.ARTICLE_ERROR, articleId)
                if (season.regionScopeId != null && season.regionScopeId !in regionIds) articleIssue(article, "season.region_reference", "SeasonScope может ссылаться только на RegionScope этой Article.", ".seasonality[$seasonIndex].regionScopeId")
                validateMonths(article, season, seasonIndex, issues)
            }

            if (article.relatedArticles.size > KnowledgeV2Limits.MAX_ARTICLE_LINKS) articleIssue(article, "article.related_limit", "Слишком много relatedArticles.", ".relatedArticles")
            val articleRelations = mutableSetOf<Pair<String, ArticleLinkRelation>>()
            article.relatedArticles.forEachIndexed { linkIndex, link ->
                val linkPath = "$path.relatedArticles[$linkIndex]"
                if (!articleIdPattern.matches(link.articleId)) articleIssue(article, "article.link_id_format", "related articleId имеет неверный формат.", ".relatedArticles[$linkIndex].articleId")
                if (link.articleId == article.id) articleIssue(article, "article.self_link", "Self-link запрещён.", ".relatedArticles[$linkIndex]")
                if (!articleRelations.add(link.articleId to link.relationType)) articleIssue(article, "article.duplicate_related_link", "Повтор пары articleId/relationType.", ".relatedArticles[$linkIndex]")
            }

            if (article.sourceRefs.size > KnowledgeV2Limits.MAX_ARTICLE_SOURCE_LINKS) articleIssue(article, "article.source_link_limit", "Слишком много sourceRefs.", ".sourceRefs")
            val sourceRelationPairs = mutableSetOf<Pair<String, ArticleSourceRelation>>()
            val allBlockIds = blockIds
            article.sourceRefs.forEachIndexed { linkIndex, link ->
                val linkPath = "$path.sourceRefs[$linkIndex]"
                if (!sourceIdPattern.matches(link.sourceId)) articleIssue(article, "source_link.id_format", "sourceId имеет неверный формат.", ".sourceRefs[$linkIndex].sourceId")
                if (!sourceRelationPairs.add(link.sourceId to link.relation)) articleIssue(article, "source_link.duplicate", "Повтор пары sourceId/relation.", ".sourceRefs[$linkIndex]")
                validateText(link.limitations, "source_link.limitations", "$linkPath.limitations", issues, true, 2_000, ValidationSeverity.ARTICLE_ERROR, articleId)
                if (link.supportsBlockIds.size > KnowledgeV2Limits.MAX_ARTICLE_BLOCKS) {
                    articleIssue(article, "source_link.scope_limit", "supportsBlockIds превышает лимит.", ".sourceRefs[$linkIndex].supportsBlockIds")
                } else if (link.supportsBlockIds.distinct().size != link.supportsBlockIds.size) {
                    articleIssue(article, "source_link.duplicate_block", "supportsBlockIds содержит повтор.", ".sourceRefs[$linkIndex].supportsBlockIds")
                }
                if (link.supportsRegionScopeIds.size > KnowledgeV2Limits.MAX_ARTICLE_REGIONS) {
                    articleIssue(article, "source_link.scope_limit", "supportsRegionScopeIds превышает лимит.", ".sourceRefs[$linkIndex].supportsRegionScopeIds")
                } else if (link.supportsRegionScopeIds.distinct().size != link.supportsRegionScopeIds.size) {
                    articleIssue(article, "source_link.duplicate_region", "supportsRegionScopeIds содержит повтор.", ".sourceRefs[$linkIndex].supportsRegionScopeIds")
                }
                if (link.supportsSeasonScopeIds.size > KnowledgeV2Limits.MAX_ARTICLE_SEASONS) {
                    articleIssue(article, "source_link.scope_limit", "supportsSeasonScopeIds превышает лимит.", ".sourceRefs[$linkIndex].supportsSeasonScopeIds")
                } else if (link.supportsSeasonScopeIds.distinct().size != link.supportsSeasonScopeIds.size) {
                    articleIssue(article, "source_link.duplicate_season", "supportsSeasonScopeIds содержит повтор.", ".sourceRefs[$linkIndex].supportsSeasonScopeIds")
                }
                val requiringBlocks = link.relation == ArticleSourceRelation.SUPPORTS || link.relation == ArticleSourceRelation.CONTRADICTS
                if (requiringBlocks && link.supportsBlockIds.isEmpty()) articleIssue(article, "source_link.empty_support", "SUPPORTS/CONTRADICTS требует непустой supportsBlockIds.", ".sourceRefs[$linkIndex].supportsBlockIds")
                if (!requiringBlocks && link.supportsBlockIds.isNotEmpty()) articleIssue(article, "source_link.unexpected_blocks", "Для этого relation supportsBlockIds должен быть пуст.", ".sourceRefs[$linkIndex].supportsBlockIds")
                if (!requiringBlocks && (link.supportsRegionScopeIds.isNotEmpty() || link.supportsSeasonScopeIds.isNotEmpty())) articleIssue(article, "source_link.unexpected_scopes", "Для этого relation scope lists должны быть пусты.", ".sourceRefs[$linkIndex]")
                link.supportsBlockIds.forEach { blockId ->
                    if (blockId !in allBlockIds) articleIssue(article, "source_link.unknown_block", "ArticleSourceLink ссылается на отсутствующий block ID.", ".sourceRefs[$linkIndex].supportsBlockIds")
                }
                link.supportsRegionScopeIds.forEach { scopeId ->
                    if (scopeId !in regionIds) articleIssue(article, "source_link.unknown_region", "Ссылка должна указывать RegionScope этой Article.", ".sourceRefs[$linkIndex].supportsRegionScopeIds")
                }
                link.supportsSeasonScopeIds.forEach { scopeId ->
                    if (scopeId !in seasonIds) articleIssue(article, "source_link.unknown_season", "Ссылка должна указывать SeasonScope этой Article.", ".sourceRefs[$linkIndex].supportsSeasonScopeIds")
                }
                if (link.sourceId !in knownSources || link.sourceId in sourceErrors) {
                    warning("$linkPath.sourceId", "article.unknown_source", "Source не разрешается и не подтверждает содержание; исходная ссылка сохранена.", articleId)
                }
            }

            if (article.media.size > KnowledgeV2Limits.MAX_ARTICLE_MEDIA) {
                issue("article.media_limit", "Слишком много media assets.", "$path.media", ValidationSeverity.MEDIA_ERROR, articleId)
            }
            totalMediaCount += article.media.size
            article.media.forEachIndexed { mediaIndex, media ->
                val mediaPath = "$path.media[$mediaIndex]"
                var mediaInvalid = false
                fun mediaIssue(code: String, message: String, suffix: String = "") {
                    issue(code, message, "$mediaPath$suffix", ValidationSeverity.MEDIA_ERROR, articleId)
                    mediaInvalid = true
                }
                if (!mediaIdPattern.matches(media.id) || media.id.length > KnowledgeV2Limits.MAX_ID || !validKebabSlug(media.id.removePrefix("media:"))) mediaIssue("media.id", "MediaAsset ID имеет неверный формат.", ".id")
                if ((mediaIdCounts[media.id] ?: 0) > 1) mediaIssue("media.duplicate_id", "Повтор MediaAsset ID; неоднозначный asset недоступен.", ".id")
                if (!isSafeAssetPath(media.assetPath)) mediaIssue("media.path", "assetPath должен быть безопасным относительным путём внутри assets.", ".assetPath")
                val mediaIssueCountBefore = issues.size
                validateText(media.caption, "media.caption", "$mediaPath.caption", issues, false, 2_000, ValidationSeverity.MEDIA_ERROR, articleId)
                validateText(media.altText, "media.altText", "$mediaPath.altText", issues, true, 2_000, ValidationSeverity.MEDIA_ERROR, articleId)
                validateText(media.mimeType, "media.mimeType", "$mediaPath.mimeType", issues, true, 100, ValidationSeverity.MEDIA_ERROR, articleId)
                if (media.width <= 0 || media.height <= 0 || media.byteSize < 0) mediaIssue("media.dimensions", "Размеры медиа должны быть положительными, byteSize неотрицательным.")
                if (!Regex("^image/[a-z0-9.+-]+$", RegexOption.IGNORE_CASE).matches(media.mimeType)) mediaIssue("media.mime_type", "mimeType должен задавать корректный image/* media type.", ".mimeType")
                validateText(media.credit, "media.credit", "$mediaPath.credit", issues, true, 2_000, ValidationSeverity.MEDIA_ERROR, articleId)
                validateText(media.license, "media.license", "$mediaPath.license", issues, true, 2_000, ValidationSeverity.MEDIA_ERROR, articleId)
                if (!sha256Pattern.matches(media.sha256)) mediaIssue("media.sha256", "sha256 должен содержать ровно 64 hex-символа.", ".sha256")
                if (issues.drop(mediaIssueCountBefore).any { it.severity == ValidationSeverity.MEDIA_ERROR }) mediaInvalid = true
                if (mediaInvalid) invalidMediaAssetIds += media.id

                val byteProvider = context.assetBytes
                if (byteProvider != null && isSafeAssetPath(media.assetPath)) {
                    val bytes = byteProvider(media.assetPath)
                    if (bytes == null) {
                        mediaIssue("media.asset_missing", "MediaAsset отсутствует в поставке.", ".assetPath")
                    } else {
                        if (bytes.size.toLong() != media.byteSize) mediaIssue("media.byte_size_mismatch", "byteSize не совпадает с размером поставленного файла.", ".byteSize")
                        val excessBytes = (bytes.size.toLong() - maxOf(0L, media.byteSize)).coerceAtLeast(0L)
                        if (excessBytes > 0 && !globalWorkBudget.consume(excessBytes)) {
                            issue("validation.complexity_limit", "Провайдер медиа вернул больше байт, чем было зарезервировано; validation закрыта fail-closed.", "$mediaPath.byteSize", ValidationSeverity.FATAL_CATALOG, articleId)
                            mediaIssue("media.hash_budget", "Хэширование превышает единый global work budget.", ".sha256")
                        } else {
                            val actualHash = MessageDigest.getInstance("SHA-256").digest(bytes)
                                .joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
                            if (!actualHash.equals(media.sha256, ignoreCase = true)) mediaIssue("media.hash_mismatch", "SHA-256 не совпадает с содержимым поставленного файла.", ".sha256")
                        }
                    }
                } else if (byteProvider == null && context.assetPathExists != null && isSafeAssetPath(media.assetPath)) {
                    if (!context.assetPathExists.invoke(media.assetPath)) mediaIssue("media.asset_missing", "MediaAsset path отсутствует в поставке.", ".assetPath")
                    else warning("$mediaPath.sha256", "media.hash_unchecked", "Путь найден, но фактический SHA-256 файла не проверялся.", articleId)
                } else if (isSafeAssetPath(media.assetPath)) {
                    warning("$mediaPath.assetPath", "media.presence_unchecked", "Без asset provider проверены только формат пути и checksum metadata.", articleId)
                }
                if (globalWorkBudget.exceeded) {
                    return failClosed("validation.complexity_limit", "Media verification exceeded the single-call work budget; validation stopped immediately.")
                }
                if (mediaInvalid) invalidMediaAssetIds += media.id
            }
            if (globalWorkBudget.exceeded) {
                return failClosed("validation.complexity_limit", "Media verification exceeded the single-call work budget; validation stopped immediately.")
            }

            val offlineAssetLimitExceeded = article.offlineAvailability.requiredAssetIds.size > KnowledgeV2Limits.MAX_ARTICLE_MEDIA
            if (offlineAssetLimitExceeded) {
                issue("offline.asset_limit", "requiredAssetIds превышает лимит.", "$path.offlineAvailability.requiredAssetIds", ValidationSeverity.MEDIA_ERROR, articleId)
            }
            val duplicateOfflineAssets = article.offlineAvailability.requiredAssetIds.distinct().size != article.offlineAvailability.requiredAssetIds.size
            if (duplicateOfflineAssets) {
                issue("offline.duplicate_asset", "requiredAssetIds содержит повтор.", "$path.offlineAvailability.requiredAssetIds", ValidationSeverity.MEDIA_ERROR, articleId)
            }
            val articleMedia = article.media.associateBy { it.id }
            var offlineState = if (!article.offlineAvailability.textBundled || offlineAssetLimitExceeded || duplicateOfflineAssets) {
                OfflineCompleteness.INCOMPLETE
            } else OfflineCompleteness.COMPLETE
            article.offlineAvailability.requiredAssetIds.forEachIndexed { requiredIndex, assetId ->
                val asset = articleMedia[assetId]
                when {
                    asset == null -> {
                        issue("offline.unknown_asset", "requiredAssetId не разрешается в MediaAsset этой Article; исходный ID сохранён.", "$path.offlineAvailability.requiredAssetIds[$requiredIndex]", ValidationSeverity.MEDIA_ERROR, articleId)
                        offlineState = OfflineCompleteness.INCOMPLETE
                    }
                    assetId in invalidMediaAssetIds -> offlineState = OfflineCompleteness.INCOMPLETE
                    !isSafeAssetPath(asset.assetPath) -> offlineState = OfflineCompleteness.INCOMPLETE
                    context.assetBytes != null -> Unit
                    context.assetPathExists != null -> {
                        if (!context.assetPathExists.invoke(asset.assetPath)) {
                            issue("offline.asset_missing", "Обязательный asset отсутствует в поставке.", "$path.offlineAvailability.requiredAssetIds[$requiredIndex]", ValidationSeverity.MEDIA_ERROR, articleId)
                            invalidMediaAssetIds += assetId
                            offlineState = OfflineCompleteness.INCOMPLETE
                        }
                    }
                    else -> {
                        warning("$path.offlineAvailability.requiredAssetIds[$requiredIndex]", "offline.asset_presence_unchecked", "Физическое наличие обязательного asset не проверено.", articleId)
                        if (offlineState == OfflineCompleteness.COMPLETE) offlineState = OfflineCompleteness.UNKNOWN
                    }
                }
            }
            offlineCompleteness[articleId] = offlineState

            if (article.verifiedAt != null) {
                val checkedDate = parseDate(article.verifiedAt)
                if (checkedDate == null) articleIssue(article, "article.verified_at", "verifiedAt должен быть реальной ISO date YYYY-MM-DD.", ".verifiedAt")
                else if (checkedDate.isAfter(context.evaluationDate)) articleIssue(article, "article.verified_at_future", "verifiedAt не может быть в будущем.", ".verifiedAt")
            }
            validateText(article.verificationNote, "article.verification_note", "$path.verificationNote", issues, false, 2_000, ValidationSeverity.ARTICLE_ERROR, articleId)
            when (article.verificationStatus) {
                ArticleVerificationStatus.UNVERIFIED -> {
                    if (article.verifiedAt != null) articleIssue(article, "verification.unexpected_date", "Для UNVERIFIED verifiedAt должен быть null.", ".verifiedAt")
                }
                ArticleVerificationStatus.REFERENCE -> {
                    if (article.verifiedAt != null) articleIssue(article, "verification.unexpected_date", "Для REFERENCE verifiedAt должен быть null.", ".verifiedAt")
                    warning("$path.verificationStatus", "verification.reference_requires_editorial_review", "REFERENCE означает редакционную проверку назначения/структуры, а не подтверждение всех фактов.", articleId)
                }
                ArticleVerificationStatus.VERIFIED -> {
                    if (article.verifiedAt == null) articleIssue(article, "verification.missing_date", "VERIFIED требует verifiedAt.", ".verifiedAt")
                    if (article.verificationNote.isNullOrBlank()) articleIssue(article, "verification.missing_note", "VERIFIED требует непустой verificationNote.", ".verificationNote")
                }
                ArticleVerificationStatus.STALE -> {
                    if (article.verifiedAt == null) articleIssue(article, "verification.stale_missing_date", "STALE требует дату прежней полной проверки.", ".verifiedAt")
                    if (article.verificationNote.isNullOrBlank()) articleIssue(article, "verification.stale_missing_note", "STALE требует verificationNote.", ".verificationNote")
                }
                ArticleVerificationStatus.CONFLICTING -> {
                    if (article.verifiedAt != null) articleIssue(article, "verification.conflicting_date", "Для CONFLICTING verifiedAt должен быть null.", ".verifiedAt")
                    if (article.verificationNote.isNullOrBlank()) articleIssue(article, "verification.conflicting_missing_note", "CONFLICTING требует verificationNote.", ".verificationNote")
                }
            }
            validateEditorialScopeReview(article, path, issues, context, reviewFingerprints, verificationNoteSha256)
            if (article.verificationStatus == ArticleVerificationStatus.CONFLICTING && article.sourceRefs.none { it.relation == ArticleSourceRelation.CONTRADICTS }) {
                warning("$path.verificationStatus", "verification.conflicting_editorial_basis", "CONFLICTING требует документированного основания; машинного конфликта среди ArticleSourceLink не найдено.", articleId)
            }

            val approvedAt = article.verifiedAt?.let(::parseDate)
            var evidenceComplete = true
            if (article.verificationStatus == ArticleVerificationStatus.VERIFIED) {
                if (approvedAt == null || article.verificationNote.isNullOrBlank()) evidenceComplete = false
                val verifiedDate = approvedAt ?: context.evaluationDate
                val dimensionsWithinLimits = article.contentBlocks.size <= KnowledgeV2Limits.MAX_ARTICLE_BLOCKS &&
                    article.regionScopes.size <= KnowledgeV2Limits.MAX_ARTICLE_REGIONS &&
                    article.seasonality.size <= KnowledgeV2Limits.MAX_ARTICLE_SEASONS &&
                    article.sourceRefs.size <= KnowledgeV2Limits.MAX_ARTICLE_SOURCE_LINKS
                val noEndEvidencePairs = if (dimensionsWithinLimits) buildPersistedNoEndEvidencePairs(
                    article, knownSources, verifiedDate, context.evaluationDate, reviewFingerprints, verificationNoteSha256
                ) else emptySet()
                val noRegionalClaimsConfirmed = article.editorialScopeReview?.noRegionalClaims?.let {
                    isValidEditorialConfirmation(it, article, verifiedDate, context.evaluationDate, reviewFingerprints, verificationNoteSha256)
                } == true
                val noSeasonalClaimsConfirmed = article.editorialScopeReview?.noSeasonalClaims?.let {
                    isValidEditorialConfirmation(it, article, verifiedDate, context.evaluationDate, reviewFingerprints, verificationNoteSha256)
                } == true
                if (article.regionScopes.isEmpty() && !noRegionalClaimsConfirmed) {
                    evidenceComplete = false
                    warning("$path.regionScopes", "verification.region_absence_review", "Пустой regionScopes не доказывает отсутствие региональных утверждений; требуется сохранённое подтверждение, связанное с verificationNote.", articleId)
                }
                if (article.seasonality.isEmpty() && !noSeasonalClaimsConfirmed) {
                    evidenceComplete = false
                    warning("$path.seasonality", "verification.season_absence_review", "Пустая seasonality не доказывает отсутствие сезонных утверждений; требуется сохранённое подтверждение, связанное с verificationNote.", articleId)
                }

                article.regionScopes.forEach { region ->
                    if (region.countryCode == null) {
                        val persistedUnknownCountry = hasValidUnknownCountryEvidence(
                            article, region, verifiedDate, context.evaluationDate, reviewFingerprints, verificationNoteSha256
                        )
                        val callbackAllows = context.confirmsUnknownCountry?.invoke(article, region) != false
                        if (!persistedUnknownCountry || !callbackAllows) {
                            evidenceComplete = false
                            warning("$path.regionScopes", "verification.country_unknown_review", "Nullable countryCode требует сохранённого подтверждения для этой RegionScope и verificationNote; внешний callback может только запретить, но не создать evidence.", articleId)
                        }
                    }
                    if (region.adminRegionId != null && (context.approvedAdminRegionIds == null || region.adminRegionId !in context.approvedAdminRegionIds)) evidenceComplete = false
                    if (region.territoryId != null && (context.approvedTerritoryIds == null || region.territoryId !in context.approvedTerritoryIds)) evidenceComplete = false
                    if (region.validityStatus == RegionValidityStatus.NO_END_DATE_STATED &&
                        noEndEvidencePairs.none { it.second == region.id }) {
                        evidenceComplete = false
                        warning("$path.regionScopes", "verification.open_end_manual_evidence", "NO_END_DATE_STATED требует точного reviewed Source, checkedAt, SourceLink, даты и сохранённого evidence для той же пары sourceId/regionScopeId.", articleId)
                    }
                }

                if (!dimensionsWithinLimits) {
                    evidenceComplete = false
                    warning("$path.verificationStatus", "verification.coverage_dimensions", "VERIFIED-покрытие не вычислено: одна или несколько размерностей выше лимита.", articleId)
                } else {
                    val verifiedSupports = article.sourceRefs.mapNotNull { link ->
                        if (link.relation != ArticleSourceRelation.SUPPORTS) return@mapNotNull null
                        val source = knownSources[link.sourceId] ?: return@mapNotNull null
                        val checkedAt = source.checkedAt?.let(::parseDate) ?: return@mapNotNull null
                        if (source.sourceStatus == SourceStatus.CONTENT_REVIEWED && !checkedAt.isAfter(verifiedDate)) link to source else null
                    }
                    val regionCount = maxOf(1, article.regionScopes.size)
                    val seasonCount = maxOf(1, article.seasonality.size)
                    val coverage = Array(article.contentBlocks.size) { Array(regionCount) { BitSet(seasonCount) } }
                    val officialCoverage = if (article.primaryCategoryId == "direction:regulations") {
                        Array(article.contentBlocks.size) { Array(regionCount) { BitSet(seasonCount) } }
                    } else null
                    val requiredSeasonsByRegion = Array(regionCount) { regionIndex ->
                        BitSet(seasonCount).also { required ->
                            if (article.seasonality.isEmpty()) {
                                if (noSeasonalClaimsConfirmed) required.set(0)
                            } else {
                                val regionId = article.regionScopes.getOrNull(regionIndex)?.id
                                article.seasonality.forEachIndexed { seasonIndex, season ->
                                    if (season.regionScopeId == null || season.regionScopeId == regionId) required.set(seasonIndex)
                                }
                                if (required.isEmpty()) {
                                    evidenceComplete = false
                                    warning("$path.seasonality", "verification.season_region_matrix", "У RegionScope нет применимого SeasonScope: global season имеет regionScopeId=null, иначе сезон относится только к указанному региону.", articleId)
                                }
                            }
                        }
                    }
                    val blockIndexById = article.contentBlocks.mapIndexed { index, block -> block.id to index }.toMap()
                    val sourceRegionCoverage = mutableMapOf<Pair<String, String>, Boolean>()

                    fun coversRegionCached(source: Source, region: RegionScope): Boolean {
                        val key = source.id to region.id
                        return sourceRegionCoverage.getOrPut(key) {
                            sourceCoversRegion(
                                source, region, verifiedDate, context.evaluationDate,
                                (source.id to region.id) in noEndEvidencePairs
                            )
                        }
                    }

                    for ((link, source) in verifiedSupports) {
                        val supportedRegionIds = link.supportsRegionScopeIds.take(KnowledgeV2Limits.MAX_ARTICLE_REGIONS).toHashSet()
                        val eligibleRegions = mutableListOf<Int>()
                        if (article.regionScopes.isEmpty()) {
                            if (link.supportsRegionScopeIds.isEmpty() && noRegionalClaimsConfirmed) eligibleRegions += 0
                        } else {
                            for ((regionIndex, region) in article.regionScopes.withIndex()) {
                                if (region.id in supportedRegionIds && coversRegionCached(source, region)) eligibleRegions += regionIndex
                            }
                        }
                        val supportedSeasonIds = link.supportsSeasonScopeIds.take(KnowledgeV2Limits.MAX_ARTICLE_SEASONS).toHashSet()
                        if (eligibleRegions.isEmpty()) continue

                        for (blockId in link.supportsBlockIds.take(KnowledgeV2Limits.MAX_ARTICLE_BLOCKS)) {
                            val blockIndex = blockIndexById[blockId] ?: continue
                            for (regionIndex in eligibleRegions) {
                                val regionSeasonMask = BitSet(seasonCount)
                                if (article.seasonality.isEmpty()) {
                                    if (link.supportsSeasonScopeIds.isEmpty() && noSeasonalClaimsConfirmed) regionSeasonMask.set(0)
                                } else {
                                    article.seasonality.forEachIndexed { seasonIndex, season ->
                                        val regionId = article.regionScopes.getOrNull(regionIndex)?.id
                                        val appliesToRegion = season.regionScopeId == null || season.regionScopeId == regionId
                                        if (appliesToRegion && season.id in supportedSeasonIds) regionSeasonMask.set(seasonIndex)
                                    }
                                }
                                if (regionSeasonMask.isEmpty()) continue
                                coverage[blockIndex][regionIndex].or(regionSeasonMask)
                                if (officialCoverage != null && source.sourceType == SourceType.PRIMARY_OFFICIAL) {
                                    officialCoverage[blockIndex][regionIndex].or(regionSeasonMask)
                                }
                            }
                        }
                    }

                    for (blockIndex in article.contentBlocks.indices) {
                        for (regionIndex in 0 until regionCount) {
                            val required = requiredSeasonsByRegion[regionIndex]
                            val mask = coverage[blockIndex][regionIndex]
                            val missing = (required.clone() as BitSet).also { it.andNot(mask) }
                            if (required.isEmpty() || !missing.isEmpty()) evidenceComplete = false
                        }
                    }

                    if (officialCoverage != null) {
                        val officialComplete = article.regionScopes.isNotEmpty() &&
                            article.contentBlocks.indices.all { blockIndex ->
                                article.regionScopes.indices.all { regionIndex ->
                                    val required = requiredSeasonsByRegion[regionIndex]
                                    val missing = (required.clone() as BitSet).also { it.andNot(officialCoverage[blockIndex][regionIndex]) }
                                    !required.isEmpty() && missing.isEmpty()
                                }
                            }
                        if (article.regionScopes.isEmpty() || article.regionScopes.any { it.validityStatus == RegionValidityStatus.UNKNOWN } || !officialComplete) {
                            evidenceComplete = false
                            warning("$path.verificationStatus", "verification.regulatory_evidence", "VERIFIED для норм требует первичный официальный Source, регион и временное покрытие.", articleId)
                        }
                    }
                }

                if (article.primaryCategoryId == "direction:safety") {
                    val persistedReview = hasValidCompetentSafetyReview(article, verifiedDate, context.evaluationDate, reviewFingerprints, verificationNoteSha256)
                    val callbackAllows = context.confirmsCompetentSafetyReview?.invoke(article) != false
                    if (!persistedReview || !callbackAllows) {
                        evidenceComplete = false
                        warning("$path.verificationStatus", "verification.safety_review_unverifiable", "Нужно сохранённое safety review, привязанное ко всем блокам, версии и verificationNote; внешний callback не заменяет evidence.", articleId)
                    }
                }
            }

            val unresolvedContradiction = article.sourceRefs.any { link ->
                link.relation == ArticleSourceRelation.CONTRADICTS && link.supportsBlockIds.isNotEmpty() &&
                    knownSources[link.sourceId]?.let { it.sourceStatus == SourceStatus.CONTENT_REVIEWED && it.checkedAt != null } == true
            }
            if (unresolvedContradiction && article.verificationStatus == ArticleVerificationStatus.VERIFIED) {
                warning("$path.sourceRefs", "verification.unresolved_contradiction", "Есть CONTRADICTS для существенного блока; эффективный статус CONFLICTING до редакционного разрешения.", articleId)
            }
            if (!evidenceComplete && article.verificationStatus == ArticleVerificationStatus.VERIFIED) {
                warning("$path.verificationStatus", "verification.evidence_incomplete", "Не все обязательные источники, регионы и сезоны явно подтверждены; эффективный статус не выше UNVERIFIED.", articleId)
            }

            val hasArticleError = issues.count { it.articleId == articleId && it.severity == ValidationSeverity.ARTICLE_ERROR } > errorCountBefore
            val startsInFuture = article.regionScopes.any { scope ->
                scope.validFrom?.let(::parseDate)?.isAfter(context.evaluationDate) == true
            }
            val scopeExpired = article.regionScopes.any { scope ->
                scope.validTo?.let(::parseDate)?.isBefore(context.evaluationDate) == true
            }
            val effective = when {
                hasArticleError -> EffectiveVerificationStatus.UNVERIFIED
                article.verificationStatus == ArticleVerificationStatus.CONFLICTING || unresolvedContradiction -> EffectiveVerificationStatus.CONFLICTING
                article.verificationStatus == ArticleVerificationStatus.VERIFIED && scopeExpired -> EffectiveVerificationStatus.EXPIRED
                article.verificationStatus == ArticleVerificationStatus.VERIFIED && !evidenceComplete -> EffectiveVerificationStatus.UNVERIFIED
                article.verificationStatus == ArticleVerificationStatus.VERIFIED && startsInFuture -> EffectiveVerificationStatus.VERIFIED_FUTURE
                article.verificationStatus == ArticleVerificationStatus.VERIFIED -> EffectiveVerificationStatus.VERIFIED_CURRENT
                article.verificationStatus == ArticleVerificationStatus.REFERENCE -> EffectiveVerificationStatus.REFERENCE
                article.verificationStatus == ArticleVerificationStatus.STALE -> EffectiveVerificationStatus.STALE
                else -> EffectiveVerificationStatus.UNVERIFIED
            }
            effectiveStatuses[articleId] = effective
            if (!hasArticleError) usableArticleIds += articleId

        }

        if (totalMediaCount > KnowledgeV2Limits.MAX_MEDIA_CATALOG && issues.none { it.code == "media.catalog_limit" }) {
            issue("media.catalog_limit", "Слишком много MediaAsset в каталоге; изображения ограничены отдельно от текста.", "articles", ValidationSeverity.MEDIA_ERROR)
        }
        val (synonymIndex, usableSynonymIndices) = validateSynonyms(
            catalog.synonyms, knownTags, knownEntities, tagErrors, entityErrors, issues
        )
        var catalogFatal = issues.any { it.severity == ValidationSeverity.FATAL_CATALOG } || issues.droppedCount > 0
        if (catalogFatal) {
            usableArticleIds.clear()
            effectiveStatuses.keys.toList().forEach { effectiveStatuses[it] = EffectiveVerificationStatus.UNVERIFIED }
        }

        // Preserve source IDs in catalog data, but never resolve a link while the catalog is globally unusable.
        var relatedDiagnostics = 0
        relatedLoop@ for ((articleIndex, article) in catalog.articles.withIndex()) {
            for ((linkIndex, link) in article.relatedArticles.withIndex()) {
                if (relatedDiagnostics >= KnowledgeV2Limits.MAX_VALIDATION_DIAGNOSTICS || issues.droppedCount > 0) break@relatedLoop
                if (catalogFatal || link.articleId !in usableArticleIds) {
                    warning(
                        "articles[$articleIndex].relatedArticles[$linkIndex].articleId",
                        "article.unresolved_related_article",
                        "Связанная статья отсутствует, не прошла полную проверку или весь каталог непригоден; исходный ID сохранён.",
                        article.id
                    )
                    relatedDiagnostics++
                }
            }
        }
        catalogFatal = catalogFatal || issues.droppedCount > 0
        val boundedIssues = issues.distinctBy { Triple(it.code, it.path, it.articleId) }.toMutableList()
        if (issues.droppedCount > 0) {
            if (boundedIssues.size >= KnowledgeV2Limits.MAX_VALIDATION_DIAGNOSTICS) {
                boundedIssues.removeAt(boundedIssues.lastIndex)
            }
            boundedIssues += ValidationIssue(
                "diagnostics.limit", "Достигнут лимит диагностики; каталог закрыт fail-closed.",
                "root", ValidationSeverity.FATAL_CATALOG
            )
        }
        if (catalogFatal) {
            usableArticleIds.clear()
            effectiveStatuses.keys.toList().forEach { effectiveStatuses[it] = EffectiveVerificationStatus.UNVERIFIED }
        }

        return KnowledgeV2ValidationReport(
            issues = boundedIssues,
            effectiveVerificationStatuses = effectiveStatuses,
            synonymIndex = if (catalogFatal) emptyMap() else synonymIndex,
            usableSynonymIndices = if (catalogFatal) emptySet() else usableSynonymIndices,
            usableArticleIds = if (catalogFatal) emptySet() else usableArticleIds,
            usableSourceIds = if (catalogFatal) emptySet() else knownSources.keys - sourceErrors,
            usableEntityIds = if (catalogFatal) emptySet() else knownEntities - entityErrors,
            usableTagIds = if (catalogFatal) emptySet() else knownTags - tagErrors,
            offlineCompleteness = if (catalogFatal) emptyMap() else offlineCompleteness,
            invalidMediaAssetIds = invalidMediaAssetIds
        )
    }

    private fun validateSynonyms(
        synonyms: List<Synonym>,
        knownTags: Set<String>,
        knownEntities: Set<String>,
        tagErrors: Set<String>,
        entityErrors: Set<String>,
        issues: MutableList<ValidationIssue>
    ): Pair<Map<Pair<String, String>, SynonymIndexTarget>, Set<Int>> {
        val keys = linkedMapOf<Pair<String, String>, Pair<Pair<SynonymTargetType, String>, Int>?>()
        synonyms.forEachIndexed { index, synonym ->
            val path = "synonyms[$index]"
            validateText(synonym.term, "synonym.term", "$path.term", issues, true, 200, ValidationSeverity.WARNING)
            if (synonym.term.isBlank() || codePoints(synonym.term) > 200 || containsHtmlMarkup(synonym.term)) return@forEachIndexed
            if (synonym.language.isBlank() || synonym.language.any { it.code > 0x7f }) {
                issues += ValidationIssue("synonym.language", "language должен быть корректным BCP-47 ASCII tag.", "$path.language", ValidationSeverity.WARNING)
                return@forEachIndexed
            }
            val canonicalLanguage = try {
                Locale.Builder().setLanguageTag(synonym.language).build()
                asciiLowercase(synonym.language)
            } catch (_: IllformedLocaleException) {
                issues += ValidationIssue("synonym.language", "language должен быть корректным BCP-47 tag.", "$path.language", ValidationSeverity.WARNING)
                return@forEachIndexed
            }
            val targetExists = when (synonym.targetType) {
                SynonymTargetType.TAG -> synonym.targetId in knownTags && synonym.targetId !in tagErrors
                SynonymTargetType.ENTITY -> synonym.targetId in knownEntities && synonym.targetId !in entityErrors
            }
            if (!targetExists) {
                issues += ValidationIssue("synonym.target_unresolved", "Synonym с неразрешимым target исключён из поискового индекса.", "$path.targetId", ValidationSeverity.WARNING)
                return@forEachIndexed
            }
            val key = canonicalLanguage to normalizeSynonymTerm(synonym.term)
            val target = synonym.targetType to synonym.targetId
            if (!keys.containsKey(key)) keys[key] = target to index
            else if (keys[key]?.first == target) {
                issues += ValidationIssue("synonym.duplicate", "Повтор synonym key с тем же target; лишняя запись пропускается.", path, ValidationSeverity.WARNING)
            } else {
                keys[key] = null
                issues += ValidationIssue("synonym.collision", "Synonym key неоднозначен; конфликтующие записи исключены из поиска.", path, ValidationSeverity.WARNING)
            }
        }
        val index = keys.mapNotNull { (key, targetAndIndex) ->
            targetAndIndex?.first?.let { key to SynonymIndexTarget(it.first, it.second) }
        }.toMap()
        val usableIndices = keys.values.mapNotNull { it?.second }.toSet()
        return index to usableIndices
    }

    private fun normalizeSynonymTerm(value: String): String {
        val normalized = Normalizer.normalize(value, Normalizer.Form.NFC)
        val collapsed = buildString {
            var pendingSpace = false
            var index = 0
            while (index < normalized.length) {
                val codePoint = Character.codePointAt(normalized, index)
                if (isUnicodeWhiteSpace(codePoint)) {
                    pendingSpace = true
                } else {
                    if (pendingSpace && isNotEmpty()) append(' ')
                    append(KnowledgeV2CaseFoldData.mappings[codePoint] ?: String(Character.toChars(codePoint)))
                    pendingSpace = false
                }
                index += Character.charCount(codePoint)
            }
        }
        return Normalizer.normalize(collapsed, Normalizer.Form.NFC)
    }

    private fun asciiLowercase(value: String): String = buildString(value.length) {
        value.forEach { char -> append(if (char in 'A'..'Z') (char.code + 32).toChar() else char) }
    }

    private fun isUnicodeWhiteSpace(codePoint: Int): Boolean =
        codePoint in 0x0009..0x000d || codePoint == 0x0020 || codePoint == 0x0085 ||
            codePoint == 0x00a0 || codePoint == 0x1680 || codePoint in 0x2000..0x200a ||
            codePoint == 0x2028 || codePoint == 0x2029 || codePoint == 0x202f ||
            codePoint == 0x205f || codePoint == 0x3000

    private fun validateRegionScopes(
        scopes: List<RegionScope>,
        ownerPath: String,
        issues: MutableList<ValidationIssue>,
        articleId: String?,
        context: KnowledgeV2ValidationContext
    ) {
        val seen = mutableSetOf<String>()
        scopes.forEachIndexed { index, scope ->
            val path = "$ownerPath.regionScopes[$index]"
            val severity = if (articleId == null) ValidationSeverity.RECORD_ERROR else ValidationSeverity.ARTICLE_ERROR
            fun emit(code: String, message: String, suffix: String) {
                issues += ValidationIssue(code, message, "$path$suffix", severity, articleId)
            }
            if (!regionIdPattern.matches(scope.id) || scope.id.length > KnowledgeV2Limits.MAX_ID || !validKebabSlug(scope.id.removePrefix("region:"))) emit("region.id", "RegionScope ID имеет неверный формат.", ".id")
            if (!seen.add(scope.id)) emit("region.duplicate_id", "Повтор RegionScope ID в одном владельце.", ".id")
            if (scope.countryCode != null && (scope.countryCode !in Locale.getISOCountries())) emit("region.country_code", "countryCode должен быть ISO 3166-1 alpha-2.", ".countryCode")
            if (scope.adminRegionId != null) {
                validateNonBlankField(scope.adminRegionId, "$path.adminRegionId", 160, severity, articleId, issues)
                if (context.approvedAdminRegionIds == null) {
                    issues += ValidationIssue("region.admin_registry_unavailable", "Контролируемый adminRegionId registry не передан; ID не подтверждён.", "$path.adminRegionId", ValidationSeverity.WARNING, articleId)
                } else if (scope.adminRegionId !in context.approvedAdminRegionIds) emit("region.admin_unknown", "adminRegionId отсутствует в утверждённом справочнике.", ".adminRegionId")
            }
            if (scope.territoryId != null) {
                validateNonBlankField(scope.territoryId, "$path.territoryId", 160, severity, articleId, issues)
                if (context.approvedTerritoryIds == null) {
                    issues += ValidationIssue("region.territory_registry_unavailable", "Контролируемый territoryId registry не передан; ID не подтверждён.", "$path.territoryId", ValidationSeverity.WARNING, articleId)
                } else if (scope.territoryId !in context.approvedTerritoryIds) emit("region.territory_unknown", "territoryId отсутствует в утверждённом справочнике.", ".territoryId")
            }
            validateText(scope.label, "region.label", "$path.label", issues, true, 200, severity, articleId)
            validateText(scope.applicabilityNote, "region.applicability_note", "$path.applicabilityNote", issues, true, 2_000, severity, articleId)
            if (scope.countryCode == null && scope.applicabilityNote.isBlank()) emit("region.country_unknown_reason", "При неизвестной стране требуется пояснение в applicabilityNote.", ".applicabilityNote")
            val from = scope.validFrom?.let(::parseDate)
            val to = scope.validTo?.let(::parseDate)
            if (scope.validFrom != null && from == null) emit("region.valid_from", "validFrom должен быть реальной ISO date.", ".validFrom")
            if (scope.validTo != null && to == null) emit("region.valid_to", "validTo должен быть реальной ISO date.", ".validTo")
            when (scope.validityStatus) {
                RegionValidityStatus.UNKNOWN -> if (scope.validFrom != null || scope.validTo != null) emit("region.unknown_dates", "При UNKNOWN обе даты должны быть null.", "")
                RegionValidityStatus.DATED -> {
                    if (from == null || to == null) emit("region.dated_missing_bound", "DATED требует обе границы validFrom и validTo.", "")
                    else if (from.isAfter(to)) emit("region.date_order", "validFrom не может быть позже validTo.", "")
                    if (from != null && from.isAfter(context.evaluationDate)) {
                        issues += ValidationIssue("region.future_start", "RegionScope начинается в будущем; проверьте явное подтверждение источника.", "$path.validFrom", ValidationSeverity.WARNING, articleId)
                    }
                }
                RegionValidityStatus.NO_END_DATE_STATED -> {
                    if (from == null || scope.validTo != null) emit("region.open_end_dates", "NO_END_DATE_STATED требует validFrom и null validTo.", "")
                    else issues += ValidationIssue("region.open_end_needs_evidence", "Отсутствие конечной даты проверяется редакционно по источнику на checkedAt.", path, ValidationSeverity.WARNING, articleId)
                }
            }
        }
    }

    private fun validateEditorialScopeReview(
        article: Article,
        path: String,
        issues: MutableList<ValidationIssue>,
        context: KnowledgeV2ValidationContext,
        fingerprints: ArticleReviewFingerprints?,
        verificationNoteSha256: String?
    ) {
        val review = article.editorialScopeReview ?: return
        fun warn(code: String, suffix: String, message: String) {
            issues += ValidationIssue(code, message, "$path.editorialScopeReview$suffix", ValidationSeverity.WARNING, article.id)
        }
        val approvedAt = article.verifiedAt?.let(::parseDate)
        listOfNotNull(review.noRegionalClaims, review.noSeasonalClaims).forEachIndexed { index, confirmation ->
            val field = if (index == 0 && review.noRegionalClaims != null) ".noRegionalClaims" else ".noSeasonalClaims"
            if (approvedAt == null || !isValidEditorialConfirmation(confirmation, article, approvedAt, context.evaluationDate, fingerprints, verificationNoteSha256)) {
                warn("verification.editorial_confirmation_invalid", field, "Редакционное подтверждение должно иметь reviewer, корректную дату и SHA-256 текущего verificationNote.")
            }
        }
        if (review.noEndDateEvidence.size > 100) {
            warn("verification.no_end_evidence_limit", ".noEndDateEvidence", "Слишком много записей редакционного подтверждения срока.")
        }
        if (review.unknownCountryEvidence.size > KnowledgeV2Limits.MAX_ARTICLE_REGIONS) {
            warn("verification.unknown_country_evidence_limit", ".unknownCountryEvidence", "Слишком много подтверждений неизвестной страны.")
        }
        review.competentSafetyReview?.let { evidence ->
            if (evidence.reviewedBlockIds.size > KnowledgeV2Limits.MAX_ARTICLE_BLOCKS) {
                warn("verification.safety_review_scope_limit", ".competentSafetyReview.reviewedBlockIds", "Scope safety review превышает лимит блоков.")
            }
        }
        val seen = mutableSetOf<Pair<String, String>>()
        review.noEndDateEvidence.take(100).forEachIndexed { index, evidence ->
            val field = ".noEndDateEvidence[$index]"
            val confirmedAt = parseDate(evidence.confirmedAt)
            if (evidence.regionScopeId.isBlank() || evidence.sourceId.isBlank() || evidence.reviewerId.isBlank() ||
                evidence.reviewerId.length > 160 || confirmedAt == null || approvedAt == null ||
                confirmedAt.isAfter(approvedAt) || confirmedAt.isAfter(context.evaluationDate) || verificationNoteSha256 == null ||
                !evidence.verificationNoteSha256.equals(verificationNoteSha256, ignoreCase = true)
            ) {
                warn("verification.no_end_evidence_invalid", field, "Подтверждение отсутствия конечной даты некорректно или не связано с verificationNote.")
            }
            if (!seen.add(evidence.regionScopeId to evidence.sourceId)) {
                warn("verification.no_end_evidence_duplicate", field, "Повтор подтверждения для одной пары региона и источника.")
            }
        }
    }

    private fun isValidEditorialConfirmation(
        confirmation: EditorialConfirmation,
        article: Article,
        approvedAt: LocalDate,
        evaluationDate: LocalDate,
        fingerprints: ArticleReviewFingerprints?,
        verificationNoteSha256: String?
    ): Boolean {
        val confirmedAt = parseDate(confirmation.confirmedAt) ?: return false
        val expectedNoteHash = verificationNoteSha256 ?: return false
        val reviewed = fingerprints ?: return false
        return confirmation.reviewerId.isNotBlank() &&
            confirmation.reviewerId.length <= 160 &&
            confirmation.articleRevision == article.revision &&
            confirmation.scopeSha256.equals(reviewed.scopesSha256, ignoreCase = true) &&
            confirmation.claimsSha256.equals(reviewed.claimsSha256, ignoreCase = true) &&
            !confirmedAt.isAfter(approvedAt) &&
            !confirmedAt.isAfter(evaluationDate) &&
            confirmation.verificationNoteSha256.equals(expectedNoteHash, ignoreCase = true)
    }

    private fun buildPersistedNoEndEvidencePairs(
        article: Article,
        knownSources: Map<String, Source>,
        approvedAt: LocalDate,
        evaluationDate: LocalDate,
        fingerprints: ArticleReviewFingerprints?,
        verificationNoteSha256: String?
    ): Set<Pair<String, String>> {
        val review = article.editorialScopeReview ?: return emptySet()
        val reviewed = fingerprints ?: return emptySet()
        val supportPairs = mutableSetOf<Pair<String, String>>()
        val contradictionSourcesByRegion = mutableMapOf<String, MutableSet<String>>()
        article.sourceRefs.forEach { link ->
            if (link.supportsBlockIds.isEmpty()) return@forEach
            when (link.relation) {
                ArticleSourceRelation.SUPPORTS -> link.supportsRegionScopeIds.take(KnowledgeV2Limits.MAX_ARTICLE_REGIONS).forEach { regionId ->
                    supportPairs += link.sourceId to regionId
                }
                ArticleSourceRelation.CONTRADICTS -> link.supportsRegionScopeIds.take(KnowledgeV2Limits.MAX_ARTICLE_REGIONS).forEach { regionId ->
                    contradictionSourcesByRegion.getOrPut(regionId) { mutableSetOf() } += link.sourceId
                }
                else -> Unit
            }
        }
        val expectedHash = verificationNoteSha256 ?: return emptySet()
        val result = mutableSetOf<Pair<String, String>>()
        review.noEndDateEvidence.take(100).forEach { evidence ->
            val pair = evidence.sourceId to evidence.regionScopeId
            if (evidence.regionScopeId.isBlank() || evidence.sourceId.isBlank() ||
                evidence.reviewerId.isBlank() || evidence.reviewerId.length > 160 ||
                evidence.articleRevision != article.revision ||
                evidence.claimsSha256 != reviewed.claimsSha256 ||
                evidence.scopeSha256 != reviewed.regionSha256[evidence.regionScopeId] ||
                evidence.sourceLinkSha256 != reviewed.sourceLinkSha256[pair] ||
                pair !in supportPairs ||
                contradictionSourcesByRegion[evidence.regionScopeId].orEmpty().any { it != evidence.sourceId } ||
                !evidence.verificationNoteSha256.equals(expectedHash, ignoreCase = true)
            ) return@forEach
            val confirmedAt = parseDate(evidence.confirmedAt) ?: return@forEach
            if (confirmedAt.isAfter(approvedAt) || confirmedAt.isAfter(evaluationDate)) return@forEach
            val source = knownSources[evidence.sourceId] ?: return@forEach
            if (source.sourceStatus != SourceStatus.CONTENT_REVIEWED) return@forEach
            val checkedAt = source.checkedAt?.let(::parseDate) ?: return@forEach
            if (checkedAt.isAfter(approvedAt) || checkedAt.isAfter(evaluationDate)) return@forEach
            val region = article.regionScopes.firstOrNull { it.id == evidence.regionScopeId } ?: return@forEach
            val sourceRegion = source.regionScopes.firstOrNull { sameGeography(it, region) } ?: return@forEach
            if (sourceRegion.validityStatus != RegionValidityStatus.NO_END_DATE_STATED ||
                sourceRegion.validTo != null || sourceRegion.validFrom?.let(::parseDate) == null
            ) return@forEach
            result += pair
        }
        return result
    }

    private fun hasValidUnknownCountryEvidence(
        article: Article,
        region: RegionScope,
        approvedAt: LocalDate,
        evaluationDate: LocalDate,
        fingerprints: ArticleReviewFingerprints?,
        verificationNoteSha256: String?
    ): Boolean {
        if (region.countryCode != null) return false
        val review = article.editorialScopeReview ?: return false
        val expectedHash = verificationNoteSha256 ?: return false
        val reviewed = fingerprints ?: return false
        return review.unknownCountryEvidence.take(100).any { evidence ->
            val reviewedAt = parseDate(evidence.reviewedAt) ?: return@any false
            evidence.regionScopeId == region.id && evidence.reviewerId.isNotBlank() &&
                evidence.reviewerId.length <= 160 && evidence.articleRevision == article.revision &&
                evidence.regionScopeSha256.equals(reviewed.regionSha256[region.id], ignoreCase = true) &&
                evidence.claimsSha256.equals(reviewed.claimsSha256, ignoreCase = true) &&
                !reviewedAt.isAfter(approvedAt) && !reviewedAt.isAfter(evaluationDate) &&
                evidence.verificationNoteSha256.equals(expectedHash, ignoreCase = true)
        }
    }

    private fun hasValidCompetentSafetyReview(
        article: Article,
        approvedAt: LocalDate,
        evaluationDate: LocalDate,
        fingerprints: ArticleReviewFingerprints?,
        verificationNoteSha256: String?
    ): Boolean {
        val evidence = article.editorialScopeReview?.competentSafetyReview ?: return false
        val reviewed = fingerprints ?: return false
        if (evidence.reviewedBlockIds.size > KnowledgeV2Limits.MAX_ARTICLE_BLOCKS) return false
        val reviewedAt = parseDate(evidence.reviewedAt) ?: return false
        val expectedNoteHash = verificationNoteSha256 ?: return false
        val blockIds = article.contentBlocks.mapTo(mutableSetOf()) { it.id }
        return evidence.reviewerId.isNotBlank() && evidence.reviewerId.length <= 160 &&
            evidence.articleRevision == article.revision &&
            evidence.reviewedBlockIds.size == evidence.reviewedBlockIds.distinct().size &&
            evidence.reviewedBlockIds.toSet() == blockIds &&
            evidence.reviewedFingerprintSha256.equals(reviewed.safetySha256, ignoreCase = true) &&
            !reviewedAt.isAfter(approvedAt) && !reviewedAt.isAfter(evaluationDate) &&
            evidence.verificationNoteSha256.equals(expectedNoteHash, ignoreCase = true)
    }

    private fun canonicalField(out: StringBuilder, value: String?) {
        if (value == null) out.append("-1:") else out.append(value.length).append(':').append(value)
        out.append('|')
    }

    private fun canonicalBlocks(article: Article): String {
        val out = StringBuilder()
        canonicalField(out, article.id)
        canonicalField(out, article.revision.toString())
        canonicalField(out, article.type.name)
        canonicalField(out, article.title)
        canonicalField(out, article.summary)
        canonicalField(out, article.contentBlocks.size.toString())
        article.contentBlocks.forEach { block ->
            canonicalField(out, block.id)
            canonicalField(out, block.type.name)
            when (block) {
                is HeadingBlock -> { canonicalField(out, block.level.toString()); canonicalField(out, block.text) }
                is ParagraphBlock -> canonicalField(out, block.text)
                is ListBlock -> {
                    canonicalField(out, block.ordered.toString()); canonicalField(out, block.items.size.toString())
                    block.items.forEach { canonicalField(out, it) }
                }
                is RecommendationBlock -> { canonicalField(out, block.text); canonicalField(out, block.appliesWhen) }
                is WarningBlock -> { canonicalField(out, block.severity.name); canonicalField(out, block.text) }
                is StepsBlock -> {
                    canonicalField(out, block.steps.size.toString()); block.steps.forEach { canonicalField(out, it.text) }
                }
                is TableBlock -> {
                    canonicalField(out, block.columns.size.toString()); block.columns.forEach { canonicalField(out, it) }
                    canonicalField(out, block.rows.size.toString())
                    block.rows.forEach { row -> canonicalField(out, row.size.toString()); row.forEach { canonicalField(out, it) } }
                }
            }
        }
        return out.toString()
    }

    private fun canonicalRegion(region: RegionScope): String = buildString {
        listOf(region.id, region.countryCode, region.adminRegionId, region.territoryId, region.label,
            region.applicabilityNote, region.validityStatus.name, region.validFrom, region.validTo)
            .forEach { canonicalField(this, it) }
    }

    private fun canonicalSeason(season: SeasonScope): String = buildString {
        listOf(season.id, season.seasonId.name, season.regionScopeId, season.startMonth?.toString(),
            season.endMonth?.toString(), season.note).forEach { canonicalField(this, it) }
    }

    private fun buildReviewFingerprints(article: Article, review: EditorialScopeReview): ArticleReviewFingerprints {
        val canonicalBlocksText = canonicalBlocks(article)
        val claims = sha256(canonicalBlocksText)
        val scopesCanonical = buildString {
            canonicalField(this, article.regionScopes.size.toString())
            article.regionScopes.forEach { canonicalField(this, canonicalRegion(it)) }
            canonicalField(this, article.seasonality.size.toString())
            article.seasonality.forEach { canonicalField(this, canonicalSeason(it)) }
        }
        val scopes = sha256(scopesCanonical)
        val safety = sha256(buildString {
            canonicalField(this, canonicalBlocksText)
            canonicalField(this, scopes)
        })
        val regionHashes = article.regionScopes.associate { it.id to sha256(canonicalRegion(it)) }
        val sourceLinkHashes = review.noEndDateEvidence.take(100).map { it.sourceId to it.regionScopeId }.distinct()
            .associateWith { (sourceId, regionId) -> sourceLinkFingerprint(article, sourceId, regionId) }
        return ArticleReviewFingerprints(claims, scopes, safety, regionHashes, sourceLinkHashes)
    }

    internal fun articleClaimsSha256(article: Article): String = sha256(canonicalBlocks(article))

    internal fun articleScopesSha256(article: Article): String = sha256(buildString {
        canonicalField(this, article.regionScopes.size.toString())
        article.regionScopes.forEach { canonicalField(this, canonicalRegion(it)) }
        canonicalField(this, article.seasonality.size.toString())
        article.seasonality.forEach { canonicalField(this, canonicalSeason(it)) }
    })

    internal fun regionScopeSha256(region: RegionScope): String = sha256(canonicalRegion(region))

    internal fun safetyReviewFingerprint(article: Article): String = sha256(buildString {
        canonicalField(this, canonicalBlocks(article))
        canonicalField(this, articleScopesSha256(article))
    })

    internal fun sourceLinkFingerprint(article: Article, sourceId: String, regionId: String): String = sha256(buildString {
        val applicable = article.sourceRefs.filter {
            it.sourceId == sourceId && it.relation == ArticleSourceRelation.SUPPORTS && regionId in it.supportsRegionScopeIds
        }
        canonicalField(this, applicable.size.toString())
        applicable.forEach { link ->
            canonicalField(this, link.sourceId); canonicalField(this, link.relation.name)
            canonicalField(this, link.supportsBlockIds.size.toString()); link.supportsBlockIds.forEach { canonicalField(this, it) }
            canonicalField(this, link.supportsRegionScopeIds.size.toString()); link.supportsRegionScopeIds.forEach { canonicalField(this, it) }
            canonicalField(this, link.supportsSeasonScopeIds.size.toString()); link.supportsSeasonScopeIds.forEach { canonicalField(this, it) }
            canonicalField(this, link.limitations)
        }
    })

    private fun sameGeography(a: RegionScope, b: RegionScope): Boolean =
        a.countryCode == b.countryCode && a.adminRegionId == b.adminRegionId && a.territoryId == b.territoryId

    /** Source must match the region and cover the Article's declared validity interval. */
    private fun sourceCoversRegion(
        source: Source?,
        articleScope: RegionScope,
        approvedAt: LocalDate,
        evaluationDate: LocalDate,
        noEndEvidence: Boolean
    ): Boolean {
        if (source == null || source.sourceStatus != SourceStatus.CONTENT_REVIEWED) return false
        val checkedAt = source.checkedAt?.let(::parseDate) ?: return false
        if (checkedAt.isAfter(approvedAt) || checkedAt.isAfter(evaluationDate)) return false
        val articleFrom = articleScope.validFrom?.let(::parseDate) ?: approvedAt
        val articleTo = articleScope.validTo?.let(::parseDate) ?: evaluationDate
        if (articleTo.isBefore(articleFrom)) return false
        for (sourceScope in source.regionScopes) {
            if (!sameGeography(sourceScope, articleScope)) continue
            val sourceFrom = sourceScope.validFrom?.let(::parseDate) ?: continue
            if (sourceFrom.isAfter(articleFrom)) continue
            val covers = when (sourceScope.validityStatus) {
                RegionValidityStatus.UNKNOWN -> false
                RegionValidityStatus.DATED -> {
                    val sourceTo = sourceScope.validTo?.let(::parseDate) ?: continue
                    !sourceTo.isBefore(articleTo)
                }
                RegionValidityStatus.NO_END_DATE_STATED -> noEndEvidence && sourceScope.validTo == null
            }
            if (covers) return true
        }
        return false
    }

    private fun sourceCoversRegulatoryScope(
        source: Source,
        articleScope: RegionScope,
        approvedAt: LocalDate,
        evaluationDate: LocalDate,
        noEndEvidence: Boolean
    ): Boolean = sourceCoversRegion(source, articleScope, approvedAt, evaluationDate, noEndEvidence)

    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(StandardCharsets.UTF_8))
        .joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }

    private fun validateMonths(article: Article, season: SeasonScope, index: Int, issues: MutableList<ValidationIssue>) {
        val path = "articles[${article.id}].seasonality[$index]"
        val start = season.startMonth
        val end = season.endMonth
        fun articleIssue(code: String, message: String) {
            issues += ValidationIssue(code, message, path, ValidationSeverity.ARTICLE_ERROR, article.id)
        }
        if ((start == null) != (end == null)) articleIssue("season.month_pair", "startMonth и endMonth должны быть оба null или оба заданы.")
        if (start != null && start !in 1..12) articleIssue("season.start_month", "startMonth должен быть 1..12.")
        if (end != null && end !in 1..12) articleIssue("season.end_month", "endMonth должен быть 1..12.")
        if (start != null && end != null && start in 1..12 && end in 1..12) {
            val validWinterWrap = season.seasonId == SeasonId.WINTER && start == 12 && end in 1..2
            if (start > end && !validWinterWrap) articleIssue("season.month_order", "Обратный порядок месяцев допустим только для winter: 12 → 1..2.")
        }
    }

    private fun validateBlock(
        block: ContentBlock,
        path: String,
        articleId: String,
        issues: MutableList<ValidationIssue>
    ): List<String> {
        fun error(code: String, message: String, suffix: String = "") {
            issues += ValidationIssue(code, message, "$path$suffix", ValidationSeverity.ARTICLE_ERROR, articleId)
        }
        fun text(value: String, field: String, max: Int = KnowledgeV2Limits.MAX_BLOCK_TEXT, allowEmpty: Boolean = false) {
            validateText(value, "block.$field", "$path.$field", issues, !allowEmpty, max, ValidationSeverity.ARTICLE_ERROR, articleId, allowBlank = allowEmpty)
        }
        return when (block) {
            is HeadingBlock -> {
                if (block.level !in 1..3) error("block.heading_level", "heading.level должен быть 1..3.", ".level")
                text(block.text, "text")
                listOf(block.text)
            }
            is ParagraphBlock -> { text(block.text, "text"); listOf(block.text) }
            is ListBlock -> {
                if (block.items.isEmpty() || block.items.size > 100) error("block.list_items", "list.items должен содержать 1..100 элементов.", ".items")
                block.items.forEachIndexed { index, item -> text(item, "items[$index]") }
                block.items
            }
            is RecommendationBlock -> {
                text(block.text, "text")
                if (block.appliesWhen != null) text(block.appliesWhen, "appliesWhen", allowEmpty = false)
                listOfNotNull(block.text, block.appliesWhen)
            }
            is WarningBlock -> { text(block.text, "text"); listOf(block.text) }
            is StepsBlock -> {
                if (block.steps.isEmpty() || block.steps.size > 100) error("block.steps_count", "steps.steps должен содержать 1..100 элементов.", ".steps")
                block.steps.forEachIndexed { index, step -> text(step.text, "steps[$index].text") }
                block.steps.map { it.text }
            }
            is TableBlock -> {
                if (block.columns.isEmpty() || block.columns.size > 20) error("block.table_columns", "table.columns должен содержать 1..20 строк.", ".columns")
                if (block.rows.size > 500) error("block.table_rows", "table.rows не может превышать 500 строк.", ".rows")
                block.columns.forEachIndexed { index, column -> text(column, "columns[$index]", KnowledgeV2Limits.MAX_TABLE_CELL) }
                block.rows.forEachIndexed { rowIndex, row ->
                    if (row.size != block.columns.size) error("block.table_width", "Число ячеек строки должно совпадать с числом колонок.", ".rows[$rowIndex]")
                    row.forEachIndexed { columnIndex, cell -> text(cell, "rows[$rowIndex][$columnIndex]", KnowledgeV2Limits.MAX_TABLE_CELL, allowEmpty = true) }
                }
                block.columns + block.rows.flatten()
            }
        }
    }

    private fun validateText(
        value: String?,
        field: String,
        path: String,
        issues: MutableList<ValidationIssue>,
        required: Boolean,
        max: Int,
        severity: ValidationSeverity = ValidationSeverity.RECORD_ERROR,
        articleId: String? = null,
        allowBlank: Boolean = false
    ) {
        if (value == null) {
            if (required) issues += ValidationIssue("field.required", "$field обязателен.", path, severity, articleId)
            return
        }
        if (value.isBlank() && !allowBlank) issues += ValidationIssue("field.blank", "$field не может быть пустым.", path, severity, articleId)
        if (codePoints(value) > max) issues += ValidationIssue("field.too_long", "$field превышает лимит $max code points.", path, severity, articleId)
        if (containsHtmlMarkup(value)) issues += ValidationIssue("field.markup", "$field должен быть plain text без HTML/script markup.", path, severity, articleId)
    }

    private fun validateNonBlankField(
        value: String,
        path: String,
        max: Int,
        severity: ValidationSeverity,
        articleId: String?,
        issues: MutableList<ValidationIssue>
    ) {
        if (value.isBlank() || codePoints(value) > max) {
            issues += ValidationIssue("field.invalid", "ID должен быть непустой строкой в допустимом диапазоне.", path, severity, articleId)
        }
    }

    private fun checkRootLimit(size: Int, max: Int, path: String, issues: MutableList<ValidationIssue>) {
        if (size > max) issues += ValidationIssue("catalog.array_limit", "$path превышает лимит $max.", path, ValidationSeverity.FATAL_CATALOG)
    }

    private fun checkGlobalDuplicates(values: List<String>, path: String, code: String, issues: MutableList<ValidationIssue>) {
        val seen = mutableSetOf<String>()
        values.forEachIndexed { index, value ->
            if (!seen.add(value)) issues += ValidationIssue(code, "Повтор ID в глобальном registry.", "$path[$index].id", ValidationSeverity.FATAL_CATALOG)
        }
    }

    private fun validKebabSlug(value: String): Boolean =
        value.isNotEmpty() && value.split('-').all { it.length in 1..KnowledgeV2Limits.MAX_SLUG } &&
            Regex("^[a-z0-9]+(?:-[a-z0-9]+)*$").matches(value)

    private fun isHttpsUrl(value: String): Boolean {
        if (value.length > KnowledgeV2Limits.MAX_URL || value.any { it.isWhitespace() }) return false
        return try {
            val uri = URI(value)
            uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank() && uri.rawUserInfo == null
        } catch (_: Exception) {
            false
        }
    }

    private fun isSafeAssetPath(value: String): Boolean {
        if (value.isBlank() || codePoints(value) > 2_000 || value.startsWith('/') || value.startsWith('\\') ||
            value.contains('\\') || value.contains("://") || value.contains(':') || value.contains('?') ||
            value.contains('#') || value.contains('%') || value.any { it.code < 0x20 || it.code == 0x7f }
        ) return false
        val segments = value.split('/')
        if (segments.any { it.isBlank() || it == "." || it == ".." }) return false
        // Asset names are logical relative paths, never filesystem paths; reject absolute and drive forms.
        if (segments.firstOrNull()?.matches(Regex("^[A-Za-z]:.*$")) == true) return false
        return true
    }

    private fun parseDate(value: String): LocalDate? {
        if (!datePattern.matches(value)) return null
        return try {
            LocalDate.parse(value, DateTimeFormatter.ISO_LOCAL_DATE.withResolverStyle(ResolverStyle.STRICT))
        } catch (_: Exception) {
            null
        }
    }

    private fun codePoints(value: String): Int = value.codePointCount(0, value.length)

    private fun containsHtmlMarkup(value: String): Boolean = Regex("<\\s*/?\\s*[A-Za-z!][^>]*>").containsMatchIn(value)
}
