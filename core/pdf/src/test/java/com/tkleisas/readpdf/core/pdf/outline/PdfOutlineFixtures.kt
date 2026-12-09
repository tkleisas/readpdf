package com.tkleisas.readpdf.core.pdf.outline

internal fun classicOutlinePdf(): ByteArray {
    return classicPdf(
        objects = listOf(
            // 1
            "<< /Type /Catalog /Pages 2 0 R /Outlines 6 0 R >>",
            // 2
            "<< /Type /Pages /Kids [3 0 R 4 0 R] /Count 2 >>",
            // 3
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] >>",
            // 4
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] >>",
            // 5 unused font / filler object
            "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",
            // 6
            "<< /Type /Outlines /First 7 0 R /Last 8 0 R /Count 3 >>",
            // 7
            "<< /Title (Chapter 1) /Parent 6 0 R /Dest [3 0 R /Fit] /Next 8 0 R " +
                "/First 9 0 R /Last 9 0 R /Count 1 >>",
            // 8
            "<< /Title (Chapter 2) /Parent 6 0 R /Dest [4 0 R /Fit] >>",
            // 9
            "<< /Title (Section 1.1) /Parent 7 0 R /Dest [4 0 R /Fit] >>",
        ),
    )
}

internal fun actionAndNamedDestinationPdf(nameTree: Boolean = false): ByteArray {
    val catalog = if (nameTree) {
        "<< /Type /Catalog /Pages 2 0 R /Outlines 6 0 R " +
            "/Names << /Dests << /Names [(intro) [3 0 R /Fit] (section) [4 0 R /Fit]] >> >> >>"
    } else {
        "<< /Type /Catalog /Pages 2 0 R /Outlines 6 0 R " +
            "/Dests << /intro [3 0 R /Fit] /section [4 0 R /Fit] >> >>"
    }

    return classicPdf(
        objects = listOf(
            catalog,
            "<< /Type /Pages /Kids [3 0 R 4 0 R] /Count 2 >>",
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] >>",
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] >>",
            "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",
            "<< /Type /Outlines /First 7 0 R /Last 7 0 R /Count 2 >>",
            "<< /Title (Intro) /Parent 6 0 R /Dest /intro " +
                "/First 8 0 R /Last 8 0 R /Count 1 >>",
            "<< /Title (Section) /Parent 7 0 R " +
                "/A << /S /GoTo /D (section) >> >>",
        ),
    )
}

internal fun unicodeOutlinePdf(): ByteArray {
    return classicPdf(
        objects = listOf(
            "<< /Type /Catalog /Pages 2 0 R /Outlines 5 0 R >>",
            "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] >>",
            "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",
            "<< /Type /Outlines /First 7 0 R /Last 8 0 R /Count 2 >>",
            "<< /Title (Filler) >>",
            "<< /Title <FEFF004300680061007000740065007200200032> /Parent 5 0 R " +
                "/Dest [3 0 R /Fit] /Next 8 0 R >>",
            "<< /Title (Escaped \\(One\\)) /Parent 5 0 R /Dest [3 0 R /Fit] >>",
        ),
    )
}

internal fun cyclicOutlinePdf(): ByteArray {
    return classicPdf(
        objects = listOf(
            "<< /Type /Catalog /Pages 2 0 R /Outlines 5 0 R >>",
            "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] >>",
            "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",
            "<< /Type /Outlines /First 6 0 R /Last 6 0 R >>",
            "<< /Title (Loop) /Parent 5 0 R /Dest [3 0 R /Fit] " +
                "/Next 6 0 R /First 6 0 R >>",
        ),
    )
}

internal fun encryptedOutlinePdf(): ByteArray {
    return classicPdf(
        objects = listOf(
            "<< /Type /Catalog /Pages 2 0 R /Outlines 3 0 R >>",
            "<< /Type /Pages /Kids [4 0 R] /Count 1 >>",
            "<< /Type /Outlines /First 5 0 R /Last 5 0 R >>",
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] >>",
            "<< /Title (Secret) /Parent 3 0 R /Dest [4 0 R /Fit] >>",
        ),
        trailerExtra = "/Encrypt 9 0 R",
    )
}

internal fun pdfWithoutOutline(): ByteArray {
    return classicPdf(
        objects = listOf(
            "<< /Type /Catalog /Pages 2 0 R >>",
            "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] >>",
        ),
    )
}

/**
 * Writes a PDF with a classic cross-reference table. Object numbers are
 * 1-based in the order supplied.
 */
internal fun classicPdf(
    objects: List<String>,
    trailerExtra: String = "",
): ByteArray {
    val output = ArrayList<Byte>(2048)
    fun append(text: String) {
        output.addAll(text.toByteArray(Charsets.ISO_8859_1).toList())
    }

    append("%PDF-1.4\n%\u00E2\u00E3\u00CF\u00D3\n")
    val offsets = IntArray(objects.size + 1)
    objects.forEachIndexed { index, body ->
        offsets[index + 1] = output.size
        append("${index + 1} 0 obj\n")
        append(body)
        append("\nendobj\n")
    }

    val xrefOffset = output.size
    append("xref\n")
    append("0 ${objects.size + 1}\n")
    append("0000000000 65535 f \n")
    for (offset in offsets.drop(1)) {
        append("%010d 00000 n \n".format(offset))
    }
    append("trailer\n")
    append("<< /Size ${objects.size + 1} /Root 1 0 R $trailerExtra >>\n")
    append("startxref\n$xrefOffset\n%%EOF\n")

    return output.toByteArray()
}
