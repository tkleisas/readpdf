package com.tkleisas.readpdf.core.pdf.geometry

import org.junit.Assert.assertEquals
import org.junit.Test

class PageTransformTest {

    private val a4 = PdfPageSize(widthPoints = 595f, heightPoints = 842f)

    @Test
    fun `page point maps into content coordinates using slot origin and uniform scale`() {
        val transform = PageTransform(
            pageSize = a4,
            originXpx = 10f,
            originYpx = 20f,
            scale = 2f,
        )

        val mapped = transform.pageToContent(PagePoint(100f, 200f))

        assertEquals(210f, mapped.x, 0.001f)
        assertEquals(420f, mapped.y, 0.001f)
    }

    @Test
    fun `content point maps back into page coordinates`() {
        val transform = PageTransform(
            pageSize = a4,
            originXpx = 10f,
            originYpx = 20f,
            scale = 2f,
        )

        val mapped = transform.contentToPage(ContentPoint(210f, 420f))

        assertEquals(100f, mapped.x, 0.001f)
        assertEquals(200f, mapped.y, 0.001f)
    }

    @Test
    fun `page rect maps to a content rect`() {
        val transform = PageTransform(
            pageSize = a4,
            originXpx = 5f,
            originYpx = 7f,
            scale = 1.5f,
        )

        val rect = transform.pageRectToContent(PageRect(10f, 20f, 110f, 220f))

        assertEquals(20f, rect.left, 0.001f)
        assertEquals(37f, rect.top, 0.001f)
        assertEquals(170f, rect.right, 0.001f)
        assertEquals(337f, rect.bottom, 0.001f)
    }
}
