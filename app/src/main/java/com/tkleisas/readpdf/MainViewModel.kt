package com.tkleisas.readpdf

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.StateFlow

class MainViewModel(
    private val savedState: SavedStateHandle,
) : ViewModel() {

    val documentUri: StateFlow<String?> = savedState.getStateFlow(
        key = DOCUMENT_URI_KEY,
        initialValue = null,
    )

    fun openDocument(uri: String) {
        require(uri.isNotBlank()) { "uri must not be blank" }
        savedState[DOCUMENT_URI_KEY] = uri
    }

    fun closeDocument() {
        savedState[DOCUMENT_URI_KEY] = null
    }

    private companion object {
        const val DOCUMENT_URI_KEY = "document_uri"
    }
}
