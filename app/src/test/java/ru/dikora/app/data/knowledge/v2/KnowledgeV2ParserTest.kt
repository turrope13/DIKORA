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
class KnowledgeV2ParserTest {
    @Test
    fun decodesRootCatalogAndIgnoresUnknownOptionalFields() {
        val result = KnowledgeV2Parser.parse(minimalV2Json(articleFields = ",\"futureOptional\":{\"ignored\":true}"), fixedValidationContext())
        val parsed = result as KnowledgeV2ParseResult.Success

        assertEquals(2, parsed.catalog.schemaVersion)
        assertEquals(1, parsed.catalog.revision)
        assertEquals("guide-example", parsed.catalog.articles.single().id)
        assertTrue(parsed.report.isCatalogUsable)
        assertTrue(parsed.report.issues.none { it.severity == ValidationSeverity.FATAL_CATALOG })
    }

    @Test
    fun decodesEveryContentBlockVariant() {
        val blocks = listOf(
            "{\"id\":\"b-head\",\"type\":\"heading\",\"level\":2,\"text\":\"Heading\"}" to HeadingBlock::class.java,
            "{\"id\":\"b-para\",\"type\":\"paragraph\",\"text\":\"Paragraph\"}" to ParagraphBlock::class.java,
            "{\"id\":\"b-list\",\"type\":\"list\",\"ordered\":false,\"items\":[\"One\"]}" to ListBlock::class.java,
            "{\"id\":\"b-recommend\",\"type\":\"recommendation\",\"text\":\"Take care\",\"appliesWhen\":null}" to RecommendationBlock::class.java,
            "{\"id\":\"b-warning\",\"type\":\"warning\",\"severity\":\"CAUTION\",\"text\":\"Caution\"}" to WarningBlock::class.java,
            "{\"id\":\"b-steps\",\"type\":\"steps\",\"steps\":[{\"text\":\"First\"}]}" to StepsBlock::class.java,
            "{\"id\":\"b-table\",\"type\":\"table\",\"columns\":[\"A\"],\"rows\":[[\"B\"]]}" to TableBlock::class.java
        )
        blocks.forEach { (json, expectedClass) ->
            val parsed = KnowledgeV2Parser.parse(minimalV2Json(blockJson = json), fixedValidationContext()) as KnowledgeV2ParseResult.Success
            assertTrue("$json decoded to ${parsed.catalog.articles.single().contentBlocks.single()::class.java.simpleName}", expectedClass.isInstance(parsed.catalog.articles.single().contentBlocks.single()))
        }
    }

    @Test
    fun decodesCrossReferenceAndMetadataModelsFromContractFields() {
        val scope = "{\"id\":\"region:fi\",\"countryCode\":\"FI\",\"adminRegionId\":null,\"territoryId\":null,\"label\":\"Finland\",\"applicabilityNote\":\"Fixture scope.\",\"validityStatus\":\"UNKNOWN\",\"validFrom\":null,\"validTo\":null}"
        val synonym = "{\"term\":\"Guide\",\"language\":\"en-US\",\"targetType\":\"ENTITY\",\"targetId\":\"concept:example\"}"
        val sourceLink = "{\"sourceId\":\"source:example\",\"relation\":\"SUPPORTS\",\"supportsBlockIds\":[\"b-main\"],\"supportsRegionScopeIds\":[\"region:fi\"],\"supportsSeasonScopeIds\":[\"season:winter\"],\"limitations\":\"Fixture link.\"}"
        val season = "{\"id\":\"season:winter\",\"seasonId\":\"winter\",\"regionScopeId\":\"region:fi\",\"startMonth\":12,\"endMonth\":2,\"note\":\"Fixture range.\"}"
        val media = "{\"id\":\"media:preview\",\"assetPath\":\"images/preview.jpg\",\"caption\":null,\"altText\":\"Illustration\",\"mimeType\":\"image/jpeg\",\"width\":10,\"height\":10,\"byteSize\":100,\"credit\":\"Test credit\",\"license\":\"Test license\",\"sha256\":\"${"a".repeat(64)}\"}"
        val json = minimalV2Json()
            .replace("\"synonyms\": [],", "\"synonyms\": [$synonym],")
            .replace("\"regionScopes\":[]", "\"regionScopes\":[$scope]")
            .replace("\"seasonality\":[]", "\"seasonality\":[$season]")
            .replace("\"relatedArticles\":[]", "\"relatedArticles\":[{\"articleId\":\"other-guide\",\"relationType\":\"RELATED\"}]")
            .replace("\"sourceRefs\":[]", "\"sourceRefs\":[$sourceLink]")
            .replace("\"requiredAssetIds\":[]", "\"requiredAssetIds\":[\"media:preview\"]")
            .replace("\"media\":[]", "\"media\":[$media]")
        val parsed = KnowledgeV2Parser.parse(json, fixedValidationContext()) as KnowledgeV2ParseResult.Success
        if (parsed.catalog.articles.isEmpty()) {
            throw AssertionError("articles is empty! Issues: " + parsed.report.issues.map { "${it.code} (${it.severity}) at ${it.path}: ${it.message}" })
        }
        val article = parsed.catalog.articles.single()

        assertEquals("en-US", parsed.catalog.synonyms.single().language)
        assertEquals(1, parsed.catalog.sources.single().regionScopes.size)
        assertEquals("region:fi", article.regionScopes.single().id)
        assertEquals(SeasonId.WINTER, article.seasonality.single().seasonId)
        assertEquals(12, article.seasonality.single().startMonth ?: 0)
        assertEquals(ArticleLinkRelation.RELATED, article.relatedArticles.single().relationType)
        assertEquals("season:winter", article.sourceRefs.single().supportsSeasonScopeIds.single())
        assertEquals("images/preview.jpg", article.media.single().assetPath)
        assertTrue(parsed.report.issues.any { it.code == "article.unresolved_related_article" })
    }

    @Test
    fun decodesEveryArticleTypeAndVerificationStatusWithoutRaisingTrust() {
        ArticleType.values().forEach { type ->
            val parsed = KnowledgeV2Parser.parse(minimalV2Json(articleType = type.name), fixedValidationContext()) as KnowledgeV2ParseResult.Success
            assertEquals(type, parsed.catalog.articles.single().type)
        }
        ArticleVerificationStatus.values().forEach { status ->
            val parsed = KnowledgeV2Parser.parse(minimalV2Json(verificationStatus = status.name), fixedValidationContext()) as KnowledgeV2ParseResult.Success
            assertEquals(status, parsed.catalog.articles.single().verificationStatus)
            if (status == ArticleVerificationStatus.VERIFIED) {
                assertEquals(EffectiveVerificationStatus.UNVERIFIED, parsed.report.effectiveVerificationStatuses["guide-example"])
            }
        }
    }

    @Test
    fun rejectsMalformedJsonAndTrailingDocumentContent() {
        assertTrue(KnowledgeV2Parser.parse("{broken", fixedValidationContext()) is KnowledgeV2ParseResult.Failure)
        assertTrue(KnowledgeV2Parser.parse(minimalV2Json() + " {}", fixedValidationContext()) is KnowledgeV2ParseResult.Failure)
    }

    @Test
    fun unknownSchemaAndMissingRootArrayAreFatal() {
        val unsupported = minimalV2Json().replace("\"schemaVersion\": 2", "\"schemaVersion\": 3")
        assertTrue(KnowledgeV2Parser.parse(unsupported, fixedValidationContext()) is KnowledgeV2ParseResult.Failure)
        val missing = minimalV2Json().replace(Regex("\\s*\"synonyms\": \\[\\],?"), "")
        assertTrue(KnowledgeV2Parser.parse(missing, fixedValidationContext()) is KnowledgeV2ParseResult.Failure)
    }

    @Test
    fun duplicateJsonObjectKeysAndDuplicateRegistryIdsAreFatal() {
        val duplicateKey = minimalV2Json().replace("\"revision\": 1,", "\"revision\": 1,\"revision\": 2,")
        assertTrue(KnowledgeV2Parser.parse(duplicateKey, fixedValidationContext()) is KnowledgeV2ParseResult.Failure)

        val duplicateArticle = duplicateArticleInRoot(minimalV2Json())
        val result = KnowledgeV2Parser.parse(duplicateArticle, fixedValidationContext()) as KnowledgeV2ParseResult.Failure
        assertTrue(result.report.issues.any { it.severity == ValidationSeverity.FATAL_CATALOG })
    }

    @Test
    fun malformedArticleFieldAndUnknownBlockTypeAreIsolatedToThatArticle() {
        val missingRequired = minimalV2Json().replace("\"title\":\"Example guide\",", "")
        val missingResult = KnowledgeV2Parser.parse(missingRequired, fixedValidationContext()) as KnowledgeV2ParseResult.Success
        assertTrue(missingResult.catalog.articles.isEmpty())
        assertTrue(missingResult.report.issues.any { it.severity == ValidationSeverity.ARTICLE_ERROR && it.articleId == "guide-example" })

        val wrongType = minimalV2Json().replace("\"title\":\"Example guide\"", "\"title\":7")
        val wrongTypeResult = KnowledgeV2Parser.parse(wrongType, fixedValidationContext()) as KnowledgeV2ParseResult.Success
        assertTrue(wrongTypeResult.catalog.articles.isEmpty())
        assertTrue(wrongTypeResult.report.issues.any { it.severity == ValidationSeverity.ARTICLE_ERROR && it.articleId == "guide-example" })

        val unknownBlock = minimalV2Json(blockJson = "{\"id\":\"b-main\",\"type\":\"future_block\"}")
        val blockResult = KnowledgeV2Parser.parse(unknownBlock, fixedValidationContext()) as KnowledgeV2ParseResult.Success
        assertTrue(blockResult.catalog.articles.isEmpty())
        assertTrue(blockResult.report.issues.any { it.severity == ValidationSeverity.ARTICLE_ERROR && it.articleId == "guide-example" })
    }

    @Test
    fun missingOptionalArraysUseContractDefaultsButNullArraysDoNot() {
        val omitted = minimalV2Json()
            .replace("\"tagIds\":[\"tag:example\"],", "")
            .replace("\"relatedArticles\":[],", "")
        val parsed = KnowledgeV2Parser.parse(omitted, fixedValidationContext()) as KnowledgeV2ParseResult.Success
        assertTrue(parsed.catalog.articles.single().tagIds.isEmpty())
        assertTrue(parsed.catalog.articles.single().relatedArticles.isEmpty())

        val explicitNull = minimalV2Json().replace("\"tagIds\":[\"tag:example\"]", "\"tagIds\":null")
        val nullResult = KnowledgeV2Parser.parse(explicitNull, fixedValidationContext()) as KnowledgeV2ParseResult.Success
        assertTrue(nullResult.catalog.articles.isEmpty())
        assertTrue(nullResult.report.issues.any { it.severity == ValidationSeverity.ARTICLE_ERROR })
    }

    @Test
    fun iterativeScannerAcceptsDepthBoundaryAndRejectsTheNextLevelAndExtremeDepth() {
        fun jsonAtDepth(arrayNesting: Int): String {
            val nested = "\"deepUnknownField\":" + "[".repeat(arrayNesting) + "0" + "]".repeat(arrayNesting)
            return minimalV2Json(articleFields = ",$nested")
        }

        val acceptedDepth = KnowledgeV2Parser.parse(
            jsonAtDepth(MAX_JSON_DEPTH - 3), fixedValidationContext()
        ) as KnowledgeV2ParseResult.Success
        assertTrue(acceptedDepth.report.isArticleUsable("guide-example"))

        val overLimit = KnowledgeV2Parser.parse(
            jsonAtDepth(MAX_JSON_DEPTH - 2), fixedValidationContext()
        ) as KnowledgeV2ParseResult.Failure
        assertTrue(overLimit.report.issues.any { it.code == "json.depth_limit" })

        val extreme = KnowledgeV2Parser.parse(jsonAtDepth(20_000), fixedValidationContext())
        assertTrue(extreme is KnowledgeV2ParseResult.Failure)
        assertTrue((extreme as KnowledgeV2ParseResult.Failure).report.issues.any { it.code == "json.depth_limit" })
    }

    @Test
    fun oversizedArticleBetweenValidArticlesIsSkippedWithoutLosingNeighbours() {
        val basic = minimalV2Json()
        val marker = "\"articles\": [{"
        val objectStart = basic.indexOf('{', basic.indexOf(marker))
        val arrayEnd = basic.lastIndexOf(']')
        val first = basic.substring(objectStart, arrayEnd).trim().removeSuffix(",")
        val oversized = first.replace(
            "\"id\":\"guide-example\"",
            "\"id\":\"guide-oversized\""
        ).dropLast(1) + ",\"ignoredFutureField\":\"${"x".repeat(KnowledgeV2Limits.MAX_ARTICLE_BYTES)}\"}"
        val neighbour = first.replace("\"id\":\"guide-example\"", "\"id\":\"guide-neighbour\"")
        val json = basic.substring(0, objectStart) + first + "," + oversized + "," + neighbour + basic.substring(arrayEnd)
        val parsed = KnowledgeV2Parser.parse(json, fixedValidationContext()) as KnowledgeV2ParseResult.Success

        assertEquals(listOf("guide-example", "guide-neighbour"), parsed.usableArticles.map { it.id })
        assertTrue(parsed.report.issues.any { it.code == "json.article_size" && it.articleId == "guide-oversized" })
    }

    @Test
    fun oversizedArticleIsReportedAndSkipped() {
        val hugeOptionalField = ",\"ignoredFutureField\":\"${"x".repeat(KnowledgeV2Limits.MAX_ARTICLE_BYTES)}\""
        val result = KnowledgeV2Parser.parse(minimalV2Json(articleFields = hugeOptionalField), fixedValidationContext()) as KnowledgeV2ParseResult.Success
        assertTrue(result.catalog.articles.isEmpty())
        assertTrue(result.report.issues.any { it.code == "json.article_size" && it.articleId == "guide-example" })
    }

    @Test
    fun oversizedArticleScannerRejectsMalformedGrammarBeforeOmission() {
        val malformedValues = listOf(
            "\"broken\":,",
            "\"broken\":[1,]",
            "\"broken\":{\"nested\" 1}",
            "\"broken\":\"bad\\qescape\"",
            "\"broken\":\"bad" + 1.toChar() + "text\"",
            "\"broken\":01",
            "\"broken\":1e+",
            "\"broken\":[1}",
            "\"broken\":true,",
            "\"broken\":[1",
            "\"broken\":\"unterminated"
        )
        malformedValues.forEach { malformed ->
            val json = minimalV2Json()
            val arrayEnd = json.lastIndexOf(']')
            val articleEnd = json.lastIndexOf('}', arrayEnd)
            val oversizedPayload = "\"scannerPadding\":\"${"x".repeat(KnowledgeV2Limits.MAX_ARTICLE_BYTES)}\","
            val invalid = json.substring(0, articleEnd) + "," + oversizedPayload + malformed + json.substring(articleEnd)
            val result = KnowledgeV2Parser.parse(invalid, fixedValidationContext())
            assertTrue("Expected strict scanner failure for $malformed", result is KnowledgeV2ParseResult.Failure)
            assertTrue((result as KnowledgeV2ParseResult.Failure).report.issues.any { it.code == "json.invalid" })
        }
        val oversizedWithTrailingContent = minimalV2Json(
            articleFields = ",\"padding\":\"${"x".repeat(KnowledgeV2Limits.MAX_ARTICLE_BYTES)}\""
        ) + " trailing"
        val trailingResult = KnowledgeV2Parser.parse(oversizedWithTrailingContent, fixedValidationContext())
        assertTrue(trailingResult is KnowledgeV2ParseResult.Failure)
        assertTrue((trailingResult as KnowledgeV2ParseResult.Failure).report.issues.any { it.code == "json.invalid" })
    }

    @Test
    fun oversizedArticleScannerAcceptsNestedArraysAndUnicodeThenKeepsAdjacentValidArticle() {
        val basic = minimalV2Json()
        val arrayStart = basic.indexOf('[', basic.indexOf("\"articles\":"))
        val articleStart = basic.indexOf('{', arrayStart)
        val arrayEnd = basic.lastIndexOf(']')
        val articleEnd = basic.lastIndexOf('}', arrayEnd)
        val article = basic.substring(articleStart, articleEnd + 1)
        val nestedUnicode = article.dropLast(1) + ",\"future\":{\"items\":[\"雪\",\"\\uD83D\\uDE80\",[true,null,3.5e+2]]},\"padding\":\"${"界".repeat(350_000)}\"}"
        val neighbour = article.replace("guide-example", "guide-neighbour")
        val json = basic.substring(0, articleStart) + nestedUnicode + "," + neighbour + basic.substring(arrayEnd)
        val parsed = KnowledgeV2Parser.parse(json, fixedValidationContext()) as KnowledgeV2ParseResult.Success
        assertEquals(listOf("guide-neighbour"), parsed.usableArticles.map { it.id })
        assertTrue(parsed.report.issues.any { it.code == "json.article_size" })
    }

    @Test
    fun decodesPersistedEditorialEvidenceForSafetyAndUnknownCountry() {
        val hash = fixedSha256("")
        val review = """
            ,"editorialScopeReview":{
              "noRegionalClaims":null,
              "noSeasonalClaims":null,
              "noEndDateEvidence":[{"regionScopeId":"region:fi","sourceId":"source:example","reviewerId":"reviewer-a","confirmedAt":"2026-01-01","verificationNoteSha256":"$hash"}],
              "competentSafetyReview":{"reviewerId":"safety-editor","reviewedAt":"2026-01-01","articleRevision":1,"reviewedBlockIds":["b-main"],"verificationNoteSha256":"$hash"},
              "unknownCountryEvidence":[{"regionScopeId":"region:fi","reviewerId":"country-editor","reviewedAt":"2026-01-01","articleRevision":1,"verificationNoteSha256":"$hash"}]
            }
        """.trimIndent()
        val json = minimalV2Json(articleFields = review)
        val parsed = KnowledgeV2Parser.parse(json, fixedValidationContext()) as KnowledgeV2ParseResult.Success
        val evidence = parsed.decodedCatalog.articles.single().editorialScopeReview!!

        assertEquals("source:example", evidence.noEndDateEvidence.single().sourceId)
        assertEquals(1, evidence.competentSafetyReview?.articleRevision)
        assertEquals("b-main", evidence.competentSafetyReview?.reviewedBlockIds?.single())
        assertEquals("region:fi", evidence.unknownCountryEvidence.single().regionScopeId)
    }

    @Test
    fun parserAddedFatalClosesAllRawVerificationAndSynonymFields() {
        val malformedRows = List(2_005) { "null" }.joinToString(",")
        val json = minimalV2Json()
            .replace("\"synonyms\": [],", "\"synonyms\": [{\"term\":\"example\",\"language\":\"en\",\"targetType\":\"TAG\",\"targetId\":\"tag:example\"}],")
            .replace("\"articles\": [{", "\"articles\": [$malformedRows,{", ignoreCase = false)
        val result = KnowledgeV2Parser.parse(json, fixedValidationContext())
        assertTrue(result is KnowledgeV2ParseResult.Failure)
        val report = (result as KnowledgeV2ParseResult.Failure).report
        assertTrue(report.hasFatalCatalogError)
        assertTrue(report.effectiveVerificationStatuses.values.all { it == EffectiveVerificationStatus.UNVERIFIED })
        assertTrue(report.synonymIndex.isEmpty())
        assertTrue(report.usableSynonymIndices.isEmpty())
        assertTrue(report.usableArticleIds.isEmpty())
        assertTrue(report.usableSourceIds.isEmpty())
        assertTrue(report.usableEntityIds.isEmpty())
        assertTrue(report.usableTagIds.isEmpty())
    }

    @Test
    fun unknownRequiredEnumIsAnArticleErrorAndDoesNotDiscardWholeCatalog() {
        val json = minimalV2Json(articleType = "NOT_A_TYPE")
        val parsed = KnowledgeV2Parser.parse(json, fixedValidationContext()) as KnowledgeV2ParseResult.Success

        assertTrue(parsed.catalog.articles.isEmpty())
        assertFalse(parsed.report.hasFatalCatalogError)
        assertTrue(parsed.report.issues.any { it.severity == ValidationSeverity.ARTICLE_ERROR && it.articleId == "guide-example" })
    }

    @Test
    fun unknownSourceEnumIsRecordErrorRatherThanFatalCatalogFailure() {
        val json = minimalV2Json().replace("\"sourceType\":\"SCIENTIFIC\"", "\"sourceType\":\"NOT_A_SOURCE\"")
        val parsed = KnowledgeV2Parser.parse(json, fixedValidationContext()) as KnowledgeV2ParseResult.Success

        assertTrue(parsed.catalog.sources.isEmpty())
        assertFalse(parsed.report.hasFatalCatalogError)
        assertTrue(parsed.report.issues.any { it.severity == ValidationSeverity.RECORD_ERROR && it.path.startsWith("sources[") })
    }

    @Test
    fun unknownOptionalTagIsWarningWhileUnknownRequiredSubcategoryIsArticleError() {
        val unknownTag = minimalV2Json().replace("\"tagIds\":[\"tag:example\"]", "\"tagIds\":[\"tag:missing\"]")
        val tagResult = KnowledgeV2Parser.parse(unknownTag, fixedValidationContext()) as KnowledgeV2ParseResult.Success
        assertTrue(tagResult.report.issues.any { it.code == "article.unknown_tag" && it.severity == ValidationSeverity.WARNING })
        assertTrue(tagResult.report.isArticleUsable("guide-example"))
        assertTrue(tagResult.report.isCatalogUsable)

        val unknownSubcategory = minimalV2Json().replace("\"subcategoryId\":\"subcategory:methods.checklists\"", "\"subcategoryId\":\"subcategory:methods.unknown\"")
        val subcategoryResult = KnowledgeV2Parser.parse(unknownSubcategory, fixedValidationContext()) as KnowledgeV2ParseResult.Success
        assertFalse(subcategoryResult.report.isArticleUsable("guide-example"))
        assertTrue(subcategoryResult.report.isCatalogUsable)
    }

    private fun duplicateArticleInRoot(json: String): String {
        val marker = "\"articles\": ["
        val start = json.indexOf(marker)
        val objectStart = json.indexOf('{', start + marker.length)
        val arrayEnd = json.lastIndexOf(']')
        val articleObject = json.substring(objectStart, arrayEnd).trim().removeSuffix(",")
        return json.substring(0, objectStart) + articleObject + "," + articleObject + json.substring(arrayEnd)
    }
}
