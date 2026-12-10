package com.tkleisas.readpdf.feature.reader

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.tkleisas.readpdf.core.data.document.DocumentNameFallback
import com.tkleisas.readpdf.core.data.model.ReaderMode
import com.tkleisas.readpdf.core.data.model.ReaderSettings
import com.tkleisas.readpdf.core.pdf.document.PdfDocumentSession
import com.tkleisas.readpdf.core.pdf.document.PdfOpenException
import com.tkleisas.readpdf.core.pdf.printing.PrintRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus

class ReaderViewModel(
    private val dependencies: ReaderDependencies,
) : ViewModel() {

    private val _uiState = MutableStateFlow<ReaderUiState>(ReaderUiState.Idle)
    val uiState = _uiState.asStateFlow()

    val settings = dependencies.settings.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = ReaderSettings(),
    )

    private val activeUri = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val bookmarks = activeUri
        .flatMapLatest { uri ->
            if (uri == null) flowOf(emptyList()) else dependencies.bookmarks.bookmarks(uri)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList(),
        )

    private val _outline = MutableStateFlow<ReaderOutlineState>(ReaderOutlineState.Idle)
    val outline = _outline.asStateFlow()

    private val searchController = ReaderSearchController(viewModelScope) { currentSession }
    val search = searchController.state

    var currentSession: PdfDocumentSession? = null
        private set

    private var loadedUri: String? = null
    private var documentPassword: String? = null
    private var pendingUri: String? = null
    private var loadJob: Job? = null
    private var progressJob: Job? = null
    private var outlineJob: Job? = null
    private var loadGeneration = 0

    fun open(uri: String) {
        require(uri.isNotBlank()) { "uri must not be blank" }
        if (loadedUri == uri && currentSession != null) return

        prepareForLoad(uri)
        startLoad(uri = uri, password = null)
    }

    fun retry() {
        val uri = pendingUri ?: return
        beginRetry()
        startLoad(uri = uri, password = null)
    }

    fun submitPassword(password: String) {
        if (_uiState.value !is ReaderUiState.PasswordRequired) return
        val uri = pendingUri ?: return
        beginRetry()
        startLoad(uri = uri, password = password)
    }

    fun onPageChanged(pageIndex: Int) {
        val ready = _uiState.value as? ReaderUiState.Ready ?: return
        if (ready.info.pageCount <= 0) return

        val clamped = pageIndex.coerceIn(0, ready.info.pageCount - 1)
        if (clamped == ready.currentPageIndex) return

        _uiState.value = ready.copy(currentPageIndex = clamped)
        scheduleProgressSave(ready.uri, clamped)
    }

    fun toggleBookmark() {
        val ready = _uiState.value as? ReaderUiState.Ready ?: return
        toggleBookmarkAt(ready.currentPageIndex)
    }

    fun toggleBookmarkAt(pageIndex: Int) {
        val ready = _uiState.value as? ReaderUiState.Ready ?: return
        if (ready.info.pageCount <= 0) return
        val page = pageIndex.coerceIn(0, ready.info.pageCount - 1)

        viewModelScope.launch {
            runCatchingCancellable {
                dependencies.bookmarks.toggle(ready.uri, page)
            }
        }
    }

    fun setReaderMode(mode: ReaderMode) {
        viewModelScope.launch { dependencies.settings.setReaderMode(mode) }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch { dependencies.settings.setKeepScreenOn(enabled) }
    }

    fun setInvertPageColors(enabled: Boolean) {
        viewModelScope.launch { dependencies.settings.setInvertPageColors(enabled) }
    }

    fun setShowTabletThumbnailRail(enabled: Boolean) {
        viewModelScope.launch { dependencies.settings.setShowTabletThumbnailRail(enabled) }
    }

    fun setSearchQuery(query: String) {
        searchController.setQuery(query, _uiState.value as? ReaderUiState.Ready)
    }

    fun nextSearchHit() = searchController.next()

    fun previousSearchHit() = searchController.previous()

    fun selectSearchHit(index: Int) = searchController.select(index)

    fun clearSearch() = searchController.clear()

    fun printRequest(): PrintRequest? {
        val ready = _uiState.value as? ReaderUiState.Ready ?: return null
        if (ready.info.pageCount <= 0) return null
        return PrintRequest(
            uri = ready.uri,
            displayName = ready.displayName,
            pageCount = ready.info.pageCount,
            password = documentPassword,
        )
    }

    fun closeDocument() {
        loadGeneration += 1
        loadJob?.cancel()
        progressJob?.cancel()
        outlineJob?.cancel()
        persistReadyPageNow()

        detachSession()
        loadedUri = null
        pendingUri = null
        activeUri.value = null
        _outline.value = ReaderOutlineState.Idle
        searchController.clear()
        _uiState.value = ReaderUiState.Idle
    }

    override fun onCleared() {
        loadGeneration += 1
        loadJob?.cancel()
        progressJob?.cancel()
        outlineJob?.cancel()
        detachSession()
    }

    private fun prepareForLoad(uri: String) {
        loadGeneration += 1
        loadJob?.cancel()
        progressJob?.cancel()
        outlineJob?.cancel()
        persistReadyPageNow()
        detachSession()

        pendingUri = uri
        activeUri.value = null
        _outline.value = ReaderOutlineState.Idle
        searchController.clear()
        _uiState.value = ReaderUiState.Loading
    }

    private fun beginRetry() {
        loadGeneration += 1
        loadJob?.cancel()
        _uiState.value = ReaderUiState.Loading
    }

    private fun startLoad(uri: String, password: String?) {
        val generation = loadGeneration
        loadJob = viewModelScope.launch {
            load(uri = uri, password = password, generation = generation)
        }
    }

    private suspend fun load(uri: String, password: String?, generation: Int) {
        val previousDocument = runCatchingCancellable {
            dependencies.recentDocuments.documents.first()
                .firstOrNull { it.uri == uri }
        }.getOrNull()

        val displayName = runCatchingCancellable {
            dependencies.metadataReader.read(uri).displayName
        }.getOrElse {
            DocumentNameFallback.fromUri(uri)
        }.ifBlank {
            DocumentNameFallback.fromUri(uri)
        }

        val session = try {
            dependencies.sessionFactory.open(uri, password)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: PdfOpenException) {
            if (generation == loadGeneration) handleOpenFailure(failure)
            return
        } catch (_: Exception) {
            if (generation == loadGeneration) {
                _uiState.value = ReaderUiState.Error(ReaderFailure.UNKNOWN)
            }
            return
        }

        if (generation != loadGeneration) {
            session.close()
            return
        }

        if (session.info.pageCount <= 0) {
            session.close()
            _uiState.value = ReaderUiState.Error(ReaderFailure.CORRUPT)
            return
        }

        detachSession()
        currentSession = session
        loadedUri = uri
        documentPassword = password
        pendingUri = null
        activeUri.value = uri

        val pageCount = session.info.pageCount
        val restoredPage = previousDocument
            ?.lastPageIndex
            ?.coerceIn(0, pageCount - 1)
            ?: 0

        runCatchingCancellable {
            dependencies.recentDocuments.recordOpened(
                uri = uri,
                displayName = displayName,
                pageCount = pageCount,
            )
        }

        _uiState.value = ReaderUiState.Ready(
            uri = uri,
            displayName = displayName,
            info = session.info,
            capabilities = session.capabilities,
            currentPageIndex = restoredPage,
        )

        startOutlineLoad(uri, generation)
    }

    private fun startOutlineLoad(uri: String, generation: Int) {
        outlineJob?.cancel()
        _outline.value = ReaderOutlineState.Loading
        outlineJob = viewModelScope.launch {
            val result = runCatchingCancellable {
                dependencies.outlineReader.read(uri)
            }.getOrNull()

            if (generation != loadGeneration) return@launch

            _outline.value = when {
                result == null -> ReaderOutlineState.Unavailable
                result is com.tkleisas.readpdf.core.pdf.outline.OutlineResult.Available ->
                    ReaderOutlineState.Available(result.entries)

                else -> ReaderOutlineState.Unavailable
            }
        }
    }

    private fun handleOpenFailure(failure: PdfOpenException) {
        _uiState.value = when (failure) {
            is PdfOpenException.PasswordRequired ->
                ReaderUiState.PasswordRequired(passwordRejected = false)

            is PdfOpenException.IncorrectPassword ->
                ReaderUiState.PasswordRequired(passwordRejected = true)

            is PdfOpenException.PasswordNotSupported ->
                ReaderUiState.Error(ReaderFailure.PASSWORD_NOT_SUPPORTED)

            is PdfOpenException.NotFound ->
                ReaderUiState.Error(ReaderFailure.NOT_FOUND)

            is PdfOpenException.PermissionDenied ->
                ReaderUiState.Error(ReaderFailure.PERMISSION_DENIED)

            is PdfOpenException.CorruptDocument ->
                ReaderUiState.Error(ReaderFailure.CORRUPT)

            is PdfOpenException.UnsupportedDocument ->
                ReaderUiState.Error(ReaderFailure.UNSUPPORTED)

            is PdfOpenException.Unknown ->
                ReaderUiState.Error(ReaderFailure.UNKNOWN)
        }
    }

    private fun scheduleProgressSave(uri: String, pageIndex: Int) {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            delay(PROGRESS_DEBOUNCE_MILLIS)
            runCatchingCancellable {
                dependencies.recentDocuments.updateLastPage(uri, pageIndex)
            }
        }
    }

    private fun persistReadyPageNow() {
        val ready = _uiState.value as? ReaderUiState.Ready ?: return
        if (ready.info.pageCount <= 0) return

        viewModelScope.launch {
            runCatchingCancellable {
                dependencies.recentDocuments.updateLastPage(
                    ready.uri,
                    ready.currentPageIndex,
                )
            }
        }
    }

    private suspend fun <T> runCatchingCancellable(block: suspend () -> T): Result<T> {
        return try {
            Result.success(block())
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    private fun detachSession() {
        currentSession?.close()
        currentSession = null
        loadedUri = null
        documentPassword = null
    }

    companion object {
        private const val PROGRESS_DEBOUNCE_MILLIS = 750L

        fun factory(dependencies: ReaderDependencies): ViewModelProvider.Factory {
            return viewModelFactory {
                initializer { ReaderViewModel(dependencies) }
            }
        }
    }
}
