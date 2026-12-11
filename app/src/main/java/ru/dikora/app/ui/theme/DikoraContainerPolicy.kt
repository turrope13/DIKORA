package ru.dikora.app.ui.theme

/** Actual available width, not the width of the window. */
internal fun stackDikoraSection(widthDp: Float, fontScale: Float): Boolean =
    !widthDp.isFinite() || widthDp < 360f || !fontScale.isFinite() || fontScale <= 0f || fontScale >= 1.3f

internal fun showDikoraContainerIllustration(widthDp: Float, fontScale: Float): Boolean =
    widthDp >= 400f && !stackDikoraSection(widthDp, fontScale)
