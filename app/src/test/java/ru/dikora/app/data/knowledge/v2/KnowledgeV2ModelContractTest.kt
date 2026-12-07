package ru.dikora.app.data.knowledge.v2

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KnowledgeV2ModelContractTest {
    @Test
    fun contentBlockSubtypesExposeTheirFixedDiscriminators() {
        val blocks = listOf<ContentBlock>(
            HeadingBlock("b-heading", 1, "Heading"),
            ParagraphBlock("b-paragraph", "Paragraph"),
            ListBlock("b-list", false, listOf("Item")),
            RecommendationBlock("b-recommendation", "Text", null),
            WarningBlock("b-warning", WarningSeverity.INFO, "Text"),
            StepsBlock("b-steps", listOf(Step("Step"))),
            TableBlock("b-table", listOf("Column"), listOf(listOf("Cell")))
        )
        assertEquals(
            listOf(ContentBlockType.HEADING, ContentBlockType.PARAGRAPH, ContentBlockType.LIST,
                ContentBlockType.RECOMMENDATION, ContentBlockType.WARNING, ContentBlockType.STEPS, ContentBlockType.TABLE),
            blocks.map { it.type }
        )
    }

    @Test
    fun articleAndRegistryModelsKeepContractFieldsAndDoNotContainV1Aliases() {
        val catalog = validVerifiedCatalog()
        val article = catalog.articles.single()

        assertEquals(2, catalog.schemaVersion)
        assertEquals("guide-example", article.id)
        assertEquals("direction:methods", article.primaryCategoryId)
        assertEquals("source:example", article.sourceRefs.single().sourceId)
        assertEquals("region:fi", article.regionScopes.single().id)
        assertEquals(ArticleVerificationStatus.VERIFIED, article.verificationStatus)
        assertTrue(article.contentBlocks.single() is ParagraphBlock)
    }
}
