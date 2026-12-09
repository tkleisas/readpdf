package com.tkleisas.readpdf.core.pdf.platform

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Point
import android.graphics.pdf.LoadParams
import android.graphics.pdf.PdfRenderer
import android.graphics.pdf.models.selection.SelectionBoundary
import android.annotation.SuppressLint
import com.tkleisas.readpdf.core.pdf.document.PdfCapabilities
import com.tkleisas.readpdf.core.pdf.document.PdfLink
import com.tkleisas.readpdf.core.pdf.document.RenderMode
import com.tkleisas.readpdf.core.pdf.document.TextMatch
import com.tkleisas.readpdf.core.pdf.document.TextSelection
import com.tkleisas.readpdf.core.pdf.geometry.PagePoint
import com.tkleisas.readpdf.core.pdf.geometry.PdfPageSize
import kotlin.math.roundToInt

@SuppressLint("NewApi")
internal class ModernRendererAdapter private constructor(
    private val renderer: PdfRenderer,
) : RendererAdapter {

    override val pageCount: Int
        get() = renderer.pageCount

    override val capabilities: PdfCapabilities = PdfCapabilities.modern()

    override fun pageSize(pageIndex: Int): PdfPageSize {
        return renderer.openPage(pageIndex).use { page ->
            PdfPageSize(page.width.toFloat(), page.height.toFloat())
        }
    }

    override fun openPage(pageIndex: Int): PageAdapter {
        return ModernPageAdapter(renderer.openPage(pageIndex))
    }

    override fun close() {
        renderer.close()
    }

    companion object {
        fun open(pfd: android.os.ParcelFileDescriptor, password: String?): ModernRendererAdapter {
            val renderer = if (password == null) {
                PdfRenderer(pfd)
            } else {
                PdfRenderer(
                    pfd,
                    LoadParams.Builder().setPassword(password).build(),
                )
            }
            return ModernRendererAdapter(renderer)
        }
    }
}

@SuppressLint("NewApi")
private class ModernPageAdapter(
    private val page: PdfRenderer.Page,
) : PageAdapter {

    override val widthPoints: Int
        get() = page.width

    override val heightPoints: Int
        get() = page.height

    override fun render(bitmap: Bitmap, matrix: Matrix, renderMode: RenderMode) {
        page.render(bitmap, null, matrix, renderMode.toPlatformRenderMode())
    }

    override fun search(query: String): List<TextMatch> {
        return page.searchText(query).mapNotNull { it.toTextMatch() }
    }

    override fun select(start: PagePoint, end: PagePoint): TextSelection? {
        val selection = page.selectContent(
            SelectionBoundary(Point(start.x.roundToInt(), start.y.roundToInt())),
            SelectionBoundary(Point(end.x.roundToInt(), end.y.roundToInt())),
        )
        return selection?.toTextSelection()
    }

    override fun links(): List<PdfLink> {
        return page.linkContents.mapNotNull { it.toPdfLink() } +
            page.gotoLinks.mapNotNull { it.toPdfLink() }
    }

    override fun close() {
        page.close()
    }
}
