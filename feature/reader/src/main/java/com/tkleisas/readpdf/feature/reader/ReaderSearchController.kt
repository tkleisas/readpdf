package com.tkleisas.readpdf.feature.reader

import com.tkleisas.readpdf.core.pdf.document.PdfDocumentSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

/**
 * Owns query debouncing, page-by-page document search, and result navigation.
 * Rendering and document lifecycle remain in ReaderViewModel.
 */
internal class ReaderSearchController(
    private val scope: CoroutineScope,
    private val sessionProvider: () -> PdfDocumentSession?,
) {
    private val _state = MutableStateFlow(ReaderSearchState())
    val state = _state.asStateFlow()

    private var searchJob: Job? = null

    fun setQuery(query: String, ready: ReaderUiState.Ready?) {
        searchJob?.cancel()
        if (ready == null || !ready.capabilities.textSearch) {
            clear()
            return
        }
        if (query.isBlank()) {
            clear()
            return
        }

        _state.value = ReaderSearchState(
            query = query,
            isSearching = true,
            totalPageCount = ready.info.pageCount,
        )

        searchJob = scope.launch {
            delay(SEARCH_DEBOUNCE_MILLIS)
            runSearch(ready, query)
        }
    }

    fun next() {
        val current = _state.value
        if (current.hits.isEmpty()) return
        _state.value = current.copy(
            currentHitIndex = (current.currentHitIndex + 1).mod(current.hits.size),
        )
    }

    fun previous() {
        val current = _state.value
        if (current.hits.isEmpty()) return
        _state.value = current.copy(
            currentHitIndex = if (current.currentHitIndex <= 0) {
                current.hits.lastIndex
            } else {
                current.currentHitIndex - 1
            },
        )
    }

    fun select(index: Int) {
        val current = _state.value
        if (index !in current.hits.indices) return
        _state.value = current.copy(currentHitIndex = index)
    }

    fun clear() {
        searchJob?.cancel()
        _state.value = ReaderSearchState()
    }

    private suspend fun runSearch(ready: ReaderUiState.Ready, query: String) {
        val session = sessionProvider() ?: return
        val hits = ArrayList<SearchHit>()
        var hitId = 0L
        var currentIndex = -1

        try {
            for (pageIndex in 0 until ready.info.pageCount) {
                if (_state.value.query != query) return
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

                _state.value = ReaderSearchState(
                    query = query,
                    isSearching = true,
                    searchedPageCount = pageIndex + 1,
                    totalPageCount = ready.info.pageCount,
                    hits = hits.toList(),
                    currentHitIndex = currentIndex,
                )
                yield()
            }

            if (_state.value.query != query) return
            _state.value = ReaderSearchState(
                query = query,
                isSearching = false,
                searchedPageCount = ready.info.pageCount,
                totalPageCount = ready.info.pageCount,
                hits = hits.toList(),
                currentHitIndex = if (hits.isEmpty()) -1 else currentIndex.coerceAtLeast(0),
            )
        } catch (_: Exception) {
            if (_state.value.query == query) {
                _state.value = _state.value.copy(isSearching = false)
            }
        }
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MILLIS = 300L
    }
}
