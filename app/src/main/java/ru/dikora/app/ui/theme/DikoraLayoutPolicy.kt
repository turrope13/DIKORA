package ru.dikora.app.ui.theme

/** Prefer readable labels over decorative content on narrow or large-text screens. */
internal fun preferStackedDikoraContent(widthDp: Int, fontScale: Float): Boolean =
    widthDp < 360 || fontScale >= 1.3f

internal fun showDikoraBannerIllustration(widthDp: Int, fontScale: Float): Boolean =
    widthDp >= 400 && fontScale < 1.3f
