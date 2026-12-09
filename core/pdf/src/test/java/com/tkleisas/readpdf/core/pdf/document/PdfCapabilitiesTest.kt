package com.tkleisas.readpdf.core.pdf.document

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfCapabilitiesTest {

    @Test
    fun `legacy renderer capabilities report only basic rendering`() {
        val capabilities = PdfCapabilities.legacy()

        assertFalse(capabilities.textSearch)
        assertFalse(capabilities.textSelection)
        assertFalse(capabilities.links)
        assertFalse(capabilities.password)
    }

    @Test
    fun `modern renderer capabilities report the rich text surface`() {
        val capabilities = PdfCapabilities.modern()

        assertTrue(capabilities.textSearch)
        assertTrue(capabilities.textSelection)
        assertTrue(capabilities.links)
        assertTrue(capabilities.password)
    }
}
