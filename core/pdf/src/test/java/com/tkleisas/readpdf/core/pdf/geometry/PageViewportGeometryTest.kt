package com.tkleisas.readpdf.core.pdf.geometry

import org.junit.Assert.assertEquals
import org.junit.Test

class PageViewportGeometryTest {

    private val a4 = PdfPageSize(widthPoints = 595f, heightPoints = 842f)
    private val tall = PdfPageSize(widthPoints = 300f, heightPoints = 1200f)

    @Test
    fun `fit width uses available width and ignores extra height`() {
        val scale = PageViewportGeometry.fitScale(
            page = a4,
            viewportWidthPx = 1000f,
            viewportHeightPx = 2000f,
            mode = FitMode.WIDTH,
            horizontalPaddingPx = 0f,
            verticalPaddingPx = 0f,
        )

        assertEquals(1000f / 595f, scale, 0.00001f)
    }

    @Test
    fun `fit page is limited by the shorter axis`() {
        val scale = PageViewportGeometry.fitScale(
            page = tall,
            viewportWidthPx = 1000f,
            viewportHeightPx = 1500f,
            mode = FitMode.PAGE,
            horizontalPaddingPx = 0f,
            verticalPaddingPx = 0f,
        )

        assertEquals(1500f / 1200f, scale, 0.00001f)
    }

    @Test
    fun `fit width is limited by the width axis`() {
        val scale = PageViewportGeometry.fitScale(
            page = tall,
            viewportWidthPx = 1000f,
            viewportHeightPx = 1500f,
            mode = FitMode.WIDTH,
            horizontalPaddingPx = 0f,
            verticalPaddingPx = 0f,
        )

        assertEquals(1000f / 300f, scale, 0.00001f)
    }

    @Test
    fun `padding is removed from both axes before fitting`() {
        val scale = PageViewportGeometry.fitScale(
            page = a4,
            viewportWidthPx = 1000f,
            viewportHeightPx = 2000f,
            mode = FitMode.WIDTH,
            horizontalPaddingPx = 20f,
            verticalPaddingPx = 30f,
        )

        assertEquals(960f / 595f, scale, 0.00001f)
    }

    @Test
    fun `a viewport fully consumed by padding has zero scale`() {
        val scale = PageViewportGeometry.fitScale(
            page = a4,
            viewportWidthPx = 40f,
            viewportHeightPx = 60f,
            mode = FitMode.WIDTH,
            horizontalPaddingPx = 20f,
            verticalPaddingPx = 30f,
        )

        assertEquals(0f, scale, 0f)
    }

    @Test
    fun `zoom is clamped to the supported range`() {
        assertEquals(1f, PageViewportGeometry.clampZoom(0.2f), 0f)
        assertEquals(1.5f, PageViewportGeometry.clampZoom(1.5f), 0f)
        assertEquals(PageViewportGeometry.MAX_ZOOM, PageViewportGeometry.clampZoom(20f), 0f)
    }

    @Test
    fun `double tap zooms in from fit and returns to fit when already zoomed`() {
        assertEquals(2.5f, PageViewportGeometry.doubleTapZoom(1f), 0f)
        assertEquals(1f, PageViewportGeometry.doubleTapZoom(2.5f), 0f)
    }
}
