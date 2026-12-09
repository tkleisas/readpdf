package com.tkleisas.readpdf.core.pdf.printing

data class PrintPageSelection(
    val pages: List<Int>,
    val ranges: List<IntRange>,
    val isCompleteDocument: Boolean,
)

object PrintPageSelectionCalculator {
    fun calculate(requested: List<PrintPageRange>, pageCount: Int): PrintPageSelection {
        if (pageCount <= 0) {
            return PrintPageSelection(emptyList(), emptyList(), isCompleteDocument = false)
        }

        val selected = sortedSetOf<Int>()
        requested.forEach { range ->
            val start = range.start.coerceAtLeast(0)
            val end = range.end.coerceAtMost(pageCount - 1)
            if (start <= end) {
                for (page in start..end) {
                    selected += page
                }
            }
        }

        val pages = selected.toList()
        val merged = ArrayList<IntRange>()
        var rangeStart = -1
        var previous = -2
        pages.forEach { page ->
            if (page != previous + 1) {
                if (rangeStart >= 0) merged += rangeStart..previous
                rangeStart = page
            }
            previous = page
        }
        if (rangeStart >= 0) merged += rangeStart..previous

        return PrintPageSelection(
            pages = pages,
            ranges = merged,
            isCompleteDocument = pages.size == pageCount &&
                pages.firstOrNull() == 0 &&
                pages.lastOrNull() == pageCount - 1,
        )
    }
}

data class PrintPageRange(
    val start: Int,
    val end: Int,
) {
    companion object {
        val ALL_PAGES = PrintPageRange(0, Int.MAX_VALUE)
    }
}
