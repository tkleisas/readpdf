package com.tkleisas.readpdf.feature.reader

import android.graphics.Bitmap
import com.tkleisas.readpdf.core.data.bookmarks.BookmarksRepository
import com.tkleisas.readpdf.core.data.document.DocumentMetadata
import com.tkleisas.readpdf.core.data.document.DocumentMetadataReader
import com.tkleisas.readpdf.core.data.model.PageBookmark
import com.tkleisas.readpdf.core.data.model.RecentDocument
import com.tkleisas.readpdf.core.data.model.ReaderMode
import com.tkleisas.readpdf.core.data.model.ReaderSettings
import com.tkleisas.readpdf.core.data.recents.RecentDocumentsRepository
import com.tkleisas.readpdf.core.data.settings.ReaderSettingsRepository
import com.tkleisas.readpdf.core.pdf.document.PageRenderRequest
import com.tkleisas.readpdf.core.pdf.document.PdfCapabilities
import com.tkleisas.readpdf.core.pdf.document.PdfDocumentInfo
import com.tkleisas.readpdf.core.pdf.document.PdfDocumentSession
import com.tkleisas.readpdf.core.pdf.document.PdfLink
import com.tkleisas.readpdf.core.pdf.document.PdfSessionFactory
import com.tkleisas.readpdf.core.pdf.document.TextMatch
import com.tkleisas.readpdf.core.pdf.document.TextSelection
import com.tkleisas.readpdf.core.pdf.outline.OutlineEntry
import com.tkleisas.readpdf.core.pdf.outline.OutlineResult
import com.tkleisas.readpdf.core.pdf.outline.PdfOutlineReader
import com.tkleisas.readpdf.core.pdf.geometry.PagePoint
import com.tkleisas.readpdf.core.pdf.geometry.PdfPageSize
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakePdfSession(
    override val info: PdfDocumentInfo = PdfDocumentInfo(
        List(3) { PdfPageSize(595f, 842f) },
    ),
    override val capabilities: PdfCapabilities = PdfCapabilities.modern(),
) : PdfDocumentSession {
    var closed = false
        private set
    var searchResults: Map<Int, List<TextMatch>> = emptyMap()
    val searchCalls = mutableListOf<Pair<Int, String>>()

    override suspend fun renderPage(request: PageRenderRequest): Bitmap {
        throw UnsupportedOperationException("Rendering is not used in ViewModel tests")
    }

    override suspend fun searchPage(pageIndex: Int, query: String): List<TextMatch> {
        searchCalls += pageIndex to query
        return searchResults[pageIndex].orEmpty()
    }

    override suspend fun selectText(
        pageIndex: Int,
        start: PagePoint,
        end: PagePoint,
    ): TextSelection? = null

    override suspend fun pageLinks(pageIndex: Int): List<PdfLink> = emptyList()

    override fun close() {
        closed = true
    }
}

class FakePdfSessionFactory : PdfSessionFactory {
    data class OpenCall(val uri: String, val password: String?)

    private val responses = ArrayDeque<Result<PdfDocumentSession>>()
    val openCalls = mutableListOf<OpenCall>()

    fun enqueueSession(session: PdfDocumentSession) {
        responses.addLast(Result.success(session))
    }

    fun enqueueFailure(error: Throwable) {
        responses.addLast(Result.failure(error))
    }

    override suspend fun open(uri: String, password: String?): PdfDocumentSession {
        openCalls += OpenCall(uri, password)
        return responses.removeFirstOrNull()
            ?.getOrThrow()
            ?: error("No fake PDF open response queued")
    }
}

class FakeMetadataReader(
    var metadata: DocumentMetadata = DocumentMetadata("Document.pdf"),
) : DocumentMetadataReader {
    override suspend fun read(uri: String): DocumentMetadata = metadata
}

class FakeRecentDocumentsRepository(
    initial: List<RecentDocument> = emptyList(),
) : RecentDocumentsRepository {
    private val state = MutableStateFlow(initial)
    override val documents: Flow<List<RecentDocument>> = state

    data class RecordCall(val uri: String, val displayName: String, val pageCount: Int)

    val recordCalls = mutableListOf<RecordCall>()
    val pageUpdates = mutableListOf<Pair<String, Int>>()

    override suspend fun recordOpened(uri: String, displayName: String, pageCount: Int) {
        recordCalls += RecordCall(uri, displayName, pageCount)
    }

    override suspend fun updateLastPage(uri: String, pageIndex: Int) {
        pageUpdates += uri to pageIndex
    }

    override suspend fun remove(uri: String) = Unit

    override suspend fun clear() = Unit
}

class FakeBookmarksRepository : BookmarksRepository {
    private val state = MutableStateFlow(emptyList<PageBookmark>())

    override fun bookmarks(documentUri: String): Flow<List<PageBookmark>> {
        return state.map { all -> all.filter { it.documentUri == documentUri } }
    }

    override suspend fun toggle(documentUri: String, pageIndex: Int): Boolean {
        val existing = state.value.firstOrNull {
            it.documentUri == documentUri && it.pageIndex == pageIndex
        }
        return if (existing == null) {
            state.value += PageBookmark(documentUri, pageIndex, 1L)
            true
        } else {
            state.value = state.value - existing
            false
        }
    }

    override suspend fun remove(documentUri: String, pageIndex: Int) {
        state.value = state.value.filterNot {
            it.documentUri == documentUri && it.pageIndex == pageIndex
        }
    }

    override suspend fun removeAllForDocument(documentUri: String) {
        state.value = state.value.filterNot { it.documentUri == documentUri }
    }
}

class FakeReaderSettingsRepository(
    initial: ReaderSettings = ReaderSettings(),
) : ReaderSettingsRepository {
    override val settings = MutableStateFlow(initial)

    override suspend fun setReaderMode(mode: ReaderMode) {
        settings.value = settings.value.copy(readerMode = mode)
    }

    override suspend fun setKeepScreenOn(enabled: Boolean) {
        settings.value = settings.value.copy(keepScreenOn = enabled)
    }

    override suspend fun setInvertPageColors(enabled: Boolean) {
        settings.value = settings.value.copy(invertPageColors = enabled)
    }

    override suspend fun setShowTabletThumbnailRail(enabled: Boolean) {
        settings.value = settings.value.copy(showTabletThumbnailRail = enabled)
    }
}


class FakePdfOutlineReader(
    var result: OutlineResult = OutlineResult.Available(emptyList()),
    var failure: Throwable? = null,
) : PdfOutlineReader {
    override suspend fun read(uri: String): OutlineResult {
        failure?.let { throw it }
        return result
    }
}
