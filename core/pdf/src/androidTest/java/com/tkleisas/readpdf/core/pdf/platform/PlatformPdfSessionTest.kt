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
import com.tkleisas.readpdf.core.pdf.document.PdfLinkTarget
import com.tkleisas.readpdf.core.pdf.document.PdfOpenException
import com.tkleisas.readpdf.core.pdf.geometry.PagePoint
import com.tkleisas.readpdf.core.pdf.geometry.PageRect
import java.io.File
import java.io.ByteArrayOutputStream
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
    fun selectsTextWhenBackendSupportsIt() = runBlocking {
        val file = createTextPdf(pageCount = 1)

        factory.open(Uri.fromFile(file).toString()).use { session ->
            assumeTrue("text selection is unavailable on this device", session.capabilities.textSelection)

            val selection = session.selectText(
                pageIndex = 0,
                start = PagePoint(40f, 95f),
                end = PagePoint(500f, 140f),
            )

            assertTrue("selection should contain the rendered text", selection != null)
            assertTrue(
                "selected text was '${selection?.text}'",
                selection!!.text.contains("needle"),
            )
            assertTrue(selection.bounds.isNotEmpty())
        }
    }

    @Test
    fun selectAllTextUsingPageCornersWhenSupported() = runBlocking {
        val file = createTextPdf(pageCount = 1)

        factory.open(Uri.fromFile(file).toString()).use { session ->
            assumeTrue("text selection is unavailable on this device", session.capabilities.textSelection)

            val selection = session.selectText(
                pageIndex = 0,
                start = PagePoint(0f, 0f),
                end = PagePoint(595f, 842f),
            )

            assertTrue(selection?.text?.contains("needle") == true)
        }
    }

    @Test
    fun exposesExternalLinksWhenSupported() = runBlocking {
        val file = createLinkPdf()

        factory.open(Uri.fromFile(file).toString()).use { session ->
            assumeTrue("link extraction is unavailable on this device", session.capabilities.links)

            val links = session.pageLinks(0)

            assertTrue(
                "links were $links",
                links.any { link ->
                    (link.target as? PdfLinkTarget.External)?.uri
                        ?.startsWith("https://example.com") == true
                },
            )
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


    private fun createLinkPdf(): File {
        val objects = listOf(
            "<< /Type /Catalog /Pages 2 0 R /Dests << /p2 [4 0 R /Fit] >> >>",
            "<< /Type /Pages /Kids [3 0 R 4 0 R] /Count 2 >>",
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Annots [5 0 R 6 0 R] >>",
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] >>",
            "<< /Type /Annot /Subtype /Link /Rect [64 700 300 740] /A << /S /URI /URI (https://example.com/readpdf) >> >>",
            "<< /Type /Annot /Subtype /Link /Rect [64 640 300 680] /Dest (p2) >>",
        )
        val output = ByteArrayOutputStream()
        output.write("%PDF-1.4\n".toByteArray(Charsets.ISO_8859_1))
        val offsets = IntArray(objects.size + 1)
        objects.forEachIndexed { index, body ->
            val number = index + 1
            offsets[number] = output.size()
            output.write("$number 0 obj\n$body\nendobj\n".toByteArray(Charsets.ISO_8859_1))
        }
        val xref = output.size()
        output.write("xref\n0 ${objects.size + 1}\n".toByteArray(Charsets.ISO_8859_1))
        output.write("0000000000 65535 f \n".toByteArray(Charsets.ISO_8859_1))
        for (index in 1..objects.size) {
            output.write(
                "%010d 00000 n \n".format(offsets[index]).toByteArray(Charsets.ISO_8859_1),
            )
        }
        output.write(
            "trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$xref\n%%EOF\n"
                .toByteArray(Charsets.ISO_8859_1),
        )

        val file = File(context.cacheDir, "links-${System.nanoTime()}.pdf")
        file.writeBytes(output.toByteArray())
        files += file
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
