package ru.dikora.app.data.knowledge.v2

/** KNOWLEDGE 2.0 is deliberately isolated from the V1 catalogue and repository. */
data class KnowledgeV2Catalog(
    val schemaVersion: Int,
    val revision: Int,
    val taxonomy: List<Taxonomy>,
    val tags: List<Tag>,
    val entities: List<Entity>,
    val synonyms: List<Synonym>,
    val sources: List<Source>,
    val articles: List<Article>
)

data class Taxonomy(
    val id: String,
    val label: String,
    val subcategories: List<Subcategory>,
    val allowedArticleTypes: List<ArticleType>
)

data class Subcategory(val id: String, val label: String)
data class Tag(val id: String, val label: String)

enum class ArticleType {
    SPECIES_PROFILE,
    IDENTIFICATION_GUIDE,
    PRACTICAL_GUIDE,
    GEAR_GUIDE,
    CHECKLIST,
    SAFETY_GUIDE,
    REGULATORY_GUIDE,
    SEASONAL_OVERVIEW,
    COMPARISON
}

enum class ContentBlockType { HEADING, PARAGRAPH, LIST, RECOMMENDATION, WARNING, STEPS, TABLE }
enum class WarningSeverity { INFO, CAUTION, HIGH_RISK }

sealed interface ContentBlock {
    val id: String
    val type: ContentBlockType
}

data class HeadingBlock(
    override val id: String,
    val level: Int,
    val text: String
) : ContentBlock {
    override val type: ContentBlockType get() = ContentBlockType.HEADING
}

data class ParagraphBlock(
    override val id: String,
    val text: String
) : ContentBlock {
    override val type: ContentBlockType get() = ContentBlockType.PARAGRAPH
}

data class ListBlock(
    override val id: String,
    val ordered: Boolean,
    val items: List<String>
) : ContentBlock {
    override val type: ContentBlockType get() = ContentBlockType.LIST
}

data class RecommendationBlock(
    override val id: String,
    val text: String,
    val appliesWhen: String?
) : ContentBlock {
    override val type: ContentBlockType get() = ContentBlockType.RECOMMENDATION
}

data class WarningBlock(
    override val id: String,
    val severity: WarningSeverity,
    val text: String
) : ContentBlock {
    override val type: ContentBlockType get() = ContentBlockType.WARNING
}

data class Step(val text: String)

data class StepsBlock(
    override val id: String,
    val steps: List<Step>
) : ContentBlock {
    override val type: ContentBlockType get() = ContentBlockType.STEPS
}

data class TableBlock(
    override val id: String,
    val columns: List<String>,
    val rows: List<List<String>>
) : ContentBlock {
    override val type: ContentBlockType get() = ContentBlockType.TABLE
}

enum class ArticleVerificationStatus { UNVERIFIED, REFERENCE, VERIFIED, STALE, CONFLICTING }
enum class ArticleLifecycle { ACTIVE, ARCHIVED }
enum class EntityType { TAXON, SIGN, GEAR, PLACE_TYPE, CONCEPT }
enum class SynonymTargetType { ENTITY, TAG }
enum class SourceType { PRIMARY_OFFICIAL, SCIENTIFIC, SPECIALIST, EMERGENCY_OFFICIAL, SECONDARY, LOCAL_DATASET, OTHER }
enum class SourceStatus { UNVERIFIED, URL_CHECKED, CONTENT_REVIEWED, UNAVAILABLE, RETIRED }
enum class ArticleSourceRelation { LISTED_IN_V1, CANDIDATE, SUPPORTS, CONTRADICTS, CONTEXT_ONLY }
enum class ArticleLinkRelation { RELATED, TRACKS_OF, PROFILE_OF, PRACTICE_FOR, REGULATES }
enum class RegionValidityStatus { UNKNOWN, DATED, NO_END_DATE_STATED }
enum class SeasonId { SPRING, SUMMER, AUTUMN, WINTER }

data class Entity(
    val id: String,
    val entityType: EntityType,
    val canonicalName: String,
    val scientificName: String?
)

data class Synonym(
    val term: String,
    val language: String,
    val targetType: SynonymTargetType,
    val targetId: String
)

data class RegionScope(
    val id: String,
    val countryCode: String?,
    val adminRegionId: String?,
    val territoryId: String?,
    val label: String,
    val applicabilityNote: String,
    val validityStatus: RegionValidityStatus,
    val validFrom: String?,
    val validTo: String?
)

data class SeasonScope(
    val id: String,
    val seasonId: SeasonId,
    val regionScopeId: String?,
    val startMonth: Int?,
    val endMonth: Int?,
    val note: String
)

data class ArticleLink(val articleId: String, val relationType: ArticleLinkRelation)

data class ArticleSourceLink(
    val sourceId: String,
    val relation: ArticleSourceRelation,
    val supportsBlockIds: List<String>,
    val supportsRegionScopeIds: List<String>,
    val supportsSeasonScopeIds: List<String>,
    val limitations: String
)

data class Source(
    val id: String,
    val title: String,
    val url: String?,
    val sourceType: SourceType,
    val organizationOrAuthor: String?,
    val regionScopes: List<RegionScope>,
    val accessedAt: String?,
    val checkedAt: String?,
    val sourceStatus: SourceStatus,
    val limitations: String
)

data class OfflineAvailability(val textBundled: Boolean, val requiredAssetIds: List<String>)

data class MediaAsset(
    val id: String,
    val assetPath: String,
    val caption: String?,
    val altText: String,
    val mimeType: String,
    val width: Int,
    val height: Int,
    val byteSize: Long,
    val credit: String,
    val license: String,
    val sha256: String
)

data class EditorialConfirmation(
    val reviewerId: String,
    val confirmedAt: String,
    /** SHA-256 of the exact verificationNote this decision reviewed. */
    val verificationNoteSha256: String,
    /** Exact Article revision; zero/empty legacy values are invalid. */
    val articleRevision: Int = 0,
    /** SHA-256 of ordered RegionScope and SeasonScope definitions. */
    val scopeSha256: String = "",
    /** SHA-256 of the ordered full ContentBlock claims reviewed. */
    val claimsSha256: String = ""
)

data class NoEndDateEditorialEvidence(
    val regionScopeId: String,
    val sourceId: String,
    val reviewerId: String,
    val confirmedAt: String,
    val verificationNoteSha256: String,
    val articleRevision: Int = 0,
    /** Fingerprint of this exact region scope and its source-link claim. */
    val scopeSha256: String = "",
    val claimsSha256: String = "",
    /** Fingerprint of the SUPPORTS link(s) establishing this source/region association. */
    val sourceLinkSha256: String = ""
)

data class CompetentSafetyReviewEvidence(
    val reviewerId: String,
    val reviewedAt: String,
    /** Exact Article revision reviewed. */
    val articleRevision: Int,
    /** All content blocks included in the competent safety review. */
    val reviewedBlockIds: List<String>,
    val verificationNoteSha256: String,
    /** Canonical SHA-256 over Article ID/revision, ordered full blocks and applicability scopes. */
    val reviewedFingerprintSha256: String = ""
)

data class UnknownCountryEditorialEvidence(
    val regionScopeId: String,
    val reviewerId: String,
    val reviewedAt: String,
    val articleRevision: Int,
    val verificationNoteSha256: String,
    /** Fingerprint of exact RegionScope definition and ordered Article claims. */
    val regionScopeSha256: String = "",
    val claimsSha256: String = ""
)

data class EditorialScopeReview(
    val noRegionalClaims: EditorialConfirmation? = null,
    val noSeasonalClaims: EditorialConfirmation? = null,
    val noEndDateEvidence: List<NoEndDateEditorialEvidence> = emptyList(),
    val competentSafetyReview: CompetentSafetyReviewEvidence? = null,
    val unknownCountryEvidence: List<UnknownCountryEditorialEvidence> = emptyList()
)

data class Article(
    val id: String,
    val type: ArticleType,
    val title: String,
    val summary: String,
    val contentBlocks: List<ContentBlock>,
    val primaryCategoryId: String,
    val subcategoryId: String?,
    val tagIds: List<String>,
    val canonicalEntityId: String?,
    val regionScopes: List<RegionScope>,
    val seasonality: List<SeasonScope>,
    val relatedArticles: List<ArticleLink>,
    val sourceRefs: List<ArticleSourceLink>,
    val verificationStatus: ArticleVerificationStatus,
    val verifiedAt: String?,
    val verificationNote: String?,
    val revision: Int,
    val offlineAvailability: OfflineAvailability,
    val media: List<MediaAsset>,
    val lifecycle: ArticleLifecycle,
    /** Optional v2 editorial evidence; absence never counts as confirmation. */
    val editorialScopeReview: EditorialScopeReview? = null
)

enum class ValidationSeverity { FATAL_CATALOG, ARTICLE_ERROR, RECORD_ERROR, MEDIA_ERROR, WARNING }
enum class EffectiveVerificationStatus { VERIFIED_CURRENT, VERIFIED_FUTURE, EXPIRED, UNVERIFIED, REFERENCE, STALE, CONFLICTING }
enum class OfflineCompleteness { COMPLETE, INCOMPLETE, UNKNOWN }

data class ValidationIssue(
    val code: String,
    val message: String,
    val path: String,
    val severity: ValidationSeverity,
    val articleId: String? = null,
    val recordId: String? = null
)

data class SynonymIndexTarget(val targetType: SynonymTargetType, val targetId: String)

data class KnowledgeV2ValidationReport(
    val issues: List<ValidationIssue>,
    val effectiveVerificationStatuses: Map<String, EffectiveVerificationStatus>,
    /** Only unambiguous, valid synonym keys are exposed to a future local search index. */
    val synonymIndex: Map<Pair<String, String>, SynonymIndexTarget> = emptyMap(),
    /** Positions in decodedCatalog.synonyms that passed validation and are not duplicates/collisions. */
    val usableSynonymIndices: Set<Int> = emptySet(),
    val usableArticleIds: Set<String> = emptySet(),
    val usableSourceIds: Set<String> = emptySet(),
    val usableEntityIds: Set<String> = emptySet(),
    val usableTagIds: Set<String> = emptySet(),
    val offlineCompleteness: Map<String, OfflineCompleteness> = emptyMap(),
    val invalidMediaAssetIds: Set<String> = emptySet()
) {
    val hasFatalCatalogError: Boolean get() = issues.any { it.severity == ValidationSeverity.FATAL_CATALOG }
    val isCatalogUsable: Boolean get() = !hasFatalCatalogError
    val unusableArticleIds: Set<String>
        get() = issues.asSequence()
            .filter { it.severity == ValidationSeverity.ARTICLE_ERROR }
            .mapNotNull { it.articleId }
            .toSet()

    /** Unknown IDs, undecoded records, and records with any ARTICLE_ERROR are unavailable. */
    fun isArticleUsable(articleId: String): Boolean = isCatalogUsable && articleId in usableArticleIds
    fun isSourceUsable(sourceId: String): Boolean = isCatalogUsable && sourceId in usableSourceIds
    fun isEntityUsable(entityId: String): Boolean = isCatalogUsable && entityId in usableEntityIds
    fun isTagUsable(tagId: String): Boolean = isCatalogUsable && tagId in usableTagIds
    fun effectiveVerificationStatus(articleId: String): EffectiveVerificationStatus =
        if (!isArticleUsable(articleId)) EffectiveVerificationStatus.UNVERIFIED
        else effectiveVerificationStatuses[articleId] ?: EffectiveVerificationStatus.UNVERIFIED
}

sealed interface KnowledgeV2ParseResult {
    data class Success(
        /** Decoded known-schema records only; not the original JSON and not a lossless edit source. */
        val decodedCatalog: KnowledgeV2Catalog,
        val report: KnowledgeV2ValidationReport
    ) : KnowledgeV2ParseResult {
        /** Filtered and sanitized consumer view. Original IDs remain only in decodedCatalog + report. */
        val safeCatalog: KnowledgeV2Catalog
            get() = decodedCatalog.copy(
                taxonomy = if (report.isCatalogUsable) decodedCatalog.taxonomy else emptyList(),
                tags = usableTags,
                entities = usableEntities,
                synonyms = usableSynonyms,
                sources = usableSources,
                articles = usableArticles
            )
        /** Compatibility alias; new consumers should name the safe view explicitly. */
        val catalog: KnowledgeV2Catalog get() = safeCatalog
        val usableArticles: List<Article>
            get() = if (!report.isCatalogUsable) emptyList() else decodedCatalog.articles.asSequence()
                .filter { report.isArticleUsable(it.id) }
                .map { article ->
                    article.copy(
                        tagIds = article.tagIds.filter(report::isTagUsable),
                        canonicalEntityId = article.canonicalEntityId?.takeIf(report::isEntityUsable),
                        sourceRefs = article.sourceRefs.filter { report.isSourceUsable(it.sourceId) },
                        relatedArticles = article.relatedArticles.filter { report.isArticleUsable(it.articleId) },
                        media = article.media.filterNot { it.id in report.invalidMediaAssetIds }
                    )
                }.toList()
        val usableSources: List<Source> get() = decodedCatalog.sources.filter { report.isSourceUsable(it.id) }
        val usableEntities: List<Entity> get() = decodedCatalog.entities.filter { report.isEntityUsable(it.id) }
        val usableTags: List<Tag> get() = decodedCatalog.tags.filter { report.isTagUsable(it.id) }
        val usableSynonyms: List<Synonym>
            get() = if (!report.isCatalogUsable) emptyList() else decodedCatalog.synonyms.filterIndexed { index, _ -> index in report.usableSynonymIndices }
        val usableMediaAssets: List<MediaAsset> get() = usableArticles.flatMap { it.media }
        fun usableRelatedArticles(articleId: String): List<ArticleLink> =
            if (!report.isArticleUsable(articleId)) emptyList()
            else decodedCatalog.articles.firstOrNull { it.id == articleId }?.relatedArticles
                ?.filter { report.isArticleUsable(it.articleId) }.orEmpty()
        fun findUsableArticleById(articleId: String): Article? =
            usableArticles.firstOrNull { it.id == articleId }
        fun effectiveVerificationStatus(articleId: String): EffectiveVerificationStatus =
            report.effectiveVerificationStatus(articleId)
    }

    data class Failure(val report: KnowledgeV2ValidationReport) : KnowledgeV2ParseResult
}
