package ru.dikora.app.ui.theme

/** Prefer readable labels over decorative content on narrow or large-text screens. */
internal fun preferStackedDikoraContent(widthDp: Int, fontScale: Float): Boolean =
    widthDp < 360 || !fontScale.isFinite() || fontScale <= 0f || fontScale >= 1.3f

internal fun showDikoraBannerIllustration(widthDp: Int, fontScale: Float): Boolean =
    widthDp >= 400 && !preferStackedDikoraContent(widthDp, fontScale)

internal fun showDikoraDecorativeHeader(widthDp: Int, fontScale: Float): Boolean =
    !preferStackedDikoraContent(widthDp, fontScale)

internal fun dikoraControlHeightDp(fontScale: Float): Int = when {
    !fontScale.isFinite() || fontScale <= 0f || fontScale >= 2f -> 80
    fontScale >= 1.3f -> 64
    else -> 56
}

internal fun useIconOnlyDikoraNavigation(widthDp: Int, fontScale: Float): Boolean =
    widthDp < 280 || !fontScale.isFinite() || fontScale <= 0f || fontScale >= 2f

/** Width is the actual available content space inside a status card, excluding padding. */
internal fun preferStackedStatusPanel(contentWidthDp: Float, fontScale: Float): Boolean =
    !contentWidthDp.isFinite() || contentWidthDp < 280f ||
        !fontScale.isFinite() || fontScale <= 0f || fontScale >= 1.3f
