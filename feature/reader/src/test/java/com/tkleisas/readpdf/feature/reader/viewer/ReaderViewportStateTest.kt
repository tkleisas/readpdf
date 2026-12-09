package com.tkleisas.readpdf.feature.reader.viewer

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderViewportStateTest {

    @Test
    fun `initial page is clamped into the document`() {
        val state = ReaderViewportState(pageCount = 3, initialPage = 99, onPageChanged = {})

        assertEquals(2, state.currentPage)
    }

    @Test
    fun `viewport updates propagate only when the page changes`() = runTest {
        val changes = mutableListOf<Int>()
        val state = ReaderViewportState(3, initialPage = 0) { changes += it }

        state.onViewportPageChanged(1)
        state.onViewportPageChanged(1)
        state.onViewportPageChanged(9)

        assertEquals(listOf(1, 2), changes)
        assertEquals(2, state.currentPage)
    }

    @Test
    fun `jump uses the registered handler and updates the page`() = runTest {
        val changes = mutableListOf<Int>()
        val state = ReaderViewportState(5, initialPage = 0) { changes += it }
        val jumps = mutableListOf<Pair<Int, Boolean>>()
        state.registerJumpHandler { page, _, animate ->
            jumps += page to animate
        }

        state.jumpToPage(3, animate = false)

        assertEquals(3, state.currentPage)
        assertEquals(listOf(3), changes)
        assertEquals(listOf(3 to false), jumps)
    }

    @Test
    fun `jump passes a clamped vertical anchor`() = runTest {
        val state = ReaderViewportState(3, initialPage = 0) {}
        var anchor: Float? = null
        state.registerJumpHandler { _, fraction, _ -> anchor = fraction }

        state.jumpToPage(1, verticalFraction = 0.75f)

        assertEquals(0.75f, anchor)
    }

    @Test
    fun `jump is clamped to the last page`() = runTest {
        val state = ReaderViewportState(2, initialPage = 0) {}
        var jumped: Int? = null
        state.registerJumpHandler { page, _, _ -> jumped = page }

        state.jumpToPage(100)

        assertEquals(1, jumped)
        assertTrue(state.currentPage == 1)
    }
}
