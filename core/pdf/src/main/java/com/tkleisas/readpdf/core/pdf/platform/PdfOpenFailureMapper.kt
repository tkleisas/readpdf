package com.tkleisas.readpdf.core.pdf.platform

import com.tkleisas.readpdf.core.pdf.document.PdfOpenException
import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.coroutines.CancellationException

internal object PdfOpenFailureMapper {

    fun map(
        error: Throwable,
        backend: PdfBackendKind,
        passwordSupplied: Boolean,
    ): PdfOpenException {
        if (error is CancellationException) throw error
        if (error is PdfOpenException) return error

        return when (error) {
            is SecurityException -> when {
                backend == PdfBackendKind.LEGACY -> PdfOpenException.PasswordNotSupported(error)
                passwordSupplied -> PdfOpenException.IncorrectPassword(error)
                else -> PdfOpenException.PasswordRequired(error)
            }

            is FileNotFoundException -> PdfOpenException.NotFound(error)
            is IOException -> PdfOpenException.CorruptDocument(error)
            is IllegalArgumentException -> PdfOpenException.CorruptDocument(error)
            is UnsupportedOperationException -> PdfOpenException.UnsupportedDocument(error)
            else -> PdfOpenException.Unknown(error)
        }
    }
}
