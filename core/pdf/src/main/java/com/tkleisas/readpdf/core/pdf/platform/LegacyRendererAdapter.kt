package com.tkleisas.readpdf.core.pdf.platform

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import com.tkleisas.readpdf.core.pdf.document.PdfCapabilities
import com.tkleisas.readpdf.core.pdf.document.RenderMode
import com.tkleisas.readpdf.core.pdf.geometry.PdfPageSize

internal class LegacyRendererAdapter(
    private val renderer: PdfRenderer,
) : RendererAdapter {

    override val pageCount: Int
        get() = renderer.pageCount

    override val capabilities: PdfCapabilities = PdfCapabilities.legacy()

    override fun pageSize(pageIndex: Int): PdfPageSize {
        return renderer.openPage(pageIndex).use { page ->
            PdfPageSize(page.width.toFloat(), page.height.toFloat())
        }
    }

    override fun openPage(pageIndex: Int): PageAdapter {
        return LegacyPageAdapter(renderer.openPage(pageIndex))
    }

    override fun close() {
        renderer.close()
    }
}

private class LegacyPageAdapter(
    private val page: PdfRenderer.Page,
) : PageAdapter {

    override val widthPoints: Int
        get() = page.width

    override val heightPoints: Int
        get() = page.height

    override fun render(bitmap: Bitmap, matrix: Matrix, renderMode: RenderMode) {
        page.render(bitmap, null, matrix, renderMode.toPlatformRenderMode())
    }

    override fun close() {
        page.close()
    }
}
