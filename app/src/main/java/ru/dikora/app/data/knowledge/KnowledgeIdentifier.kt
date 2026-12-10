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
    // Compare complete lexical tokens, not substrings (e.g. «сом» inside «сомнение»).
    val separators = Regex("[^\\p{L}\\p{N}\\p{M}]+")
    fun normalize(text: String) = text.lowercase(Locale.ROOT).replace('ё', 'е')
        .replace(separators, " ").trim()
    val traits = observations.split(',', ';', '\n').asSequence().map(String::trim)
        .filter { normalize(it).isNotEmpty() }.distinctBy(::normalize).take(12)
        .map { it to " ${normalize(it)} " }.toList()
    if (traits.isEmpty()) return emptyList()
    val candidateOrdering = compareByDescending<KnowledgeCandidate> { it.matchedTraits.size }
        .thenByDescending { it.regionRecorded }.thenBy { it.entry.article.id }
    return entries.asSequence()
        .onEach { checkCancellation() }
        .filter { !it.article.isArchived && it.article.sourceStatus != KnowledgeSourceStatus.WITHDRAWN }
        .filter { it.article.category.materialType() == KnowledgeMaterialType.SPECIES_PROFILE }
        .filter { category == null || it.article.category == category }
        .mapNotNull { entry ->
            val article = entry.article
            val fields = listOf(article.summary, article.body, article.seasonalNotes).map { " ${normalize(it)} " }
            val (matches, unknown) = traits.partition { (_, phrase) -> fields.any { phrase in it } }
            if (matches.isEmpty()) null else KnowledgeCandidate(entry, matches.map { it.first }, unknown.map { it.first },
                region != null && region in article.regions)
        }
        .sortedWith { left, right ->
            checkCancellation()
            candidateOrdering.compare(left, right)
        }
        .take(30)
        .toList()
}
