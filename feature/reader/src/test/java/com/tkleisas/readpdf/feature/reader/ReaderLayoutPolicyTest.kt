package com.tkleisas.readpdf.feature.reader

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderLayoutPolicyTest {

    @Test
    fun `thumbnail rail is only shown on tablet widths when enabled`() {
        assertFalse(ReaderLayoutPolicy.shouldShowThumbnailRail(599, preferenceEnabled = true))
        assertTrue(ReaderLayoutPolicy.shouldShowThumbnailRail(600, preferenceEnabled = true))
        assertTrue(ReaderLayoutPolicy.shouldShowThumbnailRail(1000, preferenceEnabled = true))
        assertFalse(ReaderLayoutPolicy.shouldShowThumbnailRail(1000, preferenceEnabled = false))
    }

    @Test
    fun `tablet breakpoint matches the rail breakpoint`() {
        assertFalse(ReaderLayoutPolicy.isTablet(599))
        assertTrue(ReaderLayoutPolicy.isTablet(600))
    }
}
