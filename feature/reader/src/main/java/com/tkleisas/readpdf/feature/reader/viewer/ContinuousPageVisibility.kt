package com.tkleisas.readpdf.feature.reader.viewer

internal data class VisiblePageItem(
    val index: Int,
    val offset: Int,
    val size: Int,
)

/**
 * Chooses the page that occupies the most vertical viewport pixels. Using the
 * first visible item alone misreports the current page while a boundary is
 * scrolling through the viewport.
 */
internal fun mostVisiblePage(
    items: List<VisiblePageItem>,
    viewportStart: Int,
    viewportEnd: Int,
    fallback: Int,
): Int {
    if (viewportEnd <= viewportStart) return fallback

    var bestIndex = fallback
    var bestVisible = 0
    items.forEach { item ->
        val visible = minOf(item.offset + item.size, viewportEnd) -
            maxOf(item.offset, viewportStart)
        if (visible > bestVisible) {
            bestVisible = visible
            bestIndex = item.index
        }
    }
    return bestIndex
}
