package com.tkleisas.readpdf.core.pdf.printing

import android.content.Context
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import com.tkleisas.readpdf.core.pdf.document.PdfSessionFactory
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.ThreadFactory

/**
 * Thin platform callback adapter. All print work lives in [PdfPrintEngine] so
 * it can be tested without the framework's package-private callbacks.
 *
 * [onWrite] only starts a background job and returns. The platform callback is
 * invoked once, on the main thread, when the job finishes, fails, or is
 * cancelled.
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
        if (cancellationSignal.isCanceled) {
            callback.onWriteCancelled()
            return
        }

        val requested = pages.map { PrintPageRange(it.start, it.end) }
        val worker = Executors.newSingleThreadExecutor(
            ThreadFactory { runnable ->
                Thread(runnable, "readpdf-print").apply { isDaemon = true }
            },
        )
        val mainExecutor = Executor { command ->
            Handler(Looper.getMainLooper()).post(command)
        }
        val runner = PdfPrintWriteRunner(
            workExecutor = worker,
            callbackExecutor = mainExecutor,
            writer = {
                engine.write(
                    requested = requested,
                    destination = destination,
                    cancellationSignal = cancellationSignal,
                )
            },
            callback = { result -> deliver(result, callback) },
        )

        try {
            runner.submit()
        } finally {
            // The task is already queued; the executor terminates after it runs.
            worker.shutdown()
        }
    }

    private fun deliver(result: PrintWriteResult, callback: WriteResultCallback) {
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
