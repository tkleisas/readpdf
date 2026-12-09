package com.tkleisas.readpdf.core.pdf.geometry

import org.junit.Assert.assertEquals
import org.junit.Test

class PagedPageLayoutTest {

    private val a4 = PdfPageSize(widthPoints = 595f, heightPoints = 842f)

    @Test
    fun `fit page centers the page in the viewport`() {
        val layout = PagedPageLayout.calculate(
            pageSize = a4,
            viewportWidthPx = 1000f,
            viewportHeightPx = 2000f,
            zoom = 1f,
            horizontalPaddingPx = 0f,
            verticalPaddingPx = 0f,
            fitMode = FitMode.PAGE,
            panX = 0f,
            panY = 0f,
        )

        assertEquals(1000f, layout.widthPx, 0.01f)
        assertEquals(1415.13f, layout.heightPx, 0.01f)
        assertEquals(0f, layout.leftPx, 0.01f)
        assertEquals(292.44f, layout.topPx, 0.01f)
        assertEquals(1000f / 595f, layout.transform.scale, 0.00001f)
    }

    @Test
    fun `zooming beyond fit page centers the oversized page and applies pan`() {
        val layout = PagedPageLayout.calculate(
            pageSize = a4,
            viewportWidthPx = 1000f,
            viewportHeightPx = 2000f,
            zoom = 2f,
            horizontalPaddingPx = 0f,
            verticalPaddingPx = 0f,
            fitMode = FitMode.PAGE,
            panX = -100f,
            panY = -50f,
        )

        assertEquals(2000f, layout.widthPx, 0.01f)
        assertEquals(2830.25f, layout.heightPx, 0.01f)
        assertEquals(-600f, layout.leftPx, 0.01f)
        assertEquals(-465.13f, layout.topPx, 0.01f)
    }

    @Test
    fun `fit width centers vertically when the page is shorter`() {
        val layout = PagedPageLayout.calculate(
            pageSize = a4,
            viewportWidthPx = 1000f,
            viewportHeightPx = 2000f,
            zoom = 1f,
            horizontalPaddingPx = 0f,
            verticalPaddingPx = 0f,
            fitMode = FitMode.WIDTH,
            panX = 0f,
            panY = 0f,
        )

        // The page is wider than the viewport is tall at this fit mode.
        assertEquals(1000f, layout.widthPx, 0.01f)
        assertEquals(1415.13f, layout.heightPx, 0.01f)
        assertEquals(292.44f, layout.topPx, 0.01f)
    }

    @Test
    fun `pan is clamped so page edges cannot leave gaps when zoomed`() {
        val layout = PagedPageLayout.calculate(
            pageSize = a4,
            viewportWidthPx = 1000f,
            viewportHeightPx = 2000f,
            zoom = 2f,
            horizontalPaddingPx = 0f,
            verticalPaddingPx = 0f,
            fitMode = FitMode.PAGE,
            panX = 10_000f,
            panY = -10_000f,
        )

        // Positive pan is clamped to the page's leading edge; negative pan to
        // the trailing edge, so no empty gap is exposed around an oversized page.
        assertEquals(0f, layout.leftPx, 0.01f)
        assertEquals(-830.25f, layout.topPx, 0.01f)
    }
}
