package com.tkleisas.readpdf.feature.reader

import com.tkleisas.readpdf.core.pdf.geometry.PagePoint
import com.tkleisas.readpdf.core.pdf.geometry.PageRect

data class ReaderSelectionState(
    val pageIndex: Int,
    val start: PagePoint,
    val end: PagePoint,
    val text: String = "",
    val bounds: List<PageRect> = emptyList(),
)

enum class SelectionHandle {
    START,
    END,
}
