package com.tkleisas.readpdf.core.data.model

data class ReaderSettings(
    val readerMode: ReaderMode = ReaderMode.CONTINUOUS,
    val keepScreenOn: Boolean = false,
    val invertPageColors: Boolean = false,
    val showTabletThumbnailRail: Boolean = true,
)
