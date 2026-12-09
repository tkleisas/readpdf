package com.tkleisas.readpdf.core.data.bookmarks

import com.tkleisas.readpdf.core.data.clock.AppClock
import com.tkleisas.readpdf.core.data.model.PageBookmark
import com.tkleisas.readpdf.core.data.storage.RawStringStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class PersistentBookmarksRepository(
    private val storage: RawStringStorage,
    private val clock: AppClock = AppClock.Default,
    private val codec: BookmarksCodec = BookmarksCodec(),
) : BookmarksRepository {

    private val mutex = Mutex()

    override fun bookmarks(documentUri: String): Flow<List<PageBookmark>> {
        require(documentUri.isNotBlank()) { "documentUri must not be blank" }
        return storage.value
            .map(codec::decode)
            .map { all -> all.filter { it.documentUri == documentUri }.sortedBy { it.pageIndex } }
            .distinctUntilChanged()
    }

    override suspend fun toggle(documentUri: String, pageIndex: Int): Boolean {
        require(documentUri.isNotBlank()) { "documentUri must not be blank" }
        require(pageIndex >= 0) { "pageIndex must not be negative" }

        var added = false
        mutate { current ->
            val existing = current.firstOrNull {
                it.documentUri == documentUri && it.pageIndex == pageIndex
            }
            if (existing == null) {
                added = true
                (current + PageBookmark(
                    documentUri = documentUri,
                    pageIndex = pageIndex,
                    createdAtEpochMillis = clock.nowMillis(),
                )).sortedWith(BOOKMARK_ORDER)
            } else {
                current.filterNot {
                    it.documentUri == documentUri && it.pageIndex == pageIndex
                }
            }
        }
        return added
    }

    override suspend fun remove(documentUri: String, pageIndex: Int) {
        require(documentUri.isNotBlank()) { "documentUri must not be blank" }
        require(pageIndex >= 0) { "pageIndex must not be negative" }

        mutate { current ->
            current.filterNot { it.documentUri == documentUri && it.pageIndex == pageIndex }
        }
    }

    override suspend fun removeAllForDocument(documentUri: String) {
        require(documentUri.isNotBlank()) { "documentUri must not be blank" }
        mutate { current -> current.filterNot { it.documentUri == documentUri } }
    }

    private suspend fun mutate(transform: (List<PageBookmark>) -> List<PageBookmark>) {
        mutex.withLock {
            val current = codec.decode(storage.value.first())
            val updated = transform(current)
            if (updated != current) {
                storage.write(codec.encode(updated))
            }
        }
    }

    private companion object {
        val BOOKMARK_ORDER = compareBy<PageBookmark>({ it.documentUri }, { it.pageIndex })
    }
}
