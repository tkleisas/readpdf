package com.tkleisas.readpdf.core.pdf.geometry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PdfPageSizeTest {

    @Test
    fun `aspect ratio is width divided by height`() {
        val a4 = PdfPageSize(widthPoints = 595f, heightPoints = 842f)

        assertEquals(0.70665085f, a4.aspectRatio, 0.00001f)
    }

    @Test
    fun `zero width is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            PdfPageSize(widthPoints = 0f, heightPoints = 842f)
        }
    }

    @Test
    fun `negative height is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            PdfPageSize(widthPoints = 595f, heightPoints = -1f)
        }
    }
}
