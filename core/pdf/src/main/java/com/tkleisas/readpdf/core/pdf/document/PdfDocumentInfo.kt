package com.tkleisas.readpdf.core.pdf.document

import com.tkleisas.readpdf.core.pdf.geometry.PdfPageSize

data class PdfDocumentInfo(
    val pageSizes: List<PdfPageSize>,
) {
    init {
        require(pageSizes.all { it.widthPoints > 0f && it.heightPoints > 0f }) {
            "Every PDF page must have a positive size"
        }
    }

    val pageCount: Int
        get() = pageSizes.size

    fun pageSize(pageIndex: Int): PdfPageSize? = pageSizes.getOrNull(pageIndex)
}
