package com.tkleisas.readpdf.core.pdf.geometry

/** A point in PDF page coordinates, measured from the page's top-left corner in points. */
data class PagePoint(
    val x: Float,
    val y: Float,
)

/** A point in viewport/content coordinates, in pixels. */
data class ContentPoint(
    val x: Float,
    val y: Float,
)

/** A rectangle in PDF page coordinates, in points. */
data class PageRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float
        get() = right - left

    val height: Float
        get() = bottom - top
}

/** A rectangle in viewport/content coordinates, in pixels. */
data class ContentRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float
        get() = right - left

    val height: Float
        get() = bottom - top
}
