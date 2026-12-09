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
import kotlinx.coroutines.yield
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

    private val _search = MutableStateFlow(ReaderSearchState())
    val search = _search.asStateFlow()

    var currentSession: PdfDocumentSession? = null
        private set

    private var loadedUri: String? = null
    private var documentPassword: String? = null
    private var pendingUri: String? = null
    private var loadJob: Job? = null
    private var progressJob: Job? = null
    private var outlineJob: Job? = null
    private var searchJob: Job? = null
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
            runCatching {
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
        searchJob?.cancel()
        val ready = _uiState.value as? ReaderUiState.Ready
            ?: return clearSearch()
        if (!ready.capabilities.textSearch) {
            clearSearch()
            return
        }

        if (query.isBlank()) {
            clearSearch()
            return
        }

        _search.value = ReaderSearchState(
            query = query,
            isSearching = true,
            totalPageCount = ready.info.pageCount,
            searchedPageCount = 0,
        )

        val generation = loadGeneration
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MILLIS)
            runSearch(
                ready = ready,
                query = query,
                generation = generation,
            )
        }
    }

    fun nextSearchHit() {
        val state = _search.value
        if (state.hits.isEmpty()) return
        val next = (state.currentHitIndex + 1).mod(state.hits.size)
        _search.value = state.copy(currentHitIndex = next)
    }

    fun previousSearchHit() {
        val state = _search.value
        if (state.hits.isEmpty()) return
        val previous = if (state.currentHitIndex <= 0) {
            state.hits.lastIndex
        } else {
            state.currentHitIndex - 1
        }
        _search.value = state.copy(currentHitIndex = previous)
    }

    fun selectSearchHit(index: Int) {
        val state = _search.value
        if (index !in state.hits.indices) return
        _search.value = state.copy(currentHitIndex = index)
    }

    fun clearSearch() {
        searchJob?.cancel()
        _search.value = ReaderSearchState()
    }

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
        searchJob?.cancel()
        persistReadyPageNow()

        detachSession()
        loadedUri = null
        pendingUri = null
        activeUri.value = null
        _outline.value = ReaderOutlineState.Idle
        _search.value = ReaderSearchState()
        _uiState.value = ReaderUiState.Idle
    }

    override fun onCleared() {
        loadGeneration += 1
        loadJob?.cancel()
        progressJob?.cancel()
        outlineJob?.cancel()
        searchJob?.cancel()
        detachSession()
        super.onCleared()
    }

    private fun prepareForLoad(uri: String) {
        loadGeneration += 1
        loadJob?.cancel()
        progressJob?.cancel()
        outlineJob?.cancel()
        searchJob?.cancel()
        persistReadyPageNow()
        detachSession()

        pendingUri = uri
        activeUri.value = null
        _outline.value = ReaderOutlineState.Idle
        _search.value = ReaderSearchState()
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
        val previousDocument = runCatching {
            dependencies.recentDocuments.documents.first()
                .firstOrNull { it.uri == uri }
        }.getOrNull()

        val displayName = runCatching {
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

        runCatching {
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

    private suspend fun runSearch(
        ready: ReaderUiState.Ready,
        query: String,
        generation: Int,
    ) {
        val session = currentSession ?: return
        val hits = ArrayList<SearchHit>()
        var hitId = 0L
        var currentIndex = -1

        try {
            for (pageIndex in 0 until ready.info.pageCount) {
                if (generation != loadGeneration || _search.value.query != query) return
                val matches = session.searchPage(pageIndex, query)
                matches.forEachIndexed { occurrence, match ->
                    if (match.bounds.isNotEmpty()) {
                        hits += SearchHit(
                            id = hitId++,
                            pageIndex = pageIndex,
                            bounds = match.bounds,
                            occurrenceOnPage = occurrence,
                        )
                    }
                }
                if (currentIndex < 0 && hits.isNotEmpty()) currentIndex = 0

                _search.value = ReaderSearchState(
                    query = query,
                    isSearching = true,
                    searchedPageCount = pageIndex + 1,
                    totalPageCount = ready.info.pageCount,
                    hits = hits.toList(),
                    currentHitIndex = currentIndex,
                )
                yield()
            }

            if (generation != loadGeneration || _search.value.query != query) return
            _search.value = ReaderSearchState(
                query = query,
                isSearching = false,
                searchedPageCount = ready.info.pageCount,
                totalPageCount = ready.info.pageCount,
                hits = hits.toList(),
                currentHitIndex = if (hits.isEmpty()) -1 else currentIndex.coerceAtLeast(0),
            )
        } catch (_: Exception) {
            if (generation == loadGeneration && _search.value.query == query) {
                _search.value = _search.value.copy(isSearching = false)
            }
        }
    }

    private fun startOutlineLoad(uri: String, generation: Int) {
        outlineJob?.cancel()
        _outline.value = ReaderOutlineState.Loading
        outlineJob = viewModelScope.launch {
            val result = runCatching {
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
            runCatching {
                dependencies.recentDocuments.updateLastPage(uri, pageIndex)
            }
        }
    }

    private fun persistReadyPageNow() {
        val ready = _uiState.value as? ReaderUiState.Ready ?: return
        if (ready.info.pageCount <= 0) return

        viewModelScope.launch {
            runCatching {
                dependencies.recentDocuments.updateLastPage(
                    ready.uri,
                    ready.currentPageIndex,
                )
            }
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
        private const val SEARCH_DEBOUNCE_MILLIS = 300L

        fun factory(dependencies: ReaderDependencies): ViewModelProvider.Factory {
            return viewModelFactory {
                initializer { ReaderViewModel(dependencies) }
            }
        }
    }
}
