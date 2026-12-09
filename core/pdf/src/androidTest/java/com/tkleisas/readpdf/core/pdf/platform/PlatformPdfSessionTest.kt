package com.tkleisas.readpdf.core.pdf.platform

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tkleisas.readpdf.core.pdf.document.PageRenderRequest
import com.tkleisas.readpdf.core.pdf.document.PdfOpenException
import com.tkleisas.readpdf.core.pdf.geometry.PageRect
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlatformPdfSessionTest {

    private lateinit var context: Context
    private lateinit var factory: PlatformPdfSessionFactory
    private val files = mutableListOf<File>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        factory = PlatformPdfSessionFactory(context)
    }

    @After
    fun tearDown() {
        files.forEach { it.delete() }
    }

    @Test
    fun opensGeneratedDocumentAndReportsPageSizes() = runBlocking {
        val file = createTextPdf(pageCount = 2)

        factory.open(Uri.fromFile(file).toString()).use { session ->
            assertEquals(2, session.info.pageCount)
            assertEquals(595f, session.info.pageSize(0)!!.widthPoints, 0.1f)
            assertEquals(842f, session.info.pageSize(0)!!.heightPoints, 0.1f)
            assertEquals(595f, session.info.pageSize(1)!!.widthPoints, 0.1f)
            assertEquals(842f, session.info.pageSize(1)!!.heightPoints, 0.1f)
        }
    }

    @Test
    fun rendersPageAndTileIntoWhiteBitmaps() = runBlocking {
        val file = createTextPdf(pageCount = 1)

        factory.open(Uri.fromFile(file).toString()).use { session ->
            val page = session.renderPage(
                PageRenderRequest(
                    pageIndex = 0,
                    targetWidthPx = 300,
                    targetHeightPx = 424,
                ),
            )
            try {
                assertEquals(300, page.width)
                assertEquals(424, page.height)
                assertTrue("page render should contain dark text pixels", page.hasDarkPixels())
            } finally {
                page.recycle()
            }

            val tile = session.renderPage(
                PageRenderRequest(
                    pageIndex = 0,
                    targetWidthPx = 200,
                    targetHeightPx = 200,
                    sourceRect = PageRect(40f, 60f, 300f, 260f),
                ),
            )
            try {
                assertEquals(200, tile.width)
                assertEquals(200, tile.height)
                assertTrue("tile render should contain dark text pixels", tile.hasDarkPixels())
            } finally {
                tile.recycle()
            }
        }
    }

    @Test
    fun searchFindsTextWhenBackendSupportsIt() = runBlocking {
        val file = createTextPdf(pageCount = 1)

        factory.open(Uri.fromFile(file).toString()).use { session ->
            assumeTrue("rich text search is unavailable on this device", session.capabilities.textSearch)

            val matches = session.searchPage(pageIndex = 0, query = "needle")

            assertTrue(matches.isNotEmpty())
            assertTrue(matches.first().bounds.isNotEmpty())
        }
    }

    @Test
    fun corruptDocumentIsReportedAsAnOpenFailure() = runBlocking {
        val file = File(context.cacheDir, "not-a-pdf-${System.nanoTime()}.pdf")
        file.writeText("this is definitely not a pdf")
        files += file

        val failure = runCatching {
            factory.open(Uri.fromFile(file).toString()).use { }
        }.exceptionOrNull()

        assertTrue(failure is PdfOpenException)
        assertTrue(
            "expected corrupt/unsupported failure but was $failure",
            failure is PdfOpenException.CorruptDocument ||
                failure is PdfOpenException.UnsupportedDocument ||
                failure is PdfOpenException.Unknown,
        )
    }

    @Test
    fun missingDocumentIsReportedAsNotFound() = runBlocking {
        val missing = File(context.cacheDir, "missing-${System.nanoTime()}.pdf")

        val failure = runCatching {
            factory.open(Uri.fromFile(missing).toString())
        }.exceptionOrNull()

        assertTrue(failure is PdfOpenException.NotFound)
    }

    @Test
    fun invalidPageIndexIsRejected() = runBlocking {
        val file = createTextPdf(pageCount = 1)

        factory.open(Uri.fromFile(file).toString()).use { session ->
            val failure = runCatching {
                session.renderPage(
                    PageRenderRequest(pageIndex = 4, targetWidthPx = 100, targetHeightPx = 100),
                )
            }.exceptionOrNull()

            assertTrue(failure is IllegalArgumentException)
        }
    }

    private fun createTextPdf(pageCount: Int): File {
        val file = File(context.cacheDir, "fixture-${System.nanoTime()}.pdf")
        files += file

        val document = PdfDocument()
        val paint = Paint().apply {
            color = Color.BLACK
            textSize = 28f
            isAntiAlias = true
        }
        repeat(pageCount) { index ->
            val page = document.startPage(
                PdfDocument.PageInfo.Builder(595, 842, index + 1).create(),
            )
            page.canvas.drawColor(Color.WHITE)
            page.canvas.drawText("ReadPDF page ${index + 1} has a needle", 50f, 120f, paint)
            document.finishPage(page)
        }
        FileOutputStream(file).use(document::writeTo)
        document.close()
        return file
    }

    private fun Bitmap.hasDarkPixels(): Boolean {
        val pixels = IntArray(width * height)
        getPixels(pixels, 0, width, 0, 0, width, height)
        return pixels.any { pixel ->
            val r = Color.red(pixel)
            val g = Color.green(pixel)
            val b = Color.blue(pixel)
            r < 200 && g < 200 && b < 200
        }
    }
}
