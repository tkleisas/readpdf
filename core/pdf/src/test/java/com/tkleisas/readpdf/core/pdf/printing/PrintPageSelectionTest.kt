package com.tkleisas.readpdf.core.pdf.printing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrintPageSelectionTest {

    @Test
    fun `all pages sentinel expands to the whole document`() {
        val selection = PrintPageSelectionCalculator.calculate(
            requested = listOf(PrintPageRange.ALL_PAGES),
            pageCount = 5,
        )

        assertEquals(listOf(0, 1, 2, 3, 4), selection.pages)
        assertTrue(selection.isCompleteDocument)
    }

    @Test
    fun `ranges are clamped sorted deduped and merged`() {
        val selection = PrintPageSelectionCalculator.calculate(
            requested = listOf(
                PrintPageRange(4, 99),
                PrintPageRange(0, 2),
                PrintPageRange(1, 3),
                PrintPageRange(-5, 0),
            ),
            pageCount = 5,
        )

        assertEquals(listOf(0, 1, 2, 3, 4), selection.pages)
        assertTrue(selection.isCompleteDocument)
        assertEquals(listOf(0..4), selection.ranges)
    }

    @Test
    fun `a subset is not the complete document`() {
        val selection = PrintPageSelectionCalculator.calculate(
            requested = listOf(PrintPageRange(1, 2)),
            pageCount = 5,
        )

        assertEquals(listOf(1, 2), selection.pages)
        assertEquals(listOf(1..2), selection.ranges)
        assertFalse(selection.isCompleteDocument)
    }

    @Test
    fun `empty and out-of-range requests produce no pages`() {
        val selection = PrintPageSelectionCalculator.calculate(
            requested = listOf(PrintPageRange(6, 8)),
            pageCount = 3,
        )

        assertTrue(selection.pages.isEmpty())
        assertTrue(selection.ranges.isEmpty())
        assertFalse(selection.isCompleteDocument)
    }

    @Test
    fun `invalid end is handled defensively`() {
        val selection = PrintPageSelectionCalculator.calculate(
            requested = listOf(PrintPageRange(2, 1)),
            pageCount = 4,
        )

        assertTrue(selection.pages.isEmpty())
    }
}
