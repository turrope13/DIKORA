package ru.dikora.app.data.knowledge

import java.util.Locale

enum class KnowledgeCategory(val label: String) {
    FISH("Рыбы"), BIRDS("Птицы"), MAMMALS("Звери"), PLANTS("Растения"), TRACKS("Следы и признаки"),
    GEAR("Снаряжение"), GUIDES("Практические руководства"), SEASONAL("Сезонный календарь"),
    SAFETY("Безопасность"), REGULATIONS("Правила охоты и рыбалки")
}

enum class KnowledgeSourceStatus(val label: String) {
    REFERENCE("Справочный материал · не подтверждён как проверенный"),
    NEEDS_VERIFICATION("Требует проверки"),
    PARTIALLY_VERIFIED("Проверен частично"),
    VERIFIED("Проверен по указанным источникам"),
    OUTDATED("Устарел · требуется актуализация"),
    WITHDRAWN("Снят с публикации")
}

enum class KnowledgeMaterialType(val label: String) {
    SPECIES_PROFILE("Профиль вида"),
    IDENTIFICATION_GUIDE("Определение и признаки"),
    GEAR_GUIDE("Снаряжение"),
    PRACTICAL_GUIDE("Практическое руководство"),
    SEASONAL_OVERVIEW("Сезонный обзор"),
    SAFETY_GUIDE("Безопасность"),
    REGULATORY_GUIDE("Правила и законодательство")
}

/** A presentation classification derived from the existing V1 category; no catalog data is invented. */
fun KnowledgeCategory.materialType(): KnowledgeMaterialType = when (this) {
    KnowledgeCategory.FISH, KnowledgeCategory.BIRDS, KnowledgeCategory.MAMMALS, KnowledgeCategory.PLANTS -> KnowledgeMaterialType.SPECIES_PROFILE
    KnowledgeCategory.TRACKS -> KnowledgeMaterialType.IDENTIFICATION_GUIDE
    KnowledgeCategory.GEAR -> KnowledgeMaterialType.GEAR_GUIDE
    KnowledgeCategory.GUIDES -> KnowledgeMaterialType.PRACTICAL_GUIDE
    KnowledgeCategory.SEASONAL -> KnowledgeMaterialType.SEASONAL_OVERVIEW
    KnowledgeCategory.SAFETY -> KnowledgeMaterialType.SAFETY_GUIDE
    KnowledgeCategory.REGULATIONS -> KnowledgeMaterialType.REGULATORY_GUIDE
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
    offlineOnly: Boolean = false,
    materialType: KnowledgeMaterialType? = null,
    regionQuery: String = "",
    seasonQuery: String = "",
    sourceStatus: KnowledgeSourceStatus? = null
): List<KnowledgeEntry> {
    val normalized = query.trim().lowercase(Locale.ROOT)
    val normalizedRegion = regionQuery.trim().lowercase(Locale.ROOT)
    val normalizedSeason = seasonQuery.trim().lowercase(Locale.ROOT)
    return entries.asSequence()
        .filter { category == null || it.article.category == category }
        .filter { materialType == null || it.article.category.materialType() == materialType }
        .filter { sourceStatus == null || it.article.sourceStatus == sourceStatus }
        .filter { !favoritesOnly || it.personal.isFavorite }
        .filter { !offlineOnly || it.personal.isSavedOffline }
        .filter { entry -> normalizedRegion.isBlank() || entry.article.regionalNotes.lowercase(Locale.ROOT).contains(normalizedRegion) }
        .filter { entry -> normalizedSeason.isBlank() || entry.article.seasonalNotes.lowercase(Locale.ROOT).contains(normalizedSeason) }
        .filter { entry ->
            normalized.isBlank() || listOf(
                entry.article.id, entry.article.title, entry.article.category.label,
                entry.article.category.materialType().label, entry.article.summary, entry.article.body,
                entry.article.regionalNotes, entry.article.seasonalNotes, entry.article.sourceTitle,
                entry.article.sourceUrl.orEmpty(), entry.article.sourceStatus.label, entry.personal.note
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
