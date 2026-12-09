package com.tkleisas.readpdf.core.pdf.platform

import org.junit.Assert.assertEquals
import org.junit.Test

class PdfBackendSelectorTest {

    @Test
    fun `android 10 and 11 use the legacy renderer`() {
        assertEquals(PdfBackendKind.LEGACY, PdfBackendSelector.select(sdkInt = 29, pdfExtensionVersion = 13))
        assertEquals(PdfBackendKind.LEGACY, PdfBackendSelector.select(sdkInt = 30, pdfExtensionVersion = 13))
    }

    @Test
    fun `android 12 through 14 need the pdf mainline extension`() {
        assertEquals(PdfBackendKind.LEGACY, PdfBackendSelector.select(sdkInt = 31, pdfExtensionVersion = 12))
        assertEquals(PdfBackendKind.PRE_V, PdfBackendSelector.select(sdkInt = 31, pdfExtensionVersion = 13))
        assertEquals(PdfBackendKind.PRE_V, PdfBackendSelector.select(sdkInt = 34, pdfExtensionVersion = 13))
    }

    @Test
    fun `android 15 and newer use the modern framework renderer`() {
        assertEquals(PdfBackendKind.MODERN, PdfBackendSelector.select(sdkInt = 35, pdfExtensionVersion = 0))
        assertEquals(PdfBackendKind.MODERN, PdfBackendSelector.select(sdkInt = 36, pdfExtensionVersion = 0))
        assertEquals(PdfBackendKind.MODERN, PdfBackendSelector.select(sdkInt = 37, pdfExtensionVersion = 13))
    }
}
