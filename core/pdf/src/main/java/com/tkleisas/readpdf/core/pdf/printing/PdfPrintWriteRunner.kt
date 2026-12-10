package com.tkleisas.readpdf.core.pdf.printing

import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException

/**
 * Runs one print write on [workExecutor] and delivers exactly one result on
 * [callbackExecutor]. The caller never performs document I/O itself, so the
 * platform's main-thread `onWrite` callback returns immediately.
 */
internal class PdfPrintWriteRunner(
    private val workExecutor: Executor,
    private val callbackExecutor: Executor,
    private val writer: () -> PrintWriteResult,
    private val callback: (PrintWriteResult) -> Unit,
) {
    private val completed = AtomicBoolean(false)

    fun submit() {
        try {
            workExecutor.execute(::executeWrite)
        } catch (error: RejectedExecutionException) {
            complete(PrintWriteResult.Failed(error.message ?: "Printing failed"))
        }
    }

    private fun executeWrite() {
        val result = try {
            writer()
        } catch (cancellation: CancellationException) {
            PrintWriteResult.Cancelled
        } catch (error: Exception) {
            PrintWriteResult.Failed(error.message ?: "Printing failed")
        }
        complete(result)
    }

    private fun complete(result: PrintWriteResult) {
        if (!completed.compareAndSet(false, true)) return
        try {
            callbackExecutor.execute { callback(result) }
        } catch (_: RejectedExecutionException) {
            callback(result)
        }
    }
}
