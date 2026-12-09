package ru.dikora.app.data.knowledge

import java.util.Locale

data class KnowledgeCandidate(
    val entry: KnowledgeEntry,
    val matchedTraits: List<String>,
    val unconfirmedTraits: List<String>,
    val regionRecorded: Boolean
)

fun identifyKnowledgeCandidates(
    entries: List<KnowledgeEntry>,
    observations: String,
    category: KnowledgeCategory?,
    region: KnowledgeRegion?,
    checkCancellation: () -> Unit = {}
): List<KnowledgeCandidate> {
    fun normalize(text: String) = text.lowercase(Locale.ROOT).replace('ё', 'е')
    val originalTraits = observations.split(',', ';').map(String::trim).filter(String::isNotEmpty).take(12)
    val traits = originalTraits.distinctBy(::normalize)
    if (traits.isEmpty()) return emptyList()
    return entries.asSequence()
        .onEach { checkCancellation() }
        .filter { !it.article.isArchived && it.article.sourceStatus != KnowledgeSourceStatus.WITHDRAWN }
        .filter { it.article.category.materialType() == KnowledgeMaterialType.SPECIES_PROFILE }
        .filter { category == null || it.article.category == category }
        .mapNotNull { entry ->
            val article = entry.article
            val description = normalize("${article.summary}\n${article.body}\n${article.seasonalNotes}")
            val (matches, unknown) = traits.partition { normalize(it) in description }
            if (matches.isEmpty()) null else KnowledgeCandidate(entry, matches, unknown, region != null && region in article.regions)
        }
        .sortedWith(compareByDescending<KnowledgeCandidate> { it.matchedTraits.size }
            .thenByDescending { it.regionRecorded }.thenBy { it.entry.article.id })
        .take(30)
        .toList()
}
