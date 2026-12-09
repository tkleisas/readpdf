package com.tkleisas.readpdf.core.pdf.document

import com.tkleisas.readpdf.core.pdf.geometry.PageRect

/** One search hit on a page, with one or more highlight rectangles in PDF points. */
data class TextMatch(
    val bounds: List<PageRect>,
    val textStartIndex: Int = 0,
)

/** Selected text on one page and the geometry needed to draw selection highlights. */
data class TextSelection(
    val text: String,
    val bounds: List<PageRect>,
)
