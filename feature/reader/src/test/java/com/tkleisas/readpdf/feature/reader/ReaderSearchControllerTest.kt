package com.tkleisas.readpdf.feature.reader

import com.tkleisas.readpdf.core.pdf.document.PdfCapabilities
import com.tkleisas.readpdf.core.pdf.document.PdfDocumentInfo
import com.tkleisas.readpdf.core.pdf.document.TextMatch
import com.tkleisas.readpdf.core.pdf.geometry.PageRect
import com.tkleisas.readpdf.core.pdf.geometry.PdfPageSize
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReaderSearchControllerTest {

    @Test
    fun `search stops at the match cap and marks the result truncated`() = runTest {
        val info = PdfDocumentInfo(List(4) { PdfPageSize(595f, 842f) })
        val session = FakePdfSession(info).apply {
            searchResults = (0 until 4).associateWith {
                List(3) { index ->
                    TextMatch(listOf(PageRect(10f, index * 10f, 20f, index * 10f + 8f)))
                }
            }
        }
        val ready = ReaderUiState.Ready(
            uri = "content://doc",
            displayName = "doc.pdf",
            info = info,
            capabilities = PdfCapabilities.modern(),
            currentPageIndex = 0,
        )
        val controller = ReaderSearchController(
            scope = this,
            sessionProvider = { session },
            maxMatches = 5,
        )

        controller.setQuery("needle", ready)
        advanceTimeBy(300)
        advanceUntilIdle()

        val state = controller.state.value
        assertEquals(5, state.hits.size)
        assertTrue(state.truncated)
        assertFalse(state.isSearching)
        assertEquals(2, state.searchedPageCount)
        assertEquals(listOf(0, 1), session.searchCalls.map { it.first })
        assertTrue(state.currentHit?.pageIndex == 0)
    }

    @Test
    fun `navigation stays inside the bounded result list`() = runTest {
        val info = PdfDocumentInfo(List(2) { PdfPageSize(595f, 842f) })
        val session = FakePdfSession(info).apply {
            searchResults = mapOf(0 to listOf(TextMatch(listOf(PageRect(1f, 1f, 2f, 2f)))))
        }
        val ready = ReaderUiState.Ready(
            uri = "content://doc",
            displayName = "doc.pdf",
            info = info,
            capabilities = PdfCapabilities.modern(),
            currentPageIndex = 0,
        )
        val controller = ReaderSearchController(
            scope = this,
            sessionProvider = { session },
            maxMatches = 10,
        )

        controller.setQuery("x", ready)
        advanceTimeBy(300)
        advanceUntilIdle()
        controller.next()
        controller.previous()
        controller.select(0)

        assertEquals(0, controller.state.value.currentHitIndex)
        assertEquals(1, controller.state.value.hits.size)
    }
}
