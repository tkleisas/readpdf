package com.tkleisas.readpdf.core.pdf.document

/**
 * Capabilities reported by the active platform PDF backend. Rendering is always
 * available; the richer text and navigation surface depends on the OS version
 * and the installed PDF Mainline component.
 */
data class PdfCapabilities(
    val textSearch: Boolean,
    val textSelection: Boolean,
    val links: Boolean,
    val password: Boolean,
) {
    companion object {
        fun legacy() = PdfCapabilities(
            textSearch = false,
            textSelection = false,
            links = false,
            password = false,
        )

        fun modern() = PdfCapabilities(
            textSearch = true,
            textSelection = true,
            links = true,
            password = true,
        )
    }
}
