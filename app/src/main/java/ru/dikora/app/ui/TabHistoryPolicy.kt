package ru.dikora.app.ui

internal data class TabBackStep(val destination: String, val remaining: List<String>)

/** An overlay opened from a search result closes before the root returns to search. */
internal fun shouldReturnToSearchFromRoot(returnPending: Boolean, childOverlayOpen: Boolean): Boolean =
    returnPending && !childOverlayOpen

/** Bounded, unique history for root tabs. Contextual returns unwind rather than push. */
internal class TabHistoryPolicy(private val allowed: Set<String>, private val home: String) {
    init { require(home in allowed) }

    fun normalize(history: List<String>, current: String): List<String> =
        history.asReversed().filter { it in allowed && it != current }.distinct().asReversed()

    fun select(history: List<String>, current: String, destination: String): List<String> {
        val valid = normalize(history, current)
        if (destination == current || destination !in allowed) return valid
        return normalize(valid + current, destination)
    }

    fun returnTo(history: List<String>, current: String, destination: String): List<String> {
        val valid = normalize(history, current)
        if (destination == current || destination !in allowed) return valid
        val index = valid.lastIndexOf(destination)
        return if (index >= 0) valid.take(index) else valid
    }

    fun back(history: List<String>, current: String): TabBackStep {
        val valid = normalize(history, current)
        return TabBackStep(valid.lastOrNull() ?: home, valid.dropLast(1))
    }
}
