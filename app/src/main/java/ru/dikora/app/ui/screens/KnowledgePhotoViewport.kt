package ru.dikora.app.ui.screens

/** Reject invalid gesture values and bound scaling to the supported interval. */
internal fun boundedKnowledgePhotoZoom(current: Float, change: Float): Float {
    val safeCurrent = current.takeIf { it.isFinite() && it in 1f..4f } ?: 1f
    if (!change.isFinite() || change <= 0f) return safeCurrent
    return (safeCurrent * change).coerceIn(1f, 4f)
}

/** A conservative viewport bound; exact letterboxed bitmap bounds are not assumed. */
internal fun boundedKnowledgePhotoPan(offset: Float, viewportPx: Int, zoom: Float): Float {
    if (!offset.isFinite() || viewportPx <= 0 || !zoom.isFinite() || zoom <= 1f) return 0f
    val limit = viewportPx.toFloat() * (zoom.coerceAtMost(4f) - 1f) / 2f
    return offset.coerceIn(-limit, limit)
}
