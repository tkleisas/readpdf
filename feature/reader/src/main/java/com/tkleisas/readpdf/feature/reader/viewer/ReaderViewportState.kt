package com.tkleisas.readpdf.feature.reader.viewer

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/**
 * Shared navigation state for the alternating continuous and paged viewports.
 * The active viewport registers a jump implementation; switching modes keeps
 * the reading position without either viewport knowing about the other.
 */
@Stable
class ReaderViewportState(
    private val pageCount: Int,
    initialPage: Int,
    private val onPageChanged: (Int) -> Unit,
) {
    var currentPage by mutableIntStateOf(
        initialPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0)),
    )
        private set

    private var jumpHandler: (suspend (Int, Float, Boolean) -> Unit)? = null

    fun onViewportPageChanged(pageIndex: Int) {
        val safePage = pageIndex.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
        if (safePage == currentPage) return
        currentPage = safePage
        onPageChanged(safePage)
    }

    fun registerJumpHandler(handler: suspend (Int, Float, Boolean) -> Unit): () -> Unit {
        jumpHandler = handler
        return {
            if (jumpHandler === handler) jumpHandler = null
        }
    }

    suspend fun jumpToPage(
        pageIndex: Int,
        verticalFraction: Float = 0f,
        animate: Boolean = true,
    ) {
        val safePage = pageIndex.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
        currentPage = safePage
        onPageChanged(safePage)
        jumpHandler?.invoke(
            safePage,
            verticalFraction.coerceIn(0f, 1f),
            animate,
        )
    }
}
