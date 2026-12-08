package ru.dikora.app.data.ai

import java.util.Locale

/**
 * Deterministic Russian Stemmer based on Martin Porter's Snowball algorithm for Russian.
 *
 * It extracts morphological stems by sequentially stripping grammatical endings
 * (reflexive, adjectival, verbal, noun, superlative, and derivational suffixes)
 * without external dictionaries or heavy dependencies.
 *
 * Complies with DIKORA offline and zero-budget principles.
 */
object AiRussianStemmer {
    private val VOWELS = setOf('а', 'е', 'и', 'о', 'у', 'ы', 'э', 'ю', 'я')

    private val PERFECTIVE_GERUND_GROUP1 = listOf("в", "вши", "вшись")
    private val PERFECTIVE_GERUND_GROUP2 = listOf("ив", "ивши", "ившись", "ыв", "ывши", "ывшись")

    private val ADJECTIVE = listOf(
        "ее", "ие", "ые", "ое", "ими", "ыми", "ей", "ий", "ый", "ой",
        "ем", "им", "ым", "ом", "его", "ого", "ему", "ому", "их", "ых",
        "ую", "юю", "ая", "яя", "ою", "ею"
    )

    private val PARTICIPLE_GROUP1 = listOf("ем", "нн", "вш", "ющ", "щ")
    private val PARTICIPLE_GROUP2 = listOf("ивш", "ывш", "ующ")

    private val REFLEXIVE = listOf("ся", "сь")

    private val VERB_GROUP1 = listOf(
        "ла", "лась", "ли", "лись", "ло", "лось", "ло", "ем", "нно",
        "ли", "й", "йте", "йся", "йтесь"
    )
    private val VERB_GROUP2 = listOf(
        "ила", "ило", "или", "илось", "ились", "им", "ите", "ишь",
        "ейте", "уйте", "ил", "ил", "ел", "ела", "ело", "ели", "елось",
        "елись", "ен", "ена", "ено", "ены", "ят", "ит", "ат"
    )

    private val NOUN = listOf(
        "иях", "иям", "иями", "ях", "ям", "ями", "ах", "ам", "ами",
        "ов", "ев", "ей", "ия", "ье", "ие", "е", "о", "у", "а", "ы",
        "и", "й", "ь", "я", "ю", "ем", "ом", "ой", "ей"
    )

    private val SUPERLATIVE = listOf("ейш", "ейше")
    private val DERIVATIONAL = listOf("ост", "ость")

    /**
     * Normalizes and stems a single Russian token.
     */
    fun stem(rawToken: String): String {
        val word = rawToken.lowercase(Locale.ROOT).replace('ё', 'е').trim()
        if (word.length < 3) return word

        // 1. Find RV (region after first vowel)
        val firstVowelIndex = word.indexOfFirst { it in VOWELS }
        if (firstVowelIndex == -1 || firstVowelIndex == word.length - 1) return word
        val rvIndex = firstVowelIndex + 1

        var rv = word.substring(rvIndex)
        val prefix = word.substring(0, rvIndex)

        // Step 1: Remove perfective gerund, reflexive, adjective, verb, noun
        val afterStep1 = step1(rv)
        rv = afterStep1

        // Step 2: Remove trailing 'и'
        if (rv.endsWith("и")) {
            rv = rv.substring(0, rv.length - 1)
        }

        // Step 3: Derivational
        rv = step3(rv)

        // Step 4: Superlative, double 'н', soft sign 'ь'
        rv = step4(rv)

        return prefix + rv
    }

    private fun step1(rv: String): String {
        // Try perfective gerund
        for (suffix in PERFECTIVE_GERUND_GROUP2) {
            if (rv.endsWith(suffix)) {
                return rv.substring(0, rv.length - suffix.length)
            }
        }
        for (suffix in PERFECTIVE_GERUND_GROUP1) {
            if (rv.endsWith(suffix) && rv.length > suffix.length) {
                val prev = rv[rv.length - suffix.length - 1]
                if (prev == 'а' || prev == 'я') {
                    return rv.substring(0, rv.length - suffix.length)
                }
            }
        }

        // Try reflexive
        var current = rv
        for (suffix in REFLEXIVE) {
            if (current.endsWith(suffix)) {
                current = current.substring(0, current.length - suffix.length)
                break
            }
        }

        // Try adjective / participle
        for (suffix in ADJECTIVE) {
            if (current.endsWith(suffix)) {
                var withoutAdj = current.substring(0, current.length - suffix.length)
                // Check participle
                for (pSuffix in PARTICIPLE_GROUP2) {
                    if (withoutAdj.endsWith(pSuffix)) {
                        return withoutAdj.substring(0, withoutAdj.length - pSuffix.length)
                    }
                }
                for (pSuffix in PARTICIPLE_GROUP1) {
                    if (withoutAdj.endsWith(pSuffix) && withoutAdj.length > pSuffix.length) {
                        val prev = withoutAdj[withoutAdj.length - pSuffix.length - 1]
                        if (prev == 'а' || prev == 'я') {
                            return withoutAdj.substring(0, withoutAdj.length - pSuffix.length)
                        }
                    }
                }
                return withoutAdj
            }
        }

        // Try verb
        for (suffix in VERB_GROUP2) {
            if (current.endsWith(suffix)) {
                return current.substring(0, current.length - suffix.length)
            }
        }
        for (suffix in VERB_GROUP1) {
            if (current.endsWith(suffix) && current.length > suffix.length) {
                val prev = current[current.length - suffix.length - 1]
                if (prev == 'а' || prev == 'я') {
                    return current.substring(0, current.length - suffix.length)
                }
            }
        }

        // Try noun
        for (suffix in NOUN) {
            if (current.endsWith(suffix)) {
                return current.substring(0, current.length - suffix.length)
            }
        }

        return current
    }

    private fun step3(rv: String): String {
        for (suffix in DERIVATIONAL) {
            if (rv.endsWith(suffix)) {
                return rv.substring(0, rv.length - suffix.length)
            }
        }
        return rv
    }

    private fun step4(rv: String): String {
        var current = rv
        for (suffix in SUPERLATIVE) {
            if (current.endsWith(suffix)) {
                current = current.substring(0, current.length - suffix.length)
                break
            }
        }
        if (current.endsWith("нн")) {
            current = current.substring(0, current.length - 1)
        }
        if (current.endsWith("ь")) {
            current = current.substring(0, current.length - 1)
        }
        return current
    }
}
