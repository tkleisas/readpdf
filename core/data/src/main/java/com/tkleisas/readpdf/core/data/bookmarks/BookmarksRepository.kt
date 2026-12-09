package com.tkleisas.readpdf.core.data.bookmarks

import com.tkleisas.readpdf.core.data.model.PageBookmark
import kotlinx.coroutines.flow.Flow

interface BookmarksRepository {
    fun bookmarks(documentUri: String): Flow<List<PageBookmark>>

    /** Adds the bookmark if absent, removes it if present. Returns true when added. */
    suspend fun toggle(documentUri: String, pageIndex: Int): Boolean

    suspend fun remove(documentUri: String, pageIndex: Int)

    suspend fun removeAllForDocument(documentUri: String)
}
