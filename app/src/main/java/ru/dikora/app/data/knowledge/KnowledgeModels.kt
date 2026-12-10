package ru.dikora.app.data.knowledge

import java.util.Locale

enum class KnowledgeCategory(val label: String) {
    FISH("Рыбы"), BIRDS("Птицы"), MAMMALS("Звери"), PLANTS("Растения"), TRACKS("Следы и признаки"),
    GEAR("Снаряжение"), GUIDES("Практические руководства"), SEASONAL("Сезонный календарь"),
    SAFETY("Безопасность"), REGULATIONS("Правила охоты и рыбалки"), FUNGI("Грибы"), INSECTS("Насекомые"), ARACHNIDS("Паукообразные"), AMPHIBIANS("Земноводные"), REPTILES("Пресмыкающиеся")
}

enum class KnowledgeRegion(val label: String) {
    NORTHWEST("Северо-Запад России"), CENTRAL("Центральная Россия"), EUROPEAN_NORTH("Европейский Север"),
    VOLGA("Поволжье"), SOUTH("Юг России"), NORTH_CAUCASUS("Северный Кавказ"), URALS("Урал"),
    WEST_SIBERIA("Западная Сибирь"), EAST_SIBERIA("Восточная Сибирь"), ALTAI("Алтай"),
    SAYAN("Саяны"), TRANSBAIKAL("Забайкалье"), YAKUTIA("Якутия"), FAR_EAST("Дальний Восток"),
    PRIMORYE("Приморье"), AMUR("Приамурье"), SAKHALIN("Сахалин"), KAMCHATKA("Камчатка"),
    CHUKOTKA("Чукотка"), ARCTIC("Арктические территории")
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
    KnowledgeCategory.FISH, KnowledgeCategory.BIRDS, KnowledgeCategory.MAMMALS, KnowledgeCategory.PLANTS, KnowledgeCategory.FUNGI, KnowledgeCategory.INSECTS, KnowledgeCategory.ARACHNIDS, KnowledgeCategory.AMPHIBIANS, KnowledgeCategory.REPTILES -> KnowledgeMaterialType.SPECIES_PROFILE
    KnowledgeCategory.TRACKS -> KnowledgeMaterialType.IDENTIFICATION_GUIDE
    KnowledgeCategory.GEAR -> KnowledgeMaterialType.GEAR_GUIDE
    KnowledgeCategory.GUIDES -> KnowledgeMaterialType.PRACTICAL_GUIDE
    KnowledgeCategory.SEASONAL -> KnowledgeMaterialType.SEASONAL_OVERVIEW
    KnowledgeCategory.SAFETY -> KnowledgeMaterialType.SAFETY_GUIDE
    KnowledgeCategory.REGULATIONS -> KnowledgeMaterialType.REGULATORY_GUIDE
}

enum class KnowledgeEvidenceKind(val label: String) {
    TAXONOMY("Таксономия"), RUSSIAN_OCCURRENCES("Записи присутствия в России")
}

data class KnowledgeEvidence(val kind: KnowledgeEvidenceKind, val checkedOn: String, val sourceUrl: String)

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
    val isArchived: Boolean = false,
    val regions: Set<KnowledgeRegion> = emptySet(),
    val scientificName: String? = null,
    val evidence: List<KnowledgeEvidence> = emptyList(),
    val subjects: Set<String> = emptySet()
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
        val catalogWarning: String? = null,
        /** Raw personal rows from the same read as entries, including retired article IDs. */
        val personalRecords: List<KnowledgePersonalRecord> = emptyList()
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
    sourceStatus: KnowledgeSourceStatus? = null,
    region: KnowledgeRegion? = null,
    withPhoto: Boolean = false,
    checkCancellation: () -> Unit = {}
): List<KnowledgeEntry> {
    val spaces = Regex("[\\s\\p{Z}]+")
    fun normalize(value: String) = value.lowercase(Locale.ROOT).replace('ё', 'е').replace(spaces, " ").trim()
    val normalized = normalize(query)
    val terms = normalized.split(Regex("\\s+")).filter { it.isNotBlank() }.distinct()
    val normalizedRegion = normalize(regionQuery)
    val normalizedSeason = normalize(seasonQuery)
    data class Ranked(val entry: KnowledgeEntry, val normalizedTitle: String, val score: Int)
    fun score(entry: KnowledgeEntry, title: String): Int {
        val article = entry.article
        if (!terms.all { title.contains(it) }) {
            val fields = buildList {
                addAll(listOf(article.id, article.category.label, article.category.materialType().label,
                    article.scientificName.orEmpty(), article.summary, article.body, article.regionalNotes, article.seasonalNotes,
                    article.sourceTitle, article.sourceUrl.orEmpty(), article.sourceStatus.label, entry.personal.note))
                addAll(article.subjects)
                if (!article.isArchived) addAll(article.regions.map { it.label })
            }.map(::normalize)
            if (!terms.all { term -> title.contains(term) || fields.any { it.contains(term) } }) return -1
        }
        return (if (title == normalized) 1000 else if (title.startsWith(normalized)) 500 else if (title.contains(normalized)) 250 else 0) +
            terms.count { title.contains(it) } * 20
    }
    val ranked = entries.asSequence()
        .onEach { checkCancellation() }
        .filter { region == null || (!it.article.isArchived && region in it.article.regions) }
        .filter { !withPhoto || it.article.imageAssetPath != null }
        .filter { category == null || it.article.category == category }
        .filter { materialType == null || it.article.category.materialType() == materialType }
        .filter { sourceStatus == null || it.article.sourceStatus == sourceStatus }
        .filter { !favoritesOnly || it.personal.isFavorite }
        .filter { !offlineOnly || it.personal.isSavedOffline }
        .filter { normalizedRegion.isBlank() || normalize(it.article.regionalNotes).contains(normalizedRegion) ||
            it.article.subjects.any { subject -> normalize(subject).contains(normalizedRegion) } ||
            (!it.article.isArchived && it.article.regions.any { region -> normalize(region.label).contains(normalizedRegion) }) }
        .filter { normalizedSeason.isBlank() || normalize(it.article.seasonalNotes).contains(normalizedSeason) }
        .map { entry ->
            val title = normalize(entry.article.title)
            Ranked(entry, title, if (terms.isEmpty()) 0 else score(entry, title))
        }
        .filter { it.score >= 0 }
        .toList()
    checkCancellation()
    val ordering = compareByDescending<Ranked> { it.score }
        .thenBy { it.entry.article.category.ordinal }
        .thenBy { it.normalizedTitle }.thenBy { it.entry.article.id }
    return ranked.sortedWith { left, right ->
        checkCancellation()
        ordering.compare(left, right)
    }.map { it.entry }
}

fun recentKnowledge(entries: List<KnowledgeEntry>, limit: Int = 10): List<KnowledgeEntry> =
    entries.asSequence()
        .filter { it.personal.lastViewedAt != null }
        .sortedByDescending { it.personal.lastViewedAt }
        .take(limit.coerceAtLeast(0))
        .toList()

fun toggleKnowledgeComparison(ids: List<String>, articleId: String): List<String> = when {
    articleId in ids -> ids - articleId
    articleId.isBlank() || ids.size >= 4 -> ids
    else -> ids + articleId
}
