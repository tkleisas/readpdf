package com.tkleisas.readpdf.feature.library

import com.tkleisas.readpdf.core.data.bookmarks.BookmarksRepository
import com.tkleisas.readpdf.core.data.document.DocumentPermissionManager
import com.tkleisas.readpdf.core.data.model.PageBookmark
import com.tkleisas.readpdf.core.data.model.RecentDocument
import com.tkleisas.readpdf.core.data.recents.RecentDocumentsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var recents: FakeRecentDocuments
    private lateinit var bookmarks: FakeBookmarks
    private lateinit var permissions: FakePermissions
    private lateinit var viewModel: LibraryViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        recents = FakeRecentDocuments()
        bookmarks = FakeBookmarks()
        permissions = FakePermissions()
        viewModel = LibraryViewModel(
            LibraryDependencies(recents, bookmarks, permissions),
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `exposes recent documents`() = runTest(dispatcher) {
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals(emptyList<RecentDocument>(), viewModel.uiState.value.documents)

        val document = document("content://one")
        recents.documents.value = listOf(document)
        advanceUntilIdle()

        assertEquals(listOf(document), viewModel.uiState.value.documents)
    }

    @Test
    fun `removing a document clears recents bookmarks and permission`() = runTest(dispatcher) {
        val document = document("content://one")
        recents.documents.value = listOf(document)
        advanceUntilIdle()

        viewModel.remove(document)
        advanceUntilIdle()

        assertEquals(listOf("content://one"), recents.removed)
        assertEquals(listOf("content://one"), bookmarks.removedDocuments)
        assertEquals(listOf("content://one"), permissions.released)
    }

    private fun document(uri: String) = RecentDocument(
        uri = uri,
        displayName = "One.pdf",
        pageCount = 10,
        lastPageIndex = 2,
        lastOpenedAtEpochMillis = 1_000L,
    )
}

private class FakeRecentDocuments : RecentDocumentsRepository {
    override val documents = MutableStateFlow(emptyList<RecentDocument>())
    val removed = mutableListOf<String>()

    override suspend fun recordOpened(uri: String, displayName: String, pageCount: Int) = Unit

    override suspend fun updateLastPage(uri: String, pageIndex: Int) = Unit

    override suspend fun remove(uri: String) {
        removed += uri
        documents.value = documents.value.filterNot { it.uri == uri }
    }

    override suspend fun clear() {
        documents.value = emptyList()
    }
}

private class FakeBookmarks : BookmarksRepository {
    val removedDocuments = mutableListOf<String>()

    override fun bookmarks(documentUri: String): Flow<List<PageBookmark>> {
        return MutableStateFlow(emptyList())
    }

    override suspend fun toggle(documentUri: String, pageIndex: Int) = true

    override suspend fun remove(documentUri: String, pageIndex: Int) = Unit

    override suspend fun removeAllForDocument(documentUri: String) {
        removedDocuments += documentUri
    }
}

private class FakePermissions : DocumentPermissionManager {
    val released = mutableListOf<String>()

    override fun takePersistableReadPermission(uri: String) = Unit

    override fun releaseReadPermission(uri: String) {
        released += uri
    }
}
