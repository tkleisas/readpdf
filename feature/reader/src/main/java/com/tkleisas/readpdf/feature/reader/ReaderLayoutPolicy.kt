package com.tkleisas.readpdf.feature.reader

object ReaderLayoutPolicy {
    const val TABLET_MIN_WIDTH_DP = 600

    fun isTablet(windowWidthDp: Int): Boolean = windowWidthDp >= TABLET_MIN_WIDTH_DP

    fun shouldShowThumbnailRail(windowWidthDp: Int, preferenceEnabled: Boolean): Boolean {
        return preferenceEnabled && isTablet(windowWidthDp)
    }
}
