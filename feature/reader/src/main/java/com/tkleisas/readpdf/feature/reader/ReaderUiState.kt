package com.tkleisas.readpdf.feature.reader

import com.tkleisas.readpdf.core.pdf.document.PdfCapabilities
import com.tkleisas.readpdf.core.pdf.document.PdfDocumentInfo

sealed interface ReaderUiState {
    data object Idle : ReaderUiState

    data object Loading : ReaderUiState

    data class PasswordRequired(
        val passwordRejected: Boolean,
    ) : ReaderUiState

    data class Error(
        val failure: ReaderFailure,
    ) : ReaderUiState

    data class Ready(
        val uri: String,
        val displayName: String,
        val info: PdfDocumentInfo,
        val capabilities: PdfCapabilities,
        val currentPageIndex: Int,
    ) : ReaderUiState
}

enum class ReaderFailure {
    NOT_FOUND,
    PERMISSION_DENIED,
    CORRUPT,
    UNSUPPORTED,
    PASSWORD_NOT_SUPPORTED,
    UNKNOWN,
}
