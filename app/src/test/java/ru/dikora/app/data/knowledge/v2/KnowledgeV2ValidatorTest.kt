package ru.dikora.app.data.knowledge.v2

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KnowledgeV2ValidatorTest {
    @Test
    fun contractCompliantVerifiedArticlePassesStructuralEvidenceChecks() {
        val report = KnowledgeV2Validator.validate(validVerifiedCatalog(), fixedValidationContext())

        assertTrue(report.issues.none { it.severity == ValidationSeverity.FATAL_CATALOG || it.severity == ValidationSeverity.ARTICLE_ERROR })
        assertEquals(EffectiveVerificationStatus.VERIFIED_CURRENT, report.effectiveVerificationStatuses["guide-example"])
    }

    @Test
    fun verifiedCoverageIncludesHeadingsWarningsRecommendationsListsStepsAndTables() {
        val base = validVerifiedCatalog()
        val blocks = listOf<ContentBlock>(
            HeadingBlock("b-heading", 2, "Heading"),
            ParagraphBlock("b-paragraph", "Paragraph"),
            ListBlock("b-list", false, listOf("Item")),
            RecommendationBlock("b-recommendation", "Recommendation", null),
            WarningBlock("b-warning", WarningSeverity.CAUTION, "Warning"),
            StepsBlock("b-steps", listOf(Step("Step"))),
            TableBlock("b-table", listOf("Column"), listOf(listOf("Cell")))
        )
        val ids = blocks.map { it.id }
        val articleBase = base.articles.single().copy(
            contentBlocks = blocks,
            sourceRefs = base.articles.single().sourceRefs.map { it.copy(supportsBlockIds = ids) }
        )
        val article = withCurrentNoSeasonEvidence(articleBase)
        val report = KnowledgeV2Validator.validate(base.copy(articles = listOf(article)), fixedValidationContext())

        assertEquals(EffectiveVerificationStatus.VERIFIED_CURRENT, report.effectiveVerificationStatuses[article.id])
    }

    @Test
    fun humanOnlyConditionsForSafetyAndNoRegionClaimsRequireExplicitContext() {
        val base = validVerifiedCatalog()
        val safetyTaxonomy = Taxonomy(
            "direction:safety", "Safety", listOf(Subcategory("subcategory:safety.emergency-communication", "Emergency communication")),
            listOf(ArticleType.SAFETY_GUIDE)
        )
        val safetyArticle = withCurrentNoSeasonEvidence(base.articles.single().copy(
            primaryCategoryId = safetyTaxonomy.id,
            subcategoryId = safetyTaxonomy.subcategories.single().id,
            type = ArticleType.SAFETY_GUIDE
        ))
        val safetyCatalog = base.copy(taxonomy = base.taxonomy + safetyTaxonomy, articles = listOf(safetyArticle))
        val withoutReview = KnowledgeV2Validator.validate(safetyCatalog, fixedValidationContext())
        assertEquals(EffectiveVerificationStatus.UNVERIFIED, withoutReview.effectiveVerificationStatuses[safetyArticle.id])
        val callbackOnly = KnowledgeV2Validator.validate(
            safetyCatalog,
            fixedValidationContext().copy(confirmsCompetentSafetyReview = { true })
        )
        assertEquals(EffectiveVerificationStatus.UNVERIFIED, callbackOnly.effectiveVerificationStatuses[safetyArticle.id])

        val reviewedSafetyArticle = safetyArticle.copy(
            editorialScopeReview = safetyArticle.editorialScopeReview?.copy(
                competentSafetyReview = competentSafetyEvidence(safetyArticle)
            )
        )
        val persistedReview = KnowledgeV2Validator.validate(
            safetyCatalog.copy(articles = listOf(reviewedSafetyArticle)), fixedValidationContext()
        )
        assertEquals(EffectiveVerificationStatus.VERIFIED_CURRENT, persistedReview.effectiveVerificationStatuses[safetyArticle.id])

        val sourceWithoutRegion = base.sources.single().copy(regionScopes = emptyList())
        val articleWithoutRegionBase = base.articles.single().copy(
            regionScopes = emptyList(),
            sourceRefs = base.articles.single().sourceRefs.map { it.copy(supportsRegionScopeIds = emptyList()) }
        )
        val articleWithoutRegion = articleWithoutRegionBase.copy(
            editorialScopeReview = articleWithoutRegionBase.editorialScopeReview?.copy(
                noRegionalClaims = editorialConfirmation(articleWithoutRegionBase),
                noSeasonalClaims = editorialConfirmation(articleWithoutRegionBase)
            )
        )
        val noRegionCatalog = base.copy(sources = listOf(sourceWithoutRegion), articles = listOf(articleWithoutRegion))
        val noRegionReview = KnowledgeV2Validator.validate(noRegionCatalog, fixedValidationContext())
        assertEquals(EffectiveVerificationStatus.VERIFIED_CURRENT, noRegionReview.effectiveVerificationStatuses[articleWithoutRegion.id])
    }

    @Test
    fun invalidVerifiedArticleIsNeverAutomaticallyPromoted() {
        val article = baseV2Article().copy(
            verificationStatus = ArticleVerificationStatus.VERIFIED,
            verifiedAt = "2026-01-01",
            verificationNote = "A note, but no supporting evidence."
        )
        val report = KnowledgeV2Validator.validate(baseV2Catalog(article), fixedValidationContext())

        assertEquals(EffectiveVerificationStatus.UNVERIFIED, report.effectiveVerificationStatuses[article.id])
        assertTrue(report.issues.any { it.code == "verification.evidence_incomplete" })
    }

    @Test
    fun duplicateGlobalAndArticleLocalIdsHaveDifferentSeverity() {
        val duplicateTagCatalog = baseV2Catalog().copy(tags = listOf(Tag("tag:example", "One"), Tag("tag:example", "Two")))
        val fatal = KnowledgeV2Validator.validate(duplicateTagCatalog, fixedValidationContext())
        assertTrue(fatal.hasFatalCatalogError)

        val duplicateBlocks = baseV2Article().copy(contentBlocks = listOf(ParagraphBlock("b-main", "One"), ParagraphBlock("b-main", "Two")))
        val articleReport = KnowledgeV2Validator.validate(baseV2Catalog(duplicateBlocks), fixedValidationContext())
        assertFalse(articleReport.hasFatalCatalogError)
        assertFalse(articleReport.isArticleUsable(duplicateBlocks.id))
        assertTrue(articleReport.issues.any { it.code == "block.duplicate_id" })
    }

    @Test
    fun unknownTagEntitySourceAndRelatedArticleAreWarningsNotCatalogFailures() {
        val article = baseV2Article().copy(
            tagIds = listOf("tag:missing"),
            canonicalEntityId = "concept:missing",
            relatedArticles = listOf(ArticleLink("missing-article", ArticleLinkRelation.RELATED)),
            sourceRefs = listOf(ArticleSourceLink("source:missing", ArticleSourceRelation.LISTED_IN_V1, emptyList(), emptyList(), emptyList(), "Listed only."))
        )
        val report = KnowledgeV2Validator.validate(baseV2Catalog(article), fixedValidationContext())

        assertTrue(report.isCatalogUsable)
        assertTrue(report.isArticleUsable(article.id))
        assertTrue(report.issues.any { it.code == "article.unknown_tag" && it.severity == ValidationSeverity.WARNING })
        assertTrue(report.issues.any { it.code == "article.unknown_entity" && it.severity == ValidationSeverity.WARNING })
        assertTrue(report.issues.any { it.code == "article.unresolved_related_article" && it.severity == ValidationSeverity.WARNING })
        assertTrue(report.issues.any { it.code == "article.unknown_source" && it.severity == ValidationSeverity.WARNING })
    }

    @Test
    fun badSubcategoryIsAnArticleErrorAndIsNotSubstituted() {
        val article = baseV2Article().copy(subcategoryId = "subcategory:methods.not-a-real-one")
        val report = KnowledgeV2Validator.validate(baseV2Catalog(article), fixedValidationContext())

        assertTrue(report.isCatalogUsable)
        assertFalse(report.isArticleUsable(article.id))
        assertTrue(report.issues.any { it.code == "article.unknown_subcategory" })
    }

    @Test
    fun rejectsTaxonomyIdsAndArticleTypesOutsideTheApprovedContractRegistry() {
        val unknownDirection = baseV2Catalog().copy(
            taxonomy = listOf(Taxonomy("direction:custom", "Custom", emptyList(), listOf(ArticleType.CHECKLIST)))
        )
        assertTrue(KnowledgeV2Validator.validate(unknownDirection, fixedValidationContext()).hasFatalCatalogError)

        val unknownSubcategory = baseV2Catalog().copy(
            taxonomy = listOf(Taxonomy("direction:methods", "Methods", listOf(Subcategory("subcategory:methods:other", "Other")), listOf(ArticleType.CHECKLIST)))
        )
        assertTrue(KnowledgeV2Validator.validate(unknownSubcategory, fixedValidationContext()).hasFatalCatalogError)

        val disallowedType = baseV2Catalog().copy(
            taxonomy = listOf(Taxonomy("direction:methods", "Methods", listOf(Subcategory("subcategory:methods.checklists", "Checklists")), listOf(ArticleType.SAFETY_GUIDE)))
        )
        assertTrue(KnowledgeV2Validator.validate(disallowedType, fixedValidationContext()).hasFatalCatalogError)
    }

    @Test
    fun catalogRegistryCountLimitIsFatal() {
        val categories = (0..KnowledgeV2Limits.MAX_TAXONOMY).map { index ->
            Taxonomy("direction:group-$index", "Group $index", emptyList(), listOf(ArticleType.CHECKLIST))
        }
        val report = KnowledgeV2Validator.validate(baseV2Catalog().copy(taxonomy = categories), fixedValidationContext())
        assertTrue(report.hasFatalCatalogError)
        assertTrue(report.issues.any { it.code == "catalog.array_limit" && it.path == "taxonomy" })
    }

    @Test
    fun validatesRequiredTextAndTextAndCollectionLimits() {
        val blankArticle = baseV2Article().copy(title = "   ")
        assertFalse(KnowledgeV2Validator.validate(baseV2Catalog(blankArticle), fixedValidationContext()).isArticleUsable(blankArticle.id))

        val longTitle = baseV2Article().copy(title = "x".repeat(KnowledgeV2Limits.MAX_TITLE + 1))
        val longTitleReport = KnowledgeV2Validator.validate(baseV2Catalog(longTitle), fixedValidationContext())
        assertTrue(longTitleReport.issues.any { it.code == "field.too_long" && it.path.endsWith(".title") })

        val tooManyBlocks = baseV2Article().copy(contentBlocks = (0..KnowledgeV2Limits.MAX_ARTICLE_BLOCKS).map { ParagraphBlock("b-item-$it", "Text") })
        val blockReport = KnowledgeV2Validator.validate(baseV2Catalog(tooManyBlocks), fixedValidationContext())
        assertTrue(blockReport.issues.any { it.code == "article.block_count" })

        val tooManyItems = baseV2Article().copy(contentBlocks = listOf(ListBlock("b-list", false, (1..101).map { "Item $it" })))
        val listReport = KnowledgeV2Validator.validate(baseV2Catalog(tooManyItems), fixedValidationContext())
        assertTrue(listReport.issues.any { it.code == "block.list_items" })
    }

    @Test
    fun validatesCalendarDatesIntervalsAndSeasonMonthPairs() {
        val badDate = RegionScope("region:fi", "FI", null, null, "Finland", "A note", RegionValidityStatus.DATED, "2026-02-30", "2026-03-01")
        val invalidDateArticle = baseV2Article().copy(regionScopes = listOf(badDate))
        val dateReport = KnowledgeV2Validator.validate(baseV2Catalog(invalidDateArticle), fixedValidationContext())
        assertTrue(dateReport.issues.any { it.code == "region.valid_from" })

        val reversedDate = badDate.copy(validFrom = "2026-04-01", validTo = "2026-03-01")
        val reversedReport = KnowledgeV2Validator.validate(baseV2Catalog(invalidDateArticle.copy(regionScopes = listOf(reversedDate))), fixedValidationContext())
        assertTrue(reversedReport.issues.any { it.code == "region.date_order" })

        val region = badDate.copy(validityStatus = RegionValidityStatus.UNKNOWN, validFrom = null, validTo = null)
        val oneMonthOnly = SeasonScope("season:example", SeasonId.SUMMER, region.id, 5, null, "Month pair is incomplete.")
        val seasonArticle = baseV2Article().copy(regionScopes = listOf(region), seasonality = listOf(oneMonthOnly))
        val seasonReport = KnowledgeV2Validator.validate(baseV2Catalog(seasonArticle), fixedValidationContext())
        assertTrue(seasonReport.issues.any { it.code == "season.month_pair" })

        val invalidWrap = oneMonthOnly.copy(startMonth = 11, endMonth = 2)
        val wrapReport = KnowledgeV2Validator.validate(baseV2Catalog(seasonArticle.copy(seasonality = listOf(invalidWrap))), fixedValidationContext())
        assertTrue(wrapReport.issues.any { it.code == "season.month_order" })
    }

    @Test
    fun winterWrapIsAllowedOnlyForDecemberThroughFebruary() {
        val article = baseV2Article().copy(
            seasonality = listOf(SeasonScope("season:winter", SeasonId.WINTER, null, 12, 2, "Illustrative month range."))
        )
        val report = KnowledgeV2Validator.validate(baseV2Catalog(article), fixedValidationContext())
        assertFalse(report.issues.any { it.code == "season.month_order" })
    }

    @Test
    fun sourceLinksMustPointToExistingBlocksAndUseRelationCorrectly() {
        val missingBlock = baseV2Article().copy(
            sourceRefs = listOf(ArticleSourceLink("source:example", ArticleSourceRelation.SUPPORTS, listOf("b-missing"), emptyList(), emptyList(), "No such block."))
        )
        val missingBlockReport = KnowledgeV2Validator.validate(baseV2Catalog(missingBlock), fixedValidationContext())
        assertTrue(missingBlockReport.issues.any { it.code == "source_link.unknown_block" })

        val emptySupport = baseV2Article().copy(
            sourceRefs = listOf(ArticleSourceLink("source:example", ArticleSourceRelation.SUPPORTS, emptyList(), emptyList(), emptyList(), "Empty support."))
        )
        val emptySupportReport = KnowledgeV2Validator.validate(baseV2Catalog(emptySupport), fixedValidationContext())
        assertTrue(emptySupportReport.issues.any { it.code == "source_link.empty_support" })

        val invalidRegion = baseV2Article().copy(
            sourceRefs = listOf(ArticleSourceLink("source:example", ArticleSourceRelation.SUPPORTS, listOf("b-main"), listOf("region:foreign"), emptyList(), "Wrong scope."))
        )
        val invalidRegionReport = KnowledgeV2Validator.validate(baseV2Catalog(invalidRegion), fixedValidationContext())
        assertTrue(invalidRegionReport.issues.any { it.code == "source_link.unknown_region" })
    }

    @Test
    fun reviewedSourceStatusWithoutBlockAndScopeCoverageDoesNotVerifyArticle() {
        val article = validVerifiedCatalog().articles.single().copy(
            sourceRefs = emptyList()
        )
        val catalog = validVerifiedCatalog().copy(articles = listOf(article))
        val report = KnowledgeV2Validator.validate(catalog, fixedValidationContext())

        assertEquals(EffectiveVerificationStatus.UNVERIFIED, report.effectiveVerificationStatuses[article.id])
        assertTrue(report.issues.any { it.code == "verification.evidence_incomplete" })
    }

    @Test
    fun contradictorySupportPreventsVerifiedStatus() {
        val base = validVerifiedCatalog()
        val article = base.articles.single().copy(
            sourceRefs = base.articles.single().sourceRefs + ArticleSourceLink(
                "source:example", ArticleSourceRelation.CONTRADICTS, listOf("b-main"), listOf("region:fi"), emptyList(), "Unresolved conflict."
            )
        )
        val report = KnowledgeV2Validator.validate(base.copy(articles = listOf(article)), fixedValidationContext())

        assertEquals(EffectiveVerificationStatus.CONFLICTING, report.effectiveVerificationStatuses[article.id])
        assertTrue(report.issues.any { it.code == "verification.unresolved_contradiction" })
    }

    @Test
    fun expiredRegionScopeMakesPreviouslyVerifiedArticleEffectivelyStale() {
        val base = validVerifiedCatalog()
        val expired = base.articles.single().regionScopes.single().copy(
            validityStatus = RegionValidityStatus.DATED,
            validFrom = "2025-01-01",
            validTo = "2025-12-31"
        )
        val article = base.articles.single().copy(regionScopes = listOf(expired))
        val source = base.sources.single().copy(regionScopes = listOf(expired))
        val report = KnowledgeV2Validator.validate(base.copy(articles = listOf(article), sources = listOf(source)), fixedValidationContext())

        assertEquals(EffectiveVerificationStatus.EXPIRED, report.effectiveVerificationStatuses[article.id])
    }

    @Test
    fun duplicateAndConflictingSynonymKeysWarnWithoutInvalidatingArticles() {
        val duplicateSynonyms = listOf(
            Synonym(" Field\tGuide ", "EN", SynonymTargetType.ENTITY, "concept:example"),
            Synonym("field guide", "en", SynonymTargetType.ENTITY, "concept:example"),
            Synonym("FIELD GUIDE", "en", SynonymTargetType.TAG, "tag:example")
        )
        val report = KnowledgeV2Validator.validate(baseV2Catalog().copy(synonyms = duplicateSynonyms), fixedValidationContext())

        assertTrue(report.issues.any { it.code == "synonym.duplicate" })
        assertTrue(report.issues.any { it.code == "synonym.collision" })
        assertTrue(report.synonymIndex.isEmpty())
        assertTrue(report.isCatalogUsable)
        assertTrue(report.isArticleUsable("guide-example"))
    }

    @Test
    fun synonymIndexUsesNormalizedValidKeysAndExcludesInvalidTermsAndTargets() {
        val synonyms = listOf(
            Synonym("  FIELD\u00a0 GUIDE ", "EN-us", SynonymTargetType.ENTITY, "concept:example"),
            Synonym("   ", "en", SynonymTargetType.ENTITY, "concept:example"),
            Synonym("Missing target", "en", SynonymTargetType.ENTITY, "concept:missing")
        )
        val report = KnowledgeV2Validator.validate(baseV2Catalog().copy(synonyms = synonyms), fixedValidationContext())

        assertEquals(SynonymIndexTarget(SynonymTargetType.ENTITY, "concept:example"), report.synonymIndex["en-us" to "field guide"])
        assertEquals(1, report.synonymIndex.size)
        assertTrue(report.issues.any { it.code == "synonym.target_unresolved" })
    }

    @Test
    fun offlineAssetReferencesAreMediaErrorsAndUnsafePathsDoNotInvalidateText() {
        val article = baseV2Article().copy(
            offlineAvailability = OfflineAvailability(true, listOf("media:missing")),
            media = listOf(MediaAsset("media:image", "../escape.png", null, "Alt", "image/png", 10, 10, 100, "Credit", "License", "a".repeat(64)))
        )
        val report = KnowledgeV2Validator.validate(baseV2Catalog(article), fixedValidationContext())

        assertTrue(report.isArticleUsable(article.id))
        assertEquals(OfflineCompleteness.INCOMPLETE, report.offlineCompleteness[article.id])
        assertTrue(report.issues.any { it.code == "offline.unknown_asset" })
        assertTrue(report.issues.any { it.code == "media.path" })
    }
}
