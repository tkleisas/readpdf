package com.tkleisas.readpdf.core.pdf.printing

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PrintDocumentInfo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tkleisas.readpdf.core.pdf.platform.PlatformPdfSessionFactory
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PdfPrintEngineTest {

    private lateinit var context: Context
    private val files = mutableListOf<File>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @After
    fun tearDown() {
        files.forEach { it.delete() }
    }

    @Test
    fun layoutReportsTheDocumentPageCount() {
        val source = createPdf(pageCount = 3)
        val engine = engineFor(source, pageCount = 3)

        val info = engine.documentInfo()

        assertEquals(3, info.pageCount)
        assertEquals(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT, info.contentType)
    }

    @Test
    fun subsetsAreRasterizedIntoAValidPdf() {
        val source = createPdf(pageCount = 3)
        val engine = engineFor(source, pageCount = 3)
        val output = newFile("subset.pdf")

        val result = ParcelFileDescriptor.open(
            output,
            ParcelFileDescriptor.MODE_READ_WRITE or
                ParcelFileDescriptor.MODE_CREATE or
                ParcelFileDescriptor.MODE_TRUNCATE,
        ).use { destination ->
            engine.write(
                requested = listOf(PrintPageRange(1, 2)),
                destination = destination,
                cancellationSignal = CancellationSignal(),
            )
        }

        assertTrue("result was $result", result is PrintWriteResult.Finished)
        assertEquals(listOf(1..2), (result as PrintWriteResult.Finished).ranges)
        assertEquals(2, countPages(output))
    }

    @Test
    fun fullDocumentIsCopiedWithoutRasterizing() {
        val source = createPdf(pageCount = 2)
        val engine = engineFor(source, pageCount = 2)
        val output = newFile("full.pdf")

        val result = ParcelFileDescriptor.open(
            output,
            ParcelFileDescriptor.MODE_READ_WRITE or
                ParcelFileDescriptor.MODE_CREATE or
                ParcelFileDescriptor.MODE_TRUNCATE,
        ).use { destination ->
            engine.write(
                requested = listOf(PrintPageRange.ALL_PAGES),
                destination = destination,
                cancellationSignal = CancellationSignal(),
            )
        }

        assertTrue("result was $result", result is PrintWriteResult.Finished)
        assertTrue(source.readBytes().contentEquals(output.readBytes()))
    }

    @Test
    fun largeDocumentWriteIsDispatchedOffCallerThread() {
        val source = createPdf(pageCount = 24)
        val engine = engineFor(source, pageCount = 24)
        val output = newFile("large-async.pdf")
        val workers = Executors.newSingleThreadExecutor()
        val callbacks = Executors.newSingleThreadExecutor()
        val finished = CountDownLatch(1)
        val caller = Thread.currentThread()
        var callbackThread: Thread? = null
        var result: PrintWriteResult? = null

        try {
            val runner = PdfPrintWriteRunner(
                workExecutor = workers,
                callbackExecutor = callbacks,
                writer = {
                    ParcelFileDescriptor.open(
                        output,
                        ParcelFileDescriptor.MODE_READ_WRITE or
                            ParcelFileDescriptor.MODE_CREATE or
                            ParcelFileDescriptor.MODE_TRUNCATE,
                    ).use { destination ->
                        engine.write(
                            requested = listOf(PrintPageRange(1, 20)),
                            destination = destination,
                            cancellationSignal = CancellationSignal(),
                        )
                    }
                },
                callback = {
                    result = it
                    callbackThread = Thread.currentThread()
                    finished.countDown()
                },
            )

            val startedAt = System.nanoTime()
            runner.submit()
            val submitMillis = (System.nanoTime() - startedAt) / 1_000_000
            assertTrue("submit blocked for $submitMillis ms", submitMillis < 250)
            assertTrue("write did not finish", finished.await(30, TimeUnit.SECONDS))
            assertTrue("result was $result", result is PrintWriteResult.Finished)
            assertNotSame(caller, callbackThread)
            assertEquals(20, countPages(output))
        } finally {
            workers.shutdownNow()
            callbacks.shutdownNow()
        }
    }

    private fun engineFor(source: File, pageCount: Int): PdfPrintEngine {
        return PdfPrintEngine(
            context = context,
            sessionFactory = PlatformPdfSessionFactory(context),
            request = PrintRequest(
                uri = Uri.fromFile(source).toString(),
                displayName = "Print Test",
                pageCount = pageCount,
                printResolutionDpi = 72,
            ),
        )
    }

    private fun createPdf(pageCount: Int): File {
        val file = newFile("source-$pageCount.pdf")
        val document = PdfDocument()
        val paint = Paint().apply {
            color = Color.BLACK
            textSize = 24f
        }
        repeat(pageCount) { index ->
            val page = document.startPage(
                PdfDocument.PageInfo.Builder(595, 842, index + 1).create(),
            )
            page.canvas.drawColor(Color.WHITE)
            page.canvas.drawText("Printable page ${index + 1}", 60f, 100f, paint)
            document.finishPage(page)
        }
        FileOutputStream(file).use(document::writeTo)
        document.close()
        return file
    }

    private fun countPages(file: File): Int {
        val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        return PdfRenderer(descriptor).use { renderer -> renderer.pageCount }
    }

    private fun newFile(name: String): File {
        val file = File(context.cacheDir, "${System.nanoTime()}-$name")
        files += file
        return file
    }
}
