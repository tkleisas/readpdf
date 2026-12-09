package com.tkleisas.readpdf.core.pdf.geometry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PageRenderSizingTest {

    private val a4 = PdfPageSize(widthPoints = 595f, heightPoints = 842f)

    @Test
    fun `page is rendered at the requested display scale when under the caps`() {
        val target = PageRenderSizing.calculate(
            page = a4,
            displayScale = 2f,
            maxPixels = 20_000_000,
            maxDimension = 8192,
        )

        assertEquals(1190, target.widthPx)
        assertEquals(1684, target.heightPx)
        assertEquals(2f, target.scale, 0.001f)
    }

    @Test
    fun `max dimension limits both axes while preserving aspect ratio`() {
        val square = PdfPageSize(widthPoints = 1000f, heightPoints = 1000f)
        val target = PageRenderSizing.calculate(
            page = square,
            displayScale = 10f,
            maxPixels = 100_000_000,
            maxDimension = 4096,
        )

        assertEquals(4096, target.widthPx)
        assertEquals(4096, target.heightPx)
        assertEquals(4.096f, target.scale, 0.0001f)
    }

    @Test
    fun `pixel budget limits the render size`() {
        val page = PdfPageSize(widthPoints = 1000f, heightPoints = 2000f)
        val target = PageRenderSizing.calculate(
            page = page,
            displayScale = 4f,
            maxPixels = 4_000_000,
            maxDimension = 20_000,
        )

        assertTrue("expected ${target.widthPx}x${target.heightPx}", target.widthPx.toLong() * target.heightPx <= 4_000_000L)
        assertTrue(target.widthPx < 4000)
        assertTrue(target.heightPx < 8000)
        assertEquals(1414, target.widthPx)
        assertEquals(2828, target.heightPx)
    }

    @Test
    fun `render target is never smaller than one pixel`() {
        val tiny = PdfPageSize(widthPoints = 0.01f, heightPoints = 0.01f)
        val target = PageRenderSizing.calculate(
            page = tiny,
            displayScale = 1f,
            maxPixels = 4_000_000,
            maxDimension = 4096,
        )

        assertEquals(1, target.widthPx)
        assertEquals(1, target.heightPx)
    }

    @Test
    fun `bitmap bytes can be estimated for cache budgeting`() {
        assertEquals(4L * 100 * 200, PageRenderSizing.bitmapBytes(100, 200))
    }
}
