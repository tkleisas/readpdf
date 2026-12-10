package com.tkleisas.readpdf.feature.reader

import com.tkleisas.readpdf.core.pdf.geometry.PageRect

data class SearchHit(
    val id: Long,
    val pageIndex: Int,
    val bounds: List<PageRect>,
    val occurrenceOnPage: Int,
)

data class ReaderSearchState(
    val query: String = "",
    val isSearching: Boolean = false,
    val searchedPageCount: Int = 0,
    val totalPageCount: Int = 0,
    val hits: List<SearchHit> = emptyList(),
    val currentHitIndex: Int = -1,
    val truncated: Boolean = false,
) {
    val currentHit: SearchHit?
        get() = hits.getOrNull(currentHitIndex)

    val hasQuery: Boolean
        get() = query.isNotBlank()
}
