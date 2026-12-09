package com.tkleisas.readpdf.core.pdf.outline

import org.junit.Assert.assertEquals
import org.junit.Test

class ModernPdfOutlineTest {

    @Test
    fun `parses uncompressed xref stream`() {
        assertModernChapter(xrefStreamOutlinePdf(compress = false, predictor = false))
    }

    @Test
    fun `parses flate-compressed xref stream`() {
        assertModernChapter(xrefStreamOutlinePdf(compress = true, predictor = false))
    }

    @Test
    fun `parses png-predicted xref stream`() {
        assertModernChapter(xrefStreamOutlinePdf(compress = false, predictor = true))
    }

    @Test
    fun `parses outline objects stored in an object stream`() {
        val result = PdfOutlineParser(ByteArrayPdfInput(objectStreamOutlinePdf())).parse()
        val entry = (result as OutlineResult.Available).entries.single()
        assertEquals("Compressed Chapter", entry.title)
        assertEquals(0, entry.pageIndex)
    }

    private fun assertModernChapter(bytes: ByteArray) {
        val result = PdfOutlineParser(ByteArrayPdfInput(bytes)).parse()
        val entry = (result as OutlineResult.Available).entries.single()
        assertEquals("Modern Chapter", entry.title)
        assertEquals(0, entry.pageIndex)
    }
}
