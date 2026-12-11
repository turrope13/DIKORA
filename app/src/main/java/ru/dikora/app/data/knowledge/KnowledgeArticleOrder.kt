package ru.dikora.app.data.knowledge

import java.util.Locale

/** Reuse the order of the already parsed immutable catalog; never cache personal entries. */
internal class KnowledgeArticleOrder {
    private var source: KnowledgeCatalog? = null
    private var articles: List<KnowledgeArticle> = emptyList()

    @Synchronized fun sorted(catalog: KnowledgeCatalog): List<KnowledgeArticle> {
        if (catalog === source) return articles
        val order = compareBy<KnowledgeArticle> { it.category.ordinal }
            .thenBy { it.title.lowercase(Locale.ROOT).replace('ё', 'е') }.thenBy { it.id }
        articles = catalog.articles.sortedWith(order)
        source = catalog
        return articles
    }
}
