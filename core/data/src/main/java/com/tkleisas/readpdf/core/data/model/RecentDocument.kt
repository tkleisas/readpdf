package com.tkleisas.readpdf.core.data.model

data class RecentDocument(
    val uri: String,
    val displayName: String,
    val pageCount: Int,
    val lastPageIndex: Int,
    val lastOpenedAtEpochMillis: Long,
) {
    init {
        require(uri.isNotBlank()) { "uri must not be blank" }
        require(displayName.isNotBlank()) { "displayName must not be blank" }
        require(pageCount >= 0) { "pageCount must not be negative" }
        require(lastPageIndex >= 0) { "lastPageIndex must not be negative" }
    }

    val progressFraction: Float
        get() = if (pageCount <= 1) 1f else (lastPageIndex + 1).toFloat() / pageCount
}
