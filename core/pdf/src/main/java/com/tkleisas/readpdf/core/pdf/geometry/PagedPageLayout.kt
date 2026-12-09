package com.tkleisas.readpdf.core.pdf.geometry

import kotlin.math.max

/**
 * Layout for one page in a horizontally paged reader. The page is centered when
 * it is smaller than the viewport. Once zoom makes it larger, panning is clamped
 * so the user can reach every edge without exposing empty space around the page.
 */
data class PagedPageLayout(
    val pageSize: PdfPageSize,
    val leftPx: Float,
    val topPx: Float,
    val widthPx: Float,
    val heightPx: Float,
    val transform: PageTransform,
) {
    val rightPx: Float
        get() = leftPx + widthPx

    val bottomPx: Float
        get() = topPx + heightPx

    companion object {
        fun calculate(
            pageSize: PdfPageSize,
            viewportWidthPx: Float,
            viewportHeightPx: Float,
            zoom: Float,
            horizontalPaddingPx: Float,
            verticalPaddingPx: Float,
            fitMode: FitMode,
            panX: Float,
            panY: Float,
        ): PagedPageLayout {
            val safeViewportWidth = max(0f, viewportWidthPx)
            val safeViewportHeight = max(0f, viewportHeightPx)
            val safeZoom = PageViewportGeometry.clampZoom(zoom)
            val fitScale = PageViewportGeometry.fitScale(
                page = pageSize,
                viewportWidthPx = safeViewportWidth,
                viewportHeightPx = safeViewportHeight,
                mode = fitMode,
                horizontalPaddingPx = horizontalPaddingPx,
                verticalPaddingPx = verticalPaddingPx,
            )
            val scale = fitScale * safeZoom
            val width = pageSize.widthPoints * scale
            val height = pageSize.heightPoints * scale

            val centeredLeft = (safeViewportWidth - width) / 2f
            val centeredTop = (safeViewportHeight - height) / 2f

            val left = if (width <= safeViewportWidth) {
                centeredLeft
            } else {
                (centeredLeft + panX).coerceIn(safeViewportWidth - width, 0f)
            }
            val top = if (height <= safeViewportHeight) {
                centeredTop
            } else {
                (centeredTop + panY).coerceIn(safeViewportHeight - height, 0f)
            }

            return PagedPageLayout(
                pageSize = pageSize,
                leftPx = left,
                topPx = top,
                widthPx = width,
                heightPx = height,
                transform = PageTransform(
                    pageSize = pageSize,
                    originXpx = left,
                    originYpx = top,
                    scale = scale,
                ),
            )
        }
    }
}
