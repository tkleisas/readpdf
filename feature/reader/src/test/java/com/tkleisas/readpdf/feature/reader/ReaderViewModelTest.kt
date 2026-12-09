package com.tkleisas.readpdf.feature.reader

import com.tkleisas.readpdf.core.data.model.RecentDocument
import com.tkleisas.readpdf.core.data.model.ReaderMode
import com.tkleisas.readpdf.core.pdf.document.PdfDocumentInfo
import com.tkleisas.readpdf.core.pdf.document.PdfOpenException
import com.tkleisas.readpdf.core.pdf.outline.OutlineEntry
import com.tkleisas.readpdf.core.pdf.outline.OutlineResult
import com.tkleisas.readpdf.core.pdf.document.TextMatch
import com.tkleisas.readpdf.core.pdf.geometry.PageRect
import com.tkleisas.readpdf.core.pdf.geometry.PdfPageSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReaderViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    private lateinit var sessionFactory: FakePdfSessionFactory
    private lateinit var metadataReader: FakeMetadataReader
    private lateinit var recents: FakeRecentDocumentsRepository
    private lateinit var bookmarks: FakeBookmarksRepository
    private lateinit var settings: FakeReaderSettingsRepository
    private lateinit var outlineReader: FakePdfOutlineReader
    private lateinit var viewModel: ReaderViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        sessionFactory = FakePdfSessionFactory()
        metadataReader = FakeMetadataReader()
        recents = FakeRecentDocumentsRepository()
        bookmarks = FakeBookmarksRepository()
        settings = FakeReaderSettingsRepository()
        outlineReader = FakePdfOutlineReader()
        viewModel = createViewModel()
    }

    @After
    fun tearDown() {
        viewModel.closeDocument()
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state is idle`() {
        assertEquals(ReaderUiState.Idle, viewModel.uiState.value)
    }

    @Test
    fun `open success restores the last page and records the document`() = runTest(dispatcher) {
        metadataReader.metadata = com.tkleisas.readpdf.core.data.document.DocumentMetadata("Novel.pdf")
        recents = FakeRecentDocumentsRepository(
            listOf(
                RecentDocument(
                    uri = "content://novel",
                    displayName = "Novel.pdf",
                    pageCount = 10,
                    lastPageIndex = 4,
                    lastOpenedAtEpochMillis = 1L,
                ),
            ),
        )
        viewModel = createViewModel()
        val session = FakePdfSession(tenPageInfo())
        sessionFactory.enqueueSession(session)

        viewModel.open("content://novel")
        assertEquals(ReaderUiState.Loading, viewModel.uiState.value)
        advanceUntilIdle()

        val ready = viewModel.uiState.value as ReaderUiState.Ready
        assertEquals("Novel.pdf", ready.displayName)
        assertEquals(4, ready.currentPageIndex)
        assertEquals("content://novel", ready.uri)
        assertTrue(ready.capabilities.textSearch)

        assertEquals(
            listOf(FakeRecentDocumentsRepository.RecordCall("content://novel", "Novel.pdf", 10)),
            recents.recordCalls,
        )
        assertEquals(session, viewModel.currentSession)
    }

    @Test
    fun `restored page is clamped when the document has fewer pages now`() = runTest(dispatcher) {
        recents = FakeRecentDocumentsRepository(
            listOf(
                RecentDocument(
                    uri = "content://novel",
                    displayName = "Novel.pdf",
                    pageCount = 10,
                    lastPageIndex = 9,
                    lastOpenedAtEpochMillis = 1L,
                ),
            ),
        )
        viewModel = createViewModel()
        sessionFactory.enqueueSession(FakePdfSession(threePageInfo()))

        viewModel.open("content://novel")
        advanceUntilIdle()

        assertEquals(2, (viewModel.uiState.value as ReaderUiState.Ready).currentPageIndex)
    }

    @Test
    fun `open failure maps to a user-facing failure and retry works`() = runTest(dispatcher) {
        sessionFactory.enqueueFailure(PdfOpenException.NotFound())
        viewModel.open("content://missing")
        advanceUntilIdle()

        assertEquals(
            ReaderUiState.Error(ReaderFailure.NOT_FOUND),
            viewModel.uiState.value,
        )

        sessionFactory.enqueueSession(FakePdfSession(threePageInfo()))
        viewModel.retry()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value is ReaderUiState.Ready)
    }

    @Test
    fun `password required then incorrect then correct password flows`() = runTest(dispatcher) {
        sessionFactory.enqueueFailure(PdfOpenException.PasswordRequired())
        viewModel.open("content://secret")
        advanceUntilIdle()

        assertEquals(
            ReaderUiState.PasswordRequired(passwordRejected = false),
            viewModel.uiState.value,
        )

        sessionFactory.enqueueFailure(PdfOpenException.IncorrectPassword())
        viewModel.submitPassword("wrong")
        advanceUntilIdle()
        assertEquals(
            ReaderUiState.PasswordRequired(passwordRejected = true),
            viewModel.uiState.value,
        )

        sessionFactory.enqueueSession(FakePdfSession(threePageInfo()))
        viewModel.submitPassword("right")
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value is ReaderUiState.Ready)

        assertEquals(
            listOf(
                FakePdfSessionFactory.OpenCall("content://secret", null),
                FakePdfSessionFactory.OpenCall("content://secret", "wrong"),
                FakePdfSessionFactory.OpenCall("content://secret", "right"),
            ),
            sessionFactory.openCalls,
        )
    }

    @Test
    fun `unsupported encryption is a terminal error`() = runTest(dispatcher) {
        sessionFactory.enqueueFailure(PdfOpenException.PasswordNotSupported())
        viewModel.open("content://secret")
        advanceUntilIdle()

        assertEquals(
            ReaderUiState.Error(ReaderFailure.PASSWORD_NOT_SUPPORTED),
            viewModel.uiState.value,
        )
    }

    @Test
    fun `progress is debounced and latest page wins`() = runTest(dispatcher) {
        sessionFactory.enqueueSession(FakePdfSession(threePageInfo()))
        viewModel.open("content://doc")
        advanceUntilIdle()

        viewModel.onPageChanged(1)
        advanceTimeBy(500)
        viewModel.onPageChanged(2)
        advanceTimeBy(749)
        runCurrent()
        assertTrue(recents.pageUpdates.isEmpty())

        advanceTimeBy(1)
        runCurrent()

        assertEquals(listOf("content://doc" to 2), recents.pageUpdates)
        assertEquals(2, (viewModel.uiState.value as ReaderUiState.Ready).currentPageIndex)
    }

    @Test
    fun `page index is clamped to the document`() = runTest(dispatcher) {
        sessionFactory.enqueueSession(FakePdfSession(threePageInfo()))
        viewModel.open("content://doc")
        advanceUntilIdle()

        viewModel.onPageChanged(99)
        assertEquals(2, (viewModel.uiState.value as ReaderUiState.Ready).currentPageIndex)

        viewModel.onPageChanged(-4)
        assertEquals(0, (viewModel.uiState.value as ReaderUiState.Ready).currentPageIndex)
    }

    @Test
    fun `closing flushes the current page and closes the session`() = runTest(dispatcher) {
        val session = FakePdfSession(threePageInfo())
        sessionFactory.enqueueSession(session)
        viewModel.open("content://doc")
        advanceUntilIdle()
        viewModel.onPageChanged(2)

        viewModel.closeDocument()
        advanceUntilIdle()

        assertEquals(ReaderUiState.Idle, viewModel.uiState.value)
        assertTrue(session.closed)
        assertNull(viewModel.currentSession)
        assertEquals(listOf("content://doc" to 2), recents.pageUpdates)
    }

    @Test
    fun `reopening the same document does not create a second session`() = runTest(dispatcher) {
        sessionFactory.enqueueSession(FakePdfSession(threePageInfo()))
        viewModel.open("content://doc")
        advanceUntilIdle()

        viewModel.open("content://doc")
        advanceUntilIdle()

        assertEquals(1, sessionFactory.openCalls.size)
    }

    @Test
    fun `opening another document closes the previous session`() = runTest(dispatcher) {
        val first = FakePdfSession(threePageInfo())
        val second = FakePdfSession(threePageInfo())
        sessionFactory.enqueueSession(first)
        viewModel.open("content://one")
        advanceUntilIdle()

        sessionFactory.enqueueSession(second)
        viewModel.open("content://two")
        advanceUntilIdle()

        assertTrue(first.closed)
        assertFalse(second.closed)
        assertEquals(second, viewModel.currentSession)
    }

    @Test
    fun `bookmark toggling uses the current page`() = runTest(dispatcher) {
        sessionFactory.enqueueSession(FakePdfSession(threePageInfo()))
        viewModel.open("content://doc")
        advanceUntilIdle()
        viewModel.onPageChanged(1)

        viewModel.toggleBookmark()
        advanceUntilIdle()

        val bookmarks = viewModel.bookmarks.value
        assertEquals(1, bookmarks.size)
        assertEquals(1, bookmarks.single().pageIndex)
    }

    @Test
    fun `outline is loaded for the open document`() = runTest(dispatcher) {
        outlineReader.result = OutlineResult.Available(
            listOf(OutlineEntry(title = "Chapter", pageIndex = 1)),
        )
        sessionFactory.enqueueSession(FakePdfSession(threePageInfo()))
        viewModel.open("content://doc")
        advanceUntilIdle()

        val outline = viewModel.outline.value as ReaderOutlineState.Available
        assertEquals("Chapter", outline.entries.single().title)
    }

    @Test
    fun `outline failure degrades to unavailable`() = runTest(dispatcher) {
        outlineReader.failure = IllegalStateException("bad outline")
        sessionFactory.enqueueSession(FakePdfSession(threePageInfo()))
        viewModel.open("content://doc")
        advanceUntilIdle()

        assertEquals(ReaderOutlineState.Unavailable, viewModel.outline.value)
    }

    @Test
    fun `search is debounced and aggregates results page by page`() = runTest(dispatcher) {
        val session = FakePdfSession(threePageInfo())
        session.searchResults = mapOf(
            0 to listOf(TextMatch(listOf(PageRect(10f, 10f, 20f, 20f))), TextMatch(listOf(PageRect(30f, 30f, 40f, 40f)))),
            1 to listOf(TextMatch(listOf(PageRect(5f, 5f, 15f, 15f)))),
        )
        sessionFactory.enqueueSession(session)
        viewModel.open("content://doc")
        advanceUntilIdle()

        viewModel.setSearchQuery("needle")
        advanceTimeBy(299)
        runCurrent()
        assertTrue(session.searchCalls.isEmpty())

        advanceTimeBy(1)
        advanceUntilIdle()

        val search = viewModel.search.value
        assertEquals(3, search.hits.size)
        assertEquals(0, search.currentHit?.pageIndex)
        assertEquals(3, search.searchedPageCount)
        assertFalse(search.isSearching)
        assertEquals(listOf(0, 1, 2), session.searchCalls.map { it.first })
    }

    @Test
    fun `search navigation wraps and selection updates the current hit`() = runTest(dispatcher) {
        val session = FakePdfSession(threePageInfo())
        session.searchResults = mapOf(
            0 to listOf(TextMatch(listOf(PageRect(1f, 1f, 2f, 2f)))),
            2 to listOf(TextMatch(listOf(PageRect(3f, 3f, 4f, 4f)))),
        )
        sessionFactory.enqueueSession(session)
        viewModel.open("content://doc")
        advanceUntilIdle()
        viewModel.setSearchQuery("x")
        advanceUntilIdle()

        assertEquals(0, viewModel.search.value.currentHitIndex)
        viewModel.nextSearchHit()
        assertEquals(1, viewModel.search.value.currentHitIndex)
        viewModel.nextSearchHit()
        assertEquals(0, viewModel.search.value.currentHitIndex)
        viewModel.previousSearchHit()
        assertEquals(1, viewModel.search.value.currentHitIndex)
        viewModel.selectSearchHit(0)
        assertEquals(0, viewModel.search.value.currentHitIndex)
    }

    @Test
    fun `clearing a query removes highlights`() = runTest(dispatcher) {
        val session = FakePdfSession(threePageInfo())
        session.searchResults = mapOf(0 to listOf(TextMatch(listOf(PageRect(1f, 1f, 2f, 2f)))))
        sessionFactory.enqueueSession(session)
        viewModel.open("content://doc")
        advanceUntilIdle()
        viewModel.setSearchQuery("x")
        advanceUntilIdle()
        assertTrue(viewModel.search.value.hits.isNotEmpty())

        viewModel.setSearchQuery("")
        advanceUntilIdle()

        assertEquals(ReaderSearchState(), viewModel.search.value)
    }

    @Test
    fun `search is unavailable on legacy backends`() = runTest(dispatcher) {
        val session = FakePdfSession(
            info = threePageInfo(),
            capabilities = com.tkleisas.readpdf.core.pdf.document.PdfCapabilities.legacy(),
        )
        sessionFactory.enqueueSession(session)
        viewModel.open("content://doc")
        advanceUntilIdle()

        viewModel.setSearchQuery("needle")
        advanceUntilIdle()

        assertTrue(session.searchCalls.isEmpty())
        assertTrue(viewModel.search.value.hits.isEmpty())
    }

    @Test
    fun `closing the document clears search state`() = runTest(dispatcher) {
        val session = FakePdfSession(threePageInfo())
        session.searchResults = mapOf(0 to listOf(TextMatch(listOf(PageRect(1f, 1f, 2f, 2f)))))
        sessionFactory.enqueueSession(session)
        viewModel.open("content://doc")
        advanceUntilIdle()
        viewModel.setSearchQuery("x")
        advanceUntilIdle()

        viewModel.closeDocument()
        advanceUntilIdle()

        assertEquals(ReaderSearchState(), viewModel.search.value)
    }

    @Test
    fun `print request carries the password used to open the document`() = runTest(dispatcher) {
        sessionFactory.enqueueFailure(PdfOpenException.PasswordRequired())
        viewModel.open("content://secret")
        advanceUntilIdle()

        sessionFactory.enqueueSession(FakePdfSession(threePageInfo()))
        viewModel.submitPassword("secret")
        advanceUntilIdle()

        val request = viewModel.printRequest()
        assertEquals("content://secret", request?.uri)
        assertEquals("Document.pdf", request?.displayName)
        assertEquals(3, request?.pageCount)
        assertEquals("secret", request?.password)
    }

    @Test
    fun `print request is null before a document is ready and after closing`() = runTest(dispatcher) {
        assertEquals(null, viewModel.printRequest())

        sessionFactory.enqueueSession(FakePdfSession(threePageInfo()))
        viewModel.open("content://doc")
        advanceUntilIdle()
        assertEquals("content://doc", viewModel.printRequest()?.uri)

        viewModel.closeDocument()
        assertEquals(null, viewModel.printRequest())
    }

    @Test
    fun `reader settings are exposed and updates are delegated`() = runTest(dispatcher) {
        advanceUntilIdle()
        assertEquals(ReaderMode.CONTINUOUS, viewModel.settings.value.readerMode)

        viewModel.setReaderMode(ReaderMode.PAGED)
        advanceUntilIdle()

        assertEquals(ReaderMode.PAGED, viewModel.settings.value.readerMode)
        assertEquals(ReaderMode.PAGED, settings.settings.value.readerMode)
    }

    @Test
    fun `metadata failure falls back to a uri-derived name`() = runTest(dispatcher) {
        viewModel.closeDocument()
        viewModel = ReaderViewModel(
            ReaderDependencies(
                sessionFactory = sessionFactory,
                recentDocuments = recents,
                bookmarks = bookmarks,
                settings = settings,
                metadataReader = ThrowingMetadataReader(),
                outlineReader = outlineReader,
            ),
        )
        sessionFactory.enqueueSession(FakePdfSession(threePageInfo()))

        viewModel.open("content://downloads/My%20Book.pdf")
        advanceUntilIdle()

        assertEquals(
            "My Book.pdf",
            (viewModel.uiState.value as ReaderUiState.Ready).displayName,
        )
    }

    private fun createViewModel(): ReaderViewModel {
        return ReaderViewModel(
            ReaderDependencies(
                sessionFactory = sessionFactory,
                recentDocuments = recents,
                bookmarks = bookmarks,
                settings = settings,
                metadataReader = metadataReader,
                outlineReader = outlineReader,
            ),
        )
    }

    private fun threePageInfo() = PdfDocumentInfo(
        List(3) { PdfPageSize(595f, 842f) },
    )

    private fun tenPageInfo() = PdfDocumentInfo(
        List(10) { PdfPageSize(595f, 842f) },
    )
}

private class ThrowingMetadataReader : com.tkleisas.readpdf.core.data.document.DocumentMetadataReader {
    override suspend fun read(uri: String): com.tkleisas.readpdf.core.data.document.DocumentMetadata {
        error("metadata unavailable")
    }
}
