package com.tkleisas.readpdf.core.pdf.geometry

import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sqrt

data class RenderTarget(
    val widthPx: Int,
    val heightPx: Int,
    val scale: Float,
)

/**
 * Computes the physical bitmap size for a page. The viewport may ask for a
 * higher resolution than a device can safely allocate, so the target is bounded
 * by both a per-axis texture limit and a total pixel budget.
 */
object PageRenderSizing {

    private const val BYTES_PER_ARGB_8888_PIXEL = 4L

    fun calculate(
        page: PdfPageSize,
        displayScale: Float,
        maxPixels: Long,
        maxDimension: Int,
    ): RenderTarget {
        val safeMaxPixels = maxPixels.coerceAtLeast(1L)
        val safeMaxDimension = maxDimension.coerceAtLeast(1)
        if (!displayScale.isFinite() || displayScale <= 0f) {
            return RenderTarget(widthPx = 1, heightPx = 1, scale = 0f)
        }

        val dimensionLimitedScale = min(
            safeMaxDimension / page.widthPoints,
            safeMaxDimension / page.heightPoints,
        )
        val pixelLimitedScale = sqrt(
            safeMaxPixels.toDouble() / (page.widthPoints.toDouble() * page.heightPoints.toDouble())
        ).toFloat()

        val scale = min(displayScale, min(dimensionLimitedScale, pixelLimitedScale))
        var width = floor(page.widthPoints * scale).toInt().coerceIn(1, safeMaxDimension)
        var height = floor(page.heightPoints * scale).toInt().coerceIn(1, safeMaxDimension)

        // Defend against floating-point rounding pushing the allocation one
        // pixel past the budget. Shrinking one axis by a pixel is invisible.
        while (width.toLong() * height.toLong() > safeMaxPixels && (width > 1 || height > 1)) {
            if (width >= height) {
                width -= 1
            } else {
                height -= 1
            }
        }

        return RenderTarget(
            widthPx = width,
            heightPx = height,
            scale = scale,
        )
    }

    fun bitmapBytes(widthPx: Int, heightPx: Int): Long {
        return widthPx.toLong() * heightPx.toLong() * BYTES_PER_ARGB_8888_PIXEL
    }
}
