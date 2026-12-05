package ru.dikora.app.data.knowledge

import java.util.Locale

enum class KnowledgeCategory(val label: String) {
    FISH("Рыбы"), BIRDS("Птицы"), MAMMALS("Звери"), PLANTS("Растения"), TRACKS("Следы и признаки"),
    GEAR("Снаряжение"), GUIDES("Практические руководства"), SEASONAL("Сезонный календарь"),
    SAFETY("Безопасность"), REGULATIONS("Правила охоты и рыбалки")
}

enum class KnowledgeSourceStatus(val label: String) {
    REFERENCE("Справочный материал; проверь региональные сведения"),
    NEEDS_VERIFICATION("Требует проверки по официальному источнику")
}

data class KnowledgeArticle(
    val id: String,
    val title: String,
    val category: KnowledgeCategory,
    val summary: String,
    val body: String,
    val imageAssetPath: String?,
    val regionalNotes: String,
    val seasonalNotes: String,
    val sourceTitle: String,
    val sourceUrl: String?,
    val sourceStatus: KnowledgeSourceStatus,
    val verifiedAt: Long?,
    val isOfflineAvailable: Boolean,
    val catalogRevision: Int,
    val isArchived: Boolean = false
)

data class KnowledgeCatalog(val revision: Int, val articles: List<KnowledgeArticle>)

data class KnowledgePersonalRecord(
    val articleId: String,
    val isFavorite: Boolean = false,
    val note: String = "",
    val isSavedOffline: Boolean = false,
    val lastViewedAt: Long? = null
)

data class KnowledgeEntry(val article: KnowledgeArticle, val personal: KnowledgePersonalRecord)

sealed interface KnowledgeCatalogLoadResult {
    data class Success(val catalog: KnowledgeCatalog?) : KnowledgeCatalogLoadResult
    data class Failure(val message: String) : KnowledgeCatalogLoadResult
}

sealed interface KnowledgePersonalLoadResult {
    data class Success(val records: List<KnowledgePersonalRecord>) : KnowledgePersonalLoadResult
    data class Failure(val message: String) : KnowledgePersonalLoadResult
}

sealed interface KnowledgeLoadResult {
    data class Success(
        val entries: List<KnowledgeEntry>,
        val catalogRevision: Int,
        val personalWarning: String? = null,
        val catalogWarning: String? = null
    ) : KnowledgeLoadResult
    data class Failure(val message: String) : KnowledgeLoadResult
}

sealed interface KnowledgeWriteResult {
    data object Updated : KnowledgeWriteResult
    data class Failure(val message: String) : KnowledgeWriteResult
}

fun searchKnowledge(
    entries: List<KnowledgeEntry>,
    query: String = "",
    category: KnowledgeCategory? = null,
    favoritesOnly: Boolean = false,
    offlineOnly: Boolean = false
): List<KnowledgeEntry> {
    val normalized = query.trim().lowercase(Locale.ROOT)
    return entries.asSequence()
        .filter { category == null || it.article.category == category }
        .filter { !favoritesOnly || it.personal.isFavorite }
        .filter { !offlineOnly || it.personal.isSavedOffline }
        .filter { entry ->
            normalized.isBlank() || listOf(
                entry.article.title, entry.article.summary, entry.article.body,
                entry.article.regionalNotes, entry.article.seasonalNotes, entry.article.sourceTitle
            ).any { it.lowercase(Locale.ROOT).contains(normalized) }
        }
        .sortedWith(compareBy<KnowledgeEntry> { it.article.category.ordinal }.thenBy { it.article.title.lowercase(Locale.ROOT) })
        .toList()
}

fun recentKnowledge(entries: List<KnowledgeEntry>, limit: Int = 10): List<KnowledgeEntry> =
    entries.asSequence()
        .filter { it.personal.lastViewedAt != null }
        .sortedByDescending { it.personal.lastViewedAt }
        .take(limit.coerceAtLeast(0))
        .toList()
