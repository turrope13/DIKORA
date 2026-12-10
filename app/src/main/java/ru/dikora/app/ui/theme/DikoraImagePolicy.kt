package ru.dikora.app.ui.theme

/** Bound decoded decorative assets; full-resolution gallery uses its own loader. */
internal fun dikoraImageSampleSize(width: Int, height: Int, maxEdge: Int = 1600): Int {
    if (width <= 0 || height <= 0 || maxEdge <= 0) return 1
    val edge = maxOf(width, height).toLong()
    var sample = 1
    while ((edge + sample - 1) / sample > maxEdge && sample < (1 shl 30)) sample *= 2
    return sample
}
