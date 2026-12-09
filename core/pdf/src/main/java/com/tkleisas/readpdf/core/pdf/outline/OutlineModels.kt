package com.tkleisas.readpdf.core.pdf.outline

data class OutlineEntry(
    val title: String,
    val pageIndex: Int?,
    val children: List<OutlineEntry> = emptyList(),
)

sealed interface OutlineResult {
    data class Available(
        val entries: List<OutlineEntry>,
    ) : OutlineResult

    data class Unavailable(
        val reason: OutlineUnavailableReason,
    ) : OutlineResult
}

enum class OutlineUnavailableReason {
    ENCRYPTED,
    DAMAGED,
}
