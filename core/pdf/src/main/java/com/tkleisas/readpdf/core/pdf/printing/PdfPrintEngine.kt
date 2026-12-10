package com.tkleisas.readpdf.core.pdf.printing

import android.content.ContentResolver
import android.content.Context
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PrintDocumentInfo
import com.tkleisas.readpdf.core.pdf.document.PageRenderRequest
import com.tkleisas.readpdf.core.pdf.document.PdfSessionFactory
import com.tkleisas.readpdf.core.pdf.document.RenderMode
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking

internal sealed interface PrintWriteResult {
    data class Finished(val ranges: List<IntRange>) : PrintWriteResult
    data object Cancelled : PrintWriteResult
    data class Failed(val message: String) : PrintWriteResult
}

internal class PdfPrintEngine(
    context: Context,
    private val sessionFactory: PdfSessionFactory,
    private val request: PrintRequest,
) {
    private val resolver = context.applicationContext.contentResolver

    fun documentInfo(): PrintDocumentInfo {
        return PrintDocumentInfo.Builder(request.displayName)
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(request.pageCount)
            .build()
    }

    fun write(
        requested: List<PrintPageRange>,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal,
    ): PrintWriteResult {
        val selection = PrintPageSelectionCalculator.calculate(
            requested = requested,
            pageCount = request.pageCount,
        )
        if (selection.pages.isEmpty()) {
            return PrintWriteResult.Failed("No printable pages were selected")
        }

        return try {
            if (selection.isCompleteDocument && request.password == null) {
                val copied = runCatching { copyOriginal(destination) }.getOrDefault(false)
                if (copied) {
                    return PrintWriteResult.Finished(selection.ranges)
                }
            }

            if (cancellationSignal.isCanceled) {
                return PrintWriteResult.Cancelled
            }

            writeRasterized(selection, destination, cancellationSignal)
            PrintWriteResult.Finished(selection.ranges)
        } catch (_: PrintCancelledException) {
            PrintWriteResult.Cancelled
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            PrintWriteResult.Failed(error.message ?: "Printing failed")
        }
    }

    private fun copyOriginal(destination: ParcelFileDescriptor): Boolean {
        val input = openSource() ?: return false
        input.use { source ->
            FileOutputStream(destination.fileDescriptor).use { output ->
                source.copyTo(output)
            }
        }
        return true
    }

    private fun openSource(): InputStream? {
        val uri = Uri.parse(request.uri)
        return when (uri.scheme) {
            ContentResolver.SCHEME_FILE -> uri.path?.let { FileInputStream(File(it)) }
            else -> resolver.openInputStream(uri)
        }
    }

    private fun writeRasterized(
        selection: PrintPageSelection,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal,
    ) {
        val session = runBlocking {
            sessionFactory.open(request.uri, request.password)
        }

        try {
            val pdf = android.graphics.pdf.PdfDocument()
            try {
                val dpi = request.printResolutionDpi.coerceIn(72, 600)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

                selection.pages.forEachIndexed { outputIndex, sourcePage ->
                    if (cancellationSignal.isCanceled) {
                        throw PrintCancelledException()
                    }
                    val pageSize = session.info.pageSize(sourcePage)
                        ?: throw IllegalStateException("Page $sourcePage is missing")

                    val targetWidth = (pageSize.widthPoints / 72f * dpi)
                        .roundToInt().coerceAtLeast(1)
                    val targetHeight = (pageSize.heightPoints / 72f * dpi)
                        .roundToInt().coerceAtLeast(1)
                    val bitmap = runBlocking {
                        session.renderPage(
                            PageRenderRequest(
                                pageIndex = sourcePage,
                                targetWidthPx = targetWidth,
                                targetHeightPx = targetHeight,
                                renderMode = RenderMode.PRINT,
                            ),
                        )
                    }

                    try {
                        val pageInfo = android.graphics.pdf.PdfDocument.PageInfo.Builder(
                            pageSize.widthPoints.roundToInt().coerceAtLeast(1),
                            pageSize.heightPoints.roundToInt().coerceAtLeast(1),
                            outputIndex + 1,
                        ).create()
                        val outputPage = pdf.startPage(pageInfo)
                        outputPage.canvas.drawBitmap(
                            bitmap,
                            null,
                            RectF(
                                0f,
                                0f,
                                pageInfo.pageWidth.toFloat(),
                                pageInfo.pageHeight.toFloat(),
                            ),
                            paint,
                        )
                        pdf.finishPage(outputPage)
                    } finally {
                        bitmap.recycle()
                    }
                }

                FileOutputStream(destination.fileDescriptor).use { output ->
                    output.channel.truncate(0)
                    pdf.writeTo(output)
                }
            } finally {
                pdf.close()
            }
        } finally {
            session.close()
        }
    }

    private class PrintCancelledException : RuntimeException("Printing was cancelled")
}
