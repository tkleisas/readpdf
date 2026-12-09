package com.tkleisas.readpdf.core.pdf.platform

import com.tkleisas.readpdf.core.pdf.document.PdfOpenException
import java.io.IOException
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test

class PdfOpenFailureMapperTest {

    @Test
    fun `security failure on legacy means encrypted documents are unsupported`() {
        val mapped = PdfOpenFailureMapper.map(
            error = SecurityException("password required"),
            backend = PdfBackendKind.LEGACY,
            passwordSupplied = false,
        )

        assertEquals(PdfOpenException.PasswordNotSupported::class.java, mapped::class.java)
    }

    @Test
    fun `security failure without a password asks for one on rich backends`() {
        val mapped = PdfOpenFailureMapper.map(
            error = SecurityException("password required"),
            backend = PdfBackendKind.MODERN,
            passwordSupplied = false,
        )

        assertEquals(PdfOpenException.PasswordRequired::class.java, mapped::class.java)
    }

    @Test
    fun `security failure after supplying a password is an incorrect password`() {
        val mapped = PdfOpenFailureMapper.map(
            error = SecurityException("password required"),
            backend = PdfBackendKind.PRE_V,
            passwordSupplied = true,
        )

        assertEquals(PdfOpenException.IncorrectPassword::class.java, mapped::class.java)
    }

    @Test
    fun `io failures are reported as corrupt documents`() {
        val mapped = PdfOpenFailureMapper.map(
            error = IOException("bad xref"),
            backend = PdfBackendKind.MODERN,
            passwordSupplied = false,
        )

        assertEquals(PdfOpenException.CorruptDocument::class.java, mapped::class.java)
    }

    @Test
    fun `expected exceptions are preserved`() {
        val original = PdfOpenException.PermissionDenied()

        val mapped = PdfOpenFailureMapper.map(
            error = original,
            backend = PdfBackendKind.LEGACY,
            passwordSupplied = false,
        )

        assertSame(original, mapped)
    }

    @Test
    fun `cancellation is never converted into a document error`() {
        assertThrows(CancellationException::class.java) {
            PdfOpenFailureMapper.map(
                error = CancellationException("cancelled"),
                backend = PdfBackendKind.MODERN,
                passwordSupplied = false,
            )
        }
    }
}
