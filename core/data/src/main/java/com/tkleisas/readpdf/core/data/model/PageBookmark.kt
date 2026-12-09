package com.tkleisas.readpdf.core.data.model

data class PageBookmark(
    val documentUri: String,
    val pageIndex: Int,
    val createdAtEpochMillis: Long,
) {
    init {
        require(documentUri.isNotBlank()) { "documentUri must not be blank" }
        require(pageIndex >= 0) { "pageIndex must not be negative" }
    }
}
