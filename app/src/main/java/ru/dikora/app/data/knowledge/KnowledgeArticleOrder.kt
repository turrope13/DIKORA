package ru.dikora.app.data.knowledge

import java.util.Locale

/** Reuse the order of the already parsed immutable catalog; never cache personal entries. */
internal class KnowledgeArticleOrder {
    private var source: KnowledgeCatalog? = null
    private var articles: List<KnowledgeArticle> = emptyList()

    @Synchronized fun sorted(catalog: KnowledgeCatalog): List<KnowledgeArticle> {
        if (catalog === source) return articles
        data class Ordered(val article: KnowledgeArticle, val titleKey: String)
        // Normalize once per article on cache miss, not once per comparator invocation.
        articles = catalog.articles.map { article ->
            Ordered(article, article.title.lowercase(Locale.ROOT).replace('ё', 'е'))
        }.sortedWith(compareBy<Ordered> { it.article.category.ordinal }
            .thenBy { it.titleKey }.thenBy { it.article.id }).map { it.article }
        source = catalog
        return articles
    }
}
