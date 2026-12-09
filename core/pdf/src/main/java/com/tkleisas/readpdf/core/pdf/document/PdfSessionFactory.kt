package com.tkleisas.readpdf.core.pdf.document

interface PdfSessionFactory {
    /**
     * Opens [uri] read-only. Throws [PdfOpenException] subclasses for expected
     * failures so the UI can present a specific recovery action.
     */
    suspend fun open(uri: String, password: String? = null): PdfDocumentSession
}
