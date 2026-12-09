package com.tkleisas.readpdf.core.data.recents

import com.tkleisas.readpdf.core.data.model.RecentDocument
import kotlinx.coroutines.flow.Flow

interface RecentDocumentsRepository {
    val documents: Flow<List<RecentDocument>>

    suspend fun recordOpened(uri: String, displayName: String, pageCount: Int)

    suspend fun updateLastPage(uri: String, pageIndex: Int)

    suspend fun remove(uri: String)

    suspend fun clear()
}
