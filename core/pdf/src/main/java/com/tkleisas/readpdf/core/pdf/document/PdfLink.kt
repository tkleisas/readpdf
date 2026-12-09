package com.tkleisas.readpdf.core.pdf.document

import com.tkleisas.readpdf.core.pdf.geometry.PageRect

data class PdfLink(
    val bounds: List<PageRect>,
    val target: PdfLinkTarget,
)

sealed interface PdfLinkTarget {
    data class External(
        val uri: String,
    ) : PdfLinkTarget

    data class Internal(
        val pageIndex: Int,
        val x: Float = 0f,
        val y: Float = 0f,
        val zoom: Float = 1f,
    ) : PdfLinkTarget
}
