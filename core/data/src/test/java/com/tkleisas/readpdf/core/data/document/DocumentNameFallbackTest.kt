package com.tkleisas.readpdf.core.data.document

import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentNameFallbackTest {

    @Test
    fun `uses the decoded last path segment`() {
        assertEquals(
            "My Document.pdf",
            DocumentNameFallback.fromUri("content://downloads/document/My%20Document.pdf"),
        )
    }

    @Test
    fun `uses the file name for file uris`() {
        assertEquals(
            "book.pdf",
            DocumentNameFallback.fromUri("file:///storage/emulated/0/Download/book.pdf"),
        )
    }

    @Test
    fun `blank segments fall back to a generic pdf name`() {
        assertEquals("Document.pdf", DocumentNameFallback.fromUri("content://provider/"))
        assertEquals("Document.pdf", DocumentNameFallback.fromUri("not a uri"))
    }
}
