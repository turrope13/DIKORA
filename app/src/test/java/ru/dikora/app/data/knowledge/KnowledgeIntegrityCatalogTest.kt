package ru.dikora.app.data.knowledge

import org.junit.Assert.*
import org.junit.Test

class KnowledgeIntegrityCatalogTest {
    private val catalog = KnowledgeCatalog(1, emptyList())

    @Test fun absentCatalogUsesBundleWithoutWriting() {
        var calls = 0
        val provider = KnowledgeCatalogProvider { calls++; Result.success(catalog) }
        assertEquals(catalog to true, resolveIntegrityCatalog(KnowledgeCatalogLoadResult.Success(null), provider))
        assertEquals(1, calls)
    }

    @Test fun existingCatalogDoesNotReadBundle() {
        val provider = KnowledgeCatalogProvider { error("must not read") }
        assertEquals(catalog to false, resolveIntegrityCatalog(KnowledgeCatalogLoadResult.Success(catalog), provider))
    }

    @Test fun corruptStoredCatalogDoesNotMasqueradeAsBundle() {
        val provider = KnowledgeCatalogProvider { error("must not read") }
        val failure = assertThrows(IllegalStateException::class.java) {
            resolveIntegrityCatalog(KnowledgeCatalogLoadResult.Failure("corrupt"), provider)
        }
        assertEquals("corrupt", failure.message)
    }

    @Test fun missingBundleRemainsFailure() {
        val provider = KnowledgeCatalogProvider { Result.failure(IllegalStateException("missing")) }
        assertThrows(IllegalStateException::class.java) {
            resolveIntegrityCatalog(KnowledgeCatalogLoadResult.Success(null), provider)
        }
    }
}
