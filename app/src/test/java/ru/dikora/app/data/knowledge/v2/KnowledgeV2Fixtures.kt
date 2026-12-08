package ru.dikora.app.data.knowledge.v2

import java.time.LocalDate
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

internal fun baseV2Catalog(article: Article = baseV2Article()): KnowledgeV2Catalog = KnowledgeV2Catalog(
    schemaVersion = 2,
    revision = 1,
    taxonomy = listOf(
        Taxonomy(
            id = "direction:methods",
            label = "Methods",
            subcategories = listOf(Subcategory("subcategory:methods.checklists", "Checklists")),
            allowedArticleTypes = listOf(ArticleType.PRACTICAL_GUIDE, ArticleType.IDENTIFICATION_GUIDE, ArticleType.CHECKLIST)
        )
    ),
    tags = listOf(Tag("tag:example", "Example")),
    entities = listOf(Entity("concept:example", EntityType.CONCEPT, "Example concept", null)),
    synonyms = emptyList(),
    sources = listOf(baseV2Source()),
    articles = listOf(article)
)

internal fun baseV2Article(): Article = Article(
    id = "guide-example",
    type = ArticleType.PRACTICAL_GUIDE,
    title = "Example guide",
    summary = "A short example summary.",
    contentBlocks = listOf(ParagraphBlock("b-main", "Example content.")),
    primaryCategoryId = "direction:methods",
    subcategoryId = "subcategory:methods.checklists",
    tagIds = listOf("tag:example"),
    canonicalEntityId = "concept:example",
    regionScopes = emptyList(),
    seasonality = emptyList(),
    relatedArticles = emptyList(),
    sourceRefs = emptyList(),
    verificationStatus = ArticleVerificationStatus.UNVERIFIED,
    verifiedAt = null,
    verificationNote = null,
    revision = 1,
    offlineAvailability = OfflineAvailability(textBundled = true, requiredAssetIds = emptyList()),
    media = emptyList(),
    lifecycle = ArticleLifecycle.ACTIVE
)

internal fun baseV2Source(
    sourceStatus: SourceStatus = SourceStatus.UNVERIFIED,
    checkedAt: String? = null,
    regionScopes: List<RegionScope> = emptyList(),
    sourceType: SourceType = SourceType.SCIENTIFIC
): Source = Source(
    id = "source:example",
    title = "Example source",
    url = null,
    sourceType = sourceType,
    organizationOrAuthor = null,
    regionScopes = regionScopes,
    accessedAt = null,
    checkedAt = checkedAt,
    sourceStatus = sourceStatus,
    limitations = "Not externally checked in this test fixture."
)

internal fun validVerifiedCatalog(): KnowledgeV2Catalog {
    val scope = RegionScope(
        id = "region:fi",
        countryCode = "FI",
        adminRegionId = null,
        territoryId = null,
        label = "Finland",
        applicabilityNote = "Test scope, not a real-world evidence claim.",
        validityStatus = RegionValidityStatus.DATED,
        validFrom = "2020-01-01",
        validTo = "2035-12-31"
    )
    val source = baseV2Source(
        sourceStatus = SourceStatus.CONTENT_REVIEWED,
        checkedAt = "2026-01-01",
        regionScopes = listOf(scope)
    )
    val unsignedArticle = baseV2Article().copy(
        regionScopes = listOf(scope),
        sourceRefs = listOf(
            ArticleSourceLink(
                sourceId = source.id,
                relation = ArticleSourceRelation.SUPPORTS,
                supportsBlockIds = listOf("b-main"),
                supportsRegionScopeIds = listOf(scope.id),
                supportsSeasonScopeIds = emptyList(),
                limitations = "Test fixture only."
            )
        ),
        verificationStatus = ArticleVerificationStatus.VERIFIED,
        verifiedAt = "2026-01-01",
        verificationNote = "Test fixture uses an injected review decision; not factual verification."
    )
    val article = unsignedArticle.copy(
        editorialScopeReview = EditorialScopeReview(
            noSeasonalClaims = editorialConfirmation(unsignedArticle)
        )
    )
    return baseV2Catalog(article).copy(sources = listOf(source))
}

internal fun fixedValidationContext() = KnowledgeV2ValidationContext(
    evaluationDate = LocalDate.parse("2026-12-05")
)

internal fun minimalV2Json(
    articleType: String = "PRACTICAL_GUIDE",
    verificationStatus: String = "UNVERIFIED",
    blockJson: String = "{\"id\":\"b-main\",\"type\":\"paragraph\",\"text\":\"Example content.\"}",
    articleFields: String = ""
): String {
    val (directionId, subcatSlug, allowedTypes) = when (articleType) {
        "SPECIES_PROFILE" -> Triple("direction:fauna", "mammals", listOf("SPECIES_PROFILE", "IDENTIFICATION_GUIDE", "COMPARISON"))
        "GEAR_GUIDE" -> Triple("direction:gear", "clothing", listOf("GEAR_GUIDE", "CHECKLIST", "COMPARISON"))
        "SAFETY_GUIDE" -> Triple("direction:safety", "prevention", listOf("SAFETY_GUIDE", "CHECKLIST"))
        "REGULATORY_GUIDE" -> Triple("direction:regulations", "fishing", listOf("REGULATORY_GUIDE", "CHECKLIST"))
        "SEASONAL_OVERVIEW" -> Triple("direction:seasonal", "phenology", listOf("SEASONAL_OVERVIEW", "CHECKLIST"))
        "COMPARISON" -> Triple("direction:flora", "identification", listOf("SPECIES_PROFILE", "IDENTIFICATION_GUIDE", "COMPARISON"))
        else -> Triple("direction:methods", "checklists", listOf("PRACTICAL_GUIDE", "IDENTIFICATION_GUIDE", "CHECKLIST"))
    }
    val subcatId = "subcategory:${directionId.removePrefix("direction:")}.$subcatSlug"
    val allowedTypesJson = allowedTypes.joinToString(",") { "\"$it\"" }
    return """
    {
      "schemaVersion": 2,
      "revision": 1,
      "taxonomy": [{
        "id": "$directionId",
        "label": "Methods",
        "subcategories": [{"id":"$subcatId","label":"Checklists"}],
        "allowedArticleTypes": [$allowedTypesJson]
      }],
      "tags": [{"id":"tag:example","label":"Example"}],
      "entities": [{"id":"concept:example","entityType":"CONCEPT","canonicalName":"Example concept","scientificName":null}],
      "synonyms": [],
      "sources": [{"id":"source:example","title":"Example source","url":null,"sourceType":"SCIENTIFIC","organizationOrAuthor":null,"regionScopes":[],"accessedAt":null,"checkedAt":null,"sourceStatus":"UNVERIFIED","limitations":"Not checked."}],
      "articles": [{
        "id":"guide-example",
        "type":"$articleType",
        "title":"Example guide",
        "summary":"A short example summary.",
        "contentBlocks":[$blockJson],
        "primaryCategoryId":"$directionId",
        "subcategoryId":"$subcatId",
        "tagIds":["tag:example"],
        "canonicalEntityId":"concept:example",
        "regionScopes":[],
        "seasonality":[],
        "relatedArticles":[],
        "sourceRefs":[],
        "verificationStatus":"$verificationStatus",
        "verifiedAt":${if (verificationStatus == "VERIFIED" || verificationStatus == "STALE") "\"2026-01-01\"" else "null"},
        "verificationNote":${if (verificationStatus in setOf("VERIFIED", "STALE", "CONFLICTING")) "\"Explicit fixture note.\"" else "null"},
        "revision":1,
        "offlineAvailability":{"textBundled":true,"requiredAssetIds":[]},
        "media":[],
        "lifecycle":"ACTIVE"
        $articleFields
      }]
    }
""".trimIndent()
}

internal fun editorialConfirmation(
    article: Article,
    note: String = article.verificationNote ?: "",
    reviewer: String = "fixture-reviewer"
) = EditorialConfirmation(
    reviewerId = reviewer,
    confirmedAt = "2026-01-01",
    verificationNoteSha256 = fixedSha256(note),
    articleRevision = article.revision,
    scopeSha256 = KnowledgeV2Validator.articleScopesSha256(article),
    claimsSha256 = KnowledgeV2Validator.articleClaimsSha256(article)
)

internal fun withCurrentNoSeasonEvidence(article: Article): Article = article.copy(
    editorialScopeReview = (article.editorialScopeReview ?: EditorialScopeReview()).copy(
        noSeasonalClaims = if (article.seasonality.isEmpty()) editorialConfirmation(article) else null
    )
)

internal fun noEndEditorialEvidence(article: Article, regionScope: RegionScope, sourceId: String, reviewer: String = "fixture-reviewer") =
    NoEndDateEditorialEvidence(
        regionScopeId = regionScope.id,
        sourceId = sourceId,
        reviewerId = reviewer,
        confirmedAt = article.verifiedAt ?: "2026-01-01",
        verificationNoteSha256 = fixedSha256(article.verificationNote ?: ""),
        articleRevision = article.revision,
        scopeSha256 = KnowledgeV2Validator.regionScopeSha256(regionScope),
        claimsSha256 = KnowledgeV2Validator.articleClaimsSha256(article),
        sourceLinkSha256 = KnowledgeV2Validator.sourceLinkFingerprint(article, sourceId, regionScope.id)
    )

internal fun fixedSha256(value: String): String = MessageDigest.getInstance("SHA-256")
    .digest(value.toByteArray(StandardCharsets.UTF_8))
    .joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }

internal fun competentSafetyEvidence(article: Article) = CompetentSafetyReviewEvidence(
    reviewerId = "fixture-safety-reviewer",
    reviewedAt = article.verifiedAt ?: "2026-01-01",
    articleRevision = article.revision,
    reviewedBlockIds = article.contentBlocks.map { it.id },
    verificationNoteSha256 = fixedSha256(article.verificationNote ?: ""),
    reviewedFingerprintSha256 = KnowledgeV2Validator.safetyReviewFingerprint(article)
)
