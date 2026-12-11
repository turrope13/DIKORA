package ru.dikora.app.data.community

/** Only explicitly authored title and body are included; no linked records or media. */
fun communityTextShare(draft: CommunityDraft): String? {
    val title = draft.title.trim()
    val body = draft.body.trim()
    if (title.isEmpty() || body.isEmpty()) return null
    return "$title\n\n$body"
}

enum class ShareTextWarning { COORDINATES, CONTACT, LINK }

internal val communityCoordinatePattern = Regex("(?<!\\d)[+-]?\\d{1,3}[.,]\\d{2,}\\s*[,;/ ]\\s*[+-]?\\d{1,3}[.,]\\d{2,}(?!\\d)")
private val phone = Regex("(?<!\\w)\\+?\\d[\\d ().-]{7,}\\d(?!\\w)")
private val email = Regex("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")
private val link = Regex("(?i)\\b(?:https?://|www\\.)")

internal fun communityDraftContainsCoordinates(draft: CommunityDraft): Boolean =
    communityCoordinatePattern.containsMatchIn(listOf(draft.title, draft.body, draft.tags.joinToString(" "), draft.region).joinToString(" "))

/** Heuristic warnings only, not a guarantee of anonymization. */
fun communityShareWarnings(text: String): Set<ShareTextWarning> = buildSet {
    if (communityCoordinatePattern.containsMatchIn(text)) add(ShareTextWarning.COORDINATES)
    if (phone.containsMatchIn(text) || email.containsMatchIn(text)) add(ShareTextWarning.CONTACT)
    if (link.containsMatchIn(text)) add(ShareTextWarning.LINK)
}
