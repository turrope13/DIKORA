package ru.dikora.app.data.knowledge

import java.util.Locale
import java.util.PriorityQueue
import java.text.Normalizer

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
    fun normalize(text: String) = Normalizer.normalize(text, Normalizer.Form.NFC)
        .lowercase(Locale.ROOT).replace('ё', 'е')
        .replace(separators, " ").trim()
    val traits = observations.splitToSequence(',', ';', '\n').map(String::trim)
        .map { checkCancellation(); it to normalize(it) }
        .filter { it.second.isNotEmpty() }.distinctBy { it.second }.take(12)
        .map { (raw, normalized) -> raw to " $normalized " }.toList()
    if (traits.isEmpty()) return emptyList()
    val candidateOrdering = compareByDescending<KnowledgeCandidate> { it.matchedTraits.size }
        .thenByDescending { it.regionRecorded }.thenBy { it.entry.article.id }
    // Only the best 30 candidates are retained, rather than sorting every match.
    // Use encounter order as the final tie-break to preserve the old stable sort.
    data class Ranked(val candidate: KnowledgeCandidate, val ordinal: Int)
    val ordering = Comparator<Ranked> { left, right ->
        checkCancellation()
        val compared = candidateOrdering.compare(left.candidate, right.candidate)
        if (compared != 0) compared else left.ordinal.compareTo(right.ordinal)
    }
    val best = PriorityQueue<Ranked>(30, ordering.reversed())
    for ((ordinal, entry) in entries.withIndex()) {
        checkCancellation()
        val article = entry.article
        if (article.isArchived || article.sourceStatus == KnowledgeSourceStatus.WITHDRAWN ||
            article.category.materialType() != KnowledgeMaterialType.SPECIES_PROFILE ||
            (category != null && article.category != category)) continue
        val fields = listOf(article.summary, article.body, article.seasonalNotes).map {
            checkCancellation()
            " ${normalize(it)} "
        }
        val (matches, unknown) = traits.partition { (_, phrase) ->
            checkCancellation()
            fields.any { phrase in it }
        }
        if (matches.isEmpty()) continue
        val ranked = Ranked(KnowledgeCandidate(entry, matches.map { it.first }, unknown.map { it.first },
            region != null && region in article.regions), ordinal)
        if (best.size < 30) best.add(ranked)
        else if (ordering.compare(ranked, best.peek()) < 0) {
            best.poll()
            best.add(ranked)
        }
    }
    checkCancellation()
    return best.sortedWith(ordering).map { it.candidate }
}
