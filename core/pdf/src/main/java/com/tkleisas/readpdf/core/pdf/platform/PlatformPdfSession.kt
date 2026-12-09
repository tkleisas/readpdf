package com.tkleisas.readpdf.core.pdf.platform

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import com.tkleisas.readpdf.core.pdf.document.PageRenderRequest
import com.tkleisas.readpdf.core.pdf.document.PdfCapabilities
import com.tkleisas.readpdf.core.pdf.document.PdfDocumentInfo
import com.tkleisas.readpdf.core.pdf.document.PdfDocumentSession
import com.tkleisas.readpdf.core.pdf.document.PdfLink
import com.tkleisas.readpdf.core.pdf.document.TextMatch
import com.tkleisas.readpdf.core.pdf.document.TextSelection
import com.tkleisas.readpdf.core.pdf.geometry.PagePoint
import com.tkleisas.readpdf.core.pdf.geometry.PageRect
import java.util.concurrent.ExecutorService
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext

internal class PlatformPdfSession(
    private val executor: ExecutorService,
    private val backend: RendererAdapter,
    override val info: PdfDocumentInfo,
) : PdfDocumentSession {

    private val dispatcher = executor.asCoroutineDispatcher()
    private val closed = AtomicBoolean(false)

    override val capabilities: PdfCapabilities
        get() = backend.capabilities

    override suspend fun renderPage(request: PageRenderRequest): Bitmap = withContext(dispatcher) {
        ensureOpen()
        validatePage(request.pageIndex)

        backend.openPage(request.pageIndex).use { page ->
            val sourceRect = request.sourceRect ?: PageRect(
                left = 0f,
                top = 0f,
                right = page.widthPoints.toFloat(),
                bottom = page.heightPoints.toFloat(),
            )

            val bitmap = Bitmap.createBitmap(
                request.targetWidthPx,
                request.targetHeightPx,
                Bitmap.Config.ARGB_8888,
            )
            try {
                bitmap.eraseColor(Color.WHITE)

                val scaleX = request.targetWidthPx / sourceRect.width
                val scaleY = request.targetHeightPx / sourceRect.height
                val matrix = Matrix().apply {
                    setScale(scaleX, scaleY)
                    postTranslate(-sourceRect.left * scaleX, -sourceRect.top * scaleY)
                }

                page.render(bitmap, matrix, request.renderMode)
                bitmap
            } catch (throwable: Throwable) {
                bitmap.recycle()
                throw throwable
            }
        }
    }

    override suspend fun searchPage(pageIndex: Int, query: String): List<TextMatch> =
        withContext(dispatcher) {
            ensureOpen()
            if (!capabilities.textSearch || query.isBlank()) return@withContext emptyList()
            validatePage(pageIndex)
            backend.openPage(pageIndex).use { page -> page.search(query) }
        }

    override suspend fun selectText(
        pageIndex: Int,
        start: PagePoint,
        end: PagePoint,
    ): TextSelection? = withContext(dispatcher) {
        ensureOpen()
        if (!capabilities.textSelection) return@withContext null
        validatePage(pageIndex)
        backend.openPage(pageIndex).use { page -> page.select(start, end) }
    }

    override suspend fun pageLinks(pageIndex: Int): List<PdfLink> = withContext(dispatcher) {
        ensureOpen()
        if (!capabilities.links) return@withContext emptyList()
        validatePage(pageIndex)
        backend.openPage(pageIndex).use { page -> page.links() }
    }

    override fun close() {
        if (closed.compareAndSet(false, true)) {
            executor.execute {
                try {
                    backend.close()
                } finally {
                    executor.shutdown()
                }
            }
        }
    }

    private fun ensureOpen() {
        check(!closed.get()) { "The PDF session is closed" }
    }

    private fun validatePage(pageIndex: Int) {
        require(pageIndex in 0 until info.pageCount) {
            "Page $pageIndex is outside 0..${info.pageCount - 1}"
        }
    }
}
