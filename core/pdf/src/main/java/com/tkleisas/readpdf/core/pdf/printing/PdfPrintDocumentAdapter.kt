package com.tkleisas.readpdf.core.pdf.printing

import android.content.Context
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import com.tkleisas.readpdf.core.pdf.document.PdfSessionFactory

/**
 * Thin platform callback adapter. All print work lives in [PdfPrintEngine] so
 * it can be tested without the framework's package-private callbacks.
 */
class PdfPrintDocumentAdapter(
    private val context: Context,
    sessionFactory: PdfSessionFactory,
    request: PrintRequest,
) : PrintDocumentAdapter() {

    private val engine = PdfPrintEngine(context, sessionFactory, request)

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes?,
        cancellationSignal: CancellationSignal,
        callback: LayoutResultCallback,
        extras: Bundle?,
    ) {
        if (cancellationSignal.isCanceled) {
            callback.onLayoutCancelled()
            return
        }
        callback.onLayoutFinished(
            engine.documentInfo(),
            oldAttributes != newAttributes,
        )
    }

    override fun onWrite(
        pages: Array<PageRange>,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal,
        callback: WriteResultCallback,
    ) {
        val result = engine.write(
            requested = pages.map { PrintPageRange(it.start, it.end) },
            destination = destination,
            cancellationSignal = cancellationSignal,
        )
        when (result) {
            is PrintWriteResult.Finished -> {
                val ranges = result.ranges
                    .map { PageRange(it.first, it.last) }
                    .toTypedArray()
                callback.onWriteFinished(ranges)
            }

            PrintWriteResult.Cancelled -> callback.onWriteCancelled()
            is PrintWriteResult.Failed -> callback.onWriteFailed(
                context.getString(com.tkleisas.readpdf.core.pdf.R.string.print_failed),
            )
        }
    }
}
