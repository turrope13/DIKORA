package ru.dikora.app.data.knowledge

private val wordSeparator = Regex("[^\\p{L}\\p{N}\\p{M}]+")

private fun words(value: String): Set<String> =
    value.split(wordSeparator).filterTo(hashSetOf()) { it.isNotBlank() }

/**
 * Preserve substring recall (including inflected Russian names), but promote exact
 * names, complete words and structured subjects above incidental body/URL matches.
 * This ranks text relevance, not scientific reliability or identification certainty.
 */
internal fun rankKnowledgeText(
    entry: KnowledgeEntry,
    title: String,
    query: String,
    terms: List<String>,
    normalize: (String) -> String,
    checkCancellation: () -> Unit
): Int {
    val article = entry.article
    val scientific = normalize(article.scientificName.orEmpty())
    val titleWords = words(title)
    val scientificWords = words(scientific)
    val subjects = article.subjects.map(normalize)
    val subjectWords = subjects.flatMap { words(it) }.toHashSet()
    // Allocate and normalize long fields only if a term cannot match a structured field.
    val bodyFields by lazy {
        buildList {
            addAll(listOf(article.id, article.category.label, article.category.materialType().label,
                article.summary, article.body, article.regionalNotes, article.seasonalNotes,
                article.sourceTitle, article.sourceUrl.orEmpty(), article.sourceStatus.label,
                entry.personal.note))
            if (!article.isArchived) addAll(article.regions.map { it.label })
        }.map { checkCancellation(); normalize(it) }
    }
    // Do not split long texts into word sets for articles that cannot match.
    fun bodyWeight(term: String): Int {
        var substring = false
        for (field in bodyFields) {
            checkCancellation()
            if (!field.contains(term)) continue
            substring = true
            if (field.splitToSequence(wordSeparator).any { word ->
                    checkCancellation()
                    word == term
                }) return 15
        }
        return if (substring) 5 else -1
    }
    // A phrase boost exceeds all per-term contributions together.
    val phraseScore = when {
        title == query -> 6_000
        scientific == query -> 5_500
        title.startsWith(query) && terms.all { it in titleWords } -> 3_000
        scientific.startsWith(query) && terms.all { it in scientificWords } -> 2_500
        query in subjects -> 2_000
        title.contains(query) -> 700
        scientific.contains(query) -> 600
        else -> 0
    }
    var score = phraseScore
    // Average term relevance keeps scores bounded and exact-phrase priority stable.
    var termScore = 0L
    for (term in terms) {
        checkCancellation()
        val weight = when {
            term in titleWords -> 100
            term in scientificWords -> 90
            term in subjectWords -> 65
            title.contains(term) -> 40
            scientific.contains(term) -> 35
            subjects.any { it.contains(term) } -> 25
            else -> bodyWeight(term)
        }
        if (weight < 0) return -1
        termScore += weight
    }
    if (terms.isNotEmpty()) score += (termScore / terms.size).toInt()
    return score
}
