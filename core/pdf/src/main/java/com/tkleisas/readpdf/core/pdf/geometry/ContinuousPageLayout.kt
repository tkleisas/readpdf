package com.tkleisas.readpdf.core.pdf.geometry

import kotlin.math.max
import kotlin.math.min

data class PageSlot(
    val pageIndex: Int,
    val leftPx: Float,
    val topPx: Float,
    val widthPx: Float,
    val heightPx: Float,
) {
    val rightPx: Float
        get() = leftPx + widthPx

    val bottomPx: Float
        get() = topPx + heightPx
}

/**
 * Immutable vertical stack of page slots. The same object is reused for hit
 * testing, visible-page queries, scroll restoration, and render scheduling.
 */
data class ContinuousPageLayout(
    val pageSizes: List<PdfPageSize>,
    val slots: List<PageSlot>,
    val contentWidthPx: Float,
    val contentHeightPx: Float,
    val verticalPaddingPx: Float,
) {
    fun currentPage(scrollOffsetPx: Float, viewportHeightPx: Float): Int {
        if (slots.isEmpty()) return 0

        val viewportTop = scrollOffsetPx
        val viewportBottom = scrollOffsetPx + viewportHeightPx.coerceAtLeast(0f)

        var bestIndex = 0
        var bestVisible = 0f
        slots.forEachIndexed { index, slot ->
            val visible = min(slot.bottomPx, viewportBottom) - max(slot.topPx, viewportTop)
            if (visible > bestVisible) {
                bestVisible = visible
                bestIndex = index
            }
        }

        if (bestVisible > 0f) return bestIndex

        // The viewport is in an empty gutter or beyond either end. Pick the
        // nearest page so the page indicator always has a sensible value.
        return slots.minByOrNull { slot ->
            when {
                viewportTop < slot.topPx -> slot.topPx - viewportTop
                viewportBottom > slot.bottomPx -> viewportBottom - slot.bottomPx
                else -> 0f
            }
        }?.pageIndex ?: 0
    }

    fun visiblePages(
        scrollOffsetPx: Float,
        viewportHeightPx: Float,
        prefetchPx: Float = 0f,
    ): List<Int> {
        if (slots.isEmpty()) return emptyList()
        val margin = prefetchPx.coerceAtLeast(0f)
        val top = scrollOffsetPx - margin
        val bottom = scrollOffsetPx + viewportHeightPx.coerceAtLeast(0f) + margin
        return slots
            .filter { it.bottomPx >= top && it.topPx <= bottom }
            .map { it.pageIndex }
    }

    fun jumpOffsetForPage(pageIndex: Int): Float {
        val safeIndex = pageIndex.coerceIn(0, (slots.size - 1).coerceAtLeast(0))
        val slot = slots.getOrNull(safeIndex) ?: return 0f
        return (slot.topPx - verticalPaddingPx).coerceAtLeast(0f)
    }

    fun pageTransform(pageIndex: Int): PageTransform? {
        val slot = slots.getOrNull(pageIndex) ?: return null
        val pageSize = pageSizes.getOrNull(pageIndex) ?: return null
        val scale = if (pageSize.widthPoints > 0f) slot.widthPx / pageSize.widthPoints else 0f
        return PageTransform(
            pageSize = pageSize,
            originXpx = slot.leftPx,
            originYpx = slot.topPx,
            scale = scale,
        )
    }

    companion object {
        fun calculate(
            pageSizes: List<PdfPageSize>,
            viewportWidthPx: Float,
            viewportHeightPx: Float,
            zoom: Float,
            horizontalPaddingPx: Float,
            verticalPaddingPx: Float,
            gapPx: Float,
            fitMode: FitMode = FitMode.WIDTH,
        ): ContinuousPageLayout {
            val safeViewportWidth = viewportWidthPx.coerceAtLeast(0f)
            val safeViewportHeight = viewportHeightPx.coerceAtLeast(0f)
            val hPadding = horizontalPaddingPx.coerceAtLeast(0f)
            val vPadding = verticalPaddingPx.coerceAtLeast(0f)
            val gap = gapPx.coerceAtLeast(0f)
            val safeZoom = PageViewportGeometry.clampZoom(zoom)

            if (pageSizes.isEmpty()) {
                return ContinuousPageLayout(
                    pageSizes = emptyList(),
                    slots = emptyList(),
                    contentWidthPx = safeViewportWidth,
                    contentHeightPx = 0f,
                    verticalPaddingPx = vPadding,
                )
            }

            data class Measured(val width: Float, val height: Float)

            val measured = pageSizes.map { page ->
                val fitScale = PageViewportGeometry.fitScale(
                    page = page,
                    viewportWidthPx = safeViewportWidth,
                    viewportHeightPx = safeViewportHeight,
                    mode = fitMode,
                    horizontalPaddingPx = hPadding,
                    verticalPaddingPx = vPadding,
                )
                Measured(
                    width = page.widthPoints * fitScale * safeZoom,
                    height = page.heightPoints * fitScale * safeZoom,
                )
            }

            val widestPage = measured.maxOf { it.width }
            val contentWidth = max(safeViewportWidth, widestPage + 2f * hPadding)

            var cursorY = vPadding
            val slots = measured.mapIndexed { index, size ->
                val left = (contentWidth - size.width) / 2f
                val slot = PageSlot(
                    pageIndex = index,
                    leftPx = left,
                    topPx = cursorY,
                    widthPx = size.width,
                    heightPx = size.height,
                )
                cursorY = slot.bottomPx + gap
                slot
            }

            val contentHeight = (slots.last().bottomPx + vPadding).coerceAtLeast(0f)

            return ContinuousPageLayout(
                pageSizes = pageSizes,
                slots = slots,
                contentWidthPx = contentWidth,
                contentHeightPx = contentHeight,
                verticalPaddingPx = vPadding,
            )
        }
    }
}
