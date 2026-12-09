package com.tkleisas.readpdf.core.pdf.document

import com.tkleisas.readpdf.core.pdf.geometry.PdfPageSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PdfDocumentInfoTest {

    private val a4 = PdfPageSize(595f, 842f)
    private val letter = PdfPageSize(612f, 792f)

    @Test
    fun `page count is the number of page sizes`() {
        val info = PdfDocumentInfo(listOf(a4, letter, a4))

        assertEquals(3, info.pageCount)
        assertEquals(a4, info.pageSize(0))
        assertEquals(letter, info.pageSize(1))
        assertEquals(a4, info.pageSize(2))
    }

    @Test
    fun `out-of-range page lookup is null`() {
        val info = PdfDocumentInfo(listOf(a4))

        assertNull(info.pageSize(-1))
        assertNull(info.pageSize(1))
    }

    @Test
    fun `empty documents are representable for defensive UI states`() {
        val info = PdfDocumentInfo(emptyList())

        assertEquals(0, info.pageCount)
        assertNull(info.pageSize(0))
    }
}
