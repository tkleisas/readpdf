package com.tkleisas.readpdf.core.pdf.document

sealed class PdfOpenException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause) {

    /** The document is encrypted and a password must be supplied. */
    class PasswordRequired(cause: Throwable? = null) :
        PdfOpenException("This PDF is password protected", cause)

    /** A password was supplied but the document rejected it. */
    class IncorrectPassword(cause: Throwable? = null) :
        PdfOpenException("The password is incorrect", cause)

    /** This Android version/backend cannot open encrypted documents. */
    class PasswordNotSupported(cause: Throwable? = null) :
        PdfOpenException("Password-protected PDFs are not supported on this device", cause)

    class PermissionDenied(cause: Throwable? = null) :
        PdfOpenException("The document cannot be read", cause)

    class NotFound(cause: Throwable? = null) :
        PdfOpenException("The PDF was moved, deleted, or is no longer accessible", cause)

    class CorruptDocument(cause: Throwable? = null) :
        PdfOpenException("The PDF is damaged or invalid", cause)

    class UnsupportedDocument(cause: Throwable? = null) :
        PdfOpenException("This PDF uses an unsupported feature", cause)

    class Unknown(cause: Throwable? = null) :
        PdfOpenException("The document could not be opened", cause)
}
