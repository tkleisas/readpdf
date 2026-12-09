package com.tkleisas.readpdf.core.data.recents

import com.tkleisas.readpdf.core.data.clock.AppClock
import com.tkleisas.readpdf.core.data.model.RecentDocument
import com.tkleisas.readpdf.core.data.storage.RawStringStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class PersistentRecentDocumentsRepository(
    private val storage: RawStringStorage,
    private val clock: AppClock = AppClock.Default,
    private val maxDocuments: Int = DEFAULT_MAX_DOCUMENTS,
    private val codec: RecentDocumentsCodec = RecentDocumentsCodec(),
) : RecentDocumentsRepository {

    init {
        require(maxDocuments > 0) { "maxDocuments must be positive" }
    }

    private val mutex = Mutex()

    override val documents: Flow<List<RecentDocument>> = storage.value
        .map(codec::decode)
        .distinctUntilChanged()

    override suspend fun recordOpened(uri: String, displayName: String, pageCount: Int) {
        require(uri.isNotBlank()) { "uri must not be blank" }
        require(displayName.isNotBlank()) { "displayName must not be blank" }
        require(pageCount >= 0) { "pageCount must not be negative" }

        mutate { current ->
            val existing = current.firstOrNull { it.uri == uri }
            val preservedPage = existing?.lastPageIndex ?: 0
            val safePage = if (pageCount == 0) 0 else preservedPage.coerceIn(0, pageCount - 1)
            val opened = RecentDocument(
                uri = uri,
                displayName = displayName,
                pageCount = pageCount,
                lastPageIndex = safePage,
                lastOpenedAtEpochMillis = clock.nowMillis(),
            )
            (listOf(opened) + current.filterNot { it.uri == uri }).take(maxDocuments)
        }
    }

    override suspend fun updateLastPage(uri: String, pageIndex: Int) {
        require(uri.isNotBlank()) { "uri must not be blank" }

        mutate { current ->
            val index = current.indexOfFirst { it.uri == uri }
            if (index < 0) return@mutate current

            val document = current[index]
            val safePage = if (document.pageCount == 0) {
                0
            } else {
                pageIndex.coerceIn(0, document.pageCount - 1)
            }
            if (document.lastPageIndex == safePage) {
                current
            } else {
                current.toMutableList().apply {
                    this[index] = document.copy(lastPageIndex = safePage)
                }
            }
        }
    }

    override suspend fun remove(uri: String) {
        require(uri.isNotBlank()) { "uri must not be blank" }
        mutate { current -> current.filterNot { it.uri == uri } }
    }

    override suspend fun clear() {
        mutate { emptyList() }
    }

    private suspend fun mutate(transform: (List<RecentDocument>) -> List<RecentDocument>) {
        mutex.withLock {
            val current = codec.decode(storage.value.first())
            val updated = transform(current)
            if (updated != current) {
                storage.write(codec.encode(updated))
            }
        }
    }

    companion object {
        const val DEFAULT_MAX_DOCUMENTS = 20
    }
}
