package com.tkleisas.readpdf.core.pdf.outline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfOutlineParserTest {

    @Test
    fun `parses nested classic outline with page destinations`() {
        val result = parse(classicOutlinePdf())

        val entries = (result as OutlineResult.Available).entries
        assertEquals(listOf("Chapter 1", "Chapter 2"), entries.map { it.title })
        assertEquals(0, entries[0].pageIndex)
        assertEquals(1, entries[1].pageIndex)
        assertEquals(1, entries[0].children.size)
        assertEquals("Section 1.1", entries[0].children[0].title)
        assertEquals(1, entries[0].children[0].pageIndex)
    }

    @Test
    fun `resolves named destinations from the catalog dests dictionary`() {
        val entries = available(actionAndNamedDestinationPdf())
        assertEquals("Intro", entries.single().title)
        assertEquals(0, entries.single().pageIndex)
        val section = entries.single().children.single()
        assertEquals("Section", section.title)
        assertEquals(1, section.pageIndex)
    }

    @Test
    fun `resolves named destinations from a name tree`() {
        val entries = available(actionAndNamedDestinationPdf(nameTree = true))
        assertEquals(0, entries.single().pageIndex)
        assertEquals(1, entries.single().children.single().pageIndex)
    }

    @Test
    fun `decodes utf16 and escaped literal titles`() {
        val entries = available(unicodeOutlinePdf())
        assertEquals(listOf("Chapter 2", "Escaped (One)"), entries.map { it.title })
    }

    @Test
    fun `encrypted documents are reported as unavailable`() {
        val result = parse(encryptedOutlinePdf())
        assertEquals(
            OutlineUnavailableReason.ENCRYPTED,
            (result as OutlineResult.Unavailable).reason,
        )
    }

    @Test
    fun `a document without outlines returns an empty outline`() {
        val result = parse(pdfWithoutOutline())
        assertTrue((result as OutlineResult.Available).entries.isEmpty())
    }

    @Test
    fun `cyclic outline links are bounded`() {
        val result = parse(cyclicOutlinePdf())
        val entries = (result as OutlineResult.Available).entries
        assertEquals(1, entries.size)
        assertEquals("Loop", entries.single().title)
        assertTrue(entries.single().children.isEmpty())
    }

    @Test
    fun `malformed input is reported as damaged`() {
        val result = PdfOutlineParser(
            ByteArrayPdfInput("not a pdf at all".toByteArray()),
        ).parse()

        assertEquals(
            OutlineUnavailableReason.DAMAGED,
            (result as OutlineResult.Unavailable).reason,
        )
    }

    @Test
    fun `title without destination keeps a stable entry with no page`() {
        val bytes = classicPdf(
            objects = listOf(
                "<< /Type /Catalog /Pages 2 0 R /Outlines 3 0 R >>",
                "<< /Type /Pages /Kids [] /Count 0 >>",
                "<< /Type /Outlines /First 4 0 R /Last 4 0 R >>",
                "<< /Title (Cover) /Parent 3 0 R >>",
            ),
        )
        val entries = available(bytes)
        assertEquals("Cover", entries.single().title)
        assertNull(entries.single().pageIndex)
    }

    private fun parse(bytes: ByteArray): OutlineResult {
        return PdfOutlineParser(ByteArrayPdfInput(bytes)).parse()
    }

    private fun available(bytes: ByteArray): List<OutlineEntry> {
        return (parse(bytes) as OutlineResult.Available).entries
    }
}
