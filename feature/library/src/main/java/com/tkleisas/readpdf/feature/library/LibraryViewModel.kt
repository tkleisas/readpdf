package com.tkleisas.readpdf.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.tkleisas.readpdf.core.data.bookmarks.BookmarksRepository
import com.tkleisas.readpdf.core.data.document.DocumentPermissionManager
import com.tkleisas.readpdf.core.data.model.RecentDocument
import com.tkleisas.readpdf.core.data.recents.RecentDocumentsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibraryDependencies(
    val recentDocuments: RecentDocumentsRepository,
    val bookmarks: BookmarksRepository,
    val permissions: DocumentPermissionManager,
)

data class LibraryUiState(
    val documents: List<RecentDocument> = emptyList(),
    val isLoading: Boolean = true,
)

class LibraryViewModel(
    private val dependencies: LibraryDependencies,
) : ViewModel() {

    val uiState = dependencies.recentDocuments.documents
        .map { documents ->
            LibraryUiState(documents = documents, isLoading = false)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = LibraryUiState(),
        )

    fun remove(document: RecentDocument) {
        viewModelScope.launch {
            runCatching { dependencies.recentDocuments.remove(document.uri) }
            runCatching { dependencies.bookmarks.removeAllForDocument(document.uri) }
            dependencies.permissions.releaseReadPermission(document.uri)
        }
    }

    companion object {
        fun factory(dependencies: LibraryDependencies): ViewModelProvider.Factory {
            return viewModelFactory {
                initializer { LibraryViewModel(dependencies) }
            }
        }
    }
}
