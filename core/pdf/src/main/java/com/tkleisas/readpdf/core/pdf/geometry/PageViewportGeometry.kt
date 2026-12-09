package com.tkleisas.readpdf.core.pdf.geometry

import kotlin.math.min

/**
 * Pure viewport calculations shared by continuous and paged presentation modes.
 * All pixel values are physical pixels; page dimensions are PDF points.
 */
object PageViewportGeometry {

    const val MIN_ZOOM = 1f
    const val MAX_ZOOM = 6f
    const val DOUBLE_TAP_ZOOM = 2.5f

    /**
     * Returns the scale (pixels per PDF point) at which [page] fits the viewport
     * for [mode] after subtracting the supplied padding. Returns 0 when the
     * viewport has no usable space.
     */
    fun fitScale(
        page: PdfPageSize,
        viewportWidthPx: Float,
        viewportHeightPx: Float,
        mode: FitMode,
        horizontalPaddingPx: Float = 0f,
        verticalPaddingPx: Float = 0f,
    ): Float {
        val availableWidth = (viewportWidthPx - 2f * horizontalPaddingPx).coerceAtLeast(0f)
        val availableHeight = (viewportHeightPx - 2f * verticalPaddingPx).coerceAtLeast(0f)

        if (availableWidth <= 0f) return 0f

        val widthScale = availableWidth / page.widthPoints
        if (mode == FitMode.WIDTH) return widthScale

        if (availableHeight <= 0f) return 0f
        return min(widthScale, availableHeight / page.heightPoints)
    }

    fun clampZoom(zoom: Float): Float {
        if (!zoom.isFinite()) return MIN_ZOOM
        return zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
    }

    fun doubleTapZoom(currentZoom: Float): Float {
        return if (currentZoom <= MIN_ZOOM + 0.001f) DOUBLE_TAP_ZOOM else MIN_ZOOM
    }
}
