package com.tkleisas.readpdf.core.pdf.printing

data class PrintRequest(
    val uri: String,
    val displayName: String,
    val pageCount: Int,
    val password: String? = null,
    val printResolutionDpi: Int = 300,
)
