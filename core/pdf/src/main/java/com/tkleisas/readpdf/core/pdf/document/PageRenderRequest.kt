package com.tkleisas.readpdf.core.pdf.document

import com.tkleisas.readpdf.core.pdf.geometry.PageRect

enum class RenderMode {
    DISPLAY,
    PRINT,
}

/**
 * A request for a rendered region of one PDF page.
 *
 * [sourceRect] is expressed in PDF points and is null for the whole page.
 * [targetWidthPx] and [targetHeightPx] describe the output bitmap dimensions.
 * A non-null source rect is how high-zoom tile rendering avoids allocating a
 * full-page bitmap at magnified resolution.
 */
data class PageRenderRequest(
    val pageIndex: Int,
    val targetWidthPx: Int,
    val targetHeightPx: Int,
    val sourceRect: PageRect? = null,
    val renderMode: RenderMode = RenderMode.DISPLAY,
) {
    init {
        require(pageIndex >= 0) { "pageIndex must be non-negative, was $pageIndex" }
        require(targetWidthPx > 0) { "targetWidthPx must be positive, was $targetWidthPx" }
        require(targetHeightPx > 0) { "targetHeightPx must be positive, was $targetHeightPx" }
        require(sourceRect == null || sourceRect.width > 0f) { "sourceRect width must be positive" }
        require(sourceRect == null || sourceRect.height > 0f) { "sourceRect height must be positive" }
    }
}
