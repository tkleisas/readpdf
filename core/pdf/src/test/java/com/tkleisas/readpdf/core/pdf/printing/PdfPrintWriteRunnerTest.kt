package com.tkleisas.readpdf.core.pdf.printing

import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfPrintWriteRunnerTest {

    @Test
    fun `submit returns immediately and delivers one callback after a blocking write`() {
        val writeStarted = CountDownLatch(1)
        val releaseWrite = CountDownLatch(1)
        val callbackDelivered = CountDownLatch(1)
        val results = CopyOnWriteArrayList<PrintWriteResult>()
        val caller = Thread.currentThread()
        var callbackThread: Thread? = null

        val workers = Executors.newSingleThreadExecutor()
        val callbacks = Executors.newSingleThreadExecutor()
        try {
            val runner = PdfPrintWriteRunner(
                workExecutor = workers,
                callbackExecutor = callbacks,
                writer = {
                    writeStarted.countDown()
                    check(releaseWrite.await(5, TimeUnit.SECONDS)) { "test write was not released" }
                    PrintWriteResult.Finished(listOf(0..0))
                },
                callback = { result ->
                    callbackThread = Thread.currentThread()
                    results += result
                    callbackDelivered.countDown()
                },
            )

            runner.submit()
            assertTrue("write did not start", writeStarted.await(2, TimeUnit.SECONDS))
            assertTrue("callback ran before the write finished", results.isEmpty())

            releaseWrite.countDown()
            assertTrue("callback was not delivered", callbackDelivered.await(5, TimeUnit.SECONDS))
            assertEquals(1, results.size)
            assertTrue(results.single() is PrintWriteResult.Finished)
            assertNotSame(caller, callbackThread)
        } finally {
            workers.shutdownNow()
            callbacks.shutdownNow()
        }
    }

    @Test
    fun `a failing write produces exactly one failed callback`() {
        val callbackDelivered = CountDownLatch(1)
        val results = CopyOnWriteArrayList<PrintWriteResult>()

        val workers = Executors.newSingleThreadExecutor()
        val callbacks = Executors.newSingleThreadExecutor()
        try {
            val runner = PdfPrintWriteRunner(
                workExecutor = workers,
                callbackExecutor = callbacks,
                writer = { error("boom") },
                callback = { result ->
                    results += result
                    callbackDelivered.countDown()
                },
            )

            runner.submit()
            assertTrue("callback was not delivered", callbackDelivered.await(5, TimeUnit.SECONDS))
            assertEquals(1, results.size)
            assertTrue(results.single() is PrintWriteResult.Failed)
        } finally {
            workers.shutdownNow()
            callbacks.shutdownNow()
        }
    }
}
