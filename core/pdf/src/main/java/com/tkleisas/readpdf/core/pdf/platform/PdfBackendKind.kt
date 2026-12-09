package com.tkleisas.readpdf.core.pdf.platform

internal enum class PdfBackendKind {
    LEGACY,
    PRE_V,
    MODERN,
}

internal object PdfBackendSelector {
    /**
     * Android 15 rewrote PdfRenderer and moved it to Mainline. Android 12-14
     * receive the same rich surface through PdfRendererPreV when SDK extension
     * 13 (the PDF module) is installed.
     */
    fun select(sdkInt: Int, pdfExtensionVersion: Int): PdfBackendKind {
        return when {
            sdkInt >= 35 -> PdfBackendKind.MODERN
            sdkInt >= 31 && pdfExtensionVersion >= 13 -> PdfBackendKind.PRE_V
            else -> PdfBackendKind.LEGACY
        }
    }
}
