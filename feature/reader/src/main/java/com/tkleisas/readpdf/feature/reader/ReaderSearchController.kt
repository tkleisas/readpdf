package com.tkleisas.readpdf.feature.reader

import com.tkleisas.readpdf.core.pdf.document.PdfDocumentSession
import kotlinx.coroutines.CancellationException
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
 *
 * Search results are capped and published in page batches instead of copying
 * the entire accumulated list after every page. This keeps a common query in a
 * large document from causing unbounded allocation and recomposition.
 */
internal class ReaderSearchController(
    private val scope: CoroutineScope,
    private val maxMatches: Int = DEFAULT_MAX_MATCHES,
    private val sessionProvider: () -> PdfDocumentSession?,
) {
    init {
        require(maxMatches > 0) { "maxMatches must be positive" }
    }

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
        val hits = ArrayList<SearchHit>(minOf(maxMatches, INITIAL_CAPACITY))
        var hitId = 0L
        var searchedPages = 0
        var truncated = false

        try {
            for (pageIndex in 0 until ready.info.pageCount) {
                if (_state.value.query != query) return
                val matches = session.searchPage(pageIndex, query)
                if (_state.value.query != query) return
                for ((occurrence, match) in matches.withIndex()) {
                    if (match.bounds.isEmpty()) continue
                    if (hits.size >= maxMatches) {
                        truncated = true
                        break
                    }
                    hits += SearchHit(
                        id = hitId++,
                        pageIndex = pageIndex,
                        bounds = match.bounds,
                        occurrenceOnPage = occurrence,
                    )
                }

                searchedPages = pageIndex + 1
                if (truncated) {
                    publish(
                        query = query,
                        hits = hits,
                        searchedPages = searchedPages,
                        totalPages = ready.info.pageCount,
                        isSearching = false,
                        truncated = true,
                    )
                    return
                }

                if (searchedPages % PUBLISH_EVERY_PAGES == 0) {
                    publish(
                        query = query,
                        hits = hits,
                        searchedPages = searchedPages,
                        totalPages = ready.info.pageCount,
                        isSearching = true,
                        truncated = false,
                    )
                }
                yield()
            }

            if (_state.value.query != query) return
            publish(
                query = query,
                hits = hits,
                searchedPages = searchedPages,
                totalPages = ready.info.pageCount,
                isSearching = false,
                truncated = truncated,
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            if (_state.value.query == query) {
                _state.value = _state.value.copy(isSearching = false)
            }
        }
    }

    private fun publish(
        query: String,
        hits: List<SearchHit>,
        searchedPages: Int,
        totalPages: Int,
        isSearching: Boolean,
        truncated: Boolean,
    ) {
        val previous = _state.value
        val currentIndex = when {
            hits.isEmpty() -> -1
            previous.query == query && previous.currentHitIndex in hits.indices ->
                previous.currentHitIndex

            else -> 0
        }
        _state.value = ReaderSearchState(
            query = query,
            isSearching = isSearching,
            searchedPageCount = searchedPages,
            totalPageCount = totalPages,
            hits = hits.toList(),
            currentHitIndex = currentIndex,
            truncated = truncated,
        )
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MILLIS = 300L
        const val PUBLISH_EVERY_PAGES = 8
        const val INITIAL_CAPACITY = 64
        const val DEFAULT_MAX_MATCHES = 1_000
    }
}
