package com.tkleisas.readpdf.core.pdf.document

import android.graphics.Bitmap
import com.tkleisas.readpdf.core.pdf.geometry.PagePoint

/**
 * An open PDF document. Implementations serialize all renderer access on a
 * dedicated worker because platform PdfRenderer instances are not thread-safe.
 *
 * Callers must close the session when done. Rich-text methods return empty/null
 * by default on legacy backends; consumers should check [capabilities] first.
 */
interface PdfDocumentSession : AutoCloseable {
    val info: PdfDocumentInfo
    val capabilities: PdfCapabilities

    suspend fun renderPage(request: PageRenderRequest): Bitmap

    suspend fun searchPage(pageIndex: Int, query: String): List<TextMatch> = emptyList()

    suspend fun selectText(
        pageIndex: Int,
        start: PagePoint,
        end: PagePoint,
    ): TextSelection? = null

    suspend fun pageLinks(pageIndex: Int): List<PdfLink> = emptyList()
}
