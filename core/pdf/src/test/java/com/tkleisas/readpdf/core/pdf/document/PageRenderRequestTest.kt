package com.tkleisas.readpdf.core.pdf.document

import com.tkleisas.readpdf.core.pdf.geometry.PageRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PageRenderRequestTest {

    @Test
    fun `full page request has no source rect and display mode by default`() {
        val request = PageRenderRequest(
            pageIndex = 2,
            targetWidthPx = 1000,
            targetHeightPx = 1414,
        )

        assertEquals(2, request.pageIndex)
        assertEquals(null, request.sourceRect)
        assertEquals(1000, request.targetWidthPx)
        assertEquals(1414, request.targetHeightPx)
        assertEquals(RenderMode.DISPLAY, request.renderMode)
    }

    @Test
    fun `tile request carries a page-space source rect`() {
        val rect = PageRect(10f, 20f, 210f, 420f)
        val request = PageRenderRequest(
            pageIndex = 0,
            sourceRect = rect,
            targetWidthPx = 512,
            targetHeightPx = 1024,
            renderMode = RenderMode.PRINT,
        )

        assertEquals(rect, request.sourceRect)
        assertEquals(RenderMode.PRINT, request.renderMode)
    }

    @Test
    fun `non-positive page index is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            PageRenderRequest(pageIndex = -1, targetWidthPx = 10, targetHeightPx = 10)
        }
    }

    @Test
    fun `non-positive target size is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            PageRenderRequest(pageIndex = 0, targetWidthPx = 0, targetHeightPx = 10)
        }
        assertThrows(IllegalArgumentException::class.java) {
            PageRenderRequest(pageIndex = 0, targetWidthPx = 10, targetHeightPx = 0)
        }
    }

    @Test
    fun `inverted source rect is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            PageRenderRequest(
                pageIndex = 0,
                sourceRect = PageRect(100f, 100f, 50f, 200f),
                targetWidthPx = 10,
                targetHeightPx = 10,
            )
        }
    }
}
