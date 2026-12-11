package ru.dikora.app.data.ai

import ru.dikora.app.data.knowledge.KnowledgeSourceStatus
import java.util.Locale

/**
 * Domain-specific synonym dictionary for outdoor, fishing, hunting, and expedition concepts.
 */
object AiSynonymDict {
    private val CLUSTERS: List<Set<String>> = listOf(
        setOf("рыбалка", "рыбачить", "ужение", "рыбная ловля", "рыба", "рыбка", "клев"),
        setOf("спиннинг", "удилище", "удочка", "фидер", "снасть", "палка", "бланк", "нахлыст"),
        setOf("катушка", "мясорубка", "мультипликатор", "инерционка", "безынерционка"),
        setOf("приманка", "блесна", "воблер", "резина", "джиг", "вертушка", "колебалка", "виброхвост", "силикон", "твистер"),
        setOf("леска", "шнур", "плетенка", "флюорокарбон", "мононить", "поводок"),
        setOf("крючок", "офсетник", "тройник", "двойник", "джигголовка"),
        setOf("лодка", "моторка", "пвх", "байдарка", "катер", "ялик", "весла"),
        setOf("эхолот", "картплоттер", "навигатор", "gps", "сонар", "глубиномер"),
        setOf("охота", "охотиться", "добыча", "промысел", "дичь", "зверь"),
        setOf("ружье", "оружие", "карабин", "патроны", "дробь", "картечь", "пуля", "калибр"),
        setOf("палатка", "тент", "шатер", "бивуак", "лагерь", "стоянка", "костер"),
        setOf("спальник", "спальный мешок", "коврик", "пенка", "каремат", "самонадувайка"),
        setOf("снаряжение", "экипировка", "инвентарь", "вещи", "комплект", "багаж", "шмот"),
        setOf("рюкзак", "ранец", "сидор", "гермомешок", "баул"),
        setOf("горелка", "примус", "котелок", "посуда", "газ", "термос", "костровая посуда"),
        setOf("одежда", "термобелье", "слои", "куртка", "штормовка", "мембрана", "флис", "вейдерсы", "забродники", "сапоги"),
        setOf("место", "точка", "локация", "водоем", "озеро", "река", "залив", "пруд", "губа", "протока", "урочище"),
        setOf("погода", "метео", "прогноз", "ветер", "осадки", "дождь", "давление", "температура", "мороз", "жара", "туман"),
        setOf("безопасность", "аптечка", "помощь", "спасение", "чс", "сигнал", "спасательный жилет", "компас")
    )

    private val SYNONYM_MAP: Map<String, Set<String>> by lazy {
        val map = mutableMapOf<String, MutableSet<String>>()
        for (cluster in CLUSTERS) {
            val stemmedCluster = cluster.map { AiRussianStemmer.stem(it) }.toSet()
            for (term in cluster) {
                val stem = AiRussianStemmer.stem(term)
                val set = map.getOrPut(stem) { mutableSetOf() }
                set.addAll(stemmedCluster)
                set.addAll(cluster)
            }
        }
        map
    }

    /** Returns all related synonym stems and words for a given raw or stemmed token. */
    fun expand(token: String): Set<String> {
        val stem = AiRussianStemmer.stem(token)
        val expanded = SYNONYM_MAP[stem] ?: emptySet()
        return (expanded + stem + token).filter { it.isNotBlank() }.toSet()
    }
}

/**
 * Typo tolerance utility using Levenshtein distance.
 */
object AiFuzzyMatcher {
    fun distance(s1: String, s2: String): Int {
        val shorter = if (s1.length <= s2.length) s1 else s2
        val longer = if (s1.length <= s2.length) s2 else s1
        var previous = IntArray(shorter.length + 1) { it }
        var current = IntArray(shorter.length + 1)
        for (i in 1..longer.length) {
            current[0] = i
            for (j in 1..shorter.length) {
                val cost = if (longer[i - 1] == shorter[j - 1]) 0 else 1
                current[j] = minOf(previous[j] + 1, current[j - 1] + 1, previous[j - 1] + cost)
            }
            val swap = previous
            previous = current
            current = swap
        }
        return previous[shorter.length]
    }

    /**
     * Checks if target is close enough to query token (tolerance: 1 for length 4..6, 2 for length >= 7).
     */
    fun matchesFuzzy(queryToken: String, targetToken: String): Boolean {
        if (queryToken == targetToken) return true
        val maxDist = when {
            queryToken.length < 4 -> 0
            queryToken.length in 4..6 -> 1
            else -> 2
        }
        if (Math.abs(queryToken.length - targetToken.length) > maxDist) return false
        return distance(queryToken, targetToken) <= maxDist
    }
}

data class ScoredRecord(
    val record: AiLocalRecord,
    val score: Float,
    val matchReasons: List<String>
)

/**
 * Multi-Domain Unified Search Engine with Porter Stemming, Synonym Expansion, and Fuzzy Matching.
 */
class MultiDomainSearchEngine {

    fun search(
        query: String,
        records: List<AiLocalRecord>,
        seasonConstraint: String? = null,
        regionConstraint: String? = null,
        minScoreThreshold: Float = 1.0f,
        userProfile: AiUserProfile? = null,
        feedbackProfile: AiFeedbackProfile? = null
    ): List<ScoredRecord> {
        val tokenSeparator = Regex("[^\\p{L}\\p{N}]+")
        val cleanQuery = query.lowercase(Locale.ROOT).replace('ё', 'е').trim()
        val tokens = cleanQuery.split(tokenSeparator)
            .filter { it.length >= 2 }
            .distinct()

        if (tokens.isEmpty()) return emptyList()
        val regionTerm = regionConstraint.orEmpty().lowercase(Locale.ROOT).replace('ё', 'е').trim()

        // Stem tokens & expand with domain synonyms
        val tokenStems = tokens.map { AiRussianStemmer.stem(it) }
        val expandedStems = tokens.flatMap { AiSynonymDict.expand(it) }.map { AiRussianStemmer.stem(it) }.distinct()

        val results = mutableListOf<ScoredRecord>()

        for (record in records) {
            if (record.module == AiModule.KNOWLEDGE && (record.fields["archived"] == "true" ||
                    record.fields["status"] == KnowledgeSourceStatus.WITHDRAWN.label)) continue
            var score = 0.0f
            val reasons = mutableListOf<String>()

            val normTitle = record.title.lowercase(Locale.ROOT).replace('ё', 'е')
            val normBody = record.body.lowercase(Locale.ROOT).replace('ё', 'е')
            val titleTokens = normTitle.split(tokenSeparator).filter { it.length >= 2 }
            val titleStems = titleTokens.mapTo(hashSetOf()) { AiRussianStemmer.stem(it) }
            val titleWords = titleTokens.toHashSet()
            val bodyTokens = normBody.split(tokenSeparator).filter { it.length >= 2 }
            val bodyStems = bodyTokens.mapTo(hashSetOf()) { AiRussianStemmer.stem(it) }
            val bodyWords = bodyTokens.toHashSet()

            // 1. Direct and Stemmed Title Match
            for (token in tokens) {
                if (token in titleWords) {
                    score += 8.0f
                    reasons += "Заголовок содержит '$token'"
                }
            }
            for (stem in tokenStems) {
                if (titleStems.contains(stem)) {
                    score += 5.0f
                    reasons += "Корень в заголовке '$stem'"
                }
            }

            // 2. Direct and Stemmed Body Match
            for (token in tokens) {
                if (token in bodyWords) {
                    score += 3.0f
                }
            }
            for (stem in tokenStems) {
                if (bodyStems.contains(stem)) {
                    score += 2.0f
                }
            }

            // 3. Synonym & Fuzzy Match
            for (synStem in expandedStems) {
                if (titleStems.contains(synStem)) {
                    score += 3.0f
                    reasons += "Синоним в заголовке '$synStem'"
                } else if (bodyStems.contains(synStem)) {
                    score += 1.5f
                }
            }

            // 4. Fuzzy typo match in title
            for (token in tokens) {
                for (targetToken in titleTokens) {
                    if (AiFuzzyMatcher.matchesFuzzy(token, targetToken)) {
                        score += 3.0f
                        reasons += "Близкое совпадение: '$token' ~ '$targetToken'"
                        break
                    }
                }
            }

            // 5. Category and Meta Fields Match
            record.fields.forEach { (key, value) ->
                val normVal = value.lowercase(Locale.ROOT).replace('ё', 'е')
                val fieldStems = normVal.split(tokenSeparator).mapTo(hashSetOf()) { AiRussianStemmer.stem(it) }
                for (stem in tokenStems) {
                    if (stem in fieldStems) {
                        score += 2.0f
                        reasons += "$key: совпадение '$stem'"
                    }
                }
            }

            // Ranking boosts must not introduce records without a query match.
            if (score <= 0f) continue

            // Region text is a relevance hint, never a proof of presence.
            // A boost cannot introduce an otherwise unmatched record.
            if (regionTerm.isNotBlank() && sequenceOf(record.fields["regional"], record.fields["regions"])
                    .filterNotNull().any { it.lowercase(Locale.ROOT).replace('ё', 'е').contains(regionTerm) }) {
                score += 2.0f
                reasons += "Совпадение текста региона"
            }

            // 6. Seasonality Boost
            if (seasonConstraint != null) {
                val seasonalText = (record.fields["seasonal"] ?: "") + " " + record.body
                if (seasonalText.contains(seasonConstraint, ignoreCase = true)) {
                    score += 4.0f
                    reasons += "Сезонное совпадение ($seasonConstraint)"
                }
            }

            // 7. Verified Knowledge Boost
            if (record.module == AiModule.KNOWLEDGE) {
                if (record.fields["status"] == KnowledgeSourceStatus.VERIFIED.label) {
                    score += 1.5f
                } else if (record.fields["status"] in setOf(KnowledgeSourceStatus.NEEDS_VERIFICATION.label, KnowledgeSourceStatus.OUTDATED.label)) {
                    score -= 0.5f // Slight penalty for unverified
                }
            }

            // 8. User favorite boost for MAP and GEAR
            if (record.fields["favorite"] == "true") {
                score += 2.0f
                reasons += "В избранном"
            }

            // 9. Personal Profile Match Boost
            if (userProfile != null && userProfile.isProfileEnabled) {
                userProfile.favoriteSpecies.forEach { fav ->
                    val normFav = fav.lowercase(Locale.ROOT).replace('ё', 'е').trim()
                    if (normFav.isNotBlank() && (normTitle.contains(normFav) || normBody.contains(normFav))) {
                        score += 3.5f
                        reasons += "Избранный вид профиля: $fav"
                    }
                }
                userProfile.preferredGearCategories.forEach { pgc ->
                    val normPgc = pgc.lowercase(Locale.ROOT).replace('ё', 'е').trim()
                    if (normPgc.isNotBlank() && (normTitle.contains(normPgc) || normBody.contains(normPgc))) {
                        score += 2.5f
                        reasons += "Предпочитаемое снаряжение: $pgc"
                    }
                }
            }

            // 10. Adaptive Feedback Multiplier
            if (feedbackProfile != null) {
                var maxMultiplier = 1.0f
                val candidateTokens = (tokens + titleTokens).distinct()
                candidateTokens.forEach { tok ->
                    val m = feedbackProfile.topicMultiplier(tok)
                    if (Math.abs(m - 1.0f) > Math.abs(maxMultiplier - 1.0f)) {
                        maxMultiplier = m
                    }
                }
                if (maxMultiplier != 1.0f) {
                    score *= maxMultiplier
                    if (maxMultiplier > 1.0f) {
                        reasons += "Повышено на основе ваших оценок (+${((maxMultiplier - 1.0f) * 100).toInt()}%)"
                    } else if (maxMultiplier < 1.0f) {
                        reasons += "Понижено на основе ваших оценок"
                    }
                }
            }

            if (score >= minScoreThreshold) {
                results.add(ScoredRecord(record, score, reasons.distinct()))
            }
        }

        return results.sortedWith(
            compareByDescending<ScoredRecord> { it.score }
                .thenByDescending { it.record.date ?: 0L }
                .thenBy { it.record.module.ordinal }.thenBy { it.record.id }
        )
    }
}
