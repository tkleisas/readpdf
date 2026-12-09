package com.tkleisas.readpdf.core.pdf.platform

import android.graphics.Bitmap
import android.graphics.Matrix
import com.tkleisas.readpdf.core.pdf.document.PdfCapabilities
import com.tkleisas.readpdf.core.pdf.document.PdfLink
import com.tkleisas.readpdf.core.pdf.document.RenderMode
import com.tkleisas.readpdf.core.pdf.document.TextMatch
import com.tkleisas.readpdf.core.pdf.document.TextSelection
import com.tkleisas.readpdf.core.pdf.geometry.PagePoint
import com.tkleisas.readpdf.core.pdf.geometry.PdfPageSize

/**
 * Adapts the three unrelated platform renderer generations to one internal
 * surface. Every method is called on the owning session's single render thread.
 */
internal interface RendererAdapter : AutoCloseable {
    val pageCount: Int
    val capabilities: PdfCapabilities

    fun pageSize(pageIndex: Int): PdfPageSize

    fun openPage(pageIndex: Int): PageAdapter
}

internal interface PageAdapter : AutoCloseable {
    val widthPoints: Int
    val heightPoints: Int

    fun render(bitmap: Bitmap, matrix: Matrix, renderMode: RenderMode)

    fun search(query: String): List<TextMatch> = emptyList()

    fun select(start: PagePoint, end: PagePoint): TextSelection? = null

    fun links(): List<PdfLink> = emptyList()
}
