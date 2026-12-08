package ru.dikora.app.data.knowledge.v2

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.nio.charset.StandardCharsets
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KnowledgeV2AuditRegressionTest {
    @Test
    fun unknownAndInvalidArticlesAreNeverUsableAndSafeCatalogFiltersInvalidRegistryRecords() {
        val base = baseV2Catalog()
        val badArticle = base.articles.single().copy(subcategoryId = "subcategory:methods.missing")
        val badSource = base.sources.single().copy(url = "http://unsafe.example")
        val badTag = base.tags.single().copy(label = "   ")
        val badEntity = base.entities.single().copy(canonicalName = " ")
        val catalog = base.copy(articles = listOf(badArticle), sources = listOf(badSource), tags = listOf(badTag), entities = listOf(badEntity))
        val report = KnowledgeV2Validator.validate(catalog, fixedValidationContext())
        val parsed = KnowledgeV2ParseResult.Success(catalog, report)

        assertFalse(report.isArticleUsable("unknown-id"))
        assertFalse(report.isArticleUsable(badArticle.id))
        assertNull(parsed.findUsableArticleById(badArticle.id))
        assertEquals(0, parsed.usableArticles.size)
        assertEquals(0, parsed.usableSources.size)
        assertEquals(0, parsed.usableTags.size)
        assertEquals(0, parsed.usableEntities.size)
        assertEquals(0, parsed.catalog.sources.size)
        assertEquals(0, parsed.catalog.tags.size)
        assertEquals(0, parsed.catalog.entities.size)
        assertEquals(1, parsed.decodedCatalog.sources.size)
        assertEquals(1, parsed.decodedCatalog.tags.size)
        assertTrue(report.issues.isNotEmpty())
        assertEquals(EffectiveVerificationStatus.UNVERIFIED, parsed.effectiveVerificationStatus("unknown-id"))
    }

    @Test
    fun relatedArticleRemainsUnresolvedWhenTargetFailsValidation() {
        val base = baseV2Catalog()
        val sourceArticle = base.articles.single().copy(
            relatedArticles = listOf(ArticleLink("bad-target", ArticleLinkRelation.RELATED))
        )
        val badTarget = baseV2Article().copy(id = "bad-target", subcategoryId = "subcategory:methods.nope")
        val report = KnowledgeV2Validator.validate(
            base.copy(articles = listOf(sourceArticle, badTarget)), fixedValidationContext()
        )

        assertTrue(report.isArticleUsable(sourceArticle.id))
        assertFalse(report.isArticleUsable(badTarget.id))
        assertEquals("bad-target", sourceArticle.relatedArticles.single().articleId)
        assertTrue(report.issues.any { it.code == "article.unresolved_related_article" && it.articleId == sourceArticle.id })
    }

    @Test
    fun sourceMustCoverRegionAndEffectiveTimeAndMustHaveBeenCheckedBeforeApproval() {
        val base = validVerifiedCatalog()
        val article = base.articles.single()
        val source = base.sources.single()

        val expiredSourceScope = source.regionScopes.single().copy(validTo = "2025-12-31")
        val expiredSource = source.copy(regionScopes = listOf(expiredSourceScope))
        val expiredSourceReport = KnowledgeV2Validator.validate(
            base.copy(sources = listOf(expiredSource)), fixedValidationContext()
        )
        assertEquals(EffectiveVerificationStatus.UNVERIFIED, expiredSourceReport.effectiveVerificationStatuses[article.id])

        val futureSourceScope = source.regionScopes.single().copy(validFrom = "2027-01-01")
        val futureSource = source.copy(regionScopes = listOf(futureSourceScope))
        val futureSourceReport = KnowledgeV2Validator.validate(
            base.copy(sources = listOf(futureSource)), fixedValidationContext()
        )
        assertEquals(EffectiveVerificationStatus.UNVERIFIED, futureSourceReport.effectiveVerificationStatuses[article.id])

        val reviewedAfterApproval = source.copy(checkedAt = "2026-02-01")
        val approvalReport = KnowledgeV2Validator.validate(
            base.copy(sources = listOf(reviewedAfterApproval)), fixedValidationContext()
        )
        assertEquals(EffectiveVerificationStatus.UNVERIFIED, approvalReport.effectiveVerificationStatuses[article.id])
    }

    @Test
    fun futureAndExpiredArticleScopesHaveDistinctEffectiveStatuses() {
        val base = validVerifiedCatalog()
        val article = base.articles.single()
        val source = base.sources.single()
        val futureScope = article.regionScopes.single().copy(validFrom = "2027-01-01", validTo = "2028-12-31")
        val futureArticle = withCurrentNoSeasonEvidence(article.copy(regionScopes = listOf(futureScope)))
        val futureSource = source.copy(regionScopes = listOf(futureScope))
        val futureReport = KnowledgeV2Validator.validate(
            base.copy(articles = listOf(futureArticle), sources = listOf(futureSource)), fixedValidationContext()
        )
        assertEquals(EffectiveVerificationStatus.VERIFIED_FUTURE, futureReport.effectiveVerificationStatuses[article.id])

        val expiredScope = article.regionScopes.single().copy(validFrom = "2020-01-01", validTo = "2025-12-31")
        val expiredArticle = article.copy(regionScopes = listOf(expiredScope))
        val expiredSource = source.copy(regionScopes = listOf(expiredScope))
        val expiredReport = KnowledgeV2Validator.validate(
            base.copy(articles = listOf(expiredArticle), sources = listOf(expiredSource)), fixedValidationContext()
        )
        assertEquals(EffectiveVerificationStatus.EXPIRED, expiredReport.effectiveVerificationStatuses[article.id])
    }

    @Test
    fun emptySeasonalityRequiresPersistedConfirmationBoundToVerificationNote() {
        val base = validVerifiedCatalog()
        val article = base.articles.single()
        val withoutConfirmation = article.copy(
            editorialScopeReview = article.editorialScopeReview?.copy(noSeasonalClaims = null)
        )
        val report = KnowledgeV2Validator.validate(
            base.copy(articles = listOf(withoutConfirmation)), fixedValidationContext()
        )

        assertEquals(EffectiveVerificationStatus.UNVERIFIED, report.effectiveVerificationStatuses[article.id])
        assertTrue(report.issues.any { it.code == "verification.season_absence_review" })
    }

    @Test
    fun emptyRegionalScopeRequiresPersistedConfirmationBoundToVerificationNote() {
        val base = validVerifiedCatalog()
        val original = base.articles.single()
        val note = original.verificationNote!!
        val article = original.copy(
            regionScopes = emptyList(),
            sourceRefs = original.sourceRefs.map { it.copy(supportsRegionScopeIds = emptyList()) },
            editorialScopeReview = original.editorialScopeReview?.copy(noRegionalClaims = null)
        )
        val source = base.sources.single().copy(regionScopes = emptyList())
        val report = KnowledgeV2Validator.validate(
            base.copy(articles = listOf(article), sources = listOf(source)), fixedValidationContext()
        )

        assertEquals(EffectiveVerificationStatus.UNVERIFIED, report.effectiveVerificationStatuses[article.id])
        assertTrue(report.issues.any { it.code == "verification.region_absence_review" })
        assertEquals(note, article.verificationNote)
    }

    @Test
    fun noRegionalClaimsEvidenceIsInvalidatedBySeasonScopeEdit() {
        val base = validVerifiedCatalog()
        val original = base.articles.single()
        val season = SeasonScope("season:global-summer", SeasonId.SUMMER, null, 6, 8, "Global summer.")
        val articleBase = original.copy(
            regionScopes = emptyList(),
            seasonality = listOf(season),
            sourceRefs = original.sourceRefs.map {
                it.copy(supportsRegionScopeIds = emptyList(), supportsSeasonScopeIds = listOf(season.id))
            }
        )
        val article = articleBase.copy(
            editorialScopeReview = (articleBase.editorialScopeReview ?: EditorialScopeReview()).copy(
                noRegionalClaims = editorialConfirmation(articleBase)
            )
        )
        val source = base.sources.single().copy(regionScopes = emptyList())
        val catalog = base.copy(articles = listOf(article), sources = listOf(source))
        assertEquals(
            EffectiveVerificationStatus.VERIFIED_CURRENT,
            KnowledgeV2Validator.validate(catalog, fixedValidationContext()).effectiveVerificationStatuses[article.id]
        )
        val editedSeason = article.copy(seasonality = listOf(season.copy(note = "Edited applicability.")))
        assertEquals(
            EffectiveVerificationStatus.UNVERIFIED,
            KnowledgeV2Validator.validate(catalog.copy(articles = listOf(editedSeason)), fixedValidationContext()).effectiveVerificationStatuses[article.id]
        )
    }

    @Test
    fun noEndDateNeedsReviewedSourceCheckedAtMatchingRegionPersistedEvidenceAndNoContradiction() {
        val base = validVerifiedCatalog()
        val originalArticle = base.articles.single()
        val originalSource = base.sources.single()
        val noEndScope = originalArticle.regionScopes.single().copy(
            validityStatus = RegionValidityStatus.NO_END_DATE_STATED,
            validFrom = "2020-01-01",
            validTo = null
        )
        val source = originalSource.copy(
            sourceStatus = SourceStatus.CONTENT_REVIEWED,
            checkedAt = "2026-01-01",
            regionScopes = listOf(noEndScope)
        )
        val articleForEvidence = withCurrentNoSeasonEvidence(originalArticle.copy(regionScopes = listOf(noEndScope)))
        val evidence = noEndEditorialEvidence(articleForEvidence, noEndScope, source.id, "editor-1")
        val article = articleForEvidence.copy(
            editorialScopeReview = articleForEvidence.editorialScopeReview?.copy(noEndDateEvidence = listOf(evidence))
        )
        val approved = base.copy(articles = listOf(article), sources = listOf(source))
        assertEquals(
            EffectiveVerificationStatus.VERIFIED_CURRENT,
            KnowledgeV2Validator.validate(approved, fixedValidationContext()).effectiveVerificationStatuses[article.id]
        )
        val editedScopeArticle = article.copy(regionScopes = listOf(noEndScope.copy(label = "Edited region label")))
        val editedScopeReport = KnowledgeV2Validator.validate(
            approved.copy(articles = listOf(editedScopeArticle)), fixedValidationContext()
        )
        assertEquals(EffectiveVerificationStatus.UNVERIFIED, editedScopeReport.effectiveVerificationStatuses[article.id])

        val missingEvidence = article.copy(
            editorialScopeReview = article.editorialScopeReview?.copy(noEndDateEvidence = emptyList())
        )
        val missingReport = KnowledgeV2Validator.validate(
            approved.copy(articles = listOf(missingEvidence)), fixedValidationContext()
        )
        assertEquals(EffectiveVerificationStatus.UNVERIFIED, missingReport.effectiveVerificationStatuses[article.id])

        val contradicting = article.copy(sourceRefs = article.sourceRefs + ArticleSourceLink(
            sourceId = "source:conflict",
            relation = ArticleSourceRelation.CONTRADICTS,
            supportsBlockIds = listOf("b-main"),
            supportsRegionScopeIds = listOf(noEndScope.id),
            supportsSeasonScopeIds = emptyList(),
            limitations = "Conflicting evidence."
        ))
        val conflictSource = source.copy(id = "source:conflict", title = "Conflicting source")
        val contradictionReport = KnowledgeV2Validator.validate(
            approved.copy(articles = listOf(contradicting), sources = listOf(source, conflictSource)), fixedValidationContext()
        )
        assertEquals(EffectiveVerificationStatus.CONFLICTING, contradictionReport.effectiveVerificationStatuses[article.id])
    }

    @Test
    fun verificationNoteHashIsScopedPerArticleAndSharedAcrossEvidenceChecks() {
        val base = validVerifiedCatalog()
        val original = base.articles.single()
        val safetyTaxonomy = Taxonomy(
            "direction:safety", "Safety",
            listOf(Subcategory("subcategory:safety.emergency-communication", "Emergency communication")),
            listOf(ArticleType.SAFETY_GUIDE)
        )
        val noteOne = "One article's persisted review note."
        val openUnknownScope = original.regionScopes.single().copy(
            countryCode = null,
            validityStatus = RegionValidityStatus.NO_END_DATE_STATED,
            validTo = null
        )
        val reviewedSource = base.sources.single().copy(
            sourceStatus = SourceStatus.CONTENT_REVIEWED,
            checkedAt = "2026-01-01",
            regionScopes = listOf(openUnknownScope)
        )
        val articleOneBase = original.copy(
            id = "guide-multiple-evidence",
            type = ArticleType.SAFETY_GUIDE,
            primaryCategoryId = safetyTaxonomy.id,
            subcategoryId = safetyTaxonomy.subcategories.single().id,
            regionScopes = listOf(openUnknownScope),
            verificationNote = noteOne,
            editorialScopeReview = null
        )
        val noEndEvidence = noEndEditorialEvidence(articleOneBase, openUnknownScope, reviewedSource.id)
        val unknownCountryEvidence = UnknownCountryEditorialEvidence(
            regionScopeId = openUnknownScope.id,
            reviewerId = "fixture-country-reviewer",
            reviewedAt = "2026-01-01",
            articleRevision = articleOneBase.revision,
            verificationNoteSha256 = fixedSha256(noteOne),
            regionScopeSha256 = KnowledgeV2Validator.regionScopeSha256(openUnknownScope),
            claimsSha256 = KnowledgeV2Validator.articleClaimsSha256(articleOneBase)
        )
        val articleOne = articleOneBase.copy(
            editorialScopeReview = EditorialScopeReview(
                noSeasonalClaims = editorialConfirmation(articleOneBase),
                noEndDateEvidence = listOf(noEndEvidence),
                competentSafetyReview = competentSafetyEvidence(articleOneBase),
                unknownCountryEvidence = listOf(unknownCountryEvidence)
            )
        )

        val noteTwo = "A different article has its own review note."
        val articleTwoBase = baseV2Article().copy(
            id = "guide-independent-note",
            verificationStatus = ArticleVerificationStatus.VERIFIED,
            verifiedAt = "2026-01-01",
            verificationNote = noteTwo
        )
        val articleTwoConfirmation = editorialConfirmation(articleTwoBase)
        val articleTwo = articleTwoBase.copy(
            editorialScopeReview = EditorialScopeReview(
                noRegionalClaims = articleTwoConfirmation,
                noSeasonalClaims = articleTwoConfirmation
            )
        )
        val catalog = base.copy(
            taxonomy = base.taxonomy + safetyTaxonomy,
            sources = listOf(reviewedSource),
            articles = listOf(articleOne, articleTwo)
        )

        val report = KnowledgeV2Validator.validate(catalog, fixedValidationContext())
        assertEquals(EffectiveVerificationStatus.VERIFIED_CURRENT, report.effectiveVerificationStatuses[articleOne.id])
        assertEquals(fixedSha256(noteOne), noEndEvidence.verificationNoteSha256)
        assertEquals(fixedSha256(noteOne), unknownCountryEvidence.verificationNoteSha256)
        assertEquals(fixedSha256(noteOne), articleOne.editorialScopeReview?.noSeasonalClaims?.verificationNoteSha256)
        assertEquals(fixedSha256(noteOne), articleOne.editorialScopeReview?.competentSafetyReview?.verificationNoteSha256)
        assertEquals(fixedSha256(noteTwo), articleTwoConfirmation.verificationNoteSha256)
        assertFalse(report.issues.any { it.code == "verification.editorial_confirmation_invalid" })

        val crossArticleHash = articleTwoConfirmation.copy(verificationNoteSha256 = fixedSha256(noteOne))
        val crossBoundArticle = articleTwo.copy(
            editorialScopeReview = EditorialScopeReview(
                noRegionalClaims = crossArticleHash,
                noSeasonalClaims = crossArticleHash
            )
        )
        val crossBoundReport = KnowledgeV2Validator.validate(
            catalog.copy(articles = listOf(articleOne, crossBoundArticle)), fixedValidationContext()
        )
        assertTrue(crossBoundReport.issues.any {
            it.articleId == crossBoundArticle.id && it.code == "verification.editorial_confirmation_invalid"
        })

        val changedNoteBase = articleTwo.copy(verificationNote = "Changed after the previous validation.")
        val staleReport = KnowledgeV2Validator.validate(
            catalog.copy(articles = listOf(articleOne, changedNoteBase)), fixedValidationContext()
        )
        assertTrue(staleReport.issues.any {
            it.articleId == changedNoteBase.id && it.code == "verification.editorial_confirmation_invalid"
        })
        val refreshedConfirmation = editorialConfirmation(changedNoteBase)
        val refreshedArticle = changedNoteBase.copy(
            editorialScopeReview = EditorialScopeReview(
                noRegionalClaims = refreshedConfirmation,
                noSeasonalClaims = refreshedConfirmation
            )
        )
        val refreshedReport = KnowledgeV2Validator.validate(
            catalog.copy(articles = listOf(articleOne, refreshedArticle)), fixedValidationContext()
        )
        assertFalse(refreshedReport.issues.any {
            it.articleId == refreshedArticle.id && it.code == "verification.editorial_confirmation_invalid"
        })
    }

    @Test
    fun verificationNoteUtf8ByteCounterMatchesJvmEncoderForUnicodeAndMalformedUtf16() {
        val validCases = listOf(
            "ASCII" to 5L,
            "Привет" to 12L,
            "雪" to 3L,
            "🧭" to 4L,
            "Aя雪🧭" to 10L
        )
        validCases.forEach { (value, expectedBytes) ->
            assertEquals(expectedBytes, utf8ByteLengthForWorkBudget(value))
            assertEquals(value.toByteArray(StandardCharsets.UTF_8).size.toLong(), utf8ByteLengthForWorkBudget(value))
        }

        val malformedUtf16 = listOf(
            String(charArrayOf(0xD800.toChar())),
            String(charArrayOf(0xDC00.toChar())),
            String(charArrayOf(0xD800.toChar(), 'A')),
            String(charArrayOf('A', 0xDC00.toChar())),
            String(charArrayOf(0xD800.toChar(), 0xD801.toChar()))
        )
        malformedUtf16.forEach { value ->
            assertEquals(value.toByteArray(StandardCharsets.UTF_8).size.toLong(), utf8ByteLengthForWorkBudget(value))
        }
    }

    @Test
    fun missingOrBlankVerificationNoteCannotMakePersistedEvidenceValid() {
        val noNoteBase = baseV2Article().copy(
            verificationStatus = ArticleVerificationStatus.VERIFIED,
            verifiedAt = "2026-01-01",
            verificationNote = null
        )
        val noNoteConfirmation = editorialConfirmation(noNoteBase)
        val noNoteArticle = noNoteBase.copy(
            editorialScopeReview = EditorialScopeReview(
                noRegionalClaims = noNoteConfirmation,
                noSeasonalClaims = noNoteConfirmation
            )
        )
        val missingReport = KnowledgeV2Validator.validate(baseV2Catalog(noNoteArticle), fixedValidationContext())
        assertEquals(EffectiveVerificationStatus.UNVERIFIED, missingReport.effectiveVerificationStatuses[noNoteArticle.id])
        assertTrue(missingReport.issues.any { it.articleId == noNoteArticle.id && it.code == "verification.missing_note" })
        assertTrue(missingReport.issues.any { it.articleId == noNoteArticle.id && it.code == "verification.editorial_confirmation_invalid" })

        val blankBase = noNoteBase.copy(id = "guide-blank-note", verificationNote = "")
        val blankConfirmation = editorialConfirmation(blankBase)
        val blankArticle = blankBase.copy(
            editorialScopeReview = EditorialScopeReview(
                noRegionalClaims = blankConfirmation,
                noSeasonalClaims = blankConfirmation
            )
        )
        val blankReport = KnowledgeV2Validator.validate(baseV2Catalog(blankArticle), fixedValidationContext())
        assertEquals(EffectiveVerificationStatus.UNVERIFIED, blankReport.effectiveVerificationStatuses[blankArticle.id])
        assertTrue(blankReport.issues.any { it.articleId == blankArticle.id && it.code == "verification.missing_note" })
    }

    @Test
    fun optionalAndRequiredMediaErrorsDoNotInvalidateTextArticle() {
        val base = baseV2Catalog()
        val optionalMedia = MediaAsset("media:optional", "../outside.png", null, "Alt", "image/png", 10, 10, 20, "Credit", "License", "a".repeat(64))
        val optionalArticle = base.articles.single().copy(media = listOf(optionalMedia))
        val optionalReport = KnowledgeV2Validator.validate(base.copy(articles = listOf(optionalArticle)), fixedValidationContext())
        assertTrue(optionalReport.isArticleUsable(optionalArticle.id))
        assertEquals(OfflineCompleteness.COMPLETE, optionalReport.offlineCompleteness[optionalArticle.id])
        assertTrue(optionalReport.invalidMediaAssetIds.contains(optionalMedia.id))
        assertTrue(optionalReport.issues.any { it.severity == ValidationSeverity.MEDIA_ERROR && it.code == "media.path" })

        val requiredArticle = optionalArticle.copy(
            offlineAvailability = OfflineAvailability(true, listOf(optionalMedia.id))
        )
        val requiredReport = KnowledgeV2Validator.validate(base.copy(articles = listOf(requiredArticle)), fixedValidationContext())
        assertTrue(requiredReport.isArticleUsable(requiredArticle.id))
        assertEquals(OfflineCompleteness.INCOMPLETE, requiredReport.offlineCompleteness[requiredArticle.id])

        val duplicateRequirement = requiredArticle.copy(
            offlineAvailability = OfflineAvailability(true, listOf(optionalMedia.id, optionalMedia.id))
        )
        val duplicateReport = KnowledgeV2Validator.validate(
            base.copy(articles = listOf(duplicateRequirement)), fixedValidationContext()
        )
        assertTrue(duplicateReport.isArticleUsable(duplicateRequirement.id))
        assertEquals(OfflineCompleteness.INCOMPLETE, duplicateReport.offlineCompleteness[duplicateRequirement.id])
    }

    @Test
    fun encodedTraversalAbsoluteAndDoubleEncodedMediaPathsAreRejectedBeforeProviderAccess() {
        val paths = listOf(
            "../secret.png", "%2e%2e/secret.png", "%252e%252e/secret.png", "images%2f..%2fsecret.png",
            "images%5c..%5csecret.png", "/assets/secret.png", "C:/assets/secret.png", "images\\..\\secret.png"
        )
        var providerCalls = 0
        paths.forEachIndexed { index, path ->
            val base = baseV2Catalog()
            val media = MediaAsset("media:path-$index", path, null, "Alt", "image/png", 10, 10, 20, "Credit", "License", "a".repeat(64))
            val article = base.articles.single().copy(media = listOf(media))
            val report = KnowledgeV2Validator.validate(
                base.copy(articles = listOf(article)),
                fixedValidationContext().copy(assetPathExists = { providerCalls++; true })
            )
            assertTrue(report.issues.any { it.code == "media.path" })
            assertTrue(report.isArticleUsable(article.id))
        }
        assertEquals(0, providerCalls)
    }

    @Test
    fun parserUsesRawArticleBytesAndIsolatesMultipleFieldErrorsFromValidNeighbours() {
        val basic = minimalV2Json()
        val marker = "\"articles\": ["
        val arrayStart = basic.indexOf('[', basic.indexOf(marker))
        val objectStart = basic.indexOf('{', arrayStart)
        val arrayEnd = basic.lastIndexOf(']')
        val first = basic.substring(objectStart, arrayEnd).trim().removeSuffix(",")
        val bad = first.replace("\"id\":\"guide-example\"", "\"id\":\"guide-bad\"")
            .replace("\"title\":\"Example guide\"", "\"title\":7")
            .replace("\"summary\":\"A short example summary.\"", "\"summary\":false")
        val neighbour = first.replace("\"id\":\"guide-example\"", "\"id\":\"guide-neighbour\"")
        val threeArticleJson = basic.substring(0, objectStart) + first + "," + bad + "," + neighbour + basic.substring(arrayEnd)
        val parsed = KnowledgeV2Parser.parse(threeArticleJson, fixedValidationContext()) as KnowledgeV2ParseResult.Success

        assertEquals(listOf("guide-example", "guide-neighbour"), parsed.usableArticles.map { it.id })
        assertFalse(parsed.report.isArticleUsable("guide-bad"))
        assertTrue(parsed.report.issues.count { it.code == "json.field_shape" && it.articleId == "guide-bad" } >= 2)

        val withRawWhitespace = basic.replace(
            "\"title\":\"Example guide\",",
            "\"title\":\"Example guide\"," + " ".repeat(KnowledgeV2Limits.MAX_ARTICLE_BYTES + 8)
        )
        val oversized = KnowledgeV2Parser.parse(withRawWhitespace, fixedValidationContext()) as KnowledgeV2ParseResult.Success
        assertTrue(oversized.usableArticles.isEmpty())
        assertTrue(oversized.report.issues.any { it.code == "json.article_size" })
    }

    @Test
    fun malformedOptionalMediaIsDiagnosedWithoutDiscardingArticleText() {
        val media = """{"id":"media:bad","assetPath":"images/x.png","caption":null,"altText":"x","mimeType":"image/png","width":"bad","height":1,"byteSize":1,"credit":"c","license":"l","sha256":"${"a".repeat(64)}"}"""
        val json = minimalV2Json().replace("\"media\":[]", "\"media\":[$media]")
        val parsed = KnowledgeV2Parser.parse(json, fixedValidationContext()) as KnowledgeV2ParseResult.Success

        assertTrue(parsed.report.isArticleUsable("guide-example"))
        assertTrue(parsed.report.issues.any { it.code == "json.media_decode" && it.severity == ValidationSeverity.MEDIA_ERROR })
    }

    @Test
    fun noEndDateEvidenceForAnotherSourceCannotAuthorizeTheSupportingSource() {
        val base = validVerifiedCatalog()
        val baseArticle = base.articles.single()
        val baseSource = base.sources.single()
        val scope = baseArticle.regionScopes.single().copy(
            validityStatus = RegionValidityStatus.NO_END_DATE_STATED,
            validFrom = "2020-01-01",
            validTo = null
        )
        val sourceA = baseSource.copy(regionScopes = listOf(scope))
        val sourceB = baseSource.copy(id = "source:other", title = "Other reviewed source", regionScopes = listOf(scope))
        val article = baseArticle.copy(
            id = "guide-no-end-cross-source",
            contentBlocks = listOf(ParagraphBlock("b-main", "A claim."), ParagraphBlock("b-second", "Another claim.")),
            sourceRefs = listOf(
                ArticleSourceLink(sourceA.id, ArticleSourceRelation.SUPPORTS, listOf("b-main"), listOf(scope.id), emptyList(), "A support."),
                ArticleSourceLink(sourceB.id, ArticleSourceRelation.SUPPORTS, listOf("b-second"), listOf(scope.id), emptyList(), "B support.")
            ),
            regionScopes = listOf(scope),
            editorialScopeReview = baseArticle.editorialScopeReview?.copy(
                noEndDateEvidence = listOf(
                    NoEndDateEditorialEvidence(
                        regionScopeId = scope.id,
                        sourceId = sourceB.id,
                        reviewerId = "reviewer-b",
                        confirmedAt = "2026-01-01",
                        verificationNoteSha256 = fixedSha256(baseArticle.verificationNote!!)
                    )
                )
            )
        )
        val report = KnowledgeV2Validator.validate(
            base.copy(articles = listOf(article), sources = listOf(sourceA, sourceB)), fixedValidationContext()
        )

        assertEquals(EffectiveVerificationStatus.UNVERIFIED, report.effectiveVerificationStatuses[article.id])
    }

    @Test
    fun persistedSafetyReviewIsBoundToRevisionAndNoteAndCallbackCannotReplaceIt() {
        val base = validVerifiedCatalog()
        val safetyTaxonomy = Taxonomy(
            "direction:safety", "Safety",
            listOf(Subcategory("subcategory:safety.emergency-communication", "Emergency communication")),
            listOf(ArticleType.SAFETY_GUIDE)
        )
        val unsigned = withCurrentNoSeasonEvidence(base.articles.single().copy(
            id = "safety-review-bound",
            primaryCategoryId = safetyTaxonomy.id,
            subcategoryId = safetyTaxonomy.subcategories.single().id,
            type = ArticleType.SAFETY_GUIDE,
            contentBlocks = listOf(ParagraphBlock("b-main", "Safety text."), ListBlock("b-list", false, listOf("First step."))),
            sourceRefs = base.articles.single().sourceRefs.map { it.copy(supportsBlockIds = listOf("b-main", "b-list")) }
        ))
        val callbackOnly = KnowledgeV2Validator.validate(
            base.copy(taxonomy = base.taxonomy + safetyTaxonomy, articles = listOf(unsigned)),
            fixedValidationContext().copy(confirmsCompetentSafetyReview = { true })
        )
        assertEquals(EffectiveVerificationStatus.UNVERIFIED, callbackOnly.effectiveVerificationStatuses[unsigned.id])

        val evidence = competentSafetyEvidence(unsigned)
        val reviewed = unsigned.copy(
            editorialScopeReview = unsigned.editorialScopeReview?.copy(competentSafetyReview = evidence)
        )
        val catalog = base.copy(taxonomy = base.taxonomy + safetyTaxonomy, articles = listOf(reviewed))
        assertEquals(
            EffectiveVerificationStatus.VERIFIED_CURRENT,
            KnowledgeV2Validator.validate(catalog, fixedValidationContext()).effectiveVerificationStatuses[reviewed.id]
        )

        val changedNote = "Updated verification note."
        val staleNoteBase = reviewed.copy(verificationNote = changedNote)
        val staleNote = staleNoteBase.copy(
            editorialScopeReview = reviewed.editorialScopeReview?.copy(
                noSeasonalClaims = editorialConfirmation(staleNoteBase, changedNote),
                competentSafetyReview = evidence
            )
        )
        val staleNoteReport = KnowledgeV2Validator.validate(
            catalog.copy(articles = listOf(staleNote)), fixedValidationContext().copy(confirmsCompetentSafetyReview = { true })
        )
        assertEquals(EffectiveVerificationStatus.UNVERIFIED, staleNoteReport.effectiveVerificationStatuses[reviewed.id])

        val staleRevision = reviewed.copy(revision = reviewed.revision + 1)
        val staleRevisionReport = KnowledgeV2Validator.validate(
            catalog.copy(articles = listOf(staleRevision)), fixedValidationContext().copy(confirmsCompetentSafetyReview = { true })
        )
        assertEquals(EffectiveVerificationStatus.UNVERIFIED, staleRevisionReport.effectiveVerificationStatuses[reviewed.id])

        fun assertFingerprintInvalidated(mutated: Article) {
            val report = KnowledgeV2Validator.validate(catalog.copy(articles = listOf(mutated)), fixedValidationContext())
            assertEquals(EffectiveVerificationStatus.UNVERIFIED, report.effectiveVerificationStatuses[mutated.id])
        }
        assertFingerprintInvalidated(reviewed.copy(id = "safety-review-renamed"))
        assertFingerprintInvalidated(reviewed.copy(contentBlocks = reviewed.contentBlocks.reversed()))
        assertFingerprintInvalidated(reviewed.copy(contentBlocks = listOf(
            ParagraphBlock("b-main", "Safety text."), ListBlock("b-list", false, listOf("Changed nested item."))
        )))
        assertFingerprintInvalidated(reviewed.copy(contentBlocks = listOf(
            HeadingBlock("b-main", 2, "Safety text."), ListBlock("b-list", false, listOf("First step."))
        )))
        val renamedBlock = reviewed.copy(
            contentBlocks = listOf(ParagraphBlock("b-main", "Safety text."), ListBlock("b-list-new", false, listOf("First step."))),
            sourceRefs = reviewed.sourceRefs.map { it.copy(supportsBlockIds = listOf("b-main", "b-list-new")) }
        )
        assertFingerprintInvalidated(renamedBlock)
        assertFingerprintInvalidated(reviewed.copy(regionScopes = listOf(reviewed.regionScopes.single().copy(label = "Edited scope"))))
        val season = SeasonScope("season:winter", SeasonId.WINTER, reviewed.regionScopes.single().id, 12, 2, "Winter applicability.")
        assertFingerprintInvalidated(reviewed.copy(
            seasonality = listOf(season),
            sourceRefs = reviewed.sourceRefs.map { it.copy(supportsSeasonScopeIds = listOf(season.id)) }
        ))
    }

    @Test
    fun unknownCountryCallbackCannotReplacePersistedRegionEvidence() {
        val base = validVerifiedCatalog()
        val article0 = base.articles.single()
        val oldScope = article0.regionScopes.single()
        val unknownScope = oldScope.copy(countryCode = null)
        val articleWithoutEvidence = withCurrentNoSeasonEvidence(article0.copy(regionScopes = listOf(unknownScope)))
        val source = base.sources.single().copy(regionScopes = listOf(unknownScope))
        val catalog = base.copy(articles = listOf(articleWithoutEvidence), sources = listOf(source))
        val callbackOnly = KnowledgeV2Validator.validate(
            catalog, fixedValidationContext().copy(confirmsUnknownCountry = { _, _ -> true })
        )
        assertEquals(EffectiveVerificationStatus.UNVERIFIED, callbackOnly.effectiveVerificationStatuses[article0.id])

        val note = articleWithoutEvidence.verificationNote!!
        val persisted = UnknownCountryEditorialEvidence(
            regionScopeId = unknownScope.id,
            reviewerId = "editor-country-review",
            reviewedAt = "2026-01-01",
            articleRevision = articleWithoutEvidence.revision,
            verificationNoteSha256 = fixedSha256(note),
            regionScopeSha256 = KnowledgeV2Validator.regionScopeSha256(unknownScope),
            claimsSha256 = KnowledgeV2Validator.articleClaimsSha256(articleWithoutEvidence)
        )
        val reviewedArticle = articleWithoutEvidence.copy(
            editorialScopeReview = articleWithoutEvidence.editorialScopeReview?.copy(
                unknownCountryEvidence = listOf(persisted)
            )
        )
        val reviewedReport = KnowledgeV2Validator.validate(
            catalog.copy(articles = listOf(reviewedArticle)), fixedValidationContext()
        )
        assertEquals(EffectiveVerificationStatus.VERIFIED_CURRENT, reviewedReport.effectiveVerificationStatuses[reviewedArticle.id])
        val editedScope = reviewedArticle.copy(regionScopes = listOf(unknownScope.copy(label = "Edited scope")))
        val staleScopeReport = KnowledgeV2Validator.validate(
            catalog.copy(articles = listOf(editedScope)), fixedValidationContext()
        )
        assertEquals(EffectiveVerificationStatus.UNVERIFIED, staleScopeReport.effectiveVerificationStatuses[editedScope.id])
        val editedClaim = reviewedArticle.copy(contentBlocks = listOf(ParagraphBlock("b-main", "Edited claim.")))
        val staleClaimReport = KnowledgeV2Validator.validate(
            catalog.copy(articles = listOf(editedClaim)), fixedValidationContext()
        )
        assertEquals(EffectiveVerificationStatus.UNVERIFIED, staleClaimReport.effectiveVerificationStatuses[editedClaim.id])
    }

    @Test
    fun safeCatalogFiltersInvalidSynonymsMediaAndRelatedLinksWhileDecodedDataRetainsIds() {
        val base = baseV2Catalog()
        val media = MediaAsset("media:bad-path", "%252e%252e/secret.png", null, "Alt", "image/png", 10, 10, 20, "Credit", "License", "a".repeat(64))
        val article = base.articles.single().copy(
            media = listOf(media),
            relatedArticles = listOf(ArticleLink("missing-target", ArticleLinkRelation.RELATED))
        )
        val synonyms = listOf(
            Synonym("Known term", "en", SynonymTargetType.ENTITY, "concept:example"),
            Synonym("Collision", "en", SynonymTargetType.ENTITY, "concept:example"),
            Synonym("COLLISION", "EN", SynonymTargetType.TAG, "tag:example"),
            Synonym("Unknown target", "en", SynonymTargetType.ENTITY, "concept:missing")
        )
        val catalog = base.copy(articles = listOf(article), synonyms = synonyms)
        val report = KnowledgeV2Validator.validate(catalog, fixedValidationContext())
        val parsed = KnowledgeV2ParseResult.Success(catalog, report)

        assertEquals(listOf("Known term"), parsed.safeCatalog.synonyms.map { it.term })
        assertTrue(parsed.usableMediaAssets.isEmpty())
        assertTrue(parsed.safeCatalog.articles.single().media.isEmpty())
        assertTrue(parsed.safeCatalog.articles.single().relatedArticles.isEmpty())
        assertEquals("missing-target", parsed.decodedCatalog.articles.single().relatedArticles.single().articleId)
        assertEquals(media.id, parsed.decodedCatalog.articles.single().media.single().id)
        assertTrue(parsed.report.invalidMediaAssetIds.contains(media.id))
    }

    @Test
    fun fatalCatalogMakesRelatedLinksAndEffectiveStatusesUnavailable() {
        val verified = validVerifiedCatalog()
        val target = verified.articles.single().copy(id = "guide-target")
        val origin = baseV2Article().copy(
            id = "guide-origin",
            relatedArticles = listOf(ArticleLink(target.id, ArticleLinkRelation.RELATED))
        )
        val fatalCatalog = verified.copy(
            taxonomy = verified.taxonomy + verified.taxonomy.single(),
            articles = listOf(origin, target)
        )
        val report = KnowledgeV2Validator.validate(fatalCatalog, fixedValidationContext())
        val parsed = KnowledgeV2ParseResult.Success(fatalCatalog, report)

        assertTrue(report.hasFatalCatalogError)
        assertEquals(EffectiveVerificationStatus.UNVERIFIED, report.effectiveVerificationStatuses[target.id])
        assertFalse(report.isArticleUsable(target.id))
        assertTrue(report.issues.any { it.code == "article.unresolved_related_article" && it.articleId == origin.id })
        assertTrue(parsed.safeCatalog.articles.isEmpty())
        assertTrue(parsed.usableRelatedArticles(origin.id).isEmpty())
        assertEquals(target.id, parsed.decodedCatalog.articles.first { it.id == origin.id }.relatedArticles.single().articleId)
    }

    @Test
    fun seasonRegionMatrixAndCollaborativeOfficialCoverageRequireEveryApplicableCell() {
        val base = validVerifiedCatalog()
        val original = base.articles.single()
        val region = original.regionScopes.single()
        val secondSeason = SeasonScope("season:summer", SeasonId.SUMMER, region.id, 6, 8, "Summer legal period.")
        val firstSeason = SeasonScope("season:winter", SeasonId.WINTER, region.id, 12, 2, "Winter legal period.")
        val officialTaxonomy = Taxonomy(
            "direction:regulations", "Regulations",
            listOf(Subcategory("subcategory:regulations.fishing", "Fishing")),
            listOf(ArticleType.REGULATORY_GUIDE)
        )
        val articleBase = original.copy(
            type = ArticleType.REGULATORY_GUIDE,
            primaryCategoryId = "direction:regulations",
            subcategoryId = "subcategory:regulations.fishing",
            seasonality = listOf(firstSeason, secondSeason)
        )
        val officialSources = listOf("source:official-winter", "source:official-summer").map { id ->
            baseV2Source(
                sourceStatus = SourceStatus.CONTENT_REVIEWED,
                checkedAt = "2026-01-01",
                regionScopes = listOf(region),
                sourceType = SourceType.PRIMARY_OFFICIAL
            ).copy(id = id, title = id)
        }
        val collaborative = articleBase.copy(sourceRefs = officialSources.mapIndexed { index, source ->
            ArticleSourceLink(
                sourceId = source.id,
                relation = ArticleSourceRelation.SUPPORTS,
                supportsBlockIds = listOf("b-main"),
                supportsRegionScopeIds = listOf(region.id),
                supportsSeasonScopeIds = listOf(if (index == 0) firstSeason.id else secondSeason.id),
                limitations = "Official source supports one declared season only."
            )
        })
        val catalog = base.copy(
            taxonomy = base.taxonomy + officialTaxonomy,
            sources = officialSources,
            articles = listOf(collaborative)
        )
        val complete = KnowledgeV2Validator.validate(catalog, fixedValidationContext())
        assertEquals(EffectiveVerificationStatus.VERIFIED_CURRENT, complete.effectiveVerificationStatuses[collaborative.id])

        val partial = collaborative.copy(sourceRefs = collaborative.sourceRefs.dropLast(1))
        val incomplete = KnowledgeV2Validator.validate(catalog.copy(articles = listOf(partial)), fixedValidationContext())
        assertEquals(EffectiveVerificationStatus.UNVERIFIED, incomplete.effectiveVerificationStatuses[partial.id])
        assertTrue(incomplete.issues.any { it.code == "verification.regulatory_evidence" })
    }

    @Test
    fun regionSpecificSeasonsCannotBeCrossCoveredByAnotherRegion() {
        val base = validVerifiedCatalog()
        val article0 = base.articles.single()
        val fi = article0.regionScopes.single()
        val se = fi.copy(id = "region:se", countryCode = "SE", label = "Sweden")
        val fiSeason = SeasonScope("season:fi-winter", SeasonId.WINTER, fi.id, 12, 2, "Finland winter.")
        val seSeason = SeasonScope("season:se-summer", SeasonId.SUMMER, se.id, 6, 8, "Sweden summer.")
        val article = article0.copy(
            regionScopes = listOf(fi, se),
            seasonality = listOf(fiSeason, seSeason),
            sourceRefs = listOf(article0.sourceRefs.single().copy(
                supportsRegionScopeIds = listOf(fi.id, se.id),
                supportsSeasonScopeIds = listOf(fiSeason.id, seSeason.id)
            ))
        )
        val source = base.sources.single().copy(regionScopes = listOf(fi, se))
        val fullReport = KnowledgeV2Validator.validate(
            base.copy(articles = listOf(article), sources = listOf(source)), fixedValidationContext()
        )
        assertEquals(EffectiveVerificationStatus.VERIFIED_CURRENT, fullReport.effectiveVerificationStatuses[article.id])
        val globalSeason = SeasonScope("season:global-winter", SeasonId.WINTER, null, 12, 2, "Global winter season.")
        val explicitGlobal = article.copy(
            seasonality = listOf(globalSeason),
            sourceRefs = article.sourceRefs.map { it.copy(supportsSeasonScopeIds = listOf(globalSeason.id)) }
        )
        val globalReport = KnowledgeV2Validator.validate(
            base.copy(articles = listOf(explicitGlobal), sources = listOf(source)), fixedValidationContext()
        )
        assertEquals(EffectiveVerificationStatus.VERIFIED_CURRENT, globalReport.effectiveVerificationStatuses[article.id])

        val crossRegionOnly = article.copy(sourceRefs = article.sourceRefs.map {
            it.copy(supportsSeasonScopeIds = listOf(fiSeason.id))
        })
        val partialReport = KnowledgeV2Validator.validate(
            base.copy(articles = listOf(crossRegionOnly), sources = listOf(source)), fixedValidationContext()
        )
        assertEquals(EffectiveVerificationStatus.UNVERIFIED, partialReport.effectiveVerificationStatuses[article.id])
    }

    @Test
    fun safeTextViewRemovesDanglingReferencesAndMarksRequiredAssetsIncomplete() {
        val base = baseV2Catalog()
        val article = base.articles.single().copy(
            tagIds = listOf("tag:missing"),
            canonicalEntityId = "concept:missing",
            sourceRefs = listOf(ArticleSourceLink(
                "source:missing", ArticleSourceRelation.LISTED_IN_V1, emptyList(), emptyList(), emptyList(), "Missing source."
            )),
            offlineAvailability = OfflineAvailability(textBundled = true, requiredAssetIds = listOf("media:missing"))
        )
        val report = KnowledgeV2Validator.validate(base.copy(articles = listOf(article)), fixedValidationContext())
        val parsed = KnowledgeV2ParseResult.Success(base.copy(articles = listOf(article)), report)
        val safe = parsed.usableArticles.single()

        assertTrue(report.isArticleUsable(article.id))
        assertTrue(safe.tagIds.isEmpty())
        assertNull(safe.canonicalEntityId)
        assertTrue(safe.sourceRefs.isEmpty())
        assertEquals(listOf("media:missing"), safe.offlineAvailability.requiredAssetIds)
        assertEquals(OfflineCompleteness.INCOMPLETE, report.offlineCompleteness[article.id])
        assertFalse(report.isTagUsable("tag:missing"))
        assertEquals("tag:missing", parsed.decodedCatalog.articles.single().tagIds.single())
    }

    @Test
    fun mediaProviderCannotForceUnbudgetedHashScan() {
        val base = baseV2Catalog()
        val media = MediaAsset("media:large", "images/large.png", null, "Alt", "image/png", 10, 10, 1, "Credit", "License", "a".repeat(64))
        val article = base.articles.single().copy(media = listOf(media))
        val report = KnowledgeV2Validator.validate(
            base.copy(articles = listOf(article)),
            fixedValidationContext().copy(assetBytes = { ByteArray(1_000_001) })
        )
        assertTrue(report.hasFatalCatalogError)
        assertTrue(report.issues.any { it.code == "validation.complexity_limit" })
    }

    @Test
    fun directModelCollectionLimitsAreCheckedBeforeTraversal() {
        val base = baseV2Catalog()
        val oversizedModel = base.articles.single().copy(tagIds = List(KnowledgeV2Limits.MAX_ARTICLE_TAGS + 1) { "tag:example" })
        val report = KnowledgeV2Validator.validate(base.copy(articles = listOf(oversizedModel)), fixedValidationContext())
        assertTrue(report.hasFatalCatalogError)
        assertTrue(report.issues.any { it.code == "validation.collection_limit" })
        assertTrue(report.usableArticleIds.isEmpty())
    }

    @Test
    fun verificationNoteDigestReservationRejectsLargePersistedEvidenceCatalog() {
        val note = "n".repeat(2_000)
        val evidence = List(100) { index ->
            NoEndDateEditorialEvidence(
                regionScopeId = "region:budget-$index",
                sourceId = "source:budget-$index",
                reviewerId = "budget-reviewer",
                confirmedAt = "2026-01-01",
                verificationNoteSha256 = "0".repeat(64)
            )
        }
        val articles = (0 until 300).map { index ->
            baseV2Article().copy(
                id = "guide-evidence-budget-$index",
                verificationNote = note,
                editorialScopeReview = EditorialScopeReview(noEndDateEvidence = evidence)
            )
        }
        val report = KnowledgeV2Validator.validate(
            baseV2Catalog().copy(articles = articles), fixedValidationContext()
        )

        assertTrue(report.hasFatalCatalogError)
        assertTrue(report.issues.any { it.code == "validation.complexity_limit" })
        assertTrue(report.usableArticleIds.isEmpty())
    }

    @Test
    fun catalogWideWorkBudgetRejectsManyIndividuallyBoundedArticles() {
        val base = baseV2Catalog()
        val regions = (0 until KnowledgeV2Limits.MAX_ARTICLE_REGIONS).map { index ->
            RegionScope(
                id = "region:fi-$index", countryCode = "FI", adminRegionId = null, territoryId = null,
                label = "Region $index", applicabilityNote = "Budget fixture.",
                validityStatus = RegionValidityStatus.DATED, validFrom = "2020-01-01", validTo = "2035-12-31"
            )
        }
        val blocks = (0 until KnowledgeV2Limits.MAX_ARTICLE_BLOCKS).map { index ->
            ParagraphBlock("b-block-$index", "Text $index")
        }
        val articles = (0 until 21).map { index ->
            baseV2Article().copy(id = "guide-budget-$index", regionScopes = regions, contentBlocks = blocks)
        }
        val report = KnowledgeV2Validator.validate(base.copy(articles = articles), fixedValidationContext())
        assertTrue(report.hasFatalCatalogError)
        assertTrue(report.issues.any { it.code == "validation.complexity_limit" })
        assertTrue(report.effectiveVerificationStatuses.values.none {
            it == EffectiveVerificationStatus.VERIFIED_CURRENT || it == EffectiveVerificationStatus.VERIFIED_FUTURE
        })
        assertTrue(report.synonymIndex.isEmpty())
        assertTrue(report.usableSynonymIndices.isEmpty())
    }

    @Test
    fun verifiedCoverageUsesBoundedWorkForLargeBlockRegionAndSourceInputs() {
        val base = baseV2Catalog()
        val regions = (0 until KnowledgeV2Limits.MAX_ARTICLE_REGIONS).map { index ->
            RegionScope(
                id = "region:fi-$index", countryCode = "FI", adminRegionId = null, territoryId = null,
                label = "Finland $index", applicabilityNote = "Fixture region.",
                validityStatus = RegionValidityStatus.DATED, validFrom = "2020-01-01", validTo = "2035-12-31"
            )
        }
        val blocks = (0 until KnowledgeV2Limits.MAX_ARTICLE_BLOCKS).map { index ->
            ParagraphBlock("b-block-$index", "Block $index.")
        }
        val unsignedArticle = base.articles.single().copy(
            contentBlocks = blocks,
            regionScopes = regions,
            seasonality = emptyList(),
            sourceRefs = emptyList(),
            verificationStatus = ArticleVerificationStatus.VERIFIED,
            verifiedAt = "2026-01-01",
            verificationNote = "Bounded-work synthetic catalog fixture."
        )
        val article = unsignedArticle.copy(
            editorialScopeReview = EditorialScopeReview(noSeasonalClaims = editorialConfirmation(unsignedArticle))
        )
        val wrongGeography = (0 until KnowledgeV2Limits.MAX_ARTICLE_REGIONS).map { index ->
            RegionScope(
                id = "region:se-$index", countryCode = "SE", adminRegionId = null, territoryId = null,
                label = "Sweden $index", applicabilityNote = "Non-matching fixture region.",
                validityStatus = RegionValidityStatus.DATED, validFrom = "2020-01-01", validTo = "2035-12-31"
            )
        }
        val sourceCount = 101
        val sources = (0 until sourceCount).map { index ->
            baseV2Source(
                sourceStatus = SourceStatus.CONTENT_REVIEWED,
                checkedAt = "2026-01-01",
                regionScopes = wrongGeography
            ).copy(id = "source:coverage-$index", title = "Coverage source $index")
        }
        val links = sources.mapIndexed { index, source ->
            val start = index * blocks.size / sources.size
            val end = (index + 1) * blocks.size / sources.size
            ArticleSourceLink(
                sourceId = source.id,
                relation = ArticleSourceRelation.SUPPORTS,
                supportsBlockIds = blocks.subList(start, end).map { it.id },
                supportsRegionScopeIds = regions.map { it.id },
                supportsSeasonScopeIds = emptyList(),
                limitations = "Synthetic coverage link."
            )
        }
        val report = KnowledgeV2Validator.validate(
            base.copy(articles = listOf(article.copy(sourceRefs = links)), sources = sources),
            fixedValidationContext()
        )

        assertTrue(report.hasFatalCatalogError)
        assertTrue(report.issues.any { it.code == "validation.complexity_limit" })
        assertTrue(report.effectiveVerificationStatuses.values.none { it == EffectiveVerificationStatus.VERIFIED_CURRENT || it == EffectiveVerificationStatus.VERIFIED_FUTURE })
    }

    @Test
    fun unicodeSearchFoldIsLocaleIndependentAndStableForLatinCyrillicAndCombiningMarks() {
        val synonyms = listOf(
            Synonym("ЁЖ", "RU", SynonymTargetType.ENTITY, "concept:example"),
            Synonym("Е\u0308ж", "ru", SynonymTargetType.ENTITY, "concept:example"),
            Synonym("École", "fr", SynonymTargetType.ENTITY, "concept:example"),
            Synonym("E\u0301COLE", "FR", SynonymTargetType.ENTITY, "concept:example"),
            Synonym("Straße", "de", SynonymTargetType.ENTITY, "concept:example"),
            Synonym("STRASSE", "DE", SynonymTargetType.ENTITY, "concept:example")
        )
        val report = KnowledgeV2Validator.validate(
            baseV2Catalog().copy(synonyms = synonyms), fixedValidationContext()
        )

        assertEquals(3, report.synonymIndex.size)
        assertTrue(report.synonymIndex.containsKey("ru" to "ёж"))
        assertTrue(report.synonymIndex.containsKey("fr" to "école"))
        assertTrue(report.synonymIndex.containsKey("de" to "strasse"))
    }
}
