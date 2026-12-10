package com.tkleisas.readpdf.feature.reader.viewer

import org.junit.Assert.assertEquals
import org.junit.Test

class ContinuousPageVisibilityTest {

    @Test
    fun `the page occupying most of the viewport wins`() {
        val items = listOf(
            VisiblePageItem(index = 0, offset = -400, size = 900),
            VisiblePageItem(index = 1, offset = 512, size = 900),
        )

        assertEquals(
            1,
            mostVisiblePage(items, viewportStart = 0, viewportEnd = 1200, fallback = 0),
        )
    }

    @Test
    fun `a mostly off-screen first page does not win`() {
        val items = listOf(
            VisiblePageItem(index = 4, offset = -800, size = 900),
            VisiblePageItem(index = 5, offset = 112, size = 900),
        )

        assertEquals(
            5,
            mostVisiblePage(items, viewportStart = 0, viewportEnd = 1600, fallback = 4),
        )
    }

    @Test
    fun `empty layouts keep the fallback`() {
        assertEquals(
            7,
            mostVisiblePage(emptyList(), viewportStart = 0, viewportEnd = 1000, fallback = 7),
        )
    }

    @Test
    fun `ties keep the first page in list order`() {
        val items = listOf(
            VisiblePageItem(index = 2, offset = 0, size = 500),
            VisiblePageItem(index = 3, offset = 500, size = 500),
        )

        assertEquals(
            2,
            mostVisiblePage(items, viewportStart = 0, viewportEnd = 1000, fallback = 2),
        )
    }
}
