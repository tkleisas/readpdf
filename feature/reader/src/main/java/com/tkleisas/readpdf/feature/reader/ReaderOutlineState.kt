package com.tkleisas.readpdf.feature.reader

import com.tkleisas.readpdf.core.pdf.outline.OutlineEntry

sealed interface ReaderOutlineState {
    data object Idle : ReaderOutlineState

    data object Loading : ReaderOutlineState

    data class Available(
        val entries: List<OutlineEntry>,
    ) : ReaderOutlineState

    data object Unavailable : ReaderOutlineState
}
