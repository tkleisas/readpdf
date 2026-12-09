package com.tkleisas.readpdf.core.pdf.geometry

import org.junit.Assert.assertEquals
import org.junit.Test

class ContinuousLayoutTest {

    private val a4 = PdfPageSize(widthPoints = 595f, heightPoints = 842f)

    @Test
    fun `two a4 pages are stacked with padding and one gap`() {
        val layout = ContinuousPageLayout.calculate(
            pageSizes = listOf(a4, a4),
            viewportWidthPx = 600f,
            viewportHeightPx = 1000f,
            zoom = 1f,
            horizontalPaddingPx = 10f,
            verticalPaddingPx = 20f,
            gapPx = 12f,
            fitMode = FitMode.WIDTH,
        )

        val pageHeight = 842f * (580f / 595f)
        assertEquals(600f, layout.contentWidthPx, 0.001f)
        assertEquals(20f, layout.slots[0].topPx, 0.001f)
        assertEquals(580f, layout.slots[0].widthPx, 0.001f)
        assertEquals(pageHeight, layout.slots[0].heightPx, 0.01f)
        assertEquals(20f + pageHeight + 12f, layout.slots[1].topPx, 0.01f)
        assertEquals(20f + pageHeight + 12f + pageHeight + 20f, layout.contentHeightPx, 0.01f)
    }

    @Test
    fun `zooming enlarges page slots without scaling the gutters`() {
        val layout = ContinuousPageLayout.calculate(
            pageSizes = listOf(a4, a4),
            viewportWidthPx = 600f,
            viewportHeightPx = 1000f,
            zoom = 2f,
            horizontalPaddingPx = 10f,
            verticalPaddingPx = 20f,
            gapPx = 12f,
            fitMode = FitMode.WIDTH,
        )

        val pageHeight = 842f * (580f / 595f) * 2f
        assertEquals(1180f, layout.contentWidthPx, 0.001f)
        assertEquals(1160f, layout.slots[0].widthPx, 0.001f)
        assertEquals(10f, layout.slots[0].leftPx, 0.001f)
        assertEquals(pageHeight, layout.slots[0].heightPx, 0.01f)
        assertEquals(20f + pageHeight + 12f, layout.slots[1].topPx, 0.01f)
    }

    @Test
    fun `mixed page sizes keep every page centered in the content width`() {
        val wide = PdfPageSize(widthPoints = 800f, heightPoints = 600f)
        val layout = ContinuousPageLayout.calculate(
            pageSizes = listOf(a4, wide),
            viewportWidthPx = 800f,
            viewportHeightPx = 1000f,
            zoom = 1f,
            horizontalPaddingPx = 0f,
            verticalPaddingPx = 0f,
            gapPx = 0f,
            fitMode = FitMode.WIDTH,
        )

        assertEquals(800f, layout.contentWidthPx, 0.001f)
        assertEquals(800f, layout.slots[0].widthPx, 0.001f)
        assertEquals(800f, layout.slots[1].widthPx, 0.001f)
        assertEquals(0f, layout.slots[0].leftPx, 0.001f)
        assertEquals(0f, layout.slots[1].leftPx, 0.001f)
    }

    @Test
    fun `jump offset aligns the page below the top padding and never goes negative`() {
        val layout = ContinuousPageLayout.calculate(
            pageSizes = listOf(a4, a4),
            viewportWidthPx = 600f,
            viewportHeightPx = 1000f,
            zoom = 1f,
            horizontalPaddingPx = 0f,
            verticalPaddingPx = 20f,
            gapPx = 12f,
            fitMode = FitMode.WIDTH,
        )

        assertEquals(0f, layout.jumpOffsetForPage(0), 0f)
        assertEquals(layout.slots[1].topPx - 20f, layout.jumpOffsetForPage(1), 0.001f)
    }

    @Test
    fun `current page is the page with the largest visible area`() {
        val layout = ContinuousPageLayout.calculate(
            pageSizes = listOf(a4, a4, a4),
            viewportWidthPx = 600f,
            viewportHeightPx = 500f,
            zoom = 1f,
            horizontalPaddingPx = 0f,
            verticalPaddingPx = 0f,
            gapPx = 0f,
            fitMode = FitMode.WIDTH,
        )

        val pageHeight = 842f * (600f / 595f)
        assertEquals(0, layout.currentPage(scrollOffsetPx = 0f, viewportHeightPx = 500f))
        assertEquals(0, layout.currentPage(scrollOffsetPx = pageHeight * 0.4f, viewportHeightPx = 500f))
        assertEquals(1, layout.currentPage(scrollOffsetPx = pageHeight * 0.9f, viewportHeightPx = 500f))
        assertEquals(2, layout.currentPage(scrollOffsetPx = pageHeight * 2.2f, viewportHeightPx = 500f))
    }

    @Test
    fun `visible pages include partial pages and prefetch margin`() {
        val layout = ContinuousPageLayout.calculate(
            pageSizes = listOf(a4, a4, a4),
            viewportWidthPx = 600f,
            viewportHeightPx = 500f,
            zoom = 1f,
            horizontalPaddingPx = 0f,
            verticalPaddingPx = 0f,
            gapPx = 0f,
            fitMode = FitMode.WIDTH,
        )

        val pageHeight = 842f * (600f / 595f)
        assertEquals(
            listOf(0, 1),
            layout.visiblePages(scrollOffsetPx = pageHeight - 100f, viewportHeightPx = 500f).toList(),
        )
        assertEquals(
            listOf(0, 1, 2),
            layout.visiblePages(
                scrollOffsetPx = pageHeight,
                viewportHeightPx = 500f,
                prefetchPx = 400f,
            ).toList(),
        )
    }

    @Test
    fun `empty document has no slots and safe navigation`() {
        val layout = ContinuousPageLayout.calculate(
            pageSizes = emptyList(),
            viewportWidthPx = 600f,
            viewportHeightPx = 1000f,
            zoom = 1f,
            horizontalPaddingPx = 10f,
            verticalPaddingPx = 20f,
            gapPx = 12f,
            fitMode = FitMode.WIDTH,
        )

        assertEquals(0f, layout.contentHeightPx, 0f)
        assertEquals(0, layout.currentPage(0f, 1000f))
        assertEquals(0f, layout.jumpOffsetForPage(4), 0f)
        assertEquals(emptyList<Int>(), layout.visiblePages(0f, 1000f).toList())
    }
}
